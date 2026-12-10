package de.aetherion.bossengine.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The German tells of the Exile bosses: whole lines, lines with a meter in the middle, lines with a name or number. */
class BossBarsDeTest {

    @Test
    void aWholeLineIsGerman() {
        assertEquals("&7Der Körper gibt nach. &fDer Kopf ist die Wunde, die ihn öffnet.",
                BossBarsDe.german("&7The body yields. &fThe head is the wound that opens it."));
    }

    @Test
    void aTellWithAMeterKeepsTheMeter() {
        String meter = "&6▮▮▮▮&8▮▮▮";
        String en = "&6⬇ GRAVITY MACE &8| &fleave the cone &8| " + meter;
        assertEquals("&6⬇ SCHWERKRAFT-KEULE &8| &fraus aus dem Kegel &8| " + meter, BossBarsDe.german(en));
        String last = "&f☀ LAST LIGHT &8| &aBREAK THE CORE &8| " + meter + " &8| &f12s";
        assertEquals("&f☀ LETZTES LICHT &8| &aZERBRICH DEN KERN &8| " + meter + " &8| &f12s", BossBarsDe.german(last));
    }

    @Test
    void aLineWithANumberOrNameIsAPattern() {
        assertEquals("&7Es hat &f7 &7Welten gefressen. &8Diese ist die letzte.",
                BossBarsDe.german("&7It has eaten &f7 &7worlds. &8This one is the last."));
        assertEquals("&7Startbereich wird vorbereitet: &f40%", BossBarsDe.german("&7Preparing spawn area: &f40%"));
        assertEquals("&6Robb &ehat das wahre Herz gefunden.", BossBarsDe.german("&6Robb &efound the true heart."));
        assertEquals("&7Es würgt &fWüste&7 hoch...", BossBarsDe.german("&7It is bringing up &fdesert&7..."));
    }

    @Test
    void anUnknownLineStaysAsWritten() {
        String line = "&7Nothing we ever wrote.";
        assertEquals(line, BossBarsDe.german(line));
    }

    @Test
    void everyEntryHasAGermanLineWithColourCodesKept() {
        assertTrue(BossBarsDe.keys().size() > 90);
        for (String key : BossBarsDe.keys()) {
            String de = BossBarsDe.german(key);
            assertFalse(de.isBlank(), key);
            // the German line keeps the English line's first colour
            if (key.startsWith("&") && key.length() > 1) {
                assertEquals(key.substring(0, 2), de.substring(0, 2), key);
            }
        }
    }
}
