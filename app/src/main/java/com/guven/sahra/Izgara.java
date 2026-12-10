package com.guven.sahra;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.util.ArrayList;
import java.util.List;

/** Ekrana numaralı rozetler ya da koordinat ızgarası çizer. Dokunuşlar alttaki uygulamaya geçer. */
final class Izgara {
    static final int SUTUN = 6;
    static final int SATIR = 12;

    private final Context c;
    private final WindowManager pencereler;
    private View gorunum;

    Izgara(Context c, WindowManager pencereler) {
        this.c = c;
        this.pencereler = pencereler;
    }

    boolean acik() {
        return gorunum != null;
    }

    void numaralar(List<Rect> kutular) {
        goster(new Cizim(c, new ArrayList<Rect>(kutular), false));
    }

    void koordinat() {
        goster(new Cizim(c, null, true));
    }

    void kaldir() {
        if (gorunum != null) {
            if (gorunum.isAttachedToWindow() || gorunum.getParent() != null) pencereler.removeView(gorunum);
            gorunum = null;
        }
    }

    /** Hücrenin ekrandaki merkezi: sutun 0..5 (A-F), satir 0..11 (1-12). */
    static float[] merkez(int sutun, int satir, int en, int boy) {
        return new float[]{(sutun + 0.5f) * en / SUTUN, (satir + 0.5f) * boy / SATIR};
    }

    private void goster(View v) {
        kaldir();
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.alpha = 0.8f;
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        pencereler.addView(v, p);
        gorunum = v;
    }

    private static final class Cizim extends View {
        private final List<Rect> kutular;
        private final boolean izgara;
        private final Paint boya = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;

        Cizim(Context c, List<Rect> kutular, boolean izgara) {
            super(c);
            this.kutular = kutular;
            this.izgara = izgara;
            d = c.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas t) {
            // Pencere durum çubuğu kadar kayabilir; ekran koordinatlarına göre çizilir
            int[] yer = new int[2];
            getLocationOnScreen(yer);
            t.translate(-yer[0], -yer[1]);
            int en = getResources().getDisplayMetrics().widthPixels, boy = getResources().getDisplayMetrics().heightPixels;
            if (izgara) {
                boya.setStyle(Paint.Style.STROKE);
                boya.setStrokeWidth(1.5f * d);
                boya.setColor(0xAAFF5A36);
                for (int i = 1; i < SUTUN; i++) t.drawLine(i * en / (float) SUTUN, 0, i * en / (float) SUTUN, boy, boya);
                for (int j = 1; j < SATIR; j++) t.drawLine(0, j * boy / (float) SATIR, en, j * boy / (float) SATIR, boya);
                boya.setStyle(Paint.Style.FILL);
                boya.setTextAlign(Paint.Align.CENTER);
                boya.setTextSize(13 * d);
                boya.setColor(0xCCFF5A36);
                for (int i = 0; i < SUTUN; i++) {
                    for (int j = 0; j < SATIR; j++) {
                        float[] m = merkez(i, j, en, boy);
                        t.drawText("" + (char) ('A' + i) + (j + 1), m[0], m[1] + 5 * d, boya);
                    }
                }
                return;
            }
            boya.setTextAlign(Paint.Align.CENTER);
            boya.setTextSize(13 * d);
            boya.setFakeBoldText(true);
            for (int i = 0; i < kutular.size(); i++) {
                Rect r = kutular.get(i);
                boya.setStyle(Paint.Style.STROKE);
                boya.setStrokeWidth(2 * d);
                boya.setColor(0xCC34D399);
                t.drawRect(r, boya);
                float yaricap = 11 * d;
                float cx = Math.max(yaricap, Math.min(r.left + yaricap, en - yaricap));
                float cy = Math.max(yaricap, Math.min(r.top + yaricap, boy - yaricap));
                boya.setStyle(Paint.Style.FILL);
                boya.setColor(0xEE111827);
                t.drawCircle(cx, cy, yaricap, boya);
                boya.setColor(0xFF34D399);
                t.drawText(String.valueOf(i + 1), cx, cy + 4.5f * d, boya);
            }
        }
    }
}
