#!/bin/bash
# Two players on a real dedicated server (DuoScenes): one server, Tony connected directly, Steve through a delay.
# usage, from Git Bash:  tools/duo/run.sh [seconds of delay each way, 0.075 by default] [portals|fight|heroes|combos|arsenal|motion|suitup|mark7|health|phase3|nano|nanites|suits|mark85|bifrost|asgard|snap|ship|crew|universes|space|void|story|invasion|loki|lokipath|astral|ultron|wakanda|basedome|jarvisbase|basevoice|hela|dormammu|outriders|thanos|malekith|station|platform|line|machines|guard|gift|stones|cosmic|legion|branches|reactor|places|rocks|hydrabase|octopus|symbiote|skull|winter|rivals|sides|contracts|restart]
# DUO_LIMIT: seconds each player gets, 200 by default (legion, loki, ultron, hela, dormammu, outriders, thanos, malekith, reactor and rivals need 500; sides, contracts and restart 700).
# Needs JAVA_HOME (Java 25 or later) and python. Everything lands in build/run/duo: logs, screenshots, server.
cd "$(dirname "$0")/../.." || exit 1
R=build/run/duo
ROOT=$(pwd -W 2>/dev/null || pwd)
export MCU_DUO_STORY="${2:-portals}"
export MCU_DUO_DIR="$ROOT/$R/signals"
rm -rf "$R"; mkdir -p "$R"/{server,signals,tony,steve}
echo eula=true > "$R/server/eula.txt"
if [ "$MCU_DUO_STORY" = invasion ]; then # an act of its own, that asks for the portal to be shut
	P="$R/server/world/datapacks/duo"; mkdir -p "$P/data/duo/mcu/act"
	echo '{"pack":{"description":"duo","min_format":121,"max_format":9999}}' > "$P/pack.mcmeta"
	echo '{"order":99,"missions":[{"id":"shut","goals":[{"kind":"use","target":"mcu:portal_device"},{"kind":"defeat","target":"#mcu:chitauri","count":99}],"rewards":[],"experience":0}]}' > "$P/data/duo/mcu/act/duo.json"
fi
if [ "$MCU_DUO_STORY" = hela ]; then # and one that asks for the end of Asgard
	P="$R/server/world/datapacks/duo"; mkdir -p "$P/data/duo/mcu/act"
	echo '{"pack":{"description":"duo","min_format":121,"max_format":9999}}' > "$P/pack.mcmeta"
	echo '{"order":99,"missions":[{"id":"heimdall","goals":[{"kind":"use","target":"mcu:heimdall"}],"rewards":[],"experience":0},{"id":"bridge","needs":["heimdall"],"goals":[{"kind":"use","target":"mcu:ragnarok"},{"kind":"defeat","target":"#mcu:fenris"}],"rewards":[],"experience":0},{"id":"hela","needs":["bridge"],"goals":[{"kind":"defeat","target":"#mcu:hela"}],"rewards":[],"experience":0}]}' > "$P/data/duo/mcu/act/duo.json"
fi
if [ "$MCU_DUO_STORY" = outriders ]; then # and one that asks for a city to be held
	P="$R/server/world/datapacks/duo"; mkdir -p "$P/data/duo/mcu/act"
	echo '{"pack":{"description":"duo","min_format":121,"max_format":9999}}' > "$P/pack.mcmeta"
	echo '{"order":99,"missions":[{"id":"wakanda","goals":[{"kind":"use","target":"mcu:tchalla_calls"}],"rewards":[],"experience":0},{"id":"dome","needs":["wakanda"],"goals":[{"kind":"use","target":"mcu:dome_held"},{"kind":"defeat","target":"#mcu:cull_obsidian"},{"kind":"defeat","target":"#mcu:proxima"}],"rewards":[],"experience":0}]}' > "$P/data/duo/mcu/act/duo.json"
fi
if [ "$MCU_DUO_STORY" = thanos ]; then # and one that asks for Thanos
	P="$R/server/world/datapacks/duo"; mkdir -p "$P/data/duo/mcu/act"
	echo '{"pack":{"description":"duo","min_format":121,"max_format":9999}}' > "$P/pack.mcmeta"
	echo '{"order":99,"missions":[{"id":"titan","goals":[{"kind":"use","target":"mcu:titan"}],"rewards":[],"experience":0},{"id":"thanos","needs":["titan"],"goals":[{"kind":"use","target":"mcu:thanos"}],"rewards":[],"experience":0}]}' > "$P/data/duo/mcu/act/duo.json"
fi
# Offline accounts and no whitelist: only this computer can reach it.
cat > "$R/server/server.properties" <<'P'
server-ip=127.0.0.1
server-port=25599
online-mode=false
white-list=false
level-type=minecraft\:flat
gamemode=creative
view-distance=8
spawn-protection=0
max-players=2
pause-when-empty-seconds=0
P
# always the same land; 1 and 158 put a bastion full of piglins at the far end of the portal
echo "level-seed=${MCU_DUO_SEED:-192}" >> "$R/server/server.properties"
for p in tony steve; do
	printf 'skipMultiplayerWarning:true\njoinedFirstServer:true\npauseOnLostFocus:false\ntutorialStep:none\nonboardAccessibility:false\nrenderDistance:8\nsoundCategory_master:0.0\n' > "$R/$p/options.txt"
done
./gradlew gametestClasses --console=plain -q < /dev/null || exit 1

python -I tools/duo/delay.py 25598 25599 "${1:-0.075}" & RELAY=$!
trap 'touch "$R/stop"; kill $RELAY 2>/dev/null' EXIT
# Its story may ask for the server to be stopped and started again with the same world: the signal "restart", answered with "restarted" once it is up again, and only then.
serve() {
	local n=0
	while :; do
		( until [ -f "$R/stop" ] || [ -f "$MCU_DUO_DIR/restart.signal" ]; do sleep 1; done; echo stop; sleep 20 ) | timeout $((${DUO_LIMIT:-200} + 80)) ./gradlew runDuoServer --console=plain >> "$R/server.log" 2>&1
		[ -f "$R/stop" ] && return
		[ -f "$MCU_DUO_DIR/restart.signal" ] || return # it stopped by itself
		n=$((n + 1)); rm -f "$MCU_DUO_DIR/restart.signal"
		( for _ in $(seq 120); do [ "$(grep -c "Done (" "$R/server.log")" -gt $n ] && touch "$MCU_DUO_DIR/restarted.signal" && break; sleep 1; done ) &
	done
}
serve & SERVER=$!
for _ in $(seq 90); do grep -q "Done (" "$R/server.log" && break; sleep 1; done
grep -q "Done (" "$R/server.log" || { echo "the server did not start"; tail -20 "$R/server.log"; exit 1; }

# DUO_SCREENS=1, where there is no screen (GitHub): one for each, since a window without the focus does not hear the mouse.
# And a folder each: both games unpack the same libraries at the same time, and one of them crashed on a half-written one.
screen() { if [ -n "$DUO_SCREENS" ]; then mkdir -p "$ROOT/$R/tmp$1"; JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$ROOT/$R/tmp$1" xvfb-run -n "$1" -s "-screen 0 1920x1080x24" "${@:2}"; else "${@:2}"; fi; }
MCU_DUO_ADDRESS=127.0.0.1:25599 screen 101 timeout ${DUO_LIMIT:-200} ./gradlew runDuoTony --console=plain > "$R/tony.log" 2>&1 < /dev/null & TONY=$!
# The other one after it has read the project: both ask for the same lock there, and one of them once waited for it to the end.
for _ in $(seq 90); do grep -q "^> Task :" "$R/tony.log" && break; sleep 1; done
MCU_DUO_ADDRESS=127.0.0.1:25598 screen 102 timeout ${DUO_LIMIT:-200} ./gradlew runDuoSteve --console=plain > "$R/steve.log" 2>&1 < /dev/null & STEVE=$!
wait $TONY; T=$?
wait $STEVE; U=$?
touch "$R/stop"; wait $SERVER
for p in tony steve; do echo "== $p"; grep -E "\[check\]|AssertionError" "$R/$p.log" | sed 's/.*(mcu) //'; done
echo "== server"; grep -E "/ERROR|Exception|lost connection" "$R/server.log"; grep -E "/WARN\] \(mcu\)" "$R/server.log" | sort | uniq -c
echo "exit codes: tony $T, steve $U"
[ $T = 0 ] && [ $U = 0 ] && ! grep -q "\[check\] FAIL" "$R/tony.log" "$R/steve.log"
