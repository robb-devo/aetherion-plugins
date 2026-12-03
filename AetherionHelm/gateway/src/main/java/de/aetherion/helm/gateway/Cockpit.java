package de.aetherion.helm.gateway;

import com.fasterxml.jackson.databind.JsonNode;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;

/**
 * The private lists of the Lullvane cockpit (roadmap, Robb's list, feedback). They are published in the repo only as a
 * sealed file: AES-256-GCM, the AES key wrapped with RSA-OAEP for this server's public key. Only the private key in the
 * data folder of this server can open it, so nothing readable is ever public and no token is needed. The gateway
 * fetches the sealed file, opens it, and hands the lists to signed-in owners. A copy of the sealed file is kept in the
 * data folder, so the lists still show when GitHub is not reachable.
 */
public final class Cockpit {
    private static final long FRESH_MS = 60_000;

    private final Config cfg;
    private final Path keyFile;
    private final Path cache;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private volatile PrivateKey key;
    private volatile String body;
    private volatile long fetchedAt;
    private volatile long lastTry;

    public Cockpit(Config cfg) {
        this.cfg = cfg;
        this.keyFile = Path.of(cfg.dataDir, "cockpit-key.pem");
        this.cache = Path.of(cfg.dataDir, "cockpit-lists.sealed");
        try {
            if (Files.exists(keyFile)) {
                String pem = Files.readString(keyFile).replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
                key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
            }
            if (key != null && Files.exists(cache)) {
                body = open(Files.readString(cache));
                fetchedAt = Files.getLastModifiedTime(cache).toMillis();
            }
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("helm.cockpit").warn("cockpit key or cache unusable: {}", e.toString());
        }
    }

    public boolean configured() {
        return key != null && !cfg.cockpitUrl.isBlank();
    }

    private String open(String sealed) throws Exception {
        JsonNode n = Json.read(sealed);
        if (n == null || n.path("v").asInt() != 1) throw new IllegalArgumentException("unknown sealed format");
        Base64.Decoder b = Base64.getDecoder();
        Cipher rsa = Cipher.getInstance("RSA/ECB/OAEPPadding");
        rsa.init(Cipher.DECRYPT_MODE, key, new OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT));
        byte[] aes = rsa.doFinal(b.decode(n.path("k").asText()));
        Cipher gcm = Cipher.getInstance("AES/GCM/NoPadding");
        gcm.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aes, "AES"), new GCMParameterSpec(128, b.decode(n.path("iv").asText())));
        String plain = new String(gcm.doFinal(b.decode(n.path("ct").asText())), StandardCharsets.UTF_8);
        if (Json.read(plain) == null) throw new IllegalArgumentException("opened lists are not JSON");
        return plain;
    }

    /** The lists as JSON text, or null when nothing is set up or fetched yet. */
    public synchronized String lists() {
        long now = System.currentTimeMillis();
        if (configured() && now - fetchedAt > FRESH_MS && now - lastTry > 15_000) {
            lastTry = now;
            try {
                HttpRequest rq = HttpRequest.newBuilder(URI.create(cfg.cockpitUrl))
                        .timeout(Duration.ofSeconds(8)).header("User-Agent", "lullvane-bridge").GET().build();
                HttpResponse<String> r = http.send(rq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (r.statusCode() == 200) {
                    String plain = open(r.body());
                    body = plain;
                    fetchedAt = now;
                    Files.writeString(cache, r.body());
                }
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger("helm.cockpit").warn("fetching the cockpit lists failed: {}", e.toString());
            }
        }
        return body;
    }
}
