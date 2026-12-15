package com.guven.sahra;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.pm.ResolveInfo;
import android.provider.Browser;
import android.speech.tts.Voice;
import android.text.TextUtils;
import android.content.Intent;
import android.media.session.PlaybackState;
import android.media.session.MediaSessionManager;
import android.media.session.MediaController;
import android.media.MediaMetadata;
import android.media.AudioManager;
import android.content.Context;
import java.util.Map;
import android.view.KeyEvent;
import android.graphics.Rect;
import android.accessibilityservice.AccessibilityService;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.view.accessibility.AccessibilityNodeInfo;
import android.app.KeyguardManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Yüzen robot, ses tanıma ve konuşma. Çalışırken bildirimi görünür. */
public class SahraService extends Service {
    static final String KOMUT = "komut";
    static final String YENILE = "yenile";
    static final String DURDUR = "durdur";
    static final String SES_DENE = "ses_dene";
    static final String EFEKT_DENE = "efekt_dene";
    static final String SES_SIRADAKI = "ses_siradaki";
    static final String NET_SES_DENE = "net_ses_dene";
    static final String DINLE = "dinle";
    static final String DINLEME_DEGISTIR = "dinlemeDegistir";
    static final String SOR_VE_YAP = "sor_ve_yap";
    static boolean calisiyor;

    private final Handler ana = new Handler(Looper.getMainLooper());
    private WindowManager pencereler;
    private FrameLayout balon;
    private WebView web;
    private TextView yazi;
    private BalonCizim balonCizim;
    private BilgiPenceresi pencere;
    private Efekt efekt;
    private int yaziSirasi;
    private String sayfaAdresi;
    private boolean tepkiKonusuyor;
    private String sonTepki = "";
    private long sonSozZamani;
    private long sonEfekt = System.currentTimeMillis() - 24 * 60 * 60 * 1000;
    private boolean yenileniyor;

    /** Boştayken sıradaki bilgiyi robotun gözlerinde kaydırır. */
    private final Runnable panoTuru = new Runnable() {
        @Override
        public void run() {
            ana.removeCallbacks(this);
            ana.postDelayed(this, 14000);
            if (!bosta()) return;
            veriYenile();
            if (!Pano.acik(SahraService.this, "yaziAcik")) return;
            long simdi = System.currentTimeMillis();
            int siklik = Ayar.al(SahraService.this).getInt("sozSiklik", 1);
            List<String> l = Pano.yazilar(SahraService.this, simdi - sonSozZamani >= Sozler.aralik(siklik));
            if (!l.isEmpty()) {
                // zamanı gelen söz beklemez; arada diğer bilgiler sırayla döner
                String s = l.contains(Pano.SOZ_YERI) ? Pano.SOZ_YERI : l.get(yaziSirasi++ % l.size());
                if (s.equals(Pano.SOZ_YERI)) {
                    s = Pano.soz(SahraService.this, Sozler.GOZ_SINIRI);
                    sonSozZamani = simdi;
                }
                // uzun yazı yarıda kesilmesin diye sonraki tur geciktirilir
                ana.removeCallbacks(this);
                ana.postDelayed(this, Math.max(14000, 5000 + s.length() * 290L));
                web.evaluateJavascript("window.robotYazi&&robotYazi(" + JSONObject.quote(s) + ")", null);
            }
        }
    };

    /** Belirlenen aralıkla havaya uyan ekran efektini oynatır. */
    private final Runnable efektTuru = new Runnable() {
        @Override
        public void run() {
            ana.postDelayed(this, 30000);
            long aralik = Ayar.al(SahraService.this).getInt("efektDakika", 5) * 60000L;
            if (!bosta() || !Pano.acik(SahraService.this, "efektAcik") || pencere.acik()
                    || System.currentTimeMillis() - sonEfekt < aralik) return;
            String tur = Pano.havaEfekti(SahraService.this);
            if (!tur.isEmpty() && muzikSarki.isEmpty()) efektOynat(tur);
        }
    };

    private final Runnable efektBitir = new Runnable() {
        @Override
        public void run() {
            efektKaldir();
        }
    };

    /** "Komik söz söyle" gibi istekler; anahtarı kapalı olsa da adıyla istenen kategori okunur. */
    private String kategoriSozu(String ad) {
        if (!SozDepo.var(this)) return "Önce Boştayken gözlerde yazı bölümünden söz dosyasını yükleyin.";
        int kat = Sozler.kategoriBul(SozDepo.al(this).kategoriler, ad);
        String s = kat < 0 ? null : SozDepo.sec(this, java.util.Collections.singleton(kat), Sozler.EN_UZUN);
        return s == null ? "Dosyada bu kategoride söz bulamadım." : Ayar.hitap(this) + ". " + s;
    }

    private boolean bosta() {
        return !konusuyor && !(dinliyor && (elleDinleme || uyandi))
                && getSystemService(PowerManager.class).isInteractive();
    }

    private void veriYenile() {
        if (yenileniyor || !cevrimici()) return;
        yenileniyor = true;
        new Thread() {
            @Override
            public void run() {
                Pano.yenile(SahraService.this);
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        yenileniyor = false;
                    }
                });
            }
        }.start();
    }

    private void efektOynat(String tur) {
        efektKaldir();
        if (tur.isEmpty()) return;
        sonEfekt = System.currentTimeMillis();
        efekt = new Efekt(this, tur);
        // Dokunuşlar alttaki uygulamaya geçer; Android bunun için en çok %80 görünürlüğe izin verir
        WindowManager.LayoutParams p = pencereAyari(-1, -1, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        p.alpha = 0.8f;
        pencereler.addView(efekt, p);
        if (!tur.equals("kalp") && !tur.equals("kirikkalp") && !tur.equals("nota") && !tur.equals("disko") && !tur.equals("konfeti")) {
            String ifade = "kar".equals(tur) ? "wow" : "yagmur".equals(tur) ? "sad" : "gunes".equals(tur) ? "cool" : "happy";
            web.evaluateJavascript("window.oyna&&oyna(" + JSONObject.quote(ifade) + ")", null);
        }
        ana.postDelayed(efektBitir, Efekt.SURE + 100);
    }

    // ---------- Müzik: dans, şarkı adı, efekt ----------

    private String muzikKipi = "";
    // Müzik modu: robot ekranda süzülür, zıplar, döner
    private Izgara izgara;
    private List<EkranService.Oge> numaralar = new java.util.ArrayList<EkranService.Oge>();
    private String numaraPaket = "";
    private long sonYazma;
    private String sonYazmaPaket = "";
    private boolean sovAktif;
    private boolean sovRitim;
    private boolean sovSerbest;
    private String muzikOnay = "";
    private String muzikSorulan = "";
    private long diskoZamani;
    private int diskoSira;
    private android.media.audiofx.Visualizer vis;
    private Ritim ritim = new Ritim();
    private long visBasla;
    private long sonVurusMs;
    private int vurusSayisi;
    private int sonDonusVurus = -1;
    private double vurusGucu;
    private long sovDurak;
    private long sovBas;
    private long sovDonus;
    private int sovX0;
    private int sovY0;
    private final Runnable sovKare = new Runnable() {
        @Override
        public void run() {
            if (!sovAktif || balon == null) return;
            ana.postDelayed(this, 40);
            double t = (System.currentTimeMillis() - sovBas) / 1000.0;
            android.util.DisplayMetrics d = ekran();
            double ax = Math.max(0, d.widthPixels - balonAyar.width) / 2.0;
            double ay = Math.max(0, d.heightPixels - balonAyar.height) * 0.30;
            double cy = Math.max(0, d.heightPixels - balonAyar.height) * 0.50;
            // her ~5 sn'de rastgele yeni bir noktaya hızla kayar, aralarda süzülür
            long simdi0 = android.os.SystemClock.uptimeMillis();
            double faz = Math.min(1.0, (simdi0 - sonVurusMs) / 450.0);
            long dilim = sovRitim ? vurusSayisi / 8 : (long) (t / 5.0);
            double f = sovRitim ? ((vurusSayisi % 8) + faz) / 8.0 : t / 5.0 - dilim;
            double a = sovNokta(dilim), b = sovNokta(dilim + 1);
            double e = f < 0.35 ? f / 0.35 : 1.0;
            e = e * e * (3 - 2 * e);
            double px = a + (b - a) * e;
            double py = sovNokta(dilim + 100) + (sovNokta(dilim + 101) - sovNokta(dilim + 100)) * e;
            double x = ax + ax * 0.95 * (px * 2 - 1) + ax * 0.12 * Math.sin(t * 1.7);
            double yEk = 0;
            if (sovSerbest) {
                // Mod 3: dilimlere göre farklı rota: köşeye fırlama, daire, sekiz, sarmal
                int tur = (int) (dilim % 4);
                double w = (sovRitim ? (vurusSayisi % 8) / 8.0 : f) * Math.PI * 2;
                if (tur == 1) {
                    x = ax + ax * 0.8 * Math.sin(w);
                    yEk = ay * 1.2 * Math.cos(w) - ay * (py * 2 - 1) * 1.6;
                } else if (tur == 2) {
                    x = ax + ax * 0.85 * Math.sin(w);
                    yEk = ay * 1.0 * Math.sin(2 * w) - ay * (py * 2 - 1) * 1.6;
                } else if (tur == 3) {
                    double r = 1.0 - 0.7 * (w / (Math.PI * 2));
                    x = ax + ax * 0.9 * r * Math.sin(w * 2);
                    yEk = ay * 1.3 * r * Math.cos(w * 2) - ay * (py * 2 - 1) * 1.6;
                } else {
                    // köşeye fırlama: x uca yakın
                    x = ax + ax * 0.95 * (px > 0.5 ? 1 : -1) * e;
                    yEk = ay * (py > 0.5 ? 1.2 : -1.2) * e - ay * (py * 2 - 1) * 1.6;
                }
            }
            double sicra = sovRitim ? 4 * faz * (1 - faz) * dp(30 + (int) (40 * vurusGucu)) : Math.abs(Math.sin(t * 3.1)) * dp(46);
            double y = cy + ay * (py * 2 - 1) * 1.6 - sicra + ay * 0.2 * Math.sin(t * 0.8) + yEk;
            balonAyar.x = (int) Math.max(0, Math.min(x, d.widthPixels - balonAyar.width));
            balonAyar.y = (int) Math.max(0, Math.min(y, d.heightPixels - balonAyar.height));
            try {
                pencereler.updateViewLayout(balon, balonAyar);
            } catch (RuntimeException ignore) {
                sovBitir(false);
        ritimBitir();
                return;
            }
            if (yazi.getVisibility() == View.VISIBLE) balonYerlestir();
            long simdi = System.currentTimeMillis();
            if (sovRitim) {
                if (vurusSayisi > 0 && vurusSayisi % 8 == 0 && sonDonusVurus != vurusSayisi) {
                    sonDonusVurus = vurusSayisi;
                    web.animate().rotation(360f).setDuration(Math.max(500, Math.min(1400, ritim.tempo() > 0 ? 120000L / ritim.tempo() : 900))).withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            web.setRotation(0f);
                        }
                    }).start();
                }
            } else if (simdi - sovDonus > 9000) {
                sovDonus = simdi;
                web.animate().rotation(360f).setDuration(1100).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        web.setRotation(0f);
                    }
                }).start();
            }
        }
    };

    /** Tohumdan 0..1 arasında yinelenebilir sahte rastgele sayı. */
    private static double sovNokta(long n) {
        double v = Math.sin(n * 12.9898 + 4.1) * 43758.5453;
        return v - Math.floor(v);
    }

    /** Ses çıkışının bas bandını dinleyip vuruş bulur (Mod 2). Yalnızca ses seviyesi bilgisi okunur, kaydedilmez. */
    private boolean ritimBaslat() {
        if (vis != null) return true;
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
        try {
            android.media.audiofx.Visualizer v = new android.media.audiofx.Visualizer(0);
            v.setEnabled(false);
            v.setCaptureSize(Math.min(1024, android.media.audiofx.Visualizer.getCaptureSizeRange()[1]));
            v.setDataCaptureListener(new android.media.audiofx.Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(android.media.audiofx.Visualizer vz, byte[] w, int hz) {
                }

                @Override
                public void onFftDataCapture(android.media.audiofx.Visualizer vz, byte[] fft, int mhz) {
                    long ms = android.os.SystemClock.uptimeMillis();
                    double g = ritim.ekle(ms, Ritim.bas(fft, mhz / 1000));
                    if (g > 0) vurus(ms, g);
                }
            }, Math.min(android.media.audiofx.Visualizer.getMaxCaptureRate(), 25000), false, true);
            v.setEnabled(true);
            vis = v;
            visBasla = android.os.SystemClock.uptimeMillis();
            ritim = new Ritim();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void ritimBitir() {
        if (vis == null) return;
        try {
            vis.setEnabled(false);
            vis.release();
        } catch (RuntimeException ignore) {
        }
        vis = null;
    }

    private void vurus(long ms, double g) {
        sonVurusMs = ms;
        Efekt.sonVurus = ms;
        vurusSayisi++;
        vurusGucu = g;
        if (!sovRitim) return;
        web.evaluateJavascript("window.robotVurus&&robotVurus(" + vurusSayisi + "," + g + ")", null);
        float b = 1f + (float) (0.10 + 0.14 * g);
        web.setScaleX(b);
        web.setScaleY(b);
        web.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
    }

    private void sovBaslat() {
        if (sovAktif) return;
        sovAktif = true;
        sovX0 = balonAyar.x;
        sovY0 = balonAyar.y;
        sovBas = System.currentTimeMillis();
        sovDonus = sovBas + 3000;
        ana.post(sovKare);
    }

    /** Gösteriyi durdurur; konumu eski yerine döndürür. */
    private void sovBitir(boolean yerineKoy) {
        if (!sovAktif) return;
        sovAktif = false;
        sovRitim = false;
        ana.removeCallbacks(sovKare);
        if (web != null) {
            web.animate().cancel();
            web.setRotation(0f);
            web.setScaleX(1f);
            web.setScaleY(1f);
        }
        if (yerineKoy && balon != null) {
            balonAyar.x = sovX0;
            balonAyar.y = sovY0;
            try {
                pencereler.updateViewLayout(balon, balonAyar);
            } catch (RuntimeException ignore) {
            }
            if (yazi.getVisibility() == View.VISIBLE) balonYerlestir();
        }
    }
    private String muzikSarki = "";
    private long muzikEfektZamani;

    /** Çalan şarkıyı bulur. Bildirim erişimi varsa ad ve sanatçı da gelir; yoksa yalnızca çalıp çalmadığı bilinir. */
    private String[] caliyor() {
        try {
            if (BildirimService.erisimVar(this)) {
                MediaSessionManager m = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
                for (MediaController c : m.getActiveSessions(new ComponentName(this, BildirimService.class))) {
                    PlaybackState d = c.getPlaybackState();
                    if (d == null || d.getState() != PlaybackState.STATE_PLAYING) continue;
                    MediaMetadata md = c.getMetadata();
                    if (md == null) return new String[]{"", "", "", ""};
                    return new String[]{s(md.getString(MediaMetadata.METADATA_KEY_TITLE)), s(md.getString(MediaMetadata.METADATA_KEY_ARTIST)),
                            s(md.getString(MediaMetadata.METADATA_KEY_ALBUM)), s(md.getString(MediaMetadata.METADATA_KEY_GENRE))};
                }
                return null;
            }
        } catch (RuntimeException e) {
            // erişim kaybolduysa aşağıdaki genel yola düşülür
        }
        return getSystemService(AudioManager.class).isMusicActive() ? new String[]{"", "", "", ""} : null;
    }

    private static String s(String x) {
        return x == null ? "" : x;
    }

    private final Runnable muzikTuru = new Runnable() {
        @Override
        public void run() {
            ana.postDelayed(this, 3000);
            boolean dansAcik = ayar("muzikDans", true), baslikAcik = ayar("muzikBaslik", true), efektAcik = ayar("muzikEfekt", true);
            boolean modAcik = ayar("muzikModu", false);
            boolean serbest = modAcik && ayar("muzikSerbest", false);
            boolean ritimIstegi = modAcik && (ayar("muzikRitim", false) || serbest);
            String[] m = dansAcik || baslikAcik || efektAcik || modAcik ? caliyor() : null;
            String kip = "";
            Muzik.Hava hava = Muzik.Hava.ORTA;
            if (m == null) muzikOnay = "";
            if (m != null) {
                hava = Muzik.sinifla(m[0], m[1], m[2], m[3]);
                String anahtarSarki = m[0] + "|" + m[1];
                boolean izinli = true;
                if ((dansAcik || modAcik) && ayar("muzikSor", true) && !anahtarSarki.equals(muzikOnay)) {
                    izinli = false;
                    if (!anahtarSarki.equals(muzikSorulan) && bosta() && !konusuyor && !dinliyor) {
                        muzikSorulan = anahtarSarki;
                        final String onaylanan = anahtarSarki;
                        bekle("Müzik çalıyor, dans edeyim mi?\n(Evet ya da hayır deyin.)", new Girdi() {
                            @Override
                            public boolean al(String cumle) {
                                int c = Onay.coz(cumle);
                                if (c == 1) {
                                    muzikOnay = onaylanan;
                                    soyle("Başlıyorum " + Ayar.hitap(SahraService.this) + "!");
                                } else if (c == -1) {
                                    soyle("Tamam " + Ayar.hitap(SahraService.this) + ", dans etmiyorum.");
                                }
                                return c != 0;
                            }
                        });
                    }
                }
                // Sahra dinlerken ya da konuşurken dans etmez
                if (izinli && dansAcik && !konusuyor && !dinliyor) kip = Muzik.dans(hava);
                if (izinli && modAcik && !konusuyor && !dinliyor && System.currentTimeMillis() > sovDurak) {
                    kip = "sov";
                    // Mod 2/3: vuruş algılanıyorsa ritme göre, algılanmıyorsa Mod 1
                    if (ritimIstegi && ritimBaslat()) {
                        long su = android.os.SystemClock.uptimeMillis();
                        if (su - sonVurusMs < 3500 || su - visBasla < 6000) kip = "ritim";
                    }
                }
            }
            if (!(ritimIstegi && m != null)) ritimBitir();
            sovRitim = kip.equals("ritim");
            sovSerbest = serbest;
            if (kip.equals("sov") || kip.equals("ritim")) sovBaslat();
            else sovBitir(true);
            // Mod 3: aralıklı disko ışıkları ve konfeti
            if (serbest && sovAktif && efekt == null && System.currentTimeMillis() - diskoZamani > 14000) {
                diskoZamani = System.currentTimeMillis();
                diskoSira++;
                efektOynat(diskoSira % 2 == 1 ? "disko" : "konfeti");
            }
            if (!kip.equals(muzikKipi)) {
                muzikKipi = kip;
                web.evaluateJavascript("window.robotDans&&robotDans(" + JSONObject.quote(kip) + ")", null);
            }
            if (m == null) {
                muzikSarki = "";
                return;
            }
            String sarki = m[0] + "|" + m[1];
            boolean yeni = !sarki.equals(muzikSarki);
            muzikSarki = sarki;
            if (yeni && baslikAcik && !m[0].isEmpty() && bosta()) {
                web.evaluateJavascript("window.robotYazi&&robotYazi(" + JSONObject.quote(Muzik.etiket(m[0], m[1])) + ")", null);
            }
            long simdi = System.currentTimeMillis();
            if (efektAcik && !sovSerbest && efekt == null && bosta() && !pencere.acik() && (yeni || simdi - muzikEfektZamani > 90000)) {
                muzikEfektZamani = simdi;
                efektOynat(Muzik.efekt(hava));
            }
        }
    };

    private void efektKaldir() {
        ana.removeCallbacks(efektBitir);
        if (efekt != null) {
            pencereler.removeView(efekt);
            efekt = null;
        }
    }

    /** İstenen veri eskiyse önce indirir, sonra cevaplar. */
    private void veriSoyle(final boolean havaMi) {
        final String h = Ayar.hitap(this);
        if (havaMi && !Pano.sehirVar(this)) {
            soyle(h + ", önce Sahra uygulamasından şehir seçin.");
            return;
        }
        final String istek = duyulan;
        new Thread() {
            @Override
            public void run() {
                Pano.yenile(SahraService.this);
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor) return;
                        String veri = havaMi ? Pano.hava(SahraService.this) : Pano.kurlar(SahraService.this);
                        duyulan = istek;
                        soyle(veri.isEmpty() ? h + ", bilgiyi şu an alamadım. İnterneti kontrol edin."
                                : h + ".\n" + veri.replace("≈", "yaklaşık"));
                    }
                });
            }
        }.start();
        duyulan = "";
    }
    private int deneme;
    private String sonSoz = "";
    private boolean yerelSes;
    private boolean uyandi;
    private boolean komutBekle;
    private String duyulan = "";
    private final List<String> sayfalar = new ArrayList<String>();
    private int sayfa;
    private final Runnable sonrakiSayfa = new Runnable() {
        @Override
        public void run() {
            if (++sayfa < sayfalar.size()) sayfaGoster();
        }
    };
    private WindowManager.LayoutParams balonAyar;
    private WindowManager.LayoutParams yaziAyar;
    private SpeechRecognizer tanima;
    private TextToSpeech konusma;
    private boolean konusmaHazir;
    private String bekleyenSoz;
    private boolean dinliyor;
    private boolean konusuyor;
    private boolean elleDinleme;
    private boolean basladi;

    private final Runnable yenidenDinle = new Runnable() {
        @Override
        public void run() {
            if (!surekli() || dinliyor || konusuyor) return;
            if (!motorKipi()) {
                dinle(false);
            } else if (!motorHatasi) {
                motor.basla();
            }
        }
    };
    private final Runnable yaziGizle = new Runnable() {
        @Override
        public void run() {
            // Konuşurken ya da elle dinlerken balon kaybolmaz
            if (konusuyor || elleDinleme || sayfa < sayfalar.size() - 1) {
                ana.postDelayed(this, 800);
                return;
            }
            yazi.animate().alpha(0f).setDuration(220).withEndAction(new Runnable() {
                @Override
                public void run() {
                    yazi.setVisibility(View.GONE);
                }
            });
        }
    };
    private Runnable baslatici;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String eylem = intent == null ? null : intent.getAction();
        if (DURDUR.equals(eylem) || !Settings.canDrawOverlays(this)
                || checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!basladi) {
            basladi = true;
            calisiyor = true;
            bildirim();
            robotKur();
            konusmaKur();
            netSes = new CevrimiciSes(this);
            motor = new UyandirmaMotoru(this, new UyandirmaMotoru.Olay() {
                @Override
                public void duyuldu() {
                    komutBekle = true;
                    duyulan = "";
                    soyle("Efendim " + Ayar.hitap(SahraService.this) + "?");
                }

                @Override
                public void hata(String neden) {
                    // Eski sürekli dinlemeye dönülür; ayar değişince yeniden denenir
                    motorHatasi = true;
                    goster(neden);
                    ana.postDelayed(yenidenDinle, 3000);
                }
            });
            BildirimService.dinleyen = new BildirimService.Yeni() {
                @Override
                public void geldi(final BildirimService.Kayit k) {
                    ana.post(new Runnable() {
                        @Override
                        public void run() {
                            if (calisiyor && ayar("araba", false) && ayar("aoku", false) && bosta()
                                    && bekleyenGirdi == null) {
                                duyulan = "";
                                uzunSoyle(k.oku());
                            }
                        }
                    });
                }
            };
            soyle("Merhaba " + Ayar.hitap(this) + ", emirlerinizi yerine getiriyorum.");
            veriYenile();
            ana.postDelayed(panoTuru, 8000);
            ana.postDelayed(efektTuru, 20000);
            ana.postDelayed(muzikTuru, 4000);
        }
        if (intent != null && intent.hasExtra(KOMUT)) {
            calistir(intent.getStringExtra(KOMUT));
        }
        if (DINLEME_DEGISTIR.equals(eylem)) {
            sustur();
            dinlemeKipi(!surekli());
            duyulan = "";
            soyle(surekli() ? "Arkada dinliyorum " + Ayar.hitap(this) + "." : "Dokununca dinleyeceğim " + Ayar.hitap(this) + ".");
        }
        if (SES_SIRADAKI.equals(eylem)) sesDegistir();
        if (DINLE.equals(eylem)) {
            sustur();
            deneme = 0;
            dinle(true);
        }
        if (intent != null && intent.hasExtra(SOR_VE_YAP)) hedefSor(intent.getStringExtra(SOR_VE_YAP));
        if (NET_SES_DENE.equals(eylem)) {
            netEngel = 0;
            duyulan = "";
            acikSoyle("Merhaba " + Ayar.hitap(this) + ", şimdi bu sesle konuşuyorum. Nasıl buldunuz?", true);
        }
        if (intent != null && intent.hasExtra(EFEKT_DENE)) efektOynat(intent.getStringExtra(EFEKT_DENE));
        if (SES_DENE.equals(eylem)) soyle("Merhaba " + Ayar.hitap(this) + ", sesim şimdi böyle. Nasıl buldunuz?");
        if (YENILE.equals(eylem)) {
            boyutla(Ayar.boyut(this));
            veriYenile();
            if (!Pano.acik(this, "efektAcik")) efektKaldir();
            motorHatasi = false;
            bildirim();
            if (!ayar("odakOtomatik", true)) odakBitir();
            if (!elleDinleme) dinlemeyiBirak();
            if (surekli()) ana.postDelayed(yenidenDinle, 500);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        calisiyor = false;
        ana.removeCallbacksAndMessages(null);
        odakBitir();
        sovBitir(false);
        BildirimService.dinleyen = null;
        Hafiza.temizle();
        if (motor != null) motor.kapat();
        if (netSes != null) netSes.durdur();
        if (tanima != null) tanima.destroy();
        if (konusma != null) konusma.shutdown();
        if (pencere != null) pencere.kapat();
        if (pencereler != null) efektKaldir();
        if (balon != null) {
            pencereler.removeView(balon);
            pencereler.removeView(yazi);
            web.destroy();
        }
        super.onDestroy();
    }

    private boolean surekli() {
        return Ayar.al(this).getBoolean("surekli", false);
    }

    private boolean ayar(String ad, boolean ilk) {
        return Ayar.al(this).getBoolean(ad, ilk);
    }

    /** "Sahra" adı telefonda mı beklenecek? */
    private boolean motorKipi() {
        return ayar("uyan", false) && !motorHatasi && ModelIndir.hazir(this);
    }

    private void bildirim() {
        NotificationManager n = getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("sahra", "Sahra", NotificationManager.IMPORTANCE_LOW));
        PendingIntent ac = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent dur = PendingIntent.getService(this, 1,
                new Intent(this, SahraService.class).setAction(DURDUR), PendingIntent.FLAG_IMMUTABLE);
        Notification b = new Notification.Builder(this, "sahra")
                .setSmallIcon(R.drawable.ikon)
                .setContentTitle(Ayar.ad(this) + " çalışıyor")
                .setContentText(surekli() ? "Arkada dinliyor" : "Robota dokunup komut verin")
                .addAction(new Notification.Action.Builder(null, surekli() ? "Dokununca dinle" : "Arkada dinle",
                        PendingIntent.getService(this, 2, new Intent(this, SahraService.class).setAction(DINLEME_DEGISTIR),
                                PendingIntent.FLAG_IMMUTABLE)).build())
                .setContentIntent(ac)
                .addAction(new Notification.Action.Builder(null, "Kapat", dur).build())
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, b, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, b);
        }
    }

    // ---------- Yüzen robot ----------

    private void robotKur() {
        pencereler = (WindowManager) getSystemService(WINDOW_SERVICE);
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                durum();
                if (url.endsWith("robot1.html")) sahra1Denetle(view);
            }
        });
        sayfaAdresi = Ayar.robotSayfasi(this);
        web.loadUrl(sayfaAdresi);

        View dokunma = new View(this);
        dokunma.setContentDescription("Sahra robotu");
        dokunma.setOnTouchListener(new Surukle());
        balon = new FrameLayout(this);
        balon.addView(web, new FrameLayout.LayoutParams(-1, -1));
        balon.addView(dokunma, new FrameLayout.LayoutParams(-1, -1));

        int boy = dp(Ayar.pencereBoyu(this, Ayar.boyut(this)));
        // Sahra 1'in 3B çizimi için pencerede donanım hızlandırma gerekir
        balonAyar = pencereAyari(boy, boy, WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        balonAyar.x = Ayar.al(this).getInt("x", 0);
        balonAyar.y = Ayar.al(this).getInt("y", ekran().heightPixels / 4);
        pencereler.addView(balon, balonAyar);

        yazi = new TextView(this);
        yazi.setTextColor(0xFF14161F);
        yazi.setTextSize(15);
        yazi.setLineSpacing(0, 1.1f);
        yazi.setMaxLines(12);
        yazi.setEllipsize(TextUtils.TruncateAt.END);
        yazi.setMaxWidth(Math.min(dp(260), ekran().widthPixels - dp(24)));
        balonCizim = new BalonCizim(ekran().density);
        yazi.setBackground(balonCizim);
        yazi.setVisibility(View.GONE);
        // Balon dokunmaları alttaki uygulamaya bırakır (Android bunun için saydamlık ister)
        yaziAyar = pencereAyari(-2, -2, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        yaziAyar.alpha = 0.8f;
        pencereler.addView(yazi, yaziAyar);

        pencere = new BilgiPenceresi(this, pencereler, new Runnable() {
            @Override
            public void run() {
                sustur();
                if (surekli()) ana.postDelayed(yenidenDinle, 600);
            }
        }, new Runnable() {
            @Override
            public void run() {
                if (dinliyor) dinlemeyiBirak();
                pencereyiOku();
            }
        });
    }

    /** Telefonda 3B çizim açılamazsa görünmez kalmasın diye Sahra'ya dönülür. */
    private void sahra1Denetle(final WebView view) {
        view.evaluateJavascript("window.robotHazir===true", new android.webkit.ValueCallback<String>() {
            @Override
            public void onReceiveValue(String sonuc) {
                if (!calisiyor || "true".equals(sonuc) || !Ayar.sahra1(SahraService.this)) return;
                Ayar.al(SahraService.this).edit().putString("model", "sahra").apply();
                boyutla(Ayar.boyut(SahraService.this));
                goster("Bu telefonda Sahra 1'in 3B çizimi açılamadı; Sahra görünümüne döndüm.");
            }
        });
    }

    private void tepki(String ad) {
        web.evaluateJavascript("window.robotTepki&&robotTepki(" + JSONObject.quote(ad) + ")", null);
    }

    /** Süren bir okumayı ya da cevap bekleyen soruyu bölmeden tepki cümlesi söyler. */
    private void tepkiSoyle(String metin) {
        if (!ayar("tepkiSes", true)) return;
        boolean soruBekliyor = bekleyenGirdi != null && System.currentTimeMillis() - bekleyenZaman < 45000;
        // aynı cümle sürerken baştan başlatılmaz
        if (soruBekliyor || konusuyor && (!tepkiKonusuyor || metin.equals(sonTepki))) return;
        sonTepki = metin;
        dinlemeyiBirak();
        sustur();
        duyulan = "";
        soyle(metin);
        tepkiKonusuyor = true;
    }

    /** Balonu robotun üstüne, yer yoksa altına koyar; kuyruk robotu gösterir. */
    private void balonYerlestir() {
        int bosluk = dp(12);
        boolean ustte = true;
        int en = 0;
        int boy = 0;
        for (int i = 0; i < 2; i++) {
            balonCizim.kuyrukAltta = ustte;
            yazi.setPadding(dp(16), dp(ustte ? 11 : 20), dp(16), dp(ustte ? 20 : 11));
            yazi.measure(View.MeasureSpec.makeMeasureSpec(ekran().widthPixels - bosluk * 2, View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            en = yazi.getMeasuredWidth();
            boy = yazi.getMeasuredHeight();
            if (ustte && balonAyar.y - boy < 0) ustte = false;
            else break;
        }
        int orta = balonAyar.x + balonAyar.width / 2;
        yaziAyar.x = Math.max(bosluk, Math.min(orta - en / 2, ekran().widthPixels - en - bosluk));
        yaziAyar.y = ustte ? balonAyar.y - boy : balonAyar.y + balonAyar.height;
        balonCizim.kuyrukX = orta - yaziAyar.x;
        balonCizim.invalidateSelf();
        pencereler.updateViewLayout(yazi, yaziAyar);
    }

    private WindowManager.LayoutParams pencereAyari(int en, int boy, int ek) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(en, boy,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | ek, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    private void durum() {
        String d = dinliyor && (elleDinleme || uyandi) || konusuyor ? "active" : "idle";
        web.evaluateJavascript("window.robot&&robot(" + JSONObject.quote(d) + "," + JSONObject.quote(Ayar.renk(this)) + "," + JSONObject.quote(Ayar.davranis(this)) + ")", null);
        web.evaluateJavascript("window.robotIsik&&robotIsik(" + Ayar.isik(this) + ")", null);
        if (Ayar.sahra1(this)) {
            web.evaluateJavascript("window.robotAyar&&robotAyar(" + Ayar.sahra1Ayari(this) + ")", null);
            web.evaluateJavascript("window.robotKonus&&robotKonus(" + konusuyor + ")", null);
        }
    }

    /** Metni balonda gösterir; uzunsa sayfalara bölüp sırayla hepsini gösterir. */
    private void goster(String metin) {
        ana.removeCallbacks(sonrakiSayfa);
        sayfalar.clear();
        sayfalar.addAll(Sayfa.bol(metin, 260));
        sayfa = 0;
        sayfaGoster();
    }

    private void sayfaGoster() {
        String metin = sayfalar.get(sayfa);
        if (sayfalar.size() > 1) {
            metin += "\n" + (sayfa + 1) + "/" + sayfalar.size();
            ana.postDelayed(sonrakiSayfa, 2000 + sayfalar.get(sayfa).length() * 60);
        }
        boolean yeni = yazi.getVisibility() != View.VISIBLE;
        yazi.animate().cancel();
        yazi.setText(metin);
        balonYerlestir();
        yazi.setVisibility(View.VISIBLE);
        if (yeni) {
            yazi.setAlpha(0f);
            yazi.animate().alpha(1f).setDuration(180);
        } else {
            yazi.setAlpha(1f);
        }
        ana.removeCallbacks(yaziGizle);
        ana.postDelayed(yaziGizle, Math.min(9000, 2500 + metin.length() * 55));
    }

    private void boyutla(int yeni) {
        int b = Math.max(46, Math.min(yeni, 184));
        Ayar.al(this).edit().putInt("boyut", b).apply();
        if (!Ayar.robotSayfasi(this).equals(sayfaAdresi)) {
            sayfaAdresi = Ayar.robotSayfasi(this);
            web.loadUrl(sayfaAdresi);
        }
        balonAyar.width = dp(Ayar.pencereBoyu(this, b));
        balonAyar.height = balonAyar.width;
        pencereler.updateViewLayout(balon, balonAyar);
        if (yazi.getVisibility() == View.VISIBLE) balonYerlestir();
        durum();
    }

    private final class Surukle implements View.OnTouchListener {
        private float ilkX;
        private float ilkY;
        private int bas;
        private int ust;
        private boolean tasiniyor;
        private long an;
        private final Jest jest = new Jest(dp(12));
        private float oncekiX;
        private long oncekiAn;
        private double hiz;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (sovAktif) {
                        sovDurak = System.currentTimeMillis() + 20000;
                        sovBitir(true);
                    }
                    ilkX = e.getRawX();
                    ilkY = e.getRawY();
                    bas = balonAyar.x;
                    ust = balonAyar.y;
                    tasiniyor = false;
                    an = e.getEventTime();
                    jest.basla(ilkX, ilkY);
                    oncekiX = ilkX;
                    oncekiAn = an;
                    hiz = 0;
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - ilkX;
                    float dy = e.getRawY() - ilkY;
                    if (!tasiniyor && Math.hypot(dx, dy) > ViewConfiguration.get(SahraService.this).getScaledTouchSlop()) {
                        tasiniyor = true;
                        if (ayar("tepkiler", true)) tepki("tut");
                    }
                    if (tasiniyor) {
                        balonAyar.x = Math.max(0, Math.min(bas + Math.round(dx), ekran().widthPixels - balonAyar.width));
                        balonAyar.y = Math.max(0, Math.min(ust + Math.round(dy), ekran().heightPixels - balonAyar.height));
                        pencereler.updateViewLayout(balon, balonAyar);
                        if (yazi.getVisibility() == View.VISIBLE) balonYerlestir();
                        suruklemeTepkisi(e);
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                    if (tasiniyor) {
                        Ayar.al(SahraService.this).edit().putInt("x", balonAyar.x).putInt("y", balonAyar.y).apply();
                        // çevirme ya da sallama tepkisi sürerken bırakmak onu kesmez
                        if (ayar("tepkiler", true) && !jest.tepkiOldu()) tepki(hiz > 1.6 ? "firlat" : "birak");
                    } else if (e.getEventTime() - an > 600) {
                        startActivity(new Intent(SahraService.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } else {
                        dokunuldu(jest.dokunus(e.getEventTime()));
                    }
                    break;
                default:
                    break;
            }
            return true;
        }

        private void suruklemeTepkisi(MotionEvent e) {
            if (!ayar("tepkiler", true)) return;
            long simdi = e.getEventTime();
            if (simdi - oncekiAn >= 60) {
                // parmak hızı, milisaniyede dp
                hiz = (e.getRawX() - oncekiX) / ekran().density / (simdi - oncekiAn);
                web.evaluateJavascript("window.robotSurukle&&robotSurukle(" + (float) hiz + ")", null);
                hiz = Math.abs(hiz);
                oncekiX = e.getRawX();
                oncekiAn = simdi;
            }
            String olay = jest.ekle(e.getRawX(), e.getRawY(), simdi);
            if (olay == null) return;
            tepki(olay);
            if (olay.equals(Jest.DON)) {
                tepkiSoyle("Başım dönüyor! Acilen hastaneye gitmem gerekebilir.");
            } else {
                tepkiSoyle("Sallamayın " + Ayar.hitap(SahraService.this) + ", midem bulanıyor!");
            }
        }

        /** Sessiz tepkiden sonra sürekli dinleme kapalı kalmasın; konuşma varsa bitince zaten döner. */
        private void dinlemeyeDon() {
            if (surekli() && !konusuyor) {
                ana.removeCallbacks(yenidenDinle);
                ana.postDelayed(yenidenDinle, 3000);
            }
        }

        /** Tek dokunuş dinler; art arda dokunuşlar tepki verdirir. */
        private void dokunuldu(int kacinci) {
            if (kacinci >= 3 && ayar("tepkiler", true)) {
                if (kacinci < 5) {
                    dinlemeyiBirak();
                    tepki("gidik");
                    if (kacinci == 3) tepkiSoyle("Hihihi, gıdıklanıyorum!");
                    dinlemeyeDon();
                } else {
                    dinlemeyiBirak();
                    tepki("kizgin");
                    if (kacinci == 5 || kacinci % 4 == 1) {
                        tepkiSoyle("Yeter ama " + Ayar.hitap(SahraService.this) + ", beni çok dürttünüz!");
                    }
                    dinlemeyeDon();
                }
                return;
            }
            if (kacinci == 2 && ayar("tepkiler", true)) tepki("kirp");
            sustur();
            deneme = 0;
            dinle(true);
        }
    }

    // ---------- Dinleme ----------

    private void dinlemeyiBirak() {
        ana.removeCallbacks(yenidenDinle);
        if (motor != null) motor.durdur();
        if (baslatici != null) ana.removeCallbacks(baslatici);
        if (tanima != null) {
            tanima.destroy();
            tanima = null;
        }
        dinliyor = false;
        elleDinleme = false;
        uyandi = false;
        durum();
    }

    /** Denenecek ses tanıma hizmetleri: son çalışan, Google, sonra telefonun varsayılanı (null). */
    private List<ComponentName> tanimaAdaylari() {
        List<ComponentName> l = new ArrayList<ComponentName>();
        List<ResolveInfo> hizmetler = getPackageManager()
                .queryIntentServices(new Intent("android.speech.RecognitionService"), 0);
        for (String paket : new String[]{"com.google.android.googlequicksearchbox", "com.google.android.tts"}) {
            for (ResolveInfo r : hizmetler) {
                if (r.serviceInfo.packageName.equals(paket)) {
                    l.add(new ComponentName(paket, r.serviceInfo.name));
                    break;
                }
            }
        }
        l.add(null);
        String iyi = Ayar.al(this).getString("tanima", "");
        for (int i = 0; i < l.size(); i++) {
            if (ad(l.get(i)).equals(iyi)) {
                l.add(0, l.remove(i));
                break;
            }
        }
        return l;
    }

    private static String ad(ComponentName c) {
        return c == null ? "varsayilan" : c.flattenToString();
    }

    private ComponentName secilen;

    private void dinle(final boolean elle) {
        dinlemeyiBirak();
        List<ComponentName> adaylar = tanimaAdaylari();
        secilen = adaylar.get(deneme % adaylar.size());
        if (secilen == null && !SpeechRecognizer.isRecognitionAvailable(this)) {
            goster("Telefonda ses tanıma hizmeti bulunamadı. Google uygulamasını kurun.");
            return;
        }
        dinliyor = true;
        elleDinleme = elle;
        duyulan = "";
        if (elle) goster("Dinliyorum " + Ayar.hitap(this) + "…");
        durum();
        // Eski bağlantı kapanmadan yenisi açılırsa hizmet kopabiliyor; kısa süre beklenir
        baslatici = new Runnable() {
            @Override
            public void run() {
                tanima = secilen == null ? SpeechRecognizer.createSpeechRecognizer(SahraService.this)
                        : SpeechRecognizer.createSpeechRecognizer(SahraService.this, secilen);
                tanima.setRecognitionListener(new Dinleyici());
                Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
                i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
                if (!cevrimici()) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
                tanima.startListening(i);
            }
        };
        ana.postDelayed(baslatici, 250);
    }

    private boolean cevrimici() {
        return getSystemService(ConnectivityManager.class).getActiveNetwork() != null;
    }

    private static String hataMetni(int hata) {
        switch (hata) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "Sizi duyamadım, tekrar dokunun.";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "İnternet bağlantısı sorunu. Çevrimdışı kullanım için Türkçe dil paketini indirin.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "Mikrofon izni eksik. Sahra'ya ve Google uygulamasına mikrofon izni verin.";
            case SpeechRecognizer.ERROR_AUDIO:
                return "Mikrofon kullanılamıyor. Başka bir uygulama kullanıyor olabilir.";
            case 12:
            case 13:
                return "Türkçe ses tanıma hazır değil. Google uygulamasından Türkçe dil paketini indirin.";
            default:
                return "Ses tanıma bağlanamadı (" + hata + "). Google uygulamasının güncel ve mikrofon izninin açık olduğunu kontrol edin.";
        }
    }

    /** Ses tanımanın seçenekleri arasından öğretilenlere ve geçmişe göre karar verir. */
    private String karar(List<String> secenekler) {
        // Bir soruya cevap beklenirken söylenen olduğu gibi alınır
        if (bekleyenGirdi != null) return secenekler.get(0);
        return Ogrenme.sec(secenekler, Profil.ogrenilen(this), Profil.gecmis(this));
    }

    private final class Dinleyici implements RecognitionListener {
        @Override
        public void onResults(Bundle sonuclar) {
            ArrayList<String> l = sonuclar.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            boolean elle = elleDinleme;
            dinliyor = false;
            elleDinleme = false;
            uyandi = false;
            deneme = 0;
            Ayar.al(SahraService.this).edit().putString("tanima", ad(secilen)).apply();
            durum();
            if (l != null && !l.isEmpty()) {
                if (elle) {
                    calistir(karar(l));
                } else {
                    // "Sahra" ile başlamayan her şey iz bırakmadan atılır
                    String komut = Uyandirma.komut(l);
                    // Birinci seçenek tanınmıyorsa tanınan başka bir seçenek alınır
                    if (komut != null && !komut.isEmpty() && !Anlama.taniniyor(komut) && Anlama.duzelt(komut) == null) {
                        for (String alt : l) {
                            String k2 = Uyandirma.komut(alt);
                            if (k2 != null && !k2.isEmpty() && (Anlama.taniniyor(k2) || Anlama.duzelt(k2) != null)) {
                                komut = k2;
                                break;
                            }
                        }
                    }
                    // Kumanda modunda kısa kumanda sözleri adsız da kabul edilir
                    if (komut == null && odak && ayar("odakAdsiz", true) && !sesCaliyor() && Kumanda.adsizOlur(Kumanda.coz(l.get(0)))
                            && EkranService.acik != null && baskaUygulamaOnde(EkranService.acik.hedefPaket())) {
                        Kumanda.Istek ki = Kumanda.coz(l.get(0));
                        if (ki.tur != Kumanda.Tur.SEC || vurguOge != null) komut = l.get(0);
                    }
                    // Az önce yazıldıysa "git / aç / gönder" adsız da kabul edilir (video çalmıyorsa)
                    if (komut == null && odak && !sesCaliyor() && System.currentTimeMillis() - sonYazma < 60000
                            && Kumanda.gonderSozu(l.get(0)) && EkranService.acik != null
                            && EkranService.acik.hedefPaket().equals(sonYazmaPaket)) komut = l.get(0);
                    if (komut != null && komut.isEmpty()) {
                        komutBekle = true;
                        duyulan = "";
                        soyle("Efendim " + Ayar.hitap(SahraService.this) + "?");
                    } else if (komut != null) {
                        calistir(komut);
                    }
                }
            }
            if (surekli()) ana.postDelayed(yenidenDinle, 900);
        }

        @Override
        public void onError(int hata) {
            final boolean elle = elleDinleme;
            dinliyor = false;
            elleDinleme = false;
            uyandi = false;
            durum();
            boolean sessizlik = hata == SpeechRecognizer.ERROR_NO_MATCH || hata == SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
            // Bağlantı hatalarında (5, 8, 10, 11, 12, 13) sıradaki hizmetle yeniden dene
            boolean baglanti = hata == SpeechRecognizer.ERROR_CLIENT || hata == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                    || hata >= 10 && hata <= 13 || hata == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS;
            if (baglanti && deneme < 3) {
                deneme++;
                ana.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!dinliyor && !konusuyor) dinle(elle);
                    }
                }, 700);
                return;
            }
            if (elle) goster(hataMetni(hata));
            if (!sessizlik) deneme++;
            // Hata sürerse sürekli dinleme giderek daha seyrek dener
            if (surekli()) ana.postDelayed(yenidenDinle, sessizlik ? 1200 : Math.min(30000, 2000 * Math.max(1, deneme)));
        }

        @Override public void onReadyForSpeech(Bundle b) { }
        @Override public void onBeginningOfSpeech() { }
        @Override public void onRmsChanged(float v) { }
        @Override public void onBufferReceived(byte[] b) { }
        @Override public void onEndOfSpeech() { }
        /** Elle dinlemede duyulan hemen görünür; sürekli dinlemede ancak "Sahra" duyulunca. */
        @Override
        public void onPartialResults(Bundle b) {
            ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (l == null || l.isEmpty() || l.get(0).isEmpty()) return;
            if (!elleDinleme) {
                if (Uyandirma.komut(l.get(0)) == null) return;
                if (!uyandi) {
                    uyandi = true;
                    durum();
                }
            }
            goster("“" + l.get(0) + "”");
        }

        @Override public void onEvent(int t, Bundle b) { }
    }

    // ---------- Komut ve konuşma ----------

    private final List<Runnable> sirada = new ArrayList<Runnable>();

    private void calistir(String cumle) {
        // Yeni komut gelince önceki özel komutun kalan adımları iptal edilir
        for (Runnable r : sirada) ana.removeCallbacks(r);
        sirada.clear();
        komutSirasi++;
        duyulan = cumle;
        // Sahra bir soru sorduysa gelen cümle önce onun cevabı sayılır
        Girdi girdi = bekleyenGirdi;
        bekleyenGirdi = null;
        if (girdi != null && System.currentTimeMillis() - bekleyenZaman < 45000) {
            String yalin = Uyandirma.komut(cumle);
            if (girdi.al(yalin == null || yalin.isEmpty() ? cumle : yalin)) return;
        }
        if (ogrenmeKomutu(cumle)) return;
        isle(cumle);
    }

    /** Öğretilmiş sözü, kendi komutunu, kumanda sözünü ve olağan komutları sırayla dener. */
    private void isle(String cumle) {
        String soylenen = cumle;
        Map<String, String> ogrenilen = Profil.ogrenilen(this);
        String anahtar = Ogrenme.bul(ogrenilen, cumle);
        if (anahtar != null && Ogrenme.hedefUygun(ogrenilen.get(anahtar))) cumle = ogrenilen.get(anahtar);
        // Ses tanıma komutu bozduysa ("ekranın numarala") bilinen en yakın komuta çevrilir ve sizin söyleyişiniz öğrenilir
        if (anahtar == null && ayar("sesUyarla", true)) {
            String d = Anlama.duzelt(cumle);
            if (d != null) {
                if (Profil.ogrenmeAcik(this) && Ogrenme.sozUygun(soylenen) && Ogrenme.hedefUygun(d)) Profil.ogren(this, soylenen, d);
                cumle = d;
            }
        }
        Ozel ozel = Ozel.bul(Yedek.komutlar(this), soylenen);
        if (ozel != null) {
            ozelCalistir(ozel);
            return;
        }
        if (anahtar != null && (ozel = Ozel.bul(Yedek.komutlar(this), cumle)) != null) {
            ozelCalistir(ozel);
            return;
        }
        Komut k = Komut.coz(cumle);
        boolean anlasildi = true;
        if (!kumandaIsle(cumle) && !beyinIsle(cumle)) {
            anlasildi = k.tur != Komut.Tur.BILINMIYOR || Secim.coz(cumle) != null;
            tekKomut(k, null);
        }
        if (!anlasildi) return;
        sonKomut = Ogrenme.hedefUygun(cumle) ? cumle : "";
        if (Ogrenme.gecmiseUygun(k.tur)) Profil.kullanildi(this, cumle);
        ogrenmeyiOner(soylenen, cumle);
    }

    // ---------- Öğrenme ----------

    private String sonKomut = "";
    private String anlasilmayan = "";
    private long anlasilmayanZaman;

    private boolean ogrenmeKomutu(String cumle) {
        final Ogrenme.Istek i = Ogrenme.coz(cumle);
        if (i == null) return false;
        final String h = Ayar.hitap(this);
        if (i.tur == Ogrenme.Tur.TEKRAR) {
            if (sonKomut.isEmpty()) soyle(h + ", tekrarlayabileceğim bir komut yok.");
            else isle(sonKomut);
            return true;
        }
        if (!Profil.ogrenmeAcik(this)) {
            soyle(h + ", öğrenme kapalı. Hafıza ve profil bölümünden açabilirsiniz.");
            return true;
        }
        anlasilmayan = "";
        final Map<String, String> liste = Profil.hepsi(this);
        switch (i.tur) {
            case OGRET:
                if (!Ogrenme.sozUygun(i.soz)) {
                    soyle(h + ", bu sözü öğrenemem. Biraz daha uzun ve farklı bir söz seçin.");
                } else if (!Ogrenme.hedefUygun(i.hedef) && Ozel.bul(Yedek.komutlar(this), i.hedef) == null) {
                    soyle(h + ", \"" + i.hedef + "\" komutunu bir söze bağlayamıyorum. Bildiğim bir komut söyleyin. "
                            + "Mesaj gönderme, yazma, form doldurma ve silme bağlanmaz.");
                } else {
                    onaySor("\"" + i.soz + "\" dediğinizde \"" + i.hedef + "\" yapayım mı, " + h + "?", new Runnable() {
                        @Override
                        public void run() {
                            Profil.ogren(SahraService.this, i.soz, i.hedef);
                            soyle("Öğrendim " + h + ".");
                        }
                    });
                }
                break;
            case LISTE: {
                if (liste.isEmpty()) {
                    soyle(h + ", henüz bir şey öğrenmedim. Örneğin, film zamanı deyince YouTube aç, diyebilirsiniz.");
                    break;
                }
                StringBuilder s = new StringBuilder(liste.size() + " söz öğrendim.");
                for (Map.Entry<String, String> g : liste.entrySet()) s.append("\n").append(g.getKey()).append(": ").append(g.getValue()).append(".");
                uzunSoyle(s.toString());
                break;
            }
            case SONUNCUYU_UNUT: {
                String son = null;
                for (String a : liste.keySet()) son = a;
                if (son == null) {
                    soyle(h + ", unutacağım bir şey yok.");
                } else {
                    Profil.unut(this, son);
                    soyle("\"" + son + "\" sözünü unuttum " + h + ".");
                }
                break;
            }
            default:
                onaySor("Öğrettiğiniz bütün sözler silinsin mi, " + h + "?", new Runnable() {
                    @Override
                    public void run() {
                        Profil.ogrenilenleriSil(SahraService.this);
                        soyle("Hepsini unuttum " + h + ".");
                    }
                });
        }
        return true;
    }

    /** Az önce anlaşılmayan sözün ardından anlaşılan bir komut geldiyse, onay isteyip ikisini bağlar. */
    private void ogrenmeyiOner(String soylenen, final String hedef) {
        final String eski = anlasilmayan;
        if (eski.isEmpty()) return;
        anlasilmayan = "";
        if (System.currentTimeMillis() - anlasilmayanZaman > 45000 || !Profil.ogrenmeAcik(this)
                || Ogrenme.anahtar(eski).equals(Ogrenme.anahtar(soylenen)) || !Ogrenme.hedefUygun(hedef)) return;
        final int sira = komutSirasi;
        // Komutun kendi cevabı bitsin diye soru biraz sonra sorulur
        ana.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!calisiyor || sira != komutSirasi || bekleyenGirdi != null) return;
                if (konusuyor) {
                    ana.postDelayed(this, 1000);
                    return;
                }
                onaySor("Bundan sonra \"" + eski + "\" dediğinizde de \"" + hedef + "\" yapayım mı?", new Runnable() {
                    @Override
                    public void run() {
                        Profil.ogren(SahraService.this, eski, hedef);
                        soyle("Öğrendim " + Ayar.hitap(SahraService.this) + ".");
                    }
                });
            }
        }, 2500);
    }

    // ---------- Kumanda (odak) modu ----------

    private boolean odak;
    private Vurgu vurgu;
    private AccessibilityNodeInfo vurguNod;
    private Secim.Oge vurguOge;
    private final Runnable vurguSil = new Runnable() {
        @Override
        public void run() {
            vurguBirak();
        }
    };

    private void vurguBirak() {
        ana.removeCallbacks(vurguSil);
        if (vurgu != null) vurgu.kaldir();
        vurguNod = null;
        vurguOge = null;
        izgaraKapat();
    }

    private void odakBitir() {
        odak = false;
        vurguBirak();
    }

    /** Uygulama ya da site açıldıktan sonra kısa komutlar o ekrana uygulanır. */
    /** Bir şey çalıyorsa (video, müzik) mikrofona karışan sesler komut sanılmasın diye adsız komutlar kapanır. */
    private boolean sesCaliyor() {
        try {
            return ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void odakBaslat() {
        vurguBirak();
        if (ayar("odakOtomatik", true) && EkranService.acik != null) odak = true;
    }

    /** Sessiz geri bildirim: film sesinin üstüne konuşulmaz, yalnızca balonda gösterilir. */
    private void kumandaBildir(String metin) {
        duyulan = "";
        tepkiKonusuyor = false;
        sustur();
        goster(metin);
        ana.removeCallbacks(yaziGizle);
        ana.postDelayed(yaziGizle, 2200);
        if (surekli()) {
            ana.removeCallbacks(yenidenDinle);
            ana.postDelayed(yenidenDinle, 700);
        }
    }

    private final Runnable izgaraBekci = new Runnable() {
        @Override
        public void run() {
            if (izgara == null || !izgara.acik()) return;
            EkranService e = EkranService.acik;
            String suAnki = e == null ? "" : e.hedefPaket();
            if (e == null || (!suAnki.isEmpty() && !numaraPaket.equals(suAnki))) {
                izgaraKapat();
                return;
            }
            ana.postDelayed(this, 2000);
        }
    };

    private void izgaraKapat() {
        ana.removeCallbacks(izgaraBekci);
        if (izgara != null) izgara.kaldir();
        numaralar = new java.util.ArrayList<EkranService.Oge>();
    }

    private void numaralariGoster() {
        EkranService e = EkranService.acik;
        if (e == null) return;
        numaralar = e.ogeleriTara();
        numaraPaket = e.hedefPaket();
        if (numaralar.isEmpty()) {
            kumandaBildir("Dokunulabilir öğe göremedim. \"Izgarayı aç\" deyip \"C4'e dokun\" gibi hücreyle dokunabilirsiniz.");
            return;
        }
        List<android.graphics.Rect> kutular = new java.util.ArrayList<android.graphics.Rect>();
        for (EkranService.Oge o : numaralar) kutular.add(o.r);
        if (izgara == null) izgara = new Izgara(this, pencereler);
        izgara.numaralar(kutular);
        ana.removeCallbacks(izgaraBekci);
        ana.postDelayed(izgaraBekci, 2000);
        StringBuilder s = new StringBuilder(numaralar.size() + " öğeyi numaraladım. \"7'ye dokun\" ya da \"3'e film sitesi yaz ve git\" deyin.");
        for (int n = 0; n < Math.min(6, numaralar.size()); n++) s.append("\n").append(n + 1).append(": ").append(numaralar.get(n).ad);
        kumandaBildir(s.toString());
    }

    private void numaraIsle(Kumanda.Istek i, EkranService e) {
        if (numaralar.isEmpty() || !numaraPaket.equals(e.hedefPaket())) {
            // Numaralar kaybolduysa ekran yeniden taranır; aynı ekranda numaralar öncekiyle aynı sırada çıkar
            numaralar = e.ogeleriTara();
            numaraPaket = e.hedefPaket();
            if (numaralar.isEmpty()) {
                kumandaBildir("Ekranda numaralanacak öğe bulamadım. \"Izgarayı aç\" deyip \"C4'e dokun\" diyebilirsiniz.");
                return;
            }
        }
        if (i.sayi < 1 || i.sayi > numaralar.size()) {
            kumandaBildir("Numara 1 ile " + numaralar.size() + " arasında olmalı.");
            return;
        }
        EkranService.Oge o = numaralar.get(i.sayi - 1);
        if (i.tur == Kumanda.Tur.NUM_DOKUN) {
            o.n.refresh();
            boolean oldu;
            if (o.kutu) {
                o.n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS);
                oldu = o.n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
            } else {
                oldu = e.dokun(o.n);
            }
            if (!oldu) oldu = e.noktayaDokun(o.r.centerX(), o.r.centerY());
            kumandaBildir(oldu ? "👆 " + i.sayi + " (" + o.ad + ") dokunuldu." : i.sayi + " numaraya dokunamadım.");
            return;
        }
        if (!o.kutu) {
            kumandaBildir(i.sayi + " numara yazı kutusu değil (" + o.ad + ").");
            return;
        }
        o.n.refresh();
        o.n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS);
        o.n.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
        if (!e.doldur(o.n, i.ad)) {
            kumandaBildir(i.sayi + " numaraya yazamadım.");
            return;
        }
        sonYazma = System.currentTimeMillis();
        sonYazmaPaket = e.hedefPaket();
        if (!i.gonder) {
            kumandaBildir("⌨ Yazdım. \"Git\", \"aç\" ya da \"gönder\" deyin.");
            return;
        }
        final android.view.accessibility.AccessibilityNodeInfo kutu = o.n;
        ana.postDelayed(new Runnable() {
            @Override
            public void run() {
                EkranService e2 = EkranService.acik;
                boolean gitti = e2 != null && e2.gonderIkonu(kutu);
                kumandaBildir(gitti ? "↵ Yazdım ve gönderdim." : "Yazdım ama gönder ikonunu bulamadım; numarasını söyleyin.");
            }
        }, 450);
    }

    /** Komut hiçbir kalıba uymadıysa ekrandaki öğelerle yapay zekâya sorar; işlem onayla yapılır. */
    private boolean ekranAnla(final Komut k) {
        EkranService e = EkranService.acik;
        if (e == null || !ayar("ekranZeka", false) || !Gemini.hazir(this) || !cevrimici() || k.cumle.isEmpty()) return false;
        String paket = e.hedefPaket();
        if (!baskaUygulamaOnde(paket) || Analiz.hassasPaket(paket)) return false;
        final List<EkranService.Oge> liste = e.ogeleriTara();
        if (liste.isEmpty()) return false;
        numaralar = liste;
        numaraPaket = paket;
        final StringBuilder sb = new StringBuilder();
        for (int n = 0; n < liste.size(); n++) sb.append(n + 1).append(": ").append(liste.get(n).ad).append("\n");
        final int bu = komutSirasi;
        goster("Ekrana bakıp anlamaya çalışıyorum…");
        new Thread() {
            @Override
            public void run() {
                String yanit = "";
                try {
                    yanit = Gemini.ekranKarari(SahraService.this, k.cumle, sb.toString());
                } catch (Gemini.Hata ex) {
                    yanit = "YOK";
                }
                final String y = yanit.trim();
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor || bu != komutSirasi) return;
                        ekranKarariUygula(y, liste);
                    }
                });
            }
        }.start();
        return true;
    }

    private void ekranKarariUygula(String y, final List<EkranService.Oge> liste) {
        String h = Ayar.hitap(this);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(DOKUN|YAZGIT|YAZ)\\s+(\\d{1,2})(?:\\s+(.+))?$", java.util.regex.Pattern.DOTALL).matcher(y.trim());
        if (!m.find()) {
            soyle(h + ", bunu ekranda neye karşılık geldiğini anlayamadım. \"Ekranı numarala\" deyip numarayla söyleyebilirsiniz.");
            return;
        }
        final int n = Integer.parseInt(m.group(2));
        if (n < 1 || n > liste.size()) {
            soyle(h + ", bunu ekranda neye karşılık geldiğini anlayamadım.");
            return;
        }
        final EkranService.Oge o = liste.get(n - 1);
        final String eylem = m.group(1);
        final String metin = m.group(3) == null ? "" : m.group(3).trim();
        if (!eylem.equals("DOKUN") && (!o.kutu || metin.isEmpty())) {
            soyle(h + ", bunu ekranda neye karşılık geldiğini anlayamadım.");
            return;
        }
        final Runnable yap = new Runnable() {
            @Override
            public void run() {
                EkranService e = EkranService.acik;
                if (e == null) return;
                Kumanda.Istek ist = eylem.equals("DOKUN") ? Kumanda.coz(n + " e dokun")
                        : Kumanda.coz(n + " e " + metin + " yaz" + (eylem.equals("YAZGIT") ? " ve git" : ""));
                if (ist != null) numaraIsle(ist, e);
            }
        };
        boolean riskli = Komut.sade(o.ad).matches(".*(sil|kaldir|ode|satin|al\\b|gonder|paylas|onayla|delete|remove|pay|buy|send|purchase).*");
        String tarif = eylem.equals("DOKUN") ? n + " numaralı \"" + o.ad + "\" öğesine dokunayım mı?"
                : n + " numaralı kutuya \"" + metin + "\" yazayım" + (eylem.equals("YAZGIT") ? " ve göndereyim" : "") + " mı?";
        if (ayar("ekranOnay", true) || riskli || eylem.equals("YAZGIT")) onaySor(tarif, yap);
        else yap.run();
    }

    private boolean kumandaIsle(String cumle) {
        EkranService e0 = EkranService.acik;
        // Az önce bir kutuya yazıldıysa "git / aç / ara / gönder" o kutunun gönder ikonuna basar
        if (e0 != null && System.currentTimeMillis() - sonYazma < 180000 && Kumanda.gonderSozu(cumle)
                && baskaUygulamaOnde(e0.hedefPaket()) && e0.hedefPaket().equals(sonYazmaPaket)) {
            boolean oldu = e0.gonderIkonu(e0.kutuSec(true));
            sonYazma = oldu ? 0 : sonYazma;
            kumandaBildir(oldu ? "↵ Gönder ikonuna bastım." : "Gönder ikonunu bulamadım. \"Bu ekranı analiz et\" deyin ya da \"sağ üst simgesine dokun\" gibi yerini söyleyin.");
            return true;
        }
        Kumanda.Istek i = Kumanda.coz(cumle);
        if (i == null) return false;
        EkranService e = EkranService.acik;
        boolean gezinme = i.tur == Kumanda.Tur.ILERI || i.tur == Kumanda.Tur.ONCEKI
                || i.tur == Kumanda.Tur.ALT_SATIR || i.tur == Kumanda.Tur.UST_SATIR;
        // İçinde "afiş" geçen gezinme sözü ya da "kumanda modu" demek modu kendiliğinden açar
        boolean acar = i.tur == Kumanda.Tur.BASLAT || i.tur == Kumanda.Tur.KATEGORI || i.tur == Kumanda.Tur.KATEGORILER
                || gezinme && i.soz.contains("afis");
        // Yazı kutusu ve düğme komutları kumanda modu açık olmasa da öndeki uygulamada çalışır
        boolean icUygulama = i.tur == Kumanda.Tur.KUTU || i.tur == Kumanda.Tur.BAS || i.tur == Kumanda.Tur.YAZ_KUTU || i.tur == Kumanda.Tur.ARA
                || i.tur == Kumanda.Tur.NUM_AC || i.tur == Kumanda.Tur.NUM_KAPAT || i.tur == Kumanda.Tur.NUM_DOKUN || i.tur == Kumanda.Tur.NUM_YAZ
                || i.tur == Kumanda.Tur.IZGARA_AC || i.tur == Kumanda.Tur.IZGARA_DOKUN;
        if (icUygulama && e == null) {
            soyle(Ayar.hitap(this) + ", bunun için Sahra uygulamasından ekran kontrolü iznini açmalısınız.");
            return true;
        }
        if (icUygulama && !baskaUygulamaOnde(e.hedefPaket())) {
            soyle(Ayar.hitap(this) + ", önce bir uygulama ya da site açın, sonra komutu söyleyin.");
            return true;
        }
        if (!odak && !acar && !icUygulama) return false;
        if (e == null) {
            if (i.tur != Kumanda.Tur.BASLAT) return false;
            soyle(Ayar.hitap(this) + ", kumanda modu için Sahra uygulamasından ekran kontrolü iznini açın.");
            return true;
        }
        if (i.tur == Kumanda.Tur.CIK) {
            odakBitir();
            soyle("Kumanda modu kapandı " + Ayar.hitap(this) + ".");
            return true;
        }
        if (i.tur == Kumanda.Tur.ANA_EKRAN) {
            odakBitir();
            return false;
        }
        if (!baskaUygulamaOnde(e.hedefPaket())) {
            odakBitir();
            if (i.tur != Kumanda.Tur.BASLAT) return false;
            soyle(Ayar.hitap(this) + ", önce bir uygulama ya da site açın.");
            return true;
        }
        odak = true;
        ekraniOgren();
        switch (i.tur) {
            case BASLAT:
                soyle("Kumanda modu açık " + Ayar.hitap(this) + ". İlerle, aç, geri, kaydır, oynat ve durdur diyebilirsiniz. Bitirmek için kumandayı kapat deyin.");
                return true;
            case ILERI:
            case ONCEKI:
            case ALT_SATIR:
            case UST_SATIR:
                gez(e, i.tur, true);
                return true;
            case SEC:
                if (vurguOge == null) return false;
                vurguluyuAc(e);
                return true;
            case OYNAT:
                if (vurguOge != null) {
                    vurguluyuAc(e);
                } else if (dugmeyeDokun(e, "(?:oynat|play|izle|hemen izle|simdi izle|filmi izle|videoyu oynat(?: k)?|video oynat|play video(?: k)?|devam et|oynatmayi baslat)")) {
                    kumandaBildir("▶ Oynatılıyor");
                } else {
                    new Yurutucu(this).oynatTusu();
                    kumandaBildir("▶ Oynat tuşu gönderildi");
                }
                return true;
            case DURDUR:
                if (konusuyor) return false;
                if (!dugmeyeDokun(e, "(?:duraklat|durdur|pause|videoyu duraklat(?: k)?|pause video(?: k)?)")) {
                    new Yurutucu(this).tus(KeyEvent.KEYCODE_MEDIA_PAUSE);
                }
                kumandaBildir("⏸ Durduruldu");
                return true;
            case GERI:
                vurguBirak();
                e.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
                kumandaBildir("← Geri");
                return true;
            case KAYDIR_ASAGI:
            case KAYDIR_YUKARI:
                vurguBirak();
                e.kaydir(i.tur == Kumanda.Tur.KAYDIR_ASAGI);
                kumandaBildir(i.tur == Kumanda.Tur.KAYDIR_ASAGI ? "↓ Kaydırıldı" : "↑ Kaydırıldı");
                return true;
            case ILERI_SAR:
            case GERI_SAR: {
                boolean ileri = i.tur == Kumanda.Tur.ILERI_SAR;
                int sn = i.sayi > 0 ? i.sayi : 10;
                if (!e.saniyeSar(ileri, sn)) {
                    new Yurutucu(this).tus(ileri ? KeyEvent.KEYCODE_MEDIA_FAST_FORWARD : KeyEvent.KEYCODE_MEDIA_REWIND);
                    kumandaBildir(ileri ? "⏩ İleri sarma tuşu gönderildi" : "⏪ Geri sarma tuşu gönderildi");
                } else {
                    kumandaBildir((ileri ? "⏩ " : "⏪ ") + sn + " sn " + (ileri ? "ileri" : "geri") + " (video alanına dokunuldu)");
                }
                return true;
            }
            case NUM_AC:
                if (Analiz.hassasPaket(e.hedefPaket())) {
                    kumandaBildir("Bu uygulama bankacılık ya da güvenlikle ilgili olabilir; ekranı numaralamıyorum.");
                    return true;
                }
                numaralariGoster();
                return true;
            case NUM_KAPAT:
                izgaraKapat();
                kumandaBildir("Numaraları kapattım.");
                return true;
            case NUM_DOKUN:
            case NUM_YAZ:
                numaraIsle(i, e);
                return true;
            case IZGARA_AC:
                if (Analiz.hassasPaket(e.hedefPaket())) {
                    kumandaBildir("Bu uygulama bankacılık ya da güvenlikle ilgili olabilir; ızgara açmıyorum.");
                    return true;
                }
                if (izgara == null) izgara = new Izgara(this, pencereler);
                izgara.koordinat();
                numaraPaket = e.hedefPaket();
                ana.removeCallbacks(izgaraBekci);
                ana.postDelayed(izgaraBekci, 2000);
                kumandaBildir("Izgara açık. Örneğin \"C4'e dokun\" deyin. Kapatmak için \"ızgarayı kapat\".");
                return true;
            case IZGARA_DOKUN: {
                int sutun = i.ad.charAt(0) - 'A';
                int satir = i.sayi - 1;
                if (satir < 0 || satir >= Izgara.SATIR) {
                    kumandaBildir("Satır 1 ile " + Izgara.SATIR + " arasında olmalı.");
                    return true;
                }
                android.util.DisplayMetrics dm = ekran();
                float[] mr = Izgara.merkez(sutun, satir, dm.widthPixels, dm.heightPixels);
                kumandaBildir(e.noktayaDokun(mr[0], mr[1]) ? "👆 " + i.ad + " hücresine dokundum." : "Dokunamadım.");
                return true;
            }
            case KUTU: {
                android.view.accessibility.AccessibilityNodeInfo kutu = e.kutuSec(true);
                if (kutu == null) {
                    kumandaBildir("Ekranda yazı kutusu göremedim.");
                } else {
                    kutu.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS);
                    kutu.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
                    kumandaBildir("⌨ Kutuya dokundum. Söyleyin: \"... yaz\", sonra \"gönder\".");
                }
                return true;
            }
            case YAZ_KUTU: {
                final boolean gonder = i.sayi == 1;
                android.view.accessibility.AccessibilityNodeInfo kutu = e.kutuSec(true);
                if (kutu == null) {
                    kumandaBildir("Ekranda yazı kutusu göremedim.");
                } else if (gonder) {
                    kumandaBildir("⌨ Yazıp gönderiyorum…");
                    e.kutuyaYaz(kutu, i.ad, new EkranService.Sonuc() {
                        @Override
                        public void bitti(String mesaj) {
                            if (!mesaj.isEmpty()) kumandaBildir(mesaj);
                        }
                    });
                } else {
                    kutu.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_FOCUS);
                    kutu.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
                    boolean yazildi = e.doldur(kutu, i.ad);
                    if (yazildi) {
                        sonYazma = System.currentTimeMillis();
                        sonYazmaPaket = e.hedefPaket();
                    }
                    kumandaBildir(yazildi ? "⌨ Yazdım. \"Git\", \"aç\" ya da \"gönder\" deyin." : "Kutuya yazamadım.");
                }
                return true;
            }
            case BAS:
                kumandaBildir(e.dugmeyeBas(i.ad) ? "👆 \"" + i.ad + "\" düğmesine bastım." : "\"" + i.ad + "\" düğmesini bulamadım. \"Bu ekranı analiz et\" deyin, ne var söyleyeyim.");
                return true;
            case ARA:
                kumandaBildir("🔎 \"" + i.ad + "\" aranıyor…");
                e.icindeAra(i.ad, new EkranService.Sonuc() {
                    @Override
                    public void bitti(String mesaj) {
                        if (!mesaj.isEmpty()) kumandaBildir(mesaj);
                    }
                });
                return true;
            case SES_AC:
            case SES_ARTIR:
            case SES_AZALT:
            case SES_KAPAT:
                new Yurutucu(this).medyaSesi(i.tur);
                kumandaBildir(i.tur == Kumanda.Tur.SES_KAPAT ? "🔇 Ses kapatıldı"
                        : i.tur == Kumanda.Tur.SES_AZALT ? "🔉 Ses kısıldı" : "🔊 Ses açıldı");
                return true;
            case TAM_EKRAN:
                kumandaBildir(dugmeyeDokun(e, "(?:tam ekran(?: f)?|tam ekran yap|fullscreen|full screen|enter full ?screen(?: f)?)")
                        ? "Tam ekran" : "Tam ekran düğmesini göremedim; videoya bir kez dokunup tekrar deyin.");
                return true;
            case KATEGORILER:
                vurguBirak();
                kumandaBildir(dugmeyeDokun(e, "(?:kategoriler|kategori|film kategorileri|turler|film turleri|menu|menuyu ac|ana menu|open menu)")
                        ? "Kategoriler açılıyor" : "Kategori ya da menü düğmesi göremedim.");
                return true;
            case KATEGORI: {
                vurguBirak();
                List<AccessibilityNodeInfo> nodlar = new ArrayList<AccessibilityNodeInfo>();
                List<Secim.Oge> ogeler = new ArrayList<Secim.Oge>();
                e.secilebilirler(nodlar, ogeler);
                int y = Secim.adla(ogeler, i.ad);
                if (y >= 0 && e.dokun(nodlar.get(y))) kumandaBildir(i.ad + " açılıyor");
                else soyle(Ayar.hitap(this) + ", ekranda " + i.ad + " kategorisini göremedim. Önce kategoriler deyin ya da kaydırın.");
                return true;
            }
            default:
                return false;
        }
    }

    private boolean dugmeyeDokun(EkranService e, String desen) {
        List<AccessibilityNodeInfo> nodlar = new ArrayList<AccessibilityNodeInfo>();
        List<Secim.Oge> ogeler = new ArrayList<Secim.Oge>();
        e.secilebilirler(nodlar, ogeler);
        int y = Secim.dugme(ogeler, desen);
        return y >= 0 && e.dokun(nodlar.get(y));
    }

    /** Vurguyu sıradaki afişe taşır; ekranda kalmadıysa bir kez kaydırıp yeniden bakar. */
    private void gez(final EkranService e, final Kumanda.Tur yon, boolean kaydirabilir) {
        List<AccessibilityNodeInfo> nodlar = new ArrayList<AccessibilityNodeInfo>();
        List<Secim.Oge> ogeler = new ArrayList<Secim.Oge>();
        e.secilebilirler(nodlar, ogeler);
        List<Secim.Oge> liste = Secim.gezilecekler(ogeler, ekran().widthPixels, ekran().heightPixels);
        int simdiki = -1;
        for (int n = 0; vurguOge != null && n < liste.size(); n++) {
            if (liste.get(n).ayni(vurguOge)) simdiki = n;
        }
        int y = Kumanda.tasi(liste, simdiki, yon);
        if (y < 0) {
            if (!kaydirabilir) {
                kumandaBildir("Bu yönde başka afiş göremedim.");
                return;
            }
            final boolean asagi = yon == Kumanda.Tur.ILERI || yon == Kumanda.Tur.ALT_SATIR;
            final List<String> eski = new ArrayList<String>();
            for (Secim.Oge o : liste) eski.add(o.ad);
            vurguBirak();
            e.kaydir(asagi);
            kumandaBildir(asagi ? "↓ Kaydırıyorum" : "↑ Kaydırıyorum");
            final int sira = komutSirasi;
            ana.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (calisiyor && odak && sira == komutSirasi) kaydirmaSonrasi(e, asagi, eski);
                }
            }, 1300);
            return;
        }
        vurgula(nodlar.get(ogeler.indexOf(liste.get(y))), liste.get(y), (y + 1) + "/" + liste.size());
    }

    /** Kaydırınca daha önce görünmeyen ilk (yukarı giderken son) afiş seçilir. */
    private void kaydirmaSonrasi(EkranService e, boolean asagi, List<String> eski) {
        List<AccessibilityNodeInfo> nodlar = new ArrayList<AccessibilityNodeInfo>();
        List<Secim.Oge> ogeler = new ArrayList<Secim.Oge>();
        e.secilebilirler(nodlar, ogeler);
        List<Secim.Oge> liste = Secim.gezilecekler(ogeler, ekran().widthPixels, ekran().heightPixels);
        if (liste.isEmpty()) {
            kumandaBildir("Seçilecek afiş göremedim.");
            return;
        }
        int y = asagi ? 0 : liste.size() - 1;
        for (int n = 0; n < liste.size(); n++) {
            int s = asagi ? n : liste.size() - 1 - n;
            if (!liste.get(s).ad.isEmpty() && !eski.contains(liste.get(s).ad)) {
                y = s;
                break;
            }
        }
        vurgula(nodlar.get(ogeler.indexOf(liste.get(y))), liste.get(y), (y + 1) + "/" + liste.size());
    }

    private void vurgula(AccessibilityNodeInfo n, Secim.Oge o, String sira) {
        if (vurgu == null) vurgu = new Vurgu(this, pencereler);
        vurguNod = n;
        vurguOge = o;
        vurgu.goster(new Rect(o.sol, o.ust, o.sag, o.alt));
        ana.removeCallbacks(vurguSil);
        ana.postDelayed(vurguSil, 30000);
        String ad = Secim.kisaAd(o.ad);
        kumandaBildir(sira + (ad.isEmpty() ? "" : "  " + ad) + "\nAçmak için: aç");
    }

    /** Ekran bu arada değiştiyse eski çerçeveye dokunulmaz. */
    private void vurguluyuAc(EkranService e) {
        AccessibilityNodeInfo n = vurguNod;
        Secim.Oge o = vurguOge;
        vurguBirak();
        Rect r = new Rect();
        if (n != null && n.refresh() && n.isVisibleToUser()) n.getBoundsInScreen(r);
        if (o == null || !r.equals(new Rect(o.sol, o.ust, o.sag, o.alt)) || !e.dokun(n)) {
            kumandaBildir("Ekran değişti. İlerle deyip yeniden seçin.");
            return;
        }
        String ad = Secim.kisaAd(o.ad);
        kumandaBildir(ad.isEmpty() ? "Açılıyor" : ad + " açılıyor");
    }

    private void dinlemeKipi(boolean arkada) {
        Ayar.al(this).edit().putBoolean("surekli", arkada).apply();
        if (!arkada) dinlemeyiBirak();
        bildirim();
    }

    /** Adımlar sırayla, uygulamaların açılmasına zaman tanıyarak çalışır. */
    private void ozelCalistir(final Ozel ozel) {
        List<String> adimlar = Ozel.adimlar(ozel.isler);
        final List<String> cevaplar = new ArrayList<String>();
        long bekle = 0;
        for (final String adim : adimlar) {
            Runnable r = new Runnable() {
                @Override
                public void run() {
                    tekKomut(Komut.coz(adim), cevaplar);
                }
            };
            sirada.add(r);
            ana.postDelayed(r, bekle);
            bekle += 1800;
        }
        Runnable son = new Runnable() {
            @Override
            public void run() {
                String soz = ozel.cevap.isEmpty() ? TextUtils.join("\n", cevaplar) : ozel.cevap;
                // Soru adımı kendi cevabını söyler; üstüne konuşulmaz
                // Kendi cevabını söyleyen adım (alarm, hava gibi) da kesilmez
                if (soz.isEmpty() && (pencere.acik() || konusuyor)) return;
                soyle(soz.isEmpty() ? "Tamam " + Ayar.hitap(SahraService.this) + "." : soz);
            }
        };
        sirada.add(son);
        ana.postDelayed(son, Math.max(0, bekle - 1500));
    }

    /** toplanan null değilse cevap hemen söylenmez, listeye eklenir. */
    private void tekKomut(Komut k, List<String> toplanan) {
        if (k.tur == Komut.Tur.ASAGI || k.tur == Komut.Tur.YUKARI || k.tur == Komut.Tur.TIKLA || k.tur == Komut.Tur.EKRAN_OKU) ekraniOgren();
        String secimCevabi = ekrandanSec(k);
        if (secimCevabi != null) {
            if (toplanan == null) soyle(secimCevabi);
            else toplanan.add(secimCevabi);
            return;
        }
        String cevap = "Tamam " + Ayar.hitap(this) + ".";
        switch (k.tur) {
            case KAPAN:
                stopSelf();
                return;
            case MUZIK_GOSTERI: {
                String[] p = k.metin.split(":");
                boolean ac = p[1].equals("ac");
                if (p[0].equals("ritim") || p[0].equals("serbest")) {
                    boolean a = p[1].equals("ac");
                    Ayar.al(this).edit().putBoolean("muzikRitim", a).putBoolean("muzikSerbest", a && p[0].equals("serbest"))
                            .putBoolean("muzikModu", true).apply();
                    muzikOnay = muzikSarki;
                    cevap = (!a ? "Mod 1'e döndüm " : p[0].equals("serbest") ? "Serbest stil, disko ve konfeti açık " : "Ritim moduna geçtim ") + Ayar.hitap(this) + ".";
                    break;
                }
                if (p[0].equals("sor")) {
                    Ayar.al(this).edit().putBoolean("muzikSor", p[1].equals("ac")).apply();
                    cevap = p[1].equals("ac") ? "Dansa başlamadan önce soracağım " + Ayar.hitap(this) + "." : "Sormadan dans edeceğim " + Ayar.hitap(this) + ".";
                    break;
                }
                if (p[1].equals("ac")) muzikOnay = muzikSarki;
                String anahtar = p[0].equals("dans") ? "muzikDans" : p[0].equals("baslik") ? "muzikBaslik" : p[0].equals("mod") ? "muzikModu" : "muzikEfekt";
                Ayar.al(this).edit().putBoolean(anahtar, ac).apply();
                String ad = p[0].equals("dans") ? "dansı" : p[0].equals("baslik") ? "şarkı adını" : p[0].equals("mod") ? "müzik modunu" : "müzik efektini";
                cevap = (ac ? "Açtım " : "Kapattım ") + Ayar.hitap(this) + ", " + ad + ".";
                break;
            }
            case DINLEME: {
                boolean arkada = k.metin.equals("ac");
                dinlemeKipi(arkada);
                cevap = arkada ? "Arkada dinliyorum " + Ayar.hitap(this) + ". Komuta " + Ayar.ad(this) + " diye başlayın."
                        : "Arkada dinlemeyi kapattım " + Ayar.hitap(this) + ". Robota dokunarak konuşabilirsiniz.";
                break;
            }
            case BUYU:
            case KUCUL:
                boyutla(Ayar.boyut(this) + (k.tur == Komut.Tur.BUYU ? 20 : -20));
                break;
            case RENK:
                Ayar.al(this).edit().putString("renk", k.metin).apply();
                durum();
                break;
            case SES_DEGISTIR:
                sesDegistir();
                return;
            case DAVRANIS:
                Ayar.al(this).edit().putString("davranis", k.metin).apply();
                durum();
                break;
            case PENCERE_KAPAT:
                pencere.kapat();
                break;
            case HAVA:
            case KUR:
                veriSoyle(k.tur == Komut.Tur.HAVA);
                return;
            case EFEKT:
                efektOynat(k.metin);
                break;
            case GUZEL_SOZ:
                if (k.metin == null || k.metin.isEmpty()) {
                    cevap = Ayar.hitap(this) + ". " + Pano.soz(this);
                } else {
                    cevap = kategoriSozu(k.metin);
                }
                break;
            case ANALIZ:
                analizYap(k.metin);
                return;
            case OKUMA_DUR:
                sustur();
                goster("Okumayı durdurdum.");
                if (surekli()) ana.postDelayed(yenidenDinle, 600);
                return;
            case EKRAN_OKU:
                // Pencere açıksa arkadaki uygulama değil, penceredeki yazı okunur
                if (pencere.acik()) {
                    duyulan = "";
                    yazi.setVisibility(View.GONE);
                    pencereyiOku();
                    return;
                }
                cevap = new Yurutucu(this).uygula(k);
                break;
            case SORU:
            case GOOGLE_SORU:
            case YAPAY_SORU:
                sor(k);
                return;
            case ALARM:
                alarmKur(k.metin);
                return;
            case ZAMANLAYICI:
                zamanlayiciKur(k.metin);
                return;
            case HATIRLAT:
                hatirlat(k.metin);
                return;
            case ARA:
                kisiAra(k.metin);
                return;
            case OZET:
                sabahOzeti();
                return;
            case BILDIRIM_OKU:
                bildirimOku();
                return;
            case NOT_AL:
                notAl(k.metin);
                return;
            case NOT_OKU: {
                List<String> notlar = Notlar.liste(this);
                if (notlar.isEmpty()) {
                    cevap = Ayar.hitap(this) + ", kayıtlı notunuz yok.";
                    break;
                }
                int ilk = Math.max(0, notlar.size() - 10);
                uzunSoyle(notlar.size() + " notunuz var" + (ilk > 0 ? ", son 10 tanesi" : "") + ".\n"
                        + TextUtils.join(".\n", notlar.subList(ilk, notlar.size())));
                return;
            }
            case NOT_SIL:
                onaySor("Bütün notlar silinsin mi, " + Ayar.hitap(this) + "?", new Runnable() {
                    @Override
                    public void run() {
                        Notlar.kaydet(SahraService.this, new ArrayList<String>());
                        soyle("Notlar silindi.");
                    }
                });
                return;
            case CEVIR:
                ceviri(k.metin);
                return;
            case ARABA:
                arabaModu(k.metin.equals("ac"));
                cevap = k.metin.equals("ac") ? "Araba modu açıldı " + Ayar.hitap(this) + "."
                        : "Araba modu kapandı " + Ayar.hitap(this) + ".";
                break;
            case HAFIZA_SIL:
                Hafiza.temizle();
                Beyin.unut();
                cevap = "Konuştuklarımızı unuttum " + Ayar.hitap(this) + ".";
                break;
            case BILINMIYOR:
                if (toplanan == null && ekranAnla(k)) return;
                if (toplanan == null && ayar("serbest", false) && Gemini.hazir(this) && cevrimici()) {
                    serbestAnla(k);
                    return;
                }
                // Üst üste iki anlaşılmayan sözde yeniden dinlemeye geçilmez; ortam sesi döngü kurmasın
                boolean ustUste = !anlasilmayan.isEmpty() && System.currentTimeMillis() - anlasilmayanZaman < 45000;
                if (ustUste) anlasilmayan = "";
                if (!ustUste && toplanan == null && Profil.ogrenmeAcik(this) && !k.cumle.isEmpty()) {
                    anlasilmayan = k.cumle;
                    anlasilmayanZaman = System.currentTimeMillis();
                    komutBekle = true;
                    soyle(Ayar.hitap(this) + ", bunu henüz bilmiyorum. Ne yapmamı istediğinizi şimdi söylerseniz öğrenebilirim.");
                    return;
                }
                cevap = new Yurutucu(this).uygula(k);
                break;
            case FORM_DOLDUR:
                formDoldur(k.metin);
                return;
            case WEB_ARA:
                Beyin.aramaYapildi(k.metin, System.currentTimeMillis());
                cevap = new Yurutucu(this).uygula(k);
                odakBaslat();
                break;
            case YAZ:
                cevap = new Yurutucu(this).uygula(k);
                if (EkranService.acik != null && baskaUygulamaOnde(EkranService.acik.hedefPaket()) && !cevap.contains("önce yazı kutusuna")) {
                    sonYazma = System.currentTimeMillis();
                    sonYazmaPaket = EkranService.acik.hedefPaket();
                    odakBaslat();
                    cevap = cevap.replace("Göndermem için gönder deyin.", "Çalıştırmak için \"git\", \"aç\" ya da \"gönder\" deyin.");
                }
                break;
            case YOUTUBE:
            case UYGULAMA_AC:
            case ANA_EKRAN:
                // Başka yere geçildi: yalnız "aç" artık eski aramayı kastetmez
                Beyin.unut();
                cevap = new Yurutucu(this).uygula(k);
                if (k.tur == Komut.Tur.ANA_EKRAN) odakBitir();
                else if (k.tur == Komut.Tur.YOUTUBE || Uygulamalar.bul(this, k.metin) != null) odakBaslat();
                break;
            default:
                cevap = new Yurutucu(this).uygula(k);
        }
        if (toplanan == null) {
            soyle(cevap);
        } else {
            toplanan.add(cevap);
        }
    }

    private void konusmaKur() {
        TextToSpeech.OnInitListener hazir = new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int sonuc) {
                if (sonuc != TextToSpeech.SUCCESS) return;
                konusma.setLanguage(new Locale("tr", "TR"));
                konusma.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { }
                    @Override public void onDone(String id) { bitti(); }
                    @Override public void onError(String id) { sesHatasi(); }
                });
                konusmaHazir = true;
                if (bekleyenSoz != null) konus(bekleyenSoz);
                bekleyenSoz = null;
            }
        };
        // Google ses motoru varsa onu kullan; Türkçe sesleri genelde daha doğaldır
        konusma = Ses.googleVar(this) ? new TextToSpeech(this, hazir, Ses.GOOGLE) : new TextToSpeech(this, hazir);
    }

    /** İnternetli ses başarısız olursa aynı cümle telefondaki sesle söylenir. */
    private void sesHatasi() {
        ana.post(new Runnable() {
            @Override
            public void run() {
                if (!yerelSes && !sonSoz.isEmpty()) {
                    yerelSes = true;
                    seslendir(sonSoz);
                } else {
                    bitti();
                }
            }
        });
    }

    private void sesDegistir() {
        if (!konusmaHazir) return;
        List<Voice> sesler = Ses.turkce(konusma, cevrimici());
        if (sesler.size() < 2) {
            soyle(Ayar.hitap(this) + ", telefonda başka Türkçe ses bulamadım. Ses ayarlarından indirebilirsiniz.");
            return;
        }
        Voice simdiki = Ses.sec(this, sesler);
        int sira = (sesler.indexOf(simdiki) + 1) % sesler.size();
        Ayar.al(this).edit().putString("ses", sesler.get(sira).getName()).apply();
        soyle("Merhaba " + Ayar.hitap(this) + ". Bu, " + sesler.size() + " sesten " + (sira + 1) + " numaralı olanı.");
    }

    private void bitti() {
        ana.post(new Runnable() {
            @Override
            public void run() {
                if (konusma != null && konusma.isSpeaking()) return;
                if (konusuyor && !okumaKuyrugu.isEmpty()) {
                    yerelSes = false;
                    sonSoz = okumaKuyrugu.remove(0);
                    seslendir(sonSoz);
                    return;
                }
                konusuyor = false;
                durum();
                if (komutBekle) {
                    // Yalnızca adı söylendi: sıradaki cümle "Sahra" demeden komut sayılır
                    komutBekle = false;
                    dinle(true);
                    return;
                }
                if (surekli()) ana.postDelayed(yenidenDinle, 600);
            }
        });
    }

    private void soyle(String metin) {
        tepkiKonusuyor = false;
        // Balonda hem duyulan komut hem cevap görünür
        goster(duyulan.isEmpty() ? metin : "Siz: " + duyulan + "\n\n" + Ayar.ad(this) + ": " + metin);
        duyulan = "";
        konus(metin);
    }

    /**
     * Soruyu arka planda cevaplar. Anahtar varsa önce Gemini'ye sorulur; olmazsa
     * "kim, nedir" soruları Vikipedi'de, diğerleri Google'da açılır.
     */
    private void sor(final Komut k) {
        duyulan = "";
        ana.removeCallbacks(yaziGizle);
        yazi.setVisibility(View.GONE);
        if (!cevrimici()) {
            soyle(Ayar.hitap(this) + ", bunu araştırmak için internet gerekiyor.");
            return;
        }
        final boolean acikca = k.tur == Komut.Tur.YAPAY_SORU;
        if (acikca && !Gemini.hazir(this)) {
            soyle(Ayar.hitap(this) + ", önce Sahra uygulamasından Gemini anahtarınızı kaydedin.");
            return;
        }
        final String soru = acikca ? k.metin : k.cumle;
        final boolean yapay = Gemini.hazir(this) && (acikca || !Veri.guncelSoru(soru));
        if (!yapay && k.tur == Komut.Tur.GOOGLE_SORU) {
            googleGoster(k.metin);
            return;
        }
        final boolean hatirlasin = ayar("hafiza", false);
        final List<String[]> gecmis = hatirlasin
                ? Hafiza.al(Ayar.al(this).getInt("hsure", 5), System.currentTimeMillis()) : new ArrayList<String[]>();
        final int numara = pencere.yukleniyor(soru);
        new Thread() {
            @Override
            public void run() {
                Bilgi.Sonuc bulunan = null;
                String sorun = "";
                if (yapay) {
                    try {
                        String cevap = Gemini.sor(SahraService.this, soru, gecmis);
                        bulunan = new Bilgi.Sonuc();
                        bulunan.baslik = soru;
                        bulunan.metin = cevap;
                        bulunan.resim = "";
                        bulunan.kaynak = "Gemini (yapay zekâ, yanlış olabilir)";
                    } catch (Gemini.Hata e) {
                        sorun = e.getMessage();
                    }
                }
                if (bulunan == null && k.tur == Komut.Tur.SORU) {
                    try {
                        bulunan = Bilgi.ara(k.metin);
                    } catch (IOException | JSONException e) {
                        // Aşağıda Google sonuçlarına geçilir
                    }
                }
                final Bilgi.Sonuc s = bulunan;
                final String hata = sorun;
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor || !pencere.guncel(numara)) return;
                        if (s != null) {
                            pencere.goster(s);
                            sonCevap = s.metin;
                            if (hatirlasin) Hafiza.ekle(soru, s.metin, System.currentTimeMillis());
                            // Yapay zekâ cevabı kısadır, tamamı okunur; ansiklopedi metninin başı okunur
                            List<String> parcalar = Sayfa.bol(s.metin, 350);
                            konus(parcalar.get(0), true);
                            if (s.kaynak.startsWith("Gemini")) okumaKuyrugu.addAll(parcalar.subList(1, parcalar.size()));
                        } else if (acikca) {
                            pencere.yaz(hata);
                            konus(hata);
                        } else {
                            googleGoster(k.metin);
                        }
                        // Gemini kullanılamadıysa nedeni balonda görünür
                        if (!hata.isEmpty() && !acikca) goster(hata);
                    }
                });
            }
        }.start();
    }

    // ---------- Onay ve ek bilgi isteme ----------

    /** Sahra'nın sorusuna verilen cevap. false dönerse cümle yeni komut sayılır. */
    private interface Girdi {
        boolean al(String cumle);
    }

    private Girdi bekleyenGirdi;
    private long bekleyenZaman;
    private int komutSirasi;
    private CevrimiciSes netSes;
    private UyandirmaMotoru motor;
    private boolean motorHatasi;
    private boolean netUygun;
    private long netEngel;
    private String sonCevap = "";

    /** Soruyu söyler ve ardından cevabı dinler. */
    private void bekle(String soru, Girdi girdi) {
        for (Runnable r : sirada) ana.removeCallbacks(r);
        sirada.clear();
        bekleyenGirdi = girdi;
        bekleyenZaman = System.currentTimeMillis();
        komutBekle = true;
        soyle(soru);
    }

    /** Yalnızca açık bir "evet" işi yapar. */
    private void onaySor(String soru, final Runnable evet) {
        bekle(soru + "\n(Evet ya da hayır deyin.)", new Girdi() {
            @Override
            public boolean al(String cumle) {
                int c = Onay.coz(cumle);
                if (c == 1) {
                    evet.run();
                } else if (c == -1) {
                    soyle("Vazgeçtim " + Ayar.hitap(SahraService.this) + ".");
                }
                return c != 0;
            }
        });
    }

    private static boolean vazgecti(String cumle) {
        return Onay.coz(cumle) == -1;
    }

    private void uzunSoyle(String metin) {
        goster(duyulan.isEmpty() ? metin : "Siz: " + duyulan + "\n\n" + Ayar.ad(this) + ": " + metin);
        duyulan = "";
        List<String> parcalar = Sayfa.bol(metin, 350);
        konus(parcalar.get(0));
        okumaKuyrugu.addAll(parcalar.subList(1, parcalar.size()));
    }

    private void acikSoyle(String metin, boolean paylasilabilir) {
        goster(duyulan.isEmpty() ? metin : "Siz: " + duyulan + "\n\n" + Ayar.ad(this) + ": " + metin);
        duyulan = "";
        konus(metin, paylasilabilir);
    }

    // ---------- Saat ----------

    private boolean saatKapali() {
        if (ayar("alarm", true)) return false;
        soyle("Alarm komutları kapalı " + Ayar.hitap(this) + ". Alarm ve hatırlatıcı bölümünden açabilirsiniz.");
        return true;
    }

    private static int simdiDakika() {
        Calendar t = Calendar.getInstance();
        return t.get(Calendar.HOUR_OF_DAY) * 60 + t.get(Calendar.MINUTE);
    }

    private void alarmKur(String istek) {
        if (saatKapali()) return;
        if (istek.isEmpty()) {
            bekle("Saat kaça kurayım, " + Ayar.hitap(this) + "?", new Girdi() {
                @Override
                public boolean al(String cumle) {
                    int dk = Zaman.saat(Komut.sade(cumle));
                    if (dk >= 0) alarmKur(String.valueOf(dk));
                    else if (vazgecti(cumle)) soyle("Vazgeçtim.");
                    return dk >= 0 || vazgecti(cumle);
                }
            });
            return;
        }
        // "+saniye": şimdiden sonrası
        int dk = istek.startsWith("+") ? (simdiDakika() + (Integer.parseInt(istek.substring(1)) + 59) / 60) % 1440
                : Integer.parseInt(istek);
        soyle(Eylemler.alarm(this, dk, "Sahra")
                ? "Tamam " + Ayar.hitap(this) + ", saat " + Zaman.yaz(dk) + " için alarm kuruyorum."
                : Ayar.hitap(this) + ", saat uygulaması alarm isteğini açamadı.");
    }

    private void zamanlayiciKur(String istek) {
        if (saatKapali()) return;
        if (istek.isEmpty()) {
            bekle("Kaç dakika sayayım?", new Girdi() {
                @Override
                public boolean al(String cumle) {
                    String s = Komut.sade(cumle);
                    int sure = Zaman.sure(s);
                    if (sure == 0 && Zaman.rakamla(s).matches("\\d{1,3}")) sure = Integer.parseInt(Zaman.rakamla(s)) * 60;
                    if (sure > 0) zamanlayiciKur(String.valueOf(sure));
                    else if (vazgecti(cumle)) soyle("Vazgeçtim.");
                    return sure > 0 || vazgecti(cumle);
                }
            });
            return;
        }
        int sure = Integer.parseInt(istek);
        soyle(Eylemler.zamanlayici(this, sure, "Sahra")
                ? "Tamam " + Ayar.hitap(this) + ", " + Zaman.sureYaz(sure) + " sayıyorum."
                : Ayar.hitap(this) + ", saat uygulaması zamanlayıcıyı açamadı.");
    }

    /** Yakın hatırlatmalar saat uygulamasına, ileri tarihliler takvime gider. */
    private void hatirlat(final String cumle) {
        if (saatKapali()) return;
        String s = Komut.sade(cumle);
        String konu = Zaman.hatirlatKonusu(cumle);
        if (konu.isEmpty()) konu = "Hatırlatma";
        int sure = s.contains("sonra") ? Zaman.sure(s) : 0;
        int saat = Zaman.saat(s);
        String h = Ayar.hitap(this);
        if (s.matches(".*\\b(yarin|haftaya|gun sonra|pazartesi|sali|carsamba|persembe|cuma|cumartesi|pazar)\\b.*")) {
            long baslangic = 0;
            if (s.contains("yarin")) {
                Calendar t = Calendar.getInstance();
                t.add(Calendar.DAY_OF_MONTH, 1);
                int dk = saat < 0 ? 9 * 60 : saat;
                t.set(Calendar.HOUR_OF_DAY, dk / 60);
                t.set(Calendar.MINUTE, dk % 60);
                t.set(Calendar.SECOND, 0);
                baslangic = t.getTimeInMillis();
            }
            soyle(Eylemler.takvimeEkle(this, baslangic, konu)
                    ? h + ", takvimi açtım. Tarihi kontrol edip kaydedin."
                    : h + ", takvim uygulaması açılamadı.");
        } else if (sure > 0) {
            boolean oldu = sure <= 3600 ? Eylemler.zamanlayici(this, sure, konu)
                    : Eylemler.alarm(this, (simdiDakika() + sure / 60) % 1440, konu);
            soyle(oldu ? "Tamam " + h + ", " + Zaman.sureYaz(sure) + " sonra “" + konu + "” için uyaracağım."
                    : h + ", saat uygulaması açılamadı.");
        } else if (saat >= 0) {
            int dk = Zaman.yakinSaat(s, saat, simdiDakika());
            soyle(Eylemler.alarm(this, dk, konu)
                    ? "Tamam " + h + ", saat " + Zaman.yaz(dk) + " için “" + konu + "” alarmı kuruyorum."
                    : h + ", saat uygulaması açılamadı.");
        } else {
            bekle("Ne zaman hatırlatayım?", new Girdi() {
                @Override
                public boolean al(String zaman) {
                    String z = Komut.sade(zaman);
                    if (vazgecti(zaman)) {
                        soyle("Vazgeçtim.");
                        return true;
                    }
                    if (Zaman.saat(z) < 0 && Zaman.sure(z) == 0) return false;
                    hatirlat(zaman + " " + cumle);
                    return true;
                }
            });
        }
    }

    // ---------- Arama ----------

    private void kisiAra(final String soylenen) {
        final String h = Ayar.hitap(this);
        final String numara = soylenen.replaceAll("[^0-9+]", "");
        if (numara.length() >= 7 && soylenen.matches("[0-9+ ()-]+(['’]\\S*)?")) {
            araOnayi(numara, numara);
            return;
        }
        if (!Eylemler.izinVar(this, Manifest.permission.READ_CONTACTS)) {
            soyle(h + ", önce Sahra uygulamasının Arama bölümünden rehber izni verin.");
            return;
        }
        final int bu = komutSirasi;
        final String istek = duyulan;
        duyulan = "";
        new Thread() {
            @Override
            public void run() {
                List<String[]> bulunan = new ArrayList<String[]>();
                try {
                    bulunan = Eylemler.kisiler(SahraService.this, soylenen);
                } catch (RuntimeException e) {
                    // Rehber okunamazsa kişi bulunamadı denir
                }
                final List<String[]> l = bulunan;
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor || bu != komutSirasi) return;
                        duyulan = istek;
                        if (l.isEmpty()) {
                            soyle(h + ", rehberde “" + soylenen + "” bulamadım.");
                        } else if (l.size() == 1) {
                            araOnayi(l.get(0)[0], l.get(0)[1]);
                        } else {
                            kisiSec(l.subList(0, Math.min(5, l.size())));
                        }
                    }
                });
            }
        }.start();
    }

    private void kisiSec(final List<String[]> l) {
        final List<String> adlar = new ArrayList<String>();
        StringBuilder soru = new StringBuilder("Hangisini arayayım?");
        for (String[] k : l) {
            adlar.add(k[0]);
            soru.append('\n').append(adlar.size()).append(". ").append(k[0]);
        }
        bekle(soru.toString(), new Girdi() {
            @Override
            public boolean al(String cumle) {
                int i = Onay.sira(cumle, adlar);
                if (i >= 0) araOnayi(l.get(i)[0], l.get(i)[1]);
                else if (vazgecti(cumle)) soyle("Vazgeçtim.");
                return i >= 0 || vazgecti(cumle);
            }
        });
    }

    private void araOnayi(final String ad, final String numara) {
        onaySor("“" + ad + "” aransın mı, " + Ayar.hitap(this) + "?", new Runnable() {
            @Override
            public void run() {
                duyulan = "";
                boolean dogrudan = Eylemler.ara(SahraService.this, numara);
                goster(dogrudan ? ad + " aranıyor." : "Numarayı yazdım, arama düğmesine siz basın.");
            }
        });
    }

    // ---------- Sabah özeti, bildirim, not, çeviri ----------

    private void sabahOzeti() {
        final int bu = komutSirasi;
        final String istek = duyulan;
        duyulan = "";
        goster("Özeti hazırlıyorum…");
        new Thread() {
            @Override
            public void run() {
                Pano.yenile(SahraService.this);
                final List<String> takvim = ayar("stak", false) ? Eylemler.bugun(SahraService.this) : null;
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor || bu != komutSirasi) return;
                        StringBuilder o = new StringBuilder("Günaydın " + Ayar.hitap(SahraService.this) + ".");
                        if (ayar("shava", true) && !Pano.hava(SahraService.this).isEmpty()) {
                            o.append("\nHava: ").append(Pano.hava(SahraService.this)).append('.');
                        }
                        if (ayar("skur", true) && !Pano.kurlar(SahraService.this).isEmpty()) {
                            o.append('\n').append(Pano.kurlar(SahraService.this).replace("≈", "yaklaşık"));
                        }
                        if (ayar("stak", false)) {
                            if (takvim == null) o.append("\nTakvimi okuyamadım; izni kontrol edin.");
                            else if (takvim.isEmpty()) o.append("\nBugün için takvimde kayıt yok.");
                            else o.append("\nBugün: ").append(TextUtils.join("; ", takvim)).append('.');
                        }
                        if (ayar("ssoz", true)) o.append("\nGünün sözü: ").append(Pano.soz(SahraService.this, 200)).append('.');
                        duyulan = istek;
                        uzunSoyle(o.toString());
                    }
                });
            }
        }.start();
    }

    private void bildirimOku() {
        String h = Ayar.hitap(this);
        if (!ayar("bildirim", false) || !BildirimService.erisimVar(this)) {
            soyle(h + ", önce Bildirim okuma bölümünden özelliği ve bildirim erişimini açın.");
            return;
        }
        List<BildirimService.Kayit> l = BildirimService.al(this);
        if (l.isEmpty()) {
            soyle(h + ", seçtiğiniz uygulamalardan yeni bildirim yok.");
            return;
        }
        StringBuilder s = new StringBuilder(l.size() + " bildirim var.");
        for (BildirimService.Kayit k : l) s.append('\n').append(k.oku()).append('.');
        uzunSoyle(s.toString());
    }

    private void notAl(String metin) {
        if (metin.isEmpty()) {
            bekle("Ne not edeyim?", new Girdi() {
                @Override
                public boolean al(String cumle) {
                    if (vazgecti(cumle)) soyle("Vazgeçtim.");
                    else notAl(cumle);
                    return true;
                }
            });
            return;
        }
        Notlar.ekle(this, metin);
        soyle("Not aldım " + Ayar.hitap(this) + ": " + metin);
    }

    private void ceviri(String istek) {
        final int ayrac = istek.indexOf('|');
        final String dil = istek.substring(0, ayrac);
        String metin = istek.substring(ayrac + 1);
        if (metin.isEmpty()) metin = sonCevap;
        final String h = Ayar.hitap(this);
        if (!Gemini.hazir(this) || !cevrimici()) {
            soyle(h + ", çeviri için internet ve Gemini anahtarı gerekiyor.");
            return;
        }
        if (metin.isEmpty()) {
            bekle("Neyi çevireyim?", new Girdi() {
                @Override
                public boolean al(String cumle) {
                    if (vazgecti(cumle)) soyle("Vazgeçtim.");
                    else ceviri(dil + "|" + cumle);
                    return true;
                }
            });
            return;
        }
        final String asil = metin;
        final String adi = dilAdi(dil);
        final int bu = komutSirasi;
        duyulan = "";
        goster("Çeviriyorum…");
        new Thread() {
            @Override
            public void run() {
                String sonuc = null;
                String sorun = "";
                try {
                    sonuc = Gemini.cevir(SahraService.this, adi, asil);
                } catch (Gemini.Hata e) {
                    sorun = e.getMessage();
                }
                final String c = sonuc;
                final String hata = sorun;
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor || bu != komutSirasi) return;
                        if (c == null) {
                            soyle(hata);
                            return;
                        }
                        goster(adi + ": " + c);
                        konus(c, true);
                        // Telefon sesiyle okunacaksa hedef dilin sesi kullanılır
                        if (konusmaHazir && !"turkce".equals(dil) && !ayar("sesNet", false)) {
                            konusma.stop();
                            konusma.setLanguage(Locale.forLanguageTag(dilKodu(dil)));
                            konusma.speak(c, TextToSpeech.QUEUE_FLUSH, null, "sahra");
                        }
                    }
                });
            }
        }.start();
    }

    private static final String[][] DIL_BILGISI = {
            {"ingilizce", "İngilizce", "en-US"}, {"almanca", "Almanca", "de-DE"}, {"fransizca", "Fransızca", "fr-FR"},
            {"arapca", "Arapça", "ar"}, {"rusca", "Rusça", "ru-RU"}, {"ispanyolca", "İspanyolca", "es-ES"},
            {"italyanca", "İtalyanca", "it-IT"}, {"farsca", "Farsça", "fa-IR"}, {"turkce", "Türkçe", "tr-TR"}};

    private static String dilAdi(String k) {
        for (String[] d : DIL_BILGISI) if (d[0].equals(k)) return d[1];
        return k;
    }

    private static String dilKodu(String k) {
        for (String[] d : DIL_BILGISI) if (d[0].equals(k)) return d[2];
        return "tr-TR";
    }

    // ---------- Araba modu ----------

    private void arabaModu(boolean ac) {
        Ayar.al(this).edit().putBoolean("araba", ac).apply();
        if (ac) {
            Eylemler.baslat(this, new Intent(this, ArabaActivity.class));
        } else {
            ArabaActivity.kapat();
        }
    }

    /** Araba ekranındaki Yol ve Ara düğmeleri: hedefi ya da kişiyi sesle sorar. */
    private void hedefSor(final String tur) {
        sustur();
        duyulan = "";
        bekle(tur.equals("yol") ? "Nereye gidelim?" : "Kimi arayayım?", new Girdi() {
            @Override
            public boolean al(String cumle) {
                if (vazgecti(cumle)) {
                    soyle("Vazgeçtim.");
                } else if (tur.equals("yol")) {
                    Komut k = Komut.coz(cumle + " için yol tarifi");
                    tekKomut(k.tur == Komut.Tur.YOL_TARIFI ? k : Komut.coz(cumle), null);
                } else {
                    kisiAra(cumle);
                }
                return true;
            }
        });
    }

    // ---------- Beyin: bağlam belleği ----------

    /**
     * Başka bir uygulama ya da site açıkken "ikinci filmi aç", "oynat" gibi sözleri ekrandakilere uygular.
     * Ekranla ilgili değilse null döner ve komut her zamanki gibi çalışır.
     */
    /** Öndeki uygulamayı tarar, hafızaya işler ve anlatır. */
    private void analizYap(String ne) {
        String h = Ayar.hitap(this);
        if (ne.equals("hepsini")) {
            UygulamaBilgisi.hepsiniSil(this);
            soyle("Uygulama hafızasını sildim " + h + ".");
            return;
        }
        EkranService e = EkranService.acik;
        if (e == null) {
            soyle(h + ", bunun için Sahra uygulamasından ekran kontrolü iznini açmalısınız.");
            return;
        }
        EkranService.Tarama t = e.tara();
        if (t != null && t.paket.toLowerCase(java.util.Locale.ROOT).contains("launcher")) {
            soyle(h + ", şu an telefonun ana ekranındasınız. İncelemek istediğiniz uygulamayı açıp tekrar söyleyin.");
            return;
        }
        if (t == null || !baskaUygulamaOnde(t.paket)) {
            soyle(h + ", önce incelemek istediğiniz uygulamayı açın, sonra bana söyleyin.");
            return;
        }
        if (ne.equals("unut")) {
            UygulamaBilgisi.sil(this, t.paket);
            soyle(t.uygulama + " hakkındaki hafızayı sildim " + h + ".");
            return;
        }
        if (Analiz.hassasPaket(t.paket)) {
            soyle(h + ", " + t.uygulama + " bankacılık, şifre ya da güvenlikle ilgili olabilir. Güvenliğiniz için ekranını incelemiyorum ve hiçbir şey kaydetmiyorum.");
            return;
        }
        boolean kayitli = UygulamaBilgisi.acik(this);
        UygulamaBilgisi.ogren(this, t);
        UygulamaBilgisi.kutulariOgren(this, t.paket, t.kutular);
        odakBaslat();
        if (ne.equals("neler")) {
            String s = UygulamaBilgisi.neler(this, t.paket);
            if (!s.isEmpty()) {
                uzunSoyle(s);
                return;
            }
        }
        String ek = "";
        if (!t.kutular.isEmpty()) ek += "\nGirilecek yerler: " + String.join(", ", t.kutular) + ".";
        ek += "\nBu uygulamada siz çıkana kadar komutlarınızı burada uygularım: kutuya dokun, yaz, git, kaydır, oynat, sar.";
        uzunSoyle(Analiz.ozet(t.uygulama, t.paket.replace(".", " nokta "), t.amac, t.dugmeler, t.dikey, t.yatay, t.yaziKutusu, t.anahtar, kayitli) + ek);
    }

    /** Komutlarda ekrana bakılırken uygulamanın düğmeleri ve kaydırması hafızaya işlenir. */
    private void ekraniOgren() {
        EkranService e = EkranService.acik;
        if (e == null || !UygulamaBilgisi.acik(this)) return;
        EkranService.Tarama t = e.tara();
        if (t != null && baskaUygulamaOnde(t.paket)) UygulamaBilgisi.ogren(this, t);
    }

    private String ekrandanSec(Komut k) {
        if (k.tur != Komut.Tur.YOUTUBE && k.tur != Komut.Tur.BILINMIYOR && k.tur != Komut.Tur.TIKLA
                && k.tur != Komut.Tur.UYGULAMA_AC) return null;
        Secim.Istek i = Secim.coz(k.cumle);
        // "Afişin adı aç": o adda uygulama yoksa ekranda aranır
        // Kumanda modunda "X aç" önce ekrandakine bakar; "X uygulamasını aç" her zaman uygulama açar
        boolean uygulamaYok = i == null && k.tur == Komut.Tur.UYGULAMA_AC
                && (odak && !Komut.sade(k.cumle).contains("uygulama") || Uygulamalar.bul(this, k.metin) == null);
        if (i == null && !uygulamaYok) return null;
        String h = Ayar.hitap(this);
        EkranService e = EkranService.acik;
        if (e == null) {
            return i != null && i.burada ? h + ", bunun için Sahra uygulamasından ekran kontrolü iznini açmalısınız." : null;
        }
        if (!baskaUygulamaOnde(e.hedefPaket())) {
            return i != null && i.burada ? h + ", ekranda seçim yapabileceğim açık bir uygulama ya da site göremiyorum." : null;
        }
        List<AccessibilityNodeInfo> nodlar = new ArrayList<AccessibilityNodeInfo>();
        List<Secim.Oge> ogeler = new ArrayList<Secim.Oge>();
        e.secilebilirler(nodlar, ogeler);
        if (uygulamaYok) {
            int y = Secim.adla(ogeler, k.metin);
            if (y >= 0 && odak && Uygulamalar.bul(this, k.metin) != null && !Secim.tamAd(ogeler.get(y).ad, k.metin)) y = -1;
            return y < 0 ? null : secileni(e, nodlar.get(y), ogeler.get(y).ad, "");
        }
        if (i.tip == Secim.Tip.ADLI) {
            int y = Secim.adla(ogeler, i.ad);
            if (y >= 0) return secileni(e, nodlar.get(y), ogeler.get(y).ad, "");
            return h + ", ekranda " + i.ad + " adını göremedim. Aşağı kaydır diyebilir ya da ilk filmi aç diyebilirsiniz. "
                    + "YouTube için başına YouTube'da ekleyin.";
        }
        int oynat = Secim.oynatDugmesi(ogeler);
        if (i.tip == Secim.Tip.OYNAT) {
            if (oynat >= 0 && e.dokun(nodlar.get(oynat))) return "Oynatıyorum " + h + ".";
            new Yurutucu(this).oynatTusu();
            return h + ", ekranda oynat düğmesi göremedim, oynat tuşu gönderdim. "
                    + "Başlamadıysa videoya dokunun. Afiş seçmek için ilk filmi aç deyin.";
        }
        List<Secim.Oge> kartlar = Secim.kartlar(ogeler, getResources().getDisplayMetrics().widthPixels,
                getResources().getDisplayMetrics().heightPixels);
        int y = Secim.yer(i.sira, kartlar.size(), Math.random());
        if (y < 0) {
            if (!kartlar.isEmpty()) {
                return h + ", ekranda " + kartlar.size() + " afiş görüyorum. Daha fazlası için aşağı kaydır deyin.";
            }
            // Film sayfasının içindeyken "bir filmi oynat": afiş yok, oynat düğmesi var
            if (i.sira == Secim.HERHANGI && oynat >= 0 && e.dokun(nodlar.get(oynat))) return "Oynatıyorum " + h + ".";
            return h + ", ekranda seçebileceğim bir afiş göremedim. Biraz kaydırıp tekrar söyleyin.";
        }
        Secim.Oge kart = kartlar.get(y);
        return secileni(e, nodlar.get(ogeler.indexOf(kart)), kart.ad,
                (y + 1) + ". afiş, ekrandaki " + kartlar.size() + " taneden. ");
    }

    private String secileni(EkranService e, AccessibilityNodeInfo n, String ad, String once) {
        Beyin.unut();
        if (!e.dokun(n)) return Ayar.hitap(this) + ", ona dokunamadım.";
        odakBaslat();
        String kisa = Secim.kisaAd(ad);
        return "Tamam " + Ayar.hitap(this) + ". " + once + (kisa.isEmpty() ? "Açıyorum." : kisa + " açılıyor.");
    }

    /** Öndeki, Sahra ya da telefonun ana ekranı dışında bir uygulama mı? */
    private boolean baskaUygulamaOnde(String paket) {
        if (paket.isEmpty() || paket.equals(getPackageName()) || paket.equals("com.android.systemui")
                || paket.toLowerCase(java.util.Locale.ROOT).contains("launcher")) return false;
        ResolveInfo ev = getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        return ev == null || ev.activityInfo == null || !paket.equals(ev.activityInfo.packageName);
    }

    /** Devam ya da site cümlesiyse işler ve true döner. */
    private boolean beyinIsle(String cumle) {
        long simdi = System.currentTimeMillis();
        Beyin.Istek i = Beyin.coz(cumle, !Beyin.sonArama(simdi).isEmpty());
        if (i == null) return false;
        // Ortada bir web araması yoksa "ikinciye gir" ekrandaki ikinci afişi kasteder
        if (i.tip == Beyin.Tip.GIR && Beyin.sonArama(simdi).isEmpty() && Secim.coz(cumle) != null) return false;
        String h = Ayar.hitap(this);
        switch (i.tip) {
            case ADRES:
                siteAc("https://" + i.ad, h + ", " + i.ad + " açılıyor.");
                return true;
            case SON_SITE: {
                String son = Bellek.sonSite(this);
                if (son.isEmpty()) soyle(h + ", hatırladığım bir site yok.");
                else siteAc(son, h + ", " + Beyin.alanAdi(son) + " açılıyor.");
                return true;
            }
            case NE_ARADIK: {
                String arama = Beyin.sonArama(simdi);
                String son = Bellek.sonSite(this);
                String soz = (arama.isEmpty() ? "" : "Son aramamız: " + arama + ". ")
                        + (son.isEmpty() ? "" : "Son girdiğimiz site: " + Beyin.alanAdi(son) + ".");
                soyle(soz.isEmpty() ? h + ", aklımda bir arama yok." : h + ". " + soz);
                return true;
            }
            case SITE: {
                String bilinen = Bellek.site(this, i.ad);
                if (i.gir && !bilinen.isEmpty()) {
                    Beyin.aramaYapildi(i.ad, simdi);
                    Beyin.adHatirla(i.ad);
                    siteAc(bilinen, h + ", " + Beyin.alanAdi(bilinen) + " açılıyor. Bunu hatırlıyorum.");
                    return true;
                }
                Beyin.aramaYapildi(i.ad, simdi);
                Beyin.adHatirla(i.ad);
                String soz = new Yurutucu(this).uygula(Komut.coz("google'da " + i.ad + " ara"));
                if (!i.gir) {
                    soyle(soz + " Girmemi isterseniz “aç gir” deyin.");
                } else if (EkranService.acik == null) {
                    soyle(ekranIzniGerekli());
                } else {
                    goster(i.ad + " aranıyor, sonuca gireceğim…");
                    duyulan = "";
                    sonucBekle(komutSirasi, 1, i.ad, 0, "", 2500);
                }
                return true;
            }
            case SIRADAKI: {
                // Yanlış site denirse o ad için öğrenilen adres silinir
                if (!Beyin.hatirlananAd().isEmpty()) Bellek.unutSite(this, Beyin.hatirlananAd());
                List<String[]> liste = Beyin.saklanan(simdi);
                int sonraki = Beyin.konum() + 1;
                if (sonraki < liste.size() && !liste.isEmpty()) {
                    sonucaGir(liste, sonraki);
                } else if (!liste.isEmpty()) {
                    soyle(h + ", gördüğüm başka sonuç kalmadı.");
                } else {
                    sonucIste(2, "");
                }
                return true;
            }
            case ADLI_SONUC:
                sonucIste(0, i.ad);
                return true;
            default:
                sonucIste(i.sira, "");
                return true;
        }
    }

    private String ekranIzniGerekli() {
        return Ayar.hitap(this) + ", sonuca girebilmem için Sahra uygulamasından ekran kontrolü iznini açmalısınız.";
    }

    /** sira 0 ise ve ad boşsa ilk sonuç kastedilir. */
    private void sonucIste(int sira, String ad) {
        EkranService e = EkranService.acik;
        long simdi = System.currentTimeMillis();
        List<String[]> eski = Beyin.saklanan(simdi);
        if (e == null) {
            soyle(ekranIzniGerekli());
            return;
        }
        String cubuk = e.adresCubugu();
        if (Beyin.aramaAdresi(cubuk)) {
            List<String[]> ekranda = Beyin.sonuclar(e.baglantilar());
            if (!ekranda.isEmpty()) {
                Beyin.sonuclariSakla(ekranda, simdi);
                secVeGir(ekranda, sira, ad);
                return;
            }
        }
        // Artık bir sitenin içindeyiz: sıra ya da ad söylendiyse hatırlanan sonuçlardan seçilir
        if (!eski.isEmpty()) {
            if (sira > 0 || !ad.isEmpty()) {
                secVeGir(eski, sira, ad);
            } else if (Beyin.konum() >= 0) {
                soyle(Ayar.hitap(this) + ", " + eski.get(Beyin.konum())[2]
                        + " sitesine girdim. Başkası için “sonraki siteye gir” deyin.");
            } else {
                secVeGir(eski, 1, "");
            }
            return;
        }
        String arama = Beyin.sonArama(simdi);
        if (arama.isEmpty()) {
            soyle(Ayar.hitap(this) + ", ekranda arama sonucu göremiyorum. Önce ne arayacağımı söyleyin.");
            return;
        }
        new Yurutucu(this).uygula(Komut.coz("google'da " + arama + " ara"));
        goster("Sonuçlar bekleniyor…");
        duyulan = "";
        sonucBekle(komutSirasi, sira, ad, 0, "", 2500);
    }

    /** Sayfa yüklenirken sonuçları yoklar; ilk bağlantı iki yoklamada aynı kalınca girer. */
    private void sonucBekle(final int bu, final int sira, final String ad, final int deneme,
                            final String onceki, long gecikme) {
        ana.postDelayed(new Runnable() {
            @Override
            public void run() {
                EkranService e = EkranService.acik;
                if (!calisiyor || bu != komutSirasi || e == null) return;
                List<String[]> liste = Beyin.aramaAdresi(e.adresCubugu())
                        ? Beyin.sonuclar(e.baglantilar()) : new ArrayList<String[]>();
                String ilk = liste.isEmpty() ? "" : liste.get(0)[0];
                if (!ilk.isEmpty() && (ilk.equals(onceki) || deneme >= 9)) {
                    Beyin.sonuclariSakla(liste, System.currentTimeMillis());
                    // Site adıyla gelindiyse adı eşleşen sonuç, yoksa ilki seçilir
                    String hatirlanan = Beyin.hatirlananAd();
                    if (sira == 1 && !ad.isEmpty() && ad.equals(hatirlanan)) {
                        sonucaGir(liste, Math.max(0, Beyin.bul(liste, ad)));
                    } else {
                        secVeGir(liste, sira, ad);
                    }
                } else if (deneme >= 9) {
                    soyle(Ayar.hitap(SahraService.this) + ", sonuç bağlantılarını göremedim. Chrome'da sonuçlar açıkken “aç gir” deyin.");
                } else {
                    sonucBekle(bu, sira, ad, deneme + 1, ilk, 1000);
                }
            }
        }, gecikme);
    }

    private void secVeGir(List<String[]> liste, int sira, String ad) {
        int yer = ad.isEmpty() ? Math.max(1, sira) - 1 : Beyin.bul(liste, ad);
        if (yer < 0) {
            soyle(Ayar.hitap(this) + ", sonuçlarda " + ad + " bulamadım.");
        } else if (yer >= liste.size()) {
            soyle(Ayar.hitap(this) + ", yalnızca " + liste.size() + " sonuç görebiliyorum.");
        } else {
            sonucaGir(liste, yer);
        }
    }

    private void sonucaGir(List<String[]> liste, int yer) {
        String adres = liste.get(yer)[0];
        String alan = liste.get(yer)[2];
        // Yönlendirme adresleri geçicidir; hatırlanan, sitenin kendi adresidir
        String kalici = "https://" + alan + "/";
        Beyin.girildi(yer, System.currentTimeMillis());
        String ad = Beyin.hatirlananAd();
        if (!ad.isEmpty()) Bellek.ogren(this, ad, kalici);
        siteAc(adres, kalici, Ayar.hitap(this) + ", " + alan + " sitesine giriyorum.");
    }

    private void siteAc(String adres, String soz) {
        siteAc(adres, adres, soz);
    }

    private void siteAc(String adres, String hatirlanacak, String soz) {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(adres)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                // Chrome aynı sekmede açsın, her seferinde yeni sekme birikmesin
                .putExtra(Browser.EXTRA_APPLICATION_ID, "com.android.chrome");
        try {
            try {
                startActivity(new Intent(i).setPackage("com.android.chrome"));
            } catch (RuntimeException e) {
                startActivity(i);
            }
            Bellek.sonSite(this, hatirlanacak);
            odakBaslat();
            soyle(soz);
        } catch (RuntimeException e) {
            soyle(Ayar.hitap(this) + ", tarayıcıyı açamadım.");
        }
    }

    // ---------- Kayıt formu ----------

    /** Formun açık olduğu yer: tarayıcıda site adı, uygulamada uygulama adı. Bilinemiyorsa boş. */
    private String formYeri(EkranService e) {
        String paket = e.ondeki();
        if (paket.equals("com.android.chrome")) {
            String cubuk = e.adresCubugu();
            return cubuk.contains(" ") ? "" : Beyin.alanAdi(cubuk);
        }
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(paket, 0)) + " uygulaması";
        } catch (PackageManager.NameNotFoundException x) {
            return "";
        }
    }

    /** Onaylanan yer hâlâ öndeyse ve ekran kilitli değilse true. */
    private boolean ayniYer(EkranService e, String paket, String yer) {
        KeyguardManager kilit = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        return e != null && !kilit.isKeyguardLocked() && e.ondeki().equals(paket) && formYeri(e).equals(yer);
    }

    /** alanAdi boşsa görünen bütün kayıt kutuları, değilse yalnızca dokunulan kutu doldurulur. */
    private void formDoldur(String alanAdi) {
        final String h = Ayar.hitap(this);
        final EkranService e = EkranService.acik;
        if (e == null) {
            soyle(h + ", form doldurmak için Sahra uygulamasından ekran kontrolü iznini açmalısınız.");
            return;
        }
        if (((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked()) {
            soyle(h + ", telefon kilitliyken kayıt bilgisi yazmam.");
            return;
        }
        final String paket = e.ondeki();
        if (paket.isEmpty() || paket.equals(getPackageName())) {
            soyle(h + ", önce doldurulacak formu açın, sonra “formu doldur” deyin.");
            return;
        }
        final String yer = formYeri(e);
        if (yer.isEmpty()) {
            soyle(h + ", sitenin adresini göremiyorum. Sayfayı en üste kaydırıp tekrar söyleyin.");
            return;
        }
        if (Suzgec.bankaUygulamasi(paket, yer)) {
            soyle(h + ", banka, ödeme ve doğrulama sayfalarını doldurmam.");
            return;
        }
        if (!alanAdi.isEmpty()) {
            tekKutuDoldur(Form.Alan.valueOf(alanAdi), paket, yer);
            return;
        }
        List<AccessibilityNodeInfo> nodlar = new ArrayList<AccessibilityNodeInfo>();
        List<Form.Kutu> kutular = new ArrayList<Form.Kutu>();
        e.formKutulari(nodlar, kutular);
        List<Form.Is> isler = Form.plan(kutular, KayitBilgi.kayitli(this));
        if (isler.isEmpty()) {
            soyle(KayitBilgi.kayitli(this).isEmpty()
                    ? h + ", önce Sahra'daki Kayıt bilgilerim bölümünü doldurun."
                    : h + ", ekranda doldurabileceğim boş kayıt kutusu göremiyorum.");
            return;
        }
        onaySor(yer + " sayfasına şunlar yazılsın mı: " + Form.ozet(isler) + "?", new Runnable() {
            @Override
            public void run() {
                EkranService simdi = EkranService.acik;
                if (!ayniYer(simdi, paket, yer)) {
                    soyle(h + ", açık sayfa değişti; güvenlik için hiçbir şey yazmadım.");
                    return;
                }
                // Sayfa onay beklerken değişmiş olabilir; kutular yeniden bulunur
                List<AccessibilityNodeInfo> n = new ArrayList<AccessibilityNodeInfo>();
                List<Form.Kutu> k = new ArrayList<Form.Kutu>();
                simdi.formKutulari(n, k);
                int yazilan = 0;
                List<Form.Is> yeni = Form.plan(k, KayitBilgi.kayitli(SahraService.this));
                for (Form.Is i : yeni) {
                    String deger = KayitBilgi.deger(SahraService.this, i.alan);
                    if (!deger.isEmpty() && simdi.doldur(n.get(i.sira), deger)) yazilan++;
                }
                soyle(yazilan == 0 ? h + ", kutulara yazamadım."
                        : h + ", " + yazilan + " kutuyu doldurdum. Kontrol edin; kayıt düğmesine siz basın. "
                        + "Aşağıda kutu kaldıysa kaydırıp tekrar “formu doldur” deyin.");
            }
        });
    }

    private void tekKutuDoldur(final Form.Alan alan, final String paket, final String yer) {
        final String h = Ayar.hitap(this);
        if (KayitBilgi.deger(this, alan).isEmpty()) {
            soyle(h + ", " + Form.ad(alan) + " bilgisi Kayıt bilgilerim bölümünde yok.");
            return;
        }
        final Runnable yaz = new Runnable() {
            @Override
            public void run() {
                EkranService e = EkranService.acik;
                AccessibilityNodeInfo n = ayniYer(e, paket, yer) ? e.odakKutusu() : null;
                if (n == null) {
                    soyle(h + ", önce yazılacak kutuya dokunun.");
                } else if (n.isPassword() != (alan == Form.Alan.SIFRE)) {
                    // Şifre görünen bir kutuya, başka bilgi de şifre kutusuna yazılmaz
                    soyle(h + ", dokunduğunuz kutu bunun için uygun değil.");
                } else {
                    soyle(e.doldur(n, KayitBilgi.deger(SahraService.this, alan))
                            ? h + ", yazdım." : h + ", kutuya yazamadım.");
                }
            }
        };
        if (alan == Form.Alan.SIFRE) onaySor(yer + " sayfasında dokunduğunuz kutuya şifreniz yazılsın mı?", yaz);
        else yaz.run();
    }

    // ---------- Serbest cümle ----------

    /** Kalıba uymayan cümle için yapay zekâdan komut önerisi alır; kararı telefon verir. */
    private void serbestAnla(final Komut asil) {
        final int bu = komutSirasi;
        final String istek = duyulan;
        duyulan = "";
        goster("Anlamaya çalışıyorum…");
        new Thread() {
            @Override
            public void run() {
                String oneri = "";
                String sorun = "";
                try {
                    oneri = Gemini.komutOner(SahraService.this, asil.cumle);
                } catch (Gemini.Hata e) {
                    sorun = e.getMessage();
                }
                final String o = oneri;
                final String hata = sorun;
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!calisiyor || bu != komutSirasi) return;
                        duyulan = istek;
                        final Komut k = o.isEmpty() ? null : Komut.coz(o);
                        Serbest.Karar karar = k == null ? Serbest.Karar.REDDET : Serbest.karar(k.tur);
                        if (karar == Serbest.Karar.CALISTIR) {
                            tekKomut(k, null);
                        } else if (karar == Serbest.Karar.ONAY_ISTE) {
                            onaySor("Şunu yapayım mı: “" + o + "”?", new Runnable() {
                                @Override
                                public void run() {
                                    tekKomut(k, null);
                                }
                            });
                        } else {
                            soyle(hata.isEmpty() ? Ayar.hitap(SahraService.this)
                                    + ", bunu bir komuta çeviremedim. Soru için “sor” diyerek başlayın." : hata);
                        }
                    }
                });
            }
        }.start();
    }

    private void googleGoster(String aranan) {
        pencere.google(aranan);
        konus(Ayar.hitap(this) + ", Google sonuçlarını gösteriyorum.");
    }

    private final List<String> okumaKuyrugu = new ArrayList<String>();

    private void sustur() {
        komutBekle = false;
        okumaKuyrugu.clear();
        tepkiKonusuyor = false;
        sonSoz = "";
        bekleyenSoz = null;
        if (konusma != null) konusma.stop();
        if (netSes != null) netSes.durdur();
        konusuyor = false;
        durum();
    }

    /** Penceredeki cevabı ya da Google sonuçlarını sesli okur. */
    private void pencereyiOku() {
        pencere.metniAl(new BilgiPenceresi.Metin() {
            @Override
            public void hazir(String metin) {
                if (!calisiyor || !pencere.acik()) return;
                if (metin.isEmpty()) {
                    konus(Ayar.hitap(SahraService.this) + ", okunacak yazı henüz hazır değil. Biraz sonra tekrar deneyin.");
                    return;
                }
                // Uzun yazı parça parça okunur
                List<String> parcalar = Sayfa.bol(metin, 350);
                konus(parcalar.get(0));
                okumaKuyrugu.addAll(parcalar.subList(1, parcalar.size()));
            }
        });
    }

    /** Telefonun sesiyle konuşur. Rehber, bildirim, not ve ekran yazıları hep bu yolu kullanır. */
    private void konus(String metin) {
        konus(metin, false);
    }

    /** paylasilabilir: yapay zekâ ya da ansiklopedi cevabı; açıksa çevrimiçi sesle okunabilir. */
    private void konus(String metin, boolean paylasilabilir) {
        netUygun = paylasilabilir;
        okumaKuyrugu.clear();
        if (!konusmaHazir) {
            bekleyenSoz = metin;
            return;
        }
        // Sahra kendi sesini komut sanmasın
        if (dinliyor || motor != null && motor.dinliyor()) dinlemeyiBirak();
        if (netSes != null) netSes.durdur();
        konusuyor = true;
        durum();
        yerelSes = false;
        sonSoz = metin;
        seslendir(metin);
    }

    private void seslendir(final String metin) {
        final boolean sunucu = !yerelSes && YerelSes.acik(this) && System.currentTimeMillis() > netEngel && metin.length() <= 1500;
        if (sunucu || netUygun && !yerelSes && ayar("sesNet", false) && Gemini.hazir(this) && cevrimici()
                && System.currentTimeMillis() > netEngel && metin.length() <= 700) {
            konusma.stop();
            netSes.soyle(metin, new CevrimiciSes.Sonuc() {
                @Override
                public void bitti() {
                    SahraService.this.bitti();
                }

                @Override
                public void olmadi(String neden) {
                    // Bir süre telefon sesi kullanılır; kota boşuna zorlanmaz
                    netEngel = System.currentTimeMillis() + 5 * 60000;
                    netUygun = false;
                    goster((sunucu ? "Yerel ses sunucusu kullanılamadı: " : "Çevrimiçi ses kullanılamadı: ") + neden);
                    if (ayar("sesYedek", true)) {
                        yerelSeslendir(metin);
                    } else {
                        SahraService.this.bitti();
                    }
                }
            });
            return;
        }
        yerelSeslendir(metin);
    }

    private void yerelSeslendir(String metin) {
        konusma.setLanguage(new Locale("tr", "TR"));
        Voice v = Ses.sec(this, Ses.turkce(konusma, cevrimici() && !yerelSes));
        if (v != null) konusma.setVoice(v);
        konusma.setSpeechRate(Ayar.al(this).getInt("hiz", 100) / 100f);
        konusma.setPitch(Ayar.al(this).getInt("ton", 100) / 100f);
        if (konusma.speak(metin, TextToSpeech.QUEUE_FLUSH, null, "sahra") != TextToSpeech.SUCCESS) {
            konusuyor = false;
            durum();
        }
    }

    private DisplayMetrics ekran() {
        return getResources().getDisplayMetrics();
    }

    private int dp(int v) {
        return Math.round(v * ekran().density);
    }
}
