#!/bin/bash
# Plays test scenes one after the other. Needs JAVA_HOME (Java 25 or later) and python with Pillow.
# usage, from Git Bash:  tools/scenes/run.sh <scene>...      LIMIT=<seconds per scene, 300 by default>
# "ship+guard:wear+iron" plays them in one start of the game, each in worlds of its own; one that falls takes no other along: those after it are
# played in a new start. MCU_PART is for a scene alone.
# Logs, contact sheets and pictures land in build/scenes. Never two runs at once: they share build/run.
# MODS=<folder of .jar> plays along with these mods.
cd "$(dirname "$0")/../.." || exit 1
OUT=build/scenes; SHOTS=build/run/clientGameTest/screenshots; mkdir -p "$OUT"
if [ -n "$MODS" ]; then
	MODS=$(cd "$MODS" && (pwd -W 2>/dev/null || pwd))
	# As Java separates paths: a semicolon on Windows, a colon elsewhere.
	case $(uname -s) in MINGW*|MSYS*|CYGWIN*) SEP=';' ;; *) SEP=: ;; esac
	MCU_EXTRA_MODS=$(for jar in "$MODS"/*.jar; do printf '%s%s' "$jar" "$SEP"; done); export MCU_EXTRA_MODS=${MCU_EXTRA_MODS%"$SEP"}
fi
# told <scene, as a file name> <folder of its pictures>
told() {
	grep -E "\[check\]|Caused by|BUILD|Rejecting|Missing|mcu.*(ERROR|WARN)" "$OUT/$1.log" | cut -c1-230
	[ -d "$2" ] && cp -r "$2" "$OUT/$1"
	[ "$2" = $SHOTS ] || rm -rf "$2"
	python tools/scenes/sheet.py "$OUT/$1" "$OUT/sheet_$1"
}
for start in "$@"; do
	left=${start//+/ }
	while [ -n "$left" ]; do
		set -- $left
		if [ "$start" = "${start/+/}" ]; then
			rm -rf $SHOTS "$OUT/$1"
			MCU_SHOWCASE=$1 timeout "${LIMIT:-300}" ./gradlew runClientGameTest --console=plain > "$OUT/$1.log" 2>&1 < /dev/null
			echo "$1 exit=$?"; told "$1" $SHOTS; break
		fi
		rm -rf $SHOTS build/run/clientGameTest/config/mcu-client.json
		MCU_SHOWCASE=$(printf '%s,' "$@") MCU_PART= timeout $((${LIMIT:-300} * $#)) ./gradlew runClientGameTest --console=plain > "$OUT/start.log" 2>&1 < /dev/null
		code=$?; played=0
		while read -r scene how _; do
			id=${scene//:/_}; played=$((played + 1)); rm -rf "${OUT:?}/$id"
			if [ "$how" = over ]; then echo "== $scene"; told "$id" "$SHOTS/$id"; else echo "== $scene exit=$code, cut short"; told "$id" $SHOTS; fi
		done < <(python tools/scenes/scenes.py cut "$OUT/start.log" "$OUT" | tr -d '\r')
		[ $played -gt 0 ] || { echo "$left exit=$code, no scene began: $OUT/start.log"; break; }
		shift $played; left=$*
	done
done
