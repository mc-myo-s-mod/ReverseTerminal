package me.myogoo.reverseterminal.client;

import java.lang.ref.WeakReference;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "reverseterminal", value = Dist.CLIENT)
public final class RTClientEvents {
    private static WeakReference<EditBox> composing = new WeakReference<>(null);

    static boolean hasComposition(EditBox field) {
        return field.isFocused() && composing.get() == field;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPreedit(ScreenEvent.Preedit.Pre event) {
        var field = RTOverlay.editing(event.getScreen());
        if (field != null) {
            var preedit = event.getPreeditEvent();
            composing = new WeakReference<>(preedit == null ? null : field);
            field.preeditUpdated(preedit);
            event.setCanceled(true);
        } else {
            composing.clear();
        }
    }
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
    public static void onInventoryDeposit(ScreenEvent.MouseButtonPressed.Pre event) {
        var input = event.getMouseButtonEvent();
        boolean altOnly = input.hasAltDown() && !input.hasShiftDown() && !input.hasControlDownWithQuirk();
        if (RTInventoryClicks.press(event.getScreen(), event.getMouseX(), event.getMouseY(), event.getButton(), altOnly)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInventoryDepositDrag(ScreenEvent.MouseDragged.Pre event) {
        var client = Minecraft.getInstance();
        boolean altOnly = client.hasAltDown() && !client.hasShiftDown() && !client.hasControlDown();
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
