#!/bin/bash
# release.sh <version> <notes.md> <title> <picture>... : everything tested and committed beforehand.
# Builds here first: the tag goes online only once it is known to build, and its release follows at once (announced on Discord).
# Needs JAVA_HOME and gh, signed in. Takes several minutes.
set -e
cd "$(git rev-parse --show-toplevel)"
V=$1; N=$2; T=$3; shift 3; R=build/release/$V
[ -z "$(git status --porcelain)" ] || { echo "NOT COMMITTED"; exit 1; }
grep -q "version=$V$" gradle.properties || { echo "WRONG VERSION in gradle.properties"; exit 1; }
for f in "$N" "$@"; do [ -s "$f" ] || { echo "MISSING $f"; exit 1; }; done
gh auth status >/dev/null 2>&1 || { echo "gh is not signed in"; exit 1; }
git fetch -q --tags; [ "$(git rev-list --count HEAD..origin/master)" = 0 ] || { echo "BEHIND master"; exit 1; }
[ -z "$(git tag -l "v$V")" ] || { echo "TAG EXISTS"; exit 1; }
bash tools/work/lock.sh main ./gradlew test build -q
[ -s "build/libs/mcu-$V.jar" ]; [ -z "$(git status --porcelain)" ]
git push -q origin HEAD:master; git tag "v$V"; git push -q origin "v$V"
for i in $(seq 20); do ID=$(gh run list -w build -b "v$V" -L 1 --json databaseId -q '.[0].databaseId'); [ -n "$ID" ] && break; sleep 3; done
gh run watch "$ID" --exit-status --interval 10 >/dev/null 2>&1 || { echo "BUILD FAILED"; exit 1; }
rm -rf "$R"; mkdir -p "$R"; gh run download "$ID" -D "$R"; J=$(find "$R" -name "mcu-$V.jar"); [ -n "$J" ]
unzip -p "$J" fabric.mod.json | grep -Eq "\"version\": ?\"$V\""
gh release create "v$V" "$J" "$@" --verify-tag --latest --title "$T" --notes-file "$N"
sleep 10; A=$(gh run list -w release-hub.yml -b "v$V" -L 1 --json databaseId -q '.[0].databaseId'); gh run watch "$A" --exit-status --interval 5 >/dev/null 2>&1 && echo "discord ok" || echo "DISCORD FAILED"
gh release view "v$V" --json name,url,assets -q '{name,url,a:[.assets[].name]}'
