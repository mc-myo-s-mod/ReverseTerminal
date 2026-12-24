package me.myogoo.reverseterminal.client;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.client.gui.widgets.IconButton;
import appeng.core.localization.ButtonToolTips;
import net.minecraft.network.chat.Component;

final class RTToolbarTypes {
    static final int PITCH = 22;
    static final int ANCHOR_X = 3;
    static final int FOOTPRINT_WIDTH = 21;
    private final RTSortSource sort;
    private final Runnable refreshView;
    private final IconButton button;

    RTToolbarTypes(RTSortSource sort, Runnable refreshView, BooleanSupplier backwards, Runnable openOptions,
            Runnable closeOptions) {
        this.sort = sort;
        this.refreshView = refreshView;
        button = new RTTypeSelectionIcon(() -> {
            if (backwards.getAsBoolean() || RTTypeSelectionIcon.shiftDown()) {
                cycle();
                closeOptions.run();
            } else {
                openOptions.run();
            }
        }, this::tooltip);
    }

    IconButton button() {
        return button;
    }

    private List<Component> tooltip() {
        var selected = sort.getSortKeyTypes().stream()
                .map(key -> key.getDescription().getString()).sorted().collect(Collectors.joining(", "));
        return List.of(ButtonToolTips.TypeFilter.text(), Component.literal(selected));
    }

    private void cycle() {
        var all = allTypes();
        var selected = sort.getSortKeyTypes();
        int index = selected.size() == 1 ? all.indexOf(selected.iterator().next()) + 1
                : selected.size() == all.size() ? 0 : all.size();
        sort.setKeyTypes(index < all.size() ? Set.of(all.get(index)) : Set.copyOf(all));
        refreshView.run();
    }

    List<RTToolbar.Option> options() {
        var selected = sort.getSortKeyTypes();
        return allTypes().stream()
                .map(key -> {
                    boolean checked = selected.contains(key);
                    return RTToolbar.checked(key.getDescription(), checked, !checked || selected.size() > 1,
                            () -> toggle(key));
                })
                .toList();
    }

    private static List<AEKeyType> allTypes() {
        return AEKeyTypes.getAll().stream().sorted(Comparator.comparingInt(AEKeyType::getRawId)).toList();
    }

    private void toggle(AEKeyType key) {
        var next = new HashSet<>(sort.getSortKeyTypes());
        if (!next.remove(key)) {
            next.add(key);
        } else if (next.isEmpty()) {
            return;
        }
        sort.setKeyTypes(next);
        refreshView.run();
    }
}
