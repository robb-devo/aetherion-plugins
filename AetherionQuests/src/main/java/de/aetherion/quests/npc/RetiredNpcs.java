package de.aetherion.quests.npc;

import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.service.QuestNPCSpawnService;

import java.util.List;

/**
 * NPCs whose place in the world is gone. On every start their saved row and any body still standing are removed,
 * so no server keeps one by accident.
 * <ul>
 *   <li>{@code amethyst_mines_guide}, the Crystal Guide: the Amethyst Mine is gone (Robb 2026-12-04, again: "warum
 *       gibt es den amethyst guide noch").</li>
 * </ul>
 */
public final class RetiredNpcs {

    public static final List<String> IDS = List.of("amethyst_mines_guide");

    private RetiredNpcs() {
    }

    public static void sweep(AetherionQuests plugin) {
        if (plugin == null) {
            return;
        }
        QuestNPCSpawnService spawn = new QuestNPCSpawnService();
        for (String id : IDS) {
            try {
                if (spawn.forget(id)) {
                    plugin.getLogger().info("Retired NPC removed: " + id + ".");
                }
            } catch (RuntimeException failure) {
                plugin.getLogger().warning("Could not remove retired NPC " + id + ": " + failure.getMessage());
            }
        }
    }
}
