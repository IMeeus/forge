---
name: tune-deck
description: Teach Forge's AI to play a deck of the table simulator (alex-pod) sensibly, or all decks of a pool. Use when Alex wants to tune or finetune a deck or a pool, write or change deck, card or table behavior, or fix a play seen in its game logs.
---

The goal is **sensible play**: the deck plays the way a good player of that deck would. Win rates are not measured and prove nothing, because a deck can genuinely be terrible.

What is sensible for a deck is in its **strategy**, `alex-pod/tuning/<deck>/strategy.md`: half a page that `/import-deck` wrote and Alex tweaks. It outranks the rules in the code. It belongs to Alex: where the games contradict it, say so in the report.

`alex-pod/README.md` holds the commands, the table behavior, who decides first and where the hooks are. Read it first. Run its commands from `alex-pod`.

**Forge is the only source for Magic** cards, rules and rulings. A card's text is the `Oracle:` line of its script in `forge-gui/res/cardsfolder/<first letter>/` (`node cards.mjs <deck>` prints those of a whole deck); the lines above it are what Forge does with the card. For a rules question or ruling, read those lines and the engine code in `forge-game`: the simulator plays by them.

The findings of a deck are one lasting list, `tuning/<deck>/`; `findings.mjs` keeps it, and its top has the commands and values. A tuning is one or more **rounds**. A round is a **fix** of what is open in the list, and then a **look**: 10 new games that are only read, by the `run-sims` skill. So each round starts from what the look before it found, whether that was a tuning or a simulation.

**When Alex names a pool** (a file in `alex-pod/pools/`) instead of a deck, read [`POOL.md`](POOL.md) after this file: it says how these steps go for all its decks.

To fix a single play that Alex points out, use only the parts of steps 3 to 5 that it needs.

## 1. Know the deck

Read the strategy (a deck without one gets it first, by steps 3 and 4 of `/import-deck`), the current code and `git log` (another session may have changed rules), the decklist, the text of its cards, and `node findings.mjs list <deck> all`. Done when you can say how a good player wins with this deck, and what Forge gets in the way of.

## 2. Start with Alex

Only plays from games need Alex. When the list has findings that are open or wait for Alex, give a warning first: all of it is fixed in one go, so say how many are open and that many make a long session. Then put every play that waits to Alex, one at a time: what happened, the options, your recommendation. Record each answer with `set`: `decision=` with `status=open` when the play changes, or `status=decided` when it stays. What Alex leaves for later keeps waiting and holds nothing up.

When Alex wants the deck to play differently, change the strategy to say so.

Alex may ask for more than one round ("3 rounds"), or for a part of the list ("only the attacking mistakes"): the rest then stays open.

From here on you work without Alex, up to the report. `node findings.mjs start <deck>` begins the tuning. Then:

- no game of this deck was read yet, or nothing is open: a look (step 5), and then the first round. A new deck plays that look as Forge does, with the table and card behavior;
- otherwise: the first round, from step 4.

### Rules

A rule comes from a mistake that was seen in a game, or from a decision of Alex. It says what the deck is after, fits the strategy, and is **as broad as what was seen**: the condition that made the play wrong, and nothing more. Forge decides the rest. A play whose answer depends on the game becomes a finding for Alex, with its board.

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
- Table and card behavior also change the other decks, in every pool: name those decks in the report.
- The first deck rule of a deck makes its class, its line in `BEHAVIORS` of `DeckBehavior`, its tests, and its name in the README. Decks can share a class. A rule that fits only one of them goes into a class of its own that extends the shared one.
- Before adding a rule, look for it in the other decks' classes. The second deck that needs a deck rule moves it up a layer.

**What you decide alone:** deck, card and table behavior, and hooks: a few lines in Forge's code that only ask our behavior and change nothing without an answer. Changed logic in Forge's own code waits for Alex, as does a change to what Alex decided before: both become a finding with `status=waiting-for-alex`, with the fields that `run-sims` gives for a play for Alex to decide (`set` takes them from a JSON file). Making a rule that Alex agreed to more exact is yours when its text led to a plain mistake ("the wipe goes first" also when Ozai would win this turn). When a good player could defend the rule as it was, it is a change.

Alex or another session may be working in the same folder: commit only your own files, and leave other changes as they are.

## 3. Build a rule

How the rules of a fix (step 4) are built. Start with a full `./build.sh`: another session may have changed code since the last one.

All rules of the batch in one go: first the rules in the class comments, then the code, and a **rule test** for each: a board you set up, and the decision checked. Card and table behavior also get a test that the deck can overrule them. A new test must first show up in the test count.

`./build.sh quick`, then `./test.sh changed`. While tests fail, repeat only those: `./build.sh quick`, `./test.sh failed`. Once they pass, `./test.sh changed` again. When a rule test fails for a reason you can't name, print the values it depends on before you change anything.

After a change that should not alter play, such as a rename, replay two old games with the same seed and compare the logs line by line. Leave out `Match Duration`, which is the time it took.

Done when the tests pass and every rule in the comments has a test, or is noted for the report as not built.

## 4. Fix

Every finding that is `open` is fixed now, in one batch, whichever look found it. So is every rule that no longer fits the strategy (`git log` of `strategy.md` shows what changed since the last tuning). `not-fixed` ones were tried or judged not worth it before: take one along when you now see how.

Start with a full `./build.sh` if the code changed since the last one. Leave the build alone while games are being played: it replaces the classes they use.

1. **Before changing the build**, replay the kept positions with the code of now: `./sim.sh turn name=<run> from=tuning/<deck>/positions table=all`, with the last run of the list for its settings. Always give `table=all`: a run keeps the list of table rules of its day, so without it a new rule is off. `node view.mjs <run> kept:r3-1,r3-2 <deck>` shows the open ones. A finding that was seen again after a fix also has the position of that time, `r1-4-2`. For each open finding:
   - The mistake comes back: `reproduced=yes`.
   - The play is sensible now: `status=solved reproduced=no`, when you can name the change that solved it.
   - Neither, as when the position misses something: `reproduced=no`, and check its fix with a rule test.

   Some mistakes are in the lists of other decks too: those with the same `shared` name (`node findings.mjs shared`), and those that a fix in a shared layer will plainly solve. Replay the positions of their open findings now as well, and set `reproduced` for them.
2. Fix everything in one batch. Mistakes with the same cause get one fix. Each changed rule gets its comment and a rule test. What a rule test can't cover, such as attacking, blocking and wiping, gets a **position test** (`PodPositions`), one per cause. A `small` one that would take more than it is worth becomes `not-fixed`, with the reason in `fix`.
3. `./build.sh quick` and `./test.sh changed`, with `failed` in between as in step 3. Then play the kept positions again and read the turns of what you fixed, and of the earlier fixes that your change can touch: the new play must be sensible, not just different. When a position test fails, read the turn too; if the new play is as good, change what the test expects and note why. Whole games again, `./sim.sh log name=<new> like=<run> game=0,2,4 table=all`, rarely reach the same situation, so they only show that nothing else broke.
   A new table or card rule reaches other decks: replay the kept positions of those that have the shared mistake, and of one more deck with many positions, and read every turn that changed.
4. Set each finding to `fixed` with its fix, also those of other decks whose replay shows the sensible play. Their other findings stay for their own tuning. Only when nothing in the code changes any more: `./build.sh` once, `./test.sh changed`, and commit the batch on `alex-pod` with the tuning folder.

Done when nothing that was open at the start of the fix still is: each is `fixed`, `solved`, `not-fixed` with what you tried in `fix`, or waits for Alex. Only what Alex left out of this tuning is still open.

## 5. Look

Use the `run-sims` skill for 10 games, reading this deck. What it finds stays `open`: that is the input of the next round or the next tuning.

While you read, note for each fix of this tuning whether its situation came up, and how it was played (game and turn). A fix that did not come up is unproven in games: say so in the report.

Rounds left: back to step 4. Stop early when a look adds no `big` mistake. New plays that wait for Alex keep waiting; they don't stop the rounds.

## 6. Report and record

1. When code changed after the last full test: `./build.sh` and `./test.sh`, everything.
2. `node findings.mjs end <deck>`, then `report everyone`: a look may have added to other decks.
3. Bring the class comments, the README and the code in line, and commit on `alex-pod` with the tuning folder. Alex decides when anything is pushed.

Tell Alex what plays differently, which fixes the last look saw at work and which it did not, what the last look found and is open for the next tuning, what waits for a decision, what is known and not fixed, which rules were not built, where the games did not match the strategy, and where the deck itself falls short. Name the other decks that a table or card change affects, and a rise in test time if `test.sh` reported one.

When Alex decides on a waiting play right away, record it as in step 2.
