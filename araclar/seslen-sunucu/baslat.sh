#!/data/data/com.termux/files/usr/bin/sh
# Telefon uyumasın, Termux kapanmasın
termux-wake-lock 2>/dev/null || true
cd "$(dirname "$0")"
exec python sahra_seslen.py "$@"
