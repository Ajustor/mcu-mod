#!/bin/bash
# remote.sh <scene[:part] | group>... : plays them on GitHub, up to twenty at once, on the branch checked out here as it was pushed.
# Scenes, groups and those that stay here: tools/scenes/list.txt. Prints a line for each scene, what went wrong and the link of the run;
# exit code 1 if anything did. REPEAT=5 before it: five times each, to know whether they are steady.
# The whole logs, and the pictures of a scene that failed: gh run download <run> -n scene-<scene>_<part>
# Needs gh, signed in, and python. Stopping this script does not stop the run: gh run cancel <run>
{ # read whole before it starts: the branch may change while it waits
cd "$(git rev-parse --show-toplevel)" || exit 1
[ $# -gt 0 ] || { sed -n '2,6s/^# //p' "$0"; exit 1; }
B=$(git branch --show-current); [ -n "$B" ] || { echo "NOT ON A BRANCH"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "NOT COMMITTED"; exit 1; }
git fetch -q origin "$B" 2>/dev/null && [ "$(git rev-parse FETCH_HEAD)" = "$(git rev-parse HEAD)" ] || { echo "NOT PUSHED: git push origin $B"; exit 1; }
python -B tools/scenes/scenes.py plan "${REPEAT:-1}" "$*" > /dev/null || exit 1
R=$(gh repo view --json nameWithOwner -q .nameWithOwner) || exit 1
MARK="$(date +%y%m%d-%H%M%S)-$$"
gh workflow run scenes.yml --ref "$B" -f scenes="$*" -f repeat="${REPEAT:-1}" -f mark="$MARK" > /dev/null || exit 1
for _ in $(seq 30); do
	sleep 4; ID=$(gh api "repos/$R/actions/workflows/scenes.yml/runs?event=workflow_dispatch&per_page=20" -q ".workflow_runs[] | select(.display_title | endswith(\"$MARK\")) | .id" 2>/dev/null); [ -n "$ID" ] && break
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
