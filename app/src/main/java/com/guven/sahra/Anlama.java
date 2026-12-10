package com.guven.sahra;

import java.util.ArrayList;
import java.util.List;

/**
 * Ses tanımanın kaçırdığı ya da bozduğu kalıp komutları ("ekranın numarala" gibi) bilinen komut sözlüğüne
 * en yakın olana çevirir. Yalnızca komut hiçbir yerde tanınmıyorsa devreye girer; mesaj gönderme, arama,
 * silme gibi riskli komutlar sözlükte yoktur.
 */
public final class Anlama {
    private Anlama() {
    }

    private static final String[] SOZLUK = {
            "ekrani numarala", "numaralari kapat", "numaralari goster", "izgarayi ac", "izgarayi kapat",
            "bu ekrani analiz et", "bu uygulama nedir", "bu uygulamayi unut", "neler yapabilirim", "paket adi ne",
            "uygulama hafizasini sil", "kumanda modu", "kumandayi kapat", "muzik modunu ac", "muzik modunu kapat",
            "ritim modunu ac", "disko modunu ac", "dansi kapat", "dans et", "sormadan dans et", "dans icin sor",
            "adres kutusuna dokun", "yazi kutusuna dokun", "kutuya dokun", "adres gir", "ekrani oku", "ana ekrana don",
            "afis ilerle", "onceki afis", "asagi kaydir", "yukari kaydir", "saat kac", "tarih ne", "pil kac",
            "feneri ac", "feneri kapat", "kamerayi ac", "muzik ac", "sonraki sarki", "muzigi durdur", "sessize al",
            "hava durumu", "dolar kac", "altin kac", "neler ogrendin", "son ogrendigini unut", "tekrar yap",
            "ses seviyesini artir", "sesi kis", "sesi ac", "tam ekran yap", "kategorileri ac", "oynat", "durdur"
    };

    /** Komut bir yerde tanınıyor mu? */
    public static boolean taniniyor(String cumle) {
        if (cumle == null || cumle.trim().isEmpty()) return false;
        return Komut.coz(cumle).tur != Komut.Tur.BILINMIYOR || Kumanda.coz(cumle) != null || Secim.coz(cumle) != null
                || Beyin.coz(cumle, false) != null;
    }

    /** Tanınmayan cümle sözlükte yakın bir komuta benziyorsa o komutu, yoksa null döndürür. */
    public static String duzelt(String cumle) {
        if (cumle == null || taniniyor(cumle)) return null;
        String s = Kumanda.yalin(cumle);
        String bos = s.replace(" ", "");
        if (bos.length() < 6) return null;
        String en = null;
        int enFark = Integer.MAX_VALUE;
        boolean belirsiz = false;
        for (String k : SOZLUK) {
            String kb = k.replace(" ", "");
            if (kb.length() < 6) continue;
            int sinir = kb.length() < 10 ? 1 : kb.length() < 18 ? 2 : 3;
            int f = fark(bos, kb);
            if (f > sinir) continue;
            if (f < enFark) {
                enFark = f;
                en = k;
                belirsiz = false;
            } else if (f == enFark) {
                belirsiz = true;
            }
        }
        if (en == null || belirsiz || !taniniyor(en)) return null;
        return en;
    }

    /** Seçenekler arasında ilk tanınan (ya da düzeltilebilen) söz; yoksa ilki. */
    public static String sec(List<String> secenekler) {
        for (String s : secenekler) if (taniniyor(s)) return s;
        for (String s : secenekler) if (duzelt(s) != null) return s;
        return secenekler.isEmpty() ? "" : secenekler.get(0);
    }

    /** Düzenleme uzaklığı (ekleme, silme, değiştirme, bitişik harf değişimi). */
    static int fark(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) d[i][0] = i;
        for (int j = 0; j <= b.length(); j++) d[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int m = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + m);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }
}
