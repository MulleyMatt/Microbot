package net.runelite.client.plugins.microbot.fortiscolosseum;

import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameObject;
import net.runelite.api.GraphicsObject;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Skill;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.plugins.microbot.helpercommon.HelperClientInvoker;
import net.runelite.client.plugins.microbot.helpercommon.HelperHumanizationProfile;
import net.runelite.client.plugins.microbot.helpercommon.HelperMicroAssistDispatcher;
import net.runelite.client.plugins.microbot.helpercommon.HelperPrayerDebouncer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.sound.Rs2SoundAlert;
import net.runelite.client.util.Text;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Package-private encounter handler for Wave 12 (Sol Heredit) in Fortis Colosseum.
 * Queues asynchronous events and flushes them inside {@code onGameTick} so Triple Parry
 * and Grapple timings never drift off-by-one.
 */
@Slf4j
public final class FortisSolHereditHandler
{
    private static final int AOE_TELEGRAPH_DURATION_TICKS = 3;
    private static final int SOUND_ALERT_COOLDOWN_TICKS = 4;

    private static final Rs2PrayerEnum[] OVERHEAD_PRAYERS = {
            Rs2PrayerEnum.PROTECT_MELEE,
            Rs2PrayerEnum.PROTECT_MAGIC,
            Rs2PrayerEnum.PROTECT_RANGE,
            Rs2PrayerEnum.SMITE,
            Rs2PrayerEnum.REDEMPTION,
            Rs2PrayerEnum.RETRIBUTION
    };

    private enum GfxKind
    {
        LASER_CHARGE,
        LASER_FIRE,
        SAND_TELEGRAPH,
        AOE_DUST,
        VOLATILITY_EXPLOSION
    }

    private static final class QueuedSolAnim
    {
        final int animId;
        final int orientation;
        final boolean belowHalf;

        QueuedSolAnim(int animId, int orientation, boolean belowHalf)
        {
            this.animId = animId;
            this.orientation = orientation;
            this.belowHalf = belowHalf;
        }
    }

    private static final class TrackedGfx
    {
        final WorldPoint templateTile;
        final GfxKind kind;
        final int expiryTick;

        TrackedGfx(WorldPoint templateTile, GfxKind kind, int expiryTick)
        {
            this.templateTile = templateTile;
            this.kind = kind;
            this.expiryTick = expiryTick;
        }
    }

    @Value
    public static class SolStateSnapshot
    {
        public static final SolStateSnapshot EMPTY = new SolStateSnapshot(
                false, false, false, -1, null, 100, FortisSolHereditSolver.SolPhase.PHASE_1,
                FortisSolHereditSolver.SolRegularAttack.NONE, 0,
                FortisSolHereditSolver.SolRegularAttack.NONE, "Spear 1",
                FortisSolHereditSolver.TripleParryEval.INACTIVE,
                false, false,
                false, null, 0, false,
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                Collections.emptySet(),
                false, false, false, false,
                null,
                false, false, null,
                "Wave 12: Sol Heredit", "Prepare melee gear"
        );

        boolean wave12Active;
        boolean solPresent;
        boolean solDead;
        int solNpcIndex;
        WorldPoint solSwTemplate;
        int hpPercent;
        FortisSolHereditSolver.SolPhase phase;
        FortisSolHereditSolver.SolRegularAttack activeTelegraph;
        int telegraphTicksRemaining;
        FortisSolHereditSolver.SolRegularAttack previousRegular;
        String nextExpectedLabel;
        FortisSolHereditSolver.TripleParryEval tripleParry;
        boolean wantProtectMeleeNow;
        boolean wantOverheadsOff;
        boolean grappleActive;
        FortisSolHereditSolver.GrappleTarget grappleTarget;
        int grappleTicksRemaining;
        boolean grapplePerfectParryTick;
        Set<WorldPoint> aoeDangerTiles;
        Set<WorldPoint> laserChargeTiles;
        Set<WorldPoint> laserFireTiles;
        Set<WorldPoint> incomingSandTiles;
        Set<WorldPoint> volatilityBlastTiles;
        boolean playerInAoEDanger;
        boolean playerInLaserDanger;
        boolean playerInSandDanger;
        boolean playerInVolatilityDanger;
        FortisSolHereditSolver.HoverRecommendation safeTile;
        boolean quartetFremAlive;
        boolean healingTotemAlive;
        String weaponReminder;
        String hudHeadline;
        String hudAction;
    }

    private final Deque<QueuedSolAnim> pendingAnims = new ArrayDeque<>();
    private final Deque<String> pendingOverheads = new ArrayDeque<>();
    private final Deque<String> pendingChatMessages = new ArrayDeque<>();
    private final Set<WorldPoint> barricadeTiles = new LinkedHashSet<>();
    private final Map<String, TrackedGfx> trackedGfx = new HashMap<>();
    private final Map<WorldPoint, Integer> volatilityBlastExpiries = new HashMap<>();

    private FortisSolHereditSolver.SolPhase phase = FortisSolHereditSolver.SolPhase.PHASE_1;
    private FortisSolHereditSolver.SolRegularAttack previousRegular = FortisSolHereditSolver.SolRegularAttack.NONE;
    private FortisSolHereditSolver.SolRegularAttack activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
    private int telegraphStartTick = -1;
    private int telegraphOrientation = -1;
    private boolean afterSpecial = false;
    private boolean phaseTransitionPending = false;
    private boolean solDead = false;
    private int lastHpPercent = 100;

    private int tripleParryStartTick = -1;
    private boolean tripleParryDelayedThird = false;

    private volatile FortisSolHereditSolver.GrappleTarget grappleTarget = null;
    private volatile int grappleStartTick = -1;
    private volatile boolean grappleResolved = false;
    private volatile boolean grappleVarbitObservedNonZero = false;
    private volatile int grappleDispatchedStartTick = -1;
    private volatile int lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
    private volatile int lastGrappleAlertStartTick = -1;
    private volatile boolean wantProtectMeleeNowSnapshot = false;

    private volatile SolStateSnapshot snapshot = SolStateSnapshot.EMPTY;

    public SolStateSnapshot getSnapshot()
    {
        return snapshot;
    }

    boolean isGrappleActiveNow()
    {
        return !solDead && grappleTarget != null && !grappleResolved && grappleStartTick >= 0;
    }

    boolean isWantProtectMeleeNowSnapshot()
    {
        return wantProtectMeleeNowSnapshot;
    }

    void reset()
    {
        pendingAnims.clear();
        pendingOverheads.clear();
        pendingChatMessages.clear();
        barricadeTiles.clear();
        trackedGfx.clear();
        volatilityBlastExpiries.clear();
        phase = FortisSolHereditSolver.SolPhase.PHASE_1;
        previousRegular = FortisSolHereditSolver.SolRegularAttack.NONE;
        activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
        telegraphStartTick = -1;
        telegraphOrientation = -1;
        afterSpecial = false;
        phaseTransitionPending = false;
        solDead = false;
        lastHpPercent = 100;
        tripleParryStartTick = -1;
        tripleParryDelayedThird = false;
        grappleTarget = null;
        grappleStartTick = -1;
        grappleResolved = false;
        grappleVarbitObservedNonZero = false;
        grappleDispatchedStartTick = -1;
        lastSoundAlertTick = -SOUND_ALERT_COOLDOWN_TICKS;
        lastGrappleAlertStartTick = -1;
        wantProtectMeleeNowSnapshot = false;
        snapshot = SolStateSnapshot.EMPTY;
    }

    void onAnimationChanged(NPC npc)
    {
        if (npc == null || npc.getId() != FortisColosseumConstants.NPC_SOL_HEREDIT)
        {
            return;
        }
        int animId = npc.getAnimation();
        if (animId != FortisColosseumConstants.ANIM_SOL_SPEAR_TELEGRAPH
                && animId != FortisColosseumConstants.ANIM_SOL_SHIELD_TELEGRAPH
                && animId != FortisColosseumConstants.ANIM_SOL_TRIPLE_PARRY
                && animId != FortisColosseumConstants.ANIM_SOL_TRIPLE_PARRY_SHORTER
                && animId != FortisColosseumConstants.ANIM_SOL_GRAPPLE_TELEGRAPH
                && animId != FortisColosseumConstants.ANIM_SOL_DEATH)
        {
            return;
        }
        int ratio = npc.getHealthRatio();
        int scale = npc.getHealthScale();
        boolean belowHalf = (ratio >= 0 && scale > 0 && ratio * 2 < scale)
                || phase.isDelayedThirdParryHit();
        pendingAnims.add(new QueuedSolAnim(animId, npc.getOrientation(), belowHalf));
    }

    void onOverheadTextChanged(Actor actor, String text)
    {
        if (actor instanceof NPC && ((NPC) actor).getId() == FortisColosseumConstants.NPC_SOL_HEREDIT && text != null)
        {
            pendingOverheads.add(text);
        }
    }

    boolean onChatMessage(String rawMessage)
    {
        if (rawMessage == null || rawMessage.isEmpty())
        {
            return false;
        }
        String plain = Text.removeTags(rawMessage).trim();
        String lower = plain.toLowerCase(Locale.ROOT);
        if (FortisSolHereditSolver.isGrappleResolvedMessage(plain))
        {
            grappleResolved = true;
            grappleTarget = null;
            grappleStartTick = -1;
            grappleVarbitObservedNonZero = false;
            pendingChatMessages.add(plain);
            return true;
        }
        if (lower.startsWith("sol heredit:")
                || FortisSolHereditSolver.isEagerPrayerMessage(plain)
                || FortisSolHereditSolver.parseGrappleTarget(plain) != null)
        {
            pendingChatMessages.add(plain);
        }
        return false;
    }

    void onGraphicsObjectCreated(Client client, GraphicsObject gfx, int currentTick)
    {
        if (client == null || gfx == null)
        {
            return;
        }
        GfxKind kind = classifyGfx(gfx.getId());
        if (kind == null)
        {
            return;
        }
        WorldPoint tp = FortisWaveHandler.toTemplatePoint(client, gfx.getLocation());
        if (tp == null)
        {
            return;
        }
        int duration = kind == GfxKind.LASER_CHARGE ? 4
                : (kind == GfxKind.VOLATILITY_EXPLOSION ? 4 : 3);
        trackedGfx.put(kind.name() + ":" + tp.getX() + ":" + tp.getY(), new TrackedGfx(tp, kind, currentTick + duration));
    }

    void onGameObjectSpawned(Client client, GameObject obj)
    {
        if (obj != null && FortisColosseumConstants.SOL_BARRICADE_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint tp = FortisWaveHandler.toTemplatePoint(client, obj.getLocalLocation());
            if (tp != null)
            {
                barricadeTiles.add(tp);
            }
        }
    }

    void onGameObjectDespawned(Client client, GameObject obj)
    {
        if (obj != null && FortisColosseumConstants.SOL_BARRICADE_OBJECT_IDS.contains(obj.getId()))
        {
            WorldPoint tp = FortisWaveHandler.toTemplatePoint(client, obj.getLocalLocation());
            if (tp != null)
            {
                barricadeTiles.remove(tp);
            }
        }
    }

    void onNpcDespawned(NPC npc)
    {
        if (npc != null && npc.getId() == FortisColosseumConstants.NPC_SOL_HEREDIT)
        {
            activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
            telegraphStartTick = -1;
            tripleParryStartTick = -1;
            grappleTarget = null;
            grappleStartTick = -1;
        }
    }

    SolStateSnapshot onGameTick(
            Client client,
            int currentTick,
            FortisColosseumConfig config,
            FortisWaveHandler.WaveStateSnapshot waveSnap,
            int equippedWeaponId,
            String equippedWeaponName)
    {
        WorldView worldView = client != null ? client.getTopLevelWorldView() : null;
        if (client == null || worldView == null || client.getLocalPlayer() == null)
        {
            snapshot = SolStateSnapshot.EMPTY;
            return snapshot;
        }

        WorldPoint playerTemplate = FortisWaveHandler.toTemplatePoint(client, client.getLocalPlayer().getLocalLocation());
        NPC solNpc = null;
        boolean quartetFremAlive = false;
        boolean healingTotemAlive = false;

        if (worldView.npcs() != null)
        {
            for (NPC npc : worldView.npcs())
            {
                if (npc == null)
                {
                    continue;
                }
                int id = npc.getId();
                if (id == FortisColosseumConstants.NPC_SOL_HEREDIT)
                {
                    solNpc = npc;
                }
                else if (!npc.isDead() && FortisColosseumConstants.FREMENNIK_NPC_IDS.contains(id))
                {
                    quartetFremAlive = true;
                }
                else if (!npc.isDead() && id == FortisColosseumConstants.NPC_HEALING_TOTEM)
                {
                    healingTotemAlive = true;
                }
            }
        }

        boolean solPresent = solNpc != null;
        int solNpcIndex = solNpc != null ? solNpc.getIndex() : -1;
        WorldPoint solSw = resolveNpcSwTemplate(client, worldView, solNpc, FortisColosseumConstants.SOL_SIZE);
        int solOrientation = solNpc != null ? solNpc.getOrientation() : telegraphOrientation;

        if (solNpc != null)
        {
            if (solNpc.isDead())
            {
                markSolDead(solSw, currentTick, waveSnap.getModifiers());
            }
            else if (solNpc.getHealthRatio() >= 0 && solNpc.getHealthScale() > 0)
            {
                lastHpPercent = Math.max(0, Math.min(100, (100 * solNpc.getHealthRatio()) / solNpc.getHealthScale()));
                FortisSolHereditSolver.SolPhase newPhase =
                        FortisSolHereditSolver.phaseFromHealth(solNpc.getHealthRatio(), solNpc.getHealthScale(), phase);
                if (newPhase.getPhaseNumber() > phase.getPhaseNumber())
                {
                    phase = newPhase;
                    phaseTransitionPending = true;
                }
            }
        }

        flushOverheads(currentTick);
        flushChatMessages(currentTick);
        flushAnimations(currentTick, solSw, waveSnap.getModifiers());

        if (activeTelegraph != FortisSolHereditSolver.SolRegularAttack.NONE
                && (solDead || currentTick - telegraphStartTick >= AOE_TELEGRAPH_DURATION_TICKS))
        {
            activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
            telegraphStartTick = -1;
        }
        if (grappleTarget != null
                && (solDead || grappleResolved || currentTick - grappleStartTick >= FortisSolHereditSolver.GRAPPLE_WINDOW_TICKS))
        {
            grappleTarget = null;
            grappleStartTick = -1;
        }

        pruneExpiredEntries(currentTick);
        Set<WorldPoint> laserChargeTiles = new LinkedHashSet<>();
        Set<WorldPoint> laserFireTiles = new LinkedHashSet<>();
        Set<WorldPoint> incomingSandTiles = new LinkedHashSet<>();
        Set<WorldPoint> dustTiles = new LinkedHashSet<>();
        Set<WorldPoint> volatilityTiles = new LinkedHashSet<>(volatilityBlastExpiries.keySet());
        mergeTrackedAndLiveGfx(client, worldView, laserChargeTiles, laserFireTiles, incomingSandTiles, dustTiles, volatilityTiles);

        FortisSolHereditSolver.CardinalDirection facing =
                FortisSolHereditSolver.CardinalDirection.fromOrientationAndPlayer(
                        telegraphOrientation >= 0 ? telegraphOrientation : solOrientation,
                        solSw,
                        playerTemplate
                );

        Set<WorldPoint> aoeDangerTiles = new LinkedHashSet<>(dustTiles);
        if (activeTelegraph != FortisSolHereditSolver.SolRegularAttack.NONE && solSw != null)
        {
            aoeDangerTiles.addAll(FortisSolHereditSolver.computeAoEDangerTiles(
                    activeTelegraph, solSw, facing, barricadeTiles));
        }

        Set<WorldPoint> hardHazards = new LinkedHashSet<>();
        hardHazards.addAll(laserChargeTiles);
        hardHazards.addAll(laserFireTiles);
        hardHazards.addAll(incomingSandTiles);
        hardHazards.addAll(volatilityTiles);
        if (waveSnap.getMoltenSandTiles() != null)
        {
            hardHazards.addAll(waveSnap.getMoltenSandTiles());
        }
        if (waveSnap.getSolarflareDangerTiles() != null)
        {
            hardHazards.addAll(waveSnap.getSolarflareDangerTiles());
        }
        if (waveSnap.getBeeDangerTiles() != null)
        {
            hardHazards.addAll(waveSnap.getBeeDangerTiles());
        }

        boolean inAoE = playerTemplate != null && aoeDangerTiles.contains(playerTemplate);
        boolean inLaser = playerTemplate != null && (laserChargeTiles.contains(playerTemplate) || laserFireTiles.contains(playerTemplate));
        boolean inSand = playerTemplate != null && (incomingSandTiles.contains(playerTemplate)
                || (waveSnap.getMoltenSandTiles() != null && waveSnap.getMoltenSandTiles().contains(playerTemplate)));
        boolean inVolatility = playerTemplate != null && volatilityTiles.contains(playerTemplate);

        FortisSolHereditSolver.HoverRecommendation safeTile = (solPresent && !solDead && solSw != null)
                ? FortisSolHereditSolver.solveBestSafeTile(
                        playerTemplate,
                        solSw,
                        facing,
                        activeTelegraph,
                        previousRegular,
                        afterSpecial,
                        phaseTransitionPending,
                        aoeDangerTiles,
                        hardHazards,
                        barricadeTiles)
                : null;

        FortisSolHereditSolver.TripleParryEval tripleParry = solDead
                ? FortisSolHereditSolver.TripleParryEval.INACTIVE
                : FortisSolHereditSolver.evaluateTripleParry(currentTick, tripleParryStartTick, tripleParryDelayedThird);

        boolean wantProtectMeleeNow = tripleParry.isActive()
                && tripleParry.getStep() == FortisSolHereditSolver.TripleParryStep.PARRY_MELEE_NOW;
        boolean wantOverheadsOff = solPresent && !solDead && !wantProtectMeleeNow
                && (tripleParry.isActive() || !quartetFremAlive);

        boolean grappleActive = solPresent && !solDead && grappleTarget != null && !grappleResolved && grappleStartTick >= 0;
        if (grappleActive && client.getVarbitValue(FortisColosseumConstants.VARBIT_SOL_GRAPPLE_PENDING) != 0)
        {
            grappleVarbitObservedNonZero = true;
        }
        int grappleTicksRemaining = grappleActive
                ? Math.max(1, FortisSolHereditSolver.GRAPPLE_WINDOW_TICKS - (currentTick - grappleStartTick))
                : 0;
        boolean grapplePerfectParryTick = grappleActive && (currentTick - grappleStartTick) == 3;
        wantProtectMeleeNowSnapshot = wantProtectMeleeNow;

        int telegraphTicksRemaining = (activeTelegraph != FortisSolHereditSolver.SolRegularAttack.NONE && telegraphStartTick >= 0)
                ? Math.max(1, AOE_TELEGRAPH_DURATION_TICKS - (currentTick - telegraphStartTick))
                : 0;

        String nextExpectedLabel = FortisSolHereditSolver.describeExpectedNextRegular(
                previousRegular, afterSpecial, phaseTransitionPending);

        String weaponReminder = buildWeaponReminder(
                solPresent, solDead, quartetFremAlive, healingTotemAlive,
                equippedWeaponId, equippedWeaponName, waveSnap.getModifiers());

        String hudHeadline;
        String hudAction;
        if (!solPresent)
        {
            hudHeadline = "Sol Heredit Jumping Down";
            hudAction = "Equip Tentacle/Fang + Avernic, drop overheads";
        }
        else if (solDead)
        {
            hudHeadline = inVolatility ? "STEP OFF VOLATILITY!" : "Sol Defeated!";
            hudAction = inVolatility ? "Move out of explosion radius!" : "Watch Doom stacks until clear";
        }
        else if (inLaser)
        {
            hudHeadline = "LIGHT BEAM ON YOU!";
            hudAction = "MOVE OFF BEAM IMMEDIATELY";
        }
        else if (grappleActive)
        {
            hudHeadline = "GRAPPLE: " + grappleTarget.getDisplayName().toUpperCase(Locale.ROOT)
                    + " (" + grappleTicksRemaining + "t)";
            hudAction = grapplePerfectParryTick ? "PERFECT PARRY NOW!" : "Click " + grappleTarget.getDisplayName() + " slot";
        }
        else if (tripleParry.isActive())
        {
            hudHeadline = "TRIPLE PARRY " + tripleParry.getCurrentOrNextHitIndex() + "/3";
            hudAction = wantProtectMeleeNow
                    ? "PRAY MELEE NOW!"
                    : (tripleParry.getStep() == FortisSolHereditSolver.TripleParryStep.DROP_OFF_NOW
                            ? "DROP OVERHEAD NOW!"
                            : "Wait OFF (" + tripleParry.getTicksUntilNextHit() + "t)");
        }
        else if (healingTotemAlive)
        {
            hudHeadline = "HEALING TOTEM LIVE!";
            hudAction = "One-shot Totem (avoid sand)";
        }
        else if (quartetFremAlive)
        {
            hudHeadline = "Quartet Fremennik Active";
            hudAction = "Clear Frem ASAP (Shift-click dodge)";
        }
        else if (activeTelegraph != FortisSolHereditSolver.SolRegularAttack.NONE)
        {
            hudHeadline = activeTelegraph.getLabel() + " (" + telegraphTicksRemaining + "t)";
            hudAction = safeTile != null ? safeTile.getHudAdvice() : "Dodge AoE!";
        }
        else
        {
            hudHeadline = "Next: " + nextExpectedLabel;
            hudAction = safeTile != null ? safeTile.getHudAdvice() : "Attack Sol & keep overheads off";
        }

        snapshot = new SolStateSnapshot(
                true,
                solPresent,
                solDead,
                solNpcIndex,
                solSw,
                lastHpPercent,
                phase,
                activeTelegraph,
                telegraphTicksRemaining,
                previousRegular,
                nextExpectedLabel,
                tripleParry,
                wantProtectMeleeNow,
                wantOverheadsOff,
                grappleActive,
                grappleTarget,
                grappleTicksRemaining,
                grapplePerfectParryTick,
                Collections.unmodifiableSet(aoeDangerTiles),
                Collections.unmodifiableSet(laserChargeTiles),
                Collections.unmodifiableSet(laserFireTiles),
                Collections.unmodifiableSet(incomingSandTiles),
                Collections.unmodifiableSet(volatilityTiles),
                inAoE,
                inLaser,
                inSand,
                inVolatility,
                safeTile,
                quartetFremAlive,
                healingTotemAlive,
                weaponReminder,
                hudHeadline,
                hudAction
        );
        return snapshot;
    }

    /**
     * Dispatches Wave 12 humanized micro-assists (Triple Parry, keep overheads off,
     * offensive melee prayer, optional Grapple defend, urgent sound alerts) and returns
     * inventory slots to highlight when a ranged/magic weapon is still equipped.
     */
    Set<Integer> processAssists(
            Client client,
            ClientThread clientThread,
            FortisColosseumConfig config,
            FortisWaveHandler.WaveStateSnapshot waveSnap,
            HelperPrayerDebouncer prayerDebouncer,
            HelperPrayerDebouncer humanizedPrayerGate,
            HelperClientInvoker clientInvoker,
            FortisHumanizer fortisHumanizer,
            HelperMicroAssistDispatcher assistDispatcher,
            HelperHumanizationProfile profile,
            List<FortisFremennikGearSwitcher.InventoryItemSnapshot> inventory,
            int equippedWeaponId,
            String equippedWeaponName,
            int currentTick,
            BooleanSupplier activeGuard,
            BooleanSupplier grappleGuard)
    {
        SolStateSnapshot snap = this.snapshot;
        if (!HelperPrayerDebouncer.isPlayerAlive(client)
                || waveSnap.isIntermissionOpen()
                || waveSnap.isBlockingUiOpen()
                || !snap.isSolPresent())
        {
            return Collections.emptySet();
        }

        handleAlerts(client, config, snap, currentTick);

        if (snap.isSolDead())
        {
            return Collections.emptySet();
        }

        handleSolPrayers(client, clientThread, config, snap, prayerDebouncer, humanizedPrayerGate,
                fortisHumanizer, assistDispatcher, profile, equippedWeaponId, equippedWeaponName, currentTick, activeGuard);
        handleGrappleAssist(client, clientThread, config, snap, clientInvoker,
                fortisHumanizer, assistDispatcher, profile, currentTick, grappleGuard);

        if (snap.getWeaponReminder() == null || inventory == null || inventory.isEmpty())
        {
            return Collections.emptySet();
        }
        Set<Integer> highlightSlots = new HashSet<>();
        for (FortisFremennikGearSwitcher.InventoryItemSnapshot item : inventory)
        {
            if (item == null || item.isNoted())
            {
                continue;
            }
            int id = item.getItemId();
            if (id == ItemID.ABYSSAL_TENTACLE || id == ItemID.OSMUMTENS_FANG || isAvernicDefender(id))
            {
                highlightSlots.add(item.getSlot());
            }
        }
        return highlightSlots.isEmpty() ? Collections.emptySet() : highlightSlots;
    }

    private void handleSolPrayers(
            Client client,
            ClientThread clientThread,
            FortisColosseumConfig config,
            SolStateSnapshot snap,
            HelperPrayerDebouncer prayerDebouncer,
            HelperPrayerDebouncer humanizedPrayerGate,
            FortisHumanizer fortisHumanizer,
            HelperMicroAssistDispatcher assistDispatcher,
            HelperHumanizationProfile profile,
            int equippedWeaponId,
            String equippedWeaponName,
            int currentTick,
            BooleanSupplier activeGuard)
    {
        if (client.getBoostedSkillLevel(Skill.PRAYER) > 0)
        {
            if (config.autoSolTripleParry() && snap.isWantProtectMeleeNow())
            {
                if (client.getRealSkillLevel(Skill.PRAYER) >= Rs2PrayerEnum.PROTECT_MELEE.getLevel())
                {
                    boolean active = HelperPrayerDebouncer.isPrayerActive(client, Prayer.PROTECT_FROM_MELEE, Rs2PrayerEnum.PROTECT_MELEE);
                    if (!profile.isEnabled())
                    {
                        prayerDebouncer.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, active, currentTick);
                    }
                    else
                    {
                        assistDispatcher.cancelPendingOverheadIfDifferent(active ? null : Rs2PrayerEnum.PROTECT_MELEE);
                        if (!active && humanizedPrayerGate.tryToggle(Rs2PrayerEnum.PROTECT_MELEE, true, false, currentTick))
                        {
                            int delayMs = fortisHumanizer.sampleOverheadDelayMs(profile, 75);
                            BooleanSupplier parryActiveGuard = () -> activeGuard.getAsBoolean() && wantProtectMeleeNowSnapshot;
                            assistDispatcher.schedulePrayerToggle(
                                    client,
                                    clientThread,
                                    fortisHumanizer.getCore(),
                                    profile,
                                    true,
                                    Rs2PrayerEnum.PROTECT_MELEE,
                                    true,
                                    false,
                                    delayMs,
                                    parryActiveGuard
                            );
                        }
                    }
                }
            }
            else if (snap.isWantOverheadsOff()
                    && ((config.autoSolTripleParry() && snap.getTripleParry().isActive()) || config.autoSolKeepOverheadsOff()))
            {
                // Always cancel any stale pending overhead ON activation immediately (even if varbit is still false)
                assistDispatcher.cancelPendingOverheadIfDifferent(null);
                if (!profile.isEnabled())
                {
                    prayerDebouncer.disableActiveOverheadPrayers(client, currentTick);
                }
                else
                {
                    int maxDelay = snap.getTripleParry().isActive() ? 75 : 140;
                    for (Rs2PrayerEnum overhead : OVERHEAD_PRAYERS)
                    {
                        if (HelperPrayerDebouncer.isPrayerActive(client, overhead)
                                && humanizedPrayerGate.tryToggle(overhead, false, true, currentTick))
                        {
                            int delayMs = fortisHumanizer.sampleOverheadDelayMs(profile, maxDelay);
                            BooleanSupplier dropGuard = () -> activeGuard.getAsBoolean() && !wantProtectMeleeNowSnapshot;
                            assistDispatcher.schedulePrayerToggle(
                                    client,
                                    clientThread,
                                    fortisHumanizer.getCore(),
                                    profile,
                                    true,
                                    overhead,
                                    false,
                                    true,
                                    delayMs,
                                    dropGuard
                            );
                        }
                    }
                }
            }
        }

        if (config.autoOffensivePrayer() && client.getBoostedSkillLevel(Skill.PRAYER) > 0)
        {
            Rs2PrayerEnum offensive = FortisCombatAssistHelper.resolveBestOffensivePrayer(equippedWeaponId, equippedWeaponName);
            if (offensive != null && client.getRealSkillLevel(Skill.PRAYER) >= offensive.getLevel())
            {
                boolean active = HelperPrayerDebouncer.isPrayerActive(client, offensive);
                if (!profile.isEnabled())
                {
                    prayerDebouncer.tryToggle(offensive, true, active, currentTick);
                }
                else if (!active && humanizedPrayerGate.tryToggle(offensive, true, false, currentTick))
                {
                    int delayMs = fortisHumanizer.sampleOffensiveDelayMs(profile);
                    assistDispatcher.schedulePrayerToggle(
                            client,
                            clientThread,
                            fortisHumanizer.getCore(),
                            profile,
                            false,
                            offensive,
                            true,
                            false,
                            delayMs,
                            activeGuard
                    );
                }
            }
        }
    }

    private void handleGrappleAssist(
            Client client,
            ClientThread clientThread,
            FortisColosseumConfig config,
            SolStateSnapshot snap,
            HelperClientInvoker clientInvoker,
            FortisHumanizer fortisHumanizer,
            HelperMicroAssistDispatcher assistDispatcher,
            HelperHumanizationProfile profile,
            int currentTick,
            BooleanSupplier grappleGuard)
    {
        FortisColosseumConfig.SolGrappleAssistMode mode = config.solGrappleAssistMode();
        if (mode == null || mode == FortisColosseumConfig.SolGrappleAssistMode.VISUAL_ONLY)
        {
            return;
        }
        if (!snap.isGrappleActive() || snap.getGrappleTarget() == null || grappleStartTick < 0)
        {
            return;
        }
        int elapsed = currentTick - grappleStartTick;
        int targetElapsed = mode == FortisColosseumConfig.SolGrappleAssistMode.AUTO_PERFECT_PARRY ? 3 : 1;
        if (elapsed != targetElapsed || grappleDispatchedStartTick == grappleStartTick)
        {
            return;
        }

        FortisSolHereditSolver.GrappleTarget target = snap.getGrappleTarget();
        EquipmentInventorySlot slot = target.getSlot();
        ItemContainer worn = client.getItemContainer(InventoryID.WORN);
        Item[] items = worn != null ? worn.getItems() : null;
        if (items == null || slot.getSlotIdx() >= items.length
                || items[slot.getSlotIdx()] == null || items[slot.getSlotIdx()].getId() <= 0)
        {
            return;
        }

        int expectedItemId = items[slot.getSlotIdx()].getId();
        final int capturedStartTick = grappleStartTick;
        final int deadlineTick = capturedStartTick + FortisSolHereditSolver.GRAPPLE_WINDOW_TICKS - 1;
        final boolean checkVarbitCleared = grappleVarbitObservedNonZero;
        grappleDispatchedStartTick = capturedStartTick;
        if (!profile.isEnabled())
        {
            clientInvoker.invokeWidgetOp(client, target.getWidgetId(), 1, "Remove", target.getDisplayName());
        }
        else
        {
            int maxDelay = mode == FortisColosseumConfig.SolGrappleAssistMode.AUTO_PERFECT_PARRY ? 80 : 140;
            int delayMs = fortisHumanizer.sampleOverheadDelayMs(profile, maxDelay);
            BooleanSupplier recheck = () ->
            {
                int liveTick = client.getTickCount();
                if (liveTick > 0 && liveTick > deadlineTick)
                {
                    return false;
                }
                if (grappleResolved || solDead || grappleStartTick != capturedStartTick)
                {
                    return false;
                }
                if (checkVarbitCleared
                        && client.getVarbitValue(FortisColosseumConstants.VARBIT_SOL_GRAPPLE_PENDING) == 0)
                {
                    return false;
                }
                return true;
            };
            assistDispatcher.scheduleEquipmentSlotAction(
                    client,
                    clientThread,
                    fortisHumanizer.getCore(),
                    profile,
                    slot,
                    expectedItemId,
                    target.getWidgetId(),
                    "Remove",
                    delayMs,
                    grappleGuard,
                    recheck
            );
        }
    }

    private void handleAlerts(Client client, FortisColosseumConfig config, SolStateSnapshot snap, int currentTick)
    {
        if (!config.soundAlerts() || currentTick - lastSoundAlertTick < SOUND_ALERT_COOLDOWN_TICKS)
        {
            return;
        }
        boolean newGrapple = snap.isGrappleActive() && grappleStartTick >= 0 && lastGrappleAlertStartTick != grappleStartTick;
        boolean unprayedParry = snap.isWantProtectMeleeNow() && !client.isPrayerActive(Prayer.PROTECT_FROM_MELEE);
        if (newGrapple || snap.isPlayerInLaserDanger() || snap.isPlayerInVolatilityDanger()
                || snap.isPlayerInAoEDanger() || unprayedParry)
        {
            Rs2SoundAlert.triggerAlert(config.soundVolume());
            lastSoundAlertTick = currentTick;
            if (newGrapple)
            {
                lastGrappleAlertStartTick = grappleStartTick;
            }
        }
    }

    private void flushOverheads(int currentTick)
    {
        while (!pendingOverheads.isEmpty())
        {
            String text = pendingOverheads.poll();
            FortisSolHereditSolver.SolPhase parsedPhase = FortisSolHereditSolver.parsePhaseFromOverhead(text);
            if (parsedPhase != null && parsedPhase.getPhaseNumber() > phase.getPhaseNumber())
            {
                phase = parsedPhase;
                phaseTransitionPending = true;
            }
            FortisSolHereditSolver.GrappleTarget gTarget = FortisSolHereditSolver.parseGrappleTarget(text);
            if (gTarget != null)
            {
                startGrapple(gTarget, currentTick);
            }
        }
    }

    private void flushChatMessages(int currentTick)
    {
        while (!pendingChatMessages.isEmpty())
        {
            String msg = pendingChatMessages.poll();
            if (FortisSolHereditSolver.isGrappleResolvedMessage(msg))
            {
                grappleResolved = true;
                grappleTarget = null;
                grappleStartTick = -1;
                continue;
            }
            FortisSolHereditSolver.GrappleTarget gTarget = FortisSolHereditSolver.parseGrappleTarget(msg);
            if (gTarget != null)
            {
                startGrapple(gTarget, currentTick);
            }
        }
    }

    private void startGrapple(FortisSolHereditSolver.GrappleTarget target, int currentTick)
    {
        if (grappleTarget == target
                && !grappleResolved
                && grappleStartTick >= 0
                && currentTick - grappleStartTick < FortisSolHereditSolver.GRAPPLE_WINDOW_TICKS)
        {
            return;
        }
        grappleTarget = target;
        grappleStartTick = currentTick;
        grappleResolved = false;
        grappleVarbitObservedNonZero = false;
        afterSpecial = true;
        activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
        telegraphStartTick = -1;
    }

    static WorldPoint resolveNpcSwTemplate(Client client, WorldView worldView, NPC npc, int size)
    {
        return FortisWaveHandler.resolveNpcSwTemplate(client, worldView, npc, size);
    }

    private void flushAnimations(int currentTick, WorldPoint solSw, FortisModifierState modifiers)
    {
        Set<Integer> seenThisTick = new HashSet<>();
        while (!pendingAnims.isEmpty())
        {
            QueuedSolAnim qa = pendingAnims.poll();
            if (!seenThisTick.add(qa.animId))
            {
                continue;
            }
            if (qa.animId == FortisColosseumConstants.ANIM_SOL_SPEAR_TELEGRAPH)
            {
                FortisSolHereditSolver.SolRegularAttack next = FortisSolHereditSolver.resolveNextRegularAttack(
                        previousRegular, true, afterSpecial, phaseTransitionPending);
                activeTelegraph = next;
                previousRegular = next;
                telegraphStartTick = currentTick;
                telegraphOrientation = qa.orientation;
                afterSpecial = false;
                phaseTransitionPending = false;
            }
            else if (qa.animId == FortisColosseumConstants.ANIM_SOL_SHIELD_TELEGRAPH)
            {
                FortisSolHereditSolver.SolRegularAttack next = FortisSolHereditSolver.resolveNextRegularAttack(
                        previousRegular, false, afterSpecial, phaseTransitionPending);
                activeTelegraph = next;
                previousRegular = next;
                telegraphStartTick = currentTick;
                telegraphOrientation = qa.orientation;
                afterSpecial = false;
                phaseTransitionPending = false;
            }
            else if (qa.animId == FortisColosseumConstants.ANIM_SOL_TRIPLE_PARRY
                    || qa.animId == FortisColosseumConstants.ANIM_SOL_TRIPLE_PARRY_SHORTER)
            {
                if (tripleParryStartTick != currentTick)
                {
                    tripleParryStartTick = currentTick;
                    tripleParryDelayedThird = qa.belowHalf || phase.isDelayedThirdParryHit();
                    afterSpecial = true;
                    activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
                    telegraphStartTick = -1;
                }
            }
            else if (qa.animId == FortisColosseumConstants.ANIM_SOL_GRAPPLE_TELEGRAPH)
            {
                afterSpecial = true;
                activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
                telegraphStartTick = -1;
            }
            else if (qa.animId == FortisColosseumConstants.ANIM_SOL_DEATH)
            {
                markSolDead(solSw, currentTick, modifiers);
            }
        }
    }

    private void markSolDead(WorldPoint solSw, int currentTick, FortisModifierState modifiers)
    {
        if (solDead)
        {
            return;
        }
        solDead = true;
        activeTelegraph = FortisSolHereditSolver.SolRegularAttack.NONE;
        telegraphStartTick = -1;
        tripleParryStartTick = -1;
        grappleTarget = null;
        grappleStartTick = -1;
        if (modifiers != null && modifiers.getVolatility() > 0 && solSw != null)
        {
            for (WorldPoint tile : FortisColosseumArenaSolver.computeVolatilityDangerTiles(
                    solSw, FortisColosseumConstants.SOL_SIZE, modifiers.getVolatility()))
            {
                volatilityBlastExpiries.put(tile, currentTick + 4);
            }
        }
    }

    private void pruneExpiredEntries(int currentTick)
    {
        Iterator<Map.Entry<String, TrackedGfx>> gfxIt = trackedGfx.entrySet().iterator();
        while (gfxIt.hasNext())
        {
            if (gfxIt.next().getValue().expiryTick <= currentTick)
            {
                gfxIt.remove();
            }
        }
        Iterator<Map.Entry<WorldPoint, Integer>> volIt = volatilityBlastExpiries.entrySet().iterator();
        while (volIt.hasNext())
        {
            if (volIt.next().getValue() <= currentTick)
            {
                volIt.remove();
            }
        }
    }

    private void mergeTrackedAndLiveGfx(
            Client client,
            WorldView worldView,
            Set<WorldPoint> laserChargeTiles,
            Set<WorldPoint> laserFireTiles,
            Set<WorldPoint> incomingSandTiles,
            Set<WorldPoint> dustTiles,
            Set<WorldPoint> volatilityTiles)
    {
        for (TrackedGfx entry : trackedGfx.values())
        {
            addToKindSet(entry.kind, entry.templateTile, laserChargeTiles, laserFireTiles, incomingSandTiles, dustTiles, volatilityTiles);
        }
        if (worldView.getGraphicsObjects() == null)
        {
            return;
        }
        for (GraphicsObject gfx : worldView.getGraphicsObjects())
        {
            if (gfx == null || gfx.finished())
            {
                continue;
            }
            GfxKind kind = classifyGfx(gfx.getId());
            if (kind == null)
            {
                continue;
            }
            WorldPoint tp = FortisWaveHandler.toTemplatePoint(client, gfx.getLocation());
            if (tp != null)
            {
                addToKindSet(kind, tp, laserChargeTiles, laserFireTiles, incomingSandTiles, dustTiles, volatilityTiles);
            }
        }
    }

    private static void addToKindSet(
            GfxKind kind,
            WorldPoint tile,
            Set<WorldPoint> laserChargeTiles,
            Set<WorldPoint> laserFireTiles,
            Set<WorldPoint> incomingSandTiles,
            Set<WorldPoint> dustTiles,
            Set<WorldPoint> volatilityTiles)
    {
        switch (kind)
        {
            case LASER_CHARGE:
                laserChargeTiles.add(tile);
                break;
            case LASER_FIRE:
                laserFireTiles.add(tile);
                break;
            case SAND_TELEGRAPH:
                incomingSandTiles.add(tile);
                break;
            case AOE_DUST:
                dustTiles.add(tile);
                break;
            case VOLATILITY_EXPLOSION:
                volatilityTiles.add(tile);
                break;
            default:
                break;
        }
    }

    private static GfxKind classifyGfx(int gfxId)
    {
        if (gfxId == FortisColosseumConstants.SPOT_SOL_SAND_TELEGRAPH)
        {
            return GfxKind.SAND_TELEGRAPH;
        }
        if (gfxId == FortisColosseumConstants.SPOT_SOL_DEATH_EXPLOSION)
        {
            return GfxKind.VOLATILITY_EXPLOSION;
        }
        if (FortisColosseumConstants.SOL_LASER_CHARGE_SPOTANIM_IDS.contains(gfxId))
        {
            return GfxKind.LASER_CHARGE;
        }
        if (FortisColosseumConstants.SOL_LASER_FIRE_SPOTANIM_IDS.contains(gfxId))
        {
            return GfxKind.LASER_FIRE;
        }
        if (FortisColosseumConstants.SOL_AOE_DUST_SPOTANIM_IDS.contains(gfxId))
        {
            return GfxKind.AOE_DUST;
        }
        return null;
    }

    private static String buildWeaponReminder(
            boolean solPresent,
            boolean solDead,
            boolean quartetFremAlive,
            boolean healingTotemAlive,
            int equippedWeaponId,
            String equippedWeaponName,
            FortisModifierState modifiers)
    {
        if (!solPresent || solDead || quartetFremAlive || healingTotemAlive)
        {
            return null;
        }
        String lower = equippedWeaponName != null ? equippedWeaponName.toLowerCase(Locale.ROOT) : "";
        for (int id : FortisColosseumConstants.BOWFA_IDS)
        {
            if (equippedWeaponId == id)
            {
                return "Equip Abyssal tentacle (or Fang) + Avernic!";
            }
        }
        for (int id : FortisColosseumConstants.SANGUINESTI_STAFF_IDS)
        {
            if (equippedWeaponId == id)
            {
                return "Equip Abyssal tentacle (or Fang) + Avernic!";
            }
        }
        if (lower.contains("bow") || lower.contains("staff") || lower.contains("trident") || lower.contains("blowpipe"))
        {
            return "Equip Abyssal tentacle (or Fang) + Avernic!";
        }
        if (equippedWeaponId == ItemID.NOXIOUS_HALBERD && (modifiers == null || modifiers.getMyopia() == 0))
        {
            return "Tip: Tentacle + Avernic easier without Myopia";
        }
        return null;
    }

    private static boolean isAvernicDefender(int itemId)
    {
        for (int id : FortisColosseumConstants.AVERNIC_DEFENDER_IDS)
        {
            if (id == itemId)
            {
                return true;
            }
        }
        return false;
    }
}
