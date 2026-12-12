package de.aetherion.core.api;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * No packet rewriter may deep-clone a ProtocolLib packet (live bug 2026-12-11): the deep clone copies the open-window
 * packet's MenuType into an object that is not the registry's entry, and the encoder kicks the player ("Can't find id
 * for MenuType"). ui-probe has no ProtocolLib, so only this guard and a live server catch it. Use shallowClone().
 */
class PacketCloneGuardTest {

    private static Path sources() {
        Path here = Path.of("src/main/java");
        return Files.isDirectory(here) ? here : Path.of("AetherionCore/src/main/java");
    }

    @Test
    void noPacketIsDeepCloned() throws IOException {
        List<String> found;
        try (Stream<Path> files = Files.walk(sources())) {
            found = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> {
                        try {
                            return Files.readString(p, StandardCharsets.UTF_8).contains(".deepClone()");
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .map(Path::toString)
                    .collect(Collectors.toList());
        }
        assertTrue(found.isEmpty(), "deepClone() of a packet in " + found);
    }
}
