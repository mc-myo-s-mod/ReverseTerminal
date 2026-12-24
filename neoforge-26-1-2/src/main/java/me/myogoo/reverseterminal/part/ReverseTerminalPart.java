package me.myogoo.reverseterminal.part;

import appeng.api.parts.IPartItem;
import appeng.api.storage.ILinkStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class ReverseTerminalPart extends ReverseTerminalPartBase {
    public ReverseTerminalPart(IPartItem<?> item) {
        super(item);
    }

    @Override
    public ILinkStatus getLinkStatus() {
        return ILinkStatus.ofManagedNode(getMainNode());
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        return openUpgrades(player);
    }
}
