#!/usr/bin/env bash
# Usage: navi_marks_preview.sh <repo root> <out dir>   (시안 2026-12-16: 지도 안내의 다른 표시, NaviMarksPreview.java)
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$1/shared/src/com/veloster"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
javac -proc:none -encoding UTF-8 -nowarn -sourcepath "$1/shared/src" -d "$tmp" "$here"/android/graphics/*.java "$src/i18n/UiText.java" \
  "$src"/vehicle/{PitRenderer,NaviMarks,Tbt,NaviLanes,Theme,Telemetry}.java "$here"/stubs/*.java "$here/NaviMarksPreview.java"
java -Djava.awt.headless=true -Dpreview.root="$1" -Dpreview.fonts="${PREVIEW_FONTS:-$here/fonts}" -cp "$tmp" com.veloster.vehicle.NaviMarksPreview "$2"
