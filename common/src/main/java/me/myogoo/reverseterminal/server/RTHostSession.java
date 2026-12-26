package me.myogoo.reverseterminal.server;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.parts.PartHelper;
import appeng.menu.me.common.MEStorageMenu;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.network.RTUpdate;
import me.myogoo.reverseterminal.part.ReverseTerminalPart;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One server-owned container, with physical faces before any carried or equipped terminals. */
final class RTHostSession {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_ACTIONS_PER_TICK = 36;
    private static final Direction[] SIDES = Direction.values();
    private static final int DISCOVERY_INTERVAL = 10;
    private static final int RESUME_GRACE_TICKS = 40;

    record Terminal(Object identity, IGrid grid, long token) {}
    record Resume(BlockEntity block, int primary, List<Terminal> terminals) {}

    final ServerPlayer player;
    final AbstractContainerMenu menu;
    final RTSlotTracker playerSlots;
    final RTMachine machine;
    private final List<RTSession> terminals = new ArrayList<>(Collections.nCopies(SIDES.length, null));
    private IGrid[] selected = new IGrid[SIDES.length];
    private boolean closed;
    private int actions;
    private int primary = -1;
    private List<Terminal> returning;
    private int remainingReturnTicks;

    RTHostSession(ServerPlayer player, AbstractContainerMenu menu, RTMachine machine) {
        this.player = player;
        this.menu = menu;
        this.machine = machine;
        playerSlots = new RTSlotTracker(player.getInventory());
    }

    boolean discover() {
        var level = player.level();
        boolean found = false;
        if (machine != null) {
            var block = machine.block();
            for (var side : SIDES) {
                int index = side.ordinal();
                var previous = terminals.get(index);
                var cable = block.getBlockPos().relative(side);
                var facing = !block.isRemoved() && block.getLevel() == level && level.hasChunkAt(cable)
                        ? PartHelper.getPart(level, cable, side.getOpposite()) : null;
                if (previous != null && previous.target().identity() != facing) remove(index);
                if (facing instanceof ReverseTerminalPart part) {
                    if (terminals.get(index) == null) {
                        var target = new RTTarget(player, machine, part, cable, side);
                        terminals.set(index, new RTSession(this, target, index));
                    }
                    found = true;
                }
            }
        }

        // Keep the native wireless host (including its buffered power) while the exact stack is in place.
        for (int i = SIDES.length; i < terminals.size(); i++) {
            var previous = terminals.get(i);
            if (previous != null && !previous.target().present()) remove(i);
        }
        try {
            RTWireless.discover(player, this::addWireless);
        } catch (RuntimeException e) {
            LOG.warn("Could not scan wireless terminals for this menu", e);
        }
        for (int i = SIDES.length; i < terminals.size(); i++) {
            if (terminals.get(i) != null) return true;
        }
        return found;
    }

    private void remove(int index) {
        terminals.get(index).close();
        terminals.set(index, null);
    }

    private void addWireless(RTWireless candidate) {
        if (isTerminal(candidate.stack)) return;
        int index = SIDES.length;
        while (index < terminals.size() && terminals.get(index) != null) index++;
        if (index > RTUpdate.MAX_ROUTE) return;
        var session = new RTSession(this, candidate, index);
        if (index == terminals.size()) {
            terminals.add(session);
            selected = Arrays.copyOf(selected, terminals.size());
        } else {
            terminals.set(index, session);
        }
    }

    boolean isTerminal(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (int i = SIDES.length; i < terminals.size(); i++) {
            var terminal = terminals.get(i);
            if (terminal != null && terminal.target().identity() == stack) return true;
        }
        return false;
    }

    void resumedFrom(Resume previous) {
        if ((machine == null ? null : machine.block()) == previous.block()) {
            primary = previous.primary();
            returning = new ArrayList<>(previous.terminals());
            remainingReturnTicks = RESUME_GRACE_TICKS;
        }
    }

    Resume resumeState() {
        var previous = new ArrayList<Terminal>();
        for (var terminal : terminals) {
            if (terminal != null && terminal.grid() != null) {
                previous.add(new Terminal(terminal.target().identity(), terminal.grid(), terminal.token()));
            }
        }
        return new Resume(machine == null ? null : machine.block(), primary, previous);
    }

    private long resumeToken(RTSession session, IGrid grid) {
        if (returning != null) {
            for (int i = 0; i < returning.size(); i++) {
                var old = returning.get(i);
                if (old.identity() == session.target().identity() && old.grid() == grid) {
                    returning.remove(i);
                    return old.token();
                }
            }
        }
        return 0;
    }

    boolean current() {
        return !closed && !player.hasDisconnected() && player.containerMenu == menu;
    }

    private boolean valid() {
        return current() && player.isAlive() && !player.isSpectator() && menu.stillValid(player) && current();
    }

    private IGrid displayedGrid() {
        if (menu instanceof MEStorageMenu storage && storage.getHost() instanceof IActionHost host) {
            var node = host.getActionableNode();
            if (node != null) return node.getGrid();
        }
        return null;
    }

    boolean tick(long tick) {
        actions = 0;
        if (!valid()) return false;
        // A player can pick up the radio and put it back without closing this menu.
        if (tick % DISCOVERY_INTERVAL == 0 && !discover() && terminals.size() == SIDES.length) return false;

        // Decide all routes before opening any. A physical replacement must retire a duplicate
        // wireless subscription before sending its OPEN. Hidden radios never draw idle power.
        var displayed = terminals.size() > SIDES.length ? displayedGrid() : null;
        Arrays.fill(selected, null);
        for (int i = 0; i < terminals.size(); i++) {
            var terminal = terminals.get(i);
            if (terminal == null) continue;
            var grid = candidateGrid(terminal);
            if (RTGridSelection.accepts(grid, displayed, selected, i)) {
                try {
                    // A flat battery must not reserve the grid ahead of a working second terminal.
                    if (terminal.target().tickPower(grid)) {
                        selected[i] = grid;
                        if (primary < 0) primary = i;
                    }
                } catch (RuntimeException e) {
                    fail(terminal, e);
                }
            }
            if (terminal.grid() != selected[i]) terminal.close();
        }

        if (returning != null && remainingReturnTicks-- == 0) returning = null;
        RTSession route = null;
        for (int i = 0; i < terminals.size(); i++) {
            if (!current()) return false;
            var grid = selected[i];
            if (grid == null) continue;
            var terminal = terminals.get(i);
            try {
                terminal.sync(grid, tick, i == primary, resumeToken(terminal, grid));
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

    void act(RTRequest request) {
        if (request.menuId() != menu.containerId || actions >= MAX_ACTIONS_PER_TICK) return;
        for (var terminal : terminals) {
            if (terminal == null || !terminal.matches(request.session())) continue;
            ++actions;
            if (!valid() || !terminal.matches(request.session())) return;
            try {
                var online = terminal.candidateGrid();
                if (online == null || terminal.grid() != online || !current() || !terminal.matches(request.session())) return;
                if (terminal.target() instanceof RTWireless && online == displayedGrid()) return;
                if (terminal.target().canAct()) terminal.act(request);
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
        LOG.warn("Closing RT terminal after a network error ({})", terminal.target().getClass().getSimpleName(), error);
        terminal.fail();
    }
}
