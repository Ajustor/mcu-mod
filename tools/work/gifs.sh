#!/bin/bash
# gifs.sh <pictures of a scene> <folder of the GIFs> [<film>=<name of its GIF>[:<left>,<top>,<size>]]... : one GIF for each film, looping, as
# fast as the game. The three numbers keep only a part of the picture, 0 to 1 of it, to see what moves from closer.
# The films are those of a scene played with MCU_GIF=1 (see Film in the gametest sources), one picture a tick:
#   MCU_GIF=1 bash tools/work/series.sh station:films && bash tools/work/gifs.sh build/scenes/station_films <folder> decollage=armure-decollage
# Without names, every film gets its own. Needs ffmpeg. WIDTH=<640>  REST=<seconds still at the end, 0.5>  MAX=<MB, 8>
IN=$1; OUT=$2; shift 2; mkdir -p "$OUT"
[ $# = 0 ] && for f in "$IN"/film_*; do n=${f##*/film_}; set -- "$@" "$n=$n"; done
for x in "$@"; do
	F="$IN/film_${x%%=*}"; N=${x#*=}; G="$OUT/${N%%:*}.gif"; W=${WIDTH:-640}; C=0,0,1
	case $N in *:*) C=${N#*:} ;; esac
	IFS=, read -r L T Z <<< "$C"
	[ -d "$F" ] || { echo "no film $F"; continue; }
	# Narrower until it is light enough to be sent.
	while :; do
		ffmpeg -v error -y -framerate 20 -i "$F/%04d.png" -filter_complex \
			"[0]tpad=stop_mode=clone:stop_duration=${REST:-0.5},crop=iw*$Z:ih*$Z:iw*$L:ih*$T,scale=$W:-2:flags=lanczos,split[a][b];[a]palettegen=stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle" \
			-r 20 -loop 0 "$G" || break
		S=$(stat -c %s "$G"); [ "$S" -le $((${MAX:-8} * 1000000)) ] || [ "$W" -le 320 ] && break
		W=$((W * 9 / 10 / 2 * 2))
	done
	echo "$G: $(ls "$F" | wc -l) pictures, $W px, $((S / 1000)) kB"
done
