package net.oxog.phonebox.deskpanel;

import android.app.Activity;
import android.app.Application;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.WebView;

/**
 * StandBy-style lock screen display for the panel, like an iPhone's StandBy but on any power source.
 *
 * <p>The panel ({@link MainActivity}) is shown on top of the lock screen, so the clock, calendar, music and the
 * other widgets stay visible without unlocking. While the phone is locked the panel can be viewed but not used:
 * an invisible shield on top of it turns a left / right swipe into a page flip (the same as the volume keys) and
 * any tap into Android's unlock prompt (PIN, pattern or fingerprint). That keeps PC shortcuts, commands and AI
 * permission prompts out of reach of anyone who picks up the locked phone. Once the phone is unlocked the shield
 * lets every touch through and the panel works as before.</p>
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
     * Full-screen transparent view on top of the panel. While the keyguard is locked it consumes all touches: a
     * mostly horizontal swipe flips the page, a tap asks for an unlock. While unlocked it does not take the touch,
     * so it falls through to the WebView below.
     */
    private static final class LockedTouchShield extends View {

        /** Minimum horizontal travel for a swipe, in dp. */
        private static final float SWIPE_MIN_DP = 60f;

        private final Activity activity;
        private final KeyguardManager keyguard;
        private final float swipeMinPx;
        private final int tapSlopPx;
        private float downX;
        private float downY;

        LockedTouchShield(Activity activity) {
            super(activity);
            this.activity = activity;
            this.keyguard = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
            this.swipeMinPx = SWIPE_MIN_DP * activity.getResources().getDisplayMetrics().density;
            this.tapSlopPx = ViewConfiguration.get(activity).getScaledTouchSlop();
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (!isLocked()) {
                return false;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getX();
                    downY = event.getY();
                    break;
                case MotionEvent.ACTION_UP:
                    handleGestureEnd(event.getX() - downX, event.getY() - downY);
                    break;
                default:
                    break;
            }
            return true;
        }

        /** Swipe left = next page, swipe right = previous page, tap = unlock prompt; anything else is ignored. */
        private void handleGestureEnd(float dx, float dy) {
            if (Math.abs(dx) >= swipeMinPx && Math.abs(dx) > 2 * Math.abs(dy)) {
                flipPage(dx < 0 ? "next" : "prev");
            } else if (Math.abs(dx) <= tapSlopPx && Math.abs(dy) <= tapSlopPx) {
                requestUnlock();
            }
        }

        /** Calls the panel's own page navigation, the same hook the volume keys use. */
        private void flipPage(String direction) {
            WebView panel = findPanel();
            if (panel != null) {
                panel.evaluateJavascript("window.onAndroidKey && window.onAndroidKey('" + direction + "')", null);
            }
        }

        /** The panel's WebView: a sibling of this shield in the activity's content view. */
        private WebView findPanel() {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent == null) {
                return null;
            }
            for (int i = 0; i < parent.getChildCount(); i++) {
                if (parent.getChildAt(i) instanceof WebView) {
                    return (WebView) parent.getChildAt(i);
                }
            }
            return null;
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
