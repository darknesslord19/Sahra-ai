package com.guven.sahra;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Odak (kumanda) modu: öndeki uygulamaya verilen kısa komutlar ve afişler arasında gezinme.
 * Yalnızca cümlenin tamamı bir kumanda sözüyse eşleşir.
 */
public final class Kumanda {
    public enum Tur {
        BASLAT, CIK, ILERI, ONCEKI, ALT_SATIR, UST_SATIR, SEC, OYNAT, DURDUR, GERI,
        KAYDIR_ASAGI, KAYDIR_YUKARI, ILERI_SAR, GERI_SAR, SES_AC, SES_ARTIR, SES_AZALT, SES_KAPAT,
        TAM_EKRAN, KATEGORILER, KATEGORI, ANA_EKRAN, ARA, KUTU, BAS, YAZ_KUTU, NUM_AC, NUM_KAPAT, NUM_DOKUN, NUM_YAZ, IZGARA_AC, IZGARA_DOKUN
    }

    public static final class Istek {
        public final Tur tur;
        /** KATEGORI için kategori adı; öbürlerinde boş. */
        public final String ad;
        /** Söylenen yalın cümle (sadeleştirilmiş). */
        public final String soz;
        /** ILERI_SAR / GERI_SAR için saniye; belirtilmediyse 0. */
        public final int sayi;
        /** NUM_YAZ: yazdıktan sonra gönder ikonuna bas. */
        public final boolean gonder;

        private Istek(Tur tur, String ad, String soz) {
            this(tur, ad, soz, 0);
        }

        private Istek(Tur tur, String ad, String soz, int sayi) {
            this(tur, ad, soz, sayi, false);
        }

        private Istek(Tur tur, String ad, String soz, int sayi, boolean gonder) {
            this.tur = tur;
            this.ad = ad;
            this.soz = soz;
            this.sayi = sayi;
            this.gonder = gonder;
        }
    }

    private static final Object[][] SOZLER = {
            {Tur.BASLAT, "(?:kumanda|odak)(?: modu(?:nu)?)?(?: ac| baslat| gec)?|kumandayi ac|(?:buraya |bu uygulamaya |bu siteye )?odaklan"},
            {Tur.CIK, "(?:kumanda|odak)(?: modu(?:nu)?|yi|i)? (?:kapat|bitir)|(?:odaktan|kumandadan|moddan) cik|cik|bitir|islemi bitir"},
            {Tur.ANA_EKRAN, "ana (?:ekran|sayfa)(?:a|ya)?(?: don| git)?"},
            {Tur.ILERI, "ilerle|(?:afis|afiste|afislerde) ilerle|ileri(?: git| gec)?|sonraki(?: afis| film| video)?|siradaki(?: afis| film| video)?|bir sonraki|sag(?:a)?(?: gec| git| kay)?"},
            {Tur.ONCEKI, "onceki(?: afis| film| video)?|bir onceki|sol(?:a)?(?: gec| git| kay)?|(?:afis|afiste) geri(?: gel| git)?|geri ilerle"},
            {Tur.ALT_SATIR, "alta gec|alta in|alt sira(?:ya gec)?|alttaki|bir alt(?:a)?|asagi gec"},
            {Tur.UST_SATIR, "uste gec|uste cik|ust sira(?:ya gec)?|ustteki|bir ust(?:e)?|yukari gec"},
            {Tur.SEC, "ac|sec|gir|tikla|tamam|(?:bunu|onu|sunu) (?:ac|sec)|(?:ac|sec) (?:bunu|onu)|(?:bu )?(?:filmi|videoyu|diziyi) (?:ac|sec)"},
            {Tur.OYNAT, "oynat|baslat|devam(?: et)?|(?:filmi|videoyu|diziyi) (?:oynat|baslat|devam ettir)"},
            {Tur.DURDUR, "durdur|duraklat|dur|(?:filmi|videoyu|diziyi) (?:durdur|duraklat)"},
            {Tur.GERI, "geri(?: gel| git| don)?"},
            {Tur.KAYDIR_ASAGI, "kaydir|asagi(?: kaydir| in)?|sayfayi kaydir|devamini goster"},
            {Tur.KAYDIR_YUKARI, "yukari(?: kaydir| cik)?"},
            {Tur.ILERI_SAR, "ileri (?:sar|al)|(?:biraz )?ileri sar"},
            {Tur.GERI_SAR, "geri (?:sar|al)|(?:biraz )?geri sar"},
            {Tur.SES_AC, "ses(?:i)? ac"},
            {Tur.SES_ARTIR, "ses(?:i)? (?:artir|arttir|yukselt)|daha yuksek"},
            {Tur.SES_AZALT, "ses(?:i)? (?:azalt|kis|dusur)|daha kisik"},
            {Tur.SES_KAPAT, "ses(?:i)? (?:kapat|kes)|sessiz|sessize al|sus"},
            {Tur.TAM_EKRAN, "tam ekran(?: yap| ac)?"},
            {Tur.KATEGORILER, "(?:kategori|kategoriler|kategorileri|turler|turleri)(?: ac| goster)?|kategorilere gir|menu(?:yu)? ac"},
    };

    private static final Pattern KATEGORI = Pattern.compile("^(.+?) (?:kategorisi(?:ni|ne)?|kategori(?:yi|ye)?|turu(?:nu|ne)?) (?:ac|gir|sec|goster)$");

    /** Başındaki ad ve dolgu sözcükleri atılmış sade cümle. */
    public static String yalin(String cumle) {
        String s = Komut.sade(cumle == null ? "" : cumle.trim().replaceAll("\\s+", " ").replaceAll("[!?,]+", "").replaceAll("\\.+$", ""));
        Matcher bas = Pattern.compile("^(?:(?:hey|tamam) )?" + Isim.desen() + "\\b ?").matcher(s);
        if (bas.find()) s = s.substring(bas.end());
        s = s.replaceFirst("^(?:(?:hadi|simdi|peki|lutfen) )+", "").replaceFirst("(?: (?:lutfen|artik|hemen))+$", "");
        return s;
    }

    /** Bir şey yazıldıktan sonra "git", "aç", "ara", "gönder" gibi gönderme sözü mü? */
    public static boolean gonderSozu(String cumle) {
        return yalin(cumle).matches("(?:hadi )?(?:git|ara|arat|gonder|gonderi|enter|ac|gir|tamam|ok|sec|tikla|calistir|baslat|ileri|ac bakalim|git bakalim|yolla)");
    }

    public static Istek coz(String cumle) {
        String ham = cumle == null ? "" : cumle.trim().replaceAll("\\s+", " ").replaceAll("[!?,]+", "").replaceAll("\\.+$", "");
        String s = Komut.sade(ham);
        Matcher bas = Pattern.compile("^(?:(?:hey|tamam) )?" + Isim.desen() + "\\b ?").matcher(s);
        if (bas.find()) {
            ham = ham.substring(bas.end());
            s = s.substring(bas.end());
        }
        Matcher dolgu = Pattern.compile("^(?:(?:hadi|simdi|peki|lutfen) )+").matcher(s);
        if (dolgu.find()) {
            ham = ham.substring(dolgu.end());
            s = s.substring(dolgu.end());
        }
        s = s.replaceFirst("(?: (?:lutfen|artik|hemen))+$", "");
        if (s.isEmpty()) return null;
        for (Object[] k : SOZLER) {
            if (s.matches((String) k[1])) return new Istek((Tur) k[0], "", s);
        }
        Matcher m = KATEGORI.matcher(s);
        if (m.find()) return new Istek(Tur.KATEGORI, ham.substring(0, m.end(1)), s);
        // Belirli saniye sarma: "30 saniye ileri sar", "on saniye geri", "bir dakika ileri al"
        m = SAR.matcher(s);
        if (m.find()) {
            int sn = sure(m.group(1) != null ? m.group(1) : m.group(4), m.group(2) != null ? m.group(2) : m.group(5));
            boolean ileri = (m.group(3) != null ? m.group(3) : m.group(6)).equals("ileri");
            if (sn > 0) return new Istek(ileri ? Tur.ILERI_SAR : Tur.GERI_SAR, "", s, sn);
        }
        // Numaralı ızgara ve koordinat ızgarası
        if (s.matches("(?:ekrani |butonlari |dugmeleri |her seyi )?numarala(?:ndir)?|numaralari goster|numara goster|numaralari ac|numarali mod")) return new Istek(Tur.NUM_AC, "", s);
        if (s.matches("(?:numaralari|numara|izgarayi|izgara|koordinatlari) (?:kapat|gizle|kaldir)|numaralandirmayi (?:kapat|bitir)")) return new Istek(Tur.NUM_KAPAT, "", s);
        if (s.matches("(?:koordinat )?izgara(?:yi)? (?:ac|goster)|koordinat izgarasi(?:ni)?(?: ac| goster)?|koordinatlari goster")) return new Istek(Tur.IZGARA_AC, "", s);
        m = IZGARA_DOKUN.matcher(s);
        if (m.find()) return new Istek(Tur.IZGARA_DOKUN, m.group(1).toUpperCase(java.util.Locale.ROOT) + m.group(2), s, Integer.parseInt(m.group(2)));
        m = NUM_YAZ.matcher(s);
        if (m.find()) {
            int n = numara(m.group(1));
            String o = orijinalKisim(ham, s, m.group(2));
            if (n > 0 && !o.isEmpty()) return new Istek(Tur.NUM_YAZ, o, s, n, m.group(3) != null);
        }
        m = NUM_DOKUN.matcher(s);
        if (m.find()) {
            int n = numara(m.group(1));
            if (n > 0) return new Istek(Tur.NUM_DOKUN, "", s, n);
        }
        int rn = gevsekNumara(s);
        if (rn > 0) return new Istek(Tur.NUM_DOKUN, "", s, rn);
        // Yazı kutusuna dokun, kutuya yaz (istenirse gönder), ikon/düğmeye bas
        if (s.matches(KUTU_SOZU)) return new Istek(Tur.KUTU, "", s);
        m = KUTUYA_YAZ.matcher(s);
        if (m.find()) {
            String o = orijinalKisim(ham, s, m.group(1));
            if (!o.isEmpty()) return new Istek(Tur.YAZ_KUTU, o, s, 0);
        }
        m = YAZ_GONDER.matcher(s);
        if (m.find()) {
            String o = orijinalKisim(ham, s, m.group(1));
            if (!o.isEmpty()) return new Istek(Tur.YAZ_KUTU, o, s, 1);
        }
        m = BAS.matcher(s);
        if (m.find()) return new Istek(Tur.BAS, m.group(1).trim(), s);
        // Uygulamanın içinde arama: "ara kedi videolari", "arama kutusuna kedi yaz", "kedi diye ara"
        m = ARAMA.matcher(s);
        if (m.find()) {
            String q = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
            // özgün yazım korunur: sade metnin kelime konumuna denk gelen kısmı ham cümleden alınır
            String orijinal = orijinalKisim(ham, s, q);
            if (!orijinal.isEmpty()) return new Istek(Tur.ARA, orijinal, s);
        }
        return null;
    }

    private static final String NUM = "(\\d{1,2}|bir|iki|uc|dort|bes|alti|yedi|sekiz|dokuz|on|on bir|on iki|on uc|on dort|on bes|on alti|on yedi|on sekiz|on dokuz|yirmi)";
    private static final Pattern NUM_DOKUN = Pattern.compile("^" + NUM + "\\W*(?:numara\\w*|[a-z]{1,6})?\\W*(?:ye |ya |e |a |ne |na )?(?:dokun|tikla|bas|ac|sec)$");
    private static final Pattern NUM_YAZ = Pattern.compile("^" + NUM + "\\W*(?:numara\\w*|[a-z]{1,6})?\\W*(?:kutusuna |kutuya |alana |yere )?(.{1,200}?) yaz(?: ve (git|gonder|ara|enter))?$");
    private static final Pattern IZGARA_DOKUN = Pattern.compile("^([a-f])\\W*(\\d{1,2})\\W*(?:ye |ya |e |a )?(?:dokun|tikla|bas)$");

    private static final String[] SAYI_SOZ = {"yirmi", "dokuz", "sekiz", "yedi", "alti", "bes", "dort", "uc", "iki", "bir", "on"};
    private static final int[] SAYI_DEG = {20, 9, 8, 7, 6, 5, 4, 3, 2, 1, 10};
    private static final String[] SIRA_SOZ = {"birinci", "ikinci", "ucuncu", "dorduncu", "besinci", "altinci", "yedinci", "sekizinci", "dokuzuncu", "onuncu"};

    /**
     * "2 ye dokun", "ikiye dokunsana", "ikinciye tıkla", "2 numaralıya bas" gibi ses tanımanın bozabildiği
     * numara sözlerini toleranslı çözer. Kısa cümle, bir sayı sözcüğü ve bir dokunma fiili aranır.
     */
    static int gevsekNumara(String s) {
        String[] t = s.split(" +");
        if (t.length < 2 || t.length > 5) return 0;
        if (s.matches(".*\\b(saniye|sn|dakika|dk|yaz|ara|kategori|alarm|hatirlat)\\b.*")) return 0;
        int sayi = 0;
        boolean fiil = false;
        for (String k : t) {
            if (k.matches("(dokun|tikla|bas|sec|ac|git|gir)\\w*")) {
                fiil = true;
                continue;
            }
            if (k.matches("(?:ye|ya|e|a|ne|na|nin|nun|numara\\w*|no|olan|lu|li|ki)")) continue;
            if (k.matches("\\d{1,2}[a-z]{0,6}")) {
                sayi = Integer.parseInt(k.replaceAll("[a-z]+$", ""));
                continue;
            }
            boolean bulundu = false;
            for (int i = 0; i < SIRA_SOZ.length && !bulundu; i++) {
                if (k.startsWith(SIRA_SOZ[i]) && k.length() - SIRA_SOZ[i].length() <= 3) {
                    sayi = i + 1;
                    bulundu = true;
                }
            }
            for (int i = 0; i < SAYI_SOZ.length && !bulundu; i++) {
                if (k.startsWith(SAYI_SOZ[i]) && k.length() - SAYI_SOZ[i].length() <= 4) {
                    sayi = SAYI_DEG[i];
                    bulundu = true;
                }
            }
            if (!bulundu) return 0;
        }
        return fiil && sayi > 0 ? sayi : 0;
    }

    static int numara(String t) {
        if (t == null) return 0;
        if (t.matches("\\d{1,2}")) return Integer.parseInt(t);
        String[] a = {"bir", "iki", "uc", "dort", "bes", "alti", "yedi", "sekiz", "dokuz", "on", "on bir", "on iki", "on uc", "on dort", "on bes", "on alti", "on yedi", "on sekiz", "on dokuz", "yirmi"};
        for (int i = 0; i < a.length; i++) if (a[i].equals(t)) return i + 1;
        return 0;
    }

    private static final String KUTU_SOZU = "(?:(?:yazi|metin|adres|arama|url|link|giris|mesaj)? ?(?:kutusuna|kutusu|cubuguna|cubugu|alanina|alani|satirina|satiri)|kutuya|yaziya) (?:dokun|tikla|bas|gir|odaklan|sec)|(?:adres|url|link|metin|yazi) gir|yazmaya basla";
    private static final Pattern KUTUYA_YAZ = Pattern.compile("^(?:(?:yazi |metin |adres )?kutuya|adrese|adres cubuguna|alana|yazi kutusuna|metin kutusuna) (.{1,200}?) yaz$");
    private static final Pattern YAZ_GONDER = Pattern.compile("^(.{1,200}?) yaz(?:ip| ve) (?:gonder|git|ara|enter(?:a bas)?|gonderi)$");
    private static final Pattern BAS = Pattern.compile("^(.{2,40}?) (?:butonuna|dugmesine|ikonuna|simgesine|tusuna|butonu|dugmesi|ikonu|simgesi|tusu) (?:bas|dokun|tikla)$");

    private static final String SAYI = "(\\d+|bir|iki|uc|dort|bes|alti|yedi|sekiz|dokuz|on|on bes|yirmi|otuz|kirk|kirk bes|elli|altmis)";
    private static final Pattern SAR = Pattern.compile("^(?:" + SAYI + " (saniye|sn|dakika|dk) (ileri|geri)(?: sar| al| git)?|(?:(?:" + SAYI + " (saniye|sn|dakika|dk)) )?(ileri|geri) (?:sar|al))$");
    private static final Pattern ARAMA = Pattern.compile("^(?:(?:burada |bunda |uygulamada |icinde )?ara (.{2,60})|(?:arama kutusuna|aramaya|arama cubuguna) (.{2,60}?) yaz(?: ve ara)?|(.{2,60}?) diye ara)$");

    private static String orijinalKisim(String ham, String sade, String q) {
        if (q == null) return "";
        int i = sade.indexOf(q);
        if (i < 0 || ham.length() != sade.length()) return q.trim();
        return ham.substring(i, i + q.length()).trim();
    }

    static int sure(String sayi, String birim) {
        if (sayi == null) return 0;
        int n;
        if (sayi.matches("\\d+")) n = Integer.parseInt(sayi);
        else {
            String[] adlar = {"bir", "iki", "uc", "dort", "bes", "alti", "yedi", "sekiz", "dokuz", "on", "on bes", "yirmi", "otuz", "kirk", "kirk bes", "elli", "altmis"};
            int[] deg = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 15, 20, 30, 40, 45, 50, 60};
            n = 0;
            for (int i = 0; i < adlar.length; i++) if (adlar[i].equals(sayi)) n = deg[i];
        }
        if (birim != null && (birim.equals("dakika") || birim.equals("dk"))) n *= 60;
        return Math.min(n, 600);
    }

    /**
     * Arkada dinlerken adı söylenmeden de kabul edilen söz mü? Film sesinden kolay karışacak
     * "tamam", "dur" gibi sözler ve moda sokan sözler sayılmaz.
     */
    public static boolean adsizOlur(Istek i) {
        return i != null && i.tur != Tur.BASLAT && i.tur != Tur.KATEGORI
                && i.tur != Tur.GERI && i.tur != Tur.ANA_EKRAN && i.tur != Tur.CIK && i.tur != Tur.ARA && i.tur != Tur.SES_KAPAT
                && !i.soz.matches("tamam|dur|gir|bitir|cik|devam|sag|sol|sessiz|sus");
    }

    /** Yeni vurgunun yeri; o yönde ekranda öğe kalmadıysa -1. simdiki -1 ise ilk öğe. */
    public static int tasi(List<Secim.Oge> l, int simdiki, Tur yon) {
        if (l.isEmpty()) return -1;
        if (simdiki < 0 || simdiki >= l.size()) return yon == Tur.ONCEKI || yon == Tur.UST_SATIR ? l.size() - 1 : 0;
        if (yon == Tur.ILERI) return simdiki + 1 < l.size() ? simdiki + 1 : -1;
        if (yon == Tur.ONCEKI) return simdiki - 1;
        Secim.Oge s = l.get(simdiki);
        boolean asagi = yon == Tur.ALT_SATIR;
        int iyi = -1;
        long puan = Long.MAX_VALUE;
        for (int i = 0; i < l.size(); i++) {
            Secim.Oge o = l.get(i);
            int fark = asagi ? o.ust - s.ust : s.ust - o.ust;
            if (fark < s.boy() / 2) continue;
            long p = fark * 10000L + Math.abs((o.sol + o.sag) - (s.sol + s.sag));
            if (p < puan) {
                puan = p;
                iyi = i;
            }
        }
        return iyi;
    }
}
