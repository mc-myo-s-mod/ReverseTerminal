package me.myogoo.reverseterminal.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "reverseterminal", value = Dist.CLIENT)
public final class RTClientEvents {
    private RTClientEvents() {
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        RTClientState.clear();
    }

    // Myotus captures the original button. Suppress a second button pressed over a host slot.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSecondaryPress(ScreenEvent.MouseButtonPressed.Pre event) {
        if (RTOverlay.capturingPointer(event.getScreen())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        RTClickModifiers.capture(event.getButton(), event.getAction(), event.getModifiers());
    }

    @SubscribeEvent
    public static void onMouseButtonEnd(InputEvent.MouseButton.Post event) {
        RTClickModifiers.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onInventoryDeposit(ScreenEvent.MouseButtonPressed.Pre event) {
        boolean altOnly = RTClickModifiers.consume(event.getScreen());
        if (RTInventoryClicks.press(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton(), altOnly)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInventoryDepositDrag(ScreenEvent.MouseDragged.Pre event) {
        boolean altOnly = Screen.hasAltDown() && !Screen.hasShiftDown() && !Screen.hasControlDown();
        if (RTInventoryClicks.drag(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getMouseButton(), altOnly)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onInventoryDepositRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (RTInventoryClicks.release(event.getScreen(), event.getButton())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onInitialEscape(ScreenEvent.KeyPressed.Pre event) {
        if (RTOverlay.capturingPointer(event.getScreen())
                || RTOverlay.dismissInitialSearch(event.getScreen(), event.getKeyCode())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        RTCraftingCursor.initialized(event.getScreen());
        RTOverlay.attach(event.getScreen());
    }

    @SubscribeEvent
    public static void onClosing(ScreenEvent.Closing event) {
        RTInventoryClicks.clear(event.getScreen());
        RTCraftingCursor.closing(event.getScreen());
    }
}
