#!/usr/bin/env python3
"""Sahra için yerel Türkçe ses sunucusu (Termux).

Seslen-TTS modelini telefonda çalıştırır; yalnızca bu telefondan (127.0.0.1) erişilir.
Sahra metni gönderir, 24 kHz WAV sesi geri alır.

Kullanım:
    python sahra_seslen.py                 # gerçek model (seslen-tts kurulu olmalı)
    python sahra_seslen.py --sahte         # model olmadan deneme sesi (bip) üretir
    python sahra_seslen.py --port 8765

Uç noktalar:
    GET  /durum   -> {"tamam": true, "motor": "seslen"|"sahte", "sesler": [...]}
    POST /konus   -> gövde: {"metin": "...", "ses": "ayse", "hiz": 1.0}  cevap: audio/wav

Model Seslen-TTS'e aittir: kod MIT, model ve sesler CC BY-SA 4.0. Üretilen sesin yapay zekâ
ürünü olduğu dinleyenlere söylenmelidir; kimliğe bürünme, dolandırıcılık ve dezenformasyonda kullanılamaz.
"""
import argparse
import io
import json
import math
import struct
import sys
import threading
import wave
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ORAN = 24000
EN_UZUN_METIN = 2000
EN_BUYUK_GOVDE = 16000
VARSAYILAN_SESLER = ["ayse", "zeynep", "koca", "fatma", "emre", "hasan"]
kilit = threading.Lock()


class SahteMotor:
    """Model olmadan sunucuyu ve Sahra bağlantısını denemek için kısa bir bip üretir."""
    ad = "sahte"

    def __init__(self):
        self.sesler = list(VARSAYILAN_SESLER)

    def konus(self, metin, ses, hiz):
        sure = min(3.0, 0.4 + 0.06 * len(metin)) / max(hiz, 0.5)
        n = int(ORAN * sure)
        frek = 300 + 40 * self.sesler.index(ses)
        veri = [int(9000 * math.sin(2 * math.pi * frek * i / ORAN) * min(1, i / 800, (n - i) / 800)) for i in range(n)]
        return veri


class SeslenMotor:
    ad = "seslen"

    def __init__(self):
        from seslen_tts import Seslen  # kurulu değilse anlaşılır hata verir
        self.s = Seslen()
        self.sesler = list(self.s.sesler)

    def konus(self, metin, ses, hiz):
        dalga = self.s.tum(metin, ses=ses, hiz=hiz)
        import numpy as np
        a = np.clip(np.asarray(dalga, dtype="float32"), -1.0, 1.0)
        return (a * 32767).astype("int16").tolist()


def wav_yap(ornekler):
    t = io.BytesIO()
    with wave.open(t, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(ORAN)
        w.writeframes(struct.pack("<%dh" % len(ornekler), *ornekler))
    return t.getvalue()


def istek_sinifi(motor):
    class Istek(BaseHTTPRequestHandler):
        def log_message(self, bicim, *a):
            pass

        def _cevap(self, kod, govde, tur="application/json"):
            self.send_response(kod)
            self.send_header("Content-Type", tur)
            self.send_header("Content-Length", str(len(govde)))
            self.end_headers()
            self.wfile.write(govde)

        def _json(self, kod, nesne):
            self._cevap(kod, json.dumps(nesne, ensure_ascii=False).encode("utf-8"))

        def do_GET(self):
            if self.path.split("?")[0] == "/durum":
                self._json(200, {"tamam": True, "motor": motor.ad, "sesler": motor.sesler})
            else:
                self._json(404, {"hata": "yok"})

        def do_POST(self):
            if self.path.split("?")[0] != "/konus":
                return self._json(404, {"hata": "yok"})
            try:
                uzun = int(self.headers.get("Content-Length", "0"))
                if uzun <= 0 or uzun > EN_BUYUK_GOVDE:
                    return self._json(413, {"hata": "gövde boyutu uygun değil"})
                istek = json.loads(self.rfile.read(uzun).decode("utf-8"))
                metin = str(istek.get("metin", "")).strip()
                ses = str(istek.get("ses", "")).strip().lower()
                hiz = float(istek.get("hiz", 1.0))
            except (ValueError, UnicodeDecodeError):
                return self._json(400, {"hata": "istek okunamadı"})
            if not metin:
                return self._json(400, {"hata": "metin boş"})
            if len(metin) > EN_UZUN_METIN:
                return self._json(413, {"hata": "metin çok uzun"})
            if ses not in motor.sesler:
                ses = motor.sesler[0]
            hiz = min(2.0, max(0.5, hiz))
            try:
                with kilit:  # aynı anda tek ses üretilir; model belleği şişmesin
                    ornekler = motor.konus(metin, ses, hiz)
                self._cevap(200, wav_yap(ornekler), "audio/wav")
            except Exception as e:  # model hatası Sahra'ya açıkça söylenir
                self._json(500, {"hata": "ses üretilemedi: %s" % type(e).__name__})

    return Istek


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--port", type=int, default=8765)
    p.add_argument("--sahte", action="store_true", help="model olmadan deneme sesi üret")
    a = p.parse_args()
    try:
        motor = SahteMotor() if a.sahte else SeslenMotor()
    except ImportError:
        print("seslen-tts kurulu değil. Kurmak için:  pip install seslen-tts", file=sys.stderr)
        return 2
    sunucu = ThreadingHTTPServer(("127.0.0.1", a.port), istek_sinifi(motor))
    print("Sahra ses sunucusu hazır: http://127.0.0.1:%d  (motor: %s)" % (a.port, motor.ad))
    try:
        sunucu.serve_forever()
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    sys.exit(main())
