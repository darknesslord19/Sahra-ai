package com.guven.sahra;

/**
 * Düşük frekans (bas) enerjisinden vuruş bulur. Saf mantık: ses verisini ayrıca toplayan taraf
 * her karede enerjiyi verir, burası vuruş olup olmadığına ve yaklaşık tempoya karar verir.
 */
public final class Ritim {
    private static final int GECMIS = 24;
    private final double[] enerji = new double[GECMIS];
    private int n;
    private double onceki;
    private boolean yukseliyor;
    private long sonVurus = -100000;
    private final long[] araliklar = new long[8];
    private int aralikSayisi;

    /** Karenin enerjisini verir; vuruşsa 0..1 arası güç, değilse 0 döner. */
    public double ekle(long ms, double e) {
        double ort = 0;
        int say = Math.min(n, GECMIS);
        for (int i = 0; i < say; i++) ort += enerji[i];
        ort = say > 0 ? ort / say : 0;
        double sapma = 0;
        for (int i = 0; i < say; i++) sapma += (enerji[i] - ort) * (enerji[i] - ort);
        sapma = say > 0 ? Math.sqrt(sapma / say) : 0;
        enerji[n % GECMIS] = e;
        n++;
        double guc = 0;
        // yerel tepe: bir önceki kare yükselmişti, bu kare düşüyor ve önceki ortalamanın belirgin üstündeydi
        double esik = ort + Math.max(sapma * 1.1, ort * 0.18) + 1e-9;
        if (say >= 8 && yukseliyor && e < onceki && onceki > esik && ms - sonVurus >= 280 && onceki > 1e-6) {
            guc = Math.min(1.0, (onceki - ort) / (ort + 1e-9) / 1.5);
            guc = Math.max(0.2, guc);
            long ara = ms - sonVurus;
            if (ara < 1500) {
                araliklar[aralikSayisi % araliklar.length] = ara;
                aralikSayisi++;
            }
            sonVurus = ms;
        }
        yukseliyor = e > onceki;
        onceki = e;
        return guc;
    }

    /** Yaklaşık dakikadaki vuruş sayısı; yeterli veri yoksa 0. */
    public int tempo() {
        int say = Math.min(aralikSayisi, araliklar.length);
        if (say < 3) return 0;
        long[] k = new long[say];
        System.arraycopy(araliklar, 0, k, 0, say);
        java.util.Arrays.sort(k);
        long medyan = k[say / 2];
        return medyan <= 0 ? 0 : (int) Math.round(60000.0 / medyan);
    }

    /** Son vuruştan bu yana geçen süre. */
    public long gecen(long ms) {
        return ms - sonVurus;
    }

    /** Bas bandının (yaklaşık 40-200 Hz) enerjisi. fft: Visualizer biçimi (gerçek, sanal çiftleri). */
    public static double bas(byte[] fft, int ornekHz) {
        if (fft == null || fft.length < 8 || ornekHz <= 0) return 0;
        int pencere = fft.length; // captureSize
        double toplam = 0;
        for (int k = 1; k < pencere / 2; k++) {
            double hz = (double) k * ornekHz / pencere;
            if (hz < 40) continue;
            if (hz > 200) break;
            double re = fft[2 * k], im = fft[2 * k + 1];
            toplam += re * re + im * im;
        }
        return Math.sqrt(toplam);
    }
}
