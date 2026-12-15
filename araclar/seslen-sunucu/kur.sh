#!/data/data/com.termux/files/usr/bin/sh
# Sahra yerel ses sunucusu kurulumu (Termux)
set -e
pkg update -y
pkg install -y python python-numpy
pip install seslen-tts
echo "Kurulum bitti. Başlatmak için:  python sahra_seslen.py"
echo "İlk çalıştırmada model (~330 MB) indirilir; Wi-Fi kullanın."
