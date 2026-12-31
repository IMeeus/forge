# The page

Turn (`t`) is the turn number in the log; the page shows rounds. Links (`w`) are `'12'` for game 12 and `'12:31'` for its last moment up to turn 31. In text, `{key}` is the player, in the deck's color, `[[Card]]` or `[[Card|other words]]` is a card, underlined and shown on hover, and `**bold**` is bold.

`check` counts everything in the tables. `games.js` and `boards.js` are made by the script and stay as they are.

## The front page: showcase.js

| Section | Amount | Data |
|---|---|---|
| Title and intro | | `h1`, `intro` |
| The decks, large | all | `order` (by wins), `decks`: `name`, `card` (the commander), `color`; optional `short` for a long name, `focus:'78%'` when the art's subject is not in the middle |
| Note | one line | `note`: no ranking, and how few games it is |
| Moments of the night | 5, the first one large | `momentsTitle`, `moments`: `{p:key, c:card for the art, num:'77 damage', h, x, w}`, `x` at most 260 characters |
| The games | all with a page | `games`: `ko`, `end`, `out` |

Choices and mistakes belong to a deck, so they are on its page only.

- `color`: easy to tell apart and readable on `#15110f`; take it from the art.
- `ko:'terra>cloud mass>terra'` is who knocked out whom, in order. The script guesses whose turn it was, so check each one. `mass>mass` is someone's own doing.
- `out:{sauron:35}` is the turn someone went out when the life totals don't show it: commander damage, an empty library, or a player who couldn't lose for a while.
- `end` is one or two sentences on how it was decided.

## A page per game: stories.js

    12:{lead:'one sentence', a:['The game in short', ...],
     s:[{t:18, c:'Card shown', h:'Heading', x:'What happened and what it changed', p:key}]}

| Section | Amount |
|---|---|
| The places and the lead | |
| The game in short (`a`) | 2 or 3 paragraphs: who was ahead, what turned it, how it ended |
| How it went (`s`) | the fixed moments, and at most 2 free ones; `x` at most 420 characters |
| In numbers | by itself |

- **Fixed moments** are filled in already: every knockout, every turn in which a player lost 15 life or more, and every turn in which 5 permanents or more left the board. A turn in `out` needs one too. `work/game-N.txt` ends with the reason for each.
- **A free moment** must say what it changed in the game.
- Commanders that are cast or leave the board are circles on the timeline. They get a text only as part of a moment.
- `p` is only for a moment that belongs to someone other than the player whose turn it is.

## A page per deck: decks.js

| Section | Amount | Data |
|---|---|---|
| Top: art, results, one sentence | | `lead` |
| The plan | an intro, 2 to 4 parts of at most 480 characters, 3 to 6 key cards | `plan` |
| How it currently plays | numbers by itself, 4 to 6 points of at most 360 characters | `now` |
| What would you do? | every open choice, the most frequent first | `choices` |
| What it still gets wrong | the 5 biggest open mistakes, then how many more there are | `bad` |
| Its games | by itself | |

**The plan** is the fixed strategy of the deck: its rules in the words of a player. It is true for any game, so nothing that happened is in it. `plan:{intro, early, commander, fight, save, cards:[{c,x}]}` are the intro, the early turns, the commander, attacking and defending, what it saves for later, and the key cards. A part without a rule stays empty and disappears.

**How it currently plays** is only about this run: each point holds a part of the plan next to what happened. `{k, h, x, w}`, with `k` `works`, `sometimes` or `not`. Each has evidence from at least two games, or from one that it decided, with 1 to 3 links. Bad luck and weak spots of the deck itself can be a point too. When a mistake was fixed after the run, say "(fixed since)".

**Choices** come from the findings, boards included. Give each a title that is a question, with the dilemma in it, and read the prefilled text as a friend would: the situation, what the AI did and how that ended (`ai:{x,end,g,r}`), next to what we would do and why (`ours:{x,why,g,r}`), each with its gain and risk. `ours` is the recommended option of the finding; say in it what the AI would have done here, and let `why` add something to the gain. When the finding recommends to keep the play, leave `ai.g` and `ai.r` empty and let `ours` say so. The list on the page opens each choice in a popup with its own address, `#deck-<key>-<id>`: first the situation, then the board, then the two plays.

**Mistakes** are the big open ones: those of this run first, then those in the most games. Give each a title that says what goes wrong, and a card. Small ones and fixed ones are not on the page.

## Writing

- Plain, short English, with some humor. Explain anything that only this project knows. The prefilled texts come from the tuning: "we", rule numbers and turn numbers become the player's name, words and rounds.
- **Player or card?** Always clear: `{terra}` is the player, and the commander card is "her commander" or "`{terra}`'s commander". On the deck's own page, the deck is "it" and the commander goes by name. No icons for this.
- A character has the pronouns of the card (Cloud he, Terra she); a creature or a group is "it".
- Say what the logs and boards show, not what someone was thinking.
- Straight quotes break the data; use ’ in text.
