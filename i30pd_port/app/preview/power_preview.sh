#!/usr/bin/env bash
# Usage: power_preview.sh <this repo root> <out dir> <hscan raw log>...   (PREVIEW_TORQUE=1 kgf·m default, 0 N·m, 2 lb·ft)
# 출력·토크 proposal: replays the logs through Telemetry + PowerCluster and renders the four views, the one-liners and the sheets.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$1/shared/src/com/veloster"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
javac -proc:none -encoding UTF-8 -sourcepath "$1/shared/src" -d "$tmp" "$here"/android/graphics/*.java "$src/i18n/UiText.java" \
  "$src"/vehicle/*Cluster*.java "$src"/vehicle/{CarPaint,FloatSkin,FloatLayouts,EngineSynth,LapTimer,Tiles,RoadJolt,Weather,ArcadeCarFrames,TaxiFare,TaxiTariff,TaxiZones,TaxiZoneData,GpsFix,CircuitLap,Circuits,CircuitData,TrackPath,Telemetry,Theme,ThemeShapes,HeaderTabs,SettingsLayout,MaintItems,MaintLog,MaintJudge,PitRenderer,SparkRetard,DayPhase,GaugeRenderer,GraphRenderer,PerformanceRenderer,RaceRenderer,RevMatch,ShiftCoach,GearRatios,ArcadeGame,SpeedCal,ShowRenderer,VehicleProfile,DriveStats,GaugeLayout,GraphLayout,OverviewLayout,ShiftGuide,MediaState,SpeedChime,FloatPanel,FloatMusic,MilLamp,PaceNote,PowerCurve}.java \
  "$here"/stubs/*.java "$here/PowerPreview.java"   # stubs: ShiftBeep / EngineSound need android.media, the renderers only read their constants
out="$2";shift 2
fonts="${PREVIEW_FONTS:-$here/fonts}"
java -Djava.awt.headless=true -Dpreview.root="$1" -Dpreview.fonts="$fonts" -Dpreview.theme="${PREVIEW_THEME:-n}" -Dpreview.torque="${PREVIEW_TORQUE:-1}" -cp "$tmp" com.veloster.vehicle.PowerPreview "$1" "$out" "$@"
ls "$out"
