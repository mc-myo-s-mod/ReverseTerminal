package me.myogoo.reverseterminal.part;

import appeng.api.parts.IPartItem;
import appeng.api.storage.ILinkStatus;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import appeng.api.parts.IPartModel;
import appeng.parts.PartModel;
import me.myogoo.reverseterminal.ReverseTerminal;
import net.minecraft.resources.ResourceLocation;

public final class ReverseTerminalPart extends ReverseTerminalPartBase {
    static final ResourceLocation BASE_MODEL = model("base");
    static final ResourceLocation ACTIVE_MODEL = model("active");
    static final ResourceLocation POWERED_MODEL = model("powered");
    static final ResourceLocation UNPOWERED_MODEL = model("unpowered");

    private static final IPartModel ACTIVE = new PartModel(BASE_MODEL, ACTIVE_MODEL);
    private static final IPartModel POWERED = new PartModel(BASE_MODEL, POWERED_MODEL);
    private static final IPartModel UNPOWERED = new PartModel(BASE_MODEL, UNPOWERED_MODEL);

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
    public void readFromNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.readFromNBT(data, registries);
        loadMinimized(data.getBoolean(MINIMIZED_TAG));
    }

    @Override
    public void writeToNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.writeToNBT(data, registries);
        if (minimized()) data.putBoolean(MINIMIZED_TAG, true);
    }

    @Override
    public IPartModel getStaticModels() {
        if (isActive()) {
            return ACTIVE;
        }
        return isPowered() ? POWERED : UNPOWERED;
    }

    private static ResourceLocation model(String name) {
        return ResourceLocation.fromNamespaceAndPath(ReverseTerminal.MOD_ID, "part/reverse_terminal_" + name);
    }
}
