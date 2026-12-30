# Pod simulator

Plays AI-versus-AI Commander games between the decks of one pool and reports win rates. Forge as of 29 December 2026 (f5f880922e, between 2.0.16 and 2.0.17), except for the changes listed below.

    ./build.sh                                  # after every code change
    ./test.sh                                   # our own tests
    ./sim.sh run name=baseline pool=precons games=360    # the same name continues a stopped run
    ./sim.sh report name=baseline
    ./sim.sh log name=look pool=precons game=12          # one game again, with its full log
    ./repeat.sh "2 5" pool=precons              # do games still repeat exactly?

## Deck pools

Decks only play against decks of the same pool, so every run names one with `pool=`. A pool is a file in `pools/` that lists its decks, one per line:

- `precons`: precons as they come out of the box.
- `custom`: our own decks.

All decks are in `decks/`, each under a name of its own, and a deck can be in several pools. Its style and deck behavior go with it. `decks=` plays only some decks of the pool, at least four. Table and card behavior are the same for every pool.

## Who decides

Each layer only speaks up where it has something to say, and the first one that does wins:

1. **Deck behavior**: what this deck wants.
2. **Card behavior**: how anyone plays this card well.
3. **Table behavior**: how we play in general.
4. **Forge**, with the deck's style.

The `/tune-deck` skill describes how to teach a deck to play.

## Table behavior

Off unless asked for with `table=`: `all`, or some of these, separated by commas. It holds for every player.

| Name | What it does |
|---|---|
| `mulligan` | Redraw 7 for free until there are 3 lands, then keep the hand |
| `safe-knockouts` | Knock out with as few attackers as it takes, and not if one of the players left could then kill you, unless you would die anyway. The other attackers may go to the next biggest threat, except those needed as blockers |
| `commander-safety` | A commander attacks only if it survives blocks by up to three creatures, or if the attack knocks a player out |
| `board-wipes` | Wipe when the opponents together lose at least three creatures and twice the value you do, or to stay alive. A wipe goes before other spells, so that it doesn't take what was just cast. Wipes that bring creatures back are left to the deck |
| `save-removal` | Keep single-target removal for what matters: what would kill you or your commander, the last blocker before a knockout, a commander, or one of the strongest permanents. With a full hand anything goes |
| `mana-rocks` | Mana rocks go before other spells in the first main phase |
| `keep-defence` | A creature stays home if the hardest attack by one opponent would otherwise cost more than a third of our life, and it makes that less. Not when it has vigilance or knocks a player out |
| `own-upkeep` | Spend no mana in our own upkeep and draw step: see the new card first. Counterspells and saving something of ours are fine |

`logs=yes` keeps the log of every game.

## Card behavior

Off unless asked for with `cards=all`. The rules, one entry per card, are at the top of `CardBehavior`.

## Deck styles

Off unless asked for with `styles=`: `all`, or some decks, such as `styles=cloud,sauron:midrange` (Cloud in its own style, Sauron as midrange, the others plain Forge).

- `styles/decks.txt` has each deck's own style.
- `styles/*.ai` are the styles: aggro, midrange, control, ramp and politics. Each lists only the Forge AI settings that differ from the default; edit them freely.

## Deck behavior

Off unless asked for with `decks-behavior=`: `all`, or some decks. So far: `cloud`, `dina`, `elementals`, `jace`, `nelly-borca`, `ozai`, `sauron`, `sauron-dark-lord`, `terra`, `teval` and `thanos`.

How a deck plays is written in numbered rules at the top of its class (`forge-ai/.../*Behavior.java`), and its tests (`*BehaviorTest`) go by those numbers. If it crashes Forge decides instead, and the report says how often that happened.

## New decks

    ./import.sh https://archidekt.com/decks/123/name my-deck

Saves a fixed copy in `decks/`, or says what is wrong, and lists the cards Forge's AI plays badly. Then add the deck to a pool in `pools/` and give it a style in `styles/decks.txt`.

## Notes

- A full cycle is every group of 4 decks in every seating (24) once: 360 games for a pool of 6 decks (15 groups), 120 for 5 decks (5 groups).
- The same seed gives the same game, so two runs can be compared game by game. Check with `repeat.sh` after changing code.
- Unfinished and crashed games count for nobody and are shown apart.

## Changes to Forge's own code

- Table behavior: `TableBehavior`, `TableAttackBehavior` and `TableSpellBehavior` are ours, set per player on `LobbyPlayerAi`, with hooks in `PlayerControllerAi`, `AiAttackController`, `AiController`, `DestroyAllAi`, `DamageAllAi` and `PumpAllAi`.
- Free mulligans: `GameRules.hasFreeMulligans`, used by `LondonMulligan`; on when the table behavior `mulligan` is.
- Card behavior: `CardBehavior` is ours; it shares the hooks of the deck behavior.
- Deck behavior: `DeckBehavior` and its hooks in `AiController`, `AiAttackController`, `PlayerControllerAi`, `AiCostDecision` and `LobbyPlayerAi`.
- `PlayerControllerAi`: deck and card behavior can decline a trigger that says "you may pay". Forge always pays. This also holds for paying life.
- `AiCostDecision`, `PlayerControllerAi`: deck and card behavior can say what is sacrificed as a cost, and card behavior how many permanents when it may be any number.
- `AiController`: Forge never plays the cards that it marks as too hard for the AI (`AI:RemoveDeck:All`), such as Toxic Deluge and Faithless Looting. Now it does when deck or card behavior says so.
- Styles: `AiProfileUtil.addProfile` loads them, and the setting `TABLE_CAREFUL_ATTACKER` (`AiProps`, `PlayerControllerAi`) replaces Forge's guess from the average mana value.
- `ReplacementEffect`, `SpellAbility`, `StaticAbility`, `Trigger`: hash codes that are the same in every process. Without this games do not repeat.
- `GameActionUtil`, `GameAction`: no recalculation of the whole board for every spell because of Inspiring Statuary.
- `ComboPlan`, `AiController`: predicts whether life is in danger only when a play depends on it.
- `EffectAi`: the opponents of Jace, Multiverse Architect pay {2} at the beginning of combat only when they are going to attack a Jace. Forge always paid.
- `AmassAi`: no amass for X=0, and X is as large as can be paid.
- `AiController`: the deck can say what to discard, which land to play, and whether to do something optional, and a card how many to discard when it may be any number.
- `AiController`, `PlayerControllerAi`: a card can say which color it gets, and whether it picks odd or even. Forge took the most common color of the deck, also when we could already make it, and odd or even at random.
- `AiAttackController`: the deck can send an attacker that Forge would keep as a blocker, and choose which opponent is attacked first.
- `AiAttackController`: planeswalkers that nothing can attack are passed over. Forge chose one, such as Jace, Multiverse Architect without {2} paid, and then attacked nobody at all.
- The AI gets 60 seconds per decision instead of 5 (set in `TableWorker`). At 5 it sometimes did nothing on a big board.
- `AiController`: a land isn't kept for after combat when the commander is waiting for it, also after it has died.
- `RingTemptsYouAi`: the Ring-bearer is the creature that is most likely to attack and hits hardest. Forge took the first one.
- `TapAllAi`: a trigger that taps creatures is used when it hits more of theirs than of ours. Forge had this the wrong way round.
- `AiController`: in a deck with a card like Living Death Forge cycled whatever it could, also in its own upkeep. The card and table behavior now go first.
- `ComputerUtilMana`: filter lands are also used when the other sources have enough mana but not the right colors. They are paid for with mana the rest of the cost has no use for, and not with what another filter land needs.
