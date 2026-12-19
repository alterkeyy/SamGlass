package io.github.batterSamKeyboard;


import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.robolectric.shadows.ShadowLooper.getShadowMainLooper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReturnHookTest {
    @Test public void rapidReopenReturnsOnceWithoutWaitingForDelay() {
        int[] calls = {0};
        ReturnHook.PendingReturn pending = new ReturnHook.PendingReturn(() -> calls[0]++);
        pending.onReopen();
        pending.schedule(150);
        pending.schedule(150);
        assertEquals(0, calls[0]);
        pending.onReopen();
        assertEquals(1, calls[0]);
        getShadowMainLooper().idleFor(Duration.ofSeconds(1));
        assertEquals(1, calls[0]);
    }

    @Test public void normalHideReturnsUnlessCancelled() {
        int[] calls = {0};
        ReturnHook.PendingReturn pending = new ReturnHook.PendingReturn(() -> calls[0]++);
        pending.schedule(150);
        getShadowMainLooper().idleFor(Duration.ofMillis(150));
        assertEquals(1, calls[0]);
        pending.schedule(150);
        pending.cancel();
        pending.onReopen();
        getShadowMainLooper().idleFor(Duration.ofSeconds(1));
        assertEquals(1, calls[0]);
    }
}
