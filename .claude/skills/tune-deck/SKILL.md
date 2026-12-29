---
name: tune-deck
description: Teach Forge's AI to play one deck of the table simulator (alex-pod) sensibly. Use when Alex wants to tune or finetune a deck, write or change its strat, or fix a play seen in its game logs.
---

The goal is **sensible play**: the deck plays the way a good player of that deck would. Win rate is not the measure, because a deck can genuinely be terrible.

`alex-pod/README.md` holds the commands, the table rules, how strats work and where the hooks are. Read it first.

## 1. Know the deck

Read the current code and `git log` (another session may have changed rules), the decklist, the text of its cards, and its logged games in `alex-pod/results/`. Done when you can list what Forge does wrong with this deck, each with a game and turn.

## 2. Settle the topics with Alex

One topic at a time, each with a recommendation: goal, casting the commander, engine or equipment, attacking, turn order, protection, wipes, removal, big cards, graveyard, loose cards. Skip what the deck doesn't have.

For every topic ask first: **does this hold for every deck?** Then it is a table rule, or a fix in Forge itself. The deck's page gets only what is special about the deck.

Done when Alex has agreed to every topic and `alex-pod/strats/<deck>.md` holds the numbered rules.

## 3. Build the whole batch

Everything that was agreed, in one go: table rules, strat, and a test per rule that sets up a board and checks the decision. A table rule also gets a test that a strat can overrule it. A new test must first show up in the test count.

After a change that should not alter play, such as a rename, replay two old games with the same seed and compare the logs line by line.

Done when all tests pass and every rule on the page has a test, or is reported to Alex as not built.

## 4. Play rounds

A **round** is 10 games with all rules, styles and strats on and `logs=yes`. Read all ten logs, turn by turn for this deck.

For each odd play, find out whether it was a mistake or the right call before changing anything. Look at what forced it (goaded creatures must attack), what mana and cards were there, and what else was on the board. To find a cause, replay that one game with one switch off or with temporary logging.

Fix all mistakes in one batch, then play the same seeds again. Expect 2 to 4 rounds; after the fourth, show Alex what is left. Alex asks for longer runs when they are wanted.

A change to the agreed way of playing goes to Alex as a question, not into a batch.

Done when a full round shows no mistakes. If the deck still loses, the tuning is finished anyway.

## 5. Report and record

Tell Alex what plays differently, what was not built, and where the deck itself falls short, with numbers next to the other decks (such as creatures in play by turn 4). Ten games are too few to compare win rates.

Bring the page, the README and the code in line, and commit on `alex-pod`. Alex decides when anything is pushed.
