package com.guven.sahra;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.ArrayList;
import java.util.List;

/** Erişilebilirlik hizmeti. Yalnızca komut geldiğinde ekrana bakar; hiçbir şeyi kaydetmez. */
public class EkranService extends AccessibilityService {
    static EkranService acik;

    @Override
    protected void onServiceConnected() {
        acik = this;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        acik = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    private List<AccessibilityNodeInfo> dugumler() {
        List<AccessibilityNodeInfo> hepsi = new ArrayList<AccessibilityNodeInfo>();
        topla(getRootInActiveWindow(), hepsi, 0);
        return hepsi;
    }

    private void topla(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> hepsi, int derinlik) {
        if (n == null || derinlik > 40 || hepsi.size() > 600) return;
        if (n.isVisibleToUser()) hepsi.add(n);
        for (int i = 0; i < n.getChildCount(); i++) topla(n.getChild(i), hepsi, derinlik + 1);
    }

    private static String etiket(AccessibilityNodeInfo n) {
        CharSequence t = n.getText();
        if (t == null || t.length() == 0) t = n.getContentDescription();
        return t == null ? "" : t.toString().trim();
    }

    /** Ekrandaki yazılar. Şifre alanları atlanır. */
    String oku() {
        StringBuilder s = new StringBuilder();
        for (AccessibilityNodeInfo n : dugumler()) {
            if (n.isPassword()) continue;
            String t = etiket(n);
            if (!t.isEmpty() && s.indexOf(t) < 0) s.append(t).append(". ");
            if (s.length() > 1500) break;
        }
        return s.toString().trim();
    }

    boolean yaz(String metin) {
        AccessibilityNodeInfo n = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (n == null || !n.isEditable() || n.isPassword()) {
            // Odakta kutu yoksa ekrandaki en uygun kutuya odaklanılır
            n = kutuSec(true);
            if (n == null) return false;
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, metin);
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    /** tamAd true ise yalnızca adı birebir aynı olan öğeye dokunur. */
    boolean tikla(String ad, boolean tamAd) {
        String aranan = Komut.sade(ad);
        List<AccessibilityNodeInfo> hepsi = dugumler();
        for (int tur = 0; tur < (tamAd ? 1 : 2); tur++) {
            for (AccessibilityNodeInfo n : hepsi) {
                String t = Komut.sade(etiket(n));
                boolean uyar = tur == 0 ? t.equals(aranan) : t.contains(aranan);
                if (!uyar || n.isEditable()) continue;
                for (AccessibilityNodeInfo p = n; p != null; p = p.getParent()) {
                    if (p.isClickable()) return p.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                }
            }
        }
        return false;
    }

    /** Öndeki uygulamanın penceresi. O an Sahra'nın yüzen penceresi etkinse arkadaki uygulama aranır. */
    private AccessibilityNodeInfo hedefKok() {
        AccessibilityNodeInfo kok = getRootInActiveWindow();
        if (kok != null && !getPackageName().contentEquals(String.valueOf(kok.getPackageName()))) return kok;
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo k = w.getRoot();
            if (k != null) return k;
        }
        return kok;
    }

    /** Seçim yapılacak uygulamanın paket adı; bilinmiyorsa boş. */
    String hedefPaket() {
        AccessibilityNodeInfo kok = hedefKok();
        return kok == null || kok.getPackageName() == null ? "" : kok.getPackageName().toString();
    }

    /** Ekranda görünen dokunulabilir öğeler. nodlar ve ogeler aynı sıradadır. */
    void secilebilirler(List<AccessibilityNodeInfo> nodlar, List<Secim.Oge> ogeler) {
        secimTopla(hedefKok(), nodlar, ogeler, 0, new int[]{0});
    }

    private void secimTopla(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> nodlar, List<Secim.Oge> ogeler,
                            int derinlik, int[] sayac) {
        // Web sayfalarının ağacı derindir
        if (n == null || derinlik > 90 || sayac[0]++ > 4000) return;
        // Tarayıcının kendi araç çubuğu seçime katılmaz
        if (n.isVisibleToUser() && n.isClickable() && !n.isEditable() && !n.isPassword()
                && !String.valueOf(n.getViewIdResourceName()).startsWith("com.android.chrome:id/")) {
            StringBuilder ad = new StringBuilder(etiket(n));
            altYazi(n, ad, 0);
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            nodlar.add(n);
            ogeler.add(new Secim.Oge(ad.toString().trim(), r.left, r.top, r.right, r.bottom, gorselVar(n, 0)));
        }
        for (int i = 0; i < n.getChildCount(); i++) secimTopla(n.getChild(i), nodlar, ogeler, derinlik + 1, sayac);
    }

    private static boolean gorselVar(AccessibilityNodeInfo n, int derinlik) {
        if (String.valueOf(n.getClassName()).endsWith("Image") || String.valueOf(n.getClassName()).endsWith("ImageView")) return true;
        for (int i = 0; i < n.getChildCount() && derinlik < 5; i++) {
            AccessibilityNodeInfo a = n.getChild(i);
            if (a != null && gorselVar(a, derinlik + 1)) return true;
        }
        return false;
    }

    /** Öğeye dokunur; öğe tıklamayı kabul etmezse ortasına parmak dokunuşu yapar. */
    boolean dokun(AccessibilityNodeInfo n) {
        if (n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (r.isEmpty() || r.centerX() < 0 || r.centerY() < 0) return false;
        Path yol = new Path();
        yol.moveTo(r.centerX(), r.centerY());
        return dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(yol, 0, 60)).build(), null, null);
    }

    /** Öndeki sayfadaki bağlantılar, sayfa sırasıyla: {adres, görünen ad}. Adresi Chrome verir. */
    List<String[]> baglantilar() {
        List<String[]> l = new ArrayList<String[]>();
        baglantiTopla(getRootInActiveWindow(), l, 0, new int[]{0});
        return l;
    }

    private void baglantiTopla(AccessibilityNodeInfo n, List<String[]> l, int derinlik, int[] sayac) {
        // Sonuç sayfalarının ağacı derindir; ekran dışında kalan bağlantılar da alınır
        if (n == null || derinlik > 90 || sayac[0]++ > 4000) return;
        Bundle ek = n.getExtras();
        CharSequence adres = ek == null ? null : ek.getCharSequence("AccessibilityNodeInfo.targetUrl");
        if (adres != null && adres.length() > 0) {
            StringBuilder ad = new StringBuilder(etiket(n));
            altYazi(n, ad, 0);
            l.add(new String[]{adres.toString(), ad.toString().trim()});
        }
        for (int i = 0; i < n.getChildCount(); i++) baglantiTopla(n.getChild(i), l, derinlik + 1, sayac);
    }

    private void altYazi(AccessibilityNodeInfo n, StringBuilder s, int derinlik) {
        for (int i = 0; i < n.getChildCount() && derinlik < 6 && s.length() < 200; i++) {
            AccessibilityNodeInfo a = n.getChild(i);
            if (a == null || a.isPassword()) continue;
            String t = etiket(a);
            if (!t.isEmpty()) s.append(' ').append(t);
            altYazi(a, s, derinlik + 1);
        }
    }

    /** Chrome'un adres çubuğundaki yazı; görünmüyorsa boş. */
    String adresCubugu() {
        AccessibilityNodeInfo kok = getRootInActiveWindow();
        if (kok == null) return "";
        for (AccessibilityNodeInfo n : kok.findAccessibilityNodeInfosByViewId("com.android.chrome:id/url_bar")) {
            return etiket(n);
        }
        return "";
    }

    /** Öndeki uygulamanın paket adı; bilinmiyorsa boş. */
    String ondeki() {
        AccessibilityNodeInfo kok = getRootInActiveWindow();
        return kok == null || kok.getPackageName() == null ? "" : kok.getPackageName().toString();
    }

    /** Ekranda görünen yazı kutuları. nodlar ve kutular aynı sıradadır; kutu içerikleri okunup saklanmaz. */
    void formKutulari(List<AccessibilityNodeInfo> nodlar, List<Form.Kutu> kutular) {
        kutuTopla(getRootInActiveWindow(), nodlar, kutular, new String[]{""}, 0, new int[]{0});
    }

    private void kutuTopla(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> nodlar, List<Form.Kutu> kutular,
                           String[] onceki, int derinlik, int[] sayac) {
        if (n == null || derinlik > 90 || sayac[0]++ > 4000) return;
        if (n.isEditable()) {
            // Gizli kutular ve tarayıcının adres çubuğu doldurulmaz
            String kimlik = String.valueOf(n.getViewIdResourceName());
            if (n.isVisibleToUser() && !kimlik.startsWith("com.android.chrome:id/")) {
                boolean ipucuGorunuyor = Build.VERSION.SDK_INT >= 26 && n.isShowingHintText();
                CharSequence yazi = n.getText();
                String ipucu = (Build.VERSION.SDK_INT >= 26 ? bosluklu(n.getHintText()) : "")
                        + bosluklu(n.getContentDescription()) + bosluklu(n.getViewIdResourceName() == null ? null
                        : n.getViewIdResourceName().replaceFirst("^.*:id/", ""))
                        + bosluklu(n.getExtras().getCharSequence("AccessibilityNodeInfo.hint"))
                        + bosluklu(n.getLabeledBy() == null ? null : etiket(n.getLabeledBy()));
                nodlar.add(n);
                kutular.add(new Form.Kutu(ipucu, onceki[0], n.isPassword(),
                        ipucuGorunuyor || yazi == null || yazi.length() == 0));
            }
            onceki[0] = "";
            return;
        }
        String t = etiket(n);
        if (!t.isEmpty() && t.length() < 60 && n.isVisibleToUser()) onceki[0] = t;
        for (int i = 0; i < n.getChildCount(); i++) kutuTopla(n.getChild(i), nodlar, kutular, onceki, derinlik + 1, sayac);
    }

    private static String bosluklu(CharSequence s) {
        return s == null || s.length() == 0 ? "" : s + " ";
    }

    boolean doldur(AccessibilityNodeInfo n, String deger) {
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, deger);
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    /** Odaktaki yazı kutusu; yoksa null. */
    AccessibilityNodeInfo odakKutusu() {
        AccessibilityNodeInfo n = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        return n != null && n.isEditable() ? n : null;
    }

    /** Ekranın bir taramasının özeti. */
    static final class Tarama {
        String paket = "", uygulama = "", amac = "";
        final List<String> dugmeler = new ArrayList<String>();
        final List<String> kutular = new ArrayList<String>();
        int dikey, yatay, yaziKutusu, anahtar;
    }

    /** Öndeki uygulamayı tarar. Şifre alanları, yazı kutusu içerikleri ve hassas uygulamalar okunmaz; Sahra'nın kendisi atlanır. */
    Tarama tara() {
        AccessibilityNodeInfo kok = hedefKok();
        if (kok == null || kok.getPackageName() == null) return null;
        Tarama t = new Tarama();
        t.paket = kok.getPackageName().toString();
        if (t.paket.equals(getPackageName())) return null;
        try {
            android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(t.paket, 0);
            t.uygulama = String.valueOf(getPackageManager().getApplicationLabel(ai));
            t.amac = Analiz.amac(ai.category, t.paket);
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            t.amac = Analiz.amac(-1, t.paket);
        }
        if (Analiz.hassasPaket(t.paket)) return t;
        taraDugum(kok, t, 0, new int[]{0});
        t.dugmeler.clear();
        t.dugmeler.addAll(Analiz.yinelemesiz(adlar));
        adlar.clear();
        return t;
    }

    private final List<String> adlar = new ArrayList<String>();

    /** Dokunulabilir mi: tıklanabilir işaretli, tıklama eylemi olan ya da açma-kapama düğmesi. */
    private static boolean etkilesimli(AccessibilityNodeInfo n) {
        if (n.isClickable() || n.isCheckable()) return true;
        for (AccessibilityNodeInfo.AccessibilityAction a : n.getActionList()) {
            if (a.getId() == AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK.getId()) return true;
        }
        return false;
    }

    /** Adı olmayan simge düğmesine ekrandaki yerinden ad verir: "simge sağ üst". Devasa kapsayıcılar atlanır. */
    private String simgeAdi(AccessibilityNodeInfo n) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (r.isEmpty() || (long) r.width() * r.height() > (long) m.widthPixels * m.heightPixels / 5) return "";
        float dp = m.density;
        if (r.width() < 16 * dp || r.height() < 16 * dp) return "";
        float x = r.centerX() / (float) m.widthPixels, y = r.centerY() / (float) m.heightPixels;
        String yatay = x < 0.34f ? "sol" : x > 0.66f ? "sağ" : "orta";
        String dikey = y < 0.2f ? "üst" : y > 0.8f ? "alt" : "orta";
        return "simge " + (yatay.equals("orta") && dikey.equals("orta") ? "orta" : yatay + " " + dikey);
    }

    private void taraDugum(AccessibilityNodeInfo n, Tarama t, int derinlik, int[] sayac) {
        if (n == null || derinlik > 90 || sayac[0]++ > 4000 || !n.isVisibleToUser()) return;
        if (n.isPassword()) return;
        if (n.isEditable()) {
            t.yaziKutusu++;
            if (t.kutular.size() < 6) {
                String ip = (Build.VERSION.SDK_INT >= 26 && n.getHintText() != null ? n.getHintText().toString() : "");
                if (ip.isEmpty() && n.getContentDescription() != null) ip = n.getContentDescription().toString();
                if (ip.isEmpty()) ip = Analiz.adVeId("", n.getViewIdResourceName());
                Rect kr = new Rect();
                n.getBoundsInScreen(kr);
                DisplayMetrics km = getResources().getDisplayMetrics();
                String yer = kr.centerY() < km.heightPixels * 0.3f ? "üstte" : kr.centerY() > km.heightPixels * 0.7f ? "altta" : "ortada";
                t.kutular.add((ip.isEmpty() || ip.length() > 30 ? "yazı kutusu" : ip) + " (" + yer + ")");
            }
        } else if (n.isCheckable()) t.anahtar++;
        boolean dikey = false, yatay = false;
        for (AccessibilityNodeInfo.AccessibilityAction a : n.getActionList()) {
            int id = a.getId();
            dikey |= id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()
                    || id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId();
            yatay |= id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.getId()
                    || id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.getId();
        }
        if (dikey) t.dikey++;
        else if (yatay) t.yatay++;
        if (etkilesimli(n) && !n.isEditable()
                && !String.valueOf(n.getViewIdResourceName()).startsWith("com.android.chrome:id/toolbar_container")) {
            StringBuilder ad = new StringBuilder(etiket(n));
            if (ad.length() == 0) altYazi(n, ad, 0);
            String s = Analiz.adVeId(ad.toString(), n.getViewIdResourceName());
            if (s.isEmpty()) s = simgeAdi(n);
            if (!s.isEmpty()) adlar.add(s.length() > 60 ? s.substring(0, 60) : s);
        }
        for (int i = 0; i < n.getChildCount(); i++) taraDugum(n.getChild(i), t, derinlik + 1, sayac);
    }

    /** En büyük, dikey kaydırılabilen görünür alan; yoksa herhangi bir kaydırılabilir alan; yoksa null. */
    private AccessibilityNodeInfo kaydirilan(AccessibilityNodeInfo n, boolean dikeyIste, int derinlik, int[] sayac) {
        if (n == null || derinlik > 90 || sayac[0]++ > 4000 || !n.isVisibleToUser()) return null;
        AccessibilityNodeInfo en = null;
        long enAlan = 0;
        if (n.isScrollable()) {
            boolean dikey = false;
            for (AccessibilityNodeInfo.AccessibilityAction a : n.getActionList()) {
                dikey |= a.getId() == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.getId()
                        || a.getId() == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.getId();
            }
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (dikey == dikeyIste) {
                en = n;
                enAlan = (long) r.width() * r.height();
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo a = kaydirilan(n.getChild(i), dikeyIste, derinlik + 1, sayac);
            if (a == null) continue;
            Rect r = new Rect();
            a.getBoundsInScreen(r);
            if ((long) r.width() * r.height() > enAlan) {
                en = a;
                enAlan = (long) r.width() * r.height();
            }
        }
        return en;
    }

    /**
     * Uygulamanın kendi kaydırma eylemiyle kaydırır; olmazsa kaydırılan alanın içinde parmak hareketi yapar.
     * Hangi yolun o uygulamada işlediği hatırlanır. Dönen değer: "eylem" ya da "hareket".
     */
    String kaydir(boolean asagi) {
        AccessibilityNodeInfo kok = hedefKok();
        String paket = kok == null || kok.getPackageName() == null ? "" : kok.getPackageName().toString();
        AccessibilityNodeInfo alan = kok == null ? null : kaydirilan(kok, true, 0, new int[]{0});
        if (alan == null && kok != null) alan = kaydirilan(kok, false, 0, new int[]{0});
        boolean hareketTercih = UygulamaBilgisi.kaydirmaYolu(this, paket).equals("hareket");
        if (alan != null && !hareketTercih) {
            boolean oldu = alan.performAction((asagi ? AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN
                    : AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP).getId());
            if (!oldu) oldu = alan.performAction(asagi ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
            UygulamaBilgisi.kaydirmaSonucu(this, paket, "eylem", oldu);
            if (oldu) return "eylem";
        }
        DisplayMetrics m = getResources().getDisplayMetrics();
        Rect r = new Rect(0, 0, m.widthPixels, m.heightPixels);
        if (alan != null) {
            Rect a = new Rect();
            alan.getBoundsInScreen(a);
            if (a.height() > m.heightPixels / 4) r = a;
        }
        Path yol = new Path();
        yol.moveTo(r.centerX(), r.top + r.height() * (asagi ? 0.78f : 0.22f));
        yol.lineTo(r.centerX(), r.top + r.height() * (asagi ? 0.22f : 0.78f));
        dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(yol, 0, 350)).build(), null, null);
        // Eylem denenip işlemediyse (liste başta ya da sonda olabilir) hafızadaki yol değiştirilmez
        if (alan == null) UygulamaBilgisi.kaydirmaSonucu(this, paket, "hareket", true);
        return "hareket";
    }

    interface Sonuc {
        void bitti(String mesaj);
    }

    private static boolean aramaGibi(String t) {
        String a = Komut.sade(t == null ? "" : t);
        return a.matches(".*\\b(ara|arama|search|ara butonu)\\b.*") && !a.contains("sesli") && !a.contains("voice");
    }

    private static String kimlikAdi(AccessibilityNodeInfo n) {
        String k = n.getViewIdResourceName();
        return k == null ? "" : k.replaceFirst("^.*:id/", "").toLowerCase(java.util.Locale.ROOT);
    }

    private boolean urlDahil;

    private AccessibilityNodeInfo aramaKutusu() {
        return kutuSec(false);
    }

    /** Odaktaki kutu; yoksa arama gibi görünen, o da yoksa en üstteki görünür kutu. urlDahil: tarayıcı adres çubuğu da sayılır. */
    AccessibilityNodeInfo kutuSec(boolean urlle) {
        AccessibilityNodeInfo kok = hedefKok();
        urlDahil = urlle;
        List<AccessibilityNodeInfo> l = new ArrayList<AccessibilityNodeInfo>();
        kutuBul(kok, l, 0, new int[]{0});
        for (AccessibilityNodeInfo n : l) {
            if (n.isFocused()) return n;
        }
        AccessibilityNodeInfo ilk = null;
        for (AccessibilityNodeInfo n : l) {
            String ipucu = Build.VERSION.SDK_INT >= 26 ? String.valueOf(n.getHintText()) : "";
            if (aramaGibi(ipucu) || aramaGibi(etiket(n)) || kimlikAdi(n).contains("search") || kimlikAdi(n).contains("query")) return n;
            if (ilk == null) ilk = n;
        }
        return ilk;
    }

    private void kutuBul(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> l, int derinlik, int[] sayac) {
        if (n == null || derinlik > 90 || sayac[0]++ > 4000) return;
        if (n.isEditable() && n.isVisibleToUser() && !n.isPassword()
                && (urlDahil || !String.valueOf(n.getViewIdResourceName()).startsWith("com.android.chrome:id/url_bar"))) l.add(n);
        for (int i = 0; i < n.getChildCount(); i++) kutuBul(n.getChild(i), l, derinlik + 1, sayac);
    }

    private AccessibilityNodeInfo aramaDugmesi(boolean gonder) {
        AccessibilityNodeInfo kok = hedefKok();
        List<AccessibilityNodeInfo> hepsi = new ArrayList<AccessibilityNodeInfo>();
        topla(kok, hepsi, 0);
        for (AccessibilityNodeInfo n : hepsi) {
            if (n.isEditable() || n.isPassword()) continue;
            String t = etiket(n);
            String kimlik = kimlikAdi(n);
            boolean uyar = aramaGibi(t) || kimlik.contains("search") && !kimlik.contains("voice") && !kimlik.contains("mic");
            if (gonder) uyar |= Komut.sade(t).matches("(?:git|go|ara|search|gonder|tamam)");
            if (!uyar) continue;
            for (AccessibilityNodeInfo p = n; p != null; p = p.getParent()) {
                if (etkilesimli(p)) return p;
            }
        }
        return null;
    }

    /** Uygulamanın kendi arama kutusuna yazıp aratır. Sonuç, ana iş parçacığında bildirilir. */
    void icindeAra(final String sorgu, final Sonuc sonuc) {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        AccessibilityNodeInfo kutu = aramaKutusu();
        if (kutu != null) {
            yazVeGonder(kutu, sorgu, sonuc, h);
            return;
        }
        final AccessibilityNodeInfo d = aramaDugmesi(false);
        if (d == null) {
            sonuc.bitti("Bu ekranda arama kutusu ya da arama düğmesi bulamadım.");
            return;
        }
        dokun(d);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                AccessibilityNodeInfo k = aramaKutusu();
                if (k == null) sonuc.bitti("Arama düğmesine dokundum ama yazı kutusu açılmadı.");
                else yazVeGonder(k, sorgu, sonuc, h);
            }
        }, 900);
    }

    /** Verilen kutuya yazıp gönderir (kutu önceden bulunmuş olmalı). */
    void kutuyaYaz(AccessibilityNodeInfo kutu, String metin, Sonuc sonuc) {
        yazVeGonder(kutu, metin, sonuc, new android.os.Handler(android.os.Looper.getMainLooper()));
    }

    private void yazVeGonder(final AccessibilityNodeInfo kutu, final String sorgu, final Sonuc sonuc, final android.os.Handler h) {
        kutu.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        kutu.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                boolean yazildi = doldur(kutu, sorgu);
                if (!yazildi) {
                    sonuc.bitti("Arama kutusuna yazamadım.");
                    return;
                }
                h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        boolean gitti = false;
                        if (Build.VERSION.SDK_INT >= 30) {
                            gitti = kutu.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
                        }
                        if (!gitti) {
                            AccessibilityNodeInfo d = aramaDugmesi(true);
                            if (d != null) gitti = dokun(d);
                        }
                        if (!gitti) gitti = gonderIkonu(kutu);
                        sonuc.bitti(gitti ? "" : "Yazdım ama arama tuşuna basamadım; klavyedeki ara tuşuna basın.");
                    }
                }, 500);
            }
        }, 450);
    }

    /** Video alanının iki yanına art arda dokunarak ileri ya da geri sarar (çift dokunuş = 10 sn). */
    boolean saniyeSar(boolean ileri, int saniye) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        AccessibilityNodeInfo kok = hedefKok();
        Rect r = new Rect(0, 0, m.widthPixels, m.heightPixels);
        Rect video = kok == null ? null : videoAlani(kok, 0, new int[]{0});
        if (video != null) r = video;
        else if (m.heightPixels > m.widthPixels) r = new Rect(0, (int) (m.heightPixels * 0.12), m.widthPixels, (int) (m.heightPixels * 0.38));
        float x = r.left + r.width() * (ileri ? 0.82f : 0.18f);
        float y = r.centerY();
        int sayi = Math.max(1, Math.min(8, Math.round(saniye / 10f)));
        GestureDescription.Builder b = new GestureDescription.Builder();
        long t = 0;
        for (int i = 0; i < sayi + 1 && i < 9; i++) {
            Path yol = new Path();
            yol.moveTo(x, y);
            b.addStroke(new GestureDescription.StrokeDescription(yol, t, 40));
            t += i == 0 ? 90 : 260;
        }
        return dispatchGesture(b.build(), null, null);
    }

    private Rect videoAlani(AccessibilityNodeInfo n, int derinlik, int[] sayac) {
        if (n == null || derinlik > 90 || sayac[0]++ > 4000) return null;
        String sinif = String.valueOf(n.getClassName());
        String kimlik = kimlikAdi(n);
        if (n.isVisibleToUser() && (sinif.contains("SurfaceView") || sinif.contains("TextureView") || sinif.contains("PlayerView")
                || kimlik.contains("player") || kimlik.contains("video") && !kimlik.contains("list"))) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            DisplayMetrics m = getResources().getDisplayMetrics();
            if (r.width() > m.widthPixels / 2 && r.height() > m.heightPixels / 8) return r;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            Rect r = videoAlani(n.getChild(i), derinlik + 1, sayac);
            if (r != null) return r;
        }
        return null;
    }

    /** Alanın yanındaki gönder/git/ara ikonuna basar: önce adlı düğme, sonra klavye tuşu, sonra aynı satırda sağdaki ikon. */
    boolean gonderIkonu(AccessibilityNodeInfo kutu) {
        AccessibilityNodeInfo d = aramaDugmesi(true);
        if (d != null && dokun(d)) return true;
        if (kutu == null) kutu = kutuSec(true);
        if (kutu == null) return false;
        String paket = hedefPaket();
        DisplayMetrics dm = getResources().getDisplayMetrics();
        // Bu uygulamada daha önce bulunan gönder ikonu
        String[] bilinen = UygulamaBilgisi.gonderBilgi(this, paket);
        if (bilinen != null) {
            if (!bilinen[0].isEmpty()) {
                for (AccessibilityNodeInfo n : hedefKok().findAccessibilityNodeInfosByViewId(bilinen[0])) {
                    if (n.isVisibleToUser() && dokun(n)) return true;
                }
            }
            Path yol = new Path();
            yol.moveTo(Float.parseFloat(bilinen[1]) * dm.widthPixels, Float.parseFloat(bilinen[2]) * dm.heightPixels);
            if (dispatchGesture(new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(yol, 0, 60)).build(), null, null)) return true;
        }
        Rect k = new Rect();
        kutu.getBoundsInScreen(k);
        DisplayMetrics m = getResources().getDisplayMetrics();
        List<AccessibilityNodeInfo> hepsi = new ArrayList<AccessibilityNodeInfo>();
        topla(hedefKok(), hepsi, 0);
        AccessibilityNodeInfo en = null;
        int enMesafe = Integer.MAX_VALUE;
        for (AccessibilityNodeInfo n : hepsi) {
            if (n == kutu || n.isEditable() || !etkilesimli(n)) continue;
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.isEmpty() || r.width() > m.widthPixels / 3) continue;
            // aynı satırda ve kutunun sağında (kutuya biraz taşabilir)
            boolean satir = r.centerY() >= k.top - k.height() / 2 && r.centerY() <= k.bottom + k.height() / 2;
            if (!satir || r.centerX() < k.right - (int) (24 * m.density)) continue;
            int mesafe = r.left - k.right;
            if (Math.abs(mesafe) < enMesafe) {
                enMesafe = Math.abs(mesafe);
                en = n;
            }
        }
        if (en != null) {
            boolean oldu = dokun(en);
            if (oldu) {
                Rect r = new Rect();
                en.getBoundsInScreen(r);
                UygulamaBilgisi.gonderOgren(this, paket, en.getViewIdResourceName() == null ? "" : en.getViewIdResourceName(),
                        r.centerX() / (float) dm.widthPixels, r.centerY() / (float) dm.heightPixels);
                return true;
            }
        }
        // satırda ikon yoksa klavyenin gönder tuşu
        return Build.VERSION.SDK_INT >= 30
                && kutu.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId());
    }

    /** "Gönder", "git", "ok" gibi sözlerle ya da "sağ üst" gibi yerle simge düğmesine basar. Bulamazsa false. */
    boolean dugmeyeBas(String ad) {
        String a = Komut.sade(ad).trim();
        if (a.matches("(?:gonder|git|ok|ara|arama|enter|tamam|ileri|go|search|send|sagdaki|yandaki|sagdaki ok|saga)")) {
            if (a.matches("gonder|send") && tikla("Gönder", true)) return true;
            return gonderIkonu(kutuSec(true));
        }
        if (tikla(ad, false)) return true;
        // yerle: "sağ üst", "sol alt", "orta"
        boolean sag = a.contains("sag"), sol = a.contains("sol"), ust = a.contains("ust"), alt = a.contains("alt") && !a.contains("alta");
        if (sag || sol || ust || alt || a.contains("orta")) {
            String yatay = sag ? "sağ" : sol ? "sol" : "orta";
            String dikey = ust ? "üst" : alt ? "alt" : "orta";
            String aranan = "simge " + (yatay.equals("orta") && dikey.equals("orta") ? "orta" : yatay + " " + dikey);
            List<AccessibilityNodeInfo> hepsi = new ArrayList<AccessibilityNodeInfo>();
            topla(hedefKok(), hepsi, 0);
            for (AccessibilityNodeInfo n : hepsi) {
                if (n.isEditable() || !etkilesimli(n) || !etiket(n).isEmpty()) continue;
                if (simgeAdi(n).equals(aranan) && dokun(n)) return true;
            }
        }
        return false;
    }

    /** Numaralı ızgara için ekrandaki dokunulabilir ve yazılabilir öğe. */
    static final class Oge {
        Rect r = new Rect();
        AccessibilityNodeInfo n;
        String ad = "";
        boolean kutu;
    }

    /** Öndeki uygulamanın dokunulabilir ve yazılabilir öğeleri, yukarıdan aşağıya. Şifre alanları alınmaz. */
    List<Oge> ogeleriTara() {
        List<AccessibilityNodeInfo> hepsi = new ArrayList<AccessibilityNodeInfo>();
        topla(hedefKok(), hepsi, 0);
        DisplayMetrics m = getResources().getDisplayMetrics();
        List<Oge> sonuc = new ArrayList<Oge>();
        for (AccessibilityNodeInfo n : hepsi) {
            boolean kutu = n.isEditable();
            if (n.isPassword() || (!kutu && !etkilesimli(n))) continue;
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.isEmpty() || r.width() < 12 * m.density || r.height() < 12 * m.density) continue;
            if (!kutu && (long) r.width() * r.height() > (long) m.widthPixels * m.heightPixels * 6 / 10) continue;
            boolean tekrar = false;
            for (Oge o : sonuc) {
                if (o.r.equals(r)) {
                    tekrar = true;
                    break;
                }
            }
            if (tekrar) continue;
            Oge o = new Oge();
            o.r = r;
            o.n = n;
            o.kutu = kutu;
            StringBuilder ad = new StringBuilder(kutu ? "" : etiket(n));
            if (!kutu && ad.length() == 0) altYazi(n, ad, 0);
            String a = ad.toString();
            if (kutu) {
                a = Build.VERSION.SDK_INT >= 26 && n.getHintText() != null ? n.getHintText().toString() : "";
                if (a.isEmpty() && n.getContentDescription() != null) a = n.getContentDescription().toString();
                a = (a.isEmpty() ? "" : a + " ") + "yazı kutusu";
            }
            if (a.isEmpty()) a = Analiz.adVeId("", n.getViewIdResourceName());
            if (a.isEmpty()) a = simgeAdi(n);
            if (a.isEmpty()) a = "simge";
            o.ad = a.length() > 28 ? a.substring(0, 28) : a;
            sonuc.add(o);
            if (sonuc.size() >= 60) break;
        }
        final int dilim = (int) (24 * m.density);
        java.util.Collections.sort(sonuc, new java.util.Comparator<Oge>() {
            @Override
            public int compare(Oge a, Oge b) {
                int x = a.r.top / dilim - b.r.top / dilim;
                return x != 0 ? x : a.r.left - b.r.left;
            }
        });
        return sonuc;
    }

    /** Ekrandaki bir noktaya dokunur. */
    boolean noktayaDokun(float x, float y) {
        Path yol = new Path();
        yol.moveTo(x, y);
        return dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(yol, 0, 60)).build(), null, null);
    }
}
