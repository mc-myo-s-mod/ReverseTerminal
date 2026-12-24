package me.myogoo.reverseterminal.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import me.myogoo.reverseterminal.client.RTPanelSizes.Size;
import me.myogoo.reverseterminal.client.RTPanelSizes.Store;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class RTPanelSizesTest {
    private static final String BARREL = "minecraft:generic_9x3";
    private static final String MEKANISM = "mekanism:enrichment_chamber";

    @TempDir
    Path config;

    @Test
    void reloadRestoresEachMenuAndResetClearsOnlyItsOwnSize() {
        var file = config.resolve("sizes.json");
        var store = new Store(file);
        store.set(BARREL, new Size(9, 7));
        store.set(MEKANISM, new Size(7, 5));

        store = new Store(file);
        assertEquals(new Size(9, 7), store.get(BARREL));
        assertEquals(new Size(7, 5), store.get(MEKANISM));
        store.reset(BARREL);

        store = new Store(file);
        assertNull(store.get(BARREL));
        assertEquals(new Size(7, 5), store.get(MEKANISM));
    }

    @Test
    void onlyChangedPreferredSizesWriteToDisk() throws IOException {
        var file = config.resolve("sizes.json");
        var store = new Store(file);
        store.set(null, new Size(7, 5));
        store.set(MEKANISM, new Size(0, 5));
        store.reset(BARREL);
        assertFalse(Files.exists(file));

        store.set(MEKANISM, new Size(7, 5));
        Files.setLastModifiedTime(file, FileTime.fromMillis(100000));
        var timestamp = Files.getLastModifiedTime(file);
        store.set(MEKANISM, new Size(7, 5));
        store.reset(BARREL);
        assertEquals(timestamp, Files.getLastModifiedTime(file));
    }

    @Test
    void threeColumnPreferencesKeepTheirHeightWithoutRewritingTheFile() throws IOException {
        var file = config.resolve("sizes.json");
        var raw = """
                {
                  "minecraft:generic_9x3": {"columns": 3, "rows": 7},
                  "mod:too_small": {"columns": 2, "rows": 5}
                }
                """;
        Files.writeString(file, raw);
        var store = new Store(file);
        assertEquals(new Size(RTPanelConfig.MIN_COLUMNS, 7), store.get(BARREL));
        assertNull(store.get("mod:too_small"));
        assertEquals(raw, Files.readString(file));
    }

    @Test
    void invalidEntriesDoNotOverwriteValidSavedSizes() throws IOException {
        var file = config.resolve("sizes.json");
        var raw = """
                {
                  "minecraft:generic_9x3": {"columns": 30, "rows": 20},
                  "mod:fractional": {"columns": 4.5, "rows": 5},
                  "mod:out_of_range": {"columns": 999, "rows": 5},
                  "mod:not_a_size": false,
                  "mod:missing": {"columns": 7},
                  "mod:string": {"columns": 7, "rows": "5"}
                }
                """;
        Files.writeString(file, raw);
        var store = new Store(file);
        assertEquals(new Size(30, 20), store.get(BARREL));
        assertNull(store.get("mod:fractional"));
        assertNull(store.get("mod:out_of_range"));
        assertNull(store.get("mod:not_a_size"));
        assertNull(store.get("mod:missing"));
        assertNull(store.get("mod:string"));
        assertEquals(raw, Files.readString(file));
    }

    @Test
    void malformedFileFallsBackToNoPreferredSizes() throws IOException {
        var file = config.resolve("sizes.json");
        var corrupt = "{\"minecraft:generic_9x3\":";
        Files.writeString(file, corrupt);
        var store = new Store(file);
        assertNull(store.get(BARREL));
        assertEquals(corrupt, Files.readString(file));
    }
}
