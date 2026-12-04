package za.co.neroland.neropower.colony;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The Power House NeroPower ships for NeroColonies (0.8.0) under {@code data/neropower/nerocolonies/}: three
 * blueprint levels and the tending file that keeps their RTGs fuelled and marks their Battery Cells as power
 * sources. They are data only (NeroPower never depends on NeroColonies), so this test checks the contract
 * NeroColonies applies when it loads them: only {@code neropower:}, {@code nerolandcore:} and
 * {@code nerocolonies:} blocks (or air), only those namespaces as materials, at least one material, never a
 * Starter Works, {@code upgrade_to} only inside {@code neropower}, and the tending rules (buildings of its own
 * namespace, machines of its own namespace that every named building places, keep 1 to 256, reserve 0 to 100000,
 * faces up/down/side, budget 1 to 256, a power share 1 to 10000000, a line or a share on every rule); plus what
 * the generator promises (only the safe NeroPower blocks, every level holds both machine kinds, more of each per
 * level, and a lower level's machines stand on the same plot cells in the levels above).
 * {@code tools/gen_colony_blueprints.py --check} is the fuller structural check.
 */
class ColonyBlueprintsTest {

    private static final Set<String> ALLOWED = Set.of("neropower", "nerolandcore", "nerocolonies");
    private static final Set<String> AIR = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");
    private static final List<String> LEVELS = List.of("power_house_1", "power_house_2", "power_house_3");
    private static final String RTG = "neropower:radioisotope_generator";
    private static final String CELL = "neropower:battery_cell_basic";
    private static final List<String> MACHINES = List.of(RTG, CELL);
    /** The only NeroPower blocks a Power House may place: sealed, failure-free and fed with items only. */
    private static final Set<String> SAFE = Set.of(RTG, CELL, "neropower:shielding_block",
            "neropower:shielding_glass");
    private static final Set<String> FACES = Set.of("up", "down", "side");

    private static Path resources() {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (Path p = dir; p != null; p = p.getParent()) {
            Path candidate = p.resolve("common/src/main/resources");
            if (Files.isDirectory(candidate.resolve("data/neropower"))) {
                return candidate;
            }
        }
        throw new IllegalStateException("resources not found above " + dir);
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Map<String, JsonObject> blueprints() throws IOException {
        Path folder = resources().resolve("data/neropower/nerocolonies/blueprints");
        Map<String, JsonObject> out = new TreeMap<>();
        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = new ArrayList<>(list.filter(p -> p.toString().endsWith(".json")).toList());
        }
        for (Path file : files) {
            String name = file.getFileName().toString();
            out.put(name.substring(0, name.length() - 5), read(file));
        }
        return out;
    }

    private static String blockId(String state) {
        int bracket = state.indexOf('[');
        String id = (bracket < 0 ? state : state.substring(0, bracket)).trim();
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private static String namespace(String id) {
        return id.substring(0, id.indexOf(':'));
    }

    private static int width(JsonObject blueprint) {
        return blueprint.getAsJsonArray("layers").get(0).getAsJsonArray().get(0).getAsString().length();
    }

    private static int depth(JsonObject blueprint) {
        return blueprint.getAsJsonArray("layers").get(0).getAsJsonArray().size();
    }

    /** Every block-entity cell as "state@x,y,z" in plot cells: centred on X, flush with the plot's south edge. */
    private static Set<String> entityCells(JsonObject blueprint, int plotWidth, int plotDepth) {
        JsonObject palette = blueprint.getAsJsonObject("palette");
        JsonArray layers = blueprint.getAsJsonArray("layers");
        int x0 = (plotWidth - width(blueprint)) / 2;
        int z0 = plotDepth - depth(blueprint);
        Set<String> out = new HashSet<>();
        for (int y = 0; y < layers.size(); y++) {
            JsonArray rows = layers.get(y).getAsJsonArray();
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z).getAsString();
                for (int x = 0; x < row.length(); x++) {
                    String key = String.valueOf(row.charAt(x));
                    if (!palette.has(key)) {
                        continue;
                    }
                    String state = palette.get(key).getAsString();
                    if (MACHINES.contains(blockId(state))) {
                        out.add(state + "@" + (x + x0) + "," + y + "," + (z + z0));
                    }
                }
            }
        }
        return out;
    }

    private static int count(JsonObject blueprint, String block) {
        JsonObject palette = blueprint.getAsJsonObject("palette");
        int n = 0;
        for (JsonElement layer : blueprint.getAsJsonArray("layers")) {
            for (JsonElement row : layer.getAsJsonArray()) {
                for (char c : row.getAsString().toCharArray()) {
                    String key = String.valueOf(c);
                    if (palette.has(key) && block.equals(blockId(palette.get(key).getAsString()))) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    @Test
    @DisplayName("three Power House levels, each keeping NeroColonies' mod-building rules and only safe blocks")
    void pure() throws IOException {
        Map<String, JsonObject> all = blueprints();
        assertEquals(new TreeSet<>(LEVELS), all.keySet());
        for (Map.Entry<String, JsonObject> entry : all.entrySet()) {
            String id = entry.getKey();
            JsonObject json = entry.getValue();
            String stage = json.get("stage").getAsString();
            assertTrue(Set.of("settled", "growing", "thriving").contains(stage), id + " stage " + stage);
            for (Map.Entry<String, JsonElement> palette : json.getAsJsonObject("palette").entrySet()) {
                assertEquals(1, palette.getKey().length(), id + " palette key " + palette.getKey());
                String block = blockId(palette.getValue().getAsString());
                assertTrue(AIR.contains(block) || ALLOWED.contains(namespace(block)), id + " places " + block);
                if ("neropower".equals(namespace(block))) {
                    assertTrue(SAFE.contains(block), id + " places " + block + ", which is not on the safe list");
                }
            }
            JsonArray materials = json.getAsJsonArray("materials");
            assertTrue(materials != null && materials.size() > 0, id + " lists no materials");
            for (JsonElement material : materials) {
                JsonObject m = material.getAsJsonObject();
                assertTrue(m.has("item") && !m.has("tag"), id + " material " + m);
                assertTrue(ALLOWED.contains(namespace(m.get("item").getAsString())), id + " material " + m);
                assertTrue(m.get("count").getAsInt() > 0, id + " material " + m);
            }
            int level = LEVELS.indexOf(id) + 1;
            assertEquals(level, json.get("level").getAsInt(), id + " level");
            if (level < LEVELS.size()) {
                assertEquals("neropower:" + LEVELS.get(level), json.get("upgrade_to").getAsString(), id);
            } else {
                assertFalse(json.has("upgrade_to"), id + " is the top level");
            }
        }
    }

    @Test
    @DisplayName("every level has a full floor, fits NeroColonies' default limits, never shrinks and has a name")
    void shapeAndNames() throws IOException {
        JsonObject lang = read(resources().resolve("assets/neropower/lang/en_us.json"));
        Map<String, JsonObject> all = blueprints();
        int width = 0;
        int depth = 0;
        for (String id : LEVELS) {
            JsonObject json = all.get(id);
            assertNotNull(json, id);
            String name = json.get("name").getAsString();
            assertEquals("blueprint.neropower." + id, name);
            assertTrue(lang.has(name), "en_us has no " + name);
            JsonObject palette = json.getAsJsonObject("palette");
            JsonArray layers = json.getAsJsonArray("layers");
            assertTrue(layers.size() <= 40, id + " is " + layers.size() + " high");
            JsonArray floor = layers.get(0).getAsJsonArray();
            assertTrue(floor.size() <= 32, id + " is " + floor.size() + " deep");
            for (JsonElement row : floor) {
                String cells = row.getAsString();
                assertTrue(cells.length() <= 32, id + " is " + cells.length() + " wide");
                for (char c : cells.toCharArray()) {
                    String key = String.valueOf(c);
                    assertTrue(palette.has(key) && !AIR.contains(blockId(palette.get(key).getAsString())),
                            id + " has a hole in its floor");
                }
            }
            assertTrue(width(json) >= width && depth(json) >= depth, id + " shrinks");
            width = width(json);
            depth = depth(json);
        }
    }

    @Test
    @DisplayName("every level holds RTGs and Battery Cells, more each level, and keeps the ones below in place")
    void machinesGrowAndStay() throws IOException {
        Map<String, JsonObject> all = blueprints();
        JsonObject top = all.get(LEVELS.get(LEVELS.size() - 1));
        int plotWidth = width(top);
        int plotDepth = depth(top);
        for (int i = 0; i < LEVELS.size(); i++) {
            JsonObject level = all.get(LEVELS.get(i));
            for (String machine : MACHINES) {
                assertTrue(count(level, machine) > 0, LEVELS.get(i) + " has no " + machine);
                if (i > 0) {
                    assertTrue(count(level, machine) > count(all.get(LEVELS.get(i - 1)), machine),
                            LEVELS.get(i) + " adds no " + machine);
                }
            }
            for (int j = i + 1; j < LEVELS.size(); j++) {
                Set<String> lower = entityCells(level, plotWidth, plotDepth);
                Set<String> upper = entityCells(all.get(LEVELS.get(j)), plotWidth, plotDepth);
                assertTrue(upper.containsAll(lower), LEVELS.get(i) + "'s machines move in " + LEVELS.get(j));
            }
        }
    }

    @Test
    @DisplayName("the tending file fuels the RTGs, shares the cells' power, and names only blocks every level places")
    void tending() throws IOException {
        Map<String, JsonObject> all = blueprints();
        JsonObject file = read(resources().resolve("data/neropower/nerocolonies/tending/power_house.json"));
        List<String> buildings = new ArrayList<>();
        for (JsonElement b : file.getAsJsonArray("buildings")) {
            buildings.add(b.getAsString());
        }
        assertEquals(LEVELS.stream().map(id -> "neropower:" + id).toList(), buildings);
        List<String> blocks = new ArrayList<>();
        List<String> powerSources = new ArrayList<>();
        for (JsonElement element : file.getAsJsonArray("machines")) {
            JsonObject rule = element.getAsJsonObject();
            String block = rule.get("block").getAsString();
            blocks.add(block);
            assertEquals("neropower", namespace(block), block);
            for (String id : LEVELS) {
                assertTrue(count(all.get(id), block) > 0, id + " does not place " + block);
            }
            int lines = 0;
            for (String kind : List.of("inputs", "fuel")) {
                if (!rule.has(kind)) {
                    continue;
                }
                for (JsonElement line : rule.getAsJsonArray(kind)) {
                    JsonObject stock = line.getAsJsonObject();
                    lines++;
                    assertTrue(stock.has("item") != stock.has("tag"), block + " line " + stock);
                    int keep = stock.get("keep").getAsInt();
                    int reserve = stock.has("reserve") ? stock.get("reserve").getAsInt() : 0;
                    assertTrue(keep >= 1 && keep <= 256, block + " keep " + keep);
                    assertTrue(reserve >= 0 && reserve <= 100_000, block + " reserve " + reserve);
                    if (stock.has("face")) {
                        assertTrue(FACES.contains(stock.get("face").getAsString()), block + " face " + stock);
                    }
                }
            }
            if (rule.has("outputs")) {
                lines += rule.getAsJsonArray("outputs").size();
            }
            if (rule.has("power")) {
                long share = rule.getAsJsonObject("power").get("share").getAsLong();
                assertTrue(share >= 1 && share <= 10_000_000L, block + " share " + share);
                powerSources.add(block);
            }
            assertTrue(lines > 0 || rule.has("power"), block + " has no line and no power");
            if (rule.has("output_face")) {
                assertTrue(FACES.contains(rule.get("output_face").getAsString()), block + " output face");
            }
            int budget = rule.has("budget") ? rule.get("budget").getAsInt() : 16;
            assertTrue(budget >= 1 && budget <= 256, block + " budget " + budget);
        }
        assertEquals(MACHINES.stream().sorted().toList(), blocks.stream().sorted().toList());
        assertEquals(List.of(CELL), powerSources, "only the Battery Cells share power");
    }
}
