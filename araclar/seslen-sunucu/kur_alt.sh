SAHRA_SES_SONU

cat > "$BIN/sahra-ses" <<'KOMUT_SONU'
#!/bin/sh
# Telefon uyumasın, Termux kapanmasın
termux-wake-lock 2>/dev/null || true
exec python "$HOME/sahra-ses/sahra_seslen.py" "$@"
KOMUT_SONU
chmod +x "$BIN/sahra-ses"

echo "== 3/3 Seslen-TTS =="
pip install seslen-tts || echo "UYARI: seslen-tts kurulamadı. Hata mesajını Sahra geliştiricisine iletin. Deneme için: sahra-ses --sahte"

echo
echo "Kurulum bitti."
echo "Başlatmak için:   sahra-ses"
echo "Model olmadan deneme (bip sesi):   sahra-ses --sahte"
echo "İlk çalıştırmada yaklaşık 330 MB model iner; Wi-Fi kullanın."
