package de.aetherion.hub.origin;

import de.aetherion.core.api.LightPillar;
import de.aetherion.hub.pad.IslandLaunchPads;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Skyway flair and rediscovery. Every jump pad on Origin (the island pads of {@link IslandLaunchPads} and the two
 * arch pads Origin brought back) gets a soft column of light you can see from 70 blocks away (Core's
 * {@link LightPillar}: our own display, no particles, no beacon), a preview line when you
 * walk up to it (where it goes, and whether it's still sealed), a card on take-off and a discovery the first time
 * you ride it. Riding every skyway, glide and updraft makes you a <b>Skyrider</b>.
 */
public final class OriginPads {

    private static final Map<String, String> DESTINATIONS = Map.of(
            "origin_to_mining", "Mining Isle",
            "origin_to_forage", "Foraging Isle",
            "mining_to_origin", "Origin",
            "forage_to_origin", "Origin"
    );

    private record Marker(String id, String label, String to, double x, double y, double z, boolean islandPad) {
    }

    private final OriginIsle isle;
    private final Map<UUID, Long> previewCool = new HashMap<>();
    private final Map<UUID, Long> sealedCool = new HashMap<>();
    /** The pads' columns of light by marker id; they stand only while somebody who wants them is near. */
    private final Map<String, LightPillar> pillars = new HashMap<>();

    private static final double PILLAR_RANGE = 72.0d;
    private static final double PILLAR_HEIGHT = 12.0d;
    private static final double PILLAR_WIDTH = 3.4d;

    OriginPads(OriginIsle isle) {
        this.isle = isle;
    }

    private List<Marker> markers() {
        List<Marker> out = new ArrayList<>();
        IslandLaunchPads pads = isle.plugin().getLaunchPads();
        String worldName = isle.config().worldName();
        if (pads != null) {
            for (IslandLaunchPads.PadInfo pad : pads.padInfo()) {
                if (!pad.world().equalsIgnoreCase(worldName)) {
                    continue;
                }
                out.add(new Marker(pad.id(), pad.label(), destination(pad.id()),
                        (pad.minX() + pad.maxX()) / 2.0d + 0.5d, Math.max(pad.minY(), pad.maxY()) + 1.0d,
                        (pad.minZ() + pad.maxZ()) / 2.0d + 0.5d, true));
            }
        }
        for (OriginConfig.Flight flight : isle.config().flights().values()) {
            double[] m = flight.marker();
            out.add(new Marker("flight:" + flight.id(), flight.name(), flight.destination(), m[0], m[1], m[2], false));
        }
        return out;
    }

    public static String destination(String padId) {
        if (padId == null) {
            return "";
        }
        String known = DESTINATIONS.get(padId.toLowerCase(Locale.ROOT));
        if (known != null) {
            return known;
        }
        String key = padId.toLowerCase(Locale.ROOT);
        int to = key.indexOf("_to_");
        return to >= 0 ? OriginText.pretty(key.substring(to + 4)) : OriginText.pretty(key);
    }

    /** Every 10 ticks: the columns of light and walk-up previews. */
    void tick(List<Player> onIsle, long tick) {
        if (onIsle.isEmpty()) {
            clearPillars();
            return;
        }
        List<Marker> markers = markers();
        long now = System.currentTimeMillis();
        World world = onIsle.get(0).getWorld();
        Set<String> known = new java.util.HashSet<>();
        for (Marker m : markers) {
            known.add(m.id());
            LightPillar pillar = pillars.get(m.id());
            if (pillar != null && !pillar.alive()) {
                pillars.remove(m.id());
                pillar = null;
            }
            for (Player player : onIsle) {
                OriginProfile profile = isle.profiles().get(player);
                Location at = player.getLocation();
                double dx = at.getX() - m.x();
                double dy = at.getY() - m.y();
                double dz = at.getZ() - m.z();
                double d2 = dx * dx + dz * dz;
                boolean sees = profile.particles && d2 < PILLAR_RANGE * PILLAR_RANGE && Math.abs(dy) < 60;
                if (sees) {
                    if (pillar == null && world != null) {
                        pillar = LightPillar.at(isle.plugin(), new Location(world, m.x(), m.y(), m.z()),
                                PILLAR_WIDTH, PILLAR_HEIGHT);
                        if (pillar != null) {
                            pillars.put(m.id(), pillar);
                        }
                    }
                    if (pillar != null) {
                        pillar.show(player);
                    }
                } else if (pillar != null) {
                    pillar.hide(player);
                }
                if (d2 < 5.5 * 5.5 && Math.abs(dy) < 4.0d && !isle.flight().flying(player)) {
                    Long cool = previewCool.get(player.getUniqueId());
                    if (cool == null || now >= cool) {
                        previewCool.put(player.getUniqueId(), now + 20_000L);
                        preview(player, m);
                    }
                }
            }
            if (pillar != null) {
                pillar.tick();
                if (pillar.unseen()) {
                    pillar.remove();
                    pillars.remove(m.id());
                }
            }
        }
        // a pad that was taken out of the config keeps no light
        pillars.entrySet().removeIf(e -> {
            if (known.contains(e.getKey())) {
                return false;
            }
            e.getValue().remove();
            return true;
        });
    }

    /** Takes every column of light away (the isle stops, or nobody is on it). */
    void clearPillars() {
        for (LightPillar pillar : pillars.values()) {
            pillar.remove();
        }
        pillars.clear();
    }

    private void preview(Player player, Marker m) {
        String to = m.to().isBlank() ? "" : " §8· §7to §f" + m.to();
        String state = "";
        if (m.islandPad()) {
            IslandLaunchPads pads = isle.plugin().getLaunchPads();
            if (pads != null && !pads.openFor(player, m.id())) {
                state = de.aetherion.core.exile.Say.t(player,
                        " §8· §csealed §7— the Surveyor's stamp opens it",
                        " §8· §czu §7— der Stempel des Surveyors öffnet es");
            }
        }
        boolean known = isle.profiles().get(player).rides.contains(rideKey(m.id()));
        OriginText.bar(player, "§b⇗ §f" + m.label() + to + state + (known ? "" : " §8· §enew"));
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_AMBIENT, SoundCategory.PLAYERS, 0.35f, 1.8f);
    }

    private static String rideKey(String markerId) {
        return markerId.startsWith("flight:") ? markerId : "pad:" + markerId;
    }

    // ------------------------------------------------------------------ hooks

    void launched(Player player, String padId) {
        String to = destination(padId);
        if (padId != null && padId.toLowerCase(Locale.ROOT).startsWith("origin_to")) {
            OriginText.card(player, "§b⇗ §fSkyway", "§7to §f" + to, 30);
        }
        record(player, "pad:" + padId, OriginText.pretty(padId) + (to.isBlank() ? "" : " → " + to));
    }

    void landed(Player player, String padId) {
        if (padId == null || !padId.toLowerCase(Locale.ROOT).endsWith("_to_origin")) {
            return;
        }
        OriginConfig.District district = isle.config().districtAt(player.getLocation());
        OriginText.bar(player, "§6✦ Back on Origin" + (district == null ? "" : " §8· " + district.colored()));
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.PLAYERS, 0.6f, 1.2f);
    }

    void sealed(Player player, String padId) {
        long now = System.currentTimeMillis();
        Long cool = sealedCool.get(player.getUniqueId());
        if (cool != null && now < cool) {
            return;
        }
        sealedCool.put(player.getUniqueId(), now + 30_000L);
        player.sendMessage(de.aetherion.core.exile.Say.t(player,
                "§7Cobb Kettleby's skyway ledger writes you in once the §bSurveyor§7 has stamped your first blueprint tool.",
                "§7Cobb Kettlebys Skyway-Buch trägt dich ein, sobald der §bSurveyor§7 dein erstes Blueprint-Werkzeug gestempelt hat."));
    }

    void rodeFlight(Player player, OriginConfig.Flight flight) {
        record(player, "flight:" + flight.id(), flight.name());
        isle.compass().rode(player, "flight:" + flight.id());
    }

    void rodeUpdraft(Player player, OriginConfig.Updraft draft) {
        record(player, "updraft:" + draft.id(), draft.name());
        isle.compass().rode(player, "updraft:" + draft.id());
    }

    private void record(Player player, String key, String name) {
        OriginProfile profile = isle.profiles().get(player);
        if (!profile.rides.add(key)) {
            return;
        }
        profile.dirty = true;
        long paid = isle.pay(player, key.startsWith("updraft:") ? "updraft" : "skyway", 80L);
        de.aetherion.core.api.ActionBarLane.show(player, "§b⇗ New skyway §8· §f" + name + (paid > 0 ? " §8· §6+" + paid + " coins" : "")
                + " §8· §7" + ridden(profile) + "/" + allRides().size(), 70);
        Set<String> all = allRides();
        if (profile.rides.containsAll(all) && profile.mark("skyrider")) {
            OriginText.card(player, "§b§lSkyrider", "§7Every skyway, glide and updraft on Origin", 60);
            long bonus = isle.pay(player, "skyrider", 1000L);
            player.sendMessage("§b✦ Skyrider §8· §6+" + OriginText.coins(bonus) + " coins");
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.8f, 1.2f);
        }
    }

    /** Everything that counts for Skyrider: Origin's outbound island pads, the flights and the updrafts. */
    public Set<String> allRides() {
        Set<String> out = new LinkedHashSet<>();
        IslandLaunchPads pads = isle.plugin().getLaunchPads();
        if (pads != null) {
            for (IslandLaunchPads.PadInfo pad : pads.padInfo()) {
                if (pad.id().toLowerCase(Locale.ROOT).startsWith("origin_to")) {
                    out.add("pad:" + pad.id());
                }
            }
        }
        for (String id : isle.config().flights().keySet()) {
            out.add("flight:" + id);
        }
        for (String id : isle.config().updrafts().keySet()) {
            out.add("updraft:" + id);
        }
        return out;
    }

    public int ridden(OriginProfile profile) {
        int n = 0;
        for (String key : allRides()) {
            if (profile.rides.contains(key)) {
                n++;
            }
        }
        return n;
    }

    /** For menus: [key, label, to, x, y, z]. */
    public List<Object[]> catalog() {
        List<Object[]> out = new ArrayList<>();
        for (Marker m : markers()) {
            out.add(new Object[]{rideKey(m.id()), m.label(), m.to(), m.x(), m.y(), m.z()});
        }
        for (OriginConfig.Updraft draft : isle.config().updrafts().values()) {
            out.add(new Object[]{"updraft:" + draft.id(), draft.name(), "up", draft.floor()[0], draft.floor()[1], draft.floor()[2]});
        }
        return out;
    }

    void forget(UUID id) {
        previewCool.remove(id);
        sealedCool.remove(id);
    }
}
