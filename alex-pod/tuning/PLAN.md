# Plan: a new way of tuning decks

The skills say how it works now. Where this text differs, such as in the number of rounds, step 8 at the end came later.

Agreed with Alex on 30 December 2026. The goal is **sensible play**; win rates are not measured or used as proof.

## A tuning

1. Alex settles the topics with the agent beforehand. The agent builds the rules with their tests.
2. Rounds 1 and 2 find and fix. Round 3 only looks. It stops earlier when a round has no `big` mistakes.
3. A round is 10 new games (seeds no round has used) with this deck in them, at most 5 minutes each, read while they are being played. Building waits until the round has ended. A game that hits the limit is flagged in the findings.
4. All fixes go in one batch: confirm every mistake on its position with the old code, fix, build once, check all positions including those of earlier rounds, commit.
5. What is still wrong after round 3 is reported as known and not fixed.

Decks are tuned one after another. The final report goes in the tuning folder.

## Positions

- `positions=yes` in `sim.sh` saves the start of every turn, for all four players, in Forge's own text format (`GameState`). Finding runs always use it. Conditions: identical logs with and without it, and less than 1% extra time. Otherwise only the turns of the deck being tuned.
- Commander tax and commander damage are missing in Forge's format. Our own class adds them in extra lines; Forge's code stays as it is.
- The old code must first repeat the mistake on the position, then the new code must play it sensibly. If the mistake does not come back, replay the full game.
- Positions that prove a fix go into git as tests; the rest are thrown away.

## Findings

`alex-pod/tuning/<deck>-<date>/findings.json`, in git. The agent writes the judgment, all findings of a round in one go. A script adds id, seed, decks, the code of the round, time limits and times, keeps the position, and checks that every field has a known value.

- `group`: `big` (surely wrong, and it mattered: fixed), `debatable` (never fixed during a run, waits for Alex, with `options` and `recommendation`), `small` (listed; fixed only when easy or when it keeps coming back)
- `topic`: the skill's topics (`commander`, `attacking`, `wipes`, `removal`, `graveyard`, ...), `blocking`, `mana`
- `cause`: `missing-rule`, `wrong-rule`, `rule-ignored`, `forge-bug`, `time-limit`
- `layer`: `forge`, `table`, `card`, `deck`
- `status`: `open`, `fixed`, `not-fixed`, `waiting-for-alex`, `decided`
- also: `game`, `turn`, `happened`, `better`, whether it was reproduced, and the fix

`sim.sh`, `build.sh` and `test.sh` write down start, end and result by themselves.

## What the agent may change by itself

Deck, card and table behavior, and hooks: a few lines in Forge's code that only ask our behavior, and without an answer change nothing. Changed Forge logic waits for Alex. A change to table or card behavior names the other decks it affects.

## Tests

- **Rule tests**: many and fast, an invented board, for our own rules with a clear condition.
- **Position tests**: for `big` mistakes a rule test can't cover, such as attacking, blocking and wiping. One per cause. Each checks one thing that happens or doesn't happen in that turn. When one fails, read the turn: if the new play is sensible too, change the expectation and note why.
- When a rule test fails for a reason you can't name, print the values it depends on before changing it. If the board is the problem, make it a position test.
- A fixed seed in all of them (`PodAITest`). A position test that hits a time limit says so.
- Only `<Deck>Behavior` changed: that deck's tests. Anything else: all tests. Also all tests at the end of a tuning. The script decides from the changed files.
- The duration is recorded and reported when it goes up. Tests are never removed for speed without Alex.

## Speed

Only in our own scripts and classes, not in Forge's code. Each improvement is measured, and one that gains little is left out. `build.sh quick` compiles only the AI and our own classes; the full build stays for the last check before a commit.

Later, if starting still takes a noticeable share: a Forge on standby that has loaded the cards but not our classes, does one job with the newest build, and stops. It is thrown away when anything but deck, card or table behavior changed.

## Order of building

1. [x] Find the cause of the two versions of game 1. It was the 60-second limit, hit twice without a trace: the Toxic Deluge rule tried every life payment, up to 20,027. How far it got changed the number of random draws. Fixed since 5ac3754157; other decisions can still hit the limit (`ozai-base`, `jace-r3`). 
2. [x] Flag slow decisions, start without the data for random decks, a fixed seed in all our tests. Alex: seeds work well enough and positions check the fixes, so the limit of 60 seconds stays, as long as a slow decision is visible (`slow-decisions.tsv`).
3. [x] Save and load positions (`positions=yes`, `sim.sh turn`). Saving takes 0.3-0.4% of the time and changes no log; 491 of 531 loaded turns had the same plays as the game.
4. [x] Scripts: only games with one deck (`with=`), automatic times (`.tools/times.tsv`), choosing tests (`test.sh changed`), speed: `build.sh quick` takes 21 s instead of 58 s, and tests run in 3 processes, as fast as 6.
5. [x] The findings file and its script (`findings.mjs`; the values it accepts are at its top). It keeps the position of every repeated mistake, and `sim.sh turn from=<folder>` plays them all.
6. [x] Rewrite the tune-deck skill. Position tests are written with `PodPositions`.
7. [x] Trial on Ozai, without showing the agent the list of what is still wrong in his class comment. It took 82 minutes (118 the night before) and found 10, 7 and 7 big mistakes in the three rounds. Checking the fixes took half the time, so: several turns and games in one command, `test.sh failed`, `view.mjs`, and one full build per commit. That should save about 20 minutes; measure it on the next deck.
8. [x] Let a tuning continue from what was found before. Agreed with Alex on 30 December 2026; it replaces the three rounds and the folder per tuning above.
   - One lasting list per deck, `tuning/<deck>/findings.json`, that every look adds to. A mistake that is known already is counted; one that was closed opens again. The position of every finding is kept in git.
   - A **look** plays and reads games in batches of 10 and changes no code: the `run-sims` skill. On its own it reads everyone at the table; for a tuning only the tuned deck.
   - A **round** of tune-deck is a fix of all that is open, and then a look of 10 games. One round unless Alex asks for more. A deck of which no game was read starts with a look.
   - Plays that wait for Alex are asked at the start of the next tuning, with a warning about how much is open.
9. [x] Tune a whole pool, `POOL.md` of the tune-deck skill. Agreed with Alex on 30 December 2026: all decisions up front, then the shared mistakes (table, card, Forge) in one batch, then deck by deck with a commit each, then one look at the pool. It starts with such a look when a deck was never read or nothing is open.
10. [x] Record what a showcase needs, agreed with Alex on 31 December 2026: highlights and a story per game (`highlights.mjs`, with the run in `results/`), only for simulations of Alex and the last look of a tuning; situation, choice and result, with gains and risks of each option, for plays that wait for Alex; one name for a mistake that several decks make (`shared`). The showcase itself does not use them yet.
11. [ ] Try it all: a round on Ozai (12 open and 4 waiting), and a simulation of a pool. Measure how long they take.
