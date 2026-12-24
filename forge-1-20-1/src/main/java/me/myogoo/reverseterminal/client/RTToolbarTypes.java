package me.myogoo.reverseterminal.client;

import java.util.List;
import java.util.function.BooleanSupplier;

import appeng.api.config.Settings;
import appeng.api.config.TypeFilter;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.SettingToggleButton;

final class RTToolbarTypes {
    static final int PITCH = 20;
    static final int ANCHOR_X = 0;
    static final int FOOTPRINT_WIDTH = 22;
    private final SettingToggleButton<TypeFilter> button;

    RTToolbarTypes(RTSortSource sort, Runnable refreshView, BooleanSupplier backwards, Runnable openOptions,
            Runnable closeOptions) {
        button = new SettingToggleButton<>(Settings.TYPE_FILTER, sort.getTypeFilter(), (pressed, ignored) -> {
            TypeFilter next = pressed.getNextValue(backwards.getAsBoolean());
            pressed.set(next);
            sort.setTypeFilter(next);
            refreshView.run();
            closeOptions.run();
        });
    }

    IconButton button() {
        return button;
    }

    List<RTToolbar.Option> options() {
        return List.of();
    }
}
