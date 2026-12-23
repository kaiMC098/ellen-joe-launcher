#!/bin/sh
# Memasang example-mod menjadi example-mod.ejmod (ZIP biasa, manifest di akar).
set -eu
here=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
out="$here/example-mod.ejmod"
cd "$here/example-mod"
rm -f "$out"
zip -X -r "$out" manifest.json theme.json hud.json widgets
echo "Selesai: $out"
