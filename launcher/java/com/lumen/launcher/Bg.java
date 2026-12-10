package com.lumen.launcher;

import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Duas threads de baixa prioridade para I/O; nada roda em segundo plano quando o launcher está ocioso. */
final class Bg {
    private Bg() {}

    static final Handler UI = new Handler(Looper.getMainLooper());

    private static final ExecutorService EX = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            r.run();
        }, "lumen-bg");
        t.setDaemon(true);
        return t;
    });

    static void run(Runnable r) { EX.execute(r); }

    static void ui(Runnable r) { UI.post(r); }
}
