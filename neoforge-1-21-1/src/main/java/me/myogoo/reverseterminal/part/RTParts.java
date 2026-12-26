package me.myogoo.reverseterminal.part;

import appeng.api.ids.AECreativeTabIds;
import appeng.api.parts.PartModels;
import appeng.items.materials.UpgradeCardItem;
import appeng.items.parts.PartItem;
import me.myogoo.reverseterminal.ReverseTerminal;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RTParts {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ReverseTerminal.MOD_ID);
    public static final DeferredItem<PartItem<ReverseTerminalPart>> REVERSE_TERMINAL =
            ITEMS.registerItem("reverse_terminal",
                    properties -> new PartItem<>(properties, ReverseTerminalPart.class, ReverseTerminalPart::new));
    public static final DeferredItem<UpgradeCardItem> REVERSE_TERMINAL_CARD =
            ITEMS.registerItem("reverse_terminal_card", UpgradeCardItem::new);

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
