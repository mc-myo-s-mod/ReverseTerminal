package me.myogoo.reverseterminal.server;

import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEKey;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftAmountMenu;
import appeng.menu.me.crafting.CraftingStatusMenu;
import me.myogoo.reverseterminal.part.ReverseTerminalPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/** A physical RT is valid only while this exact part still faces the original block. */
final class RTTarget extends RTAccess {
    private final ServerPlayer player;
    private final RTMachine machine;
    private final ReverseTerminalPart part;
    private final BlockPos cable;
    private final Direction facing;

    RTTarget(ServerPlayer player, RTMachine machine, ReverseTerminalPart part, BlockPos cable, Direction side) {
        this.player = player;
        this.machine = machine;
        this.part = part;
        this.cable = cable.immutable();
        this.facing = side.getOpposite();
    }

    @Override
    ReverseTerminalPart identity() { return part; }

    @Override
    ReverseTerminalPart actionHost() { return part; }

    @Override
    boolean present() {
        var level = player.level();
        return machine.validMachine(player) && part.getSide() == facing && level.hasChunkAt(cable)
                && cable.relative(facing).equals(machine.block().getBlockPos())
                && PartHelper.getPart(level, cable, facing) == part && level.mayInteract(player, cable);
    }

    @Override
    IGrid onlineGrid() {
        if (!present()) return null;
        var node = part.getActionableNode();
        return node != null && node.isActive() ? node.getGrid() : null;
    }

    @Override
    int color() { return part.cableColor(); }

    @Override
    boolean minimized() { return part.minimized(); }

    @Override
    void setMinimized(boolean value) { part.setMinimized(value); }

    @Override
    boolean ownsCraftHost(Object host) { return host == part; }

    @Override
    void openCrafting(AEKey key) {
        var locator = MenuLocators.forPart(part);
        if (key == null) MenuOpener.open(CraftingStatusMenu.TYPE, player, locator);
        else CraftAmountMenu.open(player, locator, key, key.getAmountPerUnit());
    }
}
