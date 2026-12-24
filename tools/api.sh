#!/bin/bash
# Looks into the game and Fabric API classes, whose names are not obfuscated in 26.3. Needs JAVA_HOME.
#   tools/api.sh <regex>                  classes whose path matches
#   tools/api.sh -p <full.class.Name>     its signatures (javap options may come before the name: -private -c)
CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches"
CP=$(find "$CACHE/fabric-loom/minecraftMaven/net/minecraft" "$CACHE/modules-2/files-2.1/net.fabricmc.fabric-api" -name "*.jar" ! -name "*sources*" \
	| if command -v cygpath > /dev/null; then cygpath -m -f - | tr '\n' ';'; else tr '\n' ':'; fi)
if [ "$1" = "-p" ]; then shift; exec "$JAVA_HOME/bin/javap" -cp "$CP" "$@"; fi
IFS=$'\n;'; for jar in $CP; do unzip -Z1 "$jar" 2> /dev/null; done | grep '\.class$' | grep -v '\$' | sort -u | grep -E "$1"
