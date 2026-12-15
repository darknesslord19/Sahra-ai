#!/usr/bin/env python3
"""sahra_seslen.py dosyasını kurulum betiğinin içine gömüp tek dosya (sahra-ses-kur.sh) üretir."""
import os
d = os.path.dirname(os.path.abspath(__file__))
py = open(os.path.join(d, "sahra_seslen.py"), encoding="utf-8").read()
assert "SAHRA_SES_SONU" not in py
ust = open(os.path.join(d, "kur_ust.sh"), encoding="utf-8").read()
alt = open(os.path.join(d, "kur_alt.sh"), encoding="utf-8").read()
cikti = os.path.join(d, "sahra-ses-kur.sh")
open(cikti, "w", encoding="utf-8", newline="\n").write(ust + py + ("" if py.endswith("\n") else "\n") + alt)
os.chmod(cikti, 0o755)
print("yazıldı:", cikti)
