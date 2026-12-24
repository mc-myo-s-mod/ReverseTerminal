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
    private static final RTSortSource SORT = RTSortSource.INSTANCE;
    private final IconButton button;

    RTToolbarTypes(BooleanSupplier backwards, Runnable openOptions, Runnable closeOptions) {
        button = new RTTypeSelectionIcon(() -> {
            if (backwards.getAsBoolean() || RTTypeSelectionIcon.shiftDown()) {
                cycle();
                closeOptions.run();
            } else {
                openOptions.run();
            }
        });
    }

    IconButton button() {
        return button;
    }

    static List<Component> tooltip() {
        var selected = SORT.getSortKeyTypes().stream()
                .map(key -> key.getDescription().getString()).sorted().collect(Collectors.joining(", "));
        return List.of(ButtonToolTips.TypeFilter.text(), Component.literal(selected));
    }

    private static void cycle() {
        var all = allTypes();
        var selected = SORT.getSortKeyTypes();
        int index = selected.size() == 1 ? all.indexOf(selected.iterator().next()) + 1
                : selected.size() == all.size() ? 0 : all.size();
        SORT.setKeyTypes(index < all.size() ? Set.of(all.get(index)) : Set.copyOf(all));
        RTClientState.refreshView();
    }

    List<RTToolbar.Option> options() {
        var selected = SORT.getSortKeyTypes();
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

    private static void toggle(AEKeyType key) {
        var next = new HashSet<>(SORT.getSortKeyTypes());
        if (!next.remove(key)) {
            next.add(key);
        } else if (next.isEmpty()) {
            return;
        }
        SORT.setKeyTypes(next);
        RTClientState.refreshView();
    }
}
