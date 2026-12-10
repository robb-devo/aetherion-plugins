package de.aetherion.bossengine.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.entity.Player;

import java.util.Map;

/**
 * German screen titles of the story bosses (Hollow Sun, Aetherion, Nihil, Seraphine). The directors keep writing
 * English; the title helpers pass each line through {@link #title} and German clients read the German one.
 */
public final class BossTitlesDe {

    private static final Map<String, String> DE = Map.ofEntries(
            // Pathwarden (death)
            Map.entry("&4PATHWARDEN FALLS", "&4PATHWARDEN FÄLLT"),
            Map.entry("&7The iron gives way.", "&7Das Eisen gibt nach."),
            // what the bosses' templates say (YAML DIALOG): the Hollow Sun, Aetherion
            Map.entry("&6&lThe Hollow Sun&7: &fI burned for ten thousand years. &cI can burn brighter.",
                    "&6&lThe Hollow Sun&7: &fIch habe zehntausend Jahre gebrannt. &cIch kann heller brennen."),
            Map.entry("&5&lThe Hollow Sun&7: &dEvery star falls. &5Fall with me.",
                    "&5&lThe Hollow Sun&7: &dJeder Stern fällt. &5Fall mit mir."),
            Map.entry("&6&lThe Hollow Sun &7has returned to the sky.", "&6&lDie Hollow Sun &7ist in den Himmel zurückgekehrt."),
            Map.entry("&5&lAetherion&7: &6This chamber is not the sky. Try anyway.",
                    "&5&lAetherion&7: &6Diese Kammer ist nicht der Himmel. Versuch es trotzdem."),
            Map.entry("&5&lAetherion&7: &bYou wanted the set. Earn the bruise.",
                    "&5&lAetherion&7: &bDu wolltest das Set. Verdien dir die Narbe."),
            Map.entry("&5&lAetherion&7: &8The armor remembers who bled for it.",
                    "&5&lAetherion&7: &8Die Rüstung erinnert sich, wer für sie geblutet hat."),
            Map.entry("&5&lAetherion&7: &fA dungeon. How quaint. &cShow me.",
                    "&5&lAetherion&7: &fEin Verlies. Wie niedlich. &cZeig es mir."),
            Map.entry("&5&lAetherion&7: &fThe set is not a souvenir.", "&5&lAetherion&7: &fDas Set ist kein Andenken."),
            Map.entry("&5&lAetherion&7: &fFine. Take a piece. Not the whole myth.",
                    "&5&lAetherion&7: &fGut. Nimm ein Stück. Nicht den ganzen Mythos."),
            Map.entry("&6The Hollow Reliquary &7burned out. &8Its shares were handed over.",
                    "&6Das Hollow-Reliquiar &7ist ausgebrannt. &8Die Anteile wurden übergeben."),
            // Hollow Sun
            Map.entry("&6&lTHE HOLLOW SUN", "&6&lDIE HOHLE SONNE"),
            Map.entry("&7A star fell. It wears the forge home.", "&7Ein Stern fiel. Er trägt die Schmiede."),
            Map.entry("&f&lLAST LIGHT", "&f&lLETZTES LICHT"),
            Map.entry("&aBreak the core before it ignites!", "&aZerbrich den Kern, bevor er zündet!"),
            Map.entry("&a&lCORE FRACTURED", "&a&lKERN GEBORSTEN"),
            Map.entry("&7He is open — hit him!", "&7Er ist offen – schlag zu!"),
            Map.entry("&c&lRED GIANT", "&c&lROTER RIESE"),
            Map.entry("&7It swells. It does not stop swelling.", "&7Er schwillt an. Und hört nicht auf."),
            Map.entry("&cThe star is failing.", "&cDer Stern erlischt."),
            Map.entry("&4&l☄ STARFALL", "&4&l☄ STERNENFALL"),
            Map.entry("&fLeave the red. &7Then jump the rings.", "&fRaus aus dem Roten, &7dann über die Ringe."),
            Map.entry("&5&lCOLLAPSE", "&5&lKOLLAPS"),
            Map.entry("&7What is left of me is heavier than light.", "&7Was von mir bleibt, ist schwerer als Licht."),
            Map.entry("&6The Hollow Sun &7is back in the sky", "&6Die Hohle Sonne &7ist zurück am Himmel"),
            Map.entry("&7Crack the core faster next time.", "&7Knack den Kern nächstes Mal schneller."),
            Map.entry("&4CRUSHED", "&4ZERMALMT"),
            Map.entry("&7Starfall: leave the red disc.", "&7Sternenfall: raus aus der roten Scheibe."),
            Map.entry("&6GRAVITY MACE", "&6SCHWERKRAFT-KEULE"),
            Map.entry("&7Leave the lit cone before it lands.", "&7Raus aus dem leuchtenden Kegel, bevor er einschlägt."),
            Map.entry("&eCORONA", "&eKORONA"),
            Map.entry("&7Back out of the ring. Then punish.", "&7Raus aus dem Ring. Dann bestrafen."),
            Map.entry("&cSOLAR FLARE", "&cSONNENERUPTION"),
            Map.entry("&7Run ahead of the beams — or jump them.", "&7Lauf den Strahlen davon – oder spring drüber."),
            Map.entry("&cPROMINENCE", "&cPROTUBERANZ"),
            Map.entry("&7The lava throws where the line points.", "&7Die Lava fliegt dorthin, wo die Linie zeigt."),
            Map.entry("&5EVENT HORIZON", "&5EREIGNISHORIZONT"),
            Map.entry("&7Walk away from the dark. Never into the red.", "&7Weg vom Dunkel. Nie ins Rote."),
            Map.entry("&5FOLD", "&5FALTUNG"),
            Map.entry("&7The violet sigil is where he lands. Leave it.", "&7Wo das violette Siegel ist, landet er. Geh da weg."),
            // Aetherion, Sovereign of the Ashen Sky
            Map.entry("&7Sovereign of the Ashen Sky", "&7Herrscher des Aschehimmels"),
            Map.entry("&5&lCHAINED", "&5&lANGEKETTET"),
            Map.entry("&7The Throne claims him. &fStrike now.", "&7Der Thron hält ihn. &fJetzt zuschlagen."),
            Map.entry("&4&l☀ THE LAST SKY", "&4☀ LETZTER HIMMEL"),
            Map.entry("&bShelter in the soul wards — &fnow.", "&bIn die Seelenschilde – &fjetzt."),
            Map.entry("&6&lUNCHAINED", "&6&lENTFESSELT"),
            Map.entry("&7The last sky burns inside him now.", "&7Der letzte Himmel brennt jetzt in ihm."),
            Map.entry("&5&lTHRONE ECLIPSE", "&5&lTHRONFINSTERNIS"),
            // What the Exile bosses say: it left the chat for the caption plate (BossSay.said).
            Map.entry("&6&lThe Hollow Sun&7: &f…up. &eTake me back up.", "&6&lDie Hohle Sonne&7: &f…hinauf. &eBringt mich wieder hinauf."),
            Map.entry("&c&lThe Hollow Sun&7: &fFeel that? &cI am getting bigger.", "&c&lDie Hohle Sonne&7: &fSpürst du das? &cIch werde größer."),
            Map.entry("&c&lThe Hollow Sun&7: &fNo — not like this — &4I am going out —", "&c&lDie Hohle Sonne&7: &fNein – nicht so – &4ich erlösche –"),
            Map.entry("&6&lThe Hollow Sun&7: &fI fell for a thousand years. &eYou will not keep me down here.", "&6&lDie Hohle Sonne&7: &fTausend Jahre bin ich gefallen. &eIhr haltet mich nicht hier unten."),
            Map.entry("&f&lThe Hollow Sun&7: &fIf I go dark, &lI take the sky with me.", "&f&lDie Hohle Sonne&7: &fWenn ich erlösche, &lnehme ich den Himmel mit."),
            Map.entry("&5&lThe Hollow Sun&7: &7…you cracked a star.", "&5&lDie Hohle Sonne&7: &7…ihr habt einen Stern zerbrochen."),
            Map.entry("&8…the light goes out.", "&8…das Licht geht aus."),
            Map.entry("&5&lThe Hollow Sun&7: &fWhat is left of me is heavier than light.", "&5&lDie Hohle Sonne&7: &fWas von mir bleibt, ist schwerer als Licht."),
            Map.entry("&6&lThe Hollow Sun &fwent supernova. &7The sky took it back.", "&6&lDie Hohle Sonne &fwurde zur Supernova. &7Der Himmel nahm sie zurück."),
            Map.entry("&8…and the sky is quiet again.", "&8…und der Himmel ist wieder still."),
            Map.entry("&5&lAetherion&7: &fNo— not the Throne— &cnot again—", "&5&lAetherion&7: &fNein – nicht der Thron – &cnicht noch einmal –"),
            Map.entry("&5&lAetherion&7: &fEnough games. &dI will show you the whole sky—", "&5&lAetherion&7: &fGenug gespielt. &dIch zeige euch den ganzen Himmel –"),
            Map.entry("&5&lAetherion&7: &cChains? &fI was a sky before this Throne was a pebble.", "&5&lAetherion&7: &cKetten? &fIch war ein Himmel, als dieser Thron ein Kiesel war."),
            Map.entry("&5&lAetherion&7: &fA dungeon. How quaint. &cKneel, or burn standing.", "&5&lAetherion&7: &fEin Verlies. Wie niedlich. &cKniet, oder brennt im Stehen."),
            Map.entry("&8&oThe Throne&7: &fKneel, Sovereign.", "&8&oDer Thron&7: &fKnie nieder, Herrscher."),
            Map.entry("&8…the sky goes out.", "&8…der Himmel erlischt."),
            Map.entry("&6&lAetherion&7: &fI am the last sky. &cBurn beneath it.", "&6&lAetherion&7: &fIch bin der letzte Himmel. &cBrennt darunter."),
            Map.entry("&8&oThe Throne&7: &fStay.", "&8&oDer Thron&7: &fBleib."),
            Map.entry("&8The Throne keeps what it burns.", "&8Der Thron behält, was er verbrennt."),
            Map.entry("&5&lAetherion&7: &fFine. Take a piece of me. &8Not the sky.", "&5&lAetherion&7: &fGut. Nehmt ein Stück von mir. &8Nicht den Himmel."),
            Map.entry("&8&oThe Throne&7: &fGive it back.", "&8&oDer Thron&7: &fGib es zurück."),
            Map.entry("&5&lAetherion &7fell. &8The Throne kept the sky, as it always does.", "&5&lAetherion &7ist gefallen. &8Der Thron behielt den Himmel, wie immer."),
            Map.entry("&8…and the ash settles on the Throne.", "&8…und die Asche legt sich auf den Thron."),
            Map.entry("&7&oA golden thread catches you and hauls you back to your seat. The play is not over.", "&7&oEin goldener Faden fängt dich und zieht dich zurück auf deinen Platz. Das Stück ist nicht vorbei."),
            Map.entry("&8&oThe void spits you back out. It is saving you for later.", "&8&oDie Leere spuckt dich wieder aus. Sie hebt dich für später auf."),
            Map.entry("&8&oThe void spits you back out. Nothing down there wants you. Not yet.", "&8&oDie Leere spuckt dich wieder aus. Nichts dort unten will dich. Noch nicht."),
            Map.entry("&6✦ &eThe dying star calls. &7The arena is forming…", "&6✦ &eDer sterbende Stern ruft. &7Die Arena entsteht…"),
            Map.entry("is scattered into light.", "wird zu Licht zerstreut."),
            Map.entry("&6✦ &7Your starseed from Helios has been delivered.", "&6✦ &7Deine Sternensaat von Helios wurde dir zugestellt."),
            Map.entry("&6✦ &7The star brought you back.", "&6✦ &7Der Stern hat dich zurückgebracht."),
            Map.entry("&6✦ &7Your starseed was delivered to you.", "&6✦ &7Deine Sternensaat wurde dir zugestellt."),
            Map.entry("&7&o[Server: Saving the game (this may take a moment!)]", "&7&o[Server: Spiel wird gespeichert (das kann einen Moment dauern!)]"),
            Map.entry("&7&o[Server: Saved the game]", "&7&o[Server: Spiel gespeichert]"),
            Map.entry("&8The last ash remembers the sky", "&8Die Asche erinnert sich an den Himmel"),
            Map.entry("&8&lTHE LAST SKY", "&8&lLETZTER HIMMEL"),
            Map.entry("&7…is shut.", "&7…ist verschlossen."),
            Map.entry("&8&l✦ ASH NOVA ✦", "&8&l✦ ASCHENOVA ✦"),
            Map.entry("&5The Throne takes the sky back.", "&5Der Thron holt sich den Himmel zurück."),
            Map.entry("&bSHELTERED", "&bGESCHÜTZT"),
            Map.entry("&7The Throne kept you.", "&7Der Thron hat dich bewahrt."),
            Map.entry("&4BURNED", "&4VERBRANNT"),
            Map.entry("&7The Last Sky: shelter in a soul ward.", "&7Der Letzte Himmel: in einen Seelenschild."),
            Map.entry("&6&lASHEN WAKE", "&6&lASCHESPUR"),
            Map.entry("&7He burns a lane across the Throne. &fLeave the lane.", "&7Er brennt eine Bahn über den Thron. &fRaus aus der Bahn."),
            Map.entry("&6&lCINDERFALL", "&6&lGLUTREGEN"),
            Map.entry("&7He spits the Throne's ash. &fLeave the ember rings.", "&7Er spuckt die Asche des Throns. &fRaus aus den Glutringen."),
            Map.entry("&c&lTALON DIVE", "&c&lKRALLENSTURZ"),
            Map.entry("&7You are marked. &fKeep moving, then leave the ring.", "&7Du bist markiert. &fBleib in Bewegung, dann raus aus dem Ring."),
            Map.entry("&6&lSKYFIRE", "&6&lHIMMELSFEUER"),
            Map.entry("&7Orbs land where the ember rings bloom. &fSidestep.", "&7Kugeln schlagen ein, wo Glutringe aufblühen. &fAusweichen."),
            Map.entry("&4&lSOVEREIGN'S FALL", "&4&lSTURZ DES HERRSCHERS"),
            Map.entry("&7He falls like a star. &fLeave the circle — then stand between the spokes.",
                    "&7Er fällt wie ein Stern. &fRaus aus dem Kreis – dann zwischen die Speichen."),
            Map.entry("&c&lTAIL SWEEP", "&c&lSCHWANZHIEB"),
            Map.entry("&7The rear arc is about to be swept. &fGet in front of him — or far away.",
                    "&7Gleich fegt er den Bogen hinter sich. &fVor ihn – oder weit weg."),
            Map.entry("&6&lASHFIRE BREATH", "&6&lASCHEFEUER-ATEM"),
            Map.entry("&7It sweeps the way the arrows point. &fGet behind him.", "&7Er fegt in Pfeilrichtung. &fHinter ihn."),
            Map.entry("&6&lTHRONE ERUPTION", "&6&lTHRONAUSBRUCH"),
            Map.entry("&7Three rings of fire. &fStand in the blue gaps.", "&7Drei Feuerringe. &fStell dich in die blauen Lücken."),
            Map.entry("&c&lLUNGE", "&c&lSTURMANGRIFF"),
            Map.entry("&7He hurls himself down the lane. &fSidestep.", "&7Er wirft sich die Bahn hinunter. &fAusweichen."),
            Map.entry("&e&lCLAW", "&e&lKLAUE"),
            Map.entry("&7Yellow &e! &7over his head: &fparry it as it lands.", "&7Gelbes &e! &7über seinem Kopf: &fparieren, wenn es trifft."),
            Map.entry("&5&lCHAIN LASH", "&5&lKETTENPEITSCHE"),
            Map.entry("&7He thrashes a chain. &fGet off its glowing line.", "&7Er peitscht mit einer Kette. &fRunter von der leuchtenden Linie."),
            // Nihil, the World Eater
            Map.entry("&7the World Eater", "&7der Weltenfresser"),
            Map.entry("&8It ate the stars.", "&8Es hat die Sterne gefressen."),
            Map.entry("&8Can't keep up! Server overloaded?", "&8Kommt nicht mit! Server überlastet?"),
            Map.entry("&dIt is eating the rules.", "&dEs frisst die Regeln."),
            Map.entry("&5It has become the edge of the world.", "&5Es ist zum Rand der Welt geworden."),
            Map.entry("&4It ate the world.", "&4Es hat die Welt gefressen."),
            Map.entry("&8It is still hungry.", "&8Es hat immer noch Hunger."),
            Map.entry("&7Generating world", "&7Welt wird generiert"),
            Map.entry("&f&lWORLD SAVED", "&f&lWELT GERETTET"),
            Map.entry("&7Nihil ate itself. &8The Seed regrows.", "&7Nihil fraß sich selbst. &8Der Samen wächst."),
            // The Unbroken
            Map.entry("&7&lTHE UNBROKEN", "&7&lDER UNGEBROCHENE"),
            Map.entry("&8the floor of the world", "&8der Boden der Welt"),
            Map.entry("&5The press breaks.", "&5Die Presse bricht."),
            Map.entry("&7The floor of the world is broken.", "&7Der Boden der Welt ist gebrochen."),
            // Seraphine, the Hanging Saint
            Map.entry("&6the Hanging Saint", "&6die Gehängte Heilige"),
            Map.entry("&7&oThe Hand descends.", "&7&oDie Hand senkt sich."),
            Map.entry("&4&oUnstrung.", "&4&oDie Fäden sind durch."),
            Map.entry("&f&oCurtain.", "&f&oVorhang."),
            Map.entry("&7Seraphine, the Hanging Saint", "&7Seraphine, die Gehängte Heilige")
    );

    private static final String SPAT = "&7It spat out &f";

    private BossTitlesDe() {
    }

    /**
     * True only for a player who CHOSE German as the network language (/language, the hub's picker). The network is
     * English: a German client is no reason to show German (Robb 2026-12-10), the player's own choice is.
     */
    public static boolean german(Player player) {
        return player != null && de.aetherion.core.api.AetherServices.german(player);
    }

    /** The line for this player: German for German clients when there is one, else as written. */
    public static String line(Player player, String english) {
        if (english == null || english.isEmpty() || !german(player)) {
            return english;
        }
        String de = DE.get(english);
        if (de != null) {
            return de;
        }
        if (english.startsWith(SPAT) && english.endsWith("&7.")) {
            return "&7Es spuckte &f" + english.substring(SPAT.length(), english.length() - 3) + "&7 wieder aus.";
        }
        return english;
    }

    public static Title title(Player player, String main, String sub, Title.Times times) {
        Component a = TextUtil.component(line(player, main));
        Component b = TextUtil.component(line(player, sub));
        return Title.title(a, b, times);
    }
}
