package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class SettingsActivityTest {
    @Test
    public void materialScreenLaunchesAndPausePersistsAfterRecreation() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View screen = activity.findViewById(android.R.id.content);
            assertNotNull(findText(screen, "模块状态"));
            View pause = findText(screen, "暂停接管");
            assertTrue(pause instanceof MaterialButton);
            assertTrue(pause.performClick());
            controller.recreate();
            assertFalse(controller.get().getSharedPreferences(BridgeConfig.FILE, Context.MODE_PRIVATE)
                    .getBoolean(BridgeConfig.ENABLED, true));
        }
    }

    @Test
    @Config(qualifiers = "night")
    public void darkConfigurationInflatesMaterialControls() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            int night = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            assertEquals(Configuration.UI_MODE_NIGHT_YES, night);
            assertNotNull(findText(activity.findViewById(android.R.id.content), "目标输入法"));
            assertNotNull(findText(activity.findViewById(android.R.id.content), "听写试用"));
        }
    }

    private static View findText(View view, String label) {
        if (view instanceof TextView && label.contentEquals(((TextView) view).getText())) {
            return view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) {
                View found = findText(group.getChildAt(index), label);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
