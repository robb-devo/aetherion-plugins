package de.aetherion.quests.lang;

import de.aetherion.core.network.NetworkLang;
import de.aetherion.quests.AetherionQuests;
import de.aetherion.quests.data.PlayerQuestStorage;

import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Player language preference (quests, hints, and everything that reads Core's language service).
 *
 * <p>Since 2026-11-29 the choice is the network's ({@link NetworkLang}, asked once on the hub): it wins over this
 * server's own copy, which follows it; a choice this server made before (or makes with {@code /language}) goes to
 * the network too, so the latest one holds everywhere.
 */
public final class PlayerLang {

    private PlayerLang() {
    }

    public static LangCode of(Player player) {
        if (player == null) {
            return LangCode.EN;
        }
        return of(player.getUniqueId());
    }

    public static LangCode of(UUID uuid) {
        PlayerQuestStorage storage = storage();
        if (storage == null || uuid == null) {
            return LangCode.EN;
        }
        sync(storage, uuid);
        return storage.getLanguage(uuid);
    }

    public static boolean hasChosen(Player player) {
        if (player == null) {
            return true;
        }
        PlayerQuestStorage storage = storage();
        if (storage == null) {
            return true;
        }
        sync(storage, player.getUniqueId());
        return storage.hasLanguageChoice(player.getUniqueId());
    }

    public static void set(Player player, LangCode code) {
        if (player == null || code == null) {
            return;
        }
        PlayerQuestStorage storage = storage();
        if (storage == null) {
            return;
        }
        storage.setLanguage(player.getUniqueId(), code);
        NetworkLang.set(player.getUniqueId(), code.id());
        de.aetherion.core.api.AetherServices.notifyLangChanged(player);
    }

    /** the network's choice wins; an older choice of this server's own goes to the network once */
    private static void sync(PlayerQuestStorage storage, UUID id) {
        String network = NetworkLang.get(id);
        if (network != null) {
            LangCode code = LangCode.parse(network);
            if (!storage.hasLanguageChoice(id) || storage.getLanguage(id) != code) {
                storage.setLanguage(id, code);
            }
        } else if (storage.hasLanguageChoice(id) && NetworkLang.available()) {
            NetworkLang.set(id, storage.getLanguage(id).id());
        }
    }

    private static PlayerQuestStorage storage() {
        AetherionQuests plugin = AetherionQuests.getInstance();
        return plugin == null ? null : plugin.getPlayerQuestStorage();
    }
}
