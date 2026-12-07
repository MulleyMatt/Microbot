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
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.ScriptPauseController;
import net.runelite.client.plugins.microbot.globval.enums.InterfaceTab;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.helpercommon.HelperRunePouchUtil;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.magic.Runes;
import net.runelite.client.plugins.microbot.util.magic.thralls.Rs2Thrall;
import net.runelite.client.plugins.microbot.util.magic.thralls.ThrallType;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.vardorvis.VardorvisConfig.HumanizationProfile;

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
            ItemID.MARLIN,
            ItemID.MANTARAY,
            ItemID.BLIGHTED_MANTARAY,
            ItemID.BLUEFIN,
            ItemID.DARK_CRAB,
            ItemID.SEATURTLE,
            ItemID.ANTELOPEMOON_COOKED,
            ItemID.DASHINGKEBBIT_COOKED,
            ItemID.ANTELOPESUN_COOKED,
            ItemID.POTATO_TUNA_SWEETCORN,
            ItemID.SHARK,
            ItemID.HALIBUT,
            ItemID.POTATO_MUSHROOM_ONION,
            ItemID.MONKFISH,
            ItemID.SWORDFISH,
            ItemID.LOBSTER,
            ItemID.HALF_PINEAPPLE_PIZZA,
            ItemID.PINEAPPLE_PIZZA,
            ItemID.HALF_SUMMER_PIE,
            ItemID.SUMMER_PIE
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
    private int lastThrallTick = -VardorvisPlugin.THRALL_RECAST_DEBOUNCE_TICKS;
    private int lastPrayerPotionTick = -VardorvisPlugin.PRAYER_POTION_DRINK_COOLDOWN_TICKS;
    private int lastHoverTick = -10;

    private boolean killInitialized = false;
    private int postKillLootWaitTicks = 2;
    private int currentLootIntervalTicks = 2;
    private int postKillPrayerDisableTick = -1;
    private int betweenKillIdleDuration = 0;
    private int betweenKillIdleUntilTick = -1;
    private boolean betweenKillIdleStarted = false;
    private int killsSinceCameraNudge = 0;
    private int deferredTendrilTick = -10;
    private int thrallDriftReadyTick = -1;
    private int specDriftReadyTick = -1;
    private int deathChargeDriftReadyTick = -1;
    private VardorvisHumanizer.BetweenKillPrepOrder betweenKillPrepOrder =
            VardorvisHumanizer.BetweenKillPrepOrder.LOOT_FIRST;
    private boolean skipSparseVialThisKill = false;
    private boolean staggerStartAttack = false;
    private int startKillPrayerArmedTick = -1;
    private int lastQuickPrayerOrbTick = -10;
    private int lastOffscreenCameraNudgeTick = -10;
    private int eatNoticeReadyTick = -1;
    private int prayerPotNoticeReadyTick = -1;
    private int boostNoticeReadyTick = -1;
    private int reattackReadyTick = -1;
    private int nextIdleFidgetTick = -1;
    private int nextMidFightCameraTick = -1;
    private boolean idleDriftDoneThisPause = false;
    private boolean betweenKillRecoveryRecorded = false;
    private long lastLeftArenaMillis = 0L;

    private final Map<Integer, Integer> sporeClickedTick = new HashMap<>();
    private final VardorvisHumanizer humanizer = new VardorvisHumanizer();
    private final VardorvisHumanizedInput humanizedInput = new VardorvisHumanizedInput();
    private final HelperPrayerDebouncer humanizedPrayerDebouncer = new HelperPrayerDebouncer(950L);

    {
        humanizedPrayerDebouncer.setToggleActionForTest(p -> {});
    }

    public VardorvisHumanizer getHumanizer()
    {
        return humanizer;
    }

    public VardorvisHumanizedInput getHumanizedInput()
    {
        return humanizedInput;
    }

    HelperPrayerDebouncer getHumanizedPrayerDebouncer()
    {
        return humanizedPrayerDebouncer;
    }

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
        reset(false);
    }

    public void reset(boolean preserveEscapeTeleport)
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
        lastThrallTick = -VardorvisPlugin.THRALL_RECAST_DEBOUNCE_TICKS;
        lastPrayerPotionTick = -VardorvisPlugin.PRAYER_POTION_DRINK_COOLDOWN_TICKS;
        lastHoverTick = -10;
        killInitialized = false;
        postKillLootWaitTicks = 2;
        currentLootIntervalTicks = 2;
        postKillPrayerDisableTick = -1;
        betweenKillIdleDuration = 0;
        betweenKillIdleUntilTick = -1;
        betweenKillIdleStarted = false;
        killsSinceCameraNudge = 0;
        deferredTendrilTick = -10;
        thrallDriftReadyTick = -1;
        specDriftReadyTick = -1;
        deathChargeDriftReadyTick = -1;
        betweenKillPrepOrder = VardorvisHumanizer.BetweenKillPrepOrder.LOOT_FIRST;
        skipSparseVialThisKill = false;
        staggerStartAttack = false;
        startKillPrayerArmedTick = -1;
        lastQuickPrayerOrbTick = -10;
        lastOffscreenCameraNudgeTick = -10;
        eatNoticeReadyTick = -1;
        prayerPotNoticeReadyTick = -1;
        boostNoticeReadyTick = -1;
        reattackReadyTick = -1;
        nextIdleFidgetTick = -1;
        nextMidFightCameraTick = -1;
        idleDriftDoneThisPause = false;
        betweenKillRecoveryRecorded = false;
        lastLeftArenaMillis = 0L;
        sporeClickedTick.clear();
        humanizedPrayerDebouncer.reset();
        humanizedInput.cancelPending(preserveEscapeTeleport);
    }

    public void shutdown()
    {
        reset(false);
        humanizer.resetSession();
        humanizedInput.shutdown();
    }

    public void onHumanizationConfigChanged(VardorvisConfig config)
    {
        humanizedInput.cancelPending(false);
        if (config != null)
        {
            humanizer.rollTripRestockMinFood(config);
            humanizer.rollKillThresholds(config);
        }
    }

    public void resetFightOnly()
    {
        statusLabel = "Idle";
        activeMoveTarget = null;
        lastMoveTick = -10;
        lastAttackTick = -10;
        lastSpecToggleTick = -10;
        lastDeathChargeTick = -DEATH_CHARGE_COOLDOWN_TICKS;
        lastThrallTick = -VardorvisPlugin.THRALL_RECAST_DEBOUNCE_TICKS;
        lastHoverTick = -10;
        killInitialized = false;
        deferredTendrilTick = -10;
        thrallDriftReadyTick = -1;
        specDriftReadyTick = -1;
        deathChargeDriftReadyTick = -1;
        startKillPrayerArmedTick = -1;
        eatNoticeReadyTick = -1;
        prayerPotNoticeReadyTick = -1;
        boostNoticeReadyTick = -1;
        reattackReadyTick = -1;
        nextMidFightCameraTick = -1;
        sporeClickedTick.clear();
        humanizedPrayerDebouncer.reset();
        humanizedInput.cancelPending(false);
    }

    public void onBossDefeated(int totalTicks)
    {
        onBossDefeated(totalTicks, null);
    }

    public void onLeftArena(long nowMillis)
    {
        if (lastLeftArenaMillis <= 0L && nowMillis > 0L)
        {
            lastLeftArenaMillis = nowMillis;
        }
    }

    public void onEnteredArena(long nowMillis)
    {
        if (lastLeftArenaMillis > 0L && nowMillis > lastLeftArenaMillis)
        {
            humanizer.recordRestRecovery(nowMillis - lastLeftArenaMillis);
            lastLeftArenaMillis = 0L;
        }
    }

    public void onBossDefeated(int totalTicks, VardorvisConfig config)
    {
        resetFightOnly();
        lastKillTick = totalTicks;
        statusLabel = "Loot Wait";
        HumanizationProfile profile = resolveProfile(config);
        humanizer.onKillCompleted();
        postKillLootWaitTicks = humanizer.rollPostKillLootWaitTicks(profile);
        currentLootIntervalTicks = humanizer.rollLootClickIntervalTicks(profile);
        postKillPrayerDisableTick = totalTicks + humanizer.rollPostKillPrayerDisableDelayTicks(profile);
        betweenKillIdleDuration = humanizer.rollBetweenKillIdlePauseTicks(profile);
        betweenKillIdleUntilTick = -1;
        betweenKillIdleStarted = false;
        nextIdleFidgetTick = -1;
        nextMidFightCameraTick = -1;
        idleDriftDoneThisPause = false;
        betweenKillRecoveryRecorded = false;
        betweenKillPrepOrder = humanizer.rollBetweenKillPrepOrder(profile);
        skipSparseVialThisKill = false;
        staggerStartAttack = humanizer.shouldStaggerStartAttackOneTick(profile);
        startKillPrayerArmedTick = -1;
        killsSinceCameraNudge++;
        humanizer.maybeRotateArenaSideForTrip(profile);
    }

    private static HumanizationProfile resolveProfile(VardorvisConfig config)
    {
        return config != null && config.humanizationProfile() != null
                ? config.humanizationProfile()
                : HumanizationProfile.BALANCED;
    }

    public boolean tryHumanizedPrayerToggle(
            Client client,
            ClientThread clientThread,
            VardorvisConfig config,
            Rs2PrayerEnum prayer,
            boolean desiredActive,
            boolean currentlyActive,
            int tick,
            boolean isHeadGazeSwitch,
            VardorvisVariant variant,
            BooleanSupplier activeGuard)
    {
        HumanizationProfile profile = resolveProfile(config);
        if (profile == HumanizationProfile.OFF || prayer == null)
        {
            return false;
        }
        if (!humanizedPrayerDebouncer.tryToggle(prayer, desiredActive, currentlyActive, tick))
        {
            return false;
        }
        int delayMs = isHeadGazeSwitch
                ? humanizer.sampleHeadGazeDelayMs(profile, variant)
                : humanizer.sampleCombatActionDelayMs(profile);
        humanizedInput.schedulePrayerToggle(
                client,
                clientThread,
                config,
                humanizer,
                prayer,
                desiredActive,
                delayMs,
                isHeadGazeSwitch,
                !isHeadGazeSwitch,
                activeGuard
        );
        return true;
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
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            Player local = client.getLocalPlayer();
            humanizer.ensurePersonalityForAccount(local != null ? local.getName() : null);
            humanizedInput.ensureCombatMouseSpeed(profile);
            BooleanSupplier strangleGuard = () -> client.getGameState() == GameState.LOGGED_IN
                    && HelperPrayerDebouncer.isPlayerAlive(client)
                    && !scriptPausedSupplier.getAsBoolean()
                    && plugin.isFullAutomationActive()
                    && plugin.isStrangleActive();
            humanizedInput.scheduleStrangleSequence(
                    client,
                    plugin.getClientThread(),
                    humanizer,
                    config,
                    plugin.getVariant(),
                    config.allowSafeMinorMistakes(),
                    client.getBoostedSkillLevel(Skill.HITPOINTS),
                    plugin.getBleedTicksRemaining(),
                    strangleGuard);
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

        HumanizationProfile profile = resolveProfile(config);
        boolean humanized = profile != HumanizationProfile.OFF;
        Player local = client.getLocalPlayer();
        if (humanized)
        {
            humanizer.ensurePersonalityForAccount(local != null ? local.getName() : null);
            humanizedInput.ensureCombatMouseSpeed(profile);
            if (!killInitialized)
            {
                humanizer.onKillStart(config);
                killInitialized = true;
            }
            humanizer.onFightTick(totalTicks, config);
        }
        else
        {
            humanizedInput.restoreMouseSpeed();
        }

        VardorvisHumanizer.FuzzyThresholds thresholds = humanizer.getOrRollThresholds(config);
        int eatThreshold = humanized ? thresholds.getEatHp() : config.eatHpThreshold();
        int comboThreshold = humanized ? thresholds.getComboEatHp() : config.comboEatHpThreshold();
        BooleanSupplier combatGuard = () -> client.getGameState() == GameState.LOGGED_IN
                && HelperPrayerDebouncer.isPlayerAlive(client)
                && !scriptPausedSupplier.getAsBoolean()
                && plugin.isFullAutomationActive();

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
                eatThreshold,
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
            if (humanized)
            {
                BooleanSupplier strangleGuard = () -> combatGuard.getAsBoolean() && plugin.isStrangleActive();
                humanizedInput.scheduleStrangleSequence(
                        client,
                        plugin.getClientThread(),
                        humanizer,
                        config,
                        plugin.getVariant(),
                        config.allowSafeMinorMistakes(),
                        currentHp,
                        plugin.getBleedTicksRemaining(),
                        strangleGuard);
            }
            else
            {
                popActiveStrangleSpores(client, clientInvoker, totalTicks);
            }
            if (currentHp <= eatThreshold)
            {
                tryEatFood(client, config, plugin, clientInvoker, invItems, currentHp,
                        eatThreshold, comboThreshold, false, totalTicks, combatGuard);
            }
            statusLabel = "Strangle QTE (" + plugin.getActiveSporeCount() + ")";
            return;
        }
        else if (!sporeClickedTick.isEmpty())
        {
            sporeClickedTick.clear();
        }

        boolean criticalActionThisTick = false;
        int routineActionsThisTick = 0;
        int maxRoutineActions = humanizer.getMaxRoutineActionsPerTick(profile);

        // 3. Eat hard food + Karambwan combo-eat
        if (tryEatFood(client, config, plugin, clientInvoker, invItems, currentHp,
                eatThreshold, comboThreshold, false, totalTicks, combatGuard))
        {
            criticalActionThisTick = true;
            reattackReadyTick = -1;
        }

        // 4. Hazard dodging (prioritized over attacking; never walk and attack on the same tick)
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

        if (humanized && needsDodge && !standingUnderBoss && totalTicks - deferredTendrilTick > 1)
        {
            boolean standingOnSpikeOrMovingAxe = spikeTiles.contains(playerTemplate)
                    || isPlayerOnMovingOrOlderAxe(plugin, playerTemplate);
            if (!standingOnSpikeOrMovingAxe && isPlayerOnFreshTendril(plugin, playerTemplate))
            {
                if (humanizer.shouldDeferFreshTendrilDodge(
                        profile,
                        config.allowSafeMinorMistakes(),
                        plugin.getVariant(),
                        currentHp,
                        plugin.getBleedTicksRemaining(),
                        plugin.isStrangleActive(),
                        false))
                {
                    deferredTendrilTick = totalTicks;
                    needsDodge = false;
                }
            }
        }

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
                        5,
                        humanized ? humanizer.getCurrentArenaSide() : null,
                        humanized ? humanizer.getArenaAnchorBias(profile) : 0,
                        humanized ? humanizer.getSafeTileScoreBand(profile) : 0,
                        humanized ? humanizer.getRandom() : null
                );
                boolean urgentHazard = standingUnderBoss || (playerTemplate != null && immediateDanger.contains(playerTemplate));
                WorldPoint chosen = pickAndWalkFirstClickableTile(
                        client, config, plugin, candidates, bossTiles, immediateDanger, walkable,
                        currentHp, totalTicks, urgentHazard, combatGuard);
                if (chosen != null)
                {
                    issuedMoveThisTick = true;
                    criticalActionThisTick = true;
                    reattackReadyTick = -1;
                    activeMoveTarget = chosen;
                    statusLabel = "Dodging";
                    if (humanized && nextMidFightCameraTick > totalTicks + 6
                            && humanizer.getRandom().nextDouble() < 0.35)
                    {
                        nextMidFightCameraTick = totalTicks + humanizer.sampleSkewedTicks(3, 3.0, 0.4, 10);
                    }
                }
            }
        }
        else
        {
            activeMoveTarget = null;
        }

        // 5. Critical low-prayer sip (in humanized mode; instant mode runs in VardorvisPlugin)
        boolean drankPrayerCritical = false;
        if (humanized && currentPrayer < 10 && !needsDodge && canDrinkPotion(totalTicks))
        {
            if (tryDrinkPrayerPotionHumanized(client, config, plugin, invItems,
                    thresholds.getPrayerDrinkThreshold(), totalTicks, combatGuard))
            {
                drankPrayerCritical = true;
                criticalActionThisTick = true;
            }
        }

        // 6. Routine actions (weighted shuffled order & throttled by per-tick human action budget)
        boolean canRunRoutine = !humanized || (!criticalActionThisTick && routineActionsThisTick < maxRoutineActions);
        for (VardorvisHumanizer.RoutineActionType actionType : humanizer.rollRoutineActionOrder(profile))
        {
            if (!canRunRoutine)
            {
                break;
            }
            boolean executed = false;
            switch (actionType)
            {
                case PRAYER_POT:
                    if (humanized && !drankPrayerCritical && canDrinkPotion(totalTicks))
                    {
                        executed = tryDrinkPrayerPotionHumanized(client, config, plugin, invItems,
                                thresholds.getPrayerDrinkThreshold(), totalTicks, combatGuard);
                    }
                    break;
                case COMBAT_STAMINA:
                    if (canDrinkPotion(totalTicks) && tryDrinkCombatOrStaminaOrDressing(
                            client, config, plugin, clientInvoker, invItems, currentHp, true, totalTicks,
                            eatThreshold,
                            humanized ? thresholds.getCombatReboostThreshold() : config.combatReboostThreshold(),
                            humanized ? thresholds.getStaminaThreshold() : config.staminaEnergyThreshold(),
                            combatGuard))
                    {
                        executed = true;
                    }
                    break;
                case THRALL:
                    if (humanized)
                    {
                        executed = tryCastThrallHumanized(client, config, plugin, totalTicks, combatGuard);
                    }
                    break;
                case DEATH_CHARGE:
                    executed = tryCastDeathCharge(
                            client, config, plugin, clientInvoker, boss, totalTicks,
                            humanized ? thresholds.getDeathChargeHp() : config.deathChargeHpThreshold(), combatGuard);
                    break;
                case SPEC:
                    executed = tryActivateSpecialAttack(client, config, plugin, clientInvoker, boss, totalTicks, combatGuard);
                    break;
                case RUN_ORB:
                    executed = ensureRunEnabled(client, config, plugin, clientInvoker, totalTicks, combatGuard);
                    break;
            }
            if (executed)
            {
                routineActionsThisTick++;
                canRunRoutine = !humanized || routineActionsThisTick < maxRoutineActions;
            }
        }

        // 7. Attack / Re-attack Vardorvis (never on same tick as a walk command)
        boolean attackedThisTick = false;
        if (!issuedMoveThisTick && VardorvisPlugin.ACTIVE_VARDORVIS_IDS.contains(boss.getId()))
        {
            boolean interactingBoss = local != null && local.getInteracting() == boss;
            if (!interactingBoss && totalTicks - lastAttackTick >= 2)
            {
                if (humanized && reattackReadyTick < 0)
                {
                    int recentDisruption = Math.max(lastMoveTick, lastFoodEatTick);
                    int anchor = (recentDisruption >= totalTicks - 3) ? recentDisruption : (totalTicks - 1);
                    reattackReadyTick = anchor + humanizer.sampleReattackGapTicks(profile);
                }
                if (!humanized || totalTicks >= reattackReadyTick)
                {
                    boolean safeApproach = playerTemplate != null && VardorvisArenaSolver.hasSafeMeleeApproach(
                            playerTemplate, bossSw, bossSize, weaponRange, immediateDanger, walkable);
                    if (safeApproach)
                    {
                        if (tryAttackVardorvis(client, config, plugin, boss, totalTicks, combatGuard))
                        {
                            attackedThisTick = true;
                            reattackReadyTick = -1;
                            statusLabel = "Fighting";
                        }
                    }
                    else
                    {
                        WorldPoint meleeStep = findSafeMeleeRangeStepTile(
                                playerTemplate, bossSw, bossSize, weaponRange,
                                spikeTiles, axeCurrentTiles, axeImminentTiles, axePathTiles, walkable,
                                plugin.getVariant() == VardorvisVariant.AWAKENED);
                        if (meleeStep != null && tryWalkToTemplateTile(
                                client, config, plugin, meleeStep, null, totalTicks, false, combatGuard))
                        {
                            issuedMoveThisTick = true;
                            activeMoveTarget = meleeStep;
                            reattackReadyTick = -1;
                            statusLabel = "Repositioning";
                        }
                        else
                        {
                            statusLabel = "Waiting Safe";
                        }
                    }
                }
                else
                {
                    statusLabel = "Fighting";
                }
            }
            else if (interactingBoss)
            {
                reattackReadyTick = -1;
                statusLabel = "Fighting";
            }
        }

        // 8. Drop empty vials only if inventory is full and no movement happened
        if (canRunRoutine
                && config.autoDropEmptyVials()
                && !needsDodge
                && !issuedMoveThisTick
                && countEmptySlots(invItems) == 0
                && totalTicks - lastVialDropTick >= 3)
        {
            if (tryDropEmptyVial(client, config, plugin, clientInvoker, invItems, totalTicks, combatGuard))
            {
                routineActionsThisTick++;
            }
        }

        // 9. Mid-fight camera rotations or anticipatory hovering on quiet safe fight ticks
        if (humanized
                && config.enableCameraAndHover()
                && !criticalActionThisTick
                && !issuedMoveThisTick
                && !attackedThisTick
                && routineActionsThisTick == 0)
        {
            if (nextMidFightCameraTick < 0)
            {
                nextMidFightCameraTick = totalTicks + humanizer.rollMidFightCameraIntervalTicks(profile);
            }
            boolean hasHeadThreat = !plugin.getHeadProjectiles().isEmpty() || !plugin.getHeadNpcs().isEmpty();
            boolean inHazardDanger = needsDodge
                    || standingUnderBoss
                    || plugin.isPlayerInHazardDanger()
                    || (playerTemplate != null
                    && (spikeTiles.contains(playerTemplate)
                    || axeCurrentTiles.contains(playerTemplate)
                    || axePathTiles.contains(playerTemplate)));
            boolean interactingBoss = local != null && local.getInteracting() == boss;
            if (!humanizedInput.hasPendingUrgentWork()
                    && humanizer.shouldTriggerMidFightCameraNudge(
                    profile,
                    config.enableCameraAndHover(),
                    plugin.getVariant(),
                    currentHp,
                    eatThreshold,
                    hasHeadThreat,
                    inHazardDanger,
                    plugin.isStrangleActive(),
                    interactingBoss,
                    totalTicks,
                    nextMidFightCameraTick))
            {
                dispatchMidFightCameraNudge(client, config, plugin, profile, combatGuard);
                lastHoverTick = totalTicks;
                nextMidFightCameraTick = totalTicks + humanizer.rollMidFightCameraIntervalTicks(profile);
            }
            else if (totalTicks - lastHoverTick >= 4 && humanizer.shouldAnticipatoryHover(profile))
            {
                scheduleAnticipatoryHover(client, config, plugin, boss, invItems, currentHp, eatThreshold, combatGuard);
                lastHoverTick = totalTicks;
            }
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

        HumanizationProfile profile = resolveProfile(config);
        boolean humanized = profile != HumanizationProfile.OFF;
        if (humanized)
        {
            humanizer.ensurePersonalityForAccount(local != null ? local.getName() : null);
            humanizedInput.ensureCombatMouseSpeed(profile);
        }
        else
        {
            humanizedInput.restoreMouseSpeed();
        }

        VardorvisHumanizer.FuzzyThresholds thresholds = humanizer.getOrRollThresholds(config);
        BooleanSupplier combatGuard = () -> client.getGameState() == GameState.LOGGED_IN
                && HelperPrayerDebouncer.isPlayerAlive(client)
                && !scriptPausedSupplier.getAsBoolean()
                && plugin.isFullAutomationActive();

        int tick = HelperPrayerDebouncer.resolveTick(client, totalTicks);

        // Variable post-kill wait for drops to appear
        int lootWaitTicks = humanized ? postKillLootWaitTicks : 2;
        if (totalTicks - lastKillTick < lootWaitTicks)
        {
            disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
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

        if (humanized && !skipSparseVialThisKill && emptySlots >= 8 && countEmptyVials(invItems) == 1)
        {
            skipSparseVialThisKill = humanizer.shouldSkipSparseVialDrop(profile, emptySlots, 1);
        }

        int totalFood = countTotalFood(invItems);
        int prayerDoses = countPrayerPotionDoses(invItems);
        int minFoodNeeded = humanized ? thresholds.getRestockMinFood() : config.minFoodForNextKill();
        int rawHealTarget = humanized ? thresholds.getBetweenKillHealHp() : config.betweenKillHealHp();
        int targetBetweenHp = maxHp > 0 ? Math.min(rawHealTarget, Math.max(20, maxHp - 5)) : rawHealTarget;
        int rawPrayTarget = humanized
                ? thresholds.getBetweenKillPrayerTarget()
                : Math.max(config.autoDrinkPrayerThreshold(), 35);
        int targetPrayer = maxPrayer > 0 ? Math.min(rawPrayTarget, maxPrayer - 1) : rawPrayTarget;
        int eatThresh = humanized ? thresholds.getEatHp() : config.eatHpThreshold();
        int reboostThresh = humanized ? thresholds.getCombatReboostThreshold() : config.combatReboostThreshold();
        int stamThresh = humanized ? thresholds.getStaminaThreshold() : config.staminaEnergyThreshold();

        // Always secure high-value / unique ("alwaysLoot") drops first regardless of prep order
        if (config.autoLootDrops())
        {
            GroundLootCandidate loot = findBestGroundLoot(client, config, plugin, itemManager, invItems, emptySlots, profile);
            if (loot != null && loot.isAlwaysLoot())
            {
                String lootStatus = handleBetweenKillLootCandidate(
                        client, config, plugin, clientInvoker, prayerDebouncer, invItems, emptySlots, loot,
                        tick, totalTicks, humanized, profile, combatGuard);
                if (lootStatus != null)
                {
                    statusLabel = lootStatus;
                    return;
                }
            }
        }

        VardorvisHumanizer.BetweenKillPrepOrder prepOrder = humanized
                ? betweenKillPrepOrder
                : VardorvisHumanizer.BetweenKillPrepOrder.LOOT_FIRST;

        String prepStatus = executeBetweenKillPrepByOrder(
                prepOrder,
                client, config, plugin, clientInvoker, prayerDebouncer, itemManager,
                invItems, emptySlots, totalFood, prayerDoses, minFoodNeeded,
                currentHp, targetBetweenHp, currentPrayer, targetPrayer,
                eatThresh, reboostThresh, stamThresh,
                tick, totalTicks, humanized, profile, combatGuard);
        if (prepStatus != null)
        {
            statusLabel = prepStatus;
            return;
        }

        ensureRunEnabled(client, config, plugin, clientInvoker, totalTicks, combatGuard);

        // Auto-start next kill when Vardorvis is available (with optional idle pause / micro-break)
        NPC boss = plugin.getVardorvisNpc();
        if (boss != null && !boss.isDead() && hasAttackOption(client, boss))
        {
            if (humanized && betweenKillIdleDuration > 0)
            {
                if (!betweenKillIdleStarted)
                {
                    betweenKillIdleStarted = true;
                    betweenKillIdleUntilTick = totalTicks + betweenKillIdleDuration;
                    nextIdleFidgetTick = totalTicks + humanizer.rollIdleFidgetIntervalTicks(profile);
                    idleDriftDoneThisPause = false;
                    disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
                    if (config.enableCameraAndHover())
                    {
                        if (humanizer.shouldTriggerBetweenKillCameraNudge(profile, killsSinceCameraNudge))
                        {
                            killsSinceCameraNudge = 0;
                            dispatchCameraNudge(client, config, plugin, profile, 120, 420, combatGuard);
                        }
                        else if (betweenKillIdleDuration >= 15 && humanizer.shouldGlanceHarmlessTabDuringPause(profile))
                        {
                            InterfaceTab home = humanizer.getPersonality() != null
                                    ? humanizer.getPersonality().getPreferredHomeTab()
                                    : InterfaceTab.INVENTORY;
                            humanizedInput.scheduleHarmlessTabGlance(
                                    client,
                                    plugin.getClientThread(),
                                    config,
                                    humanizer,
                                    humanizer.pickHarmlessGlanceTab(),
                                    home,
                                    humanizer.sampleLogNormalMs(220, 650, 1.0),
                                    combatGuard);
                        }
                        else if (humanizer.shouldDriftOffCanvasDuringWait(profile))
                        {
                            idleDriftDoneThisPause = true;
                            humanizedInput.scheduleOffCanvasDrift(
                                    humanizer.sampleLogNormalMs(180, 500, 1.0), combatGuard);
                        }
                    }
                }
                if (totalTicks < betweenKillIdleUntilTick)
                {
                    if (config.enableCameraAndHover() && !idleDriftDoneThisPause && totalTicks >= nextIdleFidgetTick)
                    {
                        nextIdleFidgetTick = totalTicks + humanizer.rollIdleFidgetIntervalTicks(profile);
                        double r = humanizer.getRandom().nextDouble();
                        if (r < 0.55)
                        {
                            humanizedInput.scheduleMouseFidget(
                                    client,
                                    plugin.getClientThread(),
                                    humanizer,
                                    profile,
                                    humanizer.sampleLogNormalMs(120, 420, 1.0),
                                    combatGuard);
                        }
                        else if (r < 0.75)
                        {
                            int zoom = client.getVarcIntValue(client.isResized()
                                    ? VarClientID.CAMERA_ZOOM_BIG
                                    : VarClientID.CAMERA_ZOOM_SMALL);
                            int dir = humanizer.sampleScrollZoomDirection(profile, zoom);
                            if (dir != 0)
                            {
                                humanizedInput.scheduleScrollZoom(
                                        client,
                                        plugin.getClientThread(),
                                        dir,
                                        humanizer.sampleLogNormalMs(140, 420, 1.0),
                                        combatGuard);
                            }
                        }
                        else if (r < 0.90 && humanizer.shouldGlanceHarmlessTabDuringPause(profile))
                        {
                            InterfaceTab home = humanizer.getPersonality() != null
                                    ? humanizer.getPersonality().getPreferredHomeTab()
                                    : InterfaceTab.INVENTORY;
                            humanizedInput.scheduleHarmlessTabGlance(
                                    client,
                                    plugin.getClientThread(),
                                    config,
                                    humanizer,
                                    humanizer.pickHarmlessGlanceTab(),
                                    home,
                                    humanizer.sampleLogNormalMs(180, 520, 1.0),
                                    combatGuard);
                        }
                        else
                        {
                            idleDriftDoneThisPause = true;
                            humanizedInput.scheduleOffCanvasDrift(
                                    humanizer.sampleLogNormalMs(180, 480, 1.0), combatGuard);
                        }
                    }
                    statusLabel = betweenKillIdleDuration >= 15 ? "Micro-Break" : "Idle Pause";
                    return;
                }
                if (!betweenKillRecoveryRecorded)
                {
                    betweenKillRecoveryRecorded = true;
                    humanizer.recordRestRecovery(betweenKillIdleDuration * 600L);
                }
            }
            else if (humanized && config.enableCameraAndHover()
                    && humanizer.shouldTriggerBetweenKillCameraNudge(profile, killsSinceCameraNudge))
            {
                killsSinceCameraNudge = 0;
                dispatchCameraNudge(client, config, plugin, profile, 80, 260, combatGuard);
            }

            if (totalTicks - lastAttackTick >= 3)
            {
                if (client.getBoostedSkillLevel(Skill.PRAYER) > 0
                        && client.getRealSkillLevel(Skill.PRAYER) >= Rs2PrayerEnum.PROTECT_MELEE.getLevel())
                {
                    boolean meleeActive = HelperPrayerDebouncer.isPrayerActive(
                            client, Prayer.PROTECT_FROM_MELEE, Rs2PrayerEnum.PROTECT_MELEE);
                    if (humanized)
                    {
                        if (!meleeActive
                                && VardorvisHumanizedInput.canSafelyUseQuickPrayersForMeleeStart(client)
                                && client.getVarbitValue(VarbitID.QUICKPRAYER_ACTIVE) == 0
                                && humanizer.shouldUseQuickPrayersOrb(profile))
                        {
                            if (totalTicks - lastQuickPrayerOrbTick >= 2)
                            {
                                int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
                                humanizedInput.scheduleQuickPrayerOrbToggle(
                                        client,
                                        plugin.getClientThread(),
                                        true,
                                        delayMs,
                                        combatGuard);
                                lastQuickPrayerOrbTick = totalTicks + tickOffsetForDelay(delayMs);
                            }
                        }
                        else
                        {
                            tryHumanizedPrayerToggle(
                                    client, plugin.getClientThread(), config, Rs2PrayerEnum.PROTECT_MELEE,
                                    true, meleeActive, tick, false, plugin.getVariant(), combatGuard);
                        }
                    }
                    else if (prayerDebouncer != null)
                    {
                        prayerDebouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, meleeActive, tick);
                    }
                }
                if (humanized && staggerStartAttack && startKillPrayerArmedTick < 0)
                {
                    startKillPrayerArmedTick = totalTicks;
                    statusLabel = "Starting Kill";
                    return;
                }
                if (tryAttackVardorvis(client, config, plugin, boss, totalTicks, combatGuard))
                {
                    statusLabel = "Starting Kill";
                    return;
                }
            }
            statusLabel = "Starting Kill";
            return;
        }

        disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
        statusLabel = "Waiting Respawn";
    }

    private String executeBetweenKillPrepByOrder(
            VardorvisHumanizer.BetweenKillPrepOrder order,
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            HelperPrayerDebouncer prayerDebouncer,
            ItemManager itemManager,
            Item[] invItems,
            int emptySlots,
            int totalFood,
            int prayerDoses,
            int minFoodNeeded,
            int currentHp,
            int targetBetweenHp,
            int currentPrayer,
            int targetPrayer,
            int eatThresh,
            int reboostThresh,
            int stamThresh,
            int tick,
            int totalTicks,
            boolean humanized,
            HumanizationProfile profile,
            BooleanSupplier combatGuard)
    {
        String[] sequence;
        switch (order)
        {
            case HEAL_BEFORE_LOOT:
                sequence = new String[]{"RESTOCK", "HEAL", "LOOT", "VIAL", "PRAYER", "PREPOT"};
                break;
            case PRAYER_BEFORE_HEAL:
                sequence = new String[]{"LOOT", "RESTOCK", "PRAYER", "HEAL", "VIAL", "PREPOT"};
                break;
            case PREPOT_EARLY:
                sequence = new String[]{"LOOT", "RESTOCK", "PREPOT", "PRAYER", "HEAL", "VIAL"};
                break;
            case LOOT_FIRST:
            default:
                sequence = new String[]{"LOOT", "VIAL", "RESTOCK", "HEAL", "PRAYER", "PREPOT"};
                break;
        }

        for (String step : sequence)
        {
            String result = null;
            if ("LOOT".equals(step))
            {
                if (config.autoLootDrops())
                {
                    GroundLootCandidate loot = findBestGroundLoot(
                            client, config, plugin, itemManager, invItems, emptySlots, profile);
                    if (loot != null)
                    {
                        result = handleBetweenKillLootCandidate(
                                client, config, plugin, clientInvoker, prayerDebouncer, invItems, emptySlots, loot,
                                tick, totalTicks, humanized, profile, combatGuard);
                    }
                }
            }
            else if ("VIAL".equals(step))
            {
                if (config.autoDropEmptyVials()
                        && totalTicks - lastVialDropTick >= 2
                        && !(humanized && skipSparseVialThisKill && emptySlots >= 8 && countEmptyVials(invItems) == 1))
                {
                    if (tryDropEmptyVial(client, config, plugin, clientInvoker, invItems, totalTicks, combatGuard))
                    {
                        disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
                        result = "Dropping Vial";
                    }
                }
            }
            else if ("RESTOCK".equals(step))
            {
                if (shouldRestockTeleportBetweenKills(
                        config.autoEmergencyTeleport(),
                        totalFood,
                        minFoodNeeded,
                        currentPrayer,
                        prayerDoses,
                        totalTicks,
                        lastEmergencyTeleportTick))
                {
                    disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
                    if (tryInvokeEmergencyTeleport(
                            client, config, plugin, clientInvoker, invItems, totalTicks, "Restock Teleport"))
                    {
                        result = statusLabel;
                    }
                }
            }
            else if ("HEAL".equals(step))
            {
                if (currentHp < targetBetweenHp && totalFood > 0)
                {
                    disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
                    tryEatAnyAvailableFood(client, config, plugin, clientInvoker, invItems, totalTicks, combatGuard);
                    result = "Healing";
                }
            }
            else if ("PRAYER".equals(step))
            {
                if (currentPrayer < targetPrayer)
                {
                    VardorvisPlugin.PrayerPotionSlot potSlot = selectPrayerPotionSlot(client, invItems, profile);
                    if (potSlot != null)
                    {
                        disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
                        if (canDrinkPotion(totalTicks))
                        {
                            int delayMs = humanized ? humanizer.sampleRoutineActionDelayMs(profile) : 0;
                            if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                                    potSlot.getSlot(), potSlot.getItemId(), "Drink", 2, delayMs, false, false, combatGuard))
                            {
                                recordPotionDrinkTick(totalTicks + tickOffsetForDelay(delayMs));
                            }
                        }
                        result = "Restoring Prayer";
                    }
                }
            }
            else if ("PREPOT".equals(step))
            {
                if (needsBetweenKillPrePot(client, config, invItems, currentHp, eatThresh, reboostThresh, stamThresh))
                {
                    disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
                    if (canDrinkPotion(totalTicks))
                    {
                        tryDrinkCombatOrStaminaOrDressing(
                                client, config, plugin, clientInvoker, invItems, currentHp, false, totalTicks,
                                eatThresh, reboostThresh, stamThresh, combatGuard);
                    }
                    result = "Pre-Potting";
                }
            }
            if (result != null)
            {
                return result;
            }
        }
        return null;
    }

    private String handleBetweenKillLootCandidate(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            HelperPrayerDebouncer prayerDebouncer,
            Item[] invItems,
            int emptySlots,
            GroundLootCandidate loot,
            int tick,
            int totalTicks,
            boolean humanized,
            HumanizationProfile profile,
            BooleanSupplier combatGuard)
    {
        disablePrayersIfIdle(client, config, plugin, prayerDebouncer, tick, totalTicks, combatGuard);
        int lootInterval = humanized ? currentLootIntervalTicks : 2;
        if (emptySlots == 0 && !loot.isStackableInInv())
        {
            if (config.autoDropEmptyVials()
                    && tryDropEmptyVial(client, config, plugin, clientInvoker, invItems, totalTicks, combatGuard))
            {
                return "Making Space";
            }
            if (loot.isAlwaysLoot()
                    && tryEatAnyAvailableFood(client, config, plugin, clientInvoker, invItems, totalTicks, combatGuard))
            {
                return "Making Space";
            }
            return null;
        }
        if (totalTicks - lastLootTick >= lootInterval
                && tryLootGroundItem(client, config, plugin, loot, totalTicks, combatGuard))
        {
            if (humanized)
            {
                currentLootIntervalTicks = humanizer.rollLootClickIntervalTicks(profile);
            }
            return "Looting";
        }
        if (totalTicks - lastLootTick < lootInterval)
        {
            return "Looting";
        }
        return null;
    }

    private void disablePrayersIfIdle(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperPrayerDebouncer prayerDebouncer,
            int tick,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        if (totalTicks - lastAttackTick < 4)
        {
            return;
        }
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            if (postKillPrayerDisableTick > 0 && totalTicks < postKillPrayerDisableTick)
            {
                return;
            }
            if (client.getVarbitValue(VarbitID.QUICKPRAYER_ACTIVE) == 1 && humanizer.shouldUseQuickPrayersOrb(profile))
            {
                if (totalTicks - lastQuickPrayerOrbTick >= 2)
                {
                    int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
                    humanizedInput.scheduleQuickPrayerOrbToggle(
                            client,
                            plugin.getClientThread(),
                            false,
                            delayMs,
                            combatGuard);
                    lastQuickPrayerOrbTick = totalTicks + tickOffsetForDelay(delayMs);
                }
                return;
            }
            List<Rs2PrayerEnum> activePrayers = new ArrayList<>();
            for (Rs2PrayerEnum prayer : Rs2PrayerEnum.values())
            {
                if (HelperPrayerDebouncer.isPrayerActive(client, prayer))
                {
                    activePrayers.add(prayer);
                }
            }
            if (activePrayers.isEmpty())
            {
                return;
            }
            Collections.shuffle(activePrayers, humanizer.getRandom());
            int cumulativeDelay = humanizer.sampleRoutineActionDelayMs(profile);
            for (int i = 0; i < activePrayers.size(); i++)
            {
                Rs2PrayerEnum prayer = activePrayers.get(i);
                if (humanizedPrayerDebouncer.tryToggle(prayer, false, true, tick))
                {
                    humanizedInput.schedulePrayerToggle(
                            client,
                            plugin.getClientThread(),
                            config,
                            humanizer,
                            prayer,
                            false,
                            cumulativeDelay,
                            false,
                            i == activePrayers.size() - 1,
                            combatGuard);
                    cumulativeDelay += humanizer.sampleLogNormalMs(95, 200, 1.0);
                }
            }
            return;
        }
        if (prayerDebouncer != null)
        {
            prayerDebouncer.disableActivePrayers(client, tick);
        }
    }

    private static int countEmptyVials(Item[] items)
    {
        if (items == null)
        {
            return 0;
        }
        int count = 0;
        for (Item item : items)
        {
            if (item != null && item.getQuantity() > 0 && item.getId() == ItemID.VIAL_EMPTY)
            {
                count += item.getQuantity();
            }
        }
        return count;
    }

    private boolean needsBetweenKillPrePot(
            Client client,
            VardorvisConfig config,
            Item[] invItems,
            int currentHp,
            int eatThreshold,
            int reboostThreshold,
            int staminaThreshold)
    {
        ItemSlot combatSlot = findBestCombatPotionSlot(invItems);
        if (combatSlot != null)
        {
            boolean isDivine = DIVINE_COMBAT_POTION_IDS.contains(combatSlot.getItemId());
            if (shouldDrinkCombatPotion(
                    config.autoDrinkCombatPotion(),
                    isDivine,
                    currentHp,
                    eatThreshold,
                    client.getBoostedSkillLevel(Skill.STRENGTH),
                    client.getRealSkillLevel(Skill.STRENGTH),
                    reboostThreshold,
                    client.getVarbitValue(VarbitID.DIVINESTRENGTH_POTION_TIME),
                    false))
            {
                return true;
            }
        }
        int runPct = client.getEnergy() / 100;
        boolean staminaActive = client.getVarbitValue(VarbitID.STAMINA_ACTIVE) != 0;
        return shouldDrinkStamina(config.autoDrinkStamina(), runPct, staminaThreshold, staminaActive)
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

    private boolean ensureRunEnabled(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        if (client.getVarpValue(VarPlayerID.OPTION_RUN) == 1
                || client.getEnergy() < 500
                || totalTicks - lastRunToggleTick < 3)
        {
            return false;
        }
        int runComponentId = resolveRunOrbComponentId(client);
        if (runComponentId <= 0)
        {
            return false;
        }
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
            humanizedInput.scheduleOrbClick(
                    client,
                    plugin.getClientThread(),
                    runComponentId,
                    1,
                    "Toggle Run",
                    "",
                    delayMs,
                    combatGuard);
            lastRunToggleTick = totalTicks + tickOffsetForDelay(delayMs);
            return true;
        }
        if (clientInvoker.invokeWidgetOp(client, runComponentId, 1, "Toggle Run", ""))
        {
            lastRunToggleTick = totalTicks;
            return true;
        }
        return false;
    }

    private boolean tryEatFood(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int currentHp,
            int eatThreshold,
            int comboThreshold,
            boolean urgentDodgeDelay,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        if (currentHp > eatThreshold)
        {
            eatNoticeReadyTick = -1;
            return false;
        }

        HumanizationProfile profile = resolveProfile(config);
        int preferredId = config.foodType() != null ? config.foodType().getItemId() : -1;
        ItemSlot hardFood = selectHardFoodSlot(client, invItems, preferredId, profile);
        boolean canEatHard = hardFood != null && totalTicks - lastFoodEatTick >= FOOD_EAT_COOLDOWN_TICKS;
        boolean shouldCombo = currentHp <= comboThreshold || hardFood == null;
        ItemSlot karambwan = shouldCombo && totalTicks - lastKarambwanEatTick >= KARAMBWAN_EAT_COOLDOWN_TICKS
                ? selectKarambwanSlot(client, invItems, profile)
                : null;

        if (profile != HumanizationProfile.OFF)
        {
            boolean urgentLowHp = urgentDodgeDelay || currentHp <= comboThreshold + 10 || shouldCombo;
            if (!urgentLowHp)
            {
                if (!canEatHard && karambwan == null)
                {
                    return false;
                }
                if (eatNoticeReadyTick < 0)
                {
                    eatNoticeReadyTick = totalTicks + Math.min(2, humanizer.sampleNoticeTicks(profile));
                }
                if (totalTicks < eatNoticeReadyTick)
                {
                    return false;
                }
            }
            if (canEatHard && karambwan != null)
            {
                int initialDelay = urgentDodgeDelay
                        ? humanizer.sampleDodgeDelayMs(profile, true)
                        : humanizer.sampleCombatActionDelayMs(profile);
                int comboGap = humanizer.sampleComboFollowupDelayMs(profile);
                humanizedInput.scheduleComboEat(
                        client,
                        plugin.getClientThread(),
                        config,
                        humanizer,
                        hardFood.getSlot(),
                        hardFood.getItemId(),
                        karambwan.getSlot(),
                        karambwan.getItemId(),
                        initialDelay,
                        comboGap,
                        combatGuard);
                lastFoodEatTick = totalTicks + tickOffsetForDelay(initialDelay);
                lastKarambwanEatTick = totalTicks + tickOffsetForDelay(initialDelay + comboGap);
                eatNoticeReadyTick = -1;
                humanizer.rerollEatThresholds(config);
                return true;
            }
            boolean ate = false;
            if (canEatHard)
            {
                int delayMs = urgentLowHp
                        ? (urgentDodgeDelay ? humanizer.sampleDodgeDelayMs(profile, true) : humanizer.sampleCombatActionDelayMs(profile))
                        : humanizer.sampleSafeRoutineEatDelayMs(profile);
                if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                        hardFood.getSlot(), hardFood.getItemId(), "Eat", 2, delayMs, urgentLowHp, false, combatGuard))
                {
                    lastFoodEatTick = totalTicks + tickOffsetForDelay(delayMs);
                    ate = true;
                }
            }
            if (karambwan != null)
            {
                int delayMs = urgentLowHp
                        ? (urgentDodgeDelay ? humanizer.sampleDodgeDelayMs(profile, true) : humanizer.sampleCombatActionDelayMs(profile))
                        : humanizer.sampleSafeRoutineEatDelayMs(profile);
                if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                        karambwan.getSlot(), karambwan.getItemId(), "Eat", 2, delayMs, urgentLowHp, false, combatGuard))
                {
                    lastKarambwanEatTick = totalTicks + tickOffsetForDelay(delayMs);
                    ate = true;
                }
            }
            if (ate)
            {
                eatNoticeReadyTick = -1;
                humanizer.rerollEatThresholds(config);
            }
            return ate;
        }

        boolean ateSomething = false;
        if (canEatHard)
        {
            if (invokeItemAction(client, clientInvoker, hardFood.getSlot(), hardFood.getItemId(), "Eat", 2))
            {
                lastFoodEatTick = totalTicks;
                ateSomething = true;
            }
        }
        if (karambwan != null
                && invokeItemAction(client, clientInvoker, karambwan.getSlot(), karambwan.getItemId(), "Eat", 2))
        {
            lastKarambwanEatTick = totalTicks;
            ateSomething = true;
        }
        return ateSomething;
    }

    private boolean tryEatAnyAvailableFood(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        HumanizationProfile profile = resolveProfile(config);
        int preferredId = config.foodType() != null ? config.foodType().getItemId() : -1;
        ItemSlot hardFood = selectHardFoodSlot(client, invItems, preferredId, profile);
        if (hardFood != null && totalTicks - lastFoodEatTick >= FOOD_EAT_COOLDOWN_TICKS)
        {
            int delayMs = profile != HumanizationProfile.OFF ? humanizer.sampleSafeRoutineEatDelayMs(profile) : 0;
            if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                    hardFood.getSlot(), hardFood.getItemId(), "Eat", 2, delayMs, false, false, combatGuard))
            {
                lastFoodEatTick = totalTicks + tickOffsetForDelay(delayMs);
                return true;
            }
        }
        ItemSlot karambwan = selectKarambwanSlot(client, invItems, profile);
        if (karambwan != null && totalTicks - lastKarambwanEatTick >= KARAMBWAN_EAT_COOLDOWN_TICKS)
        {
            int delayMs = profile != HumanizationProfile.OFF ? humanizer.sampleSafeRoutineEatDelayMs(profile) : 0;
            if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                    karambwan.getSlot(), karambwan.getItemId(), "Eat", 2, delayMs, false, false, combatGuard))
            {
                lastKarambwanEatTick = totalTicks + tickOffsetForDelay(delayMs);
                return true;
            }
        }
        return false;
    }

    private boolean tryDrinkPrayerPotionHumanized(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            Item[] invItems,
            int threshold,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        int currentPrayer = client.getBoostedSkillLevel(Skill.PRAYER);
        int maxPrayer = client.getRealSkillLevel(Skill.PRAYER);
        if (!VardorvisPlugin.shouldAttemptPrayerPotionDrink(
                true,
                plugin.isInActiveFight(),
                HelperPrayerDebouncer.isPlayerAlive(client),
                plugin.getVardorvisNpc() != null && plugin.getVardorvisNpc().isDead(),
                plugin.isStrangleActive(),
                client.isMenuOpen() || client.isWidgetSelected(),
                currentPrayer,
                maxPrayer,
                threshold,
                totalTicks,
                lastPrayerPotionTick))
        {
            prayerPotNoticeReadyTick = -1;
            return false;
        }
        HumanizationProfile profile = resolveProfile(config);
        VardorvisPlugin.PrayerPotionSlot potSlot = selectPrayerPotionSlot(client, invItems, profile);
        if (potSlot == null)
        {
            prayerPotNoticeReadyTick = -1;
            return false;
        }
        boolean urgent = currentPrayer < 10;
        if (!urgent)
        {
            if (prayerPotNoticeReadyTick < 0)
            {
                prayerPotNoticeReadyTick = totalTicks + humanizer.sampleNoticeTicks(profile);
            }
            if (totalTicks < prayerPotNoticeReadyTick)
            {
                return false;
            }
        }
        int delayMs = urgent
                ? humanizer.sampleDodgeDelayMs(profile, true)
                : humanizer.sampleRoutineActionDelayMs(profile);
        humanizedInput.scheduleInventoryAction(
                client,
                plugin.getClientThread(),
                config,
                humanizer,
                config.allowSafeMinorMistakes(),
                potSlot.getSlot(),
                potSlot.getItemId(),
                "Drink",
                2,
                delayMs,
                urgent,
                false,
                combatGuard);
        int offset = tickOffsetForDelay(delayMs);
        lastPrayerPotionTick = totalTicks + offset;
        recordPotionDrinkTick(totalTicks + offset);
        prayerPotNoticeReadyTick = -1;
        humanizer.rerollPrayerThreshold(config);
        return true;
    }

    private boolean tryCastThrallHumanized(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        if (plugin.getVardorvisNpc() == null)
        {
            return false;
        }
        boolean thrallActiveOrCooldown = client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_ACTIVE) == 1
                || client.getVarbitValue(VarbitID.ARCEUUS_RESURRECTION_COOLDOWN) >= 1;
        int spellbookVarbit = client.getVarbitValue(VarbitID.SPELLBOOK);
        ItemContainer inv = client.getItemContainer(InventoryID.INV);
        ItemContainer equip = client.getItemContainer(InventoryID.WORN);
        boolean hasBookOfTheDead = HelperRunePouchUtil.countItemInContainer(inv, ItemID.BOOK_OF_THE_DEAD) > 0
                || HelperRunePouchUtil.countItemInContainer(equip, ItemID.BOOK_OF_THE_DEAD) > 0;

        if (!VardorvisPlugin.shouldAttemptThrallCast(
                plugin.isInActiveFight(),
                plugin.getVardorvisNpc().isDead(),
                plugin.isStrangleActive(),
                thrallActiveOrCooldown,
                spellbookVarbit,
                hasBookOfTheDead,
                totalTicks,
                lastThrallTick))
        {
            return false;
        }

        ThrallType desiredType = config.thrallStyle() != null
                ? config.thrallStyle().getThrallType()
                : ThrallType.RANGED;
        Rs2Thrall targetThrall = VardorvisPlugin.resolveBestThrall(
                desiredType,
                client.getBoostedSkillLevel(Skill.MAGIC),
                client.getBoostedSkillLevel(Skill.PRAYER),
                plugin.thrallRuneChecker
        );
        if (targetThrall == null)
        {
            return false;
        }
        int componentId = VardorvisPlugin.thrallToComponentId(targetThrall);
        if (componentId == -1)
        {
            return false;
        }

        HumanizationProfile profile = resolveProfile(config);
        if (thrallDriftReadyTick < 0)
        {
            thrallDriftReadyTick = totalTicks + humanizer.rollThrallRecastDriftTicks(profile);
        }
        if (totalTicks < thrallDriftReadyTick)
        {
            return false;
        }

        int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
        humanizedInput.scheduleSpellCast(
                client,
                plugin.getClientThread(),
                config,
                humanizer,
                componentId,
                targetThrall.getName(),
                delayMs,
                combatGuard);
        lastThrallTick = totalTicks + tickOffsetForDelay(delayMs);
        thrallDriftReadyTick = -1;
        return true;
    }

    private boolean tryDrinkCombatOrStaminaOrDressing(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int currentHp,
            boolean inActiveFight,
            int totalTicks,
            int eatThreshold,
            int reboostThreshold,
            int staminaThreshold,
            BooleanSupplier combatGuard)
    {
        HumanizationProfile profile = resolveProfile(config);
        boolean humanized = profile != HumanizationProfile.OFF;

        ItemSlot candidateSlot = null;
        String candidateOption = "Drink";

        ItemSlot combatSlot = selectCombatPotionSlot(client, invItems, profile);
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
                    eatThreshold,
                    boostedStr,
                    realStr,
                    reboostThreshold,
                    divineTime,
                    inActiveFight))
            {
                candidateSlot = combatSlot;
            }
        }

        if (candidateSlot == null)
        {
            int runPct = client.getEnergy() / 100;
            boolean staminaActive = client.getVarbitValue(VarbitID.STAMINA_ACTIVE) != 0;
            if (shouldDrinkStamina(config.autoDrinkStamina(), runPct, staminaThreshold, staminaActive))
            {
                candidateSlot = selectStaminaPotionSlot(client, invItems, profile);
            }
        }

        if (candidateSlot == null && inActiveFight && plugin.getBleedTicksRemaining() >= 6)
        {
            ItemSlot dressing = findBestHaemostaticSlot(invItems);
            if (dressing != null)
            {
                candidateSlot = dressing;
                candidateOption = "Use";
            }
        }

        if (candidateSlot == null)
        {
            if (inActiveFight)
            {
                boostNoticeReadyTick = -1;
            }
            return false;
        }

        if (humanized && inActiveFight)
        {
            if (boostNoticeReadyTick < 0)
            {
                boostNoticeReadyTick = totalTicks + humanizer.sampleNoticeTicks(profile);
            }
            if (totalTicks < boostNoticeReadyTick)
            {
                return false;
            }
        }

        int delayMs = humanized ? humanizer.sampleRoutineActionDelayMs(profile) : 0;
        if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                candidateSlot.getSlot(), candidateSlot.getItemId(), candidateOption, 2,
                delayMs, false, false, combatGuard))
        {
            recordPotionDrinkTick(totalTicks + tickOffsetForDelay(delayMs));
            if (inActiveFight)
            {
                boostNoticeReadyTick = -1;
            }
            return true;
        }
        return false;
    }

    private boolean tryCastDeathCharge(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            NPC boss,
            int totalTicks,
            int deathChargeHpThreshold,
            BooleanSupplier combatGuard)
    {
        if (!config.autoCastDeathCharge() || boss == null)
        {
            return false;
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
                deathChargeHpThreshold,
                client.getVarbitValue(VarbitID.SPELLBOOK),
                activeOrCooldown,
                client.getBoostedSkillLevel(Skill.MAGIC),
                hasRunes,
                totalTicks,
                lastDeathChargeTick))
        {
            return false;
        }

        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            if (deathChargeDriftReadyTick < 0)
            {
                deathChargeDriftReadyTick = totalTicks + humanizer.rollDeathChargeDriftTicks(profile);
            }
            if (totalTicks < deathChargeDriftReadyTick)
            {
                return false;
            }
            int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
            humanizedInput.scheduleSpellCast(
                    client,
                    plugin.getClientThread(),
                    config,
                    humanizer,
                    InterfaceID.MagicSpellbook.DEATH_CHARGE,
                    "Death Charge",
                    delayMs,
                    combatGuard);
            lastDeathChargeTick = totalTicks + tickOffsetForDelay(delayMs);
            deathChargeDriftReadyTick = -1;
            return true;
        }

        if (clientInvoker.invokeSpellWidget(client, InterfaceID.MagicSpellbook.DEATH_CHARGE, "Death Charge"))
        {
            lastDeathChargeTick = totalTicks;
            return true;
        }
        return false;
    }

    private boolean tryActivateSpecialAttack(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            NPC boss,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        if (!config.autoSpecialAttack() || boss == null)
        {
            return false;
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
            return false;
        }

        int specOrbId = resolveSpecOrbComponentId(client);
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            if (specDriftReadyTick < 0)
            {
                specDriftReadyTick = totalTicks + humanizer.rollSpecActivationDriftTicks(profile);
            }
            if (totalTicks < specDriftReadyTick)
            {
                return false;
            }
            int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
            humanizedInput.scheduleOrbClick(
                    client,
                    plugin.getClientThread(),
                    specOrbId,
                    1,
                    "Use",
                    "<col=00ff00>Special Attack</col>",
                    delayMs,
                    combatGuard);
            lastSpecToggleTick = totalTicks + tickOffsetForDelay(delayMs);
            specDriftReadyTick = -1;
            return true;
        }
        if (clientInvoker.invokeWidgetOp(client, specOrbId, 1, "Use", "<col=00ff00>Special Attack</col>"))
        {
            lastSpecToggleTick = totalTicks;
            return true;
        }
        return false;
    }

    private WorldPoint pickAndWalkFirstClickableTile(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            List<WorldPoint> candidates,
            Set<WorldPoint> bossTiles,
            Set<WorldPoint> immediateDanger,
            Set<WorldPoint> walkable,
            int currentHp,
            int totalTicks,
            boolean urgent,
            BooleanSupplier combatGuard)
    {
        if (candidates == null || candidates.isEmpty())
        {
            return null;
        }
        HumanizationProfile profile = resolveProfile(config);
        for (WorldPoint tile : candidates)
        {
            WorldPoint misclickTile = null;
            if (!urgent && profile != HumanizationProfile.OFF
                    && humanizer.shouldMisclickWalkAdjacentTile(
                    profile, config.allowSafeMinorMistakes(), plugin.getVariant(),
                    currentHp, plugin.getBleedTicksRemaining(), urgent))
            {
                misclickTile = findAdjacentSafeMisclickTile(tile, bossTiles, immediateDanger, walkable, humanizer);
            }
            if (tryWalkToTemplateTile(client, config, plugin, tile, misclickTile, totalTicks, urgent, combatGuard))
            {
                return tile;
            }
        }
        return null;
    }

    private static WorldPoint findAdjacentSafeMisclickTile(
            WorldPoint targetTile,
            Set<WorldPoint> bossTiles,
            Set<WorldPoint> immediateDanger,
            Set<WorldPoint> walkable,
            VardorvisHumanizer humanizer)
    {
        if (targetTile == null || walkable == null || walkable.isEmpty())
        {
            return null;
        }
        List<WorldPoint> options = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                if (dx == 0 && dy == 0)
                {
                    continue;
                }
                WorldPoint adj = new WorldPoint(targetTile.getX() + dx, targetTile.getY() + dy, targetTile.getPlane());
                if (walkable.contains(adj)
                        && (bossTiles == null || !bossTiles.contains(adj))
                        && (immediateDanger == null || !immediateDanger.contains(adj)))
                {
                    options.add(adj);
                }
            }
        }
        if (options.isEmpty())
        {
            return null;
        }
        return options.get(humanizer.getRandom().nextInt(options.size()));
    }

    private boolean tryWalkToTemplateTile(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            WorldPoint templateTile,
            WorldPoint misclickTile,
            int totalTicks,
            boolean urgent,
            BooleanSupplier combatGuard)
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

        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            int delayMs = urgent
                    ? humanizer.sampleDodgeDelayMs(profile, true)
                    : humanizer.sampleCombatActionDelayMs(profile);
            boolean doubleClick = urgent && humanizer.shouldDoubleClickDodge(profile);
            humanizedInput.scheduleWalkTile(
                    client, plugin.getClientThread(), plugin, templateTile, misclickTile, humanizer, profile,
                    delayMs, urgent, doubleClick, combatGuard);
            lastMoveTick = totalTicks;
            return true;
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

    private boolean tryAttackVardorvis(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            NPC boss,
            int totalTicks,
            BooleanSupplier combatGuard)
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

        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            if (!isNpcHullOnScreen(client, boss))
            {
                maybeNudgeCameraForOffscreenTarget(client, config, plugin, combatGuard, totalTicks);
                return false;
            }
            humanizedInput.scheduleNpcAttack(
                    client,
                    plugin.getClientThread(),
                    boss,
                    humanizer,
                    profile,
                    humanizer.sampleCombatActionDelayMs(profile),
                    humanizer.shouldDoubleClickAttack(profile),
                    combatGuard);
            lastAttackTick = totalTicks;
            return true;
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
            int emptySlots,
            HumanizationProfile profile)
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
                    if (isBetterLoot(candidate, best, humanizer, profile))
                    {
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    private static boolean isBetterLoot(
            GroundLootCandidate a,
            GroundLootCandidate b,
            VardorvisHumanizer humanizer,
            HumanizationProfile profile)
    {
        if (b == null)
        {
            return true;
        }
        if (a.isAlwaysLoot() != b.isAlwaysLoot())
        {
            return a.isAlwaysLoot();
        }
        long diff = Math.abs(a.getTotalValue() - b.getTotalValue());
        long maxVal = Math.max(a.getTotalValue(), b.getTotalValue());
        if (!a.isAlwaysLoot()
                && maxVal > 0
                && diff <= Math.round(maxVal * 0.15)
                && humanizer != null
                && humanizer.shouldTieBreakLootCandidate(profile))
        {
            return true;
        }
        return a.getTotalValue() > b.getTotalValue();
    }

    private boolean tryLootGroundItem(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            GroundLootCandidate loot,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        LocalPoint lp = loot.getLocalPoint();
        WorldView wv = client.getTopLevelWorldView();
        if (lp == null || wv == null)
        {
            return false;
        }
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            if (!isLocalPointOnScreen(client, lp))
            {
                maybeNudgeCameraForOffscreenTarget(client, config, plugin, combatGuard, totalTicks);
                return false;
            }
            int delayMs = humanizer.sampleRoutineActionDelayMs(profile);
            humanizedInput.scheduleGroundLoot(
                    client,
                    plugin.getClientThread(),
                    lp,
                    loot.getTileItem().getId(),
                    loot.getName(),
                    humanizer,
                    profile,
                    delayMs,
                    combatGuard);
            lastLootTick = totalTicks + tickOffsetForDelay(delayMs);
            return true;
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
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            Item[] invItems,
            int totalTicks,
            BooleanSupplier combatGuard)
    {
        ItemSlot vialSlot = findEmptyVialSlot(invItems);
        if (vialSlot == null)
        {
            return false;
        }
        HumanizationProfile profile = resolveProfile(config);
        int delayMs = profile != HumanizationProfile.OFF ? humanizer.sampleRoutineActionDelayMs(profile) : 0;
        if (invokeInventoryActionWithDelay(client, config, plugin, clientInvoker,
                vialSlot.getSlot(), vialSlot.getItemId(), "Drop", 7, delayMs, false, false, combatGuard))
        {
            lastVialDropTick = totalTicks + tickOffsetForDelay(delayMs);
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
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            BooleanSupplier teleportGuard = () -> client.getGameState() == GameState.LOGGED_IN
                    && HelperPrayerDebouncer.isPlayerAlive(client)
                    && !scriptPausedSupplier.getAsBoolean();
            humanizedInput.scheduleInventoryAction(
                    client,
                    plugin.getClientThread(),
                    config,
                    humanizer,
                    false,
                    tpSlot.getSlot(),
                    tpSlot.getItemId(),
                    tpSlot.getAction(),
                    2,
                    humanizer.sampleEmergencyTeleportDelayMs(profile),
                    true,
                    true,
                    teleportGuard);
            plugin.disableFullAutomation(reason, false, true);
            lastEmergencyTeleportTick = totalTicks;
            return true;
        }
        if (invokeItemAction(client, clientInvoker, tpSlot.getSlot(), tpSlot.getItemId(), tpSlot.getAction(), 2))
        {
            plugin.disableFullAutomation(reason, false, false);
            lastEmergencyTeleportTick = totalTicks;
            return true;
        }
        return false;
    }

    private boolean invokeInventoryActionWithDelay(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HelperClientInvoker clientInvoker,
            int slot,
            int itemId,
            String option,
            int defaultIdentifier,
            int delayMs,
            boolean urgent,
            boolean isEscape,
            BooleanSupplier activeGuard)
    {
        HumanizationProfile profile = resolveProfile(config);
        if (profile != HumanizationProfile.OFF)
        {
            humanizedInput.scheduleInventoryAction(
                    client,
                    plugin.getClientThread(),
                    config,
                    humanizer,
                    config.allowSafeMinorMistakes(),
                    slot,
                    itemId,
                    option,
                    defaultIdentifier,
                    delayMs,
                    urgent,
                    isEscape,
                    activeGuard);
            return true;
        }
        return invokeItemAction(client, clientInvoker, slot, itemId, option, defaultIdentifier);
    }

    private static int tickOffsetForDelay(int delayMs)
    {
        return delayMs > 0 ? (delayMs / 600) : 0;
    }

    private void dispatchCameraNudge(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HumanizationProfile profile,
            int minDelayMs,
            int maxDelayMs,
            BooleanSupplier combatGuard)
    {
        int currentPitch = client != null ? client.getCameraPitch() : 320;
        if (currentPitch <= 0)
        {
            currentPitch = 320;
        }
        int delayMs = humanizer.sampleLogNormalMs(minDelayMs, maxDelayMs, 1.0);
        if (humanizer.shouldUseMiddleMouseCameraDrag(profile))
        {
            int dx = humanizer.sampleCameraDragDeltaX(profile);
            int dy = humanizer.sampleCameraDragDeltaY(profile, currentPitch);
            humanizedInput.scheduleCameraMiddleMouseDrag(
                    client, plugin.getClientThread(), humanizer, dx, dy, delayMs, combatGuard);
            if (currentPitch < VardorvisHumanizer.SAFE_PITCH_MIN || currentPitch > VardorvisHumanizer.SAFE_PITCH_MAX)
            {
                int pitchHold = humanizer.sampleCameraPitchHoldMs(profile, currentPitch);
                if (pitchHold != 0)
                {
                    humanizedInput.scheduleCameraArrowNudge(
                            0, pitchHold, delayMs + humanizer.sampleLogNormalMs(180, 380, 1.0), combatGuard);
                }
            }
        }
        else
        {
            humanizedInput.scheduleCameraArrowNudge(
                    humanizer.sampleCameraYawHoldMs(profile),
                    humanizer.sampleCameraPitchHoldMs(profile, currentPitch),
                    delayMs,
                    combatGuard);
        }
    }

    private void dispatchMidFightCameraNudge(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            HumanizationProfile profile,
            BooleanSupplier combatGuard)
    {
        int currentPitch = client != null ? client.getCameraPitch() : 320;
        if (currentPitch <= 0)
        {
            currentPitch = 320;
        }
        int delayMs = humanizer.sampleLogNormalMs(70, 210, 1.0);
        if (humanizer.shouldUseMiddleMouseCameraDrag(profile))
        {
            int dx = humanizer.sampleMidFightCameraDragDeltaX(profile);
            int dy = humanizer.sampleMidFightCameraDragDeltaY(profile, currentPitch);
            humanizedInput.scheduleCameraMiddleMouseDrag(
                    client, plugin.getClientThread(), humanizer, dx, dy, delayMs, true, true, combatGuard);
            if (currentPitch < VardorvisHumanizer.SAFE_PITCH_MIN || currentPitch > VardorvisHumanizer.SAFE_PITCH_MAX)
            {
                int pitchHold = humanizer.sampleMidFightCameraPitchHoldMs(profile, currentPitch);
                if (pitchHold != 0)
                {
                    humanizedInput.scheduleCameraArrowNudge(
                            0, pitchHold, delayMs + humanizer.sampleLogNormalMs(120, 260, 1.0), combatGuard);
                }
            }
        }
        else
        {
            humanizedInput.scheduleCameraArrowNudge(
                    humanizer.sampleMidFightCameraYawHoldMs(profile),
                    humanizer.sampleMidFightCameraPitchHoldMs(profile, currentPitch),
                    delayMs,
                    combatGuard);
        }
    }

    private void maybeNudgeCameraForOffscreenTarget(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            BooleanSupplier combatGuard,
            int totalTicks)
    {
        if (config == null || !config.enableCameraAndHover() || totalTicks - lastOffscreenCameraNudgeTick < 5)
        {
            return;
        }
        lastOffscreenCameraNudgeTick = totalTicks;
        dispatchCameraNudge(client, config, plugin, resolveProfile(config), 60, 220, combatGuard);
    }

    private static boolean isNpcHullOnScreen(Client client, NPC boss)
    {
        if (client == null || boss == null || boss.isDead())
        {
            return false;
        }
        Shape hull = boss.getConvexHull();
        if (hull == null)
        {
            return false;
        }
        Rectangle hb = hull.getBounds();
        if (hb == null || hb.width <= 0 || hb.height <= 0)
        {
            return false;
        }
        int vw = client.getViewportWidth();
        int vh = client.getViewportHeight();
        if (vw <= 0 || vh <= 0)
        {
            return true;
        }
        Rectangle vp = new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(), vw, vh);
        return vp.intersects(hb) && (hull.contains(hb.getCenterX(), hb.getCenterY())
                || vp.contains(hb.getCenterX(), hb.getCenterY()));
    }

    private boolean isLocalPointOnScreen(Client client, LocalPoint lp)
    {
        if (client == null || lp == null)
        {
            return false;
        }
        Point pt = canvasPointProjector.apply(client, lp);
        if (pt == null)
        {
            return false;
        }
        int vw = client.getViewportWidth();
        int vh = client.getViewportHeight();
        if (vw > 0 && vh > 0)
        {
            Rectangle vp = new Rectangle(client.getViewportXOffset(), client.getViewportYOffset(), vw, vh);
            return vp.contains(pt.getX(), pt.getY());
        }
        return pt.getX() > 0 && pt.getY() > 0;
    }

    private ItemSlot selectHardFoodSlot(Client client, Item[] invItems, int preferredId, HumanizationProfile profile)
    {
        if (profile == HumanizationProfile.OFF)
        {
            return findBestHardFoodSlot(invItems, preferredId);
        }
        Map<Integer, Point> centers = VardorvisHumanizedInput.snapshotInventorySlotCenters(client);
        return humanizer.selectFoodSlot(
                invItems, preferredId, HARD_FOOD_PRIORITY_IDS, centers, humanizedInput.getCursorPosition(), profile);
    }

    private ItemSlot selectKarambwanSlot(Client client, Item[] invItems, HumanizationProfile profile)
    {
        if (profile == HumanizationProfile.OFF)
        {
            return findKarambwanSlot(invItems);
        }
        Map<Integer, Point> centers = VardorvisHumanizedInput.snapshotInventorySlotCenters(client);
        return humanizer.selectFoodSlot(
                invItems, -1, KARAMBWAN_IDS, centers, humanizedInput.getCursorPosition(), profile);
    }

    private ItemSlot selectCombatPotionSlot(Client client, Item[] invItems, HumanizationProfile profile)
    {
        if (profile == HumanizationProfile.OFF)
        {
            return findBestCombatPotionSlot(invItems);
        }
        Map<Integer, Point> centers = VardorvisHumanizedInput.snapshotInventorySlotCenters(client);
        return humanizer.selectPotionSlot(
                invItems, COMBAT_POTION_PRIORITY_IDS, centers, humanizedInput.getCursorPosition(), profile);
    }

    private ItemSlot selectStaminaPotionSlot(Client client, Item[] invItems, HumanizationProfile profile)
    {
        if (profile == HumanizationProfile.OFF)
        {
            return findBestStaminaPotionSlot(invItems);
        }
        Map<Integer, Point> centers = VardorvisHumanizedInput.snapshotInventorySlotCenters(client);
        return humanizer.selectPotionSlot(
                invItems, STAMINA_POTION_PRIORITY_IDS, centers, humanizedInput.getCursorPosition(), profile);
    }

    private VardorvisPlugin.PrayerPotionSlot selectPrayerPotionSlot(
            Client client,
            Item[] invItems,
            HumanizationProfile profile)
    {
        if (profile == HumanizationProfile.OFF)
        {
            return VardorvisPlugin.findBestPrayerPotionSlot(invItems);
        }
        Map<Integer, Point> centers = VardorvisHumanizedInput.snapshotInventorySlotCenters(client);
        ItemSlot slot = humanizer.selectPotionSlot(
                invItems, VardorvisPlugin.PRAYER_RESTORE_POTION_PRIORITY_IDS, centers, humanizedInput.getCursorPosition(), profile);
        return slot != null ? new VardorvisPlugin.PrayerPotionSlot(slot.getSlot(), slot.getItemId()) : null;
    }

    private void scheduleAnticipatoryHover(
            Client client,
            VardorvisConfig config,
            VardorvisPlugin plugin,
            NPC boss,
            Item[] invItems,
            int currentHp,
            int eatThreshold,
            BooleanSupplier combatGuard)
    {
        HumanizationProfile profile = resolveProfile(config);
        int delay = humanizer.sampleLogNormalMs(90, 260, 1.0);
        int currentTab = client.getVarcIntValue(net.runelite.api.gameval.VarClientID.TOPLEVEL_PANEL);

        if (currentHp <= eatThreshold + 12 && currentTab == net.runelite.client.plugins.microbot.globval.enums.InterfaceTab.INVENTORY.getVarcIntIndex())
        {
            int preferredId = config.foodType() != null ? config.foodType().getItemId() : -1;
            ItemSlot food = selectHardFoodSlot(client, invItems, preferredId, profile);
            if (food != null)
            {
                humanizedInput.scheduleHover(client, plugin.getClientThread(), () -> {
                    Widget invContainer = client.getWidget(InterfaceID.Inventory.ITEMS);
                    if (invContainer == null || invContainer.isHidden())
                    {
                        return null;
                    }
                    Widget[] children = invContainer.getDynamicChildren();
                    if (children != null && food.getSlot() < children.length && children[food.getSlot()] != null)
                    {
                        return children[food.getSlot()].getBounds();
                    }
                    return null;
                }, humanizer, profile, delay, combatGuard);
                return;
            }
        }

        if (!plugin.getHeadNpcs().isEmpty()
                && currentTab == net.runelite.client.plugins.microbot.globval.enums.InterfaceTab.PRAYER.getVarcIntIndex())
        {
            humanizedInput.scheduleHover(client, plugin.getClientThread(), () -> {
                Widget w = client.getWidget(Rs2PrayerEnum.PROTECT_RANGE.getIndex());
                return (w != null && !w.isHidden()) ? w.getBounds() : null;
            }, humanizer, profile, delay, combatGuard);
            return;
        }

        if (boss != null && !boss.isDead())
        {
            humanizedInput.scheduleHover(client, plugin.getClientThread(), () ->
                    !boss.isDead() ? resolveNpcClickBounds(boss) : null, humanizer, profile, delay, combatGuard);
        }
    }

    private static boolean isPlayerOnFreshTendril(VardorvisPlugin plugin, WorldPoint playerTemplate)
    {
        if (plugin == null || playerTemplate == null)
        {
            return false;
        }
        for (VardorvisPlugin.TrackedAxe axe : plugin.getTrackedAxes().values())
        {
            if (axe != null && !axe.isMoving() && axe.getTicksAlive() <= 1)
            {
                VardorvisArenaSolver.AxeSnapshot snap = axe.toSnapshot();
                if (VardorvisArenaSolver.getFootprintTiles(snap.getSwTile(), snap.getSize()).contains(playerTemplate))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isPlayerOnMovingOrOlderAxe(VardorvisPlugin plugin, WorldPoint playerTemplate)
    {
        if (plugin == null || playerTemplate == null)
        {
            return false;
        }
        for (VardorvisPlugin.TrackedAxe axe : plugin.getTrackedAxes().values())
        {
            if (axe != null && (axe.isMoving() || axe.getTicksAlive() >= 2))
            {
                VardorvisArenaSolver.AxeSnapshot snap = axe.toSnapshot();
                if (VardorvisArenaSolver.getFootprintTiles(snap.getSwTile(), snap.getSize()).contains(playerTemplate)
                        || VardorvisArenaSolver.projectAxePathTiles(snap).contains(playerTemplate))
                {
                    return true;
                }
            }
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
