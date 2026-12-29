package io.github.batterSamKeyboard;

import android.content.Context;
import android.content.res.Configuration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import dev.oneuiproject.oneui.widget.BottomTabLayout;
import dev.oneuiproject.oneui.widget.SwitchItemView;
import dev.oneuiproject.oneui.widget.RoundedTabLayout;
import dev.oneuiproject.oneui.widget.CardItemView;
import dev.oneuiproject.oneui.layout.ToolbarLayout;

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
    @Test public void moduleAuthorityMatchesInstalledPackage() {
        var context = org.robolectric.RuntimeEnvironment.getApplication();
        assertEquals("io.github.alterkeyy.samglass", context.getPackageName());
        String authority = context.getPackageName() + ".dictation";
        assertEquals(authority, DictationProvider.URI.getAuthority());
        assertNotNull(context.getPackageManager().resolveContentProvider(authority, 0));
    }

    @Test
    public void oneUiScreenLaunchesAndPausePersistsAfterRecreation() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View screen = activity.findViewById(android.R.id.content);
            BottomTabLayout navigation =
                    activity.findViewById(R.id.main_navigation);
            navigation.setSelectedItem(R.id.page_voice);
            assertNotNull(findText(screen, "语音输入替换"));
            assertFalse(findText(screen, "记录按钮资源 ID").isShown());
            SwitchItemView toggle = ancestor(findText(screen, "替换三星语音输入"), SwitchItemView.class);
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

    @Test public void systemReturnKeepsDelayAndHasNoTargetGrant() {
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences(BridgeConfig.FILE, 0);
        prefs.edit().putString(BridgeConfig.TARGET, "other.keyboard/.Ime")
                .putBoolean(BridgeConfig.ENABLED, true).putInt(ReturnSession.DELAY, 100).apply();
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            BottomTabLayout nav =
                    activity.findViewById(R.id.main_navigation);
            nav.setSelectedItem(R.id.page_voice);
            View root = activity.findViewById(android.R.id.content);
            assertTrue(findText(root, "授权目标输入法") == null);
            assertTrue(findText(root, "无缝切换") == null);
            assertTrue(findText(root, "键盘回切").isShown());
            SwitchItemView system = ancestor(findText(root, "系统框架自动切回三星"), SwitchItemView.class);
            assertFalse(system.isChecked());
            system.performClick();
            assertTrue(prefs.getBoolean(ReturnSession.ENABLED, false));
            SwitchItemView always = ancestor(findText(root, "每次收起目标输入法都切回三星"), SwitchItemView.class);
            assertTrue(always.isShown());
            assertTrue(always.isChecked());
            always.performClick();
            assertFalse(prefs.getBoolean(ReturnSession.EVERY_HIDE, true));
            View delay = findText(root, "切回延迟  ·  100 毫秒");
            assertTrue(delay.isShown());
            system.performClick();
            assertFalse(delay.isShown());
            assertFalse(prefs.getBoolean(ReturnSession.ENABLED, true));
            assertEquals(100, prefs.getInt(ReturnSession.DELAY, 0));
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-night", fontScale = 1.5f)
    public void keyboardSheetHandlesLargeTextCancelAndSelectionWithoutIme() {
        android.content.SharedPreferences prefs = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences(BridgeConfig.FILE, 0);
        String previous = "com.tencent.chatterfly.input/.service.AndroidIME";
        prefs.edit().putString(BridgeConfig.TARGET, previous)
                .putBoolean(BridgeConfig.PREVIEW_AUTO_START, true).apply();
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            BottomTabLayout nav =
                    activity.findViewById(R.id.main_navigation);
            nav.setSelectedItem(R.id.page_voice);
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
            assertTrue(ancestor(picker, PreferenceRow.class).performClick());
            assertEquals(BridgeConfig.PICKER, prefs.getString(BridgeConfig.TARGET, ""));
            assertFalse(prefs.getBoolean(BridgeConfig.PREVIEW_AUTO_START, true));
            assertFalse(sheet.isShowing());
        }
    }

    @Test public void homePreviewDoesNotNavigateAndSamsungPagesAreSeparated() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            BottomTabLayout nav =
                    activity.findViewById(R.id.main_navigation);
            assertTrue(findText(root, "三星键盘应用信息").isShown());
            View about = findText(root, "设备与应用信息");
            assertTrue(about.isShown());
            assertTrue(ancestor(about, PreferenceRow.class).performClick());
            android.app.Dialog details = org.robolectric.shadows.ShadowDialog.getLatestDialog();
            assertNotNull(findText(details.getWindow().getDecorView(), activity.getPackageName()));
            details.dismiss();
            assertFalse(findText(root, "三星键盘词库").isShown());
            findText(root, "打开键盘预览").performClick();
            assertEquals(R.id.page_home, nav.getTabAt(nav.getSelectedTabPosition()).getId());
            org.robolectric.shadows.ShadowLooper.runUiThreadTasks();
            View editor = activity.findViewById(R.id.home_preview);
            assertTrue(editor.isShown());
            assertTrue(editor.hasFocus());
            nav.setSelectedItem(R.id.page_dictionary);
            assertFalse(findText(root, "三星键盘应用信息").isShown());
            assertTrue(findText(root, "三星键盘词库").isShown());
        }
    }

    @Test public void directSpeechHidesWholeKeyboardReturnCard() {
        var prefs = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences(BridgeConfig.FILE, 0);
        prefs.edit().putString(SpeechConfig.MODE, SpeechConfig.SYSTEM).apply();
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            BottomTabLayout nav =
                    activity.findViewById(R.id.main_navigation);
            nav.setSelectedItem(R.id.page_voice);
            View root = activity.findViewById(android.R.id.content);
            assertFalse(findText(root, "键盘回切").isShown());
            assertFalse(findText(root, "系统框架自动切回三星").isShown());
            assertTrue(findText(root, "识别设置").isShown());
            assertTrue(findText(root, "听写试用").isShown());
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

    @Test public void oneUiShortcutsAndCornerTabsUpdateOnlyTheSelectedRegion() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            View shortcut = findText(root, "键盘美化");
            assertTrue(ancestor(shortcut, CardItemView.class).isShown());
            assertTrue(ancestor(shortcut, ToolbarLayout.class).isShown());
            assertTrue(ancestor(shortcut, PreferenceRow.class).performClick());
            assertTrue(findText(root, "圆角预览").isShown());
            RoundedTabLayout regions = ancestor(findText(root, "底部"), RoundedTabLayout.class);
            RoundedTabLayout modes = ancestor(findText(root, "四角独立"), RoundedTabLayout.class);
            regions.selectTab(regions.getTabAt(2));
            modes.selectTab(modes.getTabAt(2));
            var prefs = ModuleConfig.prefs(activity);
            assertEquals(2, prefs.getInt("cornerRegion", -1));
            assertEquals(2, Corners.mode(prefs, "bottom"));
            assertEquals(0, Corners.mode(prefs, "body"));
        }
    }

    @Test @Config(qualifiers = "w1024dp-h768dp-land")
    public void floatingDockIsCenteredAndHidesWhenKeyboardOpens() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            FloatingDock dock = activity.findViewById(R.id.floating_dock);
            ViewGroup canvas = (ViewGroup) dock.getParent();
            int width = OneUi.dp(activity, 1024);
            canvas.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(OneUi.dp(activity, 768), View.MeasureSpec.EXACTLY));
            canvas.layout(0, 0, width, canvas.getMeasuredHeight());
            assertTrue(dock.getWidth() > 0 && dock.getWidth() <= OneUi.dp(activity, 386));
            assertEquals(width / 2, (dock.getLeft() + dock.getRight()) / 2, 1);
            assertEquals(1, dock.getChildCount());
            assertEquals(dock.getWidth(), dock.getChildAt(0).getWidth());
            View refresh = activity.findViewById(R.id.refresh_connection);
            assertTrue(refresh.isShown());
            assertEquals(android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL,
                    ((androidx.appcompat.widget.Toolbar.LayoutParams) refresh.getLayoutParams()).gravity);
            assertTrue(refresh.performClick());
            BottomTabLayout tabs = activity.findViewById(R.id.main_navigation);
            assertEquals(4, tabs.getTabCount());
            tabs.setSelectedItem(R.id.page_voice);
            assertFalse(refresh.isShown());
            canvas.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder()
                    .setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, 480)).build());
            assertEquals(View.GONE, dock.getVisibility());
            canvas.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder()
                    .setInsets(android.view.WindowInsets.Type.navigationBars(), android.graphics.Insets.of(0, 0, 0, 40)).build());
            assertEquals(View.VISIBLE, dock.getVisibility());
            assertEquals(40 + OneUi.dp(activity, 12), ((ViewGroup.MarginLayoutParams) dock.getLayoutParams()).bottomMargin);
            assertEquals(R.id.page_voice, tabs.getTabAt(tabs.getSelectedTabPosition()).getId());
            tabs.setSelectedItem(R.id.page_home);
            assertTrue(refresh.isShown());
        }
    }

    @Test @Config(qualifiers = "w320dp-h640dp", fontScale = 1.5f)
    public void narrowDockKeepsAllTabsAndHomeRefresh() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            FloatingDock dock = activity.findViewById(R.id.floating_dock);
            dock.measure(View.MeasureSpec.makeMeasureSpec(OneUi.dp(activity, 292), View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(OneUi.dp(activity, 64), View.MeasureSpec.EXACTLY));
            dock.layout(0, 0, dock.getMeasuredWidth(), dock.getMeasuredHeight());
            assertEquals(1, dock.getChildCount());
            assertTrue(activity.findViewById(R.id.refresh_connection).isShown());
            BottomTabLayout tabs = activity.findViewById(R.id.main_navigation);
            assertEquals(4, tabs.getTabCount());
            tabs.setSelectedItem(R.id.page_dictionary);
            assertTrue(findText(activity.findViewById(android.R.id.content), "搜狗细胞词库").isShown());
        }
    }

    @Test public void navigationSeparatesFeaturesAndRestoresPage() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            BottomTabLayout nav =
                    activity.findViewById(R.id.main_navigation);
            assertTrue(findText(root, "运行环境").isShown());
            assertFalse(findText(root, "听写试用").isShown());
            nav.setSelectedItem(R.id.page_glass);
            assertTrue(findText(root, "底部导航栏").isShown());
            assertFalse(findText(root, "搜狗细胞词库").isShown());
            nav.setSelectedItem(R.id.page_dictionary);
            assertTrue(findText(root, "搜狗细胞词库").isShown());
            nav.setSelectedItem(R.id.page_voice);
            controller.recreate();
            assertTrue(findText(controller.get().findViewById(android.R.id.content), "听写试用").isShown());
        }
    }

    @Test
    @Config(qualifiers = "night")
    public void darkConfigurationInflatesOneUiControls() {
        try (var controller = Robolectric.buildActivity(SettingsActivity.class).setup()) {
            SettingsActivity activity = controller.get();
            int night = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            assertEquals(Configuration.UI_MODE_NIGHT_YES, night);
            assertNotNull(findText(activity.findViewById(android.R.id.content), "语音输入替换"));
            assertNotNull(findText(activity.findViewById(android.R.id.content), "听写试用"));
        }
    }

    private static <T extends View> T ancestor(View view, Class<T> type) {
        while (view != null) {
            if (type.isInstance(view)) return type.cast(view);
            view = view.getParent() instanceof View parent ? parent : null;
        }
        throw new AssertionError("Missing " + type.getSimpleName());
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
