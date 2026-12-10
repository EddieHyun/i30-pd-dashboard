#!/usr/bin/env bash
# Usage: dtc_preview.sh <this repo root> <out dir>
# 고장코드 조회 (DtcDialog) captures from Dtc.report, Korean and English: the 800x480 screen as it opens and the whole list.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$1/shared/src/com/veloster"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
javac -proc:none -encoding UTF-8 -d "$tmp" "$src/i18n/UiText.java" "$src/vehicle/Dtc.java" "$here/DtcPreview.java"
java -Djava.awt.headless=true -Dfile.encoding=UTF-8 -cp "$tmp" com.veloster.vehicle.DtcPreview "$2" "$1/apps/dashboard/assets/fonts/Pretendard-Regular.ttf"
