# Pod simulator

Plays AI-versus-AI Commander games between the decks of one pool and reports win rates. Forge as of 29 December 2026 (f5f880922e, between 2.0.16 and 2.0.17), except for the changes listed below.

    ./build.sh                                  # after every code change
    ./build.sh quick                            # faster, when only the AI or the simulator changed; not before a commit
    ./test.sh                                   # our own tests
    ./test.sh changed                           # only those that the changes since the last commit call for
    ./test.sh failed                            # only the classes that failed last time
    ./sim.sh run name=baseline pool=precons games=360    # the same name continues a stopped run
    ./sim.sh report name=baseline
    ./sim.sh run name=ozai pool=custom with=ozai games=10    # only games with this deck in them
    ./sim.sh log name=look pool=precons game=12          # one game again, with its full log
    ./sim.sh log name=look2 like=look game=12,14         # several at once, with the settings of another run
    ./sim.sh turn name=look turns=12:23,14:31    # these turns (game:turn) of a run with positions=yes again, from their start
    node view.mjs look 12 ozai                  # a game as one deck saw it: hands, boards and what happened; more at the top of the file
    node findings.mjs                           # the lasting findings of each deck: usage at the top of the file
    ./repeat.sh "2 5" pool=precons              # do games still repeat exactly?
    ./play.sh deck=elementals pool=precons      # play against the AI yourself, in Forge's window
    ./play.sh watch pool=precons                # or watch four AI players

## Deck pools

Decks only play against decks of the same pool, so every run names one with `pool=`. A pool is a file in `pools/` that lists its decks, one per line:

- `precons`: precons as they come out of the box.
- `custom`: our own decks.
- `upgraded`: upgraded precons, and other decks of about that strength.

All decks are in `decks/`, each under a name of its own, and a deck can be in several pools. Its style and deck behavior go with it. `decks=` plays only some decks of the pool, at least four. Table and card behavior are the same for every pool.

## Playing and watching

`play.sh` opens Forge's own window for one game against the AI of the simulator, with everything on: deck, card and table behavior and styles. `deck=` is the deck you play, against three random others of the pool. With `watch` it is an AI player's deck, and may be left out.

- When you win the coin toss, click the portrait of whoever should start.
- You can redraw 7 cards for free as often as you like. Forge then asks you to return 0 cards; press OK.
- The menu Dev Mode and its panel have View All Cards, to see every hand while you play: click the number of cards in a hand. When you watch, all hands are open.
- Each game has a folder in `results/played/`, with its settings and its log up to the moment you leave. Your own name in it ends in "(you)". "Start new match" plays the same decks again and adds a second log.
- Monte Carlo is off and the AI gets 60 seconds per decision, as in the simulator; `play.sh` sets this again every time. Other settings you change in the window are kept, and don't affect the simulator, which always uses Forge's defaults.
- These games don't repeat: they have no seed, and the AI works out attacks on several threads.
- The game runs from its own copy of the last finished build, in `.tools/play-builds/`, so you can build, test and simulate while the window is open. A new build counts from the next `play.sh`. That waits while a full build is running, and plays the copy of an earlier build when the last one failed. Forge's settings and card data are not copied.
- Don't use Forge's own lobby to test a deck: the AI there has none of our behavior, and War Room doesn't work.

The player setup is in `TableSetup`, shared by the simulator and `TablePlay`.

## Who decides

Each layer only speaks up where it has something to say, and the first one that does wins:

1. **Deck behavior**: what this deck wants.
2. **Card behavior**: how anyone plays this card well.
3. **Table behavior**: how we play in general.
4. **Forge**, with the deck's style.

The `/import-deck` skill brings in decks and writes the strategy of each, `tuning/<deck>/strategy.md`: half a page on how it wants to play, for Alex to tweak. The `/run-sims` skill plays games and adds every odd play to the findings of its deck, in `tuning/<deck>/`. The `/tune-deck` skill teaches a deck to play: it fixes what is open there, and then looks again. It also takes a whole pool: `/tune-deck custom`.

## Table behavior

Off unless asked for with `table=`: `all`, or some of these, separated by commas. It holds for every player.

| Name | What it does |
|---|---|
| `mulligan` | Redraw 7 for free until there are 3 lands, then keep the hand |
| `safe-knockouts` | Knock out with as few attackers as it takes, and not if one of the players left could then kill you, unless you would die anyway. The other attackers may go to the next biggest threat, except those needed as blockers. Whoever we can knock out so is attacked, also when someone else is a bigger threat |
| `commander-safety` | A commander attacks only if it survives blocks by up to three creatures, or if the attack knocks a player out |
| `board-wipes` | Wipe when the opponents together lose at least three creatures with 6 power together, and twice the value you do, or to stay alive. What its controller can make indestructible for free, such as with Selfless Spirit, does not count as lost. A wipe goes before other spells, so that it doesn't take what was just cast. A wipe that exiles counts too, and one that does something else first, such as Shatter the Sky. Promise of Loyalty too, where everyone keeps one creature. When our attack can knock someone out first, the wipe waits until after combat. Wipes that bring creatures back are left to the deck |
| `save-removal` | Keep single-target removal for what matters: what would kill you or your commander, the last blocker before a knockout, a commander, or one of the strongest permanents. With a full hand anything goes |
| `mana-rocks` | Mana rocks go before other spells in the first main phase |
| `keep-defence` | A creature stays home if the hardest attack by one opponent would otherwise cost more than a third of our life, and it makes that less. Not when it has vigilance or knocks a player out. This also holds for attacks on planeswalkers |
| `own-upkeep` | Spend no mana in our own upkeep and draw step: see the new card first. Counterspells and saving something of ours are fine |
| `expiring-first` | What we may play from exile only until the end of this turn goes before what stays in our hand, lands too |
| `find-lands` | With at most five lands in play and none in hand, spells that draw or look for cards go before other spells, and among the cards we look at we take a land |
| `save-library` | No spell or ability that takes cards from our library when fewer than ten would be left |
| `skip-unbeatable` | A player who can't lose the game, such as with Darksteel Angel, is only attacked when there is nobody else |
| `attack-tax` | When attacking costs mana whoever we attack, such as with Windborn Muse, spells that do nothing for this combat wait until after it, as long as they would take the mana for the attack that Forge would make now. A player whom we can't pay to attack is passed over when there is someone else |
| `airbent-commander` | A commander stays in exile while an effect such as airbend lets us cast it from there for less than from the command zone |
| `tapped-lands` | When no land would let us cast anything more this turn, and nothing we have in play has an ability to spend its mana on, play one that enters tapped, if it makes the colors we lack at least as well as the others |
| `forced-attackers` | When the attack we want is not allowed because a creature that has to attack is missing from it, such as a goaded one, that creature joins it. Forge then drops the whole attack and sends only what has to |

`logs=yes` keeps the log of every game.

## Card behavior

Off unless asked for with `cards=all`. The rules, one entry per card, are at the top of `CardBehavior`.

## Deck styles

Off unless asked for with `styles=`: `all`, or some decks, such as `styles=cloud,sauron:midrange` (Cloud in its own style, Sauron as midrange, the others plain Forge).

- `styles/decks.txt` has each deck's own style.
- `styles/*.ai` are the styles: aggro, midrange, control, ramp and politics. Each lists only the Forge AI settings that differ from the default; edit them freely.

## Deck behavior

Off unless asked for with `decks-behavior=`: `all`, or some decks. So far: `black-panther`, `cloud`, `dina`, `elementals`, `jace`, `nelly-borca`, `ozai`, `sauron`, `sauron-dark-lord`, `terra`, `teval` and `thanos`. `nelly-upgraded` plays by the rules of `nelly-borca`, and `terra-upgraded` by those of `terra`.

How a deck plays is written in numbered rules at the top of its class (`forge-ai/.../*Behavior.java`), and its tests (`*BehaviorTest`) go by those numbers. If it crashes Forge decides instead, and the report says how often that happened.

## Showcases

The `/showcase-sims` skill makes a web page about a run, for friends. Each one has a folder in `showcases/`, which git ignores.

## New decks

    ./import.sh https://archidekt.com/decks/123/name my-deck    # more links and names may follow
    node cards.mjs my-deck                                      # the text of all its cards, as Forge has them
    node cards.mjs compare my-deck                              # which decks look like it?

The `/import-deck` skill does all of it: a fixed copy in `decks/`, the strategy, a pool in `pools/` and a style in `styles/decks.txt`.

## Notes

- A full cycle is every group of 4 decks in every seating (24) once: 360 games for a pool of 6 decks (15 groups), 120 for 5 decks (5 groups).
- The same seed gives the same game, so two runs can be compared game by game. Check with `repeat.sh` after changing code.
- Unfinished and crashed games count for nobody and are shown apart.
- A decision of more than 10 seconds is noted in the run's `slow-decisions.tsv` and in the report, with the rule that was being worked out. At 60 seconds Forge cuts it off, and from there on that game does not repeat.
- `positions=yes` saves the start of every turn in `positions/` of the run, and `sim.sh turn` plays it with the code of now. It is Forge's own text format plus our lines with `#`, such as commander tax. The AI's memory is not in it, nor is what a card copies or an effect that lasts; the command names what it knows to be missing. Of 531 loaded turns (five custom decks) 92% had the same plays as the game. So see the old code repeat a mistake before trusting a fix.
- `build.sh`, `test.sh` and `sim.sh` write down when they started, how long they took and how it went, in `.tools/times.tsv`.

## Changes to Forge's own code

Every change to a file of Forge is in one of these two lists, with its reason.

### Only for us

Hooks that ask our own behavior, and what the simulator needs.

- Table behavior: `TableBehavior`, `TableAttackBehavior` and `TableSpellBehavior` are ours, set per player on `LobbyPlayerAi`, with hooks in `PlayerControllerAi`, `AiAttackController`, `AiController`, `DestroyAllAi`, `DamageAllAi` and `PumpAllAi`.
- Free mulligans: `GameRules.hasFreeMulligans`, used by `LondonMulligan`; on when the table behavior `mulligan` is.
- Card behavior: `CardBehavior` is ours; it shares the hooks of the deck behavior, and has one in `ComputerUtilMana` for mana that cannot pay a cost, in `AiAttackController` for a knockout that costs more than it seems, and in `PlayerControllerAi` for naming a type.
- Deck behavior: `DeckBehavior` and its hooks in `AiController`, `AiAttackController`, `PlayerControllerAi`, `AiCostDecision` and `LobbyPlayerAi`.
- `PlayerControllerAi`: deck and card behavior can decline a trigger that says "you may pay". Forge always pays. This also holds for paying life and for paying {X}, where a card can also say how much.
- `AiCostDecision`, `PlayerControllerAi`: deck and card behavior can say what is sacrificed as a cost, and card behavior how many permanents when it may be any number.
- `AiController`: Forge never plays the cards that it marks as too hard for the AI (`AI:RemoveDeck:All`), such as Toxic Deluge and Faithless Looting. Now it does when deck or card behavior says so.
- Styles: `AiProfileUtil.addProfile` loads them, and the setting `TABLE_CAREFUL_ATTACKER` (`AiProps`, `PlayerControllerAi`) replaces Forge's guess from the average mana value.
- `AiController`: the deck can say what to discard, which land to play, and whether to do something optional, and a card how many to discard when it may be any number.
- `AiController`, `PlayerControllerAi`: a card can say which color it gets, and whether it picks odd or even. Forge took the most common color of the deck, also when we could already make it, and odd or even at random.
- `AiAttackController`: the deck can send an attacker that Forge would keep as a blocker, choose which opponent is attacked first, and say where a creature that has to attack would rather not go.
- `AiController`, `PlayerControllerAi`: card behavior can say which land to play, play a land that returns another land when we have no basic land, move equipment to another creature than Forge chose, and decline a trigger that is paid by drawing cards (Katara, Waterbending Master).
- The AI gets 60 seconds per decision instead of 5 (set in `TableSetup`). At 5 it sometimes did nothing on a big board.
- `AiController`: a card can say that it is a land to play after all spells, such as Rakdos Carnarium, and the table behavior which lands go first because they can't be played later.
- `ComputerUtilCombat`, `AiAttackController`: Archfiend of Despair doubles what a player loses in a turn. Card behavior says so where Forge predicts what an attack costs or whether it knocks out.
- `AiController`: in a deck with a card like Living Death Forge cycled whatever it could, also in its own upkeep. The card and table behavior now go first.

### Could go to Forge

Useful to everyone who plays Forge, and always on here. The `/contribute` skill offers them, one at a time. The status is `not offered`, `offered` with the link, `merged` or `declined` with the reason. A merged change leaves the list once we have updated to a Forge that has it.

| Where | What | Status |
|---|---|---|
| `TapAllAi` | A trigger that taps creatures is used when it hits more of theirs than of ours. Forge had this the wrong way round. | [offered](https://github.com/Card-Forge/forge/pull/13570) |
| `AmassAi` | No amass for X=0, and X is as large as can be paid. | not offered |
| `AiAttackController` | Planeswalkers that nothing can attack are passed over. Forge chose one, such as Jace, Multiverse Architect without {2} paid, and then attacked nobody at all. | not offered |
| `ControlWinLose` | The buttons on the end screen also work for a game that was only watched. They did nothing. | not offered |
| `AiController` | A land isn't kept for after combat when the commander is waiting for it, also after it has died. | not offered |
| `RingTemptsYouAi`, `SpellApiToAi` | The Ring-bearer is the creature that is most likely to attack and hits hardest. Forge took the first one. | not offered |
| `EffectAi` | The opponents of Jace, Multiverse Architect pay {2} at the beginning of combat only when they are going to attack a Jace. Forge always paid. | not offered |
| `ComputerUtilMana`, `ComputerUtilManaFilterTest` | Filter lands are also used when the other sources have enough mana but not the right colors. They are paid for with mana the rest of the cost has no use for, and not with what another filter land needs. | not offered |
| `PumpAiBase` | With more than 12 creatures to choose from, only the best 8 different ones are considered for a pump. Each one costs a whole predicted attack, which took many minutes with dozens of tokens. | not offered |
| `GameActionUtil`, `GameAction` | No recalculation of the whole board for every spell because of Inspiring Statuary. | not offered |
| `ComboPlan`, `AiController` | Predicts whether life is in danger only when a play depends on it. | not offered |
| `ReplacementEffect`, `SpellAbility`, `StaticAbility`, `Trigger` | Hash codes that are the same in every process. Without this games do not repeat. | not offered |
