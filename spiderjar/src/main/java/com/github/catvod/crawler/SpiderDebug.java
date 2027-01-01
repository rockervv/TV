package com.github.catvod.crawler;

import android.util.Log;

public class SpiderDebug {

    private static String TAG = "SpiderDebug";

    public static void log(Throwable th) {
        if (th != null) Log.e(TAG, "Spider Error", th);
    }

    public static void log(String msg) {
        if (msg != null) Log.d(TAG, msg);
    }
}
