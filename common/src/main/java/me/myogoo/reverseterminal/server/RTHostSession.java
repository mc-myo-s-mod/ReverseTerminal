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
import me.myogoo.reverseterminal.RTAction;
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
    private RTSlotTracker playerSlots;
    final RTMachine machine;
    private final List<RTSession> terminals = new ArrayList<>(Collections.nCopies(SIDES.length, null));
    private IGrid[] selected = new IGrid[SIDES.length];
    private boolean closed;
    private boolean firstTick = true;
    private boolean hasSources;
    private int inventoryRevision;
    private int actions;
    private long lastStartTick = Long.MIN_VALUE;
    private int primary = -1;
    private List<Terminal> returning;
    private int remainingReturnTicks;

    RTHostSession(ServerPlayer player, AbstractContainerMenu menu, RTMachine machine) {
        this.player = player;
        this.menu = menu;
        this.machine = machine;
    }

    boolean discover() {
        inventoryRevision = player.getInventory().getTimesChanged();
        boolean found = discoverWireless();
        // Dormant menus watch only for the first radio. Do not repeat six block lookups
        // on every ordinary container in a pack that happens to include WTLib.
        if (!firstTick && !hasSources && !found) return false;
        var level = player.level();
        if (machine != null && machine.block() != null) {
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

        hasSources = found;
        return found;
    }

    private boolean discoverWireless() {
        if (!RTWireless.enabled()) return false;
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
        return false;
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

    boolean tick(RTLoadBudget budget) {
        actions = 0;
        if (!current() || !player.isAlive() || player.isSpectator()) return false;
        boolean initial = firstTick;
        firstTick = false;
        // Inventory changes catch a terminal taken out of this container. Periodic
        // checks also cover Curios and item handlers without a vanilla change counter.
        if (budget.tick() % DISCOVERY_INTERVAL == 0
                || (!hasSources && inventoryRevision != player.getInventory().getTimesChanged())) discover();
        if (!hasSources) return RTWireless.enabled();
        if (!valid()) return false;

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
                    if (terminal.canDisplay(grid)) {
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
                terminal.sync(grid, budget, i == primary, resumeToken(terminal, grid), initial);
                if (route == null && terminal.grid() == grid) route = terminal;
            } catch (RuntimeException e) {
                fail(terminal, e);
            }
        }
        if (route != null && current()) {
            if (playerSlots == null) playerSlots = new RTSlotTracker(player.getInventory());
            var update = playerSlots.collect(menu, route.token());
            if (update != null) route.syncPlayerSlots(update);
        }
        return current();
    }

    boolean matchesSlot(RTRequest request, int slot, ItemStack stack) {
        return playerSlots != null && playerSlots.matches(request, slot, stack);
    }

    // Opening multiple panels must not trigger several cold grid scans on the same tick.
    boolean beginInventory(long tick) {
        if (lastStartTick == tick) return false;
        lastStartTick = tick;
        return true;
    }

    void act(RTRequest request) {
        if (request.menuId() != menu.containerId || !current()) return;
        for (var terminal : terminals) {
            if (terminal == null || !terminal.matches(request.session())) continue;
            // Demand only schedules work. The normal server tick validates this route before
            // accessing AE2. Never lose a hide event to the inventory action rate limit.
            if (request.action() == RTAction.SET_VIEW) {
                terminal.setView(request.viewId(), RTSessions.currentTick());
                return;
            }
            if (actions >= MAX_ACTIONS_PER_TICK) return;
            ++actions;
            if (!valid() || !terminal.matches(request.session())) return;
            try {
                var online = terminal.candidateGrid();
                if (online == null || terminal.grid() != online || !current() || !terminal.matches(request.session())) return;
                if (terminal.target() instanceof RTWireless && online == displayedGrid()) return;
                if (request.action() == RTAction.SET_MINIMIZED
                        || terminal.hasActiveView(request.viewId()) && terminal.target().canAct()) {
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
        if (playerSlots != null) playerSlots.close(menu);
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
