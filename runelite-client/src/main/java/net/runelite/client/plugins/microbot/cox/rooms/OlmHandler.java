package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.GraphicsObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Renderable;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.client.plugins.microbot.cox.CoxCombatStyle;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxConstants;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;
import net.runelite.client.plugins.microbot.helpercommon.HelperProjectileTracker;
import net.runelite.client.util.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Great Olm encounter handler:
 * - Reads Olm Head / Left Hand / Right Hand NPCs and {@link DynamicObject} animations
 * - Switches Protect from Magic/Missiles/Melee immediately for auto-attacks & Prayer Spheres
 * - Tracks East vs West spawn and rotates all 3:0 / 4:1 / Head-Turning markers automatically
 * - Detects Acid Pools, Crystal Bursts, Falling Crystals, Crystal Bombs, Lightning, Fire Walls,
 *   Burn With Me, Phase 4 Healing Pools, Left Hand Infinity Heal, and Phase 3 hand-cripple sync
 */
public final class OlmHandler implements CoxRoomHandler
{
    private static final int SPHERE_DURATION_TICKS = 7;
    private static final int HAND_CRIPPLE_RESET_TICKS = 50;

    private final HelperProjectileTracker projectileTracker;

    private NPC headNpc;
    private NPC leftHandNpc;
    private NPC rightHandNpc;
    private GameObject headObject;
    private GameObject leftHandObject;
    private GameObject rightHandObject;

    private OlmArenaSolver.OlmSide olmSide = OlmArenaSolver.OlmSide.EAST;
    private OlmArenaSolver.HeadFacing headFacing = OlmArenaSolver.HeadFacing.MIDDLE;
    private boolean headPhase = false;
    private boolean penultimatePhase = false;
    private String currentPower = "Unknown";
    private int phaseNumber = 1;

    private Prayer lastAutoPrayer = Prayer.PROTECT_FROM_MAGIC;
    private Prayer activeSpherePrayer = null;
    private int sphereExpireTick = -1;

    private boolean leftHandHealing = false;
    private int handCrippleStartTick = -1;
    private int lastOlmAttackTick = -1;
    private int olmCycleIndex = 0;

    private int burnAlertUntilTick = -1;
    private int portalAlertUntilTick = -1;
    private CoxCombatStyle preferredHandStyle = null;

    private final Set<WorldPoint> acidPools = new HashSet<>();
    private final Set<WorldPoint> crystalSpikes = new HashSet<>();
    private final Set<WorldPoint> crystalBombCenters = new HashSet<>();
    private final Set<LocalPoint> fireWallLocals = new HashSet<>();

    public OlmHandler(HelperProjectileTracker projectileTracker)
    {
        this.projectileTracker = projectileTracker;
    }

    @Override
    public Set<CoxRoom> getHandledRooms()
    {
        return EnumSet.of(CoxRoom.OLM);
    }

    @Override
    public void reset()
    {
        headNpc = null;
        leftHandNpc = null;
        rightHandNpc = null;
        headObject = null;
        leftHandObject = null;
        rightHandObject = null;
        olmSide = OlmArenaSolver.OlmSide.EAST;
        headFacing = OlmArenaSolver.HeadFacing.MIDDLE;
        headPhase = false;
        penultimatePhase = false;
        currentPower = "Unknown";
        phaseNumber = 1;
        lastAutoPrayer = Prayer.PROTECT_FROM_MAGIC;
        activeSpherePrayer = null;
        sphereExpireTick = -1;
        leftHandHealing = false;
        handCrippleStartTick = -1;
        lastOlmAttackTick = -1;
        olmCycleIndex = 0;
        burnAlertUntilTick = -1;
        portalAlertUntilTick = -1;
        preferredHandStyle = null;
        acidPools.clear();
        crystalSpikes.clear();
        crystalBombCenters.clear();
        fireWallLocals.clear();
    }

    @Override
    public void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
        inspectNpc(event.getNpc(), client, tick);
    }

    @Override
    public void onNpcChanged(NpcChanged event, Client client, int tick)
    {
        inspectNpc(event.getNpc(), client, tick);
    }

    @Override
    public void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
        NPC npc = event.getNpc();
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_OLM_HEAD || id == CoxConstants.NPC_OLM_HEAD_SPAWNING)
        {
            headNpc = null;
        }
        else if (id == CoxConstants.NPC_OLM_LEFT_HAND
                || id == CoxConstants.NPC_OLM_LEFT_HAND_SPAWNING
                || id == CoxConstants.NPC_OLM_LEFT_HAND_DYING)
        {
            if (leftHandNpc == npc)
            {
                leftHandNpc = null;
            }
            if (id == CoxConstants.NPC_OLM_LEFT_HAND_DYING && handCrippleStartTick < 0 && rightHandNpc != null)
            {
                handCrippleStartTick = tick;
            }
        }
        else if (id == CoxConstants.NPC_OLM_RIGHT_HAND
                || id == CoxConstants.NPC_OLM_RIGHT_HAND_SPAWNING
                || id == CoxConstants.NPC_OLM_RIGHT_HAND_DYING)
        {
            if (rightHandNpc == npc)
            {
                rightHandNpc = null;
            }
            if (id == CoxConstants.NPC_OLM_RIGHT_HAND_DYING && handCrippleStartTick < 0 && leftHandNpc != null)
            {
                handCrippleStartTick = tick;
            }
        }
        else if (id == CoxConstants.NPC_OLM_FIREWALL && npc.getLocalLocation() != null)
        {
            fireWallLocals.remove(npc.getLocalLocation());
        }
    }

    private void inspectNpc(NPC npc, Client client, int tick)
    {
        if (npc == null)
        {
            return;
        }
        int id = npc.getId();
        if (id == CoxConstants.NPC_OLM_HEAD || id == CoxConstants.NPC_OLM_HEAD_SPAWNING)
        {
            headNpc = npc;
            updateOlmSideFromLocal(client, npc.getLocalLocation());
        }
        else if (id == CoxConstants.NPC_OLM_LEFT_HAND || id == CoxConstants.NPC_OLM_LEFT_HAND_SPAWNING)
        {
            leftHandNpc = npc;
        }
        else if (id == CoxConstants.NPC_OLM_RIGHT_HAND || id == CoxConstants.NPC_OLM_RIGHT_HAND_SPAWNING)
        {
            rightHandNpc = npc;
        }
        else if (id == CoxConstants.NPC_OLM_LEFT_HAND_DYING)
        {
            leftHandNpc = null;
            if (rightHandNpc != null && handCrippleStartTick < 0)
            {
                handCrippleStartTick = tick;
            }
        }
        else if (id == CoxConstants.NPC_OLM_RIGHT_HAND_DYING)
        {
            rightHandNpc = null;
            if (leftHandNpc != null && handCrippleStartTick < 0)
            {
                handCrippleStartTick = tick;
            }
        }
        else if (id == CoxConstants.NPC_OLM_FIREWALL && npc.getLocalLocation() != null)
        {
            fireWallLocals.add(npc.getLocalLocation());
        }
    }

    @Override
    public void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (id == CoxConstants.OBJ_OLM_HEAD || id == CoxConstants.OBJ_OLM_HEAD_SPAWNING)
        {
            headObject = obj;
            updateOlmSideFromLocal(client, obj.getLocalLocation());
        }
        else if (id == CoxConstants.OBJ_OLM_LEFT_HAND || id == CoxConstants.OBJ_OLM_LEFT_HAND_SPAWNING)
        {
            leftHandObject = obj;
        }
        else if (id == CoxConstants.OBJ_OLM_RIGHT_HAND || id == CoxConstants.OBJ_OLM_RIGHT_HAND_SPAWNING)
        {
            rightHandObject = obj;
        }
        else if (id == CoxConstants.OBJ_OLM_ACID_POOL)
        {
            WorldPoint tpl = toTemplate(client, obj.getLocalLocation());
            if (tpl != null)
            {
                acidPools.add(tpl);
            }
        }
        else if (id == CoxConstants.OBJ_OLM_CRYSTAL_SMALL || id == CoxConstants.OBJ_OLM_CRYSTAL_LARGE)
        {
            WorldPoint tpl = toTemplate(client, obj.getLocalLocation());
            if (tpl != null)
            {
                crystalSpikes.add(tpl);
            }
        }
        else if (id == CoxConstants.OBJ_OLM_CRYSTAL_BOMB)
        {
            WorldPoint tpl = toTemplate(client, obj.getLocalLocation());
            if (tpl != null)
            {
                crystalBombCenters.add(tpl);
            }
        }
    }

    @Override
    public void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
        GameObject obj = event.getGameObject();
        if (obj == null)
        {
            return;
        }
        int id = obj.getId();
        if (id == CoxConstants.OBJ_OLM_HEAD || id == CoxConstants.OBJ_OLM_HEAD_SPAWNING)
        {
            if (headObject == obj)
            {
                headObject = null;
            }
        }
        else if (id == CoxConstants.OBJ_OLM_ACID_POOL)
        {
            WorldPoint tpl = toTemplate(client, obj.getLocalLocation());
            if (tpl != null)
            {
                acidPools.remove(tpl);
            }
        }
        else if (id == CoxConstants.OBJ_OLM_CRYSTAL_SMALL || id == CoxConstants.OBJ_OLM_CRYSTAL_LARGE)
        {
            WorldPoint tpl = toTemplate(client, obj.getLocalLocation());
            if (tpl != null)
            {
                crystalSpikes.remove(tpl);
            }
        }
        else if (id == CoxConstants.OBJ_OLM_CRYSTAL_BOMB)
        {
            WorldPoint tpl = toTemplate(client, obj.getLocalLocation());
            if (tpl != null)
            {
                crystalBombCenters.remove(tpl);
            }
        }
    }

    @Override
    public void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
        GraphicsObject go = event.getGraphicsObject();
        if (go == null)
        {
            return;
        }
        int id = go.getId();
        if (id == CoxConstants.SPOT_OLM_BURN_PL)
        {
            burnAlertUntilTick = tick + 6;
        }
        else if (CoxConstants.OLM_PORTAL_SWAP_SPOTS.contains(id))
        {
            portalAlertUntilTick = tick + 6;
        }
    }

    @Override
    public void onProjectileMoved(ProjectileMoved event, Client client, int tick)
    {
        Projectile p = event.getProjectile();
        if (p == null || !projectileTracker.markHandledIfNew(p))
        {
            return;
        }
        int id = p.getId();
        int remainingTicks = Math.max(1, p.getRemainingCycles() / 30);

        if (id == CoxConstants.SPOT_OLM_SPHERE_MAGE)
        {
            activeSpherePrayer = Prayer.PROTECT_FROM_MAGIC;
            sphereExpireTick = tick + Math.max(SPHERE_DURATION_TICKS, remainingTicks + 1);
        }
        else if (id == CoxConstants.SPOT_OLM_SPHERE_RANGE)
        {
            activeSpherePrayer = Prayer.PROTECT_FROM_MISSILES;
            sphereExpireTick = tick + Math.max(SPHERE_DURATION_TICKS, remainingTicks + 1);
        }
        else if (id == CoxConstants.SPOT_OLM_SPHERE_MELEE)
        {
            activeSpherePrayer = Prayer.PROTECT_FROM_MELEE;
            sphereExpireTick = tick + Math.max(SPHERE_DURATION_TICKS, remainingTicks + 1);
        }
        else if (id == CoxConstants.SPOT_OLM_MAGE_AUTO)
        {
            lastAutoPrayer = Prayer.PROTECT_FROM_MAGIC;
            recordAttackTick(tick);
        }
        else if (id == CoxConstants.SPOT_OLM_RANGE_AUTO)
        {
            lastAutoPrayer = Prayer.PROTECT_FROM_MISSILES;
            recordAttackTick(tick);
        }
        else if (id == CoxConstants.SPOT_OLM_BURN)
        {
            burnAlertUntilTick = tick + 6;
        }
    }

    @Override
    public void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
        if (event.getActor() instanceof Player && event.getActor() == client.getLocalPlayer())
        {
            var target = event.getActor().getInteracting();
            if (target instanceof NPC)
            {
                int tid = ((NPC) target).getId();
                if (tid == CoxConstants.NPC_OLM_RIGHT_HAND)
                {
                    preferredHandStyle = CoxCombatStyle.MAGIC;
                }
                else if (tid == CoxConstants.NPC_OLM_LEFT_HAND)
                {
                    preferredHandStyle = CoxCombatStyle.MELEE;
                }
                else if (tid == CoxConstants.NPC_OLM_HEAD)
                {
                    preferredHandStyle = CoxCombatStyle.RANGED;
                }
            }
        }
    }

    @Override
    public void onChatMessage(ChatMessage event, Client client, int tick)
    {
        if (event.getMessage() == null)
        {
            return;
        }
        String clean = Text.removeTags(event.getMessage()).toLowerCase(Locale.ROOT);
        if (clean.contains("power of acid"))
        {
            currentPower = "Acid";
            resetPhaseState();
        }
        else if (clean.contains("power of flame"))
        {
            currentPower = "Flame";
            resetPhaseState();
        }
        else if (clean.contains("power of crystals"))
        {
            currentPower = "Crystals";
            resetPhaseState();
        }
        else if (clean.contains("burn with me"))
        {
            burnAlertUntilTick = tick + 6;
        }
        else if (clean.contains("sphere of magical power"))
        {
            activeSpherePrayer = Prayer.PROTECT_FROM_MAGIC;
            sphereExpireTick = tick + SPHERE_DURATION_TICKS;
        }
        else if (clean.contains("sphere of accuracy and dexterity"))
        {
            activeSpherePrayer = Prayer.PROTECT_FROM_MISSILES;
            sphereExpireTick = tick + SPHERE_DURATION_TICKS;
        }
        else if (clean.contains("sphere of aggression"))
        {
            activeSpherePrayer = Prayer.PROTECT_FROM_MELEE;
            sphereExpireTick = tick + SPHERE_DURATION_TICKS;
        }
    }

    private void resetPhaseState()
    {
        phaseNumber++;
        handCrippleStartTick = -1;
        leftHandHealing = false;
        acidPools.clear();
        crystalSpikes.clear();
        crystalBombCenters.clear();
        fireWallLocals.clear();
    }

    private void recordAttackTick(int tick)
    {
        if (tick != lastOlmAttackTick)
        {
            lastOlmAttackTick = tick;
            olmCycleIndex = (olmCycleIndex + 1) % OlmArenaSolver.OlmCyclePhase.values().length;
        }
    }

    @Override
    public void onGameTick(Client client, CoxConfig config, int tick)
    {
        if (activeSpherePrayer != null && tick > sphereExpireTick)
        {
            activeSpherePrayer = null;
        }

        // Read DynamicObject animations for Head facing & Left Hand Infinity Heal
        int headAnim = readDynamicObjectAnim(headObject);
        if (headAnim > 0)
        {
            if (CoxConstants.OLM_HEAD_ENRAGED_ANIMS.contains(headAnim))
            {
                penultimatePhase = true;
            }
            if (CoxConstants.OLM_HEAD_FRONT_ANIMS.contains(headAnim))
            {
                headFacing = OlmArenaSolver.HeadFacing.MIDDLE;
            }
            else if (CoxConstants.OLM_HEAD_RIGHT_ANIMS.contains(headAnim))
            {
                headFacing = olmSide == OlmArenaSolver.OlmSide.EAST
                        ? OlmArenaSolver.HeadFacing.MELEE_SIDE
                        : OlmArenaSolver.HeadFacing.MAGE_SIDE;
            }
            else if (CoxConstants.OLM_HEAD_LEFT_ANIMS.contains(headAnim))
            {
                headFacing = olmSide == OlmArenaSolver.OlmSide.EAST
                        ? OlmArenaSolver.HeadFacing.MAGE_SIDE
                        : OlmArenaSolver.HeadFacing.MELEE_SIDE;
            }
            if (CoxConstants.OLM_HEAD_ATTACK_ANIMS.contains(headAnim))
            {
                recordAttackTick(tick);
            }
        }

        int leftAnim = readDynamicObjectAnim(leftHandObject);
        leftHandHealing = leftAnim > 0 && CoxConstants.OLM_LEFT_HAND_HEAL_ANIMS.contains(leftAnim);

        boolean mageAlive = isNpcAlive(rightHandNpc);
        boolean meleeAlive = isNpcAlive(leftHandNpc);
        if (mageAlive && meleeAlive)
        {
            handCrippleStartTick = -1;
        }
        headPhase = headNpc != null && !headNpc.isDead() && !mageAlive && !meleeAlive && penultimatePhase;
    }

    private static int readDynamicObjectAnim(GameObject obj)
    {
        if (obj == null)
        {
            return -1;
        }
        Renderable renderable = obj.getRenderable();
        if (renderable instanceof DynamicObject)
        {
            Animation anim = ((DynamicObject) renderable).getAnimation();
            if (anim != null)
            {
                return anim.getId();
            }
        }
        return -1;
    }

    private void updateOlmSideFromLocal(Client client, LocalPoint localPoint)
    {
        WorldPoint tpl = toTemplate(client, localPoint);
        if (tpl != null)
        {
            olmSide = OlmArenaSolver.detectSideFromHeadTemplateX(tpl.getX());
        }
    }

    private static WorldPoint toTemplate(Client client, LocalPoint lp)
    {
        if (client == null || lp == null)
        {
            return null;
        }
        return WorldPoint.fromLocalInstance(client, lp);
    }

    private static boolean isNpcAlive(NPC npc)
    {
        return npc != null && !npc.isDead();
    }

    @Override
    public CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick)
    {
        boolean mageAlive = isNpcAlive(rightHandNpc);
        boolean meleeAlive = isNpcAlive(leftHandNpc);
        boolean headAlive = isNpcAlive(headNpc);
        boolean combatActive = headAlive || mageAlive || meleeAlive;

        Player local = client.getLocalPlayer();
        WorldPoint playerTpl = local != null ? toTemplate(client, local.getLocalLocation()) : null;

        Set<WorldPoint> fallingCrystalCenters = new HashSet<>();
        Set<WorldPoint> lightningTiles = new HashSet<>();
        Set<WorldPoint> healPoolTiles = new HashSet<>();
        WorldView wv = client.getTopLevelWorldView();
        if (wv != null)
        {
            for (GraphicsObject go : wv.getGraphicsObjects())
            {
                if (go == null)
                {
                    continue;
                }
                int gid = go.getId();
                WorldPoint tpl = toTemplate(client, go.getLocation());
                if (tpl == null)
                {
                    continue;
                }
                if (gid == CoxConstants.SPOT_OLM_FALLING_CRYSTAL)
                {
                    fallingCrystalCenters.add(tpl);
                }
                else if (gid == CoxConstants.SPOT_OLM_LIGHTNING)
                {
                    lightningTiles.add(tpl);
                }
                else if (gid == CoxConstants.SPOT_OLM_HEAL_POOL)
                {
                    healPoolTiles.add(tpl);
                }
            }
        }

        Set<WorldPoint> fireWallTemplates = new HashSet<>();
        for (LocalPoint fw : fireWallLocals)
        {
            WorldPoint tpl = toTemplate(client, fw);
            if (tpl != null)
            {
                fireWallTemplates.add(tpl);
            }
        }

        OlmArenaSolver.OlmArenaState arenaState = OlmArenaSolver.OlmArenaState.builder()
                .side(olmSide)
                .headFacing(headFacing)
                .method(config.olmMethod())
                .headPhase(headPhase)
                .mageHandAlive(mageAlive)
                .meleeHandAlive(meleeAlive)
                .playerTile(playerTpl)
                .acidPools(acidPools)
                .crystalSpikes(crystalSpikes)
                .fallingCrystalCenters(fallingCrystalCenters)
                .crystalBombCenters(crystalBombCenters)
                .lightningTiles(lightningTiles)
                .fireWallTiles(fireWallTemplates)
                .healPoolTiles(healPoolTiles)
                .build();

        OlmArenaSolver.OlmArenaSolution solution = OlmArenaSolver.solve(arenaState);
        List<CoxRoomSnapshot.TileHighlight> tileHighlights = new ArrayList<>();

        if (config.showOlmHeadTurnTiles())
        {
            for (OlmArenaSolver.TileMarker m : solution.getHeadTurnMarkers())
            {
                addTemplateTile(client, tileHighlights, m.getTile(), new Color(180, 180, 255, 160),
                        m.getLabel(), CoxRoomSnapshot.TileKind.HEAD_TURN);
            }
        }
        if (config.showOlmCycleTiles())
        {
            for (OlmArenaSolver.TileMarker m : solution.getCycleMarkers())
            {
                addTemplateTile(client, tileHighlights, m.getTile(), new Color(0, 215, 255, 185),
                        m.getLabel(), CoxRoomSnapshot.TileKind.GUIDE);
            }
        }
        if (config.showOlmSafeDodgeTiles())
        {
            for (WorldPoint d : solution.getDangerTiles())
            {
                addTemplateTile(client, tileHighlights, d, new Color(255, 55, 55), "", CoxRoomSnapshot.TileKind.DANGER);
            }
            for (WorldPoint pool : healPoolTiles)
            {
                addTemplateTile(client, tileHighlights, pool, new Color(70, 160, 255),
                        "HEAL POOL", CoxRoomSnapshot.TileKind.HEAL_POOL);
            }
            if (solution.getPrimaryRecommendedTile() != null)
            {
                addTemplateTile(client, tileHighlights, solution.getPrimaryRecommendedTile(),
                        Color.GREEN, solution.getPrimaryLabel(), CoxRoomSnapshot.TileKind.SAFE);
            }
        }

        List<CoxRoomSnapshot.NpcHighlight> npcHighlights = new ArrayList<>();
        if (mageAlive)
        {
            npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(rightHandNpc, new Color(75, 175, 255),
                    "MAGE HAND", true, 0));
        }
        if (meleeAlive)
        {
            Color meleeColor = leftHandHealing ? Color.MAGENTA : new Color(255, 95, 95);
            String meleeLabel = leftHandHealing ? "HEALING - STOP!" : "MELEE HAND";
            npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(leftHandNpc, meleeColor, meleeLabel, true, 0));
        }
        if (headAlive && headPhase)
        {
            npcHighlights.add(new CoxRoomSnapshot.NpcHighlight(headNpc, Color.GREEN, "HEAD PHASE (RANGE)", true, 0));
        }

        CoxCombatStyle recommendedGear;
        if (headPhase)
        {
            recommendedGear = CoxCombatStyle.RANGED;
        }
        else if (mageAlive && !meleeAlive)
        {
            recommendedGear = CoxCombatStyle.MAGIC;
        }
        else if (meleeAlive && !mageAlive)
        {
            recommendedGear = CoxCombatStyle.MELEE;
        }
        else if (preferredHandStyle != null)
        {
            recommendedGear = preferredHandStyle;
        }
        else
        {
            recommendedGear = mageAlive ? CoxCombatStyle.MAGIC : CoxCombatStyle.MELEE;
        }

        Prayer requiredOverhead = combatActive
                ? OlmArenaSolver.resolveOverheadPrayer(activeSpherePrayer, lastAutoPrayer)
                : null;

        String urgentAlert = null;
        Color urgentColor = null;
        boolean triggerSound = false;
        if (activeSpherePrayer != null)
        {
            urgentAlert = "SPHERE: " + formatPrayer(activeSpherePrayer);
            urgentColor = activeSpherePrayer == Prayer.PROTECT_FROM_MAGIC ? new Color(180, 90, 255)
                    : (activeSpherePrayer == Prayer.PROTECT_FROM_MISSILES ? Color.GREEN : Color.RED);
            triggerSound = true;
        }
        else if (leftHandHealing)
        {
            urgentAlert = "STOP ATTACKING MELEE HAND!";
            urgentColor = Color.MAGENTA;
            triggerSound = true;
        }
        else if (solution.getActiveHealPoolTile() != null)
        {
            urgentAlert = "STAND ON BLUE HEAL POOL!";
            urgentColor = new Color(70, 175, 255);
            triggerSound = true;
        }
        else if (tick <= burnAlertUntilTick)
        {
            urgentAlert = "BURN WITH ME - SPREAD AWAY!";
            urgentColor = Color.ORANGE;
            triggerSound = true;
        }
        else if (tick <= portalAlertUntilTick)
        {
            urgentAlert = "TELEPORT PORTALS - STAND TOGETHER!";
            urgentColor = new Color(190, 110, 255);
            triggerSound = true;
        }
        else if (config.olmPhase3SyncAlert() && handCrippleStartTick >= 0)
        {
            int elapsed = tick - handCrippleStartTick;
            int remaining = Math.max(0, HAND_CRIPPLE_RESET_TICKS - elapsed);
            urgentAlert = "HAND CRIPPLED! FINISH 2ND HAND (" + remaining + "t)";
            urgentColor = Color.YELLOW;
            triggerSound = remaining <= 12;
        }

        OlmArenaSolver.OlmCyclePhase cyclePhase = OlmArenaSolver.OlmCyclePhase.values()[olmCycleIndex];
        List<String> hudLines = new ArrayList<>();
        hudLines.add("Spawn: " + olmSide.name() + " | Head: " + headFacing.name());
        hudLines.add("Power: " + currentPower + (penultimatePhase ? " (P3/Head)" : " (P" + phaseNumber + ")"));
        hudLines.add("Cycle: " + cyclePhase.getLabel());
        if (handCrippleStartTick >= 0)
        {
            int remaining = Math.max(0, HAND_CRIPPLE_RESET_TICKS - (tick - handCrippleStartTick));
            hudLines.add("Cripple Reset: ~" + remaining + "t");
        }

        return CoxRoomSnapshot.builder()
                .room(activeRoom)
                .phaseLabel(headPhase ? "Great Olm (Head Phase)" : "Great Olm (" + currentPower + ")")
                .instruction(solution.getMovementInstruction())
                .combatActive(combatActive)
                .requiredOverhead(requiredOverhead)
                .recommendedGearStyle(combatActive ? recommendedGear : null)
                .suppressThrall(leftHandHealing)
                .tileHighlights(tileHighlights)
                .npcHighlights(npcHighlights)
                .urgentAlertText(urgentAlert)
                .urgentAlertColor(urgentColor)
                .triggerSoundAlert(triggerSound)
                .hudLines(hudLines)
                .build();
    }

    private static void addTemplateTile(
            Client client,
            List<CoxRoomSnapshot.TileHighlight> out,
            WorldPoint templateWp,
            Color color,
            String label,
            CoxRoomSnapshot.TileKind kind)
    {
        if (client == null || templateWp == null)
        {
            return;
        }
        WorldView wv = client.getTopLevelWorldView();
        if (wv == null)
        {
            return;
        }
        Collection<WorldPoint> instancePoints = WorldPoint.toLocalInstance(wv, templateWp);
        if (instancePoints == null || instancePoints.isEmpty())
        {
            return;
        }
        for (WorldPoint wp : instancePoints)
        {
            LocalPoint lp = LocalPoint.fromWorld(wv, wp);
            if (lp != null)
            {
                out.add(new CoxRoomSnapshot.TileHighlight(lp, wp, color, label, kind));
            }
        }
    }

    private static String formatPrayer(Prayer prayer)
    {
        switch (prayer)
        {
            case PROTECT_FROM_MAGIC:
                return "MAGIC";
            case PROTECT_FROM_MISSILES:
                return "RANGED";
            case PROTECT_FROM_MELEE:
                return "MELEE";
            default:
                return prayer.name();
        }
    }
}
