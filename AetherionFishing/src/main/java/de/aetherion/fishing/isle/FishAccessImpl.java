package de.aetherion.fishing.isle;

import de.aetherion.core.api.FishAccess;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

/** Core {@link FishAccess} for AetherionItems: isle check + the DEV "Fishing Island" hub. */
public final class FishAccessImpl implements FishAccess {

    private final FishIsle isle;

    public FishAccessImpl(FishIsle isle) {
        this.isle = isle;
    }

    @Override
    public boolean onFishIsle(Location at) {
        return LakeWorld.onIsle(at);
    }

    @Override
    public Location fishIsleSpot(String key) {
        if (key == null) {
            return null;
        }
        String k = key.toLowerCase(java.util.Locale.ROOT);
        if (k.startsWith("npc_")) {
            LakeRole role = LakeRole.byId(k.substring(4));
            return role == null ? null : isle.cast().whereabouts(role);
        }
        return isle.gates().spot(k);
    }

    @Override
    public int waterLevel(String water) {
        return isle.gates().levelOf(water);
    }

    @Override
    public boolean waterOpen(Player player, String water) {
        return isle.gates().open(player, water);
    }

    @Override
    public String waterName(String water) {
        Waters.Water w = isle.waters().byId(water);
        return w == null ? water : w.name();
    }

    @Override
    public boolean fishIsleStep(Player player, String step) {
        return step != null && isle.profiles().of(player).did(step.toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public int fishIsleAmount(String key) {
        return isle.strand().wanted(key);
    }

    @Override
    public int fishIsleCount(Player player, String key) {
        return isle.strand().count(player, key);
    }

    @Override
    public String fishIsleNext(Player player, String what) {
        if ("rim".equalsIgnoreCase(what)) {
            return isle.strand().nextRim(player);
        }
        if ("waters".equalsIgnoreCase(what)) {
            return isle.strand().nextWater(player);
        }
        return null;
    }

    @Override
    public String devAction(Player player, String action) {
        return isle.dev().action(player, action);
    }

    @Override
    public Map<String, ItemStack> devItems(String group) {
        return isle.dev().items(group);
    }

    @Override
    public List<String> devStatus() {
        return isle.dev().status();
    }

    @Override
    public Map<String, Location> devSpots() {
        return isle.dev().spots(LakeWorld.world(), false);
    }
}
