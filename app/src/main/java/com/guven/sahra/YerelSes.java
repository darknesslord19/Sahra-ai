package com.guven.sahra;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** Termux'ta çalışan yerel ses sunucusuyla konuşur (Seslen-TTS). Metin telefondan dışarı çıkmaz. */
final class YerelSes {
    static final String[] SESLER = {"ayse", "zeynep", "koca", "fatma", "emre", "hasan"};
    private static final int EN_BUYUK_SES = 12000000;

    static boolean acik(Context c) {
        return Ayar.al(c).getBoolean("sesYerel", false);
    }

    static String adres(Context c) {
        String a = YerelAdres.duzelt(Ayar.al(c).getString("yerelAdres", YerelAdres.VARSAYILAN));
        return a == null ? YerelAdres.VARSAYILAN : a;
    }

    static String ses(Context c) {
        return Ayar.al(c).getString("yerelSes", SESLER[0]);
    }

    /** Arka iş parçacığında çağrılır. */
    static byte[] seslendir(Context c, String metin) throws Gemini.Hata {
        HttpURLConnection b = null;
        try {
            JSONObject govde = new JSONObject().put("metin", metin).put("ses", ses(c))
                    .put("hiz", Ayar.al(c).getInt("hiz", 100) / 100.0);
            b = (HttpURLConnection) new URL(adres(c) + "/konus").openConnection();
            b.setConnectTimeout(3000);
            b.setReadTimeout(60000);
            b.setRequestMethod("POST");
            b.setDoOutput(true);
            b.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            OutputStream o = b.getOutputStream();
            try {
                o.write(govde.toString().getBytes("UTF-8"));
            } finally {
                o.close();
            }
            int kod = b.getResponseCode();
            if (kod != 200) throw new Gemini.Hata("Ses sunucusu hata verdi (" + kod + ").");
            byte[] wav = oku(b.getInputStream(), EN_BUYUK_SES);
            return Wav.hazirla(wav, "audio/wav");
        } catch (IOException e) {
            throw new Gemini.Hata("Ses sunucusuna ulaşılamadı. Termux'ta sunucu açık mı?");
        } catch (JSONException e) {
            throw new Gemini.Hata("Ses isteği hazırlanamadı.");
        } finally {
            if (b != null) b.disconnect();
        }
    }

    /** Sunucuyu yoklar: çalışıyorsa motor adını ve ses listesini verir. Arka iş parçacığında çağrılır. */
    static List<String> yokla(Context c, String[] motor) throws Gemini.Hata {
        HttpURLConnection b = null;
        try {
            b = (HttpURLConnection) new URL(adres(c) + "/durum").openConnection();
            b.setConnectTimeout(2500);
            b.setReadTimeout(5000);
            if (b.getResponseCode() != 200) throw new Gemini.Hata("Sunucu cevap vermedi (" + b.getResponseCode() + ").");
            JSONObject j = new JSONObject(new String(oku(b.getInputStream(), 100000), "UTF-8"));
            if (motor != null && motor.length > 0) motor[0] = j.optString("motor", "?");
            JSONArray a = j.getJSONArray("sesler");
            List<String> l = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) l.add(a.getString(i));
            return l;
        } catch (IOException e) {
            throw new Gemini.Hata("Sunucuya ulaşılamadı. Termux'ta çalışıyor mu?");
        } catch (JSONException e) {
            throw new Gemini.Hata("Sunucu cevabı anlaşılamadı.");
        } finally {
            if (b != null) b.disconnect();
        }
    }

    private static byte[] oku(InputStream g, int sinir) throws IOException {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] tampon = new byte[16384];
            int n;
            while ((n = g.read(tampon)) > 0) {
                o.write(tampon, 0, n);
                if (o.size() > sinir) throw new IOException("çok büyük");
            }
            return o.toByteArray();
        } finally {
            g.close();
        }
    }
}
