---
name: run-sims
description: Play games in the table simulator (alex-pod), read them, and add every odd play of the AI to the findings of its deck, without changing any code. Use when Alex wants to run or simulate games, or collect findings (overnight, for a pool or a deck), and for the looks of tune-deck.
---

A **look** plays games, reads them and adds the odd plays to the lasting findings of each deck, `alex-pod/tuning/<deck>/`. It records what the AI does now; the code and the build stay as they are. Fixing is `/tune-deck`.

Work from `alex-pod`. `README.md` there explains the simulator; the top of `findings.mjs` has its commands and the fields and values of a play.

**Forge is the only source for Magic** cards, rules and rulings. A card's text is the `Oracle:` line of its script in `forge-gui/res/cardsfolder/<first letter>/` (find it by its `Name:` line); the lines above it are what Forge does with the card. For a rules question or ruling, read those lines and the engine code in `forge-game`: the simulator plays by them.

## 1. Settle what to play

| | Asked for by Alex | By tune-deck, for a deck | By tune-deck, for a pool |
|---|---|---|---|
| Games | the number Alex named, otherwise 10 | 10 | 10 |
| Decks | the whole pool, or only games with a deck Alex named (`with=`) | only games with the tuned deck (`with=`) | the whole pool |
| **Who is read** | `everyone` at the table | the tuned deck; an obvious mistake by another player is added too, with `player` | `everyone` |

Ask only for a pool that neither the message nor the deck gives away.

Before a run that was stopped: `node findings.mjs unread <run> <who>` names the games still to read. Go on from there with the same run.

## 2. Know the decks you read

For each: the rules in its class comment (`forge-ai/.../<Deck>Behavior.java`), the decklist, the text of its key cards, and `node findings.mjs list <deck> all`. Done when you can say how a good player wins with it, and which mistakes are known already.

## 3. Play and read, a batch of 10 at a time

A look is one run, that grows by a batch each time:

    ./sim.sh run name=<name>-<month><day> pool=<pool> [with=<deck>] games=10 seed=<new> workers=6 game-seconds=300 table=all cards=all styles=all decks-behavior=all logs=yes positions=yes

- `seed` is new: this run and all games it will grow to use seeds that no run in `results/*/settings.txt` has used (a run with `seed=1001` and 100 games uses 1001 to 1100).
- The next batch is the same command with `games=20`, then `games=30`, up to the number asked for.
- The games use the classes of the last build, so nothing may be built while a batch is played. When the run refuses to go on because the code changed, continue under a new name with new seeds for the games that are left.

For each batch:

1. **Play** it in the background and read each game as it finishes.
2. **Read** every turn of whoever is read: `node view.mjs <run> <game> <deck>` shows the hands and the board at the start of each of their turns, and then what happened. It leaves out what only concerns the others; the whole log is `game-N.log` in the run. A stopped game has its log up to where it stopped: read it too.
3. **Judge** each odd play, as below.
4. **Add** all plays of the batch in one go: `node findings.mjs add <run> 0-9 <who> <file>`. Do this also when there are none, because it records which games were read. Write the file in the scratchpad.
5. **Highlights**, when they are wanted (below).

A batch is done when its ten games are read, `add` has accepted them, and the highlights are in when they are wanted. Only then start the next. What was added is safe, so a look can stop or lose its context between batches: `unread` and `list` tell where it was.

A later batch gets the same reading as the first: the number of games asked for is the number read in full.

### Judge

Find out whether the play was a mistake or the right call. Look at what forced it (goaded creatures must attack), what mana and cards were there, and what else was on the board. Then:

- `big`: surely wrong, and it mattered.
- `debatable`: a good player could defend it, or changing it means changing Forge's own logic or what Alex agreed to. Give the options and your recommendation.
- `small`: wrong, but it hardly mattered.

A decision that hit the time limit is a mistake with cause `time-limit`: `slow-decisions.tsv` in the run names the rule.

**One cause is one finding**, however often it shows:

- Known already, also when it is closed: `again` with its id. The count tells Alex and the next tuning what happens most, and a closed one opens again.
- Several times in this batch: one play, with the other places in `also`.
- Only the same cause counts. The same card played badly for another reason is a new finding.
- Several decks make the same mistake: one finding in the list of each, with the same name in `shared`. `node findings.mjs shared` shows the names that exist. When the other deck's finding has no name yet, give it one with `set`. It is then no longer of layer `deck`.

**A play for Alex to decide** is read by Alex and by friends who play these decks and did not see the game. Each field stands on its own:

- `situation`: what the board, life and mana were, as far as they matter for the choice, and what an uncommon card does.
- `choice`: what the AI did, and the card it left.
- `result`: what came of it.
- `options`: the first is how it goes now. Each says what it `gains` and what it `risks`, also the one you recommend.
- `recommendation`: the option you would take, and why. It takes the place of `better`.

When the choice was made in an earlier turn than where it hurt, the finding is about the turn of the choice.

### Highlights

What was worth seeing, for a showcase: a story of two or three sentences for each game (how it went, what decided it) and its best moments, at most three. `highlights.mjs` keeps them with the run; its top has the fields and kinds.

| Look | Wanted |
|---|---|
| Asked for by Alex | yes, for each batch |
| By tune-deck, the last look of a tuning | yes |
| By tune-deck, any other look | no: what it saw is fixed right after |

Read for one deck, only that deck gets highlights, and there are no stories.

Write them right after the batch, from the games you just read: `node highlights.mjs add <run> 0-9 <who> <file>`. Check numbers and card names in the view of that turn. Name cards in a hand where they explain the play. Judge a player by what that player could know: its own hand, not the hands of others or the libraries.

## 4. Finish

For tune-deck: go back to its step. Otherwise:

1. `node findings.mjs check everyone`, then `report everyone`.
2. Commit `alex-pod/tuning` on `alex-pod`, only your own files. Alex decides when anything is pushed.
3. Tell Alex how many games were played and read, and per deck: what is new, what came back after a fix, what happens most, and how many plays wait for a decision. Name the two or three best highlights. Name stopped and crashed games. A deck with much open is worth a `/tune-deck`.
