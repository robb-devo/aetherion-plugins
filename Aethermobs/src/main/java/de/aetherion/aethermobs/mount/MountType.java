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
 *
 * @param species    pet species id whose modelled body the mount wears (pet-bodies.json)
 * @param bodyRarity body detail tier (rare and up build the extra parts)
 * @param height     standing height of the body in blocks (the rig is scaled to it)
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
        double health
) {

    /**
     * The first mount: the stable's horse, earned with horseshoes forged from your own iron. 0.34 since 2026-11-30
     * (Robb: "gern auch etwas schneller machen"; was 0.30), about the fastest vanilla horse.
     */
    public static final MountType STEPPE_HORSE = new MountType(
            "steppe_horse", "Steppe Horse", "Steppenpferd", "horse", Rarity.RARE, 2.15f, 0.34, 0.72, 30.0);

    /** Second body for the beta prototype (not handed out yet): lighter and quicker, jumps higher. */
    public static final MountType FOREST_STAG = new MountType(
            "forest_stag", "Forest Stag", "Waldhirsch", "deer", Rarity.EPIC, 2.3f, 0.36, 0.85, 30.0);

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
