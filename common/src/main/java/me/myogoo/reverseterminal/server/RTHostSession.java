package me.myogoo.reverseterminal.server;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.part.ReverseTerminalPart;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/** An authorized machine menu and its independent ME terminal subscriptions. */
final class RTHostSession {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_ACTIONS_PER_TICK = 36;
    private static final Direction[] SIDES = Direction.values();
    private static final int DISCOVERY_INTERVAL = 10;
    private static final int RESUME_GRACE_TICKS = 40;

    record Terminal(RTTarget target, IGrid grid, long token) {}

    record Resume(BlockEntity block, Direction primary, List<Terminal> terminals) {}

    final ServerPlayer player;
    final AbstractContainerMenu menu;
    final RTSlotTracker playerSlots;
    private final BlockEntity block;
    private final InteractionHand hand;
    private final BlockHitResult hit;
    private final RTSession[] terminals = new RTSession[SIDES.length];
    private final IGrid[] selected = new IGrid[SIDES.length];
    private boolean closed;
    private int actions;
    private Direction primary;
    private Terminal[] returning;
    private int remainingReturnTicks;

    RTHostSession(ServerPlayer player, AbstractContainerMenu menu, BlockEntity block, InteractionHand hand,
            BlockHitResult hit) {
        this.player = player;
        this.menu = menu;
        playerSlots = new RTSlotTracker(player.getInventory());
        this.block = block;
        this.hand = hand;
        this.hit = hit;
    }

    /** Only tracked menus are rescanned. Physical replacements must get a new session and action source. */
    boolean discover() {
        var level = player.level();
        boolean found = false;
        for (var side : SIDES) {
            int index = side.ordinal();
            var previous = terminals[index];
            var cable = block.getBlockPos().relative(side);
            var facing = level.hasChunkAt(cable) ? PartHelper.getPart(level, cable, side.getOpposite()) : null;
            if (previous != null && previous.target().part() != facing) {
                previous.close();
                terminals[index] = null;
            }
            if (facing instanceof ReverseTerminalPart part) {
                if (terminals[index] == null) {
                    var target = new RTTarget(block, part, cable.immutable(), side, hand, hit);
                    terminals[index] = new RTSession(this, target);
                }
                found = true;
            }
        }
        return found;
    }

    void resumedFrom(Resume previous) {
        if (block == previous.block()) {
            primary = previous.primary();
            returning = new Terminal[SIDES.length];
            for (var old : previous.terminals()) returning[old.target().side().ordinal()] = old;
            remainingReturnTicks = RESUME_GRACE_TICKS;
        }
    }

    Resume resumeState() {
        var previous = new ArrayList<Terminal>();
        for (var terminal : terminals) {
            if (terminal != null && terminal.grid() != null) {
                previous.add(new Terminal(terminal.target(), terminal.grid(), terminal.token()));
            }
        }
        return new Resume(block, primary, List.copyOf(previous));
    }

    boolean current() {
        return !closed && !player.hasDisconnected() && player.containerMenu == menu;
    }

    private boolean valid() {
        // Some host menus can synchronously close from stillValid.
        return current() && menu.stillValid(player) && current();
    }

    boolean tick(long tick) {
        actions = 0;
        if (!valid() || block.isRemoved() || block.getLevel() != player.level()) return false;
        if (tick % DISCOVERY_INTERVAL == 0) discover();

        // There are at most six faces. Pick the first active face per grid identity without
        // allocating maps every tick. Close every stale route before announcing replacements.
        for (int i = 0; i < terminals.length; i++) {
            var terminal = terminals[i];
            selected[i] = null;
            if (terminal == null) continue;
            var grid = candidateGrid(terminal);
            if (grid != null && !alreadySelected(grid, i)) {
                selected[i] = grid;
                if (primary == null) primary = terminal.target().side();
            }
            if (terminal.grid() != selected[i]) terminal.close();
        }
        // A sibling grid may be rebooting while AE2 reopens the host. Restore each face only once
        // and only if both the original part and the original grid are still present.
        if (returning != null && remainingReturnTicks-- == 0) returning = null;
        RTSession route = null;
        for (int i = 0; i < terminals.length; i++) {
            if (!current()) return false;
            var grid = selected[i];
            if (grid == null) continue;
            var terminal = terminals[i];
            try {
                var old = returning == null ? null : returning[i];
                long oldToken = old != null && old.target().part() == terminal.target().part() && old.grid() == grid
                        ? old.token() : 0;
                terminal.sync(grid, tick, terminal.target().side() == primary, oldToken);
                if (old != null && terminal.grid() == grid) returning[i] = null;
                if (route == null && terminal.grid() == grid) route = terminal;
            } catch (RuntimeException e) {
                fail(terminal, e);
            }
        }
        if (route != null && current()) {
            var update = playerSlots.collect(menu, route.token());
            if (update != null) route.syncPlayerSlots(update);
        }
        return current();
    }

    private boolean alreadySelected(IGrid grid, int before) {
        for (int i = 0; i < before; i++) {
            if (selected[i] == grid) return true;
        }
        return false;
    }

    void act(RTRequest request) {
        if (request.menuId() != menu.containerId || actions >= MAX_ACTIONS_PER_TICK) return;
        for (var terminal : terminals) {
            if (terminal == null || !terminal.matches(request.session())) continue;
            ++actions;
            if (!valid() || !terminal.matches(request.session())) return;
            try {
                var online = terminal.candidateGrid();
                if (online != null && terminal.grid() == online && current() && terminal.matches(request.session())) {
                    terminal.act(request);
                }
            } catch (RuntimeException e) {
                fail(terminal, e);
            }
            return;
        }
    }

    void close() {
        closed = true;
        playerSlots.close(menu);
        for (var terminal : terminals) {
            if (terminal != null) terminal.close();
        }
    }

    private static IGrid candidateGrid(RTSession terminal) {
        try {
            return terminal.candidateGrid();
        } catch (RuntimeException e) {
            fail(terminal, e);
            return null;
        }
    }

    private static void fail(RTSession terminal, RuntimeException error) {
        LOG.warn("Closing RT terminal at {} after a network error", terminal.target().cable(), error);
        terminal.fail();
    }
}
