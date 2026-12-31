#!/bin/bash
# Win rates for a deck pool (after build.sh). A run is a folder in results/; the same name continues it.
#   sim.sh run name=X pool=precons|custom [games=60] [minutes=N] [decks=a,b,c,d] [seed=1] [workers=4] [game-seconds=900]
#              pool: a file in pools/; decks= plays only some decks of it
#              [with=ozai]  only games with this deck in them
#              [table=none|all|mulligan,safe-knockouts,commander-safety,board-wipes,save-removal,mana-rocks,keep-defence,own-upkeep,expiring-first,find-lands,save-library,skip-unbeatable,attack-tax,airbent-commander,tapped-lands,forced-attackers]
#              [cards=none|all]  (card behavior)
#              [styles=none|all|cloud,sauron:midrange]  (styles/decks.txt has each deck's own style)
#              [decks-behavior=none|all|black-panther,cloud,dina,elementals,jace,nelly-borca,ozai,sauron,sauron-dark-lord,terra,teval,thanos]  (the rules are at the top of each class)
#              [logs=yes]  keep the full log of every game
#              [positions=yes]  save the start of every turn, to play it again with "turn"
#   sim.sh report name=X
#   sim.sh log name=X pool=P game=N [the run's decks=, seed=, table=, cards=, styles=, decks-behavior=, with= and game-seconds=]    one game again, with its full log
#   sim.sh log name=Y like=X game=N,M    the same with the settings of run X, whatever its code was; several games are played at once [workers=3]
#   sim.sh turn name=X turns=4:23,4:24,7:all    these turns (game:turn) again from their saved positions, with the code of now [workers=3]; the logs go to turns/ in the run
#   sim.sh turn name=X from=folder    all positions in this folder, such as tuning/<deck>/positions, with the settings of run X; the logs go to turns/kept/
set -eo pipefail
. "$(dirname "$0")/env.sh"
set_version
timed "sim.sh $*"
args=()
for a in "$@"; do
  case "$a" in from=*) a="from=$(winpath "$(cd "${a#from=}" && pwd)")" ;; esac  # Java starts in another folder
  args+=("$a")
done
forge_java forge.alexpod.TableRunner "${args[@]}"
