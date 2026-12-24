package me.myogoo.reverseterminal.part;

import appeng.api.parts.PartHelper;
import appeng.api.util.IConfigManager;
import appeng.menu.implementations.UpgradeableMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.phys.Vec3;

public final class RTUpgradeMenu extends UpgradeableMenu<ReverseTerminalPart> {
    RTUpgradeMenu(MenuType<RTUpgradeMenu> type, int id, Inventory inventory, ReverseTerminalPart part) {
        super(type, id, inventory, part);
    }

    @Override
    protected void loadSettingsFromHost(IConfigManager config) {
        // RT only hosts upgrade cards. There are no redstone or filter settings.
    }

    @Override
    public boolean stillValid(Player player) {
        if (!super.stillValid(player)) return false;
        if (!(player instanceof ServerPlayer)) return true;

        var part = getHost();
        var level = player.level();
        var position = part.getBlockEntity().getBlockPos();
        var side = part.getSide();
        return side != null && part.getLevel() == level && level.hasChunkAt(position)
                && player.distanceToSqr(Vec3.atCenterOf(position)) <= 64 && level.mayInteract(player, position)
                && PartHelper.getPart(level, position, side) == part;
    }
}
