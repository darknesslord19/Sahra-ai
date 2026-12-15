#!/bin/sh
# Sahra yerel ses sunucusu: tek dosyalık kurulum (Termux)
# Kullanım:  sh sahra-ses-kur.sh      (Download klasöründen: sh ~/storage/downloads/sahra-ses-kur.sh)
set -e
KLASOR="$HOME/sahra-ses"
BIN="${PREFIX:-$HOME}/bin"
mkdir -p "$KLASOR" "$BIN"

echo "== 1/3 Paketler =="
pkg update -y
pkg install -y python python-numpy

echo "== 2/3 Sunucu dosyası =="
cat > "$KLASOR/sahra_seslen.py" <<'SAHRA_SES_SONU'
