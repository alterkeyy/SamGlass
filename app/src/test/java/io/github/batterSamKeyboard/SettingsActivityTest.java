package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.android.material.materialswitch.MaterialSwitch;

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
            com.google.android.material.bottomnavigation.BottomNavigationView navigation =
                    activity.findViewById(R.id.main_navigation);
            navigation.setSelectedItemId(R.id.page_voice);
            assertNotNull(findText(screen, "语音输入替换"));
            assertFalse(findText(screen, "记录按钮资源 ID").isShown());
            MaterialSwitch toggle = (MaterialSwitch) findText(screen, "替换三星语音输入");
            assertFalse(toggle.isChecked());
            toggle.performClick();
            android.content.SharedPreferences prefs = activity.getSharedPreferences(BridgeConfig.FILE, 0);
            assertTrue(prefs.getBoolean(BridgeConfig.ENABLED, false));
            assertEquals(BridgeConfig.PICKER, prefs.getString(BridgeConfig.TARGET, ""));
            assertEquals("", prefs.getString(BridgeConfig.SELECTOR, ""));
            assertFalse(prefs.getBoolean(BridgeConfig.PREVIEW_AUTO_START, false));
            toggle.performClick();
            controller.recreate();
            assertFalse(controller.get().getSharedPreferences(BridgeConfig.FILE, Context.MODE_PRIVATE)
                    .getBoolean(BridgeConfig.ENABLED, true));
        }
    }

    @Test public void seamlessReturnIsOptionalAndKeepsTheHiddenDelay() {
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences(BridgeConfig.FILE, 0);
        prefs.edit().putString(BridgeConfig.TARGET, ReturnSession.CHATTERFLY + "/.service.AndroidIME")
                .putBoolean(BridgeConfig.ENABLED, true).putInt(ReturnSession.DELAY, 100).apply();
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            com.google.android.material.bottomnavigation.BottomNavigationView nav =
                    activity.findViewById(R.id.main_navigation);
            nav.setSelectedItemId(R.id.page_voice);
            View root = activity.findViewById(android.R.id.content);
            MaterialSwitch keep = (MaterialSwitch) findText(root, "无缝切换");
            MaterialSwitch always = (MaterialSwitch) findText(root, "每次收起 Chatterfly 都切回三星");
            assertTrue(always.isChecked());
            always.performClick();
            assertFalse(prefs.getBoolean(ReturnSession.ALWAYS_CHATTERFLY, true));
            View delay = findText(root, "切回延迟  ·  100 毫秒");
            assertTrue(keep.isChecked());
            assertFalse(delay.isShown());
            keep.performClick();
            assertTrue(delay.isShown());
            assertFalse(prefs.getBoolean(ReturnSession.KEEP_OPEN, true));
            findText(root, "自动切回三星键盘").performClick();
            assertFalse(keep.isShown());
            assertFalse(prefs.getBoolean(ReturnSession.ENABLED, true));
            assertEquals(100, prefs.getInt(ReturnSession.DELAY, 0));
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-night", fontScale = 1.5f)
    public void keyboardSheetHandlesLargeTextCancelAndSelectionWithoutIme() {
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences(BridgeConfig.FILE, 0);
        String previous = ReturnSession.CHATTERFLY + "/.service.AndroidIME";
        prefs.edit().putString(BridgeConfig.TARGET, previous)
                .putBoolean(BridgeConfig.PREVIEW_AUTO_START, true).apply();
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            com.google.android.material.bottomnavigation.BottomNavigationView nav =
                    activity.findViewById(R.id.main_navigation);
            nav.setSelectedItemId(R.id.page_voice);
            View row = activity.findViewById(R.id.keyboard_choice);
            assertTrue(row instanceof PreferenceRow);
            assertTrue(row.performClick());
            android.app.Dialog sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertTrue(sheet instanceof KeyboardPicker);
            assertTrue(sheet.isShowing());
            sheet.cancel();
            assertEquals(previous, prefs.getString(BridgeConfig.TARGET, ""));
            org.robolectric.shadows.ShadowLooper.runUiThreadTasks();
            row.performClick();
            sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog();
            View options = sheet.findViewById(R.id.keyboard_options);
            assertNotNull(findText(options, "管理系统键盘"));
            View picker = findText(options, "每次询问");
            assertTrue(((View) picker.getParent().getParent()).performClick());
            assertEquals(BridgeConfig.PICKER, prefs.getString(BridgeConfig.TARGET, ""));
            assertFalse(prefs.getBoolean(BridgeConfig.PREVIEW_AUTO_START, true));
            assertFalse(sheet.isShowing());
        }
    }

    @Test public void homePreviewDoesNotNavigateAndSamsungPagesAreSeparated() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            com.google.android.material.bottomnavigation.BottomNavigationView nav =
                    activity.findViewById(R.id.main_navigation);
            assertTrue(findText(root, "三星键盘应用信息").isShown());
            View about = findText(root, "设备与应用信息");
            assertTrue(about.isShown());
            assertTrue(((View) about.getParent().getParent()).performClick());
            android.app.Dialog details = org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertNotNull(findText(details.getWindow().getDecorView(), activity.getPackageName()));
            details.dismiss();
            assertFalse(findText(root, "三星键盘词库").isShown());
            findText(root, "打开键盘预览").performClick();
            assertEquals(R.id.page_home, nav.getSelectedItemId());
            org.robolectric.shadows.ShadowLooper.runUiThreadTasks();
            View editor = activity.findViewById(R.id.home_preview);
            assertTrue(editor.isShown());
            assertTrue(editor.hasFocus());
            nav.setSelectedItemId(R.id.page_dictionary);
            assertFalse(findText(root, "三星键盘应用信息").isShown());
            assertTrue(findText(root, "三星键盘词库").isShown());
        }
    }

    @Test public void cancellingCloudSettingsKeepsExistingKeyboardMode() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            SpeechSettings speech = new SpeechSettings(activity, () -> {}, () -> {});
            for (String mode : SpeechConfig.IDS) {
                if (!SpeechConfig.cloud(mode)) continue;
                speech.configure(mode);
                android.app.Dialog dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog();
                assertTrue(dialog.isShowing());
                assertTrue((dialog.getWindow().getAttributes().flags
                        & android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0);
                dialog.cancel();
                assertEquals(SpeechConfig.IME, speech.mode());
            }
        }
    }

    @Test public void navigationSeparatesFeaturesAndRestoresPage() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            com.google.android.material.bottomnavigation.BottomNavigationView nav =
                    activity.findViewById(R.id.main_navigation);
            assertTrue(findText(root, "运行环境").isShown());
            assertFalse(findText(root, "听写试用").isShown());
            nav.setSelectedItemId(R.id.page_glass);
            assertTrue(findText(root, "底部导航栏").isShown());
            assertFalse(findText(root, "搜狗细胞词库").isShown());
            nav.setSelectedItemId(R.id.page_dictionary);
            assertTrue(findText(root, "搜狗细胞词库").isShown());
            nav.setSelectedItemId(R.id.page_voice);
            controller.recreate();
            assertTrue(findText(controller.get().findViewById(android.R.id.content), "听写试用").isShown());
        }
    }

    @Test
    @Config(qualifiers = "night")
    public void darkConfigurationInflatesMaterialControls() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            int night = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            assertEquals(Configuration.UI_MODE_NIGHT_YES, night);
            assertNotNull(findText(activity.findViewById(android.R.id.content), "语音输入替换"));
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
