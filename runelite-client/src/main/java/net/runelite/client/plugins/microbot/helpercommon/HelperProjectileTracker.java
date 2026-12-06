package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Projectile;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Shared {@link IdentityHashMap}-backed projectile deduplicator for helper plugins.
 * Prevents repeated {@code onProjectileMoved} client-cycle callbacks from re-handling the same
 * in-flight {@link Projectile} instance while pruning expired projectiles cleanly.
 */
public final class HelperProjectileTracker
{
    private final Set<Projectile> handled = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * Marks {@code projectile} as handled if it is still airborne ({@code getRemainingCycles() > 0})
     * and has not already been seen. Expired projectiles ({@code getRemainingCycles() <= 0}) are
     * removed and return {@code false}.
     */
    public boolean markHandledIfNew(Projectile projectile)
    {
        if (projectile == null)
        {
            return false;
        }
        if (projectile.getRemainingCycles() <= 0)
        {
            handled.remove(projectile);
            return false;
        }
        return handled.add(projectile);
    }

    public boolean isHandled(Projectile projectile)
    {
        return projectile != null && handled.contains(projectile);
    }

    public boolean remove(Projectile projectile)
    {
        return projectile != null && handled.remove(projectile);
    }

    /**
     * Removes any null or expired projectiles ({@code getRemainingCycles() <= 0}).
     */
    public void pruneExpired()
    {
        if (!handled.isEmpty())
        {
            handled.removeIf(p -> p == null || p.getRemainingCycles() <= 0);
        }
    }

    public void clear()
    {
        handled.clear();
    }

    public int size()
    {
        return handled.size();
    }
}
