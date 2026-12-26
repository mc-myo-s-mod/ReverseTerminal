package me.myogoo.reverseterminal.part;

import appeng.api.ids.AECreativeTabIds;
import appeng.api.parts.PartModels;
import appeng.items.materials.UpgradeCardItem;
import appeng.items.parts.PartItem;
import me.myogoo.reverseterminal.ReverseTerminal;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class RTParts {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ReverseTerminal.MOD_ID);
    public static final RegistryObject<PartItem<ReverseTerminalPart>> REVERSE_TERMINAL =
            ITEMS.register("reverse_terminal",
                    () -> new PartItem<>(new Item.Properties(), ReverseTerminalPart.class, ReverseTerminalPart::new));
    public static final RegistryObject<UpgradeCardItem> REVERSE_TERMINAL_CARD =
            ITEMS.register("reverse_terminal_card", () -> new UpgradeCardItem(new Item.Properties()));

    private RTParts() {
    }

    public static void register(IEventBus modBus) {
        PartModels.registerModels(ReverseTerminalPart.BASE_MODEL, ReverseTerminalPart.ACTIVE_MODEL,
                ReverseTerminalPart.POWERED_MODEL, ReverseTerminalPart.UNPOWERED_MODEL);
        ITEMS.register(modBus);
        modBus.addListener(RTParts::addCreativeTabItems);
    }

    private static void addCreativeTabItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(AECreativeTabIds.MAIN)) {
            event.accept(REVERSE_TERMINAL.get());
            if (ModList.get().isLoaded("ae2wtlib")) event.accept(REVERSE_TERMINAL_CARD.get());
        }
    }
}
