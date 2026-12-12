package net.runelite.client.plugins.microbot.toa.rooms;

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
import net.runelite.client.plugins.microbot.toa.ToaConfig;
import net.runelite.client.plugins.microbot.toa.ToaRoom;
import net.runelite.client.plugins.microbot.toa.ToaRoomSnapshot;

import java.util.Set;

/**
 * Modular contract for Tombs of Amascut puzzle and boss room handlers.
 */
public interface ToaRoomHandler
{
    Set<ToaRoom> getHandledRooms();

    void reset();

    default void onEnterRoom(Client client, ToaRoom room)
    {
    }

    default void onGameTick(Client client, ToaConfig config, int tick)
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

    ToaRoomSnapshot buildSnapshot(Client client, ToaConfig config, ToaRoom activeRoom, int tick);
}
