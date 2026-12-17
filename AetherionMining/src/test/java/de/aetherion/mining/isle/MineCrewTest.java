package de.aetherion.mining.isle;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The crew at the faces: every member complete, the Shabby Mine's five without jar defaults, with our own sounds, and
 * looking like miners.
 */
class MineCrewTest {

    private static final Set<String> SHABBY = Set.of("treve", "senara", "kitto", "jago", "bryn");

    @Test
    void idsAreUniqueAndLowercase() {
        Set<String> seen = new HashSet<>();
        for (MineCrew.Member member : MineCrew.ALL) {
            assertTrue(seen.add(member.id()), "twice: " + member.id());
            assertEquals(member.id().toLowerCase(java.util.Locale.ROOT), member.id());
            assertTrue(MineCrew.isMember(member.id()));
        }
        assertTrue(seen.containsAll(SHABBY));
    }

    @Test
    void everyLineHasEnglishAndGerman() {
        for (MineCrew.Member member : MineCrew.ALL) {
            assertTrue(member.greets().length >= 3, member.id() + ": greets");
            assertTrue(member.talks().length >= 4, member.id() + ": talks");
            for (String[][] lines : new String[][][] {member.greets(), member.talks()}) {
                for (String[] line : lines) {
                    assertEquals(2, line.length, member.id() + ": a line is {en, de}");
                    assertFalse(line[0].isBlank() || line[1].isBlank(), member.id() + ": empty line");
                    assertFalse(line[0].equals(line[1]), member.id() + ": not translated: " + line[0]);
                }
            }
        }
    }

    @Test
    void everySkinIsInTheJar() throws Exception {
        for (MineCrew.Member member : MineCrew.ALL) {
            try (InputStream in = getClass().getClassLoader().getResourceAsStream("skins/cast/" + member.skin() + ".png")) {
                assertNotNull(in, member.id() + ": skins/cast/" + member.skin() + ".png");
            }
        }
    }

    @Test
    void theShabbyCrewWorksWithOurOwnSoundsAndHasNoJarDefault() throws Exception {
        YamlConfiguration config;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            assertNotNull(in);
            config = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        for (MineCrew.Member member : MineCrew.ALL) {
            assertEquals(SHABBY.contains(member.id()), member.own(), member.id() + ": own sounds");
            if (member.own()) {
                // a default would be merged into the live config and stand the body in the rock of an older world
                assertFalse(config.contains("mine-scenes.crew." + member.id()), member.id() + ": jar default spot");
                assertFalse(config.contains("mine-scenes.crew-run." + member.id()), member.id() + ": jar default run");
            } else {
                assertTrue(config.contains("mine-scenes.crew." + member.id()), member.id() + ": isle spot");
            }
        }
        assertEquals(MineCrew.Style.CART, MineCrew.SENARA.style());
        assertEquals(MineCrew.Style.DRILL, MineCrew.JAGO.style());
        assertEquals(MineCrew.Style.SHOVEL, MineCrew.BRYN.style());
    }

    /**
     * Robb: the Shabby Mine's people should really look like miners. Each holds a pick or a shovel of their own (the
     * driller's netherite pickaxe carries the rock drill's look), and each painted skin wears a helmet (the hat layer
     * covers the top of the head) with a lit lamp on its front (a bright lens in the hat layer's front face).
     */
    @Test
    void theShabbyCrewLooksLikeMiners() throws Exception {
        Set<Material> hands = new HashSet<>();
        for (MineCrew.Member member : MineCrew.ALL) {
            if (!member.own()) {
                continue;
            }
            Material hand = member.hand();
            assertNotNull(hand, member.id() + ": a pick or a shovel in hand");
            assertTrue(hand.name().endsWith("_PICKAXE") || hand.name().endsWith("_SHOVEL"), member.id() + ": " + hand);
            assertTrue(hands.add(hand), member.id() + ": each holds something a little different");
            BufferedImage skin;
            String png = "skins/cast/" + member.skin() + ".png";
            try (InputStream in = getClass().getClassLoader().getResourceAsStream(png)) {
                assertNotNull(in, png);
                skin = ImageIO.read(in);
            }
            for (int x = 40; x < 48; x++) {
                for (int y = 0; y < 8; y++) {
                    assertEquals(255, skin.getRGB(x, y) >>> 24, member.id() + ": the helmet's top at " + x + "," + y);
                }
            }
            boolean lamp = false;
            for (int x = 40; x < 48 && !lamp; x++) {
                for (int y = 8; y < 12 && !lamp; y++) {
                    int argb = skin.getRGB(x, y);
                    lamp = argb >>> 24 == 255 && (argb >> 16 & 0xff) >= 230 && (argb >> 8 & 0xff) >= 200;
                }
            }
            assertTrue(lamp, member.id() + ": the lamp on the helmet");
        }
        assertEquals(SHABBY.size(), hands.size());
        assertEquals(MineCrew.Style.DRILL, MineCrew.JAGO.style());
        assertEquals(Material.NETHERITE_PICKAXE, MineCrew.JAGO.hand(), "the rock drill's look: a netherite pickaxe");
        assertEquals(Material.MINECART, MineCrew.SENARA.tool(), "the hauler's badge stays her cart");
    }

    @Test
    void everyOwnSoundTheCrewPlaysIsInThePack() throws Exception {
        String source = Files.readString(Path.of("src/main/java/de/aetherion/mining/isle/MineCrew.java"));
        Path sounds = Path.of("../AetherionItems/resourcepack/assets/aetherion/sounds_lullvane.json");
        if (!Files.exists(sounds)) {
            return;     // a module checked out alone
        }
        String pack = Files.readString(sounds);
        Matcher m = Pattern.compile("\"(mine\\.[a-z_]+)\"").matcher(source);
        int found = 0;
        while (m.find()) {
            found++;
            assertTrue(pack.contains("\"" + m.group(1) + "\""), "not in sounds_lullvane.json: " + m.group(1));
        }
        assertTrue(found >= 5, "the crew's own sounds");
    }
}
