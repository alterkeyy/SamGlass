package io.github.batterSamKeyboard;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.os.Build;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

/** The dictionary screen is not exported. Samsung creates a fixed, immutable launch token. */
final class SamsungPages {
    static final String DICTIONARY = BridgeConfig.SAMSUNG + ".settings.chineseinputoptions.CellDictTabActivity";
    static final String TOKEN = "cellDictionaryPage";
    private static volatile PendingIntent dictionary;

    static Intent appInfo() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + BridgeConfig.SAMSUNG));
    }

    static PendingIntent create(Context keyboard) {
        Intent intent = new Intent().setClassName(BridgeConfig.SAMSUNG, DICTIONARY)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (intent.resolveActivityInfo(keyboard.getPackageManager(), 0) == null) return null;
        return PendingIntent.getActivity(keyboard, 4401, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    static void receive(PendingIntent token) {
        if (token != null && BridgeConfig.SAMSUNG.equals(token.getCreatorPackage())) dictionary = token;
    }

    static boolean open(Activity caller) {
        PendingIntent token = dictionary;
        if (token == null || !caller.hasWindowFocus()) return false;
        try {
            ActivityOptions options = ActivityOptions.makeBasic();
            if (Build.VERSION.SDK_INT >= 36) {
                options.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE);
            } else if (Build.VERSION.SDK_INT >= 34) {
                options.setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            }
            token.send(caller, 0, null, null, null, null, options.toBundle());
            return true;
        } catch (PendingIntent.CanceledException | SecurityException unavailable) {
            dictionary = null;
            return false;
        }
    }
}
