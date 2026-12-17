#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p app/src/main/res/raw
# All speech is generated at build time; no speech engine, internet or data access at runtime.
espeak-ng -v tr -s 138 -p 48 -w app/src/main/res/raw/bismillah.wav "Bismillah"
espeak-ng -v tr -s 138 -p 48 -w app/src/main/res/raw/full_charge.wav "Elhamdülillah. Şarj yüzde yüz."
