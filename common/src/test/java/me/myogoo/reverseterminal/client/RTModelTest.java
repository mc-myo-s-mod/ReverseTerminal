package me.myogoo.reverseterminal.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.imageio.ImageIO;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

final class RTModelTest {
    private static final List<String> STATES = List.of("active", "powered", "unpowered");

    private JsonObject loadModel(String resourcePath) throws IOException {
        try (var input = getClass().getResourceAsStream(resourcePath)) {
            assertNotNull(input, resourcePath);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void installedFrontHasOneMaterialPerPixelAndUsesAllCableShades() throws IOException {
        var base = loadModel("/assets/reverseterminal/models/part/reverse_terminal_base.json");
        for (var state : STATES) {
            var overlay = loadModel("/assets/reverseterminal/models/part/reverse_terminal_" + state + ".json");
            var layers = new ArrayList<BufferedImage>();
            var tints = new HashSet<Integer>();
            for (var model : List.of(base, overlay)) {
                for (var e : model.getAsJsonArray("elements")) {
                    var box = e.getAsJsonObject();
                    assertTrue(box.getAsJsonArray("to").get(2).getAsFloat() <= 5.05f);
                    if (box.getAsJsonArray("from").get(2).getAsFloat() != 0) continue;
                    var faces = box.getAsJsonObject("faces");
                    if (!faces.has("north")) continue;
                    var face = faces.getAsJsonObject("north");
                    var key = face.get("texture").getAsString().substring(1);
                    var path = model.getAsJsonObject("textures").get(key).getAsString().replace(":", "/textures/");
                    tints.add(face.has("tintindex") ? face.get("tintindex").getAsInt() : -1);
                    try (var texture = getClass().getResourceAsStream("/assets/" + path + ".png")) {
                        assertNotNull(texture);
                        layers.add(ImageIO.read(texture));
                    }
                }
            }
            assertEquals(Set.of(-1, 1, 2, 3), tints, "state " + state);
            // The raised face uses UV 3..13 at double resolution. Holes show the plate
            // behind the icon and overlapping opaque layers can flicker on the cable.
            for (int y = 6; y < 26; y++) {
                for (int x = 6; x < 26; x++) {
                    int opaque = 0;
                    for (var layer : layers) {
                        if ((layer.getRGB(x, y) >>> 24) != 0) opaque++;
                    }
                    assertEquals(1, opaque, state + " front at " + x + ", " + y);
                }
            }
        }
    }

    @Test
    void inventoryMeshUsesAe2TransformsAndIsCenteredInTheItemFrame() throws IOException {
        var model = loadModel("/assets/reverseterminal/models/item/reverse_terminal.json");
        assertEquals("ae2:item/part_base", model.get("parent").getAsString());
        assertFalse(model.has("display"));
        var elements = model.getAsJsonArray("elements");
        assertTrue(elements.size() > 0);
        // Installed parts lie at the edge of a cable block. The item must be centered around z=8.
        for (var e : elements) {
            var box = e.getAsJsonObject();
            assertTrue(box.getAsJsonArray("from").get(2).getAsFloat() >= 5.5f);
            assertTrue(box.getAsJsonArray("to").get(2).getAsFloat() <= 10.5f);
        }
    }

    @Test
    void cableSocketHasOneMaterialPerPixelAndTintedCore() throws IOException {
        var base = loadModel("/assets/reverseterminal/models/part/reverse_terminal_base.json");
        for (var state : STATES) {
            var overlay = loadModel("/assets/reverseterminal/models/part/reverse_terminal_" + state + ".json");
            var layers = new ArrayList<BufferedImage>();
            var tints = new HashSet<Integer>();
            for (var model : List.of(base, overlay)) {
                for (var e : model.getAsJsonArray("elements")) {
                    var box = e.getAsJsonObject();
                    if (box.getAsJsonArray("from").get(2).getAsFloat() != 4
                            || box.getAsJsonArray("to").get(2).getAsFloat() != 5) {
                        continue;
                    }
                    var faces = box.getAsJsonObject("faces");
                    if (!faces.has("south")) continue;
                    var face = faces.getAsJsonObject("south");
                    var key = face.get("texture").getAsString().substring(1);
                    var path = model.getAsJsonObject("textures").get(key).getAsString().replace(":", "/textures/");
                    tints.add(face.has("tintindex") ? face.get("tintindex").getAsInt() : -1);
                    try (var texture = getClass().getResourceAsStream("/assets/" + path + ".png")) {
                        assertNotNull(texture);
                        layers.add(ImageIO.read(texture));
                    }
                }
            }
            assertEquals(2, tints.size(), "state " + state);
            assertTrue(tints.contains(-1), "state " + state);
            for (int y = 5; y < 11; y++) {
                for (int x = 5; x < 11; x++) {
                    int opaque = 0;
                    for (var layer : layers) {
                        if ((layer.getRGB(x, y) >>> 24) != 0) opaque++;
                    }
                    assertEquals(1, opaque, state + " socket at " + x + ", " + y);
                }
            }
        }
    }

    @Test
    void activeStateAppliesLoaderSpecificFullbrightEmissiveLighting() throws IOException {
        boolean isNeoForge;
        try {
            Class.forName("net.neoforged.neoforge.common.NeoForge");
            isNeoForge = true;
        } catch (ClassNotFoundException ignored) {
            isNeoForge = false;
        }
        String expectedKey = isNeoForge ? "neoforge_data" : "forge_data";
        String forbiddenKey = isNeoForge ? "forge_data" : "neoforge_data";

        var active = loadModel("/assets/reverseterminal/models/part/reverse_terminal_active.json");
        int emissiveFaces = 0;
        var activeFrontTints = new HashSet<Integer>();
        for (var e : active.getAsJsonArray("elements")) {
            var box = e.getAsJsonObject();
            assertFalse(box.get("shade").getAsBoolean(), "active glowing element must disable directional shade");
            boolean front = box.getAsJsonArray("from").get(2).getAsFloat() == 0;
            for (var entry : box.getAsJsonObject("faces").entrySet()) {
                var face = entry.getValue().getAsJsonObject();
                assertTrue(face.has(expectedKey), "missing " + expectedKey + " on " + entry.getKey());
                assertFalse(face.has(forbiddenKey), "forbidden " + forbiddenKey + " on " + entry.getKey());
                var data = face.getAsJsonObject(expectedKey);
                assertEquals(15, data.get("block_light").getAsInt());
                assertEquals(15, data.get("sky_light").getAsInt());
                if (front && "north".equals(entry.getKey())) {
                    activeFrontTints.add(face.has("tintindex") ? face.get("tintindex").getAsInt() : -1);
                }
                emissiveFaces++;
            }
        }
        assertEquals(Set.of(-1, 1, 2, 3), activeFrontTints, "all four front layers must glow when active");
        assertTrue(emissiveFaces >= 17);

        var powered = loadModel("/assets/reverseterminal/models/part/reverse_terminal_powered.json");
        for (var e : powered.getAsJsonArray("elements")) {
            for (var entry : e.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                var face = entry.getValue().getAsJsonObject();
                assertFalse(face.has(forbiddenKey), "forbidden " + forbiddenKey + " on powered " + entry.getKey());
            }
        }

        var unpowered = loadModel("/assets/reverseterminal/models/part/reverse_terminal_unpowered.json");
        for (var e : unpowered.getAsJsonArray("elements")) {
            for (var entry : e.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                var face = entry.getValue().getAsJsonObject();
                assertFalse(face.has("forge_data"));
                assertFalse(face.has("neoforge_data"));
            }
        }
    }
}
