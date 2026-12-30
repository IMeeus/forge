#!/bin/bash
# One game in Forge's own window against the AI as it plays in the simulator (after build.sh).
#   play.sh deck=elementals pool=precons            you play Elementals against three random decks of the pool
#   play.sh watch [deck=elementals] pool=precons    four AI players; deck= is sure to be one of them
# The log goes to results/played/.
set -eo pipefail
. "$(dirname "$0")/env.sh"
set_version
headless=false
# The --add-opens are those Forge's own launcher uses.
opens=$(grep -o '<addopen.java.args>[^<]*' "$ROOT/forge-gui-desktop/pom.xml" | cut -d'>' -f2)
forge_java -Xmx4096m -Xss8m -Dio.netty.tryReflectionSetAccessible=true -Dfile.encoding=UTF-8 $opens forge.alexpod.TablePlay "$@"
