#!/bin/bash
# series.sh <scene[:part]>... : plays them one after the other, muted and in the background; prints only what matters.
# Those that may share a start of the game do (tools/scenes/list.txt); APART=1: each in its own.
# LIMIT=<seconds per scene, 420 by default>. Whole result: build/last_<scene><part>.out, or build/last_together.out
# Pictures: build/scenes/<scene>_<part>/, contact sheet: build/scenes/sheet_<scene>_<part>.*
# Needs JAVA_HOME, pwsh, python with Pillow. For anything heavy at the same time: go through lock.sh.
cd "$(git rev-parse --show-toplevel)" || exit 1; mkdir -p build/scenes; L=${LIMIT:-420}
SAY="FAIL|finished|exit=|jumps|seat\]|ground was|Caused|error:|JAVA_HOME"
starts=(); [ -n "$APART" ] || mapfile -t starts < <(python tools/scenes/scenes.py starts "$@" | tr -d '\r')
[ ${#starts[@]} -gt 0 ] || starts=("$@")
for x in "${starts[@]}"; do
	if [[ $x = *+* ]]; then
		O=build/last_together.out; echo "== $x"; more=${x//[!+]/}
		if ./gradlew gametestClasses --parallel -q > "$O" 2>&1; then
			pwsh -NoProfile -File tools/scenes/keep-in-background.ps1 -Seconds $(((L+60)*(${#more}+1))) > /dev/null 2>&1 & K=$!
			LIMIT=$L tools/scenes/run.sh "$x" > "$O" 2>&1; kill $K 2>/dev/null
		else echo "COMPILE FAILED"; fi
		grep -E "^== |$SAY" "$O" | cut -c1-200 | uniq | head -$((14*(${#more}+1))); continue
	fi
	s=${x%%:*}; p=${x#*:}; [ "$p" = "$x" ] && p=""; O=build/last_$s$p.out
	echo "== $x"; rm -rf build/scenes/"$s" build/scenes/"$s".log build/scenes/"${s}_$p"
	if ./gradlew gametestClasses --parallel -q > "$O" 2>&1; then
		pwsh -NoProfile -File tools/scenes/keep-in-background.ps1 -Seconds $((L+60)) > /dev/null 2>&1 & K=$!
		MCU_PART=$p LIMIT=$L tools/scenes/run.sh "$s" > "$O" 2>&1; kill $K 2>/dev/null
		[ -d build/scenes/"$s" ] && cp -r build/scenes/"$s" build/scenes/"${s}_$p" && python tools/scenes/sheet.py build/scenes/"${s}_$p" build/scenes/sheet_"${s}_$p" >> "$O" 2>&1
	else echo "COMPILE FAILED"; fi
	grep -E "$SAY" "$O" | cut -c1-200 | sort -u | head -14
done
