package de.aetherion.mining.isle;

import de.aetherion.core.api.Vfx;
import de.aetherion.core.npc.FancyNpcFacade;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * The cast at their own work while you watch from a little way off: Brann hammers at the Deep Forge (sparks, the
 * clang), Nan stirs the pot (steam), Otto stamps a contract, Ilse taps a specimen (an amethyst glint), Wick trims his
 * lamp, Hollis rattles the chain of his. Only while somebody is between a few steps and twenty blocks away: closer
 * and they turn to you (FancyNpcs), further and nobody sees it. Called from {@link MineCast}'s tick (every 10 ticks).
 */
final class CastIdle {

    private static final double NEAR = 7.5;
    private static final double FAR = 20.0;

    private final MineIsle isle;
    private final Map<MineRole, Integer> beat = new EnumMap<>(MineRole.class);
    private boolean warned;

    CastIdle(MineIsle isle) {
        this.isle = isle;
    }

    /** {@code standing}: where each placed body is now. Never throws: the cast's own barks run after this. */
    void tick(Map<MineRole, Location> standing) {
        if (!isle.plugin().getConfig().getBoolean("mine-scenes.cast-idle", true)) {
            return;
        }
        try {
            work(standing);
        } catch (RuntimeException | LinkageError error) {
            if (!warned) {
                warned = true;
                isle.plugin().getLogger().log(Level.WARNING, "Mine cast idle work failed (logged once)", error);
            }
        }
    }

    private void work(Map<MineRole, Location> standing) {
        for (Map.Entry<MineRole, Location> entry : standing.entrySet()) {
            MineRole role = entry.getKey();
            Location at = entry.getValue();
            double nearest = Double.MAX_VALUE;
            for (Player player : at.getWorld().getPlayers()) {
                nearest = Math.min(nearest, player.getLocation().distanceSquared(at));
            }
            if (nearest < NEAR * NEAR || nearest > FAR * FAR) {
                continue;
            }
            int now = beat.merge(role, 1, Integer::sum);
            if (now % every(role) == 0) {
                work(role, at);
            }
        }
    }

    private static int every(MineRole role) {
        return switch (role) {
            case FORGEMASTER -> 2;
            case COOK -> 4;
            case CLERK -> 5;
            case ASSAYER -> 6;
            case LAMPWARDEN -> 8;
            case HERMIT -> 9;
        };
    }

    private void work(MineRole role, Location at) {
        Location spot = at.clone();
        if (role == MineRole.FORGEMASTER) {
            // Brann turns to his anvil to work: the one up top since he moved, the Deep Forge where he still stands below
            for (String key : new String[] {"forge-prop.forgehand", "forge-prop.deep"}) {
                Location forge = MineWorld.point(isle.plugin(), isle.plugin().getConfig().getString(key));
                if (forge != null && forge.getWorld() == at.getWorld() && forge.distanceSquared(at) < 64) {
                    spot.setYaw((float) Math.toDegrees(Math.atan2(-(forge.getX() - at.getX()), forge.getZ() - at.getZ())));
                    break;
                }
            }
        }
        swing(role, spot);
        Vector ahead = spot.getDirection().setY(0);
        if (ahead.lengthSquared() < 1e-6) {
            ahead = new Vector(0, 0, 1);
        }
        Location hands = spot.clone().add(ahead.normalize().multiply(0.6)).add(0, 1.05, 0);
        switch (role) {
            case FORGEMASTER -> {
                at.getWorld().playSound(hands, Sound.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.3f, 1.25f + (float) Math.random() * 0.2f);
                Vfx.spark(hands, Vfx.FIRE, 0.7);
            }
            case COOK -> {
                at.getWorld().playSound(hands, Sound.BLOCK_BREWING_STAND_BREW, SoundCategory.BLOCKS, 0.3f, 0.8f);
                Vfx.mist(hands.clone().add(0, 0.2, 0), Vfx.PALE, 0.8, new Vector(0, 0.6, 0), 30);
            }
            case CLERK -> {
                at.getWorld().playSound(hands, Sound.BLOCK_WOODEN_BUTTON_CLICK_ON, SoundCategory.BLOCKS, 0.5f, 0.7f);
                at.getWorld().playSound(hands, Sound.ITEM_BOOK_PAGE_TURN, SoundCategory.BLOCKS, 0.4f, 1.0f);
            }
            case ASSAYER -> {
                at.getWorld().playSound(hands, Sound.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.BLOCKS, 0.5f, 1.3f);
                Vfx.spark(hands, Vfx.VOID, 0.5);
            }
            case LAMPWARDEN -> {
                at.getWorld().playSound(hands, Sound.ITEM_FLINTANDSTEEL_USE, SoundCategory.BLOCKS, 0.25f, 1.3f);
                Vfx.motes(hands.clone().add(0, 0.3, 0), Vfx.GOLD, 3, 0.25, new Vector(0, 0.8, 0), 20);
            }
            case HERMIT -> {
                at.getWorld().playSound(hands, Sound.BLOCK_CHAIN_STEP, SoundCategory.BLOCKS, 0.35f, 0.6f);
                Vfx.motes(hands.clone().add(0, 0.3, 0), Vfx.SOUL, 2, 0.2, new Vector(0, 0.6, 0), 24);
            }
        }
    }

    private static void swing(MineRole role, Location spot) {
        try {
            Object npc = FancyNpcFacade.getNpc(FancyNpcFacade.manager(), "ae_mine_" + role.id());
            if (npc == null) {
                return;
            }
            if (role == MineRole.FORGEMASTER) {
                FancyNpcFacade.setLocation(FancyNpcFacade.data(npc), spot);
            }
            FancyNpcFacade.moveForAll(npc, true);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // FancyNpcs went away
        }
    }
}
