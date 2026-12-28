#!/bin/bash
# duos.sh <story>... : two players on a real server. DUO_LIMIT=<seconds per player> (500 for the bosses), LIMIT=<seconds the
# windows are kept in the background, 300 by default: take more than DUO_LIMIT>. Whole result: build/duo_<story>.out, pictures: build/duo_shots_<story>
cd "$(git rev-parse --show-toplevel)" || exit 1; mkdir -p build
for x in "$@"; do
	rm -f build/run/duo/*.log
	pwsh -NoProfile -File tools/scenes/keep-in-background.ps1 -Seconds "${LIMIT:-300}" > /dev/null 2>&1 & K=$!
	tools/duo/run.sh 0.075 "$x" > "build/duo_$x.out" 2>&1; kill $K 2>/dev/null
	echo "== duo $x: $(cat build/run/duo/tony.log build/run/duo/steve.log 2>/dev/null | grep -c 'check\] ok') ok"
	grep -h "FAIL\|Caused\|jump together\|out of the seat\|kicked\|Kicked\|Flying" build/run/duo/tony.log build/run/duo/steve.log build/run/duo/server.log | cut -c1-230 | head -14
	rm -rf "build/duo_shots_$x"; mkdir -p "build/duo_shots_$x"; find build/run/duo -name "*.png" -exec cp {} "build/duo_shots_$x" \;
done
