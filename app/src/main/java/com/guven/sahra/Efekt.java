package com.guven.sahra;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/** Tüm ekranda kar, yağmur, yaprak ya da güneş canlandırması. */
final class Efekt extends View {
    static final long SURE = 9000;

    private final String tur;
    private final float birim;
    private final Paint boya = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path yaprak = new Path();
    private final float[][] tane;
    private final long basla = SystemClock.uptimeMillis();
    private static final int[] YAPRAK_RENKLERI = {0xFFD97706, 0xFFB45309, 0xFFDC2626, 0xFFF59E0B, 0xFF92400E};

    Efekt(Context c, String tur) {
        super(c);
        this.tur = tur;
        birim = c.getResources().getDisplayMetrics().density;
        int adet = "kar".equals(tur) ? 130 : "yagmur".equals(tur) ? 160 : "yaprak".equals(tur) ? 34
                : "kalp".equals(tur) || "kirikkalp".equals(tur) || "nota".equals(tur) ? 22 : "konfeti".equals(tur) ? 90 : 0;
        Random r = new Random();
        tane = new float[adet][5];
        for (float[] t : tane) {
            for (int i = 0; i < t.length; i++) t[i] = r.nextFloat();
        }
        yaprak.moveTo(0, -10);
        yaprak.quadTo(9, -4, 0, 10);
        yaprak.quadTo(-9, -4, 0, -10);
        yaprak.close();
        kalp.moveTo(0, 0.9f);
        kalp.cubicTo(-1.7f, -0.3f, -0.85f, -1.3f, 0, -0.5f);
        kalp.cubicTo(0.85f, -1.3f, 1.7f, -0.3f, 0, 0.9f);
        kalp.close();
    }

    private final Path kalp = new Path();
    /** Servis vuruş bulunca zamanı yazar; disko ışıkları buna göre çakar. */
    static volatile long sonVurus;
    private static final int[] PARTI = {0xFFFF3B6B, 0xFF3BC8FF, 0xFFFFD43B, 0xFF7CFF4D, 0xFFB44DFF, 0xFFFF8A3B};

    /** Dönen renkli ışın demetleri ve vuruşla çakan renk. */
    private void disko(Canvas tuval, float en, float boy, float s, float guc) {
        float vur = Math.max(0f, 1f - (SystemClock.uptimeMillis() - sonVurus) / 260f);
        boya.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 6; i++) {
            float aci = s * 38 * (i % 2 == 0 ? 1 : -1) + i * 60;
            float kok = i % 2 == 0 ? 0.2f : 0.8f;
            tuval.save();
            tuval.translate(en * kok, 0);
            tuval.rotate(aci * 0.35f + (i % 2 == 0 ? 20 : -20));
            boya.setColor(PARTI[i % PARTI.length]);
            boya.setAlpha((int) (guc * (40 + 70 * vur)));
            Path p = new Path();
            p.moveTo(0, 0);
            p.lineTo(-70 * birim, boy * 1.3f);
            p.lineTo(70 * birim, boy * 1.3f);
            p.close();
            tuval.drawPath(p, boya);
            tuval.restore();
        }
        if (vur > 0) {
            boya.setColor(PARTI[(int) (s * 3) % PARTI.length]);
            boya.setAlpha((int) (guc * 55 * vur));
            tuval.drawRect(0, 0, en, boy, boya);
        }
        for (int i = 0; i < 14; i++) {
            float x = (float) ((Math.sin(i * 12.9 + s * 0.4) * 0.5 + 0.5) * en);
            float y = (float) ((Math.sin(i * 7.7 + 1) * 0.5 + 0.5) * boy);
            float tw = (float) (0.5 + 0.5 * Math.sin(s * 9 + i * 2));
            boya.setColor(PARTI[i % PARTI.length]);
            boya.setAlpha((int) (guc * 200 * tw));
            tuval.drawCircle(x, y, (3 + 4 * tw) * birim, boya);
        }
    }

    private void konfeti(Canvas tuval, float[] t, float en, float boy, float s, float guc) {
        float y = (t[1] * boy + s * (110 + 140 * t[2]) * birim) % (boy + 40) - 20;
        float x = t[0] * en + (float) Math.sin(s * (1.5 + t[3]) + t[4] * 6.3) * 26 * birim;
        boya.setStyle(Paint.Style.FILL);
        boya.setColor(PARTI[(int) (t[4] * 100) % PARTI.length]);
        boya.setAlpha((int) (guc * 235));
        tuval.save();
        tuval.translate(x, y);
        tuval.rotate(s * (120 + 240 * t[3]) + t[0] * 360);
        float k = (0.7f + t[2]) * birim;
        tuval.scale(1f, (float) (0.3 + 0.7 * Math.abs(Math.cos(s * 4 + t[1] * 9))));
        tuval.drawRect(-4 * k, -2.5f * k, 4 * k, 2.5f * k, boya);
        tuval.restore();
    }

    /** Yükselen kalpler ve notalar, yavaşça düşen kırık kalpler. */
    private void muzikOgesi(Canvas tuval, float[] t, float en, float boy, float s, float guc) {
        boolean dusen = "kirikkalp".equals(tur);
        float hiz = (dusen ? 45 + 40 * t[2] : 70 + 90 * t[2]) * birim;
        float yol = (t[1] * boy + s * hiz) % (boy + 80);
        float y = dusen ? yol - 40 : boy + 40 - yol;
        float x = t[0] * en + (float) Math.sin(s * (0.8 + t[3]) + t[4] * 6.3) * 22 * birim;
        float olcek = (7 + 9 * t[2]) * birim;
        tuval.save();
        tuval.translate(x, y);
        boya.setStyle(Paint.Style.FILL);
        if ("nota".equals(tur)) {
            boya.setColor(0xFFA78BFA);
            boya.setAlpha((int) (guc * 230));
            tuval.rotate(-20);
            tuval.drawOval(-olcek * 0.6f, -olcek * 0.4f, olcek * 0.6f, olcek * 0.4f, boya);
            boya.setStyle(Paint.Style.STROKE);
            boya.setStrokeWidth(2f * birim);
            tuval.drawLine(olcek * 0.55f, 0, olcek * 0.55f, -olcek * 2.2f, boya);
            tuval.drawLine(olcek * 0.55f, -olcek * 2.2f, olcek * 1.2f, -olcek * 1.5f, boya);
        } else {
            tuval.scale(olcek, olcek);
            boya.setColor(dusen ? 0xFFC0507A : 0xFFFF4D94);
            boya.setAlpha((int) (guc * (dusen ? 200 : 225)));
            tuval.drawPath(kalp, boya);
            if (dusen) {
                // ortasından çatlak
                boya.setStyle(Paint.Style.STROKE);
                boya.setStrokeWidth(0.14f);
                boya.setColor(0xFF1B1030);
                boya.setAlpha((int) (guc * 230));
                Path c = new Path();
                c.moveTo(0, -0.5f);
                c.lineTo(0.25f, -0.1f);
                c.lineTo(-0.2f, 0.25f);
                c.lineTo(0.08f, 0.9f);
                tuval.drawPath(c, boya);
            }
        }
        boya.setStyle(Paint.Style.FILL);
        tuval.restore();
    }

    @Override
    protected void onDraw(Canvas tuval) {
        long gecen = SystemClock.uptimeMillis() - basla;
        if (gecen > SURE) return;
        float s = gecen / 1000f;
        // Başta belirir, sonda söner
        float guc = Math.min(1f, Math.min(gecen / 700f, (SURE - gecen) / 1500f));
        float en = getWidth();
        float boy = getHeight();
        if ("disko".equals(tur)) {
            disko(tuval, en, boy, s, guc);
        } else if ("gunes".equals(tur)) {
            gunes(tuval, en, s, guc);
        } else {
            for (float[] t : tane) {
                if ("konfeti".equals(tur)) {
                    konfeti(tuval, t, en, boy, s, guc);
                } else if ("kalp".equals(tur) || "kirikkalp".equals(tur) || "nota".equals(tur)) {
                    muzikOgesi(tuval, t, en, boy, s, guc);
                } else if ("kar".equals(tur)) {
                    float y = (t[1] * boy + s * (40 + 60 * t[2]) * birim) % (boy + 20) - 10;
                    float x = t[0] * en + (float) Math.sin(s * (0.8 + t[3]) + t[4] * 6.3) * 18 * birim;
                    boya.setColor(0xFFFFFFFF);
                    boya.setAlpha((int) (guc * (150 + 105 * t[3])));
                    boya.setShadowLayer(3 * birim, 0, 0, 0x8890C8FF);
                    tuval.drawCircle(x, y, (1.5f + 3 * t[2]) * birim, boya);
                } else if ("yagmur".equals(tur)) {
                    float y = (t[1] * boy + s * (620 + 380 * t[2]) * birim) % (boy + 60) - 30;
                    float x = (t[0] * (en + 80) - y * 0.08f);
                    boya.setColor(0xFF7DBBFF);
                    boya.setAlpha((int) (guc * (110 + 110 * t[3])));
                    boya.setStrokeWidth((1 + t[2]) * birim);
                    tuval.drawLine(x, y, x - 2 * birim, y + (14 + 12 * t[2]) * birim, boya);
                } else {
                    float y = (t[1] * boy + s * (55 + 75 * t[2]) * birim) % (boy + 60) - 30;
                    float x = t[0] * en + (float) Math.sin(s * (1 + t[3]) + t[4] * 6.3) * 45 * birim;
                    boya.setColor(YAPRAK_RENKLERI[(int) (t[4] * YAPRAK_RENKLERI.length) % YAPRAK_RENKLERI.length]);
                    boya.setAlpha((int) (guc * 235));
                    tuval.save();
                    tuval.translate(x, y);
                    tuval.rotate(s * (60 + 120 * t[3]) + t[4] * 360);
                    float olcek = (0.8f + t[2]) * birim;
                    tuval.scale(olcek * (float) (0.4 + 0.6 * Math.abs(Math.cos(s * 2 + t[0] * 6))), olcek);
                    tuval.drawPath(yaprak, boya);
                    tuval.restore();
                }
            }
        }
        postInvalidateOnAnimation();
    }

    /** Sağ üstte parlayan güneş ve yavaşça dönen ışınlar. */
    private void gunes(Canvas tuval, float en, float s, float guc) {
        float x = en * 0.85f;
        float y = 90 * birim;
        float yaricap = (200 + 14 * (float) Math.sin(s * 2)) * birim;
        boya.setShader(new RadialGradient(x, y, yaricap,
                new int[]{0xFFFFF3B0, 0x99FFC83D, 0x00FFB000}, new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP));
        boya.setAlpha((int) (guc * 255));
        tuval.drawCircle(x, y, yaricap, boya);
        boya.setShader(null);
        boya.setColor(0xFFFFD45A);
        boya.setAlpha((int) (guc * 90));
        boya.setStrokeWidth(7 * birim);
        boya.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14 + s * 0.25;
            float uzunluk = (i % 2 == 0 ? 230 : 170) * birim;
            tuval.drawLine(x + (float) Math.cos(a) * 70 * birim, y + (float) Math.sin(a) * 70 * birim,
                    x + (float) Math.cos(a) * uzunluk, y + (float) Math.sin(a) * uzunluk, boya);
        }
    }
}
