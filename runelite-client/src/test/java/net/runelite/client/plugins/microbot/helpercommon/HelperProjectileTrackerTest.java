package net.runelite.client.plugins.microbot.helpercommon;

import net.runelite.api.Projectile;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class HelperProjectileTrackerTest
{
    @Test
    public void testDeduplicatesInFlightAndPrunesExpiredProjectiles()
    {
        HelperProjectileTracker tracker = new HelperProjectileTracker();

        Projectile p1 = mock(Projectile.class);
        when(p1.getRemainingCycles()).thenReturn(30);

        Projectile p2 = mock(Projectile.class);
        when(p2.getRemainingCycles()).thenReturn(45);

        Projectile expired = mock(Projectile.class);
        when(expired.getRemainingCycles()).thenReturn(0);

        assertFalse(tracker.markHandledIfNew(null));
        assertFalse(tracker.markHandledIfNew(expired));
        assertEquals(0, tracker.size());

        assertTrue(tracker.markHandledIfNew(p1));
        assertFalse(tracker.markHandledIfNew(p1));
        assertTrue(tracker.isHandled(p1));
        assertTrue(tracker.markHandledIfNew(p2));
        assertEquals(2, tracker.size());

        // Once p1 lands, calling markHandledIfNew removes it and returns false
        when(p1.getRemainingCycles()).thenReturn(0);
        assertFalse(tracker.markHandledIfNew(p1));
        assertFalse(tracker.isHandled(p1));
        assertEquals(1, tracker.size());

        // pruneExpired cleans up remaining landed projectiles
        when(p2.getRemainingCycles()).thenReturn(-5);
        tracker.pruneExpired();
        assertEquals(0, tracker.size());

        assertTrue(tracker.markHandledIfNew(mockAliveProjectile()));
        assertEquals(1, tracker.size());
        tracker.clear();
        assertEquals(0, tracker.size());
    }

    private static Projectile mockAliveProjectile()
    {
        Projectile p = mock(Projectile.class);
        when(p.getRemainingCycles()).thenReturn(20);
        return p;
    }
}
