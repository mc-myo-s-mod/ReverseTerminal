package me.myogoo.reverseterminal.server;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import appeng.api.networking.IGrid;
import appeng.api.stacks.AEKey;
import appeng.menu.AEBaseMenu;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftConfirmMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import me.myogoo.reverseterminal.network.RTRequest;
import me.myogoo.reverseterminal.part.RTUpgradeMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Only the server associates a block with a menu. The menu itself can be owned by
 * a proxy, a multiblock, or an item-handler wrapper instead of the block entity.
 */
public final class RTSessions {
    private static final Logger LOG = LogUtils.getLogger();
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private record Click(BlockEntity block, InteractionHand hand, BlockHitResult hit) {}

    private record CraftingVisit(RTTarget target, IGrid grid, RTHostSession.Resume resume) {
        boolean owns(AbstractContainerMenu menu) {
            return (menu instanceof CraftAmountMenu || menu instanceof CraftConfirmMenu || menu instanceof CraftingStatusMenu)
                    && menu instanceof ISubMenu subMenu && subMenu.getHost() == target.part();
        }

        boolean valid(ServerPlayer player) {
            try {
                return target.valid(player) && target.onlineGrid() == grid;
            } catch (RuntimeException e) {
                LOG.warn("Lost access to the machine during AE2 crafting", e);
                return false;
            }
        }
    }

    private static final Map<ServerPlayer, CraftingVisit> CRAFTING = new IdentityHashMap<>();
    private static final Map<ServerPlayer, CraftingVisit> CRAFTING_RETURNS = new IdentityHashMap<>();
    private static final Map<ServerPlayer, Click> CLICKS = new IdentityHashMap<>();
    private static final Map<ServerPlayer, RTHostSession> ACTIVE = new IdentityHashMap<>();
    private static final Map<IGrid, RTInventory> INVENTORIES = new IdentityHashMap<>();
    private static long tick;

    private RTSessions() {}

    public static void interaction(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        CLICKS.remove(player);
        if (hit == null) return;
        var pos = hit.getBlockPos();
        if (player.isSpectator() || !player.level().hasChunkAt(pos)) return;
        var block = player.level().getBlockEntity(pos);
        if (block != null && !block.isRemoved()) CLICKS.put(player, new Click(block, hand, hit));
    }

    public static void open(Player entity, AbstractContainerMenu menu) {
        if (!(entity instanceof ServerPlayer player)) return;
        var click = CLICKS.remove(player);
        CRAFTING_RETURNS.remove(player);
        end(player);
        var visit = CRAFTING.get(player);
        if (visit != null && !visit.owns(menu)) CRAFTING.remove(player);
        if (click == null) return;
        var block = click.block();
        if (block.getLevel() != player.level() || block.isRemoved()
                || menu instanceof RTUpgradeMenu || menu == player.inventoryMenu || menu != player.containerMenu) return;

        var host = new RTHostSession(player, menu, block, click.hand(), click.hit());
        if (host.discover() && inBlockUse() && host.current()) ACTIVE.put(player, host);
    }

    static void openCrafting(RTHostSession host, RTTarget target, IGrid grid, AEKey key) {
        var player = host.player;
        var visit = new CraftingVisit(target, grid, host.resumeState());
        var locator = MenuLocators.forPart(target.part());
        if (key == null) {
            MenuOpener.open(CraftingStatusMenu.TYPE, player, locator);
        } else {
            CraftAmountMenu.open(player, locator, key, key.getAmountPerUnit());
        }
        if (visit.owns(player.containerMenu)) CRAFTING.put(player, visit);
    }

    public static void returnToMachine(ServerPlayer player, ISubMenu subMenu) {
        var menu = player.containerMenu;
        if (menu != subMenu) return;
        var visit = CRAFTING.remove(player);
        finishCraftingVisit(player, menu, visit != null && visit.owns(menu) ? visit : null);
    }

    private static void finishCraftingVisit(ServerPlayer player, AbstractContainerMenu menu, CraftingVisit visit) {
        if (player.hasDisconnected() || player.containerMenu != menu) return;
        if (visit != null && menu.getCarried().isEmpty()) {
            try {
                var target = visit.target();
                if (target.validMachine(player) && player.containerMenu == menu && menu.getCarried().isEmpty()) {
                    target.reopen(player);
                    var session = ACTIVE.get(player);
                    if (session != null) session.resumedFrom(visit.resume());
                }
            } catch (RuntimeException e) {
                LOG.warn("Could not reopen the machine after leaving AE2 crafting", e);
            } finally {
                CLICKS.remove(player);
            }
        }
        if (player.containerMenu == menu && menu != player.inventoryMenu) player.closeContainer();
    }

    private static boolean inBlockUse() {
        // Forge RightClickBlock also precedes item.useOn (e.g. a held backpack).
        // Inspect only qualifying menu opens. Class and parameter types survive remapping,
        // unlike method names. Never guess from the crosshair or a delayed packet.
        return WALKER.walk(frames -> frames.anyMatch(frame -> {
            if (frame.getDeclaringClass() != BlockBehaviour.BlockStateBase.class) return false;
            var type = frame.getMethodType();
            return type.parameterCount() >= 3 && type.lastParameterType() == BlockHitResult.class;
        }));
    }

    public static void act(ServerPlayer player, RTRequest request) {
        var session = ACTIVE.get(player);
        if (session == null) return;
        try {
            session.act(request);
        } catch (RuntimeException e) {
            LOG.warn("Closing RT overlay after a failed network interaction", e);
            if (ACTIVE.remove(player, session)) session.close();
        }
    }

    public static void tick() {
        CLICKS.clear();
        // AE2 can invalidate and close its menu itself before the server post tick.
        // Wait for vanilla to finish closing before replaying the original block use.
        for (var player : List.copyOf(CRAFTING_RETURNS.keySet())) {
            var visit = CRAFTING_RETURNS.remove(player);
            if (visit != null) finishCraftingVisit(player, player.inventoryMenu, visit);
        }
        // Close events are also fired between the amount and confirmation menus.
        // Check the settled menu here so that the return target survives that transition.
        for (var player : List.copyOf(CRAFTING.keySet())) {
            var visit = CRAFTING.get(player);
            if (visit == null) continue;
            var menu = player.containerMenu;
            if (!visit.owns(menu)) {
                CRAFTING.remove(player, visit);
            } else if (!visit.valid(player) && CRAFTING.remove(player, visit)) {
                finishCraftingVisit(player, menu, visit);
            }
        }
        if (ACTIVE.isEmpty()) return;
        long now = ++tick;
        // A foreign menu may synchronously close while running its validity check.
        for (var session : List.copyOf(ACTIVE.values())) {
            if (ACTIVE.get(session.player) != session) continue;
            try {
                if (session.tick(now)) continue;
            } catch (RuntimeException e) {
                LOG.warn("Closing incompatible RT overlay, leaving the host menu open", e);
            }
            if (ACTIVE.remove(session.player, session)) session.close();
        }
    }

    public static void close(Player entity, AbstractContainerMenu menu) {
        if (entity instanceof ServerPlayer player) {
            var session = ACTIVE.get(player);
            if (session != null && session.menu == menu) end(player);

            // A user closing a valid menu should stay in the world. AE2 sets this flag
            // when the terminal part disappears while one of its crafting menus is open.
            var visit = CRAFTING.get(player);
            if (visit != null && visit.owns(menu) && menu instanceof AEBaseMenu aeMenu
                    && !aeMenu.isValidMenu() && !visit.valid(player) && CRAFTING.remove(player, visit)) {
                CRAFTING_RETURNS.put(player, visit);
            }
        }
    }

    public static void logout(Player entity) {
        if (entity instanceof ServerPlayer player) {
            CLICKS.remove(player);
            CRAFTING.remove(player);
            CRAFTING_RETURNS.remove(player);
            end(player);
        }
    }

    private static void end(ServerPlayer player) {
        var session = ACTIVE.remove(player);
        if (session != null) session.close();
    }

    static RTInventory subscribe(IGrid grid) {
        return INVENTORIES.computeIfAbsent(grid, ignored -> new RTInventory()).retain();
    }

    static void unsubscribe(IGrid grid, RTInventory inventory) {
        if (inventory.release()) INVENTORIES.remove(grid, inventory);
    }

    public static void stop() {
        CLICKS.clear();
        CRAFTING.clear();
        CRAFTING_RETURNS.clear();
        ACTIVE.clear();
        INVENTORIES.clear();
    }
}
