package net.runelite.client.plugins.microbot.doom;

import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DoomConsumablesHelperTest
{
    private static Item item(int id)
    {
        return new Item(id, 1);
    }

    @Test
    public void testEmergencyComboEatOrderAndCooldowns()
    {
        DoomConsumablesHelper helper = new DoomConsumablesHelper();
        List<DoomConsumablesHelper.ConsumableAction> fired = new ArrayList<>();
        helper.setDispatcherForTest(fired::add);

        DoomConfig config = new DoomConfig() {};
        Item[] inv = new Item[]{
                item(ItemID.ROCKCAKE), // hazardous -> never eaten
                item(ItemID.TBWT_COOKED_KARAMBWAN),
                item(ItemID._4DOSEPOTIONOFSARADOMIN),
                item(ItemID._2DOSEPOTIONOFSARADOMIN),
                item(ItemID.ANGLERFISH)
        };

        List<DoomConsumablesHelper.ConsumableAction> actions = helper.tryConsumeTick(
                true, true, false, inv, config,
                30, 60, 77, 99, 99, 0, 10, null
        );

        // Emergency <=35 HP triggers Hard Food -> lowest-dose Brew -> Karambwan in 1 tick
        assertEquals(3, actions.size());
        assertEquals(DoomConsumablesHelper.ActionType.HARD_FOOD, actions.get(0).getType());
        assertEquals(ItemID.ANGLERFISH, actions.get(0).getItemId());
        assertEquals(DoomConsumablesHelper.ActionType.SARADOMIN_BREW, actions.get(1).getType());
        assertEquals(ItemID._2DOSEPOTIONOFSARADOMIN, actions.get(1).getItemId());
        assertEquals(DoomConsumablesHelper.ActionType.KARAMBWAN, actions.get(2).getType());
        assertEquals(ItemID.TBWT_COOKED_KARAMBWAN, actions.get(2).getItemId());
        assertEquals(1, helper.getBrewSipsSinceRestore());

        // Next tick (11): all 3 slots are on cooldown
        List<DoomConsumablesHelper.ConsumableAction> tick11 = helper.tryConsumeTick(
                true, true, false, inv, config,
                30, 60, 77, 99, 99, 0, 11, null
        );
        assertTrue(tick11.isEmpty());

        // Tick 12 (2 ticks after 10): Karambwan cooldown (2t) is ready, hard/brew still on 3t cooldown
        List<DoomConsumablesHelper.ConsumableAction> tick12 = helper.tryConsumeTick(
                true, true, false, inv, config,
                30, 60, 77, 99, 99, 0, 12, null
        );
        assertEquals(1, tick12.size());
        assertEquals(DoomConsumablesHelper.ActionType.KARAMBWAN, tick12.get(0).getType());
    }

    @Test
    public void testBrewSipCountAndLowPrayerRestoreSelection()
    {
        DoomConsumablesHelper helper = new DoomConsumablesHelper();
        List<DoomConsumablesHelper.ConsumableAction> fired = new ArrayList<>();
        helper.setDispatcherForTest(fired::add);
        DoomConfig config = new DoomConfig() {};

        Item[] inv = new Item[]{
                item(ItemID._4DOSE2RESTORE),
                item(ItemID._1DOSE2RESTORE),
                item(ItemID._2DOSEPRAYERRESTORE)
        };

        // Low prayer triggers lowest-dose Prayer restore
        List<DoomConsumablesHelper.ConsumableAction> prayActions = helper.tryConsumeTick(
                true, true, false, inv, config,
                85, 20, 77, 99, 99, 0, 20, null
        );
        assertEquals(1, prayActions.size());
        assertEquals(DoomConsumablesHelper.ActionType.STAT_OR_PRAYER_RESTORE, prayActions.get(0).getType());
        assertEquals(ItemID._2DOSEPRAYERRESTORE, prayActions.get(0).getItemId());

        // Drained Ranged after brew prefers lowest-dose Super restore
        List<DoomConsumablesHelper.ConsumableAction> statActions = helper.tryConsumeTick(
                true, true, false, inv, config,
                85, 65, 77, 85, 99, 0, 25, null
        );
        assertEquals(1, statActions.size());
        assertEquals(ItemID._1DOSE2RESTORE, statActions.get(0).getItemId());
        assertEquals(0, helper.getBrewSipsSinceRestore());
    }

    @Test
    public void testAntiVenomTriggersWhenEnvenomedAndSkipsWhenImmune()
    {
        DoomConsumablesHelper helper = new DoomConsumablesHelper();
        List<DoomConsumablesHelper.ConsumableAction> fired = new ArrayList<>();
        helper.setDispatcherForTest(fired::add);
        DoomConfig config = new DoomConfig() {};

        Item[] inv = new Item[]{
                item(ItemID.EXTENDED_ANTIVENOM_4),
                item(ItemID.EXTENDED_ANTIVENOM_1)
        };

        // poisonVarp < 0 (immune) -> no sip
        List<DoomConsumablesHelper.ConsumableAction> immune = helper.tryConsumeTick(
                true, true, false, inv, config,
                85, 70, 77, 99, 99, -20, 30, null
        );
        assertTrue(immune.isEmpty());

        // poisonVarp > 0 (envenomed) -> sips lowest dose
        List<DoomConsumablesHelper.ConsumableAction> envenomed = helper.tryConsumeTick(
                true, true, false, inv, config,
                85, 70, 77, 99, 99, 1000008, 30, null
        );
        assertEquals(1, envenomed.size());
        assertEquals(DoomConsumablesHelper.ActionType.ANTI_VENOM, envenomed.get(0).getType());
        assertEquals(ItemID.EXTENDED_ANTIVENOM_1, envenomed.get(0).getItemId());
    }
}
