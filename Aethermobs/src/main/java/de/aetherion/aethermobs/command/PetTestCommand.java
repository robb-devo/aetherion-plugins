package de.aetherion.aethermobs.command;

import de.aetherion.aethermobs.AetherMobs;
import de.aetherion.aethermobs.model.PetVariant;
import de.aetherion.aethermobs.pet.PetDefinition;
import de.aetherion.aethermobs.pet.PetEntity;
import de.aetherion.aethermobs.pet.PetInstance;
import de.aetherion.aethermobs.pet.body.PetBodies;
import de.aetherion.aethermobs.pet.body.PetBody;
import de.aetherion.aethermobs.pet.body.Skeleton;
import de.aetherion.items.model.Rarity;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PetTestCommand implements CommandExecutor {

    private final AetherMobs plugin;

    public PetTestCommand(
            AetherMobs plugin
    ) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {

        if (!(sender instanceof Player player)) {

            sender.sendMessage(
                    "Only players can use this command."
            );

            return true;
        }

        if (!player.isOp() && !player.hasPermission("aetherion.dev")) {
            player.sendMessage("§cDEV only. Use §f/pets §cfor your collection.");
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("lexreward")) {
            // the Aetherlex milestone as a new entry would pay it now (tests; the catch itself calls the same)
            de.aetherion.aethermobs.pet.PlayerPetCollection collection = plugin.getPetCollection(player);
            if (collection != null && plugin.getPetCatchListener() != null) {
                plugin.getPetCatchListener().lexMilestone(player, collection);
                player.sendMessage("§7Aetherlex entries: §f" + collection.getCatchXpClaimed().size());
            }
            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("collection")) {

            showCollection(
                    player
            );

            return true;
        }

        if (args.length > 0
                && (args[0].equalsIgnoreCase("sphere")
                || args[0].equalsIgnoreCase("beta"))) {

            giveSphere(player, args);
            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("shiny")) {

            spawnShinyTestPet(
                    player
            );

            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("dragon")) {

            spawnDragonTestPet(
                    player
            );

            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("pose")) {

            pose(player, args);
            return true;
        }

        if (args.length > 1
                && args[0].equalsIgnoreCase("equip")) {
            // puts the pet into the collection and sends it out: to watch a body follow, fly or swim
            boolean ok = devDefinition(player, args[1]) != null
                    && plugin.equipDevPet(player, args[1].toLowerCase(Locale.ROOT));
            player.sendMessage(ok ? "§a✦ §f" + args[1] + " §7walks with you."
                    : "§cUnknown pet id §f" + args[1]);
            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("spawn")) {

            spawnBody(player, args);
            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("parade")) {

            parade(player, args);
            return true;
        }

        if (args.length > 0
                && args[0].equalsIgnoreCase("bodies")) {

            bodies(player);
            return true;
        }

        Collection<PetDefinition> definitions =
                plugin.getPetRegistry()
                        .getAll();

        if (definitions.isEmpty()) {

            player.sendMessage(
                    "No pets are registered."
            );

            return true;
        }

        List<PetDefinition> petList =
                List.copyOf(
                        definitions
                );

        PetDefinition definition =
                petList.get(
                        (int) (
                                Math.random()
                                        * petList.size()
                        )
                );

        PetInstance pet =
                plugin.getPetGenerator()
                        .generate(
                                definition
                        );

        Location spawnLocation =
                player.getLocation()
                        .clone()
                        .add(
                                1.5,
                                0.5,
                                1.5
                        );

        PetEntity petEntity =
                new PetEntity(
                        pet
                );

        petEntity.spawn(
                spawnLocation,
                true
        );

        plugin.getPetSpawnManager()
                .registerTestPet(
                        petEntity
                );

        sendPetInfo(
                player,
                pet,
                "§6§lAetherMobs Test Pet"
        );

        return true;
    }

    /*
     * =========================================================
     * BODY SMOKE TESTS
     * =========================================================
     */

    /** /pet spawn <id> [rarity] — one forced wild pet three blocks ahead. */
    private void spawnBody(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§7/pet spawn <id> [common..mythic|aethered]");
            return;
        }
        PetDefinition definition = devDefinition(player, args[1]);
        if (definition == null) {
            player.sendMessage("§cUnknown pet id §f" + args[1]);
            return;
        }
        PetInstance pet = plugin.getPetGenerator().generate(definition);
        if (args.length >= 3) {
            try {
                pet.setRarity(Rarity.valueOf(args[2].toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                player.sendMessage("§7Unknown rarity, keeping §f" + pet.getRarity());
            }
        }
        Location ahead = player.getLocation().clone();
        org.bukkit.util.Vector dir = ahead.getDirection().setY(0.0);
        if (dir.lengthSquared() < 0.01) {
            dir = new org.bukkit.util.Vector(0, 0, 1);
        }
        ahead.add(dir.normalize().multiply(3.0)).add(0.0, 0.5, 0.0);
        PetEntity entity = spawnForced(pet, ahead);
        PetBody body = entity == null ? null : entity.getBody();
        player.sendMessage("§d✦ §f" + definition.getDisplayName() + " §8· §7" + pet.getRarity()
                + " §8· §b" + PetBodies.skeletonOf(definition)
                + (body == null ? " §c(skull fallback)" : " §8· §7" + body.rig().partCount() + " parts"));
    }

    /**
     * /pet pose <id> [rarity] [shiny]: one pet three blocks ahead that stands still and faces you (it is held like
     * a pet inside a catch, so it neither wanders nor can be caught). For looking at a body and for pictures.
     */
    private void pose(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§7/pet pose <id> [common..mythic|aethered] [shiny]");
            return;
        }
        PetDefinition definition = devDefinition(player, args[1]);
        if (definition == null) {
            player.sendMessage("§cUnknown pet id §f" + args[1]);
            return;
        }
        PetInstance pet = plugin.getPetGenerator().generate(definition);
        for (int i = 2; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("shiny")) {
                pet.setVariant(PetVariant.SHINY);
                continue;
            }
            try {
                pet.setRarity(Rarity.valueOf(args[i].toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                player.sendMessage("§7Unknown rarity, keeping §f" + pet.getRarity());
            }
        }
        Location ahead = player.getLocation().clone();
        org.bukkit.util.Vector dir = ahead.getDirection().setY(0.0);
        if (dir.lengthSquared() < 0.01) {
            dir = new org.bukkit.util.Vector(0, 0, 1);
        }
        // flyers and swimmers carry their body centre on the anchor: lift them to chest height
        boolean grounded = PetBodies.skeletonOf(definition).grounded();
        ahead.add(dir.normalize().multiply(3.0)).add(0.0, grounded ? 0.05 : 1.0, 0.0);
        ahead.setYaw(player.getLocation().getYaw() + 180f);
        ahead.setPitch(0f);
        PetEntity entity = new PetEntity(pet);
        entity.startCatching();
        entity.spawn(ahead, true);
        if (!entity.isSpawned()) {
            player.sendMessage("§cCould not place it here.");
            return;
        }
        plugin.getPetSpawnManager().registerTestPet(entity);
        PetBody body = entity.getBody();
        player.sendMessage("§d✦ §f" + definition.getDisplayName() + " §8· §7" + pet.getRarity()
                + (pet.getVariant() == PetVariant.SHINY ? " §e✨" : "") + " §8· §b" + PetBodies.skeletonOf(definition)
                + (body == null ? " §c(skull fallback)" : " §8· §7" + body.rig().partCount() + " parts")
                + (de.aetherion.aethermobs.pet.body.ForgedBodies.has(definition.getId()) ? " §8· §amodelled" : " §8· §7boxes"));
    }

    /** /pet parade [skeleton] — the whole catalog (or one skeleton) on a grid in front of you. */
    private void parade(Player player, String[] args) {
        Skeleton only = null;
        if (args.length >= 2) {
            try {
                only = Skeleton.valueOf(args[1].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                player.sendMessage("§cUnknown skeleton §f" + args[1]);
                return;
            }
        }
        List<PetDefinition> defs = new ArrayList<>();
        for (PetDefinition definition : plugin.getPetRegistry().getAll()) {
            if (only == null || PetBodies.skeletonOf(definition) == only) {
                defs.add(definition);
            }
        }
        Location origin = player.getLocation().clone();
        org.bukkit.util.Vector forward = origin.getDirection().setY(0.0);
        if (forward.lengthSquared() < 0.01) {
            forward = new org.bukkit.util.Vector(0, 0, 1);
        }
        forward.normalize();
        org.bukkit.util.Vector right = new org.bukkit.util.Vector(-forward.getZ(), 0.0, forward.getX());
        int columns = 9;
        int spawned = 0;
        int parts = 0;
        for (int i = 0; i < defs.size() && i < 90; i++) {
            int row = i / columns;
            int col = i % columns - columns / 2;
            Location at = origin.clone()
                    .add(forward.clone().multiply(4.0 + row * 4.0))
                    .add(right.clone().multiply(col * 3.5))
                    .add(0.0, 0.5, 0.0);
            PetInstance pet = plugin.getPetGenerator().generate(defs.get(i));
            PetEntity entity = spawnForced(pet, at);
            if (entity != null) {
                spawned++;
                if (entity.getBody() != null) {
                    parts += entity.getBody().rig().partCount();
                }
            }
        }
        player.sendMessage("§d✦ Parade §8· §f" + spawned + " pets §8· §7" + parts + " display parts"
                + (only == null ? "" : " §8· §b" + only));
    }

    /** /pet bodies — catalog map: skeleton -> ids. */
    private void bodies(Player player) {
        Map<Skeleton, List<String>> map = new EnumMap<>(Skeleton.class);
        for (PetDefinition definition : plugin.getPetRegistry().getAll()) {
            map.computeIfAbsent(PetBodies.skeletonOf(definition), k -> new ArrayList<>()).add(definition.getId());
        }
        player.sendMessage("§d✦ Pet bodies §8· §f" + map.size() + " skeletons");
        for (Map.Entry<Skeleton, List<String>> entry : map.entrySet()) {
            player.sendMessage("§b" + entry.getKey() + " §8(" + entry.getValue().size() + ") §7"
                    + String.join(", ", entry.getValue()));
        }
    }

    private PetEntity spawnForced(PetInstance pet, Location at) {
        PetEntity entity = new PetEntity(pet);
        entity.spawn(at, true);
        if (!entity.isSpawned()) {
            return null;
        }
        entity.materialize(10);
        plugin.getPetSpawnManager().registerTestPet(entity);
        return entity;
    }

    /** A pet id for the dev tools. Neko is not one of them, except for her two owners. */
    private PetDefinition devDefinition(Player player, String id) {
        PetDefinition definition = plugin.getPetRegistry().get(id.toLowerCase(Locale.ROOT));
        if (de.aetherion.aethermobs.pet.NekoBond.is(definition)
                && !de.aetherion.aethermobs.pet.NekoBond.allowed(player)) {
            return null;
        }
        return definition;
    }

    private void giveSphere(Player player, String[] args) {
        if (!player.isOp() && !player.hasPermission("aetherion.dev")) {
            player.sendMessage("§cDEV only.");
            return;
        }

        String id = "beta";

        if (args.length >= 2) {
            id = args[1].toLowerCase();
        } else if (args[0].equalsIgnoreCase("sphere")) {
            id = "beta";
        }

        if (plugin.getCatchSphereRegistry().get(id) == null) {
            player.sendMessage("§cUnknown sphere. Use common, rare, epic or beta.");
            return;
        }

        int amount = id.equals("beta") ? 1 : 16;
        var item = plugin.getBetaSphereManager().createCatchSphere(id);
        item.setAmount(amount);
        player.getInventory().addItem(item);
        player.sendMessage("§d✦ §fGave §d" + amount + "x " + id + " §fcatch sphere.");
    }

    private void spawnShinyTestPet(
            Player player
    ) {

        Collection<PetDefinition> definitions =
                plugin.getPetRegistry()
                        .getAll();

        if (definitions.isEmpty()) {

            player.sendMessage(
                    "No pets are registered."
            );

            return;
        }

        List<PetDefinition> petList =
                List.copyOf(
                        definitions
                );

        PetDefinition definition =
                petList.get(
                        (int) (
                                Math.random()
                                        * petList.size()
                        )
                );

        PetInstance pet =
                plugin.getPetGenerator()
                        .generate(
                                definition
                        );

        /*
         * =====================================================
         * FORCE SHINY
         * =====================================================
         */

        if (pet.getVariant()
                != PetVariant.SHINY) {

            pet.setVariant(
                    PetVariant.SHINY
            );

            pet.getStats()
                    .setCoreValue(
                            pet.getStats()
                                    .getCoreValue()
                                    * 2.0
                    );

            for (
                    var entry :
                    List.copyOf(
                            pet.getStats()
                                    .getBonusStats()
                                    .entrySet()
                    )
            ) {

                pet.getStats()
                        .setBonusStat(
                                entry.getKey(),
                                entry.getValue()
                                        * 2.0
                        );
            }
        }

        Location spawnLocation =
                player.getLocation()
                        .clone()
                        .add(
                                1.5,
                                0.5,
                                1.5
                        );

        PetEntity petEntity =
                new PetEntity(
                        pet
                );

        petEntity.spawn(
                spawnLocation,
                true
        );

        /*
         * IMPORTANT:
         *
         * Register the test pet in the same registry
         * used by the normal catch system.
         */

        plugin.getPetSpawnManager()
                .registerTestPet(
                        petEntity
                );

        sendPetInfo(
                player,
                pet,
                shinyHeader()
        );
    }

    private void spawnDragonTestPet(
            Player player
    ) {

        PetDefinition definition =
                plugin.getPetRegistry()
                        .get(
                                "aetherion"
                        );

        if (definition == null) {

            player.sendMessage(
                    "§cAetherion is not registered."
            );

            return;
        }

        PetInstance pet =
                plugin.getPetGenerator()
                        .generate(
                                definition
                        );

        Location spawnLocation =
                player.getLocation()
                        .clone()
                        .add(
                                1.5,
                                0.5,
                                1.5
                        );

        PetEntity petEntity =
                new PetEntity(
                        pet
                );

        petEntity.spawn(
                spawnLocation,
                true
        );

        plugin.getPetSpawnManager()
                .registerTestPet(
                        petEntity
                );

        sendPetInfo(
                player,
                pet,
                "§5§l✦ AETHERION TEST PET ✦"
        );
    }

    private String shinyHeader() {

        return "§d§l✨ "
                + rainbowText("SHINY")
                + " §d§lPET ✨";
    }

    private String rainbowText(
            String text
    ) {

        String[] colors = {
                "§c",
                "§6",
                "§e",
                "§a",
                "§b",
                "§d"
        };

        StringBuilder result =
                new StringBuilder();

        for (int i = 0; i < text.length(); i++) {

            result.append(
                    colors[
                            i % colors.length
                            ]
            );

            result.append(
                    text.charAt(i)
            );
        }

        return result.toString();
    }

    private void sendPetInfo(
            Player player,
            PetInstance pet,
            String header
    ) {

        player.sendMessage("");
        player.sendMessage(
                header
        );

        player.sendMessage(
                "§7Pet: §f"
                        + pet.getDefinition()
                        .getDisplayName()
        );

        player.sendMessage(
                "§7Rarity: §f"
                        + pet.getRarity()
        );

        player.sendMessage(
                "§7Variant: §d"
                        + pet.getVariant()
        );

        player.sendMessage(
                "§7Level: §f"
                        + pet.getLevel()
        );

        player.sendMessage(
                "§7Core Stat: §f"
                        + pet.getStats()
                        .getCoreStat()
        );

        player.sendMessage(
                "§7Core Value: §f"
                        + String.format(
                        "%.2f",
                        pet.getStats()
                                .getCoreValue()
                )
        );

        player.sendMessage(
                "§7Bonus Stats: §f"
                        + pet.getStats()
                        .getBonusStats()
        );

        player.sendMessage("");
    }

    private void showCollection(
            Player player
    ) {

        var collection =
                plugin.getPetCollection(
                        player
                );

        player.sendMessage("");
        player.sendMessage(
                "§d§l✦ PET COLLECTION ✦"
        );
        player.sendMessage("");

        if (collection.getPets()
                .isEmpty()) {

            player.sendMessage(
                    "§7Your collection is empty."
            );

            player.sendMessage("");
            return;
        }

        player.sendMessage(
                "§7Pets collected: §f"
                        + collection.getSize()
        );

        player.sendMessage("");

        int index = 1;

        for (
                PetInstance pet :
                collection.getPets()
        ) {

            String rarity =
                    pet.getRarity()
                            .toString()
                            .toLowerCase();

            rarity =
                    Character.toUpperCase(
                            rarity.charAt(0)
                    )
                            + rarity.substring(1);

            String variant =
                    pet.getVariant()
                            .toString()
                            .toLowerCase();

            player.sendMessage(
                    "§f"
                            + index
                            + ". "
                            + getRarityColor(
                            pet.getRarity()
                    )
                            + pet.getDefinition()
                            .getDisplayName()
                            + " §7• "
                            + getRarityColor(
                            pet.getRarity()
                    )
                            + rarity
                            + " §7• "
                            + (
                            pet.getVariant()
                                    == PetVariant.SHINY
                                    ? rainbowText("SHINY")
                                    : variant
                    )
                            + " §7• Level "
                            + pet.getLevel()
            );

            index++;
        }

        player.sendMessage("");
    }

    private String getRarityColor(
            Object rarity
    ) {

        return switch (
                rarity.toString()
                ) {

            case "COMMON" ->
                    "§f";

            case "UNCOMMON" ->
                    "§a";

            case "RARE" ->
                    "§9";

            case "EPIC" ->
                    "§5";

            case "LEGENDARY" ->
                    "§6";

            case "MYTHIC" ->
                    "§d";

            default ->
                    "§f";
        };
    }
}