package net.runelite.client.plugins.microbot.whisperer;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.awt.Color;
import java.util.Locale;

/**
 * Fight phases, Lost Soul chant classifications, and Shadow Realm guidance states for The Whisperer.
 */
@Getter
@RequiredArgsConstructor
public enum WhispererPhase
{
    IDLE("Waiting", false),
    VOLLEY("Volley + Tentacles", false),
    CORRUPTED_SEEDS("Corrupted Seeds", true),
    SCREECH("Screech Pillars", true),
    SOUL_SIPHON("Soul Siphon", true),
    POST_SPECIAL_BIND("Post-Special Bind", false),
    ENRAGE("Enrage", false);

    private final String displayName;
    private final boolean special;

    /**
     * Lost Soul chant types visible inside the Shadow Realm during Soul Siphon.
     */
    @Getter
    @RequiredArgsConstructor
    public enum SoulType
    {
        VITA("Vita!", new Color(255, 220, 40), "+HP", 1),
        SANITAS("Sanitas!", new Color(0, 235, 255), "+SAN", 2),
        ORATIO("Oratio!", new Color(75, 145, 255), "+PRAY", 3),
        MORS("Mors!", new Color(115, 240, 60), "50 DMG", 4),
        UNKNOWN("Soul", Color.WHITE, "SOUL", 5);

        private final String chantText;
        private final Color color;
        private final String effectLabel;
        private final int priority;

        /**
         * Classifies a Lost Soul's overhead chant string.
         */
        public static SoulType fromOverheadText(String text)
        {
            if (text == null || text.isEmpty())
            {
                return UNKNOWN;
            }
            String lower = text.toLowerCase(Locale.ROOT);
            if (lower.contains("vita"))
            {
                return VITA;
            }
            if (lower.contains("sanitas"))
            {
                return SANITAS;
            }
            if (lower.contains("oratio"))
            {
                return ORATIO;
            }
            if (lower.contains("mors"))
            {
                return MORS;
            }
            return UNKNOWN;
        }
    }

    /**
     * Recommended Blackstone Fragment action to enter or exit the Shadow Realm.
     */
    @Getter
    @RequiredArgsConstructor
    public enum RealmAction
    {
        NONE("Stay"),
        ENTER_SHADOW_REALM("CLICK BLACKSTONE -> ENTER"),
        EXIT_SHADOW_REALM("CLICK BLACKSTONE -> EXIT");

        private final String prompt;
    }
}
