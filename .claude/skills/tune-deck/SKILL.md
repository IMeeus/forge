---
name: tune-deck
description: Teach Forge's AI to play one deck of the table simulator (alex-pod) sensibly. Use when Alex wants to tune or finetune a deck, write or change deck, card or table behavior, or fix a play seen in its game logs.
---

The goal is **sensible play**: the deck plays the way a good player of that deck would. Win rates are not measured and prove nothing, because a deck can genuinely be terrible.

`alex-pod/README.md` holds the commands, the table behavior, who decides first and where the hooks are. Read it first. Run its commands from `alex-pod`.

**Forge is the only source for Magic** cards, rules and rulings. A card's text is the `Oracle:` line of its script in `forge-gui/res/cardsfolder/<first letter>/` (find it by its `Name:` line); the lines above it are what Forge does with the card. For a rules question or ruling, read those lines and the engine code in `forge-game`: the simulator plays by them.

To fix a single play that Alex points out, use only the parts of steps 2, 3 and 5 that it needs.

## 1. Know the deck

Read the current code and `git log` (another session may have changed rules), the decklist, the text of its cards, and earlier tunings in `alex-pod/tuning/`. Done when you can say how a good player wins with this deck, and what Forge gets in the way of.

## 2. Settle the topics with Alex

One topic at a time, each with a recommendation: goal, casting the commander, engine or equipment, attacking, turn order, protection, wipes, removal, big cards, graveyard, loose cards. Skip what the deck doesn't have.

Give every rule its **layer**, by the first question that gets a yes:

| Question | Layer | Where |
|---|---|---|
| Is Forge plainly wrong, whoever plays it (a spell cast for X=0)? | `forge` | Forge's own class; always on, and in the README's list "Could go to Forge" as `not offered` |
| Would it still hold in a deck without this card? | `table` | `TableBehavior`: a switch, and a line in the README's table |
| Would it still hold if another deck played this card? | `card` | `CardBehavior`: the card's own entry |
| Does it follow from this deck's plan? | `deck` | `<Deck>Behavior`: a numbered rule in the comment at the top |

- A rule can split: "Reanimate waits for a strong creature" is the card's, "discard big creatures for Sauron" is the deck's.
- The comment in the class is the only place a rule is written out. Say in it which rules are not built.
- Everything in `forge-ai`. `forge-game` gets only what changes the game itself, such as free mulligans.
- Table and card behavior also change the other decks, in every pool: name those decks when you put the rule to Alex.
- Before adding a rule, look for it in the other decks' classes. The second deck that needs a deck rule moves it up a layer.

Done when Alex has agreed to every topic, and every rule has a layer. From here on you work without Alex, up to the report.

**What you decide alone:** deck, card and table behavior, and hooks: a few lines in Forge's code that only ask our behavior and change nothing without an answer. Changed logic in Forge's own code waits for Alex, as does a change to what was agreed here: both become a `debatable` finding. Making an agreed rule more exact is yours when its text led to a plain mistake ("the wipe goes first" also when Ozai would win this turn). When a good player could defend the rule as it was, it is a change.

Alex or another session may be working in the same folder: commit only your own files, and leave other changes as they are.

## 3. Build the whole batch

Start with a full `./build.sh`: another session may have changed code since the last one.

Everything that was agreed, in one go: first the rules in the class comments, then the code, and a **rule test** for each: a board you set up, and the decision checked. Card and table behavior also get a test that the deck can overrule them. A new test must first show up in the test count.

`./build.sh quick`, then `./test.sh changed`. While tests fail, repeat only those: `./build.sh quick`, `./test.sh failed`. Once they pass, `./test.sh changed` again. When a rule test fails for a reason you can't name, print the values it depends on before you change anything.

After a change that should not alter play, such as a rename, replay two old games with the same seed and compare the logs line by line.

Done when the tests pass and every rule in the comments has a test, or is noted for the report as not built.

## 4. Play rounds

`node findings.mjs new <deck>` makes the folder of this tuning. Its other commands, and the fields and values of a finding, are at the top of that file.

A **round** is 10 new games with this deck, on seeds that no run in `results/*/settings.txt` has used (a run with `seed=1001` uses 1001 to 1010):

    ./sim.sh run name=<deck>-<month><day>-r1 pool=<pool> with=<deck> games=10 seed=<new> workers=6 game-seconds=300 table=all cards=all styles=all decks-behavior=all logs=yes positions=yes

Rounds 1 and 2 **find and fix**. Round 3 **only looks**. After a round without a `big` mistake, go to step 5.

### Find

Run the round in the background and read each game as it finishes, every turn of this deck: `node view.mjs <run> <game> <deck>` shows the hands and the board at the start of each turn, and then what happened. It leaves out what only concerns the others; the whole log is `game-N.log` in the run. A stopped game has its log up to where it stopped: read it too.

For each odd play, find out whether it was a mistake or the right call. Look at what forced it (goaded creatures must attack), what mana and cards were there, and what else was on the board. Then judge it:

- `big`: surely wrong, and it mattered.
- `debatable`: a good player could defend it, or the fix is not yours to decide. Give the options and your recommendation, and leave the play as it is.
- `small`: wrong, but it hardly mattered. Fix it when that is easy, or when it came back (`again`).

A decision that hit the time limit is a mistake with cause `time-limit`: `slow-decisions.tsv` names the rule.

A cause that comes back within the round is one finding; name the other games in it. When the choice was made in an earlier turn than where it hurt, the finding is about the turn of the choice.

Add all plays of the round in one go, also when there are none, because that records the round. Done when all ten logs are read and `findings.mjs add` has accepted them.

### Fix

Leave the build alone while a round is being played: it replaces the classes the games are using. Writing the fixes can start earlier.

1. **Before building**, replay all `big` mistakes with the old code, in one command: `./sim.sh turn name=<run> turns=4:23,7:31` (game:turn). `node view.mjs <run> 4:23,7:31 <deck> new` shows them. If a mistake comes back, `findings.mjs set ... reproduced=yes` keeps its position. If not, set `reproduced=no` and check its fix with a rule test. Whole games again, `./sim.sh log name=<new> like=<run> game=0,2,4`, rarely reach the same situation, so they only show that nothing else broke.
2. Fix everything in one batch. Mistakes with the same cause get one fix. Each changed rule gets its comment and a rule test. What a rule test can't cover, such as attacking, blocking and wiping, gets a **position test** (`PodPositions`), one per cause.
3. `./build.sh quick` and `./test.sh changed`, with `failed` in between as in step 3. Then `./sim.sh turn name=<run> from=<folder>/positions` for the positions of all rounds, and `node view.mjs <run> kept <deck>`. Read those turns: the new play must be sensible, not just different. When a position test fails, read the turn too; if the new play is as good, change what the test expects and note why.
4. Set each finding to `fixed` with its fix. Only when nothing in the code changes any more: `./build.sh` once, `./test.sh changed`, and commit the batch on `alex-pod`.

Done when no `big` finding of this round is `open`: each is `fixed`, or `not-fixed` with what you tried in `fix`.

## 5. Report and record

1. Set what is still open to `not-fixed`. After round 3 that includes everything it found, apart from what waits for Alex.
2. `./build.sh` and `./test.sh`: everything, once more.
3. `node findings.mjs check <folder> end`, then `report <folder>`.
4. Bring the class comments, the README and the code in line, and commit on `alex-pod` with the tuning folder. Alex decides when anything is pushed.

Tell Alex what plays differently, what waits for a decision, what is known and not fixed, which rules were not built, and where the deck itself falls short. Name the other decks that a table or card change affects, and a rise in test time if `test.sh` reported one.

When Alex decides on a debatable play, record it with `set ... decision=`, as `decided` when the play stays and as `fixed` once it is changed.
