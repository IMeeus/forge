---
name: import-deck
description: Import a deck or a whole pool from Archidekt links into the table simulator (alex-pod), and write each deck's strategy from its cards. Use when Alex wants to import, add or update decks or a pool, or to change or rewrite the strategy of a deck.
---

An import brings in the decks and writes a **strategy** for each: half a page on how the deck wants to play. Alex reads it afterwards and tweaks it; `/run-sims` judges games by it and `/tune-deck` writes rules that fit it. Rules, simulations and tuning are not part of an import.

**Decide the strategy yourself**, from the cards. A wrong guess is fine: Alex corrects it in a sentence. So the import runs from start to end, and what you were unsure about is written down in the strategy.

Work from `alex-pod`. **Forge is the only source for Magic**: `node cards.mjs <deck>` prints the text of every card as Forge has it.

## 1. Import

    ./import.sh <link> <name> [<link> <name> ...]

All links in one command. It needs a build (`./build.sh`), and says for each link what it is called on the site, its commander, and what is wrong with it. Names are short: what Alex calls the deck, otherwise its commander or theme. When a name exists already, find out whether this is a new version of that deck: then add `replace`, otherwise take another name.

A link with a problem, or one that leads to something else than Alex called it, goes at the top of your report; go on with the others.

Done when every link is saved or has its problem noted.

## 2. Compare

`node cards.mjs compare <deck>` names the decks that look like it.

- **The same 100 cards, the same commander:** use the deck we have, and remove the new copy.
- **The same cards, another commander:** another deck, with a strategy of its own. Say so in the report. When Alex already chose one of the two, use that one.
- **The same commander:** it starts with the rules of that deck. Give it a line in `BEHAVIORS` of `DeckBehavior.java` with the same class, and `./build.sh quick`. Its strategy is still its own.
- **A new version of a deck we have:** keep its strategy and Alex's tweaks, and change only what the cards that came and went call for.

## 3. Read every card

`node cards.mjs <deck>`, or with `without=<other>` for a deck whose other cards you read just now. Read all of it, and look for what the cards do together: what comes back again and again, what the commander adds, what ends a game, and what is missing.

Done when you can say what the deck does in its first turns, how it wins, and what beats it.

## 4. Write the strategy

`tuning/<deck>/strategy.md`, with exactly these headings:

```markdown
# <Deck> · <Commander> · <colors>

<link>

**In short:** the kind of deck, in one sentence.

**How it wins:** the main way, and what it falls back on.

**The commander:** the center, an engine or just a good card? Worth protecting, worth casting again?

**Attitude:** aggressive, patient, political, and when that changes.

**Early, middle, late:** what it is busy with in each part of the game.

**What matters most:** the two or three things that decide whether it works.

**Weak spots:** what it can't do, and what beats it.

**Not sure about:** where you guessed, or where only games can tell.
```

At most half a page, in plain words for someone who plays Magic. It is about intentions: what the deck is after and why. **The test for every sentence: it holds in nearly every game, whatever the board looks like.** When to cast a card, who carries an equipment and which target to take depend on the game, and belong to the tuning. Name a card only when the deck revolves around it.

## 5. Pool and style

- Add the deck to its pool in `pools/`. A new pool is a new file with a line of comment on top.
- Give it the style in `styles/decks.txt` that fits its attitude: aggro, midrange, control, ramp or politics.

## 6. Finish

Commit on `alex-pod`: the decks, strategies, pool, styles and the line in `DeckBehavior.java`, only your own files. Then show Alex:

1. per deck its name on the site, its commander, its number of cards, and what step 2 found;
2. **every strategy in full**, in the chat;
3. the cards that Forge's AI plays badly or never.

That is the end of the import. When Alex wants something different, change `strategy.md` to match and commit it.
