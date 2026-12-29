# Pod simulator

Plays AI-versus-AI Commander games between the decks in `decks/` and reports win rates. Plain Forge 2.0.16, except for the changes listed below.

    ./build.sh                                  # after every code change
    ./test.sh                                   # our own tests
    ./sim.sh run name=baseline games=360        # the same name continues a stopped run
    ./sim.sh report name=baseline
    ./sim.sh log name=look game=12              # one game again, with its full log
    ./repeat.sh "2 5"                           # do games still repeat exactly?

- 360 games is every group of 4 decks (15) in every seating (24) once.
- The same seed gives the same game, so two runs can be compared game by game. Check with `repeat.sh` after changing code.
- Unfinished and crashed games count for nobody and are shown apart.

## Changes to Forge's own code

- `ReplacementEffect`, `SpellAbility`, `StaticAbility`, `Trigger`: hash codes that are the same in every process. Without this games do not repeat.
- `GameActionUtil`, `GameAction`: no recalculation of the whole board for every spell because of Inspiring Statuary.
- `ComboPlan`, `AiController`: predicts whether life is in danger only when a play depends on it.
- `ChangeZoneAi`: chooses an opponent only when the card targets one.
- The AI gets 60 seconds per decision instead of 5 (set in `PodWorker`). At 5 it sometimes did nothing on a big board.
