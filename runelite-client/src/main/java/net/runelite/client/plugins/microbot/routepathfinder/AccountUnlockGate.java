package net.runelite.client.plugins.microbot.routepathfinder;

import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.shortestpath.TransportItemRequirement;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure unlock evaluator for {@link RouteTeleportMode#ALL_ACCOUNT_UNLOCKED}.
 * Determines whether a player's account has unlocked a teleport item even if it is not currently
 * visible in inventory, equipment, or the bank mirror cache.
 */
public final class AccountUnlockGate
{
    private static final int[] ALL_ELITE_DIARY_VARBITS = {
            VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE,
            VarbitID.DESERT_DIARY_ELITE_COMPLETE,
            VarbitID.FALADOR_DIARY_ELITE_COMPLETE,
            VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE,
            VarbitID.KANDARIN_DIARY_ELITE_COMPLETE,
            VarbitID.KARAMJA_DIARY_ELITE_COMPLETE,
            VarbitID.KOUREND_DIARY_ELITE_COMPLETE,
            VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE,
            VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE,
            VarbitID.VARROCK_DIARY_ELITE_COMPLETE,
            VarbitID.WESTERN_DIARY_ELITE_COMPLETE,
            VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE
    };

    private static final Map<Integer, Integer> DIARY_ITEM_VARBITS;
    private static final Map<Integer, Skill> SKILLCAPE_SKILLS;
    private static final Map<Integer, Quest> QUEST_ITEM_QUESTS;
    private static final Set<Integer> OWNED_ONLY_ITEM_IDS;
    private static final Set<Integer> MAX_CAPE_IDS = Set.of(13280, 13342);
    private static final Set<Integer> DIARY_CAPE_IDS = Set.of(13069, 19476);
    private static final Set<Integer> QUEST_CAPE_IDS = Set.of(9813, 13068);
    private static final Set<Integer> MUSIC_CAPE_IDS = Set.of(13221, 13222);

    static
    {
        Map<Integer, Integer> diary = new HashMap<>();
        // Ardougne cloak 1-4 + max variant
        diary.put(13121, VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE);
        diary.put(13122, VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE);
        diary.put(13123, VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE);
        diary.put(13124, VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE);
        diary.put(20760, VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE);
        // Karamja gloves 3-4
        diary.put(11140, VarbitID.ATJUN_HARD_DONE);
        diary.put(13103, VarbitID.KARAMJA_DIARY_ELITE_COMPLETE);
        // Desert amulet 2-4
        diary.put(13134, VarbitID.DESERT_DIARY_MEDIUM_COMPLETE);
        diary.put(13135, VarbitID.DESERT_DIARY_HARD_COMPLETE);
        diary.put(13136, VarbitID.DESERT_DIARY_ELITE_COMPLETE);
        // Morytania legs 1-4
        diary.put(13112, VarbitID.MORYTANIA_DIARY_EASY_COMPLETE);
        diary.put(13113, VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE);
        diary.put(13114, VarbitID.MORYTANIA_DIARY_HARD_COMPLETE);
        diary.put(13115, VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE);
        // Fremennik sea boots 1-4
        diary.put(13129, VarbitID.FREMENNIK_DIARY_EASY_COMPLETE);
        diary.put(13130, VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE);
        diary.put(13131, VarbitID.FREMENNIK_DIARY_HARD_COMPLETE);
        diary.put(13132, VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE);
        // Kandarin headgear 3-4
        diary.put(13139, VarbitID.KANDARIN_DIARY_HARD_COMPLETE);
        diary.put(13140, VarbitID.KANDARIN_DIARY_ELITE_COMPLETE);
        // Wilderness sword 3-4
        diary.put(13110, VarbitID.WILDERNESS_DIARY_HARD_COMPLETE);
        diary.put(13111, VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE);
        // Western banner 3-4
        diary.put(13143, VarbitID.WESTERN_DIARY_HARD_COMPLETE);
        diary.put(13144, VarbitID.WESTERN_DIARY_ELITE_COMPLETE);
        // Explorer's ring 2-4
        diary.put(13126, VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE);
        diary.put(13127, VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE);
        diary.put(13128, VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE);
        // Rada's blessing 1-4
        diary.put(22941, VarbitID.KOUREND_DIARY_EASY_COMPLETE);
        diary.put(22943, VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE);
        diary.put(22945, VarbitID.KOUREND_DIARY_HARD_COMPLETE);
        diary.put(22947, VarbitID.KOUREND_DIARY_ELITE_COMPLETE);
        DIARY_ITEM_VARBITS = Collections.unmodifiableMap(diary);

        Map<Integer, Skill> capes = new HashMap<>();
        capes.put(9780, Skill.CRAFTING);
        capes.put(9781, Skill.CRAFTING);
        capes.put(9789, Skill.CONSTRUCTION);
        capes.put(9790, Skill.CONSTRUCTION);
        capes.put(9798, Skill.FISHING);
        capes.put(9799, Skill.FISHING);
        capes.put(9810, Skill.FARMING);
        capes.put(9811, Skill.FARMING);
        capes.put(9948, Skill.HUNTER);
        capes.put(9949, Skill.HUNTER);
        capes.put(9750, Skill.STRENGTH);
        capes.put(9751, Skill.STRENGTH);
        SKILLCAPE_SKILLS = Collections.unmodifiableMap(capes);

        Map<Integer, Quest> quests = new HashMap<>();
        // Ectophial
        quests.put(4251, Quest.GHOSTS_AHOY);
        quests.put(4252, Quest.GHOSTS_AHOY);
        // Teleport crystal / Eternal crystal
        for (int id : new int[]{6099, 6100, 6101, 6102, 13102, 23946})
        {
            quests.put(id, Quest.MOURNINGS_END_PART_I);
        }
        // Royal seed pod
        quests.put(19564, Quest.MONKEY_MADNESS_II);
        // Enchanted lyre (charged + imbued)
        for (int id : new int[]{3691, 6125, 6126, 6127, 13079, 23458})
        {
            quests.put(id, Quest.THE_FREMENNIK_TRIALS);
        }
        // Camulet
        quests.put(6707, Quest.ENAKHRAS_LAMENT);
        // Drakan's medallion
        quests.put(22400, Quest.A_TASTE_OF_HOPE);
        // Mythical cape
        quests.put(21913, Quest.DRAGON_SLAYER_II);
        quests.put(22114, Quest.DRAGON_SLAYER_II);
        quests.put(24855, Quest.DRAGON_SLAYER_II);
        // Book of the dead
        quests.put(25818, Quest.A_KINGDOM_DIVIDED);
        // Kharedst's memoirs
        quests.put(21760, Quest.CLIENT_OF_KOUREND);
        // Amulet of the eye
        quests.put(26914, Quest.TEMPLE_OF_THE_EYE);
        // Ring of shadows
        quests.put(28327, Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE);
        // Stony & icy basalt
        quests.put(22601, Quest.MAKING_FRIENDS_WITH_MY_ARM);
        quests.put(22599, Quest.MAKING_FRIENDS_WITH_MY_ARM);
        // Digsite pendant (1-5)
        for (int id : new int[]{11190, 11191, 11192, 11193, 11194})
        {
            quests.put(id, Quest.THE_DIG_SITE);
        }
        QUEST_ITEM_QUESTS = Collections.unmodifiableMap(quests);

        // Drop-, charge-, or tablet-gated untradeables that must be owned (never assumed).
        Set<Integer> ownedOnly = new HashSet<>();
        ownedOnly.add(13393); // Xeric's talisman
        for (int id : new int[]{11866, 11867, 11868, 11869, 11870, 11871, 11872, 11873, 21268})
        {
            ownedOnly.add(id); // Slayer ring / Eternal slayer ring
        }
        ownedOnly.add(29893); // Pendant of ates
        for (int id : new int[]{29271, 29273, 29275, 33120})
        {
            ownedOnly.add(id); // Quetzal whistle variants
        }
        ownedOnly.add(21389); // Master scroll book
        ownedOnly.add(9013);  // Skull sceptre
        ownedOnly.add(21276); // Skull sceptre (i)
        ownedOnly.add(13660); // Chronicle
        ownedOnly.add(24709); // Hallowed crystal shard
        ownedOnly.add(30638); // Giantsoul amulet
        ownedOnly.add(33104); // Cowbell amulet
        ownedOnly.add(32399); // Sailors' amulet
        for (int id : new int[]{29090, 29092, 29093, 29094, 29095, 29096, 29097})
        {
            ownedOnly.add(id); // Calcified moth
        }
        for (int id : new int[]{31099, 31101, 31102, 31103, 31104, 31105})
        {
            ownedOnly.add(id); // Mokhaiotl waystone
        }
        OWNED_ONLY_ITEM_IDS = Collections.unmodifiableSet(ownedOnly);
    }

    private AccountUnlockGate()
    {
    }

    /**
     * Returns {@code true} if the given teleport item transport is unlocked on the player's account
     * when not physically carried or present in the bank cache.
     */
    public static boolean isTeleportItemUnlockedOnAccount(Transport transport, AccountTransportSnapshot snapshot)
    {
        if (transport == null || snapshot == null)
        {
            return false;
        }
        String displayInfo = transport.getDisplayInfo() == null ? "" : transport.getDisplayInfo();
        String lowerInfo = displayInfo.toLowerCase();

        // Boss/tablet-unlocked destinations that lack varbit checks in the TSV require ownership.
        if (lowerInfo.contains("slepe"))
        {
            return false;
        }
        if (lowerInfo.startsWith("ring of shadows:") && !lowerInfo.contains("ancient vault"))
        {
            return false;
        }

        if (transport.getItemRequirements().isEmpty())
        {
            return true;
        }

        for (TransportItemRequirement req : transport.getItemRequirements())
        {
            boolean satisfied = false;
            for (int itemId : req.getAlternatives().keySet())
            {
                if (isSingleItemUnlocked(itemId, transport, snapshot))
                {
                    satisfied = true;
                    break;
                }
            }
            if (!satisfied)
            {
                return false;
            }
        }
        return true;
    }

    private static boolean isSingleItemUnlocked(int itemId, Transport transport, AccountTransportSnapshot snapshot)
    {
        if (OWNED_ONLY_ITEM_IDS.contains(itemId) || MUSIC_CAPE_IDS.contains(itemId))
        {
            return false;
        }
        Integer diaryVarbit = DIARY_ITEM_VARBITS.get(itemId);
        if (diaryVarbit != null)
        {
            return snapshot.getVarbitValue(diaryVarbit) == 1;
        }
        Skill capeSkill = SKILLCAPE_SKILLS.get(itemId);
        if (capeSkill != null)
        {
            return snapshot.getRealSkillLevel(capeSkill) >= 99;
        }
        if (MAX_CAPE_IDS.contains(itemId))
        {
            return isMaxed(snapshot);
        }
        if (DIARY_CAPE_IDS.contains(itemId))
        {
            return hasAllEliteDiaries(snapshot);
        }
        if (QUEST_CAPE_IDS.contains(itemId))
        {
            int requiredQp = transport.getRequiredQuestPoints();
            return requiredQp > 0 && snapshot.getEffectiveLevel(Transport.QUEST_POINTS_INDEX) >= requiredQp;
        }
        Quest quest = QUEST_ITEM_QUESTS.get(itemId);
        if (quest != null)
        {
            return snapshot.getQuestState(quest) == QuestState.FINISHED;
        }
        // Tradeable jewellery, teleport tablets, teleport scrolls, Ring of the elements,
        // Pharaoh's sceptre, Grand seed pod: unlocked once TSV quest/skill/varbit checks pass.
        return true;
    }

    private static boolean isMaxed(AccountTransportSnapshot snapshot)
    {
        int[] real = snapshot.getRealSkillLevels();
        if (real == null || real.length < Skill.values().length)
        {
            return false;
        }
        for (int i = 0; i < Skill.values().length; i++)
        {
            if (real[i] < 99)
            {
                return false;
            }
        }
        return true;
    }

    private static boolean hasAllEliteDiaries(AccountTransportSnapshot snapshot)
    {
        for (int varbitId : ALL_ELITE_DIARY_VARBITS)
        {
            if (snapshot.getVarbitValue(varbitId) != 1)
            {
                return false;
            }
        }
        return true;
    }
}
