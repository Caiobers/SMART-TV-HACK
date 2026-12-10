package com.lumen.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Pílula translúcida com Wi-Fi + data + relógio. Só escuta eventos enquanto a tela inicial está visível. */
final class TopBar extends LinearLayout {
    private final TextView time, date;
    private final Glyph net;
    private final ConnectivityManager cm;
    private ConnectivityManager.NetworkCallback cb;
    private boolean on;
    private final SimpleDateFormat dayFmt = new SimpleDateFormat("EEE, d MMM", new Locale("pt", "BR"));

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) { updateClock(); }
    };

    TopBar(Context c) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(Ui.glass(0x2EFFFFFF, 0x33FFFFFF, 999));
        setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(20), Ui.dp(10));
        cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);

        net = new Glyph(Glyph.WIFI, Ui.WHITE);
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(net);
        addView(iv, new LayoutParams(Ui.dp(18), Ui.dp(18)));

        date = Ui.text(c, "", 15, Ui.TEXT2, Ui.MED);
        LayoutParams dp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        dp.setMarginStart(Ui.dp(12));
        addView(date, dp);

        time = Ui.text(c, "", 17, Ui.WHITE, Ui.SEMI);
        LayoutParams tp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tp.setMarginStart(Ui.dp(10));
        addView(time, tp);
        updateClock();
    }

    static FrameLayout.LayoutParams params(int pos) {
        int g;
        if (pos == Prefs.BAR_LEFT) g = Gravity.TOP | Gravity.START;
        else if (pos == Prefs.BAR_CENTER) g = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        else g = Gravity.TOP | Gravity.END;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, g);
        lp.topMargin = Ui.dp(30);
        lp.leftMargin = Ui.dp(MainActivity.MARGIN);
        lp.rightMargin = Ui.dp(MainActivity.MARGIN);
        return lp;
    }

    void moveTo(int pos) {
        animate().alpha(0f).translationY(-Ui.dp(8)).setDuration(140).setInterpolator(Ui.OUT).withEndAction(() -> {
            setLayoutParams(params(pos));
            animate().alpha(1f).translationY(0f).setDuration(240).setInterpolator(Ui.OUT).start();
        }).start();
    }

    void start() {
        if (on) return;
        on = true;
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        Ui.register(getContext(), tick, f);
        updateClock();
        if (cm != null) {
            try {
                setNet(cm.getNetworkCapabilities(cm.getActiveNetwork()));
                cb = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onCapabilitiesChanged(Network n, NetworkCapabilities caps) { post(() -> setNet(caps)); }

                    @Override
                    public void onLost(Network n) { post(() -> setNet(null)); }
                };
                cm.registerDefaultNetworkCallback(cb);
            } catch (RuntimeException ignored) {
                cb = null;
            }
        }
    }

    void stop() {
        if (!on) return;
        on = false;
        try {
            getContext().unregisterReceiver(tick);
        } catch (RuntimeException ignored) {
            // já removido
        }
        if (cm != null && cb != null) {
            try {
                cm.unregisterNetworkCallback(cb);
            } catch (RuntimeException ignored) {
                // já removido
            }
            cb = null;
        }
    }

    private void updateClock() {
        Date now = new Date();
        boolean h24 = DateFormat.is24HourFormat(getContext());
        time.setText(DateFormat.format(h24 ? "HH:mm" : "h:mm", now));
        String d = dayFmt.format(now).replace(".", "");
        if (!d.isEmpty()) d = Character.toUpperCase(d.charAt(0)) + d.substring(1);
        date.setText(d);
    }

    private void setNet(NetworkCapabilities caps) {
        if (caps == null) {
            net.setType(Glyph.WIFI_OFF, 0);
        } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
            net.setType(Glyph.ETHERNET, 3);
        } else {
            int level = 3;
            if (Build.VERSION.SDK_INT >= 29) {
                int rssi = caps.getSignalStrength();
                if (rssi != Integer.MIN_VALUE) level = rssi >= -60 ? 3 : rssi >= -70 ? 2 : 1;
            }
            net.setType(Glyph.WIFI, level);
        }
    }
}
