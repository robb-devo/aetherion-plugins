package de.aetherion.bossengine.util;

import net.kyori.adventure.text.Component;

import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * German lines for what the Exile bosses tell on the action bar and on the big titles of the Helios fights: the
 * wind-up tells ("leave the cone"), the guard and opening notes, the spoils' answers. The directors keep writing
 * English; {@link #line} gives a German client the German one. Same rule as {@link BossTitlesDe}: only German
 * clients are touched, a line without an entry stays as written (and a test lists every literal that is missing).
 *
 * <p>A tell is often "TITLE &8| hint &8| meter &8| seconds": the line is looked up whole, then piece by piece
 * (pieces are split at the bar), so a meter or a counter in the middle stays as it is. A few lines carry a name or a
 * number; those are patterns.
 */
public final class BossBarsDe {

    private static final String SEP = " &8| ";

    private static final Map<String, String> DE = new LinkedHashMap<>();

    private static final Map<Pattern, String> PATTERNS = new LinkedHashMap<>();

    private static final Map<String, String> WORLDS = Map.ofEntries(
            Map.entry("void", "die Leere"),
            Map.entry("plains", "Ebenen"),
            Map.entry("desert", "Wüste"),
            Map.entry("snowy plains", "verschneite Ebenen"),
            Map.entry("mushroom fields", "Pilzinseln"),
            Map.entry("badlands", "Mesa"),
            Map.entry("crimson forest", "Karmesinwald"),
            Map.entry("warped forest", "Wirrwald"),
            Map.entry("basalt deltas", "Basaltdeltas"));

    private static void add(String en, String de) {
        DE.put(en, de);
    }

    private static void pattern(String regex, String de) {
        PATTERNS.put(Pattern.compile(regex), de);
    }

    static {
        // ---- The Hollow Sun and Aetherion: the tells over the hotbar
        add("&a✦ OPENING", "&a✦ GELEGENHEIT");
        add("&fhe is spent — hit him now", "&fer ist erschöpft – schlag jetzt zu");
        add("&fhis heart is bare — strike now", "&fsein Herz liegt frei – schlag zu");
        add("&eParried. &7The plates ring. &fThree in a row and his guard breaks.",
                "&ePariert. &7Die Platten klingen. &fDreimal hintereinander, und seine Deckung bricht.");
        add("&eParried. &7He rears back. &fThree in a row and his guard breaks.",
                "&ePariert. &7Er bäumt sich auf. &fDreimal hintereinander, und seine Deckung bricht.");
        add("&6&lGUARD BROKEN &7· the plates are down, the star is bare: &ffinish it",
                "&6&lDECKUNG GEBROCHEN &7· die Platten sind unten, der Stern liegt frei: &fmach ihn fertig");
        add("&6&lGUARD BROKEN &7· he is down, the heart is bare: &ffinish it",
                "&6&lDECKUNG GEBROCHEN &7· er liegt am Boden, das Herz ist frei: &fmach ihn fertig");
        add("&6&lGUARD BROKEN &7· its skull lies open: &ffinish it",
                "&6&lDECKUNG GEBROCHEN &7· der Schädel liegt offen: &fmach ihn fertig");
        add("&eParried. &7Its skull rocks. &fThree in a row and its guard breaks.",
                "&ePariert. &7Der Schädel wankt. &fDreimal hintereinander, und die Deckung bricht.");
        add("&f&l⚠ NOW", "&f&l⚠ JETZT");
        add("&fget off the lane!", "&fraus aus der Bahn!");
        add("&6☀ SOLAR LANCE", "&6☀ SONNENLANZE");
        add("&fstep off the lit lane", "&fraus aus der leuchtenden Bahn");
        add("&6⬇ GRAVITY MACE", "&6⬇ SCHWERKRAFT-KEULE");
        add("&fleave the cone", "&fraus aus dem Kegel");
        add("&e✹ CORONA", "&e✹ KORONA");
        add("&fback out of the ring", "&fraus aus dem Ring");
        add("&c☀ SOLAR FLARE", "&c☀ SONNENERUPTION");
        add("&frun with the light, or jump it", "&fmit dem Licht laufen oder drüberspringen");
        add("&f&l⟲ REVERSING", "&f&l⟲ UMKEHR");
        add("&fthe beams turn back", "&fdie Strahlen drehen um");
        add("&5● EVENT HORIZON", "&5● EREIGNISHORIZONT");
        add("&fwalk away from the dark", "&fweg vom Dunkel");
        add("&5◈ FOLD", "&5◈ FALTUNG");
        add("&fthe sigil is following you", "&fdas Siegel folgt dir");
        add("&fleave the sigil", "&fraus aus dem Siegel");
        add("&f☀ LAST LIGHT", "&f☀ LETZTES LICHT");
        add("&aBREAK THE CORE", "&aZERBRICH DEN KERN");
        add("&5◯ SHOCKWAVE", "&5◯ DRUCKWELLE");
        add("&6◯ SHOCKWAVE", "&6◯ DRUCKWELLE");
        add("&fJUMP the ring as it passes", "&fSPRING über den Ring, wenn er kommt");
        add("&c✹ IGNITION", "&c✹ ZÜNDUNG");
        add("&fget out of the ring", "&fraus aus dem Ring");
        add("&f&l⚠ IMPACT", "&f&l⚠ EINSCHLAG");
        add("&fOUT OF THE RED!", "&fRAUS AUS DEM ROTEN!");
        add("&4☄ STARFALL", "&4☄ STERNENFALL");
        add("&fget out of the red", "&fraus aus dem Roten");
        add("&c✖ MARKED", "&c✖ MARKIERT");
        add("&fthe dragon is coming for you", "&fder Drache kommt für dich");
        add("&4☄ MARKED", "&4☄ MARKIERT");
        add("&fa star is falling on you", "&fein Stern fällt auf dich");
        add("&f&l⚠ INTO THE WARDS!", "&f&l⚠ IN DIE SCHILDE!");
        add("&4☀ THE LAST SKY", "&4☀ DER LETZTE HIMMEL");
        add("&bstand in a soul ward", "&bin einen Seelenschild stellen");

        // ---- Seraphine, the Hanging Saint
        add("&6Gold thread &7— jump it.     &cCrimson thread &7— crouch under it.",
                "&6Goldener Faden &7– drüberspringen.     &cKarmesinfaden &7– drunter ducken.");
        add("&7&oListen to the music box. She cuts on the downbeat.",
                "&7&oHör auf die Spieluhr. Sie schneidet auf dem Schlag.");
        add("&7&oThe Hand lies where she dragged it. It will stop a needle.",
                "&7&oDie Hand liegt dort, wohin sie sie schleifte. Sie fängt eine Nadel ab.");
        add("&6✦ &fSomething is lowered from the flies…", "&6✦ &fAus dem Schnürboden wird etwas herabgelassen…");
        add("&7&oThe music box winds down…", "&7&oDie Spieluhr läuft aus…");
        add("&7The music box is closing.", "&7Die Spieluhr schließt sich.");
        add("&7Wait for the dancer…", "&7Warte auf die Tänzerin…");
        add("&7You already took your share.", "&7Du hast deinen Anteil schon.");
        add("&7The music box holds nothing for you.", "&7Die Spieluhr hält nichts für dich bereit.");

        // ---- The Unbroken and Nihil, the Last Seed
        add("&5It cracks under its own weight. &fStrike the cracks.",
                "&5Es bricht unter seinem eigenen Gewicht. &fSchlag auf die Risse.");
        add("&6Cracks race ahead of the blow. &7Leave the circle.",
                "&6Risse laufen dem Schlag voraus. &7Raus aus dem Kreis.");
        add("&6The floor turns to magma where it will rise. &7Stand where it stays dark.",
                "&6Der Boden wird zu Magma, wo es aufsteigt. &7Steh dort, wo es dunkel bleibt.");
        add("&5The edge is closing. &fGet close to it.", "&5Der Rand schließt sich. &fGeh nah heran.");
        add("&8The gate stands open.", "&8Das Tor steht offen.");
        add("&7Bedrock. &8Nothing breaks it... &7except itself.",
                "&7Grundgestein. &8Nichts bricht es… &7außer es selbst.");
        add("&7The body yields. &fThe head is the wound that opens it.",
                "&7Der Körper gibt nach. &fDer Kopf ist die Wunde, die ihn öffnet.");
        add("&5When the eye opens, it has chosen. &eParry the bite &7or leave the ring.",
                "&5Wenn das Auge sich öffnet, hat es gewählt. &ePariere den Biss &7oder verlass den Ring.");
        add("&dIts jaws are stuck in the island. &fNow.", "&dSeine Kiefer stecken in der Insel. &fJetzt.");
        add("&5It hangs over you. &eYellow: parry the bite. &cRed: roll out of the ring.",
                "&5Es hängt über dir. &eGelb: Biss parieren. &cRot: aus dem Ring rollen.");
        add("&5It is going to cross. &cRoll through it &7or get out of the lane: you cannot jump it.",
                "&5Es wird queren. &cRoll hindurch &7oder raus aus der Bahn: drüberspringen geht nicht.");
        add("&eThat is a chunk border. &7It is hungry for the whole chunk. &fGet off it.",
                "&eDas ist eine Chunkgrenze. &7Es hat Hunger auf den ganzen Chunk. &fRunter da.");
        add("&7It is swallowing. &fHit it while it digests.", "&7Es schluckt. &fSchlag zu, solange es verdaut.");
        add("&bIt is breathing in. &fCrouch to brace.", "&bEs atmet ein. &fDuck dich und halt dich fest.");
        add("&5It breathes the void. &7The line it marks will be gone. &cRoll out of it.",
                "&5Es atmet die Leere. &7Die Linie, die es zeichnet, ist bald weg. &cRoll heraus.");
        add("&7It is coughing up what is left. &fHit it.", "&7Es hustet aus, was übrig ist. &fSchlag zu.");
        add("&dThat ground has no rules left. &7Stay off it.", "&dDieser Boden hat keine Regeln mehr. &7Bleib davon runter.");
        add("&5It is eating its own tail, and the world with it. &fHurt it: it brings the tail back up.",
                "&5Es frisst den eigenen Schwanz, und die Welt dazu. &fVerletz es: dann würgt es den Schwanz wieder hoch.");
        add("&aThe ring opened. &fKeep wounding the head — it coughs the world back.",
                "&aDer Ring hat sich geöffnet. &fVerletz weiter den Kopf – er hustet die Welt zurück.");
        add("&8A Bonus Chest was generated.", "&8Eine Bonus-Truhe wurde erzeugt.");
        add("&7Generating structure: &a&lBonus Chest", "&7Struktur wird erzeugt: &a&lBonus-Truhe");
        add("&7The vault is closing.", "&7Der Hort schließt sich.");
        add("&7The vault is still generating…", "&7Der Hort entsteht noch…");
        add("&7The vault holds nothing for you.", "&7Der Hort hält nichts für dich bereit.");

        // ---- Helios and the Herald
        add("&8The star holds you in place.", "&8Der Stern hält dich fest.");
        add("&eOnly one of them beats in time with the star.", "&eNur einer von ihnen schlägt im Takt des Sterns.");
        add("&cFalse light.", "&cFalsches Licht.");
        add("&a&lOPENING &7- strike now!", "&a&lGELEGENHEIT &7– schlag jetzt zu!");
        add("&7The arena is forming…", "&7Die Arena entsteht…");
        add("&6The star catches you.", "&6Der Stern fängt dich.");
        add("&6The star lets you back in.", "&6Der Stern lässt dich wieder hinein.");
        add("&5The star falls into itself.", "&5Der Stern fällt in sich zusammen.");
        add("&f&oSilence.", "&f&oStille.");
        add("&6&lThe heart lies open!", "&6&lDas Herz liegt offen!");
        add("&cThe requiem plays again…", "&cDas Requiem spielt wieder…");
        add("&6&lThe Corona is burning away! &eMove inward!", "&6&lDie Korona verbrennt! &eNach innen!");
        add("&6The way up is open. &eClimb to the reliquary.", "&6Der Weg nach oben ist offen. &eSteig zum Reliquiar hinauf.");
        add("&6Your starseed waits another &f30s&6.", "&6Deine Sternensaat wartet noch &f30s&6.");
        add("&6Right-click: &fopen your starseed", "&6Rechtsklick: &fdeine Sternensaat öffnen");
        // what each Helios move asks of you (HeliosScript.MOVE_HINT)
        add("&eSun portals &8· &7step out of the amber lane", "&eSonnenportale &8· &7raus aus der Bernsteinbahn");
        add("&6Plasma rings &8· &7amber: jump · cyan: sneak · or run through the gap",
                "&6Plasmaringe &8· &7Bernstein: springen · Cyan: schleichen · oder durch die Lücke");
        add("&cSolar flares &8· &7leave the circle before it fills", "&cSonneneruptionen &8· &7raus aus dem Kreis, bevor er voll ist");
        add("&fSolar wind &8· &7stand behind a gold pylon", "&fSonnenwind &8· &7hinter einen goldenen Pfeiler stellen");
        add("&6Meteor rain &8· &7leave the red rings", "&6Meteorregen &8· &7raus aus den roten Ringen");
        add("&dLight cage &8· &7slip out through a face · bars: amber jump, cyan sneak",
                "&dLichtkäfig &8· &7durch eine Seite raus · Balken: Bernstein springen, Cyan schleichen");
        add("&cSeismic bomb &8· &7jump when the wave reaches you", "&cSeismische Bombe &8· &7springen, wenn die Welle dich erreicht");
        // big titles of the fights
        add("&6&lTHE HERALD", "&6&lDER HEROLD");
        add("&7Warden of the dying star", "&7Wächter des sterbenden Sterns");
        add("&c&lHELIOS", "&c&lHELIOS");
        add("&7Requiem of a dying star", "&7Requiem eines sterbenden Sterns");
        add("&4The light goes out", "&4Das Licht erlischt");
        add("&8No one was left to listen.", "&8Niemand blieb übrig, der zuhören konnte.");
        add("&7Echo", "&7Echo");
        add("&8You watch until the light fades.", "&8Du siehst zu, bis das Licht verblasst.");
        add("&f&lSUPERNOVA", "&f&lSUPERNOVA");
        add("&7The star is gone. The light is not.", "&7Der Stern ist fort. Das Licht nicht.");
        add("&fRequiem", "&fRequiem");

        pattern("^&7It has eaten &f(\\d+) &7worlds\\. &8This one is the last\\.$",
                "&7Es hat &f$1 &7Welten gefressen. &8Diese ist die letzte.");
        pattern("^&7Preparing spawn area: &f(\\d+)%$", "&7Startbereich wird vorbereitet: &f$1%");
        pattern("^&6(.+) &efound the true heart\\.$", "&6$1 &ehat das wahre Herz gefunden.");
        pattern("^&7This starseed belongs to &f(.+)&7\\.$", "&7Diese Sternensaat gehört &f$1&7.");
    }

    private BossBarsDe() {
    }

    /** The line for this player: German for German clients when there is one (here, then the title table), else as written. */
    public static String line(Player player, String english) {
        if (english == null || english.isEmpty() || !BossTitlesDe.german(player)) {
            return english;
        }
        String de = german(english);
        return de.equals(english) ? BossTitlesDe.line(player, english) : de;
    }

    /** Pure lookup (no player), used by the tests. Returns the same string when nothing is known. */
    static String german(String english) {
        String whole = lookup(english);
        if (whole != null) {
            return whole;
        }
        if (english.contains(SEP)) {
            String[] parts = english.split(Pattern.quote(SEP), -1);
            StringBuilder out = new StringBuilder();
            boolean any = false;
            for (int i = 0; i < parts.length; i++) {
                String piece = lookup(parts[i]);
                if (piece != null) {
                    any = true;
                }
                out.append(i == 0 ? "" : SEP).append(piece != null ? piece : parts[i]);
            }
            if (any) {
                return out.toString();
            }
        }
        if (english.startsWith("&7It is bringing up &f") && english.endsWith("&7...")) {
            String name = english.substring("&7It is bringing up &f".length(), english.length() - "&7...".length());
            return "&7Es würgt &f" + WORLDS.getOrDefault(name, name) + "&7 hoch...";
        }
        return english;
    }

    private static String lookup(String english) {
        String de = DE.get(english);
        if (de != null) {
            return de;
        }
        for (Map.Entry<Pattern, String> entry : PATTERNS.entrySet()) {
            Matcher matcher = entry.getKey().matcher(english);
            if (matcher.matches()) {
                return matcher.replaceFirst(entry.getValue());
            }
        }
        return null;
    }

    /** What the action bar shows for this player. */
    public static Component component(Player player, String text) {
        return TextUtil.component(line(player, text));
    }

    /** Every key of the table, for the test that checks the source for strings that still have no line. */
    static java.util.Set<String> keys() {
        return DE.keySet();
    }
}
