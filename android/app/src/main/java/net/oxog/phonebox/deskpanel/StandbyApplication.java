package net.oxog.phonebox.deskpanel;

import android.app.Application;

/** App entry point: turns on the StandBy-style lock screen display ({@link LockScreenStandby}). */
public final class StandbyApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new LockScreenStandby());
    }
}
