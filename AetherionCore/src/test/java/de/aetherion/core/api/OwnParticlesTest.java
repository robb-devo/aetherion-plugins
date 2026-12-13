package de.aetherion.core.api;

import org.bukkit.Particle;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Robb 2026-12-13: no vanilla particles anywhere, our own effects instead. Every plugin draws through
 * {@link Vfx#particle} (our pack art), never through World/Player#spawnParticle or a Paper ParticleBuilder's spawn.
 */
class OwnParticlesTest {

    private static final Pattern VANILLA = Pattern.compile("\\.spawnParticle\\s*\\(|ParticleBuilder\\([^;]*\\)\\s*\\.spawn\\(\\)");
    /** Not part of the build (the old standalone samurai prototype) or this check's own subject. */
    private static final List<String> SKIP = List.of("SamuraiBoss", "core/api/Vfx.java");

    @Test
    void noPluginSpawnsAVanillaParticle() throws IOException {
        Path repo = Path.of("..").toAbsolutePath().normalize();
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(repo)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String rel = repo.relativize(file).toString().replace('\\', '/');
                if (!rel.endsWith(".java") || !rel.contains("/src/main/java/") || SKIP.stream().anyMatch(rel::contains)) {
                    continue;
                }
                String text = Files.readString(file);
                if (VANILLA.matcher(text).find()) {
                    found.add(rel);
                }
            }
        }
        assertTrue(found.isEmpty(), "vanilla particles spawned in " + found + ": use Vfx.particle(...) instead");
    }

    @Test
    void whatAParticleBecomes() {
        assertEquals(Vfx.Shape.GLINTS, Vfx.Shape.of(Particle.HAPPY_VILLAGER, 5, null), "growth: our green stars");
        assertEquals(Vfx.Shape.SMOKE, Vfx.Shape.of(Particle.CAMPFIRE_COSY_SMOKE, 1, null), "chimneys: rising puffs");
        assertEquals(Vfx.Shape.SMOKE, Vfx.Shape.of(Particle.LARGE_SMOKE, 8, null));
        assertEquals(Vfx.Shape.SPLASH, Vfx.Shape.of(Particle.SPLASH, 24, null), "a bite: droplets and a ring");
        assertEquals(Vfx.Shape.BUBBLES, Vfx.Shape.of(Particle.BUBBLE_COLUMN_UP, 6, null));
        assertEquals(Vfx.Shape.PETALS, Vfx.Shape.of(Particle.CHERRY_LEAVES, 3, null));
        assertEquals(Vfx.Shape.HEARTS, Vfx.Shape.of(Particle.HEART, 3, null));
        assertEquals(Vfx.Shape.DOT, Vfx.Shape.of(Particle.DUST, 1, null), "a line drawn point by point keeps its dots");
        assertEquals(Vfx.Shape.SPARK, Vfx.Shape.of(Particle.DUST, 20, null));
        assertEquals(Vfx.Shape.CHIPS, Vfx.Shape.of(Particle.BLOCK, 10, null));
        assertEquals(Vfx.Shape.BOOM, Vfx.Shape.of(Particle.EXPLOSION_EMITTER, 1, null));
        assertEquals(Vfx.Shape.SPARK, Vfx.Shape.of(Particle.CRIT, 6, null));
    }

    @Test
    void theNetDropsTheEventsThatOnlyMakeVanillaParticles() {
        for (int status : new int[] {6, 7, 18, 20, 46, 60}) {
            assertTrue(ParticleDiet.PARTICLE_EVENTS.contains((byte) status), "entity event " + status);
        }
        assertTrue(!ParticleDiet.PARTICLE_EVENTS.contains((byte) 2) && !ParticleDiet.PARTICLE_EVENTS.contains((byte) 3),
                "hurt and death stay (no particles of their own)");
        assertTrue(ParticleDiet.PARTICLE_ANIMATIONS.contains(4) && ParticleDiet.PARTICLE_ANIMATIONS.contains(5));
        assertTrue(!ParticleDiet.PARTICLE_ANIMATIONS.contains(0), "the arm swing stays");
    }
}
