package com.lumen.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Entradas HDMI via TvInputManager e troca direta pelo canal "passthrough" da entrada. */
final class TvInputs {
    private TvInputs() {}

    static final class In {
        final String id, label;

        In(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    static List<In> hdmi(Context c) {
        List<In> out = new ArrayList<>();
        TvInputManager m = (TvInputManager) c.getSystemService(Context.TV_INPUT_SERVICE);
        if (m == null) return out;
        try {
            List<TvInputInfo> list = m.getTvInputList();
            Map<String, String> labels = new HashMap<>();
            for (TvInputInfo i : list) labels.put(i.getId(), label(c, i));
            for (TvInputInfo i : list) {
                if (i.getType() != TvInputInfo.TYPE_HDMI || i.isHidden(c)) continue;
                String l = labels.get(i.getId());
                String parent = i.getParentId();
                // Dispositivos HDMI-CEC (ex.: "PlayStation 5") aparecem como filhos da porta física.
                if (parent != null && labels.containsKey(parent)) l = labels.get(parent) + " · " + l;
                out.add(new In(i.getId(), l));
            }
        } catch (RuntimeException ignored) {
            // TV sem framework de entradas
        }
        return out;
    }

    private static String label(Context c, TvInputInfo i) {
        CharSequence l = null;
        try {
            l = i.loadCustomLabel(c);
        } catch (RuntimeException ignored) {
            // sem rótulo personalizado
        }
        if (l == null || l.length() == 0) l = i.loadLabel(c);
        return l == null ? i.getId() : l.toString();
    }

    static String label(Context c, String id) {
        if (id == null) return null;
        for (In i : hdmi(c)) if (i.id.equals(id)) return i.label;
        return "Entrada salva";
    }

    /**
     * Palpite inicial para o PlayStation: um dispositivo HDMI-CEC que se identifique como PlayStation;
     * senão a porta física rotulada "HDMI <porta>". Retorna null se nada casar (o usuário escolhe nos Ajustes).
     */
    static String guess(Context c, int port) {
        List<In> ins = hdmi(c);
        for (In i : ins) {
            String l = i.label.toLowerCase(java.util.Locale.ROOT);
            if (l.contains("playstation") || l.contains("ps5") || l.contains("ps4")) return i.id;
        }
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("hdmi\\s*" + port + "(?!\\d)");
        for (In i : ins) {
            if (p.matcher(i.label.toLowerCase(java.util.Locale.ROOT)).lookingAt()) return i.id;
        }
        return null;
    }

    static boolean open(Activity a, String inputId) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(inputId));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
