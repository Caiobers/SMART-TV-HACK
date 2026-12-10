package com.lumen.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Lista de apps instalados (Leanback primeiro, depois apps de celular), em ordem alfabética pt-BR. */
final class AppRepo {
    private AppRepo() {}

    static final class App {
        final String pkg, label;
        final ComponentName comp;
        final boolean leanback;
        volatile Drawable banner, icon;
        volatile boolean loaded;

        App(String pkg, String label, ComponentName comp, boolean leanback) {
            this.pkg = pkg;
            this.label = label;
            this.comp = comp;
            this.leanback = leanback;
        }
    }

    private static volatile List<App> apps = Collections.emptyList();
    private static volatile Map<String, App> byPkg = Collections.emptyMap();

    static List<App> all() { return apps; }

    static App get(String pkg) { return pkg == null ? null : byPkg.get(pkg); }

    static void refresh(Context c, Runnable done) {
        Context app = c.getApplicationContext();
        Bg.run(() -> {
            List<App> l = query(app);
            Bg.ui(() -> {
                publish(l);
                if (done != null) done.run();
            });
        });
    }

    static void ensureSync(Context c) {
        if (apps.isEmpty()) publish(query(c.getApplicationContext()));
    }

    private static void publish(List<App> l) {
        Map<String, App> m = new HashMap<>();
        for (App a : l) m.put(a.pkg, a);
        apps = Collections.unmodifiableList(l);
        byPkg = m;
    }

    private static List<App> query(Context c) {
        PackageManager pm = c.getPackageManager();
        String self = c.getPackageName();
        LinkedHashMap<String, App> map = new LinkedHashMap<>();
        add(pm, map, Intent.CATEGORY_LEANBACK_LAUNCHER, true, self);
        add(pm, map, Intent.CATEGORY_LAUNCHER, false, self);
        List<App> l = new ArrayList<>(map.values());
        Collator col = Collator.getInstance(new Locale("pt", "BR"));
        col.setStrength(Collator.PRIMARY);
        Collections.sort(l, (a, b) -> col.compare(a.label, b.label));
        return l;
    }

    private static void add(PackageManager pm, Map<String, App> map, String cat, boolean leanback, String self) {
        List<ResolveInfo> list;
        try {
            list = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0);
        } catch (RuntimeException e) {
            return;
        }
        for (ResolveInfo ri : list) {
            ActivityInfo ai = ri.activityInfo;
            if (ai == null || self.equals(ai.packageName) || map.containsKey(ai.packageName)) continue;
            CharSequence lab = ri.loadLabel(pm);
            String label = lab == null ? ai.packageName : lab.toString().trim();
            map.put(ai.packageName, new App(ai.packageName, label, new ComponentName(ai.packageName, ai.name), leanback));
        }
    }

    static Intent intent(App a) {
        return new Intent(Intent.ACTION_MAIN)
                .addCategory(a.leanback ? Intent.CATEGORY_LEANBACK_LAUNCHER : Intent.CATEGORY_LAUNCHER)
                .setComponent(a.comp)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    /** Carrega banner/ícone fora da thread de UI e chama {@code done} na UI. */
    static void visual(Context c, App a, Runnable done) {
        if (a.loaded) {
            done.run();
            return;
        }
        Context app = c.getApplicationContext();
        Bg.run(() -> {
            loadSync(app, a);
            Bg.ui(done);
        });
    }

    private static void loadSync(Context c, App a) {
        if (a.loaded) return;
        PackageManager pm = c.getPackageManager();
        try {
            ActivityInfo ai = pm.getActivityInfo(a.comp, 0);
            a.banner = ai.loadBanner(pm);
            a.icon = ai.loadIcon(pm);
        } catch (Exception e) {
            try {
                a.icon = pm.getApplicationIcon(a.pkg);
            } catch (Exception ignored) {
                // sem ícone
            }
        }
        a.loaded = true;
    }

    /** Libera banners/ícones que não estão no Dock (economia de RAM ao fechar a gaveta). */
    static void trim(Set<String> keep) {
        for (App a : apps) {
            if (keep.contains(a.pkg)) continue;
            a.banner = null;
            a.icon = null;
            a.loaded = false;
        }
    }

    /** Cópia independente do drawable (o mesmo app pode aparecer no Dock e na gaveta ao mesmo tempo). */
    static Drawable copy(Drawable d) {
        if (d == null) return null;
        Drawable.ConstantState cs = d.getConstantState();
        return cs != null ? cs.newDrawable() : d;
    }
}
