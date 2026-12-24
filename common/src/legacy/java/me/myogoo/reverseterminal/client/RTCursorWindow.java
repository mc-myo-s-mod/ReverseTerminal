package me.myogoo.reverseterminal.client;

import com.mojang.blaze3d.platform.Window;

final class RTCursorWindow {
    private RTCursorWindow() {
    }

    static long handle(Window window) {
        return window.getWindow();
    }
}
