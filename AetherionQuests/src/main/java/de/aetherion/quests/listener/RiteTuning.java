package de.aetherion.quests.listener;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.CoinAccess;
import de.aetherion.core.api.Stash;
import de.aetherion.items.world.BorderlandsRiteService;
import de.aetherion.items.world.SpiritCatcher;
import de.aetherion.quests.lang.LangPack;
import de.aetherion.quests.npc.QuestNPC;
import de.aetherion.quests.talk.TalkUx;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The Rite Warden re-tunes a spirit vial: hold a Borderlands Spirit out to him and he turns it into the vial of
 * another of the four rite bosses, for {@link #COST} coins. The catcher decides which boss a full vial calls (one
 * not beaten yet, in the Borderlands' order); this is how the choice stays the player's, without a gamble. Players
 * without the reply chips (classic chat) get the next boss in that order.
 */
final class RiteTuning {

    static final long COST = 40L;

    private RiteTuning() {
    }

    /** True when the player held a vial out to the Warden and he took the talk. */
    static boolean warden(Player player, QuestNPC warden) {
        if (player == null || warden == null) {
            return false;
        }
        String current;
        try {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (!BorderlandsRiteService.isSpirit(hand)) {
                return false;
            }
            current = BorderlandsRiteService.spiritBossId(hand);
        } catch (LinkageError | RuntimeException older) {
            return false;
        }
        List<String> others = new ArrayList<>();
        for (String id : SpiritCatcher.ORDER) {
            if (!id.equalsIgnoreCase(current)) {
                others.add(id);
            }
        }
        Strands.say(player, warden, LangPack.say(player, "strand.tune_offer",
                "That one calls {boss}. For {cost} coins I tune it to another. Which?")
                .replace("{boss}", FightRoad.bossName(current)).replace("{cost}", String.valueOf(COST)));
        TalkUx talk = TalkUx.get();
        if (talk == null || !talk.enabledFor(player)) {
            // classic chat: no chips, the next one in the order
            tune(player, warden, others.get(0));
            return true;
        }
        Strands.later(de.aetherion.quests.dialog.DialogPace.untilReplies(player), player, () -> {
            List<TalkUx.Choice> choices = new ArrayList<>();
            for (String id : others) {
                String name = FightRoad.bossName(id);
                choices.add(new TalkUx.Choice(name, NamedTextColor.RED, () -> tune(player, warden, id), false, name + "."));
            }
            String leave = LangPack.say(player, "strand.tune_leave.label", "Leave it");
            choices.add(new TalkUx.Choice(leave, NamedTextColor.GRAY, () -> Strands.say(player, warden,
                    LangPack.say(player, "strand.tune_left", "Then it stays as it is. The altar is a few steps east of here.")),
                    false, LangPack.say(player, "strand.tune_leave.echo", "Leave it as it is.")));
            talk.choices(player, warden.getId(), warden.getName(), choices);
        });
        return true;
    }

    private static void tune(Player player, QuestNPC warden, String bossId) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        ItemStack tuned;
        try {
            if (!BorderlandsRiteService.isSpirit(hand)) {
                Strands.say(player, warden, LangPack.say(player, "strand.tune_no_vial", "Hold the vial out to me, in your hand."));
                return;
            }
            tuned = BorderlandsRiteService.createSpirit(bossId);
        } catch (LinkageError | RuntimeException older) {
            return;
        }
        if (tuned == null) {
            return;
        }
        CoinAccess coins = AetherServices.coins();
        if (coins == null || !coins.take(player, COST)) {
            Strands.say(player, warden, LangPack.say(player, "strand.tune_poor", "Forty coins, {player}. The dead work for nothing; I don't."));
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        Stash.overflow(player, player.getInventory().addItem(tuned).values());
        player.playSound(player.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, SoundCategory.PLAYERS, 0.7f, 1.3f);
        Strands.say(player, warden, LangPack.say(player, "strand.tune_done", "Done. It calls {boss} now.")
                .replace("{boss}", FightRoad.bossName(bossId)));
    }
}
