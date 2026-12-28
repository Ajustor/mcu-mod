#!/bin/bash
# series.sh <scene[:part]>... : plays them one after the other, muted and in the background; prints only what matters.
# LIMIT=<seconds per scene, 420 by default>. Whole result: build/last_<scene><part>.out
# Pictures: build/scenes/<scene>_<part>/, contact sheet: build/scenes/sheet_<scene>_<part>.*
# Needs JAVA_HOME, pwsh, python with Pillow. For anything heavy at the same time: go through lock.sh.
cd "$(git rev-parse --show-toplevel)" || exit 1; mkdir -p build/scenes; L=${LIMIT:-420}
for x in "$@"; do
	s=${x%%:*}; p=${x#*:}; [ "$p" = "$x" ] && p=""; O=build/last_$s$p.out
	echo "== $x"; rm -rf build/scenes/"$s" build/scenes/"$s".log build/scenes/"${s}_$p"
	if ./gradlew gametestClasses --parallel -q > "$O" 2>&1; then
		pwsh -NoProfile -File tools/scenes/keep-in-background.ps1 -Seconds $((L+60)) > /dev/null 2>&1 & K=$!
		MCU_PART=$p LIMIT=$L tools/scenes/run.sh "$s" > "$O" 2>&1; kill $K 2>/dev/null
		[ -d build/scenes/"$s" ] && cp -r build/scenes/"$s" build/scenes/"${s}_$p" && python tools/scenes/sheet.py build/scenes/"${s}_$p" build/scenes/sheet_"${s}_$p" >> "$O" 2>&1
	else echo "COMPILE FAILED"; fi
	grep -E "FAIL|finished|exit=|jumps|seat\]|ground was|Caused|error:|JAVA_HOME" "$O" | cut -c1-200 | sort -u | head -14
done
