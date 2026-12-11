#!/usr/bin/env bash
# Usage: custom_preview.sh <this repo root> <out dir>
# 커스텀 화면 (35, CustomCluster) captures in three themes, warnings, English; and the drawing cost next to 클래식 (draw calls,
# measureText and PC ms a frame: relative only).
# Layout check only: the real compile against android.jar happens in the app build (app/README.md).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$1/shared/src/com/veloster"
log="$here/../../logs/act_one_drive_10min_20261029_183922.log"
out="$2"
tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
javac -proc:none -encoding UTF-8 -sourcepath "$1/shared/src" -d "$tmp" "$here"/android/graphics/*.java "$src/i18n/UiText.java" \
  "$src"/vehicle/*Cluster*.java "$src"/vehicle/{CarPaint,FloatSkin,FloatLayouts,EngineSynth,LapTimer,Tiles,RoadJolt,Weather,ArcadeCarFrames,TaxiFare,TaxiTariff,TaxiZones,TaxiZoneData,GpsFix,CircuitLap,Circuits,CircuitData,TrackPath,Telemetry,Theme,ThemeShapes,HeaderTabs,SettingsLayout,MaintItems,MaintLog,MaintJudge,PitRenderer,SparkRetard,DayPhase,GaugeRenderer,GraphRenderer,PerformanceRenderer,RaceRenderer,RevMatch,ShiftCoach,GearRatios,ArcadeGame,SpeedCal,ShowRenderer,VehicleProfile,DriveStats,GaugeLayout,GraphLayout,OverviewLayout,ShiftGuide,MediaState,SpeedChime,FloatPanel,FloatMusic,MilLamp}.java \
  "$here"/stubs/*.java "$here/TabsPreview.java" "$here/CustomPreview.java"   # stubs: ShiftBeep / EngineSound need android.media, the renderers only read their constants
fonts="${PREVIEW_FONTS:-$here/fonts}"   # Android 4.2 Roboto if there; else the repo's Pretendard, as the host tests draw
java -Dstdout.encoding=UTF-8 -Djava.awt.headless=true -Dpreview.root="$1" -Dpreview.fonts="$fonts" -Dpreview.base="$1/apps/dashboard/assets/fonts/Pretendard-Regular.ttf" -cp "$tmp" com.veloster.vehicle.CustomPreview "$log" "$out"
