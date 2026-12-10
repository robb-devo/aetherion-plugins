package de.aetherion.bossengine.body;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pieces and bodies that code names by hand exist in the catalogs the jar ships: the site rites
 * ({@code ExileRites}), the audience and the spoils, Caedmon's sword (Core) and the twelve shades (Items).
 * A name that is not there would show a plain block, or leave a shade in its vanilla body, without any error.
 */
class ExilePiecesTest {

    private static JsonObject read(String resource) throws Exception {
        try (InputStream in = ExilePiecesTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource + " is in the jar");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everyNamedPieceIsModelled() throws Exception {
        JsonObject blocks = read("/boss-blocks.json").getAsJsonObject("blocks");
        List<String> keys = new ArrayList<>(List.of(
                "sun/ray", "sun/crust", "sun/star", "sites/key", "sites/seal", "sites/seal@shroomlight",
                "helios/r_heart0", "nihil/fang", "nihil/eye", "saint/head",
                "saint/m_gold_block", "saint/m_ochre_froglight", "aetherion/m_shroomlight", "aetherion/m_white_stained_glass",
                "sites/sword_blade_lo", "sites/sword_blade_hi", "sites/sword_guard_l", "sites/sword_guard_r",
                "sites/sword_grip", "sites/sword_pommel"));
        for (int i = 0; i < 16; i++) {
            keys.add("helios/r_mask" + i);
        }
        for (String key : keys) {
            assertTrue(blocks.has(key), "boss-blocks.json has " + key);
        }
    }

    /**
     * What the fights throw is asked for by name and material ({@code <piece>@<material>}): every pairing the code
     * uses is sculpted, so no needle, meteor, bomb or pylon falls back to a stretched cube of the boss's matter.
     */
    @Test
    void everythingThrownIsSculpted() throws Exception {
        JsonObject blocks = read("/boss-blocks.json").getAsJsonObject("blocks");
        List<String> keys = new ArrayList<>(List.of(
                "saint/needle@iron_block", "saint/needle_eye@gold_block", "saint/bolt@iron_block",
                "unbroken/slab@bedrock", "unbroken/column@deepslate", "unbroken/column@tuff", "unbroken/column@stone",
                "unbroken/column@dirt", "unbroken/column@bedrock", "unbroken/debris@bedrock", "nihil/debris@obsidian",
                "helios/bomb@heavy_core", "helios/stud@ochre_froglight", "helios/flare@shroomlight",
                "helios/corona@orange_stained_glass", "helios/sliver@white_stained_glass", "helios/emitter@gold_block",
                "helios/pylon@gold_block", "helios/debris@white_concrete", "helios/debris@shroomlight",
                "aetherion/ember@magma_block", "aetherion/corona@orange_stained_glass", "aetherion/corona@red_stained_glass",
                "aetherion/sun@shroomlight", "aetherion/sunray@magma_block", "aetherion/sunray@shroomlight",
                "aetherion/pylon@obsidian", "aetherion/debris@crying_obsidian", "aetherion/debris@magma_block",
                "aetherion/debris@gold_block", "aetherion/debris@basalt", "aetherion/debris@orange_stained_glass"));
        for (String m : List.of("gray_concrete", "deepslate", "blackstone", "basalt")) {
            keys.add("aetherion/ash@" + m);
        }
        for (String m : List.of("deepslate_tiles", "polished_blackstone", "blackstone", "magma_block", "deepslate_bricks",
                "chiseled_polished_blackstone", "ochre_froglight")) {
            keys.add("helios/debris@" + m);
        }
        for (String m : List.of("deepslate_tiles", "blackstone", "magma_block", "chiseled_polished_blackstone")) {
            keys.add("helios/meteor@" + m);
        }
        for (String m : List.of("deepslate_tiles", "blackstone", "magma_block", "polished_deepslate")) {
            keys.add("helios/debris@" + m);
        }
        for (String key : keys) {
            assertTrue(blocks.has(key), "boss-blocks.json has " + key);
        }
        // a thrown piece has no plain name: a material nobody sculpted falls back to the boss's matter, never to
        // another material's look
        for (String plain : List.of("saint/needle", "unbroken/debris", "nihil/debris", "helios/debris", "helios/meteor",
                "aetherion/debris", "unbroken/column")) {
            assertTrue(!blocks.has(plain), plain + " has no plain look");
        }
    }

    /** Core's sword names its pieces itself (it cannot see BossEngine): they must be the catalog's names. */
    @Test
    void theSwordInTheCraterNamesRealPieces() throws Exception {
        Path sword = Path.of("..", "AetherionCore", "src", "main", "java", "de", "aetherion", "core", "exile", "HollowSword.java");
        if (!Files.isRegularFile(sword)) {
            return;     // built outside the repository
        }
        JsonObject blocks = read("/boss-blocks.json").getAsJsonObject("blocks");
        Matcher m = Pattern.compile("new Part\\(\"([a-z_/]+)\"").matcher(Files.readString(sword));
        int found = 0;
        while (m.find()) {
            found++;
            assertTrue(blocks.has(m.group(1)), "boss-blocks.json has the sword's " + m.group(1));
        }
        assertTrue(found >= 6, "the sword is made of modelled pieces");
    }

    /** Items' rifts name a body for every shade: all twelve are in the body catalog. */
    @Test
    void everyShadeOfTheRiftsHasItsBody() throws Exception {
        JsonObject bodies = read("/boss-bodies.json").getAsJsonObject("bodies");
        Path rifts = Path.of("..", "AetherionItems", "src", "main", "java", "de", "aetherion", "items", "world", "ExileRifts.java");
        List<String> named = new ArrayList<>();
        if (Files.isRegularFile(rifts)) {
            Matcher m = Pattern.compile("new Shade\\(EntityType\\.[A-Z_]+, \"(shade_[a-z]+)\"").matcher(Files.readString(rifts));
            while (m.find()) {
                named.add(m.group(1));
            }
            assertTrue(named.size() == 12, "the rifts name twelve shades, found " + named.size());
        } else {
            named.addAll(List.of("shade_sunguard", "shade_guardsman", "shade_caedmon", "shade_extra", "shade_prompter",
                    "shade_lead", "shade_watcher", "shade_novice", "shade_astronomer", "shade_gardener", "shade_brood",
                    "shade_seedling"));
        }
        for (String id : named) {
            assertTrue(bodies.has(id), "boss-bodies.json has " + id);
            assertTrue(bodies.getAsJsonObject(id).getAsJsonArray("parts").size() >= 8, id + " has its parts");
        }
    }
}
