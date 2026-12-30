---
name: tune-deck
description: Teach Forge's AI to play one deck of the table simulator (alex-pod) sensibly. Use when Alex wants to tune or finetune a deck, write or change deck, card or table behavior, or fix a play seen in its game logs.
---

The goal is **sensible play**: the deck plays the way a good player of that deck would. Win rate is not the measure, because a deck can genuinely be terrible.

`alex-pod/README.md` holds the commands, the table behavior, who decides first and where the hooks are. Read it first.

**Forge is the only source for Magic** cards, rules and rulings. A card's text is the `Oracle:` line of its script in `forge-gui/res/cardsfolder/<first letter>/` (find it by its `Name:` line); the lines above it are what Forge does with the card. For a rules question or ruling, read those lines and the engine code in `forge-game`: the simulator plays by them.

## 1. Know the deck

Read the current code and `git log` (another session may have changed rules), the decklist, the text of its cards, and its logged games in `alex-pod/results/`. Done when you can list what Forge does wrong with this deck, each with a game and turn.

## 2. Settle the topics with Alex

One topic at a time, each with a recommendation: goal, casting the commander, engine or equipment, attacking, turn order, protection, wipes, removal, big cards, graveyard, loose cards. Skip what the deck doesn't have.

Give every rule its **layer**, by the first question that gets a yes:

| Question | Layer | Where |
|---|---|---|
| Is Forge plainly wrong, whoever plays it (a spell cast for X=0)? | Fix in Forge | Forge's own class; always on, and listed in the README |
| Would it still hold in a deck without this card? | Table behavior | `TableBehavior`: a switch, and a line in the README's table |
| Would it still hold if another deck played this card? | Card behavior | `CardBehavior`: the card's own entry |
| Does it follow from this deck's plan? | Deck behavior | `<Deck>Behavior`: a numbered rule in the comment at the top |

- A rule can split: "Reanimate waits for a strong creature" is the card's, "discard big creatures for Sauron" is the deck's.
- The comment in the class is the only place a rule is written out. Say in it which rules are not built.
- Everything in `forge-ai`. `forge-game` gets only what changes the game itself, such as free mulligans.
- Table and card behavior also change the other decks, in every pool: name those decks when you put the rule to Alex.
- Before adding a rule, look for it in the other decks' classes. The second deck that needs a deck rule moves it up a layer.

Done when Alex has agreed to every topic, and every rule has a layer.

## 3. Build the whole batch

Everything that was agreed, in one go: first the rules in the class comments, then the code, and a test per rule that sets up a board and checks the decision. Card and table behavior also get a test that the deck can overrule them. A new test must first show up in the test count.

After a change that should not alter play, such as a rename, replay two old games with the same seed and compare the logs line by line.

Done when all tests pass and every rule in the comments has a test, or is reported to Alex as not built.

## 4. Play rounds

A **round** is 10 games with this deck at the table (it isn't in every game: about `games=15` in a pool of 6 decks, `games=13` in one of 5) in one of its pools (`pool=`), with table, card and deck behavior and styles on and `logs=yes`. Read all ten logs, turn by turn for this deck.

For each odd play, find out whether it was a mistake or the right call before changing anything. Look at what forced it (goaded creatures must attack), what mana and cards were there, and what else was on the board. To find a cause, replay that one game with one switch off or with temporary logging.

Fix all mistakes in one batch, then play the same seeds again. Expect 2 to 4 rounds; after the fourth, show Alex what is left. Alex asks for longer runs when they are wanted.

A change to the agreed way of playing goes to Alex as a question, not into a batch.

Done when a full round shows no mistakes. If the deck still loses, the tuning is finished anyway.

## 5. Report and record

Tell Alex what plays differently, what was not built, and where the deck itself falls short, with numbers next to the other decks (such as creatures in play by turn 4). Ten games are too few to compare win rates.

Bring the class comments, the README and the code in line, and commit on `alex-pod`. Alex decides when anything is pushed.
