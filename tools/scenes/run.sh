#!/bin/bash
# Plays test scenes one after the other. Needs JAVA_HOME (Java 25 or later) and python with Pillow.
# usage, from Git Bash:  tools/scenes/run.sh <scene>...      LIMIT=<seconds per scene, 300 by default>
# Logs, contact sheets and pictures land in build/scenes. Never two runs at once: they share build/run.
# MODS=<folder of .jar> plays along with these mods.
cd "$(dirname "$0")/../.." || exit 1
OUT=build/scenes; mkdir -p "$OUT"
if [ -n "$MODS" ]; then
	MODS=$(cd "$MODS" && (pwd -W 2>/dev/null || pwd))
	MCU_EXTRA_MODS=$(for jar in "$MODS"/*.jar; do printf '%s;' "$jar"; done); export MCU_EXTRA_MODS=${MCU_EXTRA_MODS%;}
fi
for scene in "$@"; do
	rm -rf build/run/clientGameTest/screenshots "$OUT/$scene"
	MCU_SHOWCASE=$scene timeout "${LIMIT:-300}" ./gradlew runClientGameTest --console=plain > "$OUT/$scene.log" 2>&1 < /dev/null
	echo "$scene exit=$?"
	grep -E "\[check\]|Caused by|BUILD|Rejecting|Missing|mcu.*(ERROR|WARN)" "$OUT/$scene.log" | cut -c1-230
	[ -d build/run/clientGameTest/screenshots ] && cp -r build/run/clientGameTest/screenshots "$OUT/$scene"
	python tools/scenes/sheet.py "$OUT/$scene" "$OUT/sheet_$scene"
done
