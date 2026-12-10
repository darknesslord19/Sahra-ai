package com.guven.sahra;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Uygulama başına hafıza: ad, paket, amaç, görülen düğme adları ve kaydırmanın hangi yolla işlediği.
 * Yalnızca telefonda durur; yedeğe ve yapay zekâya gitmez. Bankacılık ve şifre uygulamaları kaydedilmez.
 */
final class UygulamaBilgisi {
    private static final int EN_COK_UYGULAMA = 60;
    private static final int EN_COK_DUGME = 40;

    private static SharedPreferences al(Context c) {
        return c.getSharedPreferences("uygulamalar", Context.MODE_PRIVATE);
    }

    static boolean acik(Context c) {
        return Ayar.al(c).getBoolean("uygHafiza", true);
    }

    /** Kaydı bulur; yoksa null. */
    static JSONObject al(Context c, String paket) {
        try {
            String s = al(c).getString("p." + paket, "");
            return s.isEmpty() ? null : new JSONObject(s);
        } catch (JSONException e) {
            return null;
        }
    }

    /** Tarama sonucunu uygulamanın kaydına ekler. Hassas uygulamalarda hiçbir şey yazılmaz. */
    static void ogren(Context c, EkranService.Tarama t) {
        if (t == null || !acik(c) || Analiz.hassasPaket(t.paket)) return;
        try {
            JSONObject o = al(c, t.paket);
            if (o == null) o = new JSONObject();
            o.put("ad", t.uygulama).put("amac", t.amac).put("son", System.currentTimeMillis());
            o.put("kez", o.optInt("kez", 0) + 1);
            JSONObject d = o.optJSONObject("dugmeler");
            if (d == null) d = new JSONObject();
            for (String ad : t.dugmeler) {
                if (Analiz.kaydedilir(ad)) d.put(ad, d.optInt(ad, 0) + 1);
            }
            // Çok görülenler kalır
            while (d.length() > EN_COK_DUGME) {
                String az = null;
                int en = Integer.MAX_VALUE;
                for (Iterator<String> i = d.keys(); i.hasNext(); ) {
                    String k = i.next();
                    if (d.optInt(k) < en) {
                        en = d.optInt(k);
                        az = k;
                    }
                }
                d.remove(az);
            }
            o.put("dugmeler", d);
            o.put("dikey", t.dikey).put("yatay", t.yatay);
            al(c).edit().putString("p." + t.paket, o.toString()).apply();
            sinirla(c);
        } catch (JSONException e) {
            // kayıt atlanır
        }
    }

    /** Kaydırma: "eylem" (uygulamanın kendi kaydırma eylemi) ya da "hareket" (parmak kaydırması). */
    static String kaydirmaYolu(Context c, String paket) {
        JSONObject o = al(c, paket);
        return o == null ? "" : o.optString("kaydirma", "");
    }

    static void kaydirmaSonucu(Context c, String paket, String yol, boolean oldu) {
        if (!acik(c) || Analiz.hassasPaket(paket)) return;
        try {
            JSONObject o = al(c, paket);
            if (o == null) o = new JSONObject();
            int hata = o.optInt("kaydirmaHata", 0);
            if (oldu) {
                o.put("kaydirma", yol).put("kaydirmaHata", 0);
            } else if (yol.equals("eylem") && ++hata >= 3) {
                // Üç kez üst üste eylem işlemediyse bu uygulamada doğrudan parmak hareketi kullanılır
                o.put("kaydirma", "hareket").put("kaydirmaHata", hata);
            } else {
                o.put("kaydirmaHata", hata);
            }
            al(c).edit().putString("p." + paket, o.toString()).apply();
        } catch (JSONException e) {
            // kayıt atlanır
        }
    }

    private static void sinirla(Context c) {
        SharedPreferences p = al(c);
        List<String[]> l = new ArrayList<String[]>();
        for (java.util.Map.Entry<String, ?> g : p.getAll().entrySet()) {
            try {
                l.add(new String[]{g.getKey(), String.valueOf(new JSONObject(String.valueOf(g.getValue())).optLong("son"))});
            } catch (JSONException e) {
                l.add(new String[]{g.getKey(), "0"});
            }
        }
        if (l.size() <= EN_COK_UYGULAMA) return;
        java.util.Collections.sort(l, new java.util.Comparator<String[]>() {
            @Override
            public int compare(String[] a, String[] b) {
                return Long.compare(Long.parseLong(a[1]), Long.parseLong(b[1]));
            }
        });
        SharedPreferences.Editor e = p.edit();
        for (int i = 0; i < l.size() - EN_COK_UYGULAMA; i++) e.remove(l.get(i)[0]);
        e.apply();
    }

    static List<String> paketler(Context c) {
        List<String> l = new ArrayList<String>();
        for (String k : al(c).getAll().keySet()) l.add(k.substring(2));
        return l;
    }

    static void sil(Context c, String paket) {
        al(c).edit().remove("p." + paket).apply();
    }

    static void hepsiniSil(Context c) {
        al(c).edit().clear().apply();
    }

    /** Hafızadaki bilgiyle konuşulacak "bu uygulamada neler yapabilirim" cevabı. */
    /** Gönder/git ikonunun yeri (kaynak kimliği ve ekrandaki oranlı konumu) bu uygulama için hatırlanır. */
    static void gonderOgren(Context c, String paket, String kimlik, float rx, float ry) {
        if (!acik(c) || Analiz.hassasPaket(paket)) return;
        try {
            JSONObject o = al(c, paket);
            if (o == null) o = new JSONObject();
            o.put("gonder", new JSONObject().put("id", kimlik).put("rx", rx).put("ry", ry));
            al(c).edit().putString("p." + paket, o.toString()).apply();
        } catch (JSONException e) {
            // atlanır
        }
    }

    /** {kimlik, rx, ry} ya da bilinmiyorsa null. */
    static String[] gonderBilgi(Context c, String paket) {
        if (!acik(c)) return null;
        JSONObject o = al(c, paket);
        JSONObject g = o == null ? null : o.optJSONObject("gonder");
        return g == null ? null : new String[]{g.optString("id"), String.valueOf(g.optDouble("rx")), String.valueOf(g.optDouble("ry"))};
    }

    /** Analizde görülen yazı kutuları (içerik değil, yalnız ipucu ve yer). */
    static void kutulariOgren(Context c, String paket, List<String> kutular) {
        if (!acik(c) || Analiz.hassasPaket(paket) || kutular.isEmpty()) return;
        try {
            JSONObject o = al(c, paket);
            if (o == null) return;
            org.json.JSONArray a = new org.json.JSONArray();
            for (String k : kutular) a.put(k);
            o.put("kutular", a);
            al(c).edit().putString("p." + paket, o.toString()).apply();
        } catch (JSONException e) {
            // atlanır
        }
    }

    static String neler(Context c, String paket) {
        JSONObject o = al(c, paket);
        if (o == null || o.optJSONObject("dugmeler") == null) return "";
        List<String> adlar = new ArrayList<String>();
        for (Iterator<String> i = o.optJSONObject("dugmeler").keys(); i.hasNext(); ) adlar.add(i.next());
        StringBuilder s = new StringBuilder(o.optString("ad") + " uygulamasında " + o.optInt("kez") + " kez ekrana baktım. Bildiğim düğmeler:");
        int n = 0;
        for (String a : adlar) {
            if (n++ >= 15) break;
            String ne = Analiz.ne(a);
            s.append("\n- ").append(a).append(ne.isEmpty() ? "" : ": " + ne);
        }
        JSONObject g = o.optJSONObject("gonder");
        org.json.JSONArray ku = o.optJSONArray("kutular");
        if (ku != null && ku.length() > 0) {
            s.append("\nYazı kutuları:");
            for (int i = 0; i < ku.length(); i++) s.append(" ").append(ku.optString(i)).append(i + 1 < ku.length() ? "," : ".");
        }
        if (g != null) s.append("\nGönder/git ikonunun yerini biliyorum.");
        return s.toString();
    }
}
