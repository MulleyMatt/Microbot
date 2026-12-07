package net.runelite.client.plugins.microbot.vardorvis;

import com.google.common.collect.ImmutableSet;
import lombok.Getter;
import lombok.Value;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Prayer;
import net.runelite.api.Scene;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.awt.Rectangle;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/**
 * Opt-in full-fight automation controller for Vardorvis Helper.
 * All runtime actions execute on the RuneLite client thread via non-blocking
 * {@link MenuAction#CC_OP}, {@link MenuAction#WALK}, {@link MenuAction#NPC_SECOND_OPTION},
 * and {@link MenuAction#GROUND_ITEM_THIRD_OPTION} dispatches without sleeps or tab switches.
 */
public final class VardorvisFightAutomation
{
    public static final int FOOD_EAT_COOLDOWN_TICKS = 3;
    public static final int KARAMBWAN_EAT_COOLDOWN_TICKS = 2;
    public static final int POTION_DRINK_COOLDOWN_TICKS = 3;
    public static final int DEATH_CHARGE_COOLDOWN_TICKS = 5;
    public static final int DEATH_CHARGE_REQUIRED_MAGIC = 80;
    public static final int SPEC_ORB_LEGACY_COMPONENT_ID = InterfaceID.Orbs.SPECENERGY_BACKING;

    public static final int[] HARD_FOOD_PRIORITY_IDS = {
            ItemID.ANGLERFISH,
            ItemID.BLIGHTED_ANGLERFISH,
            ItemID.MANTARAY,
            ItemID.BLIGHTED_MANTARAY,
            ItemID.DARK_CRAB,
            ItemID.SEATURTLE,
            ItemID.ANTELOPEMOON_COOKED,
            ItemID.ANTELOPESUN_COOKED,
            ItemID.POTATO_TUNA_SWEETCORN,
            ItemID.SHARK,
            ItemID.HALIBUT,
            ItemID.MONKFISH,
            ItemID.SWORDFISH,
            ItemID.LOBSTER
    };

    public static final int[] KARAMBWAN_IDS = {
            ItemID.TBWT_COOKED_KARAMBWAN,
            ItemID.BLIGHTED_KARAMBWAN
    };

    public static final int[] COMBAT_POTION_PRIORITY_IDS = {
            ItemID._1DOSEDIVINECOMBAT,
            ItemID._2DOSEDIVINECOMBAT,
            ItemID._3DOSEDIVINECOMBAT,
            ItemID._4DOSEDIVINECOMBAT,
            ItemID._1DOSE2COMBAT,
            ItemID._2DOSE2COMBAT,
            ItemID._3DOSE2COMBAT,
            ItemID._4DOSE2COMBAT
    };

    public static final Set<Integer> DIVINE_COMBAT_POTION_IDS = ImmutableSet.of(
            ItemID._1DOSEDIVINECOMBAT,
            ItemID._2DOSEDIVINECOMBAT,
            ItemID._3DOSEDIVINECOMBAT,
            ItemID._4DOSEDIVINECOMBAT
    );

    public static final int[] STAMINA_POTION_PRIORITY_IDS = {
            ItemID._1DOSESTAMINA,
            ItemID._2DOSESTAMINA,
            ItemID._3DOSESTAMINA,
            ItemID._4DOSESTAMINA
    };

    public static final int[] HAEMOSTATIC_PRIORITY_IDS = {
            ItemID._1DOSEHAEMOSTATICDRESSING,
            ItemID._2DOSEHAEMOSTATICDRESSING,
            ItemID._3DOSEHAEMOSTATICDRESSING,
            ItemID._4DOSEHAEMOSTATICDRESSING
    };

    public static final Set<Integer> ALWAYS_LOOT_ITEM_IDS = ImmutableSet.of(
            ItemID.DT2_STRANGLEWOOD_KEY,
            ItemID.ULTOR_VESTIGE,
            ItemID.SOULREAPER_AXE_HEAD,
            ItemID.CHROMIUM_INGOT,
            ItemID.VIRTUS_MASK,
            ItemID.VIRTUS_TOP,
            ItemID.VIRTUS_LEGS,
            ItemID.DT2_AWAKENERS_ORB,
            ItemID.VARDORVIS_TABLET,
            ItemID.BLOOD_QUARTZ,
            ItemID.DT2_MEDALLION_VARDORVIS,
            ItemID.VARDORVISPET
    );

    private static final Map<Integer, Integer> PRAYER_POTION_DOSES;

    static
    {
        Map<Integer, Integer> doses = new HashMap<>();
        doses.put(ItemID._1DOSEPRAYERRESTORE, 1);
        doses.put(ItemID._2DOSEPRAYERRESTORE, 2);
        doses.put(ItemID._3DOSEPRAYERRESTORE, 3);
        doses.put(ItemID._4DOSEPRAYERRESTORE, 4);
        doses.put(ItemID._1DOSE2RESTORE, 1);
        doses.put(ItemID._2DOSE2RESTORE, 2);
        doses.put(ItemID._3DOSE2RESTORE, 3);
        doses.put(ItemID._4DOSE2RESTORE, 4);
        doses.put(ItemID.SANFEW_SALVE_1_DOSE, 1);
        doses.put(ItemID.SANFEW_SALVE_2_DOSE, 2);
        doses.put(ItemID.SANFEW_SALVE_3_DOSE, 3);
        doses.put(ItemID.SANFEW_SALVE_4_DOSE, 4);
        doses.put(ItemID.HUNTER_MIX_MOONMOTH_1DOSE, 1);
        doses.put(ItemID.HUNTER_MIX_MOONMOTH_2DOSE, 2);
        PRAYER_POTION_DOSES = Collections.unmodifiableMap(doses);
    }

    @Value
    public static class ItemSlot
    {
        int slot;
        int itemId;
    }

    @Value
    public static class EmergencyTeleportSlot
    {
        int slot;
        int itemId;
        String action;
    }

    @Value
    private static class GroundLootCandidate
    {
        TileItem tileItem;
        LocalPoint localPoint;
        String name;
        boolean alwaysLoot;
        long totalValue;
        boolean stackableInInv;
    }

    @Getter
    private String statusLabel = "Idle";

    void setStatusLabel(String statusLabel)
    {
        this.statusLabel = statusLabel != null ? statusLabel : "Idle";
    }

    @Getter
    private WorldPoint activeMoveTarget;

    private int lastFoodEatTick = -FOOD_EAT_COOLDOWN_TICKS;
    private int lastKarambwanEatTick = -KARAMBWAN_EAT_COOLDOWN_TICKS;
    private int lastPotionDrinkTick = -POTION_DRINK_COOLDOWN_TICKS;
    private int lastMoveTick = -10;
    private int lastAttackTick = -10;
    private int lastSpecToggleTick = -10;
    private int lastDeathChargeTick = -DEATH_CHARGE_COOLDOWN_TICKS;
    private int lastRunToggleTick = -10;
    private int lastLootTick = -10;
    private int lastVialDropTick = -10;
    private int lastEmergencyTeleportTick = -20;
    private int lastKillTick = -20;

    private final Map<Integer, Integer> sporeClickedTick = new HashMap<>();

    private BiConsumer<NewMenuEntry, Rectangle> menuInvoker = Microbot::doInvokeQuick;
    private Consumer<Rectangle> rawBoundsClicker = bounds -> {
        if (bounds != null && bounds.width > 0 && bounds.height > 0)
        {
            Microbot.getMouse().click(Rs2UiHelper.getClickingPoint(bounds, true));
        }
    };
    private IntSupplier weaponRangeSupplier = () -> Rs2Combat.getAttackRange(false, false);
    private BooleanSupplier scriptPausedSupplier = ScriptPauseController::isPaused;
    private BiFunction<Client, LocalPoint, Point> canvasPointProjector = (client, lp) -> {
        WorldView wv = client.getTopLevelWorldView();
        return wv != null ? Perspective.localToCanvas(client, lp, wv.getPlane()) : null;
    };

    void setMenuInvokerForTest(BiConsumer<NewMenuEntry, Rectangle> menuInvoker)
    {
        if (menuInvoker != null)
        {
            this.menuInvoker = menuInvoker;
        }
    }

    void setRawBoundsClickerForTest(Consumer<Rectangle> rawBoundsClicker)
    {
        if (rawBoundsClicker != null)
        {
            this.rawBoundsClicker = rawBoundsClicker;
        }
    }

    void setWeaponRangeSupplierForTest(IntSupplier weaponRangeSupplier)
    {
        if (weaponRangeSupplier != null)
        {
            this.weaponRangeSupplier = weaponRangeSupplier;
        }
    }

    void setScriptPausedSupplierForTest(BooleanSupplier scriptPausedSupplier)
    {
        if (scriptPausedSupplier != null)
        {
            this.scriptPausedSupplier = scriptPausedSupplier;
        }
    }

    void setCanvasPointProjectorForTest(BiFunction<Client, LocalPoint, Point> canvasPointProjector)
    {
        if (canvasPointProjector != null)
        {
            this.canvasPointProjector = canvasPointProjector;
        }
    }

    public void reset()
    {
        statusLabel = "Idle";
        activeMoveTarget = null;
        lastFoodEatTick = -FOOD_EAT_COOLDOWN_TICKS;
        lastKarambwanEatTick = -KARAMBWAN_EAT_COOLDOWN_TICKS;
        lastPotionDrinkTick = -POTION_DRINK_COOLDOWN_TICKS;
        lastMoveTick = -10;
        lastAttackTick = -10;
        lastSpecToggleTick = -10;
        lastDeathChargeTick = -DEATH_CHARGE_COOLDOWN_TICKS;
        lastRunToggleTick = -10;
        lastLootTick = -10;
        lastVialDropTick = -10;
        lastEmergencyTeleportTick = -20;
        lastKillTick = -20;
        sporeClickedTick.clear();
    }

    public void resetFightOnly()
    {
        statusLabel = "Idle";
        activeMoveTarget = null;
        lastMoveTick = -10;
        lastAttackTick = -10;
        lastSpecToggleTick = -10;
        lastDeathChargeTick = -DEATH_CHARGE_COOLDOWN_TICKS;
        sporeClickedTick.clear();
    }

    public void onBossDefeated(int totalTicks)
    {
        resetFightOnly();
        lastKillTick = totalTicks;
        statusLabel = "Loot Wait";
    }

    public boolean canDrinkPotion(int currentTick)
    {
        return currentTick - lastPotionDrinkTick >= POTION_DRINK_COOLDOWN_TICKS;
    }

    public void recordPotionDrinkTick(int currentTick)
    {
        lastPotionDrinkTick = currentTick;
    }

    public void handleStrangleQteIfEnabled(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            int totalTicks)
    {
        if (client == null || config == null || plugin == null || clientInvoker == null)
        {
            return;
        }
        if (!config.automateFight() || plugin.isAutomationStoppedOverride()
                || !plugin.isInVardorvisArena() || !plugin.isStrangleActive())
        {
            return;
        }
        if (client.getGameState() != GameState.LOGGED_IN
                || !HelperPrayerDebouncer.isPlayerAlive(client)
                || scriptPausedSupplier.getAsBoolean())
        {
            return;
        }
        popActiveStrangleSpores(client, clientInvoker, totalTicks);
    }

    public void onActiveFightTick(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            int totalTicks)
    {
        if (client == null || config == null || plugin == null || clientInvoker == null
                || !config.automateFight() || plugin.isAutomationStoppedOverride())
        {
            return;
        }
        if (client.getGameState() != GameState.LOGGED_IN
                || !HelperPrayerDebouncer.isPlayerAlive(client)
                || scriptPausedSupplier.getAsBoolean())
        {
            return;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }

        NPC boss = plugin.getVardorvisNpc();
        if (boss == null || boss.isDead())
        {
            return;
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Item[] invItems = inv != null ? inv.getItems() : new Item[0];

        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int totalFood = countTotalFood(invItems);
        int prayerDoses = countPrayerPotionDoses(invItems);

        // 1. Emergency escape if critical HP with no food left
        if (shouldEmergencyTeleportInFight(
                config.autoEmergencyTeleport(),
                currentHp,
                config.emergencyTeleportHp(),
                config.eatHpThreshold(),
                totalFood,
                currentPrayer,
                prayerDoses,
                totalTicks,
                lastEmergencyTeleportTick))
        {
            if (tryInvokeEmergencyTeleport(client, config, plugin, clientInvoker, invItems, totalTicks, "Emergency Teleport"))
            {
                return;
            }
        }

        // 2. Strangle QTE auto-pop (player is rooted until spores clear)
        if (plugin.isStrangleActive())
        {
            popActiveStrangleSpores(client, clientInvoker, totalTicks);
            if (currentHp <= config.eatHpThreshold())
            {
                tryEatFood(client, config, clientInvoker, invItems, currentHp, totalTicks);
            }
            statusLabel = "Strangle QTE (" + plugin.getActiveSporeCount() + ")";
            return;
        }
        else if (!sporeClickedTick.isEmpty())
        {
            sporeClickedTick.clear();
        }

        // 3. Keep Run toggled on for fast axe/spike dodging
        ensureRunEnabled(client, clientInvoker, totalTicks);

        // 4. Eat hard food + Karambwan combo-eat
        tryEatFood(client, config, clientInvoker, invItems, currentHp, totalTicks);

        // 5. Hazard dodging (prioritized over attacking; never walk and attack on the same tick)
        Player local = client.getLocalPlayer();
        WorldPoint playerTemplate = local != null ? plugin.toTemplateWorldPoint(local.getLocalLocation()) : null;
        WorldPoint bossSw = plugin.toTemplateWorldPoint(boss.getWorldLocation());
        int bossSize = boss.getTransformedComposition() != null
                ? Math.max(1, boss.getTransformedComposition().getSize())
                : 2;
        int weaponRange = Math.max(1, weaponRangeSupplier.getAsInt());

        Set<WorldPoint> axeImminentTiles = computeImminentAxeTiles(plugin);
        Set<WorldPoint> spikeTiles = plugin.getSpikeDangerTiles();
        Set<WorldPoint> axeCurrentTiles = plugin.getAxeCurrentTiles();
        Set<WorldPoint> axePathTiles = plugin.getAxePathTiles();
        Set<WorldPoint> walkable = plugin.getLastWalkableArenaTiles();
        Set<WorldPoint> bossTiles = VardorvisArenaSolver.getFootprintTiles(bossSw, bossSize);

        Set<WorldPoint> immediateDanger = new LinkedHashSet<>(spikeTiles);
        immediateDanger.addAll(axeCurrentTiles);
        immediateDanger.addAll(axeImminentTiles);

        boolean standingUnderBoss = playerTemplate != null && bossTiles.contains(playerTemplate);
        boolean needsDodge = playerTemplate != null && (plugin.isPlayerInHazardDanger()
                || axeImminentTiles.contains(playerTemplate)
                || standingUnderBoss);

        boolean issuedMoveThisTick = false;
        if (needsDodge)
        {
            LocalPoint destLp = client.getLocalDestinationLocation();
            WorldPoint destTemplate = destLp != null ? plugin.toTemplateWorldPoint(destLp) : null;
            boolean alreadyMovingSafe = destTemplate != null
                    && !destTemplate.equals(playerTemplate)
                    && !bossTiles.contains(destTemplate)
                    && !immediateDanger.contains(destTemplate)
                    && !axePathTiles.contains(destTemplate)
                    && totalTicks - lastMoveTick <= 2;

            if (alreadyMovingSafe)
            {
                issuedMoveThisTick = true;
                activeMoveTarget = destTemplate;
                statusLabel = "Dodging";
            }
            else
            {
                List<WorldPoint> candidates = VardorvisArenaSolver.findCombatSafeTiles(
                        playerTemplate,
                        bossSw,
                        bossSize,
                        weaponRange,
                        spikeTiles,
                        axeCurrentTiles,
                        axeImminentTiles,
                        axePathTiles,
                        walkable,
                        plugin.getVariant() == VardorvisVariant.AWAKENED,
                        5
                );
                WorldPoint chosen = pickAndWalkFirstClickableTile(client, plugin, candidates, totalTicks);
                if (chosen != null)
                {
                    issuedMoveThisTick = true;
                    activeMoveTarget = chosen;
                    statusLabel = "Dodging";
                }
            }
        }
        else
        {
            activeMoveTarget = null;
        }

        // 6. Combat boost, Stamina, and Haemostatic dressing (shares 3-tick cooldown with prayer pot)
        if (canDrinkPotion(totalTicks))
        {
            if (tryDrinkCombatOrStaminaOrDressing(client, config, plugin, clientInvoker, invItems, currentHp, true, totalTicks))
            {
                recordPotionDrinkTick(totalTicks);
            }
        }

        // 7. Death Charge & Special Attack
        tryCastDeathCharge(client, config, plugin, clientInvoker, boss, totalTicks);
        tryActivateSpecialAttack(client, config, plugin, clientInvoker, boss, totalTicks);

        // 8. Attack / Re-attack Vardorvis (never on same tick as a walk command)
        if (!issuedMoveThisTick && VardorvisPlugin.ACTIVE_VARDORVIS_IDS.contains(boss.getId()))
        {
            boolean interactingBoss = local != null && local.getInteracting() == boss;
            if (!interactingBoss && totalTicks - lastAttackTick >= 2)
            {
                boolean safeApproach = playerTemplate != null && VardorvisArenaSolver.hasSafeMeleeApproach(
                        playerTemplate, bossSw, bossSize, weaponRange, immediateDanger, walkable);
                if (safeApproach)
                {
                    if (tryAttackVardorvis(client, boss, totalTicks))
                    {
                        statusLabel = "Fighting";
                    }
                }
                else
                {
                    WorldPoint meleeStep = findSafeMeleeRangeStepTile(
                            playerTemplate, bossSw, bossSize, weaponRange,
                            spikeTiles, axeCurrentTiles, axeImminentTiles, axePathTiles, walkable,
                            plugin.getVariant() == VardorvisVariant.AWAKENED);
                    if (meleeStep != null && tryWalkToTemplateTile(client, plugin, meleeStep, totalTicks))
                    {
                        issuedMoveThisTick = true;
                        activeMoveTarget = meleeStep;
                        statusLabel = "Repositioning";
                    }
                    else
                    {
                        statusLabel = "Waiting Safe";
                    }
                }
            }
            else if (interactingBoss)
            {
                statusLabel = "Fighting";
            }
        }

        // 9. Drop empty vials only if inventory is full and no movement happened
        if (config.autoDropEmptyVials()
                && !needsDodge
                && !issuedMoveThisTick
                && countEmptySlots(invItems) == 0
                && totalTicks - lastVialDropTick >= 3)
        {
            tryDropEmptyVial(client, clientInvoker, invItems, totalTicks);
        }
    }

    public void onBetweenKillsTick(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            HelperPrayerDebouncer prayerDebouncer,
            ItemManager itemManager,
            int totalTicks)
    {
        if (client == null || config == null || plugin == null || clientInvoker == null
                || !config.automateFight() || plugin.isAutomationStoppedOverride())
        {
            return;
        }
        if (client.getGameState() != GameState.LOGGED_IN
                || !HelperPrayerDebouncer.isPlayerAlive(client)
                || scriptPausedSupplier.getAsBoolean())
        {
            return;
        }
        if (client.isMenuOpen() || client.isWidgetSelected())
        {
            return;
        }

        Player local = client.getLocalPlayer();
        WorldPoint playerTemplate = local != null && local.getLocalLocation() != null
                ? plugin.toTemplateWorldPoint(local.getLocalLocation())
                : null;
        if (playerTemplate != null && !VardorvisArenaSolver.isInsideArena(playerTemplate))
        {
            statusLabel = "Enter Arena";
            return;
        }

        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);

        // Wait briefly for drops to appear right after boss death
        if (totalTicks - lastKillTick < 2)
        {
            disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
            statusLabel = "Loot Wait";
            return;
        }

        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        Item[] invItems = inv != null ? inv.getItems() : new Item[0];
        int emptySlots = countEmptySlots(invItems);
        int currentHp = client.getBoostedSkillLevel(Skill.HITPOINTS);
        int maxHp = client.getRealSkillLevel(Skill.HITPOINTS);
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);

        // 1. Loot drops & Temple Key
        if (config.autoLootDrops())
        {
            GroundLootCandidate loot = findBestGroundLoot(client, config, plugin, itemManager, invItems, emptySlots);
            if (loot != null)
            {
                disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
                if (emptySlots == 0 && !loot.isStackableInInv())
                {
                    if (config.autoDropEmptyVials() && tryDropEmptyVial(client, clientInvoker, invItems, totalTicks))
                    {
                        statusLabel = "Making Space";
                        return;
                    }
                    if (loot.isAlwaysLoot() && tryEatAnyAvailableFood(client, config, clientInvoker, invItems, totalTicks))
                    {
                        statusLabel = "Making Space";
                        return;
                    }
                }
                else if (totalTicks - lastLootTick >= 2 && tryLootGroundItem(client, loot, totalTicks))
                {
                    statusLabel = "Looting";
                    return;
                }
                else if (totalTicks - lastLootTick < 2)
                {
                    statusLabel = "Looting";
                    return;
                }
            }
        }

        // 2. Drop empty vials between kills
        if (config.autoDropEmptyVials() && totalTicks - lastVialDropTick >= 2)
        {
            if (tryDropEmptyVial(client, clientInvoker, invItems, totalTicks))
            {
                disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
                statusLabel = "Dropping Vial";
                return;
            }
        }

        // 3. Restock check before starting next kill
        int totalFood = countTotalFood(invItems);
        int prayerDoses = countPrayerPotionDoses(invItems);
        if (shouldRestockTeleportBetweenKills(
                config.autoEmergencyTeleport(),
                totalFood,
                config.minFoodForNextKill(),
                currentPrayer,
                prayerDoses,
                totalTicks,
                lastEmergencyTeleportTick))
        {
            disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
            if (tryInvokeEmergencyTeleport(client, config, plugin, clientInvoker, invItems, totalTicks, "Restock Teleport"))
            {
                return;
            }
        }

        // 4. Heal between kills (wait out eat cooldown before starting next kill)
        int targetBetweenHp = maxHp > 0 ? Math.min(config.betweenKillHealHp(), Math.max(20, maxHp - 5)) : config.betweenKillHealHp();
        if (currentHp < targetBetweenHp && totalFood > 0)
        {
            disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
            tryEatAnyAvailableFood(client, config, clientInvoker, invItems, totalTicks);
            statusLabel = "Healing";
            return;
        }

        // 5. Restore prayer & pre-pot between kills (wait out potion cooldown before starting next kill)
        int targetPrayer = maxPrayer > 0 ? Math.min(Math.max(config.autoDrinkPrayerThreshold(), 35), maxPrayer - 1) : 35;
        if (currentPrayer < targetPrayer)
        {
            VardorvisPlugin.PrayerPotionSlot potSlot = VardorvisPlugin.findBestPrayerPotionSlot(invItems);
            if (potSlot != null)
            {
                disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
                if (canDrinkPotion(totalTicks)
                        && invokeItemAction(client, clientInvoker, potSlot.getSlot(), potSlot.getItemId(), "Drink", 2))
                {
                    recordPotionDrinkTick(totalTicks);
                }
                statusLabel = "Restoring Prayer";
                return;
            }
        }

        if (needsBetweenKillPrePot(client, config, invItems, currentHp))
        {
            disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
            if (canDrinkPotion(totalTicks)
                    && tryDrinkCombatOrStaminaOrDressing(client, config, plugin, clientInvoker, invItems, currentHp, false, totalTicks))
            {
                recordPotionDrinkTick(totalTicks);
            }
            statusLabel = "Pre-Potting";
            return;
        }

        ensureRunEnabled(client, clientInvoker, totalTicks);

        // 6. Auto-start next kill when Vardorvis is available
        NPC boss = plugin.getVardorvisNpc();
        if (boss != null && !boss.isDead() && hasAttackOption(client, boss))
        {
            if (totalTicks - lastAttackTick >= 3)
            {
                if (prayerDebouncer != null
                        && client.getBoostedSkillLevel(Skill.PRAYER) > 0
                        && client.getRealSkillLevel(Skill.PRAYER) >= Rs2PrayerEnum.PROTECT_MELEE.getLevel())
                {
                    boolean meleeActive = HelperPrayerDebouncer.isPrayerActive(
                            client, Prayer.PROTECT_FROM_MELEE, Rs2PrayerEnum.PROTECT_MELEE);
                    prayerDebouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, meleeActive, tick);
                }
                if (tryAttackVardorvis(client, boss, totalTicks))
                {
                    statusLabel = "Starting Kill";
                    return;
                }
            }
            statusLabel = "Starting Kill";
            return;
        }

        disablePrayersIfIdle(client, prayerDebouncer, tick, totalTicks);
        statusLabel = "Waiting Respawn";
    }

    private void disablePrayersIfIdle(
            Client client,
            HelperPrayerDebouncer prayerDebouncer,
            int tick,
            int totalTicks)
    {
        if (prayerDebouncer != null && totalTicks - lastAttackTick >= 4)
        {
            prayerDebouncer.disableActivePrayers(client, tick);
        }
    }

    private boolean needsBetweenKillPrePot(
            Client client,
            VardorvisConfig config,
            Item[] invItems,
            int currentHp)
    {
        ItemSlot combatSlot = findBestCombatPotionSlot(invItems);
        if (combatSlot != null)
        {
            boolean isDivine = DIVINE_COMBAT_POTION_IDS.contains(combatSlot.getItemId());
            if (shouldDrinkCombatPotion(
                    config.autoDrinkCombatPotion(),
                    isDivine,
                    currentHp,
                    config.eatHpThreshold(),
                    client.getBoostedSkillLevel(Skill.STRENGTH),
                    client.getRealSkillLevel(Skill.STRENGTH),
                    config.combatReboostThreshold(),
                    client.getVarbitValue(VarbitID.DIVINESTRENGTH_POTION_TIME),
                    false))
            {
                return true;
            }
        }
        int runPct = client.getEnergy() / 100;
        boolean staminaActive = client.getVarbitValue(VarbitID.STAMINA_ACTIVE) != 0;
        return shouldDrinkStamina(config.autoDrinkStamina(), runPct, config.staminaEnergyThreshold(), staminaActive)
                && findBestStaminaPotionSlot(invItems) != null;
    }

    // =========================================================================
    // Runtime Helpers
    // =========================================================================

    private void popActiveStrangleSpores(Client client, HelperClientInvoker clientInvoker, int totalTicks)
    {
        int clickedThisPass = 0;
        for (int widgetId : VardorvisPlugin.STRANGLE_QTE_SPORE_WIDGET_IDS)
        {
            if (clickedThisPass >= 3)
            {
                break;
            }
            Widget spore = client.getWidget(widgetId);
            if (!VardorvisPlugin.isSporeWidgetActive(spore))
            {
                continue;
            }
            Integer prevTick = sporeClickedTick.get(widgetId);
            if (prevTick != null && totalTicks - prevTick < 2)
            {
                continue;
            }

            String[] actions = spore.getActions();
            int actionIdx = findFirstNonEmptyActionIndex(actions);
            if (actionIdx >= 0)
            {
                if (clientInvoker.invokeWidgetOp(client, widgetId, actionIdx + 1, actions[actionIdx], ""))
                {
                    sporeClickedTick.put(widgetId, totalTicks);
                    clickedThisPass++;
                }
            }
            else
            {
                Rectangle bounds = spore.getBounds();
                if (bounds != null && bounds.width > 0 && bounds.height > 0)
                {
                    rawBoundsClicker.accept(bounds);
                    sporeClickedTick.put(widgetId, totalTicks);
                    clickedThisPass++;
                }
            }
        }
    }

    private void ensureRunEnabled(Client client, HelperClientInvoker clientInvoker, int totalTicks)
    {
        if (client.getVarpValue(VarPlayerID.OPTION_RUN) == 1
                || client.getEnergy() < 500
                || totalTicks - lastRunToggleTick < 3)
        {
            return;
        }
        int runComponentId = resolveRunOrbComponentId(client);
        if (runComponentId > 0 && clientInvoker.invokeWidgetOp(client, runComponentId, 1, "Toggle Run", ""))
        {
            lastRunToggleTick = totalTicks;
        }
    }

    private boolean tryEatFood(
            Client client,
            VardorvisConfig config,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int currentHp,
            int totalTicks)
    {
        if (currentHp > config.eatHpThreshold())
        {
            return false;
        }

        int preferredId = config.foodType() != null ? config.foodType().getItemId() : -1;
        ItemSlot hardFood = findBestHardFoodSlot(invItems, preferredId);
        boolean ateSomething = false;

        if (hardFood != null && totalTicks - lastFoodEatTick >= FOOD_EAT_COOLDOWN_TICKS)
        {
            if (invokeItemAction(client, clientInvoker, hardFood.getSlot(), hardFood.getItemId(), "Eat", 2))
            {
                lastFoodEatTick = totalTicks;
                ateSomething = true;
            }
        }

        boolean shouldCombo = currentHp <= config.comboEatHpThreshold() || hardFood == null;
        if (shouldCombo && totalTicks - lastKarambwanEatTick >= KARAMBWAN_EAT_COOLDOWN_TICKS)
        {
            ItemSlot karambwan = findKarambwanSlot(invItems);
            if (karambwan != null
                    && invokeItemAction(client, clientInvoker, karambwan.getSlot(), karambwan.getItemId(), "Eat", 2))
            {
                lastKarambwanEatTick = totalTicks;
                ateSomething = true;
            }
        }

        return ateSomething;
    }

    private boolean tryEatAnyAvailableFood(
            Client client,
            VardorvisConfig config,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int totalTicks)
    {
        int preferredId = config.foodType() != null ? config.foodType().getItemId() : -1;
        ItemSlot hardFood = findBestHardFoodSlot(invItems, preferredId);
        if (hardFood != null && totalTicks - lastFoodEatTick >= FOOD_EAT_COOLDOWN_TICKS)
        {
            if (invokeItemAction(client, clientInvoker, hardFood.getSlot(), hardFood.getItemId(), "Eat", 2))
            {
                lastFoodEatTick = totalTicks;
                return true;
            }
        }
        ItemSlot karambwan = findKarambwanSlot(invItems);
        if (karambwan != null && totalTicks - lastKarambwanEatTick >= KARAMBWAN_EAT_COOLDOWN_TICKS)
        {
            if (invokeItemAction(client, clientInvoker, karambwan.getSlot(), karambwan.getItemId(), "Eat", 2))
            {
                lastKarambwanEatTick = totalTicks;
                return true;
            }
        }
        return false;
    }

    private boolean tryDrinkCombatOrStaminaOrDressing(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int currentHp,
            boolean inActiveFight,
            int totalTicks)
    {
        ItemSlot combatSlot = findBestCombatPotionSlot(invItems);
        if (combatSlot != null)
        {
            boolean isDivine = DIVINE_COMBAT_POTION_IDS.contains(combatSlot.getItemId());
            int boostedStr = client.getBoostedSkillLevel(Skill.STRENGTH);
            int realStr = client.getRealSkillLevel(Skill.STRENGTH);
            int divineTime = client.getVarbitValue(VarbitID.DIVINESTRENGTH_POTION_TIME);
            if (shouldDrinkCombatPotion(
                    config.autoDrinkCombatPotion(),
                    isDivine,
                    currentHp,
                    config.eatHpThreshold(),
                    boostedStr,
                    realStr,
                    config.combatReboostThreshold(),
                    divineTime,
                    inActiveFight))
            {
                if (invokeItemAction(client, clientInvoker, combatSlot.getSlot(), combatSlot.getItemId(), "Drink", 2))
                {
                    return true;
                }
            }
        }

        int runPct = client.getEnergy() / 100;
        boolean staminaActive = client.getVarbitValue(VarbitID.STAMINA_ACTIVE) != 0;
        if (shouldDrinkStamina(config.autoDrinkStamina(), runPct, config.staminaEnergyThreshold(), staminaActive))
        {
            ItemSlot stamSlot = findBestStaminaPotionSlot(invItems);
            if (stamSlot != null && invokeItemAction(client, clientInvoker, stamSlot.getSlot(), stamSlot.getItemId(), "Drink", 2))
            {
                return true;
            }
        }

        if (inActiveFight && plugin.getBleedTicksRemaining() >= 6)
        {
            ItemSlot dressing = findBestHaemostaticSlot(invItems);
            if (dressing != null && invokeItemAction(client, clientInvoker, dressing.getSlot(), dressing.getItemId(), "Use", 2))
            {
                return true;
            }
        }

        return false;
    }

    private void tryCastDeathCharge(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            NPC boss,
            int totalTicks)
    {
        if (!config.autoCastDeathCharge() || boss == null)
        {
            return;
        }
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        boolean hasRunes = HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.FIRE) >= 1
                && HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.BLOOD) >= 1
                && HelperRunePouchUtil.getRuneCountInPossession(client, inv, equip, Runes.DEATH) >= 1;
        boolean activeOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_DEATH_CHARGE_COOLDOWN) >= 1;

        if (!shouldCastDeathCharge(
                config.autoCastDeathCharge(),
                plugin.isInActiveFight(),
                boss.isDead(),
                plugin.isStrangleActive(),
                plugin.getEstimatedHp(),
                config.deathChargeHpThreshold(),
                client.getVarbitValue(VarbitID.SPELLBOOK),
                activeOrCooldown,
                client.getBoostedSkillLevel(Skill.MAGIC),
                hasRunes,
                totalTicks,
                lastDeathChargeTick))
        {
            return;
        }

        if (clientInvoker.invokeSpellWidget(client, InterfaceID.MagicSpellbook.DEATH_CHARGE, "Death Charge"))
        {
            lastDeathChargeTick = totalTicks;
        }
    }

    private void tryActivateSpecialAttack(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            NPC boss,
            int totalTicks)
    {
        if (!config.autoSpecialAttack() || boss == null)
        {
            return;
        }
        int specEnergyRaw = client.getVarpValue(VarPlayerID.SA_ENERGY);
        boolean specActive = client.getVarpValue(VarPlayerID.SA_ATTACK) == 1;

        if (!shouldEnableSpecialAttack(
                config.autoSpecialAttack(),
                plugin.isInActiveFight(),
                boss.isDead(),
                plugin.isStrangleActive(),
                specActive,
                specEnergyRaw,
                config.specialAttackMinEnergy(),
                plugin.getEstimatedHp(),
                plugin.getVariant().getMaxHp(),
                config.specialAttackBelowHpPercent(),
                totalTicks,
                lastSpecToggleTick))
        {
            return;
        }

        int specOrbId = resolveSpecOrbComponentId(client);
        if (clientInvoker.invokeWidgetOp(client, specOrbId, 1, "Use", "<col=00ff00>Special Attack</col>"))
        {
            lastSpecToggleTick = totalTicks;
        }
    }

    private WorldPoint pickAndWalkFirstClickableTile(
            Client client,
            VardorvisPlugin plugin,
            List<WorldPoint> candidates,
            int totalTicks)
    {
        if (candidates == null || candidates.isEmpty())
        {
            return null;
        }
        for (WorldPoint tile : candidates)
        {
            if (tryWalkToTemplateTile(client, plugin, tile, totalTicks))
            {
                return tile;
            }
        }
        return null;
    }

    private boolean tryWalkToTemplateTile(
            Client client,
            VardorvisPlugin plugin,
            WorldPoint templateTile,
            int totalTicks)
    {
        if (templateTile == null)
        {
            return false;
        }
        LocalPoint lp = plugin.toInstanceLocalPoint(templateTile);
        WorldView wv = client.getTopLevelWorldView();
        if (lp == null || wv == null)
        {
            return false;
        }
        Point canvasPt = canvasPointProjector.apply(client, lp);
        if (canvasPt == null)
        {
            return false;
        }
        int vw = client.getViewportWidth();
        int vh = client.getViewportHeight();
        if (vw > 0 && vh > 0)
        {
            int vx = client.getViewportXOffset();
            int vy = client.getViewportYOffset();
            if (canvasPt.getX() < vx || canvasPt.getX() >= vx + vw
                    || canvasPt.getY() < vy || canvasPt.getY() >= vy + vh)
            {
                return false;
            }
        }

        Rectangle clickBounds = new Rectangle(Math.max(1, canvasPt.getX() - 2), Math.max(1, canvasPt.getY() - 2), 4, 4);
        NewMenuEntry entry = new NewMenuEntry()
                .param0(canvasPt.getX())
                .param1(canvasPt.getY())
                .type(MenuAction.WALK)
                .identifier(0)
                .itemId(-1)
                .option("Walk here")
                .target("");
        menuInvoker.accept(entry, clickBounds);
        lastMoveTick = totalTicks;
        return true;
    }

    private boolean tryAttackVardorvis(Client client, NPC boss, int totalTicks)
    {
        if (client == null || boss == null || boss.isDead())
        {
            return false;
        }
        NPCComposition comp = boss.getTransformedComposition();
        if (comp == null)
        {
            comp = client.getNpcDefinition(boss.getId());
        }
        String[] actions = comp != null ? comp.getActions() : null;
        int actionIdx = findAttackActionIndex(actions);
        if (actionIdx < 0)
        {
            return false;
        }
        MenuAction menuAction = npcActionIndexToMenuAction(actionIdx);
        if (menuAction == null)
        {
            return false;
        }
        Rectangle bounds = resolveNpcClickBounds(boss);
        int worldViewId = boss.getWorldView() != null ? boss.getWorldView().getId() : WorldView.TOPLEVEL;
        String targetName = boss.getName() != null ? boss.getName() : "Vardorvis";

        NewMenuEntry entry = new NewMenuEntry()
                .param0(0)
                .param1(0)
                .opcode(menuAction.getId())
                .identifier(boss.getIndex())
                .itemId(-1)
                .option(actions[actionIdx])
                .target(targetName)
                .actor(boss)
                .worldViewId(worldViewId);

        menuInvoker.accept(entry, bounds);
        lastAttackTick = totalTicks;
        return true;
    }

    private boolean hasAttackOption(Client client, NPC boss)
    {
        if (client == null || boss == null)
        {
            return false;
        }
        NPCComposition comp = boss.getTransformedComposition();
        if (comp == null)
        {
            comp = client.getNpcDefinition(boss.getId());
        }
        return comp != null && findAttackActionIndex(comp.getActions()) >= 0;
    }

    private GroundLootCandidate findBestGroundLoot(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            ItemManager itemManager,
            Item[] invItems,
            int emptySlots)
    {
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return null;
        }
        Scene scene = wv.getScene();
        if (scene == null || scene.getTiles() == null)
        {
            return null;
        }
        int plane = wv.getPlane();
        Tile[][][] tiles = scene.getTiles();
        if (plane < 0 || plane >= tiles.length || tiles[plane] == null)
        {
            return null;
        }

        GroundLootCandidate best = null;
        Tile[][] planeTiles = tiles[plane];
        for (int x = 0; x < planeTiles.length; x++)
        {
            Tile[] col = planeTiles[x];
            if (col == null)
            {
                continue;
            }
            for (int y = 0; y < col.length; y++)
            {
                Tile tile = col[y];
                if (tile == null)
                {
                    continue;
                }
                List<TileItem> groundItems = tile.getGroundItems();
                if (groundItems == null || groundItems.isEmpty())
                {
                    continue;
                }
                WorldPoint templateWp = plugin.toTemplateWorldPoint(tile.getWorldLocation());
                if (!VardorvisArenaSolver.isInsideArena(templateWp))
                {
                    continue;
                }
                LocalPoint lp = tile.getLocalLocation();
                if (lp == null)
                {
                    continue;
                }
                for (TileItem item : groundItems)
                {
                    if (item == null)
                    {
                        continue;
                    }
                    int id = item.getId();
                    ItemComposition comp = client.getItemDefinition(id);
                    String name = comp != null && comp.getName() != null ? comp.getName() : "";
                    boolean stackableInInv = comp != null && comp.isStackable() && containsItemId(invItems, id);
                    boolean alwaysLoot = isAlwaysLootItem(id, name);

                    long unitPrice = 0L;
                    if (itemManager != null)
                    {
                        int canonicalId = itemManager.canonicalize(id);
                        unitPrice = itemManager.getItemPrice(canonicalId);
                    }
                    int qty = Math.max(1, item.getQuantity());
                    if (!shouldLootGroundItem(
                            id, name, qty, (int) Math.min(Integer.MAX_VALUE, unitPrice),
                            config.minLootValue(), alwaysLoot, emptySlots, stackableInInv))
                    {
                        continue;
                    }
                    long totalValue = unitPrice * qty;
                    GroundLootCandidate candidate = new GroundLootCandidate(
                            item, lp, name, alwaysLoot, totalValue, stackableInInv);
                    if (isBetterLoot(candidate, best))
                    {
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    private static boolean isBetterLoot(GroundLootCandidate a, GroundLootCandidate b)
    {
        if (b == null)
        {
            return true;
        }
        if (a.isAlwaysLoot() != b.isAlwaysLoot())
        {
            return a.isAlwaysLoot();
        }
        return a.getTotalValue() > b.getTotalValue();
    }

    private boolean tryLootGroundItem(Client client, GroundLootCandidate loot, int totalTicks)
    {
        LocalPoint lp = loot.getLocalPoint();
        WorldView wv = client.getTopLevelWorldView();
        if (lp == null || wv == null)
        {
            return false;
        }
        Rectangle bounds = new Rectangle(1, 1, 10, 10);
        Point pt = canvasPointProjector.apply(client, lp);
        if (pt != null && pt.getX() > 0 && pt.getY() > 0)
        {
            bounds = new Rectangle(Math.max(1, pt.getX() - 4), Math.max(1, pt.getY() - 4), 8, 8);
        }
        String target = loot.getName() != null && !loot.getName().isEmpty()
                ? "<col=ff9040>" + loot.getName()
                : "";
        NewMenuEntry entry = new NewMenuEntry()
                .option("Take")
                .target(target)
                .identifier(loot.getTileItem().getId())
                .opcode(MenuAction.GROUND_ITEM_THIRD_OPTION.getId())
                .param0(lp.getSceneX())
                .param1(lp.getSceneY())
                .itemId(-1)
                .worldViewId(lp.getWorldView());
        menuInvoker.accept(entry, bounds);
        lastLootTick = totalTicks;
        return true;
    }

    private boolean tryDropEmptyVial(
            Client client,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int totalTicks)
    {
        ItemSlot vialSlot = findEmptyVialSlot(invItems);
        if (vialSlot == null)
        {
            return false;
        }
        if (invokeItemAction(client, clientInvoker, vialSlot.getSlot(), vialSlot.getItemId(), "Drop", 7))
        {
            lastVialDropTick = totalTicks;
            return true;
        }
        return false;
    }

    private boolean tryInvokeEmergencyTeleport(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int totalTicks,
            String reason)
    {
        EmergencyTeleportSlot tpSlot = findEmergencyTeleportSlot(invItems, config.emergencyTeleport());
        if (tpSlot == null)
        {
            return false;
        }
        if (invokeItemAction(client, clientInvoker, tpSlot.getSlot(), tpSlot.getItemId(), tpSlot.getAction(), 2))
        {
            plugin.disableFullAutomation(reason, false);
            lastEmergencyTeleportTick = totalTicks;
            return true;
        }
        return false;
    }

    private boolean invokeItemAction(
            Client client,
            HelperClientInvoker clientInvoker,
            int slot,
            int itemId,
            String action,
            int defaultIdentifier)
    {
        ItemComposition comp = client.getItemDefinition(itemId);
        String target = (comp != null && comp.getName() != null && !comp.getName().isEmpty())
                ? "<col=ff9040>" + comp.getName() + "</col>"
                : "";
        return clientInvoker.invokeInventoryAction(client, slot, itemId, action, target, defaultIdentifier);
    }

    private static Set<WorldPoint> computeImminentAxeTiles(VardorvisPlugin plugin)
    {
        if (plugin.getTrackedAxes().isEmpty())
        {
            return Collections.emptySet();
        }
        List<VardorvisArenaSolver.AxeSnapshot> snapshots = new ArrayList<>(plugin.getTrackedAxes().size());
        for (VardorvisPlugin.TrackedAxe axe : plugin.getTrackedAxes().values())
        {
            if (axe != null)
            {
                snapshots.add(axe.toSnapshot());
            }
        }
        return VardorvisArenaSolver.projectImminentAxeTiles(snapshots);
    }

    private static WorldPoint findSafeMeleeRangeStepTile(
            WorldPoint playerTemplate,
            WorldPoint bossSw,
            int bossSize,
            int weaponRange,
            Set<WorldPoint> spikes,
            Set<WorldPoint> axeNow,
            Set<WorldPoint> axeImminent,
            Set<WorldPoint> axePath,
            Set<WorldPoint> walkable,
            boolean isAwakened)
    {
        if (playerTemplate == null || bossSw == null)
        {
            return null;
        }
        List<WorldPoint> candidates = VardorvisArenaSolver.findCombatSafeTiles(
                playerTemplate,
                bossSw,
                bossSize,
                weaponRange,
                spikes,
                axeNow,
                axeImminent,
                axePath,
                walkable,
                isAwakened,
                6
        );
        for (WorldPoint tile : candidates)
        {
            if (tile != null
                    && !tile.equals(playerTemplate)
                    && VardorvisArenaSolver.isInMeleeRange(tile, bossSw, bossSize, weaponRange)
                    && VardorvisArenaSolver.chebyshevDistance(playerTemplate, tile) <= 4
                    && !axeImminent.contains(tile)
                    && !spikes.contains(tile))
            {
                return tile;
            }
        }
        return null;
    }

    private static Rectangle resolveNpcClickBounds(NPC npc)
    {
        Shape hull = npc.getConvexHull();
        if (hull != null)
        {
            Rectangle bounds = hull.getBounds();
            if (bounds != null && bounds.width > 0 && bounds.height > 0)
            {
                return bounds;
            }
        }
        return Microbot.getClient() != null
                ? Rs2UiHelper.getDefaultRectangle()
                : new Rectangle(1, 1, 10, 10);
    }

    private static int resolveRunOrbComponentId(Client client)
    {
        Widget mainOrb = client.getWidget(InterfaceID.Orbs.RUNBUTTON);
        if (mainOrb != null && !mainOrb.isHidden())
        {
            return InterfaceID.Orbs.RUNBUTTON;
        }
        Widget nomapOrb = client.getWidget(InterfaceID.OrbsNomap.RUNBUTTON);
        if (nomapOrb != null && !nomapOrb.isHidden())
        {
            return InterfaceID.OrbsNomap.RUNBUTTON;
        }
        return InterfaceID.Orbs.RUNBUTTON;
    }

    public static int resolveSpecOrbComponentId(Client client)
    {
        if (client != null)
        {
            Widget specBtn = client.getWidget(InterfaceID.Orbs.SPECBUTTON);
            if (specBtn != null && !specBtn.isHidden() && findFirstNonEmptyActionIndex(specBtn.getActions()) >= 0)
            {
                return InterfaceID.Orbs.SPECBUTTON;
            }
        }
        return SPEC_ORB_LEGACY_COMPONENT_ID;
    }

    private static int findFirstNonEmptyActionIndex(String[] actions)
    {
        if (actions == null)
        {
            return -1;
        }
        for (int i = 0; i < actions.length; i++)
        {
            if (actions[i] != null && !actions[i].trim().isEmpty())
            {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsItemId(Item[] items, int targetId)
    {
        if (items == null)
        {
            return false;
        }
        for (Item item : items)
        {
            if (item != null && item.getQuantity() > 0 && item.getId() == targetId)
            {
                return true;
            }
        }
        return false;
    }

    private static int countEmptySlots(Item[] items)
    {
        if (items == null)
        {
            return 28;
        }
        int filled = 0;
        for (int i = 0; i < Math.min(28, items.length); i++)
        {
            Item item = items[i];
            if (item != null && item.getId() > 0 && item.getQuantity() > 0)
            {
                filled++;
            }
        }
        return Math.max(0, 28 - filled);
    }

    // =========================================================================
    // Pure Unit-Testable Decision Helpers
    // =========================================================================

    public static ItemSlot findBestHardFoodSlot(Item[] items, int preferredFoodId)
    {
        if (items == null || items.length == 0)
        {
            return null;
        }
        if (preferredFoodId > 0)
        {
            for (int i = 0; i < items.length; i++)
            {
                Item item = items[i];
                if (item != null && item.getQuantity() > 0 && item.getId() == preferredFoodId)
                {
                    return new ItemSlot(i, item.getId());
                }
            }
        }
        for (int foodId : HARD_FOOD_PRIORITY_IDS)
        {
            for (int i = 0; i < items.length; i++)
            {
                Item item = items[i];
                if (item != null && item.getQuantity() > 0 && item.getId() == foodId)
                {
                    return new ItemSlot(i, item.getId());
                }
            }
        }
        return null;
    }

    public static ItemSlot findKarambwanSlot(Item[] items)
    {
        return findFirstByPriority(items, KARAMBWAN_IDS);
    }

    public static ItemSlot findBestCombatPotionSlot(Item[] items)
    {
        return findFirstByPriority(items, COMBAT_POTION_PRIORITY_IDS);
    }

    public static ItemSlot findBestStaminaPotionSlot(Item[] items)
    {
        return findFirstByPriority(items, STAMINA_POTION_PRIORITY_IDS);
    }

    public static ItemSlot findBestHaemostaticSlot(Item[] items)
    {
        return findFirstByPriority(items, HAEMOSTATIC_PRIORITY_IDS);
    }

    public static ItemSlot findEmptyVialSlot(Item[] items)
    {
        if (items == null)
        {
            return null;
        }
        for (int i = 0; i < items.length; i++)
        {
            Item item = items[i];
            if (item != null && item.getQuantity() > 0 && item.getId() == ItemID.VIAL_EMPTY)
            {
                return new ItemSlot(i, ItemID.VIAL_EMPTY);
            }
        }
        return null;
    }

    private static ItemSlot findFirstByPriority(Item[] items, int[] priorityIds)
    {
        if (items == null || items.length == 0 || priorityIds == null)
        {
            return null;
        }
        for (int targetId : priorityIds)
        {
            for (int i = 0; i < items.length; i++)
            {
                Item item = items[i];
                if (item != null && item.getQuantity() > 0 && item.getId() == targetId)
                {
                    return new ItemSlot(i, item.getId());
                }
            }
        }
        return null;
    }

    public static EmergencyTeleportSlot findEmergencyTeleportSlot(
            Item[] items,
            VardorvisConfig.EmergencyTeleport preferred)
    {
        if (items == null || items.length == 0)
        {
            return null;
        }
        if (preferred != null && preferred != VardorvisConfig.EmergencyTeleport.NONE)
        {
            EmergencyTeleportSlot match = matchTeleportType(items, preferred);
            if (match != null)
            {
                return match;
            }
        }
        for (VardorvisConfig.EmergencyTeleport fallback : new VardorvisConfig.EmergencyTeleport[]{
                VardorvisConfig.EmergencyTeleport.HOUSE_TABLET,
                VardorvisConfig.EmergencyTeleport.ROYAL_SEED_POD,
                VardorvisConfig.EmergencyTeleport.ECTOPHIAL
        })
        {
            EmergencyTeleportSlot match = matchTeleportType(items, fallback);
            if (match != null)
            {
                return match;
            }
        }
        return null;
    }

    private static EmergencyTeleportSlot matchTeleportType(
            Item[] items,
            VardorvisConfig.EmergencyTeleport tpType)
    {
        String action;
        switch (tpType)
        {
            case HOUSE_TABLET:
                action = "Break";
                break;
            case ROYAL_SEED_POD:
                action = "Commune";
                break;
            case ECTOPHIAL:
                action = "Empty";
                break;
            default:
                return null;
        }
        int targetId = tpType.getPrimaryItemId();
        for (int i = 0; i < items.length; i++)
        {
            Item item = items[i];
            if (item != null && item.getQuantity() > 0 && item.getId() == targetId)
            {
                return new EmergencyTeleportSlot(i, item.getId(), action);
            }
        }
        return null;
    }

    public static int countTotalFood(Item[] items)
    {
        if (items == null || items.length == 0)
        {
            return 0;
        }
        int count = 0;
        for (Item item : items)
        {
            if (item == null || item.getQuantity() <= 0)
            {
                continue;
            }
            int id = item.getId();
            if (isKnownFoodId(id))
            {
                count += item.getQuantity();
            }
        }
        return count;
    }

    private static boolean isKnownFoodId(int id)
    {
        for (int hardId : HARD_FOOD_PRIORITY_IDS)
        {
            if (id == hardId)
            {
                return true;
            }
        }
        for (int bwId : KARAMBWAN_IDS)
        {
            if (id == bwId)
            {
                return true;
            }
        }
        return false;
    }

    public static int countPrayerPotionDoses(Item[] items)
    {
        if (items == null || items.length == 0)
        {
            return 0;
        }
        int totalDoses = 0;
        for (Item item : items)
        {
            if (item == null || item.getQuantity() <= 0)
            {
                continue;
            }
            Integer doses = PRAYER_POTION_DOSES.get(item.getId());
            if (doses != null)
            {
                totalDoses += doses * item.getQuantity();
            }
        }
        return totalDoses;
    }

    public static boolean shouldEmergencyTeleportInFight(
            boolean enabled,
            int currentHp,
            int teleportHp,
            int eatHp,
            int totalFoodCount,
            int currentPrayer,
            int prayerDoses,
            int currentTick,
            int lastTeleportTick)
    {
        if (!enabled || currentTick - lastTeleportTick < 8)
        {
            return false;
        }
        if (totalFoodCount <= 0 && currentHp <= Math.max(1, teleportHp))
        {
            return true;
        }
        // Also bail if completely out of prayer + prayer restores while low HP
        return currentPrayer <= 0 && prayerDoses <= 0 && currentHp <= Math.max(1, eatHp);
    }

    public static boolean shouldRestockTeleportBetweenKills(
            boolean enabled,
            int totalFoodCount,
            int minFoodForNextKill,
            int currentPrayer,
            int prayerDoses,
            int currentTick,
            int lastTeleportTick)
    {
        if (!enabled || currentTick - lastTeleportTick < 8)
        {
            return false;
        }
        if (totalFoodCount < Math.max(0, minFoodForNextKill))
        {
            return true;
        }
        return prayerDoses <= 0 && currentPrayer < 30;
    }

    public static boolean shouldDrinkCombatPotion(
            boolean enabled,
            boolean isDivine,
            int currentHp,
            int eatHpThreshold,
            int boostedStr,
            int realStr,
            int reboostThreshold,
            int divineStrTimeVarbit,
            boolean inActiveFight)
    {
        if (!enabled || realStr <= 0)
        {
            return false;
        }
        if (isDivine)
        {
            int minSafeHp = inActiveFight ? Math.max(25, eatHpThreshold + 10) : 25;
            if (currentHp <= minSafeHp)
            {
                return false;
            }
            if (divineStrTimeVarbit > 0)
            {
                return false;
            }
        }
        int boostDelta = boostedStr - realStr;
        return boostDelta <= Math.max(0, reboostThreshold);
    }

    public static boolean shouldDrinkStamina(
            boolean enabled,
            int runEnergyPct,
            int staminaThreshold,
            boolean staminaActive)
    {
        if (!enabled || staminaActive)
        {
            return false;
        }
        return runEnergyPct < Math.max(1, staminaThreshold);
    }

    public static boolean shouldCastDeathCharge(
            boolean enabled,
            boolean inActiveFight,
            boolean isBossDead,
            boolean isStrangleActive,
            int estimatedBossHp,
            int hpThreshold,
            int spellbookVarbit,
            boolean activeOrCooldown,
            int boostedMagic,
            boolean hasRunes,
            int currentTick,
            int lastCastTick)
    {
        if (!enabled || !inActiveFight || isBossDead || isStrangleActive || activeOrCooldown || !hasRunes)
        {
            return false;
        }
        if (spellbookVarbit != Rs2Spellbook.ARCEUUS.getValue())
        {
            return false;
        }
        if (boostedMagic < DEATH_CHARGE_REQUIRED_MAGIC)
        {
            return false;
        }
        if (estimatedBossHp <= 0 || estimatedBossHp > hpThreshold)
        {
            return false;
        }
        return currentTick - lastCastTick >= DEATH_CHARGE_COOLDOWN_TICKS;
    }

    public static boolean shouldEnableSpecialAttack(
            boolean enabled,
            boolean inActiveFight,
            boolean isBossDead,
            boolean isStrangleActive,
            boolean specAlreadyActive,
            int specEnergyRaw,
            int minEnergyPct,
            int estimatedBossHp,
            int maxBossHp,
            int belowHpPct,
            int currentTick,
            int lastToggleTick)
    {
        if (!enabled || !inActiveFight || isBossDead || isStrangleActive || specAlreadyActive)
        {
            return false;
        }
        if (currentTick - lastToggleTick < 2)
        {
            return false;
        }
        int requiredRaw = Math.max(0, minEnergyPct) * 10;
        if (specEnergyRaw < requiredRaw)
        {
            return false;
        }
        if (belowHpPct < 100 && maxBossHp > 0 && estimatedBossHp > 0)
        {
            double hpPct = (estimatedBossHp * 100.0) / maxBossHp;
            if (hpPct > belowHpPct)
            {
                return false;
            }
        }
        return true;
    }

    public static boolean isAlwaysLootItem(int itemId, String itemName)
    {
        if (ALWAYS_LOOT_ITEM_IDS.contains(itemId))
        {
            return true;
        }
        if (itemName == null || itemName.isEmpty())
        {
            return false;
        }
        String lower = itemName.toLowerCase(Locale.ROOT);
        return lower.contains("clue scroll")
                || lower.contains("scroll box")
                || lower.contains("brimstone key")
                || lower.contains("ancient shard")
                || lower.contains("vestige")
                || lower.contains("virtus")
                || lower.contains("awakener")
                || lower.contains("chromium ingot")
                || lower.contains("axe head")
                || lower.contains("strangled tablet")
                || lower.contains("blood quartz");
    }

    public static boolean shouldLootGroundItem(
            int itemId,
            String itemName,
            int quantity,
            int unitPrice,
            int minLootValue,
            boolean alwaysLoot,
            int emptyInvSlots,
            boolean stackableInInventory)
    {
        if (itemId <= 0 || quantity <= 0)
        {
            return false;
        }
        if (alwaysLoot)
        {
            return true;
        }
        if (emptyInvSlots <= 0 && !stackableInInventory)
        {
            return false;
        }
        long totalValue = (long) Math.max(0, unitPrice) * Math.max(1, quantity);
        return totalValue >= Math.max(0, minLootValue);
    }

    public static int findAttackActionIndex(String[] npcActions)
    {
        if (npcActions == null)
        {
            return -1;
        }
        for (int i = 0; i < npcActions.length; i++)
        {
            String action = npcActions[i];
            if (action != null && action.equalsIgnoreCase("Attack"))
            {
                return i;
            }
        }
        return -1;
    }

    public static MenuAction npcActionIndexToMenuAction(int actionIndex)
    {
        switch (actionIndex)
        {
            case 0:
                return MenuAction.NPC_FIRST_OPTION;
            case 1:
                return MenuAction.NPC_SECOND_OPTION;
            case 2:
                return MenuAction.NPC_THIRD_OPTION;
            case 3:
                return MenuAction.NPC_FOURTH_OPTION;
            case 4:
                return MenuAction.NPC_FIFTH_OPTION;
            default:
                return null;
        }
    }
}
