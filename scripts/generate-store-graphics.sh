#!/usr/bin/env bash
# Regenerates the store icon (512x512) and feature graphic (1024x500) in
# fastlane/metadata/android/<locale>/images/ from the launcher icon's clock
# glyph (app/src/main/res/drawable/ic_launcher_foreground.xml, 16x16 units:
# a ring of radius 7 / width 2 and the hand path below).
# Needs ImageMagick 7 (`magick`) and the Liberation Sans font.
set -euo pipefail

cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

blue='#0082C9'
meta=fastlane/metadata/android

# The glyph at 64x (1024 px), downscaled for antialiasing.
magick -size 1024x1024 xc:none \
  -fill none -stroke white -strokewidth 128 -draw 'circle 512,512 960,512' \
  -stroke none -fill white \
  -draw "scale 64,64 path 'M7,7H4v2h4c0.552,0,1-0.448,1-1V3H7V7z'" \
  "$tmp/glyph.png"

feature() { # <locale> <subtitle> <tagline>
  mkdir -p "$meta/$1/images"
  magick "$tmp/glyph.png" -resize 228x228 "$tmp/glyph-icon.png"
  magick -size 512x512 "xc:$blue" "$tmp/glyph-icon.png" -gravity center -composite \
    -depth 8 -strip "$meta/$1/images/icon.png"
  magick "$tmp/glyph.png" -resize 220x220 "$tmp/glyph-feature.png"
  magick -size 1024x500 "gradient:$blue-#00639A" \
    "$tmp/glyph-feature.png" -geometry +110+140 -composite \
    -font Liberation-Sans-Bold -pointsize 64 -fill white -annotate +390+232 'Time Tracker' \
    -font Liberation-Sans -pointsize 40 -fill '#DCEFFA' -annotate +392+292 "$2" \
    -font Liberation-Sans -pointsize 26 -fill '#BFE0F5' -annotate +392+352 "$3" \
    -depth 8 -strip "$meta/$1/images/featureGraphic.png"
}

feature en-US 'for Nextcloud' 'Track your work time on your own server'
feature de-DE 'für Nextcloud' 'Arbeitszeit auf dem eigenen Server erfassen'
