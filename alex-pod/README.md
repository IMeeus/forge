# Pod simulator

Plays AI-versus-AI Commander games between the decks in `decks/` and reports win rates. Plain Forge 2.0.16, except for the changes listed below.

    ./build.sh                                  # after every code change
    ./test.sh                                   # our own tests
    ./sim.sh run name=baseline games=360        # the same name continues a stopped run
    ./sim.sh report name=baseline
    ./sim.sh log name=look game=12              # one game again, with its full log
    ./repeat.sh "2 5"                           # do games still repeat exactly?

## Table rules

Off unless asked for with `rules=`: `all`, or some of these, separated by commas. They hold for every player.

| Rule | What it does |
|---|---|
| `mulligan` | Redraw 7 for free until there are 3 lands, then keep the hand |
| `attack-target:1.5` | Attack the biggest threat if it scores 1.5 times the next one, otherwise whoever has the most life of those within that range |
| `safe-knockouts` | Knock out with as few attackers as it takes, and not if one of the players left could then kill you, unless you would die anyway |

`logs=yes` keeps the log of every game.

## Deck styles

Off unless asked for with `styles=`: `all`, or some decks, such as `styles=cloud,sauron:midrange` (Cloud in its own style, Sauron as midrange, the others plain Forge).

- `styles/decks.txt` has each deck's own style.
- `styles/*.ai` are the styles: aggro, midrange, control, ramp and politics. Each lists only the Forge AI settings that differ from the default; edit them freely.

## Deck plans

Off unless asked for with `plans=`: `all`, or some decks. A plan plays a deck the way its page in `plans/` says; what the page does not mention goes by the deck's style or plain Forge. So far: `nelly-borca` and `teval`.

The page is the source: change it first, then the code (`forge-ai/.../PodPlan*.java`) and its tests (`PodPlan*Test`). If a plan crashes Forge decides instead, and the report says how often that happened.

## New decks

    ./import.sh https://archidekt.com/decks/123/name my-deck

Saves a fixed copy in `decks/`, or says what is wrong, and lists the cards Forge's AI plays badly. Then give the deck a style in `styles/decks.txt`.

## Notes

- 360 games is every group of 4 decks (15) in every seating (24) once.
- The same seed gives the same game, so two runs can be compared game by game. Check with `repeat.sh` after changing code.
- Unfinished and crashed games count for nobody and are shown apart.

## Changes to Forge's own code

- Table rules: `TableRules` and `PodAttackRules` are ours, with hooks in `GameRules`, `LondonMulligan`, `PlayerControllerAi` and `AiAttackController`.
- Plans: `PodPlan` and its hooks in `AiController`, `AiAttackController`, `PlayerControllerAi` and `LobbyPlayerAi`.
- Styles: `AiProfileUtil.addProfile` loads them, and the setting `POD_CAREFUL_ATTACKER` (`AiProps`, `PlayerControllerAi`) replaces Forge's guess from the average mana value.
- `ReplacementEffect`, `SpellAbility`, `StaticAbility`, `Trigger`: hash codes that are the same in every process. Without this games do not repeat.
- `GameActionUtil`, `GameAction`: no recalculation of the whole board for every spell because of Inspiring Statuary.
- `ComboPlan`, `AiController`: predicts whether life is in danger only when a play depends on it.
- `ChangeZoneAi`: chooses an opponent only when the card targets one.
- The AI gets 60 seconds per decision instead of 5 (set in `PodWorker`). At 5 it sometimes did nothing on a big board.
