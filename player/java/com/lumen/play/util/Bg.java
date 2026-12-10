package com.lumen.play.util;

import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Duas threads de baixa prioridade para I/O; nada roda em segundo plano quando o launcher está ocioso. */
public final class Bg {
    private Bg() {}

    public static final Handler UI = new Handler(Looper.getMainLooper());

    private static final ExecutorService EX = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            r.run();
        }, "play-bg");
        t.setDaemon(true);
        return t;
    });

    public static void run(Runnable r) { EX.execute(r); }

    public static void ui(Runnable r) { UI.post(r); }
}
