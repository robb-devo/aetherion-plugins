package de.aetherion.mining.isle;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Display-entity set pieces on Mining Eldervale. Nothing here is a block, so a paste, a reset or a
 * WorldGuard rule can never eat them. They are rebuilt when their chunk loads.
 * <ul>
 *   <li><b>The Deep Forge</b> at the bottom of the North Pit: a molten crucible that breathes, a
 *       leather bellows that pumps, a six-block chimney that smokes, a quench trough, a rack of
 *       picks from iron to netherite, and a banner. It roars when anyone forges a Mark here or
 *       upgrades a blueprint at the anvil up top. Scenery since Brann moved up (2026-12-04).</li>
 *   <li><b>Brann's anvil</b> (piece {@code FORGEHAND}, the Forgehand stood here before): four braziers round the
 *       anvil (the drop hammer over it is Items' {@code BlueprintForgeStation}).
 *       They flare for the whole length of a blueprint ritual.</li>
 *   <li><b>Brann's forge house</b> (piece {@code FORGE_HOUSE}, 2026-12-04): an open smithy over that anvil, up top by
 *       the path and in sight of the Landing: four posts, a slate roof with its ridge over the anvil, a hearth with a
 *       chimney on the bank, bellows that breathe, a quench trough, a bench, and a sign on the gable that faces the
 *       Landing. It is built for that one corner (the bank is its back and side wall) and does not turn.</li>
 *   <li><b>The Record Board</b> at the Assay Office: the heaviest specimen per ore family, live.</li>
 * </ul>
 */
public final class MineProps implements Listener {

    enum Piece {
        DEEP_FORGE("forge-prop.deep", "39.5 38 478.5"),
        FORGEHAND("forge-prop.forgehand", null),
        /** The anvil's block, at the feet. Without a line in the config it stands only where an anvil is. */
        FORGE_HOUSE("forge-prop.house", "51.5 90 499.5"),
        RECORDS("props.records-board", "12.5 124.3 661.7 180");

        final String path;
        final String fallback;

        Piece(String path, String fallback) {
            this.path = path;
            this.fallback = fallback;
        }
    }

    private final MineIsle isle;
    private final NamespacedKey propKey;
    private final Map<Piece, List<UUID>> live = new EnumMap<>(Piece.class);
    private BlockDisplay bellows;
    private BlockDisplay molten;
    private BlockDisplay houseBellows;
    private BlockDisplay houseCoals;
    private boolean houseBreath;
    private TextDisplay records;
    private final List<BlockDisplay> braziers = new ArrayList<>();
    private BukkitTask task;
    private boolean breathIn;
    private int roarUntil;
    private int ritualUntil;
    private Location ritualAt;

    MineProps(MineIsle isle) {
        this.isle = isle;
        this.propKey = new NamespacedKey(isle.plugin(), "mine_prop");
    }

    void start() {
        purgeStrays();
        for (Piece piece : Piece.values()) {
            ensure(piece);
        }
        task = Bukkit.getScheduler().runTaskTimer(isle.plugin(), this::tick, 40L, 10L);
    }

    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Piece piece : Piece.values()) {
            despawn(piece);
        }
    }

    /** A record changed: rewrite the board text (cheap). */
    public void refresh() {
        if (records != null && records.isValid()) {
            records.text(MineText.legacy(recordText()));
            return;
        }
        ensure(Piece.RECORDS);
    }

    /** Rebuild every piece (config reload, DEV). */
    public void rebuild() {
        if (task == null) {
            return;
        }
        for (Piece piece : Piece.values()) {
            despawn(piece);
            ensure(piece);
        }
    }

    Location anchor(Piece piece) {
        String raw = isle.plugin().getConfig().getString(piece.path, piece.fallback);
        return raw == null ? null : MineWorld.point(isle.plugin(), raw);
    }

    /** DEV: move a piece to where the player stands. */
    public String placeHere(String id, Player player) {
        Piece piece;
        try {
            piece = Piece.valueOf(id.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return "§cUnknown prop " + id + ".";
        }
        Location at = player.getLocation();
        String raw = String.format(java.util.Locale.US, "%.1f %.1f %.1f %.0f", at.getX(), at.getY(), at.getZ(), at.getYaw());
        isle.plugin().getConfig().set(piece.path, raw);
        isle.plugin().saveConfig();
        despawn(piece);
        ensure(piece);
        return "§a" + piece.name().toLowerCase(java.util.Locale.ROOT) + " §7moved to §f" + raw + "§7.";
    }

    // ------------------------------------------------------------------ building

    private void ensure(Piece piece) {
        if (live.containsKey(piece)) {
            return;
        }
        Location at = anchor(piece);
        if (at == null || at.getWorld() == null || !at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        if (piece == Piece.FORGE_HOUSE && isle.plugin().getConfig().getString(piece.path) == null && !anvilAt(at)) {
            return;
        }
        if (piece == Piece.DEEP_FORGE) {
            // 2026-12-04 (Robb: "die alte deep forge, kann weg"): the North Pit's old set piece is not built any more
            return;
        }
        List<UUID> ids = new ArrayList<>();
        switch (piece) {
            case DEEP_FORGE -> buildDeepForge(at, ids);
            case FORGEHAND -> buildForgehand(at, ids);
            case FORGE_HOUSE -> buildForgeHouse(at, ids);
            case RECORDS -> buildRecords(at, ids);
        }
        live.put(piece, ids);
    }

    private void despawn(Piece piece) {
        List<UUID> ids = live.remove(piece);
        if (ids == null) {
            return;
        }
        for (UUID id : ids) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) {
                entity.remove();
            }
        }
        if (piece == Piece.DEEP_FORGE) {
            bellows = null;
            molten = null;
        } else if (piece == Piece.FORGEHAND) {
            braziers.clear();
        } else if (piece == Piece.FORGE_HOUSE) {
            houseBellows = null;
            houseCoals = null;
        } else if (piece == Piece.RECORDS) {
            records = null;
        }
    }

    private void buildDeepForge(Location base, List<UUID> ids) {
        World world = base.getWorld();
        // Crucible: a squat cauldron with a molten top that pulses.
        block(ids, world, base.clone().add(2.2, 1.0, -3.8), Material.CAULDRON.createBlockData(), 1.25f, 1.1f, 1.25f, false, null);
        molten = block(ids, world, base.clone().add(2.32, 1.85, -3.68), Material.MAGMA_BLOCK.createBlockData(), 1.0f, 0.12f, 1.0f,
                true, Color.fromRGB(255, 120, 20));
        // Bellows: plates and a leather body that breathes.
        block(ids, world, base.clone().add(3.2, 1.05, -1.6), Material.DARK_OAK_PLANKS.createBlockData(), 0.9f, 0.1f, 1.4f, false, null);
        bellows = block(ids, world, base.clone().add(3.25, 1.15, -1.55), Material.BROWN_WOOL.createBlockData(), 0.8f, 0.45f, 1.3f, false, null);
        block(ids, world, base.clone().add(3.2, 1.62, -1.6), Material.DARK_OAK_PLANKS.createBlockData(), 0.9f, 0.1f, 1.4f, false, null);
        block(ids, world, base.clone().add(2.65, 1.3, -1.0), Material.IRON_BARS.createBlockData(), 0.6f, 0.2f, 0.2f, false, null);
        // Chimney: six blocks of dark stone rising out of the hut roof.
        for (int i = 0; i < 6; i++) {
            block(ids, world, base.clone().add(-0.4, 4.0 + i, -0.4), Material.POLISHED_DEEPSLATE.createBlockData(), 0.8f, 1.0f, 0.8f, false, null);
        }
        block(ids, world, base.clone().add(-0.55, 10.0, -0.55), Material.DEEPSLATE_TILE_SLAB.createBlockData(), 1.1f, 0.5f, 1.1f, false, null);
        // Quench trough.
        block(ids, world, base.clone().add(-0.5, 1.0, -4.4), Material.SPRUCE_PLANKS.createBlockData(), 1.8f, 0.55f, 0.8f, false, null);
        block(ids, world, base.clone().add(-0.4, 1.35, -4.3), Material.LIGHT_BLUE_STAINED_GLASS.createBlockData(), 1.6f, 0.15f, 0.6f,
                false, null);
        // Pick rack on the hut wall: iron → netherite.
        Material[] picks = {Material.IRON_PICKAXE, Material.GOLDEN_PICKAXE, Material.DIAMOND_PICKAXE, Material.NETHERITE_PICKAXE};
        for (int i = 0; i < picks.length; i++) {
            Location spot = base.clone().add(-3.35, 2.3, -1.4 + i * 0.75);
            ItemStack stack = new ItemStack(picks[i]);
            ItemDisplay display = world.spawn(spot, ItemDisplay.class, spawned -> {
                spawned.setItemStack(stack);
                spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                spawned.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateY((float) Math.toRadians(90)),
                        new Vector3f(0.7f, 0.7f, 0.7f), new Quaternionf()));
                tag(spawned);
            });
            ids.add(display.getUniqueId());
        }
        // Ingot stack on a barrel.
        Material[] ingots = {Material.GOLD_BLOCK, Material.IRON_BLOCK, Material.COPPER_BLOCK};
        for (int i = 0; i < ingots.length; i++) {
            block(ids, world, base.clone().add(-5.3 + 0.05 * i, 3.0 + 0.16 * i, -1.8 + 0.08 * i), ingots[i].createBlockData(),
                    0.45f, 0.14f, 0.22f, false, null);
        }
        // Banner plate.
        TextDisplay plate = world.spawn(base.clone().add(0.0, 5.0, -3.2), TextDisplay.class, text -> {
            // the old fires keep burning as scenery; Brann works the one forge up top since 2026-12-04
            text.text(MineText.legacy("§6§l⚒ THE DEEP FORGE ⚒\n§7The old fires of the North Pit\n§8Brann forges up top now"));
            text.setBillboard(Display.Billboard.FIXED);
            text.setRotation(base.getYaw(), 0.0f);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(120, 20, 10, 5));
            text.setViewRange(0.6f);
            tag(text);
        });
        ids.add(plate.getUniqueId());
    }

    private void buildForgehand(Location anvil, List<UUID> ids) {
        World world = anvil.getWorld();
        braziers.clear();
        double[][] corners = {{1.6, 1.6}, {-1.6, 1.6}, {1.6, -1.6}, {-1.6, -1.6}};
        for (double[] corner : corners) {
            Location post = anvil.clone().add(corner[0] - 0.1, -1.0, corner[1] - 0.1);
            block(ids, world, post, Material.CHAIN.createBlockData(), 0.2f, 2.4f, 0.2f, false, null);
            BlockDisplay lamp = block(ids, world, post.clone().add(-0.15, 2.4, -0.15), Material.LANTERN.createBlockData(),
                    0.5f, 0.5f, 0.5f, false, null);
            braziers.add(lamp);
        }
        // no name plate over the anvil any more: the drop hammer hangs there (2026-12-04), the house's gable names the forge
    }

    /** The default spot counts only where the forge's anvil really stands (the isle's server, not a copy of its config). */
    private static boolean anvilAt(Location at) {
        for (int dy = 0; dy <= 1; dy++) {
            if (at.getWorld().getBlockAt(at.getBlockX(), at.getBlockY() + dy, at.getBlockZ()).getType().name().endsWith("ANVIL")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Brann's forge house. {@code a} is the middle of the anvil's block at the feet; x runs east, z south. The bank
     * rises one block to the west and the south, so the hearth, the trough and the bench stand a block higher.
     */
    private void buildForgeHouse(Location a, List<UUID> ids) {
        World world = a.getWorld();
        Location o = new Location(world, a.getX(), a.getY(), a.getZ());
        final double half = 3.8;     // half the roof, both ways
        final double post = 3.35;    // the posts, from the middle
        final double eave = 3.2;
        final float run = 0.95f;
        final float rise = 0.55f;
        BlockData logY = Bukkit.createBlockData("minecraft:stripped_spruce_log[axis=y]");
        BlockData logX = Bukkit.createBlockData("minecraft:stripped_spruce_log[axis=x]");
        BlockData logZ = Bukkit.createBlockData("minecraft:stripped_spruce_log[axis=z]");
        BlockData bricks = Material.STONE_BRICKS.createBlockData();
        BlockData planks = Material.DARK_OAK_PLANKS.createBlockData();
        // Frame: four posts, two eave beams, a tie beam with king post and collar at each gable.
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                block(ids, world, o.clone().add(sx * post - 0.17, 0.0, sz * post - 0.17), logY, 0.34f, (float) eave, 0.34f, false, null);
            }
            block(ids, world, o.clone().add(sx * post - 0.15, eave - 0.3, -post - 0.3), logZ, 0.3f, 0.3f, (float) (2 * post + 0.6), false, null);
            block(ids, world, o.clone().add(-post - 0.3, eave - 0.3, sx * post - 0.15), logX, (float) (2 * post + 0.6), 0.3f, 0.3f, false, null);
            block(ids, world, o.clone().add(-0.13, eave, sx * post - 0.13), logY, 0.26f, 1.75f, 0.26f, false, null);
            block(ids, world, o.clone().add(-1.9, eave + 1.0, sx * post - 0.11), logX, 3.8f, 0.22f, 0.22f, false, null);
        }
        // Roof: slate stairs, four courses a side, rising to the ridge over the anvil.
        BlockData west = Bukkit.createBlockData("minecraft:deepslate_tile_stairs[facing=east,half=bottom]");
        BlockData east = Bukkit.createBlockData("minecraft:deepslate_tile_stairs[facing=west,half=bottom]");
        final int along = 8;
        final float seg = (float) (2 * half / along);
        for (int course = 0; course < 4; course++) {
            double y = eave + course * rise;
            for (int k = 0; k < along; k++) {
                double z = -half + k * seg;
                block(ids, world, o.clone().add(-half + course * run, y, z), west, run, rise, seg, false, null);
                block(ids, world, o.clone().add(half - (course + 1) * run, y, z), east, run, rise, seg, false, null);
            }
        }
        // Hearth and chimney on the bank, in the corner away from the path.
        block(ids, world, o.clone().add(-3.4, 1.0, -3.1), bricks, 1.6f, 0.9f, 1.2f, false, null);
        houseCoals = block(ids, world, o.clone().add(-2.55, 1.9, -3.0), Material.MAGMA_BLOCK.createBlockData(), 0.7f, 0.1f, 1.0f,
                true, Color.fromRGB(255, 120, 20));
        for (int i = 0; i < 5; i++) {
            block(ids, world, o.clone().add(-3.4, 1.9 + i, -2.9), bricks, 0.8f, 1.0f, 0.8f, false, null);
        }
        block(ids, world, o.clone().add(-3.5, 6.9, -3.0), Material.DEEPSLATE_TILE_SLAB.createBlockData(), 1.0f, 0.5f, 1.0f, false, null);
        // Bellows on a stand, blowing into the hearth.
        block(ids, world, o.clone().add(-1.7, 0.0, -3.0), planks, 1.1f, 1.05f, 0.8f, false, null);
        block(ids, world, o.clone().add(-1.75, 1.05, -3.05), planks, 1.2f, 0.1f, 0.9f, false, null);
        houseBellows = block(ids, world, o.clone().add(-1.7, 1.15, -3.0), Material.BROWN_WOOL.createBlockData(), 1.1f, 0.45f, 0.8f, false, null);
        block(ids, world, o.clone().add(-1.75, 1.62, -3.05), planks, 1.2f, 0.1f, 0.9f, false, null);
        // Quench trough and bench on the bank at the back.
        block(ids, world, o.clone().add(-1.4, 1.0, 2.6), Material.SPRUCE_PLANKS.createBlockData(), 1.8f, 0.55f, 0.75f, false, null);
        block(ids, world, o.clone().add(-1.3, 1.4, 2.68), Material.LIGHT_BLUE_STAINED_GLASS.createBlockData(), 1.6f, 0.15f, 0.59f, false, null);
        block(ids, world, o.clone().add(0.8, 1.0, 2.5), Material.SMITHING_TABLE.createBlockData(), 0.85f, 0.85f, 0.85f, false, null);
        Material[] ingots = {Material.IRON_BLOCK, Material.COPPER_BLOCK, Material.GOLD_BLOCK};
        for (int i = 0; i < ingots.length; i++) {
            block(ids, world, o.clone().add(0.95 + 0.06 * i, 1.85 + 0.14 * i, 2.75 + 0.07 * i), ingots[i].createBlockData(),
                    0.45f, 0.14f, 0.22f, false, null);
        }
        // Two lanterns under the gable that faces the Landing, and the sign on it.
        BlockData lamp = Bukkit.createBlockData("minecraft:lantern[hanging=true]");
        for (int sx = -1; sx <= 1; sx += 2) {
            block(ids, world, o.clone().add(sx * 2.3 - 0.5, eave - 1.3, -post - 0.5), lamp, 1.0f, 1.0f, 1.0f, false, null)
                    .setBrightness(new Display.Brightness(15, 15));
        }
        block(ids, world, o.clone().add(-1.6, eave + 0.3, -post - 0.3), Material.SPRUCE_PLANKS.createBlockData(), 3.2f, 0.9f, 0.1f, false, null);
        TextDisplay sign = world.spawn(o.clone().add(0.0, eave + 0.52, -post - 0.34), TextDisplay.class, text -> {
            text.text(MineText.legacy("§6§l⚒ Brann's Forge"));
            text.setBillboard(Display.Billboard.FIXED);
            text.setAlignment(TextDisplay.TextAlignment.CENTER);
            text.setShadowed(true);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            text.setRotation(180.0f, 0.0f);
            text.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(1.3f, 1.3f, 1.3f), new AxisAngle4f()));
            tag(text);
        });
        ids.add(sign.getUniqueId());
    }

    private void buildRecords(Location at, List<UUID> ids) {
        records = at.getWorld().spawn(at, TextDisplay.class, text -> {
            text.text(MineText.legacy(recordText()));
            // Flat on its board, facing the yard (Robb 2026-12-09: "sowas soll nicht dem winkel des spielers folgen.
            // dann sehen solche anzeigen immer scheisse aus"); 0.75 keeps it inside the three-plank frame.
            text.setBillboard(Display.Billboard.FIXED);
            text.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                    new Vector3f(0.75f, 0.75f, 0.75f), new AxisAngle4f()));
            text.setAlignment(TextDisplay.TextAlignment.LEFT);
            text.setShadowed(true);
            text.setLineWidth(260);
            text.setDefaultBackground(false);
            text.setBackgroundColor(Color.fromARGB(150, 18, 10, 26));
            text.setViewRange(0.5f);
            text.setRotation(at.getYaw(), 0.0f);
            tag(text);
        });
        ids.add(records.getUniqueId());
    }

    private String recordText() {
        StringBuilder out = new StringBuilder("§d§l✦ Eldervale Specimen Records ✦\n§8heaviest ever cracked, per family\n");
        Map<IsleOre, MineProfiles.SpecimenRecord> all = isle.profiles().records();
        int shown = 0;
        for (IsleOre ore : IsleOre.crystals()) {
            MineProfiles.SpecimenRecord record = all.get(ore);
            if (record == null) {
                out.append("\n").append(ore.color()).append(ore.crystalName()).append(" §8· §7unclaimed");
                continue;
            }
            shown++;
            out.append("\n").append(ore.color()).append(ore.crystalName()).append(" §f").append(MineText.carats(record.carats()))
                    .append(" §8· §f").append(record.name())
                    .append(record.grade() == null ? "" : " §8(" + record.grade().colored() + "§8)");
        }
        if (shown == 0) {
            out.append("\n\n§7Every line is up for grabs. §8Ilse is waiting.");
        }
        return out.toString();
    }

    private BlockDisplay block(List<UUID> ids, World world, Location at, BlockData data, float sx, float sy, float sz,
                               boolean glow, Color glowColor) {
        BlockDisplay display = world.spawn(at, BlockDisplay.class, spawned -> {
            spawned.setBlock(data);
            spawned.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(sx, sy, sz), new AxisAngle4f()));
            if (glow) {
                // full light only: a glowing outline shows through every wall (2026-12-04, Robb on the coals by Pip:
                // "nich machen, das man sie durch blöcke sieht")
                spawned.setBrightness(new Display.Brightness(15, 15));
            }
            tag(spawned);
        });
        ids.add(display.getUniqueId());
        return display;
    }

    private void tag(Entity entity) {
        entity.setPersistent(false);
        entity.getPersistentDataContainer().set(propKey, PersistentDataType.BYTE, (byte) 1);
    }

    private void purgeStrays() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(propKey, PersistentDataType.BYTE)) {
                    entity.remove();
                }
            }
        }
        live.clear();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        for (Piece piece : Piece.values()) {
            if (live.containsKey(piece)) {
                continue;
            }
            Location at = anchor(piece);
            if (at != null && at.getWorld() != null && at.getWorld().equals(chunk.getWorld())
                    && (at.getBlockX() >> 4) == chunk.getX() && (at.getBlockZ() >> 4) == chunk.getZ()) {
                Bukkit.getScheduler().runTask(isle.plugin(), () -> ensure(piece));
            }
        }
    }

    // ------------------------------------------------------------------ life

    private void tick() {
        if (Bukkit.getCurrentTick() % 200 < 10) {
            for (Piece piece : Piece.values()) {
                if (live.containsKey(piece) && !alive(piece)) {
                    despawn(piece);
                }
                ensure(piece);
            }
        }
        int now = Bukkit.getCurrentTick();
        Location forge = live.containsKey(Piece.DEEP_FORGE) ? anchor(Piece.DEEP_FORGE) : null;
        boolean roaring = now < roarUntil;
        if (forge != null && forge.getWorld() != null && watched(forge)) {
            World world = forge.getWorld();
            breathIn = !breathIn;
            if (bellows != null && bellows.isValid()) {
                bellows.setInterpolationDelay(0);
                bellows.setInterpolationDuration(roaring ? 5 : 10);
                bellows.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                        new Vector3f(0.8f, breathIn ? 0.45f : 0.2f, 1.3f), new AxisAngle4f()));
                if (!breathIn) {
                    world.spawnParticle(Particle.SMOKE, forge.clone().add(2.7, 1.35, -0.9), 3, 0.05, 0.05, 0.05, 0.02);
                }
            }
            if (molten != null && molten.isValid()) {
                molten.setGlowColorOverride(breathIn ? Color.fromRGB(255, 150, 30) : Color.fromRGB(230, 70, 10));
            }
            Location crucible = forge.clone().add(2.8, 2.0, -3.2);
            world.spawnParticle(Particle.SMALL_FLAME, crucible, roaring ? 8 : 1, 0.25, 0.05, 0.25, 0.005);
            if (ThreadLocalRandom.current().nextInt(roaring ? 2 : 6) == 0) {
                world.spawnParticle(Particle.LAVA, crucible, 1, 0.2, 0.05, 0.2, 0.0);
            }
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, forge.clone().add(0.0, 10.7, 0.0), roaring ? 4 : 1, 0.12, 0.2, 0.12, 0.02);
            world.spawnParticle(Particle.DRIPPING_WATER, forge.clone().add(0.4, 1.6, -4.0), 1, 0.4, 0.0, 0.1, 0.0);
            if (roaring && now % 20 < 10) {
                world.playSound(crucible, Sound.BLOCK_BLASTFURNACE_FIRE_CRACKLE, SoundCategory.BLOCKS, 1.0f, 0.7f);
            }
        }
        Location house = live.containsKey(Piece.FORGE_HOUSE) ? anchor(Piece.FORGE_HOUSE) : null;
        if (house != null && house.getWorld() != null && watched(house)) {
            World world = house.getWorld();
            houseBreath = !houseBreath;
            if (houseBellows != null && houseBellows.isValid()) {
                houseBellows.setInterpolationDelay(0);
                houseBellows.setInterpolationDuration(roaring ? 5 : 10);
                houseBellows.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(),
                        new Vector3f(1.1f, houseBreath ? 0.45f : 0.2f, 0.8f), new AxisAngle4f()));
            }
            if (houseCoals != null && houseCoals.isValid()) {
                houseCoals.setBrightness(new Display.Brightness(houseBreath ? 15 : 11, 15));
            }
            world.spawnParticle(Particle.SMALL_FLAME, house.clone().add(-2.2, 2.05, -2.5), roaring ? 6 : 1, 0.2, 0.03, 0.3, 0.004);
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, house.clone().add(-3.0, 7.5, -2.5), roaring ? 3 : 1, 0.1, 0.15, 0.1, 0.015);
        }
        if (ritualAt != null && now < ritualUntil && ritualAt.getWorld() != null) {
            World world = ritualAt.getWorld();
            for (BlockDisplay lamp : braziers) {
                if (lamp.isValid()) {
                    Location flame = lamp.getLocation().add(0.25, 0.6, 0.25);
                    world.spawnParticle(Particle.FLAME, flame, 3, 0.08, 0.1, 0.08, 0.01);
                    world.spawnParticle(Particle.SMALL_FLAME, flame, 2, 0.1, 0.2, 0.1, 0.02);
                }
            }
            double angle = (now % 40) / 40.0d * Math.PI * 2.0d;
            for (int i = 0; i < 3; i++) {
                double a = angle + i * Math.PI * 2.0d / 3.0d;
                world.spawnParticle(Particle.ELECTRIC_SPARK, ritualAt.clone().add(Math.cos(a) * 1.3, 0.3, Math.sin(a) * 1.3),
                        1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private boolean alive(Piece piece) {
        List<UUID> ids = live.get(piece);
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        Entity first = Bukkit.getEntity(ids.get(0));
        return first != null && first.isValid();
    }

    private static boolean watched(Location at) {
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) < 48.0d * 48.0d) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ moments

    /** A Mark was forged: sparks, lava and (for the big ones) a bell. */
    void forgeBurst(boolean big) {
        // Brann's hearth in the forge house (the Deep Forge is gone)
        Location forge = anchor(Piece.FORGE_HOUSE);
        roarUntil = Bukkit.getCurrentTick() + (big ? 20 * 10 : 20 * 5);
        if (forge == null || forge.getWorld() == null || !live.containsKey(Piece.FORGE_HOUSE)) {
            return;
        }
        World world = forge.getWorld();
        Location crucible = forge.clone().add(-2.2, 2.1, -2.5);
        world.spawnParticle(Particle.LAVA, crucible, big ? 30 : 12, 0.4, 0.3, 0.4, 0.0);
        world.spawnParticle(Particle.FLAME, crucible, big ? 60 : 25, 0.5, 0.6, 0.5, 0.05);
        world.spawnParticle(Particle.ELECTRIC_SPARK, crucible, 30, 0.6, 0.6, 0.6, 0.2);
        world.playSound(crucible, Sound.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 1.0f, 0.7f);
        world.playSound(crucible, Sound.ITEM_FIRECHARGE_USE, SoundCategory.BLOCKS, 1.0f, 0.6f);
        if (big) {
            world.playSound(crucible, Sound.BLOCK_BELL_USE, SoundCategory.BLOCKS, 1.2f, 0.5f);
            world.spawnParticle(Particle.FLASH, crucible, 1);
        }
    }

    /** Items blueprint ritual started: adopt the anvil as the Forgehand anchor, light the braziers. */
    void forgeStart(Player player, int tier, Location anvil) {
        if (anvil != null && anvil.getWorld() != null) {
            if (isle.plugin().getConfig().getString(Piece.FORGEHAND.path) == null) {
                isle.plugin().getConfig().set(Piece.FORGEHAND.path, String.format(java.util.Locale.US, "%.1f %.1f %.1f",
                        anvil.getX(), anvil.getY(), anvil.getZ()));
                isle.plugin().saveConfig();
                despawn(Piece.FORGEHAND);
                ensure(Piece.FORGEHAND);
            }
            ritualAt = anvil.clone();
        }
        int seconds = switch (Math.max(1, Math.min(4, tier))) {
            case 3 -> 20;
            case 4 -> 30;
            default -> 10;
        };
        ritualUntil = Bukkit.getCurrentTick() + seconds * 20 + 10;
        roarUntil = ritualUntil;
    }

    /** Items blueprint ritual finished: eruption at both forges. */
    void forgeDone(Player player, int tier, Location anvil) {
        ritualUntil = 0;
        Location at = anvil != null ? anvil : ritualAt;
        if (at != null && at.getWorld() != null) {
            World world = at.getWorld();
            world.spawnParticle(Particle.LAVA, at.clone().add(0, 0.6, 0), 16 + 6 * tier, 0.4, 0.2, 0.4, 0.0);
            world.spawnParticle(Particle.FLAME, at.clone().add(0, 0.8, 0), 30 + 10 * tier, 0.6, 0.6, 0.6, 0.06);
            if (tier >= 4) {
                world.spawnParticle(Particle.FLASH, at.clone().add(0, 1.0, 0), 1);
                world.playSound(at, Sound.BLOCK_BELL_RESONATE, SoundCategory.BLOCKS, 1.2f, 0.6f);
            }
        }
        forgeBurst(tier >= 3);
    }
}
