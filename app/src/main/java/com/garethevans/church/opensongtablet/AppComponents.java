package com.garethevans.church.opensongtablet;

import android.content.ComponentName;
import android.content.Context;

/**
 * Component names must use the Java namespace, not the runtime applicationId.
 * A sideload build can add an applicationId suffix, which changes getPackageName()
 * while activity and alias classes stay in com.garethevans.church.opensongtablet.
 */
public final class AppComponents {

    private AppComponents() {
    }

    public static ComponentName youtubeShareAlias(Context context) {
        return new ComponentName(
                context.getPackageName(),
                MainActivity.class.getPackage().getName() + ".YouTubeShareAlias");
    }
}
