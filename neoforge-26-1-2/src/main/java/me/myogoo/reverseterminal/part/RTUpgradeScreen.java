package me.myogoo.reverseterminal.part;

import java.util.List;

import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.util.Icon;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import appeng.client.InitScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = "reverseterminal", value = Dist.CLIENT)
public final class RTUpgradeScreen extends UpgradeableScreen<RTUpgradeMenu> {
    private static final List<SlotSemantic> PLAYER_SLOTS = List.of(SlotSemantics.PLAYER_INVENTORY,
            SlotSemantics.PLAYER_HOTBAR);

    private RTUpgradeScreen(RTUpgradeMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        InitScreens.register(event, RTUpgrades.MENU.get(), RTUpgradeScreen::new,
                "/screens/reverseterminal/part_upgrades.json");
    }

    @Override
    public void drawBG(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float time) {
        super.drawBG(graphics, x, y, mouseX, mouseY, time);
        for (var semantic : PLAYER_SLOTS) {
            for (var slot : menu.getSlots(semantic)) {
                Blitter.icon(Icon.SLOT_BACKGROUND).dest(x + slot.x - 1, y + slot.y - 1).blit(graphics);
            }
        }
    }
}
