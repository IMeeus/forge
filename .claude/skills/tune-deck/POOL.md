# Tuning a pool

The same tuning for every deck of `alex-pod/pools/<pool>.txt`: Alex decides everything up front, the looks are shared, and the fixes go deck by deck. The step numbers are those of `SKILL.md`; here is only what differs.

## 1. Where each deck stands

`node findings.mjs list <deck>` for every deck of the pool:

| State | What it gets |
|---|---|
| No behavior class | its topics with Alex, and its rules built, before any look |
| `none of its games were read` | the first look |
| Read, nothing open | nothing until the last look |
| Open or waiting | Alex's decisions, and then its fix |

## 2. Start with Alex

Give the table above, filled in, and one warning for the whole pool: how much is open per deck, and that this takes hours. Then go deck by deck: its waiting plays, and its topics when it has no behavior. Get to know a deck (step 1) before you put its plays to Alex. Once the last deck is settled you work without Alex.

`node findings.mjs start <deck>` for every deck. When it says that a tuning goes on, an earlier session stopped halfway: the commits and the lists tell what is done, so go on from there.

Build the rules of the topics (step 3), one commit per deck.

## 3. The first look, only when needed

When a deck of the pool was never read, or nothing is open in the whole pool: a look at the pool, as at the end of the round. It reads all decks, also those that have findings.

## 4. A round

**Shared mistakes first.** The open findings of all decks with layer `forge`, `table` or `card` are one batch, fixed and committed as in step 4. The same cause in the lists of two decks is one fix, and both findings get it: `node findings.mjs shared` shows those that were linked; look for others too. Then replay the kept positions of every deck: these changes reach all of them.

**Then each deck in turn**, the one with the most open `big` findings first. Read its class and list again (step 1), then do step 4 for what is still open there. Replaying comes first here too: a shared fix may have solved some of it. A mistake that turns out to be shared after all is fixed in the shared layer, with the positions of all decks replayed. Commit before you go to the next deck, so that a tuning that stops keeps every finished deck.

The logs of kept positions have only the id in their name, and two decks can both have an `r1-1`: view those of one deck before you replay those of the next.

**Then one look at the pool**: `run-sims` for 10 games of the pool, reading `everyone`.

Rounds left: again from the shared mistakes. Stop early when a look adds no `big` mistake to any deck. The last look also gets its highlights.

## 5. Report and record

Step 6, with `findings.mjs end <deck>` for every deck. Tell Alex first what changed for all decks, then per deck what step 6 asks for, and which decks were not reached.
