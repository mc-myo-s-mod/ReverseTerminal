package me.myogoo.reverseterminal.part;

import java.util.function.Supplier;

import appeng.api.networking.ticking.TickingRequest;
import appeng.api.upgrades.Upgrades;
import appeng.core.AppEng;
import appeng.menu.implementations.MenuTypeBuilder;
import me.myogoo.reverseterminal.server.RTWireless;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;

public final class RTUpgrades {
    private static final String NAME = "reverseterminal_part_upgrades";
    private static final ResourceLocation CARD_ID = ResourceLocation.fromNamespaceAndPath("appflux", "induction_card");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU,
            AppEng.MOD_ID);
    static final Supplier<MenuType<RTUpgradeMenu>> MENU = MENUS.register(NAME,
            () -> MenuTypeBuilder.create(RTUpgradeMenu::new, ReverseTerminalPart.class)
                    .withMenuTitle(part -> Component.translatable("item.reverseterminal.reverse_terminal"))
                    .build(NAME));

    private RTUpgrades() {
    }

    static TickingRequest tickRequest() {
        return new TickingRequest(5, 5, false, false);
    }

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(RTUpgrades::setup);
    }

    @Nullable
    static Item card() {
        if (!ModList.get().isLoaded("appflux")) return null;
        return BuiltInRegistries.ITEM.getOptional(CARD_ID).orElse(null);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ModList.get().isLoaded("ae2wtlib")) RTWireless.setup(RTParts.REVERSE_TERMINAL_CARD.get());
            var item = card();
            if (item != null) Upgrades.add(item, RTParts.REVERSE_TERMINAL.get(), 1);
        });
    }
}
