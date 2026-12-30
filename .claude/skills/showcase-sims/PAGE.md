# The page

`index.html` is the finished design, the same for every showcase; the content is in the files next to it. A design change that Alex wants to keep goes into `template/index.html` too.

Turn (`t`) is the turn number in the log; the page shows rounds. In text, `{key}` is the player, in the deck's color, `[[Card]]` or `[[Card|other words]]` is a card, underlined and shown on hover, and `**bold**` is bold.

## showcase.js: the front page

- `h1`, `intro`, `note`: the note says that this is no ranking and how few games it is.
- `order`: decks by wins. `decks`: per key `name`, `card` (the commander, for the art), `color`, `plan` and `went` (one or two sentences each). Optional: `short` for a long name, and `focus:'78%'` if the art's subject is not in the middle. Colors must be easy to tell apart and readable on `#15110f`; take them from the art.
- `moments`: about five, the first one large. `{p:key, c:card for the art, num:'77 damage', h, x, w:'12'}`; `w` is the game it links to.
- `games`: only games with their own page. `ko:'terra>cloud mass>terra'` is who knocked out whom, in order. The script guesses whose turn it was, so check each one. `end` is one or two sentences on how it was decided. `out:{sauron:35}` is the turn someone went out while their life stayed above 0, such as by commander damage.

## stories.js: a page per game

    12:{lead:'one sentence', a:['The game in short, in three paragraphs', ...],
     s:[{t:18, c:'Card shown', h:'Heading', x:'What happened and why it mattered', p:key}]}

- `a` explains why the game went this way: who was ahead, what turned it, how it ended.
- `s` has 5 to 8 moments in order, the last one the final blow. `p` is only for a moment that belongs to someone other than the player whose turn it is.

## decks.js: a page per deck

    nelly:{score:'Won 0 of 10 games, came second in 9', lead:'...', plan:['...'],
     good:[{c:'Card', h:'Heading', x:['...'], w:['12-7','3']}],
     bad:[{k:'clear', c, h, x, w}], luck:{h:'Not the AI’s fault', x:['...']}}

- `w` links to games it played in: `'12-7'` is moment 7 of game 12, `'3'` the whole game. If a play has no moment yet, add one to the story or link the game.
- `plan`: the deck's rules in the words of a player, three or four paragraphs.
- `good`: two or three plays that show the plan.
- `bad`: each says what happened, why it went wrong and what would have been better. A debatable one ends with a paragraph that starts with `**Why debatable:**`. Empty kinds are hidden.
- `luck`: bad draws and weaknesses of the deck itself. Leave it out if there is nothing to say.

## Writing

- Plain, short English, with some humor. Explain anything that only this project knows.
- **Player or card?** Always clear: `{terra}` is the player, and the commander card is "her commander" or "the commander of `{terra}`". No icons for this.
- A character has the pronouns of the card (Cloud he, Terra she); a creature or a group is "it".
- Say what the log shows. "It had nothing else to do" is about a hand nobody saw.
- Straight quotes break the data; use ’ in text.
