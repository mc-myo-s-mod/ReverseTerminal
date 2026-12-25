package me.myogoo.reverseterminal.part;

import appeng.api.parts.IPartItem;
import appeng.api.storage.ILinkStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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

    @Override
    public void readFromNBT(ValueInput data) {
        super.readFromNBT(data);
        loadMinimized(data.getBooleanOr(MINIMIZED_TAG, false));
    }

    @Override
    public void writeToNBT(ValueOutput data) {
        super.writeToNBT(data);
        if (minimized()) data.putBoolean(MINIMIZED_TAG, true);
    }
}
