package de.aetherion.aethermobs.mount;

import de.aetherion.items.model.Rarity;

import java.util.List;
import java.util.Locale;

/**
 * One kind of mount: which modelled pet body it wears, how tall it stands and how it rides.
 * <p>
 * Every mount is a vanilla horse underneath (the client steers it itself, so riding is smooth), made invisible and
 * dressed with a pet body (Rig) that rides it. Speed and jump are the horse's own attributes: 0.3375 speed is the
 * fastest vanilla horse (about 14 blocks a second), 1.0 jump about five blocks.
 * <p>
 * The gallop (Robb 2026-12-05: "sprint mit kurzem dash am Anfang, leichte Ausdauer; spätere Reittiere können dann
 * mehr Ausdauer haben, längere Dashes, Speed"): each kind has its own burst, gallop pace and breath.
 *
 * @param species    pet species id whose modelled body the mount wears (pet-bodies.json)
 * @param bodyRarity body detail tier (rare and up build the extra parts)
 * @param height     standing height of the body in blocks (the rig is scaled to it)
 * @param gallop     pace of the gallop, times {@code speed}
 * @param dash       pace of the burst that opens a gallop, times {@code speed}
 * @param dashTicks  how long the burst lasts
 * @param stamina    breath: ticks of gallop from full
 * @param recover    ticks to get all of it back from empty
 */
public record MountType(
        String id,
        String nameEn,
        String nameDe,
        String species,
        Rarity bodyRarity,
        float height,
        double speed,
        double jump,
        double gallop,
        double dash,
        int dashTicks,
        int stamina,
        int recover
) {

    /**
     * The first mount: the stable's horse, earned with horseshoes forged from your own iron. 0.34 since 2026-11-30
     * (Robb: "gern auch etwas schneller machen"; was 0.30), about the fastest vanilla horse.
     */
    public static final MountType STEPPE_HORSE = new MountType(
            "steppe_horse", "Steppe Horse", "Steppenpferd", "horse", Rarity.RARE, 2.15f, 0.34, 0.72,
            1.30, 1.70, 10, 140, 200);

    /** Second body for the beta prototype (not handed out yet): lighter and quicker, jumps higher. */
    public static final MountType FOREST_STAG = new MountType(
            "forest_stag", "Forest Stag", "Waldhirsch", "deer", Rarity.EPIC, 2.3f, 0.36, 0.85,
            1.35, 1.85, 14, 220, 180);

    public static final List<MountType> ALL = List.of(STEPPE_HORSE, FOREST_STAG);

    public static MountType byId(String id) {
        if (id == null) {
            return null;
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        for (MountType type : ALL) {
            if (type.id.equals(key)) {
                return type;
            }
        }
        return null;
    }

    public String name(boolean german) {
        return german ? nameDe : nameEn;
    }
}
