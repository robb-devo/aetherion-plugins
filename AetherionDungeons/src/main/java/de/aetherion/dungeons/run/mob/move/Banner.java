package de.aetherion.dungeons.run.mob.move;

import de.aetherion.core.api.Vfx;
import de.aetherion.dungeons.run.mob.Monster;
import de.aetherion.dungeons.run.mob.Move;
import de.aetherion.dungeons.run.mob.MoveKit;
import de.aetherion.dungeons.run.mob.MoveSpec;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import de.aetherion.dungeons.run.mob.MonsterKind;

import org.bukkit.Material;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * The Page's banner: planted where the Page stands. While it stands, the monsters round it shrug off a share of
 * every hit (Monsters hardens them); it has its own health and is cut down like a monster.
 */
final class Banner implements Move {

    private static final String PLANTED = "banner";

    @Override
    public Action start(Monster self, Player target, MoveSpec spec, MoveKit kit) {
        if (self.notes.get(PLANTED) instanceof Monster standing && standing.alive()) {
            return null;
        }
        kit.hold(self, true);
        Location at = self.mob.getLocation();
        Vfx.telegraph(at.clone().add(0, 0.1, 0), spec.d("radius"), spec.windup(), Vfx.GOLD);
        kit.sounds.at(at, "tell");
        return new Action() {
            int t;

            @Override
            public boolean tick() {
                if (++t < spec.windup()) {
                    return true;
                }
                MonsterKind kind = new MonsterKind("banner", "War Banner", MonsterKind.Role.CASTER, "ZOMBIE",
                        1.0, self.kind.blows(), 0.0, 1.0, 1.0, "mob_banner", List.of());
                Monster banner = kit.host.monsters().spawn(kind, at, self.room,
                        Math.max(1.0, self.maxHealth * spec.d("health-share")), true);
                // the court's banner is a part of the planter's body (never worn, docs/dungeons/BODIES_F3.md): drawn
                // 16 px to the block with its foot 1.4 blocks under the display; the vanilla stand-in needs 2.2
                ItemStack modelled = kit.part(self, "banner", null);
                ItemDisplay cloth = modelled != null
                        ? kit.thrown(at.clone().add(0, 1.4, 0), modelled, 1.0f)
                        : kit.thrown(at.clone().add(0, 1.4, 0), new ItemStack(Material.RED_BANNER), 2.2f);
                banner.notes.put("cloth", cloth);
                self.notes.put(PLANTED, banner);
                kit.sounds.at(at, "banner-plant");
                Vfx.ring(at.clone().add(0, 0.1, 0), Vfx.GOLD, spec.d("radius"), 20);
                return false;
            }
        };
    }
}
