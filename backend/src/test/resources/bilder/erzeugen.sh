#!/bin/sh
# KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
# Erzeugt die Testbilder beispiel.webp und drehung-gps.jpg (PR 5) in einem Ubuntu-Container mit libvips und exiftool:
#   docker run --rm -v "<dieser Ordner>:/out" ubuntu:24.04 sh /out/erzeugen.sh
# Erzeugt am 27.11.2026 mit vips 8.15.1 (Ubuntu 24.04). Ohne Personen, einfarbig. Metadaten nur in drehung-gps.jpg,
# weil GiftImageTest dort das Entfernen und die Drehung prueft.
set -e
apt-get update -qq >/dev/null
DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends libvips-tools libheif-plugin-libde265 libimage-exiftool-perl >/dev/null
cd /out
# WebP 48 x 32, einfarbig, ohne Metadaten
vips black schwarz.v 48 32 --bands 3
vips linear schwarz.v farbe.v "1 1 1" "40 160 90" --uchar
vips copy farbe.v "beispiel.webp[Q=80,strip]"
# JPEG 64 x 32 (gespeichert), EXIF-Ausrichtung 6, GPS, Kamera, XMP
vips black s2.v 64 32 --bands 3
vips linear s2.v f2.v "1 1 1" "200 80 40" --uchar
vips copy f2.v "roh.jpg[Q=85,strip]"
exiftool -q -overwrite_original -Orientation#=6 -Make=Testkamera -Model=Modell \
  -GPSLatitude=48.2082 -GPSLatitudeRef=N -GPSLongitude=16.3738 -GPSLongitudeRef=E \
  -XMP-dc:Description=Geschenktest roh.jpg
mv roh.jpg drehung-gps.jpg
rm -f *.v
exiftool -s -Orientation -Make -GPSLatitude -XMP-dc:Description -ImageSize drehung-gps.jpg
vipsheader beispiel.webp drehung-gps.jpg
vips --version
ls -l
