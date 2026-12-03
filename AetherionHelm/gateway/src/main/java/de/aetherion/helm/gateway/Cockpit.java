package de.aetherion.helm.gateway;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

/**
 * The private lists of the Lullvane cockpit (roadmap, Robb's list, feedback). They live in a private GitHub repo, never in
 * the public code repo. The gateway fetches them with a read-only token from helm.json and hands them to signed-in owners.
 * A copy is kept in the data folder, so the lists still show when GitHub is not reachable.
 */
public final class Cockpit {
    private static final long FRESH_MS = 60_000;

    private final Config cfg;
    private final Path cache;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private volatile String body;
    private volatile long fetchedAt;
    private volatile long lastTry;

    public Cockpit(Config cfg) {
        this.cfg = cfg;
        this.cache = Path.of(cfg.dataDir, "cockpit-lists.json");
        try {
            if (Files.exists(cache)) {
                body = Files.readString(cache);
                fetchedAt = Files.getLastModifiedTime(cache).toMillis();
            }
        } catch (Exception ignored) {
            // no usable copy yet
        }
    }

    public boolean configured() {
        return !cfg.cockpitRepo.isBlank() && !cfg.cockpitToken.isBlank();
    }

    /** The lists as JSON text, or null when nothing is set up or fetched yet. */
    public synchronized String lists() {
        long now = System.currentTimeMillis();
        if (configured() && now - fetchedAt > FRESH_MS && now - lastTry > 15_000) {
            lastTry = now;
            try {
                HttpRequest rq = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/" + cfg.cockpitRepo
                                + "/contents/" + cfg.cockpitPath))
                        .timeout(Duration.ofSeconds(8))
                        .header("Authorization", "Bearer " + cfg.cockpitToken)
                        .header("Accept", "application/vnd.github.raw+json")
                        .header("X-GitHub-Api-Version", "2022-11-28")
                        .header("User-Agent", "lullvane-bridge")
                        .GET().build();
                HttpResponse<String> r = http.send(rq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (r.statusCode() == 200 && Json.read(r.body()) != null) {
                    body = r.body();
                    fetchedAt = now;
                    Files.createDirectories(cache.getParent());
                    Files.writeString(cache, body);
                }
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger("helm.cockpit").warn("fetching the cockpit lists failed: {}", e.toString());
            }
        }
        return body;
    }
}
