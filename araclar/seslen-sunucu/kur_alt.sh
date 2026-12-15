SAHRA_SES_SONU

cat > "$BIN/sahra-ses" <<'KOMUT_SONU'
#!/bin/sh
# Telefon uyumasın, Termux kapanmasın
termux-wake-lock 2>/dev/null || true
exec python "$HOME/sahra-ses/sahra_seslen.py" "$@"
KOMUT_SONU
chmod +x "$BIN/sahra-ses"

echo "== 3/3 Seslen-TTS =="
echo "Python sürümü: $(python --version 2>&1)"
TUR="https://termux-user-repository.github.io/pypi/"
# onnxruntime'ın Android (Termux) için hazır paketi PyPI'da yok; TUR deposundaki derlenmiş paket denenir
if pip install onnxruntime --extra-index-url "$TUR" && pip install seslen-tts --extra-index-url "$TUR"; then
    python -c "import onnxruntime; print('onnxruntime', onnxruntime.__version__)" || true
else
    echo
    echo "UYARI: seslen-tts kurulamadı. Python sürümünü ve yukarıdaki hata mesajını Sahra geliştiricisine iletin."
    echo "Bağlantıyı model olmadan denemek için:  sahra-ses --sahte"
fi

echo
echo "Kurulum bitti."
echo "Başlatmak için:   sahra-ses"
echo "Model olmadan deneme (bip sesi):   sahra-ses --sahte"
echo "İlk çalıştırmada yaklaşık 330 MB model iner; Wi-Fi kullanın."
