package net.oxog.phonebox.deskpanel;

import android.app.Activity;
import android.app.Application;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

/**
 * StandBy-style lock screen display for the panel, like an iPhone's StandBy but on any power source.
 *
 * <p>The panel ({@link MainActivity}) is shown on top of the lock screen, so the clock, calendar, music and the
 * other widgets stay visible without unlocking. While the phone is locked the panel is display-only: an invisible
 * shield on top of it takes every touch and asks Android to unlock (PIN, pattern or fingerprint). That keeps PC
 * shortcuts, commands and AI permission prompts out of reach of anyone who picks up the locked phone. Once the
 * phone is unlocked the shield lets every touch through and the panel works as before.</p>
 */
public final class LockScreenStandby implements Application.ActivityLifecycleCallbacks {

    private static final String SHIELD_TAG = "phonebox-lock-shield";

    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        if (activity instanceof MainActivity) {
            showOverLockScreen(activity);
        }
    }

    /**
     * Added on resume rather than on create: MainActivity sets its content (the WebView) after its super.onCreate,
     * which is when onActivityCreated runs, and setContentView would drop a shield added earlier.
     */
    @Override
    public void onActivityResumed(Activity activity) {
        if (!(activity instanceof MainActivity)) {
            return;
        }
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content != null && content.findViewWithTag(SHIELD_TAG) == null) {
            LockedTouchShield shield = new LockedTouchShield(activity);
            shield.setTag(SHIELD_TAG);
            content.addView(shield, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    /** Lets the panel appear above the keyguard; it does not unlock the phone. */
    private static void showOverLockScreen(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            activity.setShowWhenLocked(true);
        } else {
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        }
    }

    @Override public void onActivityStarted(Activity activity) { }
    @Override public void onActivityPaused(Activity activity) { }
    @Override public void onActivityStopped(Activity activity) { }
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) { }
    @Override public void onActivityDestroyed(Activity activity) { }

    /**
     * Full-screen transparent view on top of the panel. While the keyguard is locked it consumes all touches and
     * asks for an unlock on the first lift of a finger; while unlocked it does not take the touch, so it falls
     * through to the WebView below.
     */
    private static final class LockedTouchShield extends View {

        private final Activity activity;
        private final KeyguardManager keyguard;

        LockedTouchShield(Activity activity) {
            super(activity);
            this.activity = activity;
            this.keyguard = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (!isLocked()) {
                return false;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                requestUnlock();
            }
            return true;
        }

        private boolean isLocked() {
            return keyguard != null && keyguard.isKeyguardLocked();
        }

        /** Shows the system unlock prompt; below Android 8 there is no API for it, so the touch is only blocked. */
        private void requestUnlock() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && keyguard != null) {
                keyguard.requestDismissKeyguard(activity, null);
            }
        }
    }
}
