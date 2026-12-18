package de.aetherion.aethermobs.pet;

import de.aetherion.items.model.Rarity;

import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Neko (2026-12-18, Robb's wish): Nicki's own black-and-white cat as a pet that
 * exists for exactly two players. Nobody else can catch, buy, be given, spawn or equip her, whatever rank or
 * permission they hold: the bond is the account id, nothing else.
 *
 * <p>She is MYTHIC inside (sizes, menus, glow), but every player-facing rarity line says "Neko". Her stats are an
 * aura on all stats, everywhere ({@link PetDefinition#isEverywhereAura()}), her skill is Nine Lives, and she joins
 * her owner's fights with a light pounce ({@code PetSkillManager}).
 */
public final class NekoBond {

    public static final String ID = "neko";

    /** The rarity she is stored as. */
    public static final Rarity RARITY = Rarity.MYTHIC;

    /**
     * Robb's and Nicki's accounts (online-mode ids, checked in the server logs 2026-12-18). The repository is public,
     * so the ids are kept as SHA-256 of {@code "lullvane-neko:" + uuid}: the bond is just as hard, the ids stay out.
     */
    private static final Set<String> BOUND = Set.of(
            "88db65827373b8c357a683c86ab5a71a40c33fff5349dabf3c2119e7176c6737",
            "cbf4f5f15138a8f466de07f8ef21deb2d07afe68a46b6ffff18181ec0f685749"
    );

    private static final java.util.Map<UUID, Boolean> CHECKED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Her own colour, the moon-green of her eyes (no rarity uses it). */
    public static final String COLOR = net.md_5.bungee.api.ChatColor.of("#C6DC4A").toString();

    public static final String LABEL = "Neko";

    /** Legacy text with her hex colour ({@code §x§r§r§g§g§b§b}); reads plain section codes like legacySection(). */
    public static final net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer LEGACY =
            net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.builder()
                    .character('\u00a7')
                    .hexColors()
                    .useUnusualXRepeatedCharacterHexFormat()
                    .build();

    private NekoBond() {
    }

    public static boolean allowed(UUID player) {
        return player != null && CHECKED.computeIfAbsent(player, id -> BOUND.contains(hash(id)));
    }

    static String hash(UUID player) {
        try {
            java.security.MessageDigest sha = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = sha.digest(("lullvane-neko:" + player).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            return "";
        }
    }

    public static boolean allowed(Player player) {
        return player != null && allowed(player.getUniqueId());
    }

    public static boolean is(String petId) {
        return petId != null && ID.equals(petId.toLowerCase(Locale.ROOT));
    }

    public static boolean is(PetDefinition definition) {
        return definition != null && is(definition.getId());
    }

    public static boolean is(PetInstance pet) {
        return pet != null && is(pet.getDefinition());
    }

    /** Neko's colour for her, the usual rarity colour for everybody else. */
    public static String color(PetInstance pet, String rarityColor) {
        return is(pet) ? COLOR : rarityColor;
    }

    /** "Neko" for her rarity line, the usual word for everybody else. */
    public static String label(PetInstance pet, String rarityWord) {
        return is(pet) ? LABEL : rarityWord;
    }
}
