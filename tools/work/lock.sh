#!/bin/bash
# lock.sh <who> <command...> : several heavy things (Gradle, game scenes) at once, as many as the computer bears.
# A two-player test counts for 2 and there is only one at a time (its port), anything else for 1; 3 in all. One at a
# time for each <who> (its working copy). First come first served. ALONE=1 before it: nothing else meanwhile.
# Shared by every worktree of this clone.
S="$(git rev-parse --path-format=absolute --git-common-dir)/mcu-lock"; who=$1; shift; mkdir -p "$S/queue" "$S/running"
case "$*" in *duo*) w=2;; *) w=1;; esac; [ -n "$ALONE" ] && w=3
me="$(date +%s%N)-$$"; echo "$w $who $*" > "$S/queue/$me"
trap 'rm -f "$S/queue/$me" "$S/running/$me"; [ "$(cat "$S/door/pid" 2>/dev/null)" = $$ ] && rm -rf "$S/door"' EXIT
alive() { kill -0 "$1" 2>/dev/null; }
turn() {
 local used=0 busy=" " duo=0 t a b c
 for t in "$S"/running/*; do [ -e "$t" ] || continue; alive "${t##*-}" || { rm -f "$t"; continue; }; read -r a b c < "$t"; used=$((used+a)); busy="$busy$b "; case "$c" in *duo*) duo=1;; esac; done
 for t in "$S"/queue/*; do
  [ -e "$t" ] || continue; alive "${t##*-}" || { rm -f "$t"; continue; }
  read -r a b c < "$t"; case "$busy" in *" $b "*) [ "$t" = "$S/queue/$me" ] && return 1; continue;; esac
  if [ $((used+a)) -gt 3 ] || { [ $duo = 1 ] && [[ "$c" == *duo* ]]; }; then return 1; fi
  if [ "$t" = "$S/queue/$me" ]; then
   [ $used = 0 ] || [ "$(awk '/^MemFree/{print int($2/1048576)}' /proc/meminfo)" -ge $((3*a)) ]; return; fi
  used=$((used+a)); busy="$busy$b "; [[ "$c" == *duo* ]] && duo=1
 done; return 1; }
while :; do
 if mkdir "$S/door" 2>/dev/null; then echo $$ > "$S/door/pid"
  if turn; then mv "$S/queue/$me" "$S/running/$me"; rm -rf "$S/door"; break; fi; rm -rf "$S/door"
 else p=$(cat "$S/door/pid" 2>/dev/null); [ -n "$p" ] && ! alive $p && rm -rf "$S/door"; fi; sleep 3
done
"$@"
