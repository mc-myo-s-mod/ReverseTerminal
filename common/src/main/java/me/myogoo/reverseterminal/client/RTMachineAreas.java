package me.myogoo.reverseterminal.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import com.mojang.logging.LogUtils;

import me.myogoo.myotus.api.client.PanelRect;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;

/** Extra areas drawn by a machine outside its ordinary slots and screen widgets. */
final class RTMachineAreas {
    private final List<Reader> readers = new ArrayList<>();

    RTMachineAreas(Screen screen) {
        register("sophisticatedcore", () -> Sophisticated.reader(screen));
        register("cofh_core", () -> RTClientPlatform.cofhReader(screen));
    }

    private void register(String modId, Supplier<BiConsumer<Screen, Set<PanelRect>>> factory) {
        if (!RTClientPlatform.loaded(modId)) return;
        try {
            var reader = factory.get();
            if (reader != null) readers.add(new Reader(modId, reader));
        } catch (LinkageError e) {
            LogUtils.getLogger().debug("Ignoring incompatible machine areas from {}", modId, e);
        }
    }

    void collect(Screen screen, Set<PanelRect> result) {
        var iterator = readers.iterator();
        while (iterator.hasNext()) {
            var reader = iterator.next();
            try {
                reader.action().accept(screen, result);
            } catch (RuntimeException | LinkageError e) {
                iterator.remove();
                LogUtils.getLogger().debug("Ignoring incompatible machine areas from {}", reader.modId(), e);
            }
        }
    }

    static void add(Set<PanelRect> result, Rect2i area) {
        if (area != null && area.getWidth() > 0 && area.getHeight() > 0) {
            result.add(new PanelRect(area.getX(), area.getY(), area.getWidth(), area.getHeight()));
        }
    }

    private record Reader(String modId, BiConsumer<Screen, Set<PanelRect>> action) {}

    /** Loads only after checking that SophisticatedCore is present. */
    private static final class Sophisticated {
        private static BiConsumer<Screen, Set<PanelRect>> reader(Screen screen) {
            return screen instanceof StorageScreenBase<?> ? Sophisticated::collect : null;
        }

        private static void collect(Screen screen, Set<PanelRect> result) {
            if (!(screen instanceof StorageScreenBase<?> storage)) return;
            storage.getUpgradeSlotsRectangle().ifPresent(area -> add(result, area));
            storage.getSortButtonsRectangle().ifPresent(area -> add(result, area));
            var settings = storage.getUpgradeSettingsControl();
            if (settings != null) {
                for (var area : settings.getTabRectangles()) add(result, area);
            }
        }
    }
}
