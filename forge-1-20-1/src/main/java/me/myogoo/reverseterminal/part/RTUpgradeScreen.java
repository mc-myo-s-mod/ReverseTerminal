package me.myogoo.reverseterminal.part;

import java.util.List;

import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.client.gui.Icon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import appeng.init.client.InitScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "reverseterminal", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RTUpgradeScreen extends UpgradeableScreen<RTUpgradeMenu> {
    private static final List<SlotSemantic> PLAYER_SLOTS = List.of(SlotSemantics.PLAYER_INVENTORY,
            SlotSemantics.PLAYER_HOTBAR);

    private RTUpgradeScreen(RTUpgradeMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event) {
        event.enqueueWork(() -> InitScreens.register(RTUpgrades.MENU.get(), RTUpgradeScreen::new,
                "/screens/reverseterminal/part_upgrades.json"));
    }

    @Override
    public void drawBG(GuiGraphics graphics, int x, int y, int mouseX, int mouseY, float time) {
        super.drawBG(graphics, x, y, mouseX, mouseY, time);
        for (var semantic : PLAYER_SLOTS) {
            for (var slot : menu.getSlots(semantic)) {
                Icon.SLOT_BACKGROUND.getBlitter().dest(x + slot.x - 1, y + slot.y - 1).blit(graphics);
            }
        }
    }
}
