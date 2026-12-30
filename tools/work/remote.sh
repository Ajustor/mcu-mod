#!/bin/bash
# remote.sh <scene[:part] | group>... : plays them on GitHub, up to twenty at once, on the branch checked out here as it was pushed.
# Scenes, groups and those that stay here: tools/scenes/list.txt. Prints a line for each scene, what went wrong and the link of the run;
# exit code 1 if anything did. "changed" stands for what the commits of this branch concern (tools/scenes/paths.txt): since its last push whose
# scenes all passed on GitHub, or else since it left master. REPEAT=5 before it: five times each, to know whether they are steady.
# ROUGH=any before it: on a slow machine with a slow network (Rough.java); ROUGH=7 always the same trouble, 8 the second time and so on.
# MACHINES=10 before it: that many at once, not the twenty there are for everybody.
# "ship+guard:wear" plays them in one start of the game. Beyond twenty scenes they share machines, and most of them share starts too.
# The whole logs, and the pictures of a scene that failed: gh run download <run> -n scene-<scene>_<part>, or what the table says after "its log".
# Needs gh, signed in, and python. Stopping this script does not stop the run: gh run cancel <run>
{ # read whole before it starts: the branch may change while it waits
cd "$(git rev-parse --show-toplevel)" || exit 1
[ $# -gt 0 ] || { sed -n '2,11s/^# //p' "$0"; exit 1; }
B=$(git branch --show-current); [ -n "$B" ] || { echo "NOT ON A BRANCH"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "NOT COMMITTED"; exit 1; }
git fetch -q origin "$B" 2>/dev/null && [ "$(git rev-parse FETCH_HEAD)" = "$(git rev-parse HEAD)" ] || { echo "NOT PUSHED: git push origin $B"; exit 1; }
if [ "$*" = changed ]; then
	git fetch -q origin master
	WORDS=$(python -B tools/scenes/changed.py since "$(python -B tools/scenes/changed.py base "$B")" 2> >(grep "scenes\|nothing to" | head -1 >&2) | tr -d '\r') || exit 1
	[ "$WORDS" != none ] || { echo "nothing to play"; exit 0; }
	set -- $WORDS
fi
MCU_ROUGH=$ROUGH python -B tools/scenes/scenes.py plan "${REPEAT:-1}" "$*" > /dev/null || exit 1
R=$(gh repo view --json nameWithOwner -q .nameWithOwner) || exit 1
MARK="$(date +%y%m%d-%H%M%S)-$$"
gh workflow run scenes.yml --ref "$B" -f scenes="$*" -f repeat="${REPEAT:-1}" ${ROUGH:+-f rough="$ROUGH"} ${MACHINES:+-f machines="$MACHINES"} -f mark="$MARK" > /dev/null || exit 1
for _ in $(seq 30); do
	sleep 4; ID=$(gh api "repos/$R/actions/workflows/scenes.yml/runs?event=workflow_dispatch&per_page=20" -q ".workflow_runs[] | select(.display_title | contains(\"$MARK\")) | .id" 2>/dev/null); [ -n "$ID" ] && break
done
[ -n "$ID" ] || { echo "THE RUN DID NOT START"; exit 1; }
echo "https://github.com/$R/actions/runs/$ID"
# One question every 20 seconds, whatever the number of scenes; a network that fails for a while is asked again.
until [ "$(gh api "repos/$R/actions/runs/$ID" -q .status 2>/dev/null)" = completed ]; do sleep 20; done
D=$(mktemp -d); trap 'rm -rf "$D"' EXIT
if gh run download "$ID" -R "$R" -n table -D "$D" > /dev/null 2>&1; then cat "$D/table.txt"
else echo "NO TABLE: nothing was played"; gh run view "$ID" -R "$R" --log-failed 2>/dev/null | cut -f3- | cut -c30-230 | grep -v "^##\[\|^ *$" | tail -12; fi
[ "$(gh api "repos/$R/actions/runs/$ID" -q .conclusion)" = success ]
exit; }
