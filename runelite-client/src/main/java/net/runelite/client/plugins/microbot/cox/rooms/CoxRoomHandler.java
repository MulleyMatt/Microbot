package net.runelite.client.plugins.microbot.cox.rooms;

import net.runelite.api.Client;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.NpcChanged;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.client.plugins.microbot.cox.CoxConfig;
import net.runelite.client.plugins.microbot.cox.CoxRoom;
import net.runelite.client.plugins.microbot.cox.CoxRoomSnapshot;

import java.util.Set;

/**
 * Modular contract for Chambers of Xeric puzzle, combat, prep, and Great Olm handlers.
 */
public interface CoxRoomHandler
{
    Set<CoxRoom> getHandledRooms();

    void reset();

    default void onEnterRoom(Client client, CoxRoom room)
    {
    }

    default void onGameTick(Client client, CoxConfig config, int tick)
    {
    }

    default void onNpcSpawned(NpcSpawned event, Client client, int tick)
    {
    }

    default void onNpcChanged(NpcChanged event, Client client, int tick)
    {
    }

    default void onNpcDespawned(NpcDespawned event, Client client, int tick)
    {
    }

    default void onGameObjectSpawned(GameObjectSpawned event, Client client, int tick)
    {
    }

    default void onGameObjectDespawned(GameObjectDespawned event, Client client, int tick)
    {
    }

    default void onGroundObjectSpawned(GroundObjectSpawned event, Client client, int tick)
    {
    }

    default void onGroundObjectDespawned(GroundObjectDespawned event, Client client, int tick)
    {
    }

    default void onGraphicsObjectCreated(GraphicsObjectCreated event, Client client, int tick)
    {
    }

    default void onProjectileMoved(ProjectileMoved event, Client client, int tick)
    {
    }

    default void onAnimationChanged(AnimationChanged event, Client client, int tick)
    {
    }

    default void onChatMessage(ChatMessage event, Client client, int tick)
    {
    }

    CoxRoomSnapshot buildSnapshot(Client client, CoxConfig config, CoxRoom activeRoom, int tick);
}
