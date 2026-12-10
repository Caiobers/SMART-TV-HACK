package com.lumen.play.util;

import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Threads de baixa prioridade. {@link #run} é para o banco local (rápido); {@link #net} para rede,
 * que pode demorar: assim um servidor lento nunca trava as listas da tela.
 */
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

    private static final ExecutorService NET = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            r.run();
        }, "play-net");
        t.setDaemon(true);
        return t;
    });

    /** Sincronização longa (catálogo, guia): thread própria, fora dos dois pools. */
    public static void thread(Runnable r) {
        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            r.run();
        }, "play-sync");
        t.setDaemon(true);
        t.start();
    }

    public static void run(Runnable r) { EX.execute(r); }

    public static void net(Runnable r) { NET.execute(r); }

    public static void ui(Runnable r) { UI.post(r); }
}
