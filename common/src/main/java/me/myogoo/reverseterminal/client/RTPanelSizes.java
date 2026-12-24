package me.myogoo.reverseterminal.client;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** Client-local preferred sizes. Layout may temporarily display fewer rows or columns. */
final class RTPanelSizes {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "reverseterminal-panel-sizes.json";

    record Size(int columns, int rows) {
        boolean valid() {
            return columns >= RTPanelConfig.MIN_COLUMNS && columns <= RTPanelConfig.MAX_DIMENSION
                    && rows >= RTPanelConfig.MIN_ROWS && rows <= RTPanelConfig.MAX_DIMENSION;
        }
    }

    private RTPanelSizes() {}

    static Size get(String key) {
        return key == null ? null : Local.STORE.get(key);
    }

    static void set(String key, Size size) {
        if (key != null) Local.STORE.set(key, size);
    }

    static void reset(String key) {
        if (key != null) Local.STORE.reset(key);
    }

    private static final class Local {
        private static final Store STORE = new Store(RTPanelConfigPlatform.configDirectory().resolve(FILE_NAME));
    }

    static final class Store {
        private final Path path;
        private final Map<String, Size> sizes = new TreeMap<>();

        Store(Path path) {
            this.path = path;
            try (var reader = Files.newBufferedReader(path)) {
                var json = JsonParser.parseReader(reader);
                if (json.isJsonObject()) {
                    for (var entry : json.getAsJsonObject().entrySet()) {
                        var size = decode(entry.getValue());
                        if (size != null) sizes.put(entry.getKey(), size);
                    }
                }
            } catch (NoSuchFileException ignored) {
                // No preferred sizes have been saved yet.
            } catch (IOException | JsonParseException error) {
                LOGGER.warn("Cannot read Reverse Terminal panel sizes from {}", path, error);
            }
        }

        Size get(String key) {
            return key == null ? null : sizes.get(key);
        }

        void set(String key, Size size) {
            if (key == null || size == null || !size.valid() || size.equals(sizes.get(key))) return;
            sizes.put(key, size);
            save();
        }

        void reset(String key) {
            if (key != null && sizes.remove(key) != null) save();
        }

        private void save() {
            var json = new JsonObject();
            sizes.forEach((key, size) -> {
                var value = new JsonObject();
                value.addProperty("columns", size.columns());
                value.addProperty("rows", size.rows());
                json.add(key, value);
            });
            Path temporary = null;
            try {
                Files.createDirectories(path.getParent());
                temporary = Files.createTempFile(path.getParent(), FILE_NAME, ".tmp");
                try (var writer = Files.newBufferedWriter(temporary)) {
                    GSON.toJson(json, writer);
                    writer.newLine();
                }
                try {
                    Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException | JsonParseException error) {
                LOGGER.warn("Cannot save Reverse Terminal panel sizes to {}", path, error);
                if (temporary != null) {
                    try {
                        Files.deleteIfExists(temporary);
                    } catch (IOException cleanupError) {
                        LOGGER.debug("Cannot remove temporary panel sizes file {}", temporary, cleanupError);
                    }
                }
            }
        }

        private static Size decode(JsonElement value) {
            if (!value.isJsonObject()) return null;
            var object = value.getAsJsonObject();
            try {
                int columns = RTPanelConfig.restoreColumns(readDimension(object, "columns"));
                var size = new Size(columns, readDimension(object, "rows"));
                return size.valid() ? size : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        private static int readDimension(JsonObject object, String name) {
            var value = object.get(name);
            if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return 0;
            return Integer.parseInt(value.getAsString());
        }
    }
}
