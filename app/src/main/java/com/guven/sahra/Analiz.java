package com.guven.sahra;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Ekran analizi: uygulamanın amacı, düğmelerin ne yaptığı ve neyin kaydedilebileceği. Android'e bağlı değildir. */
public final class Analiz {
    private static final Pattern HASSAS = Pattern.compile(
            "bank|banka|finans|wallet|cuzdan|papara|ziraat|akbank|garanti|isbank|yapikredi|denizbank|qnb|enpara|tosla|paycell|"
                    + "authenticator|otp|password|sifre|keepass|bitwarden|lastpass|dashlane|kripto|binance|paribu|btcturk|systemui|lock|keyguard");

    /** Bankacılık, şifre ve doğrulama uygulamaları incelenmez, hiçbir şey kaydedilmez. */
    public static boolean hassasPaket(String paket) {
        return paket == null || paket.isEmpty() || HASSAS.matcher(paket.toLowerCase(java.util.Locale.ROOT)).find();
    }

    /** ApplicationInfo.category değerleri: GAME 0, AUDIO 1, VIDEO 2, IMAGE 3, SOCIAL 4, NEWS 5, MAPS 6, PRODUCTIVITY 7. */
    public static String amac(int kategori, String paket) {
        String[][] bilinen = {
                {"com.android.chrome", "web tarayıcısı"}, {"org.mozilla", "web tarayıcısı"}, {"com.opera", "web tarayıcısı"},
                {"com.microsoft.emmx", "web tarayıcısı"}, {"com.brave", "web tarayıcısı"}, {"com.sec.android.app.sbrowser", "web tarayıcısı"},
                {"com.google.android.youtube", "video izleme ve paylaşma"}, {"com.netflix", "film ve dizi izleme"},
                {"com.whatsapp", "mesajlaşma"}, {"org.telegram", "mesajlaşma"}, {"com.instagram", "fotoğraf ve video paylaşımı"},
                {"com.spotify", "müzik dinleme"}, {"com.google.android.apps.maps", "harita ve yol tarifi"},
                {"com.google.android.gm", "e-posta"}, {"com.android.vending", "uygulama mağazası"},
                {"com.google.android.dialer", "telefon araması"}, {"com.google.android.apps.photos", "fotoğraf galerisi"},
                {"com.android.settings", "telefon ayarları"}, {"com.android.camera", "kamera"}};
        for (String[] b : bilinen) {
            if (paket != null && paket.startsWith(b[0])) return b[1];
        }
        switch (kategori) {
            case 0: return "oyun";
            case 1: return "müzik ve ses";
            case 2: return "video ve film";
            case 3: return "fotoğraf ve görsel";
            case 4: return "sosyal ağ ve mesajlaşma";
            case 5: return "haber";
            case 6: return "harita ve yol tarifi";
            case 7: return "verimlilik";
            default: return paket != null && paket.toLowerCase(java.util.Locale.ROOT).contains("launcher") ? "telefonun ana ekranı" : "";
        }
    }

    private static String duz(String s) {
        return Komut.sade(s == null ? "" : s).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static final String[][] ISLER = {
            {"geri|back|navigate up|yukari git", "bir önceki ekrana döner"},
            {"sesli ara|voice search|mikrofon|microphone", "sesle arama ya da kayıt başlatır"},
            {"sekmeler|switch tabs|switch or close tabs|tabs|sekme degistir", "açık sekmeleri gösterir"},
            {"ara|arama|search|ara butonu", "arama yapar"},
            {"menu|more options|daha fazla secenek|diger secenekler|secenekler|more", "ek seçenekleri açar"},
            {"ana sayfa|home|anasayfa", "ana sayfaya gider"},
            {"ayarlar|settings|ayar", "ayarları açar"},
            {"paylas|share", "paylaşım menüsünü açar"},
            {"begen|like|beğen", "beğenir"},
            {"kaydet|save|bookmark|yer imi|favori|favorilere ekle", "kaydeder ya da favoriye ekler"},
            {"indir|download", "indirmeyi başlatır (dikkat: dosya indirir)"},
            {"oynat|play|izle|hemen izle|simdi izle", "oynatır"},
            {"duraklat|pause|durdur", "duraklatır"},
            {"sonraki|next|ileri", "sonrakine geçer"},
            {"onceki|previous|prev", "öncekine döner"},
            {"tam ekran|fullscreen|full screen", "tam ekrana geçer"},
            {"kapat|close|dismiss|vazgec|iptal|cancel", "kapatır ya da vazgeçer"},
            {"gonder|send|yolla", "gönderir (dikkat: geri alınamaz)"},
            {"yeni sekme|new tab", "yeni sekme açar"},
            {"bildirim|notification|bildirimler", "bildirimleri gösterir"},
            {"profil|hesap|account|profile", "hesap ya da profil ekranını açar"},
            {"sepet|cart|sepete ekle|add to cart", "sepeti açar ya da sepete ekler"},
            {"filtre|filter|sirala|sort", "listeyi süzer ya da sıralar"},
            {"ses|volume|mute|unmute|sesi kapat|sesi ac", "sesi açar ya da kapatır"},
            {"altyazi|subtitle|captions|cc", "altyazıyı açar ya da kapatır"},
            {"kategori|kategoriler|turler|categories", "kategorileri gösterir"},
            {"yorum|yorumlar|comment|comments", "yorumları açar"},
            {"takip|follow|abone ol|subscribe", "takip eder ya da abone olur"},
            {"kamera|camera", "kamerayı açar"},
            {"sil|delete|kaldir|remove|cop", "siler (dikkat)"},
            {"satin al|buy|ode|odeme|pay|siparis ver", "satın alır ya da ödemeye gider (dikkat)"},
            {"giris yap|oturum ac|login|sign in", "giriş ekranını açar"},
            {"kaydol|uye ol|sign up|register", "kayıt ekranını açar"},
            {"tamam|ok|kabul|accept|onayla|evet", "onaylar"},
            {"yenile|refresh|reload", "sayfayı yeniler"},
            {"yeni|ekle|add|new|olustur|create|compose", "yeni bir şey ekler ya da oluşturur"},
            {"tarama|scan|qr", "tarama başlatır"},
    };

    /** Düğme adından ne yaptığı; bilinmiyorsa boş. Tam kelime eşleşmesi aranır. */
    public static String ne(String ad) {
        String a = duz(ad);
        if (a.isEmpty()) return "";
        for (String[] i : ISLER) {
            for (String d : i[0].split("\\|")) {
                String dd = duz(d);
                if (a.equals(dd) || a.startsWith(dd + " ") || a.endsWith(" " + dd) || a.contains(" " + dd + " ")) return i[1];
            }
        }
        return "";
    }

    /** Adsız düğme için kaynak kimliğinden ad çıkarır: "com.x:id/btn_play_pause" → "play pause". */
    public static String adVeId(String ad, String kimlik) {
        if (ad != null && !ad.trim().isEmpty()) return ad.trim();
        if (kimlik == null || !kimlik.contains("/")) return "";
        String s = kimlik.substring(kimlik.indexOf('/') + 1).replaceAll("([a-z])([A-Z])", "$1 $2")
                .replaceAll("[_\\-]+", " ").replaceAll("\\b(btn|button|img|image|iv|ib|fab|view|layout|container|icon)\\b", " ")
                .replaceAll("\\s+", " ").trim().toLowerCase(java.util.Locale.ROOT);
        return s.matches(".*\\d{3,}.*") || s.length() > 30 ? "" : s;
    }

    /**
     * Hafızaya yazılabilecek düğme adı mı? Kısa etiketler girer; film adı, haber başlığı, kişi adı gibi içerik
     * ya da sayı, e-posta, telefon, adres gibi kişisel görünenler girmez.
     */
    public static boolean kaydedilir(String ad) {
        if (ad == null) return false;
        String s = ad.trim();
        if (s.startsWith("simge ")) return true;
        if (s.length() < 2 || s.length() > 24 || s.split("\\s+").length > 3) return false;
        if (s.matches(".*[0-9@/:].*") || s.contains("http") || s.contains("www")) return false;
        // Yalnızca ne işe yaradığı bilinen etiketler; film adı, kişi adı gibi içerik girmez
        return !ne(s).isEmpty();
    }

    /** Düğmelerden uygulamanın ne işe yaradığına dair temkinli bir tahmin; yoksa boş. */
    public static String tahmin(List<String> dugmeler) {
        boolean ara = false, sekme = false, oynat = false, sepet = false, yeni = false;
        for (String d : dugmeler) {
            String a = duz(d);
            ara |= a.matches(".*\\b(ara|search)\\b.*");
            sekme |= a.contains("sekme") || a.contains("tab");
            oynat |= a.matches(".*\\b(oynat|play|pause|duraklat)\\b.*");
            sepet |= a.contains("sepet") || a.contains("cart");
            yeni |= a.matches(".*\\b(yeni|compose|olustur)\\b.*");
        }
        if (ara && sekme) return "bir tarayıcıya benziyor";
        if (oynat) return "bir oynatıcıya ya da medya uygulamasına benziyor";
        if (sepet) return "bir alışveriş uygulamasına benziyor";
        if (yeni && ara) return "bir liste ya da mesaj uygulamasına benziyor";
        return "";
    }

    /** Konuşulacak ve balonda gösterilecek özet. */
    public static String ozet(String uygulama, String paket, String amac, List<String> dugmeler,
                              int dikey, int yatay, int yaziKutusu, int anahtar, boolean kayitli) {
        StringBuilder s = new StringBuilder();
        s.append("Uygulama: ").append(uygulama.isEmpty() ? "bilinmiyor" : uygulama).append(".\n");
        s.append("Paket adı: ").append(paket).append(".\n");
        String tahmin = tahmin(dugmeler);
        if (!amac.isEmpty()) s.append("Amacı: ").append(amac).append(".\n");
        else if (!tahmin.isEmpty()) s.append("Amacını sistem bildirmiyor; düğmelerine bakınca ").append(tahmin).append(".\n");
        else s.append("Amacını sistem bildirmiyor.\n");
        if (dugmeler.isEmpty()) {
            s.append("Ekranda dokunulabilir düğme bulamadım; uygulama düğmelerini erişilebilirliğe göstermiyor olabilir. Bu durumda sayfayı oku, kaydır ve yazı alanı komutları yine çalışır.\n");
        } else {
            s.append("Ekrandaki düğmeler:");
            int bilinmeyen = 0;
            List<String> simgeler = new ArrayList<String>(), digerleri = new ArrayList<String>();
            for (String d : dugmeler) {
                String n = ne(d);
                if (d.startsWith("simge ")) simgeler.add(d.substring(6));
                else if (n.isEmpty()) {
                    bilinmeyen++;
                    if (digerleri.size() < 8 && d.length() <= 30) digerleri.add(d);
                } else s.append("\n- ").append(d).append(": ").append(n);
            }
            if (!digerleri.isEmpty()) s.append("\nİşlevini adından çıkaramadığım düğmeler: ").append(String.join(", ", digerleri)).append(".");
            else if (bilinmeyen > 0) s.append("\nBunlardan ").append(bilinmeyen).append(" tanesinin ne yaptığını adından anlayamadım.");
            if (!simgeler.isEmpty()) s.append("\nAdsız simge düğmeleri (yerleri): ").append(String.join(", ", simgeler)).append(".");
            s.append("\n");
        }
        s.append("Kaydırma: ");
        if (dikey > 0) s.append(dikey).append(" dikey liste");
        if (dikey > 0 && yatay > 0) s.append(", ");
        if (yatay > 0) s.append(yatay).append(" yatay şerit");
        if (dikey == 0 && yatay == 0) s.append("kaydırılabilir alan görmüyorum");
        s.append(".");
        if (yaziKutusu > 0) s.append(" Yazı kutusu: ").append(yaziKutusu).append(" (içeriğini okumam).");
        if (anahtar > 0) s.append(" Açma-kapama düğmesi: ").append(anahtar).append(".");
        s.append(kayitli ? "\nBu uygulamayı hafızamda tutuyorum." : "\nHafızama yazmadım.");
        return s.toString();
    }

    public static List<String> yinelemesiz(List<String> l) {
        List<String> r = new ArrayList<String>();
        for (String s : l) {
            if (!r.contains(s)) r.add(s);
        }
        return r;
    }
}
