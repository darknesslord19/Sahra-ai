package com.guven.sahra;

/** Çalan şarkıya göre dans hızı ve ekran efekti seçer. Tür bilgisi yoksa ad ve albümdeki kelimelere bakar; tahmindir. */
public final class Muzik {
    public enum Hava { HAREKETLI, ORTA, YAVAS, DUYGUSAL }

    private static String duz(String s) {
        return Komut.sade(s == null ? "" : s).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean var(String s, String desen) {
        return java.util.regex.Pattern.compile("\\b(?:" + desen + ")").matcher(s).find();
    }

    public static Hava sinifla(String baslik, String sanatci, String album, String tur) {
        String t = duz(tur);
        String hepsi = duz(baslik + " " + album);
        if (var(t, "arabesk|fantezi|damar|turk sanat|turk halk|duygusal")) return Hava.DUYGUSAL;
        if (var(t, "slow|ballad|akustik|acoustic|klasik|classical|caz|jazz|lofi|lo fi|ambient|new age|sakin")) return Hava.YAVAS;
        if (var(t, "dance|edm|elektronik|electronic|house|techno|trance|pop|hip hop|rap|rock|metal|punk|disco|reggaeton|latin|funk|r b|ska|halay|oyun havasi|club|remix")) return Hava.HAREKETLI;
        if (var(hepsi, "arabesk|damar|fantezi")) return Hava.DUYGUSAL;
        if (var(hepsi, "slow|akustik|acoustic|ballad|lofi|lo fi|piyano|piano")) return Hava.YAVAS;
        if (var(hepsi, "remix|dance|club|dj|edm|disco|party|parti|mix")) return Hava.HAREKETLI;
        if (var(hepsi, "ayrilik|yalniz|hasret|gozyasi|keder|elveda|veda|sensiz|cile|kirik|aglama|gurbet")) return Hava.DUYGUSAL;
        return Hava.ORTA;
    }

    /** Robota gönderilen dans kipi. */
    public static String dans(Hava h) {
        switch (h) {
            case HAREKETLI: return "hizli";
            case ORTA: return "orta";
            default: return "yavas";
        }
    }

    /** Ekran efekti: hareketliye notalar, orta ve yavaşa kalpler, duygusala yavaşça düşen kırık kalpler. */
    public static String efekt(Hava h) {
        switch (h) {
            case HAREKETLI: return "nota";
            case DUYGUSAL: return "kirikkalp";
            default: return "kalp";
        }
    }

    /** Gözlerde gösterilecek kısa yazı. */
    public static String etiket(String baslik, String sanatci) {
        String b = baslik == null ? "" : baslik.trim().replaceAll("\\s+", " ");
        String s = sanatci == null ? "" : sanatci.trim().replaceAll("\\s+", " ");
        if (b.isEmpty()) return "";
        String m = "♪ " + b + (s.isEmpty() ? "" : " – " + s);
        return m.length() <= 70 ? m : m.substring(0, 69).trim() + "…";
    }
}
