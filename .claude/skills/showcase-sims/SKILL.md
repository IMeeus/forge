---
name: showcase-sims
description: Make a showcase of a run of the table simulator (alex-pod), a web page for friends that shows how the AI plays each deck and what happened in the games. Use when Alex wants to showcase, share or visualize simulated games, or change an existing showcase.
---

A showcase is a **portrait of how the AI currently plays**: what each deck does well, what it still does badly, and the best stories of the night. Readers are friends who know Magic but not this project. It is not a power ranking and not a before and after.

**The original logs are the only witness.** Everything on the page follows from the run's own logs, the card text and the deck's rules. Hands and full boards are not in there, so what the log can't prove is debatable or left out. Playing or replaying games needs Alex's yes first.

The skill only reads the AI's code. Fixing a play is `/tune-deck`.

`PAGE.md` has the data files and the writing rules. Read it before step 3. `S` below is `.claude/skills/showcase-sims/showcase.mjs`.

## 1. Start from the run

    node S new <run> alex-pod/showcases/<date>-<subject> [elementals=mass ...]

`<run>` is a folder in `alex-pod/results/`; the pairs give a deck a shorter key. It makes the page skeleton, with a readable log per game in `work/`.

- **It stops because logs are missing:** tell Alex. The rest needs logs.
- **It prints FLAG:** the behavior may not be what this run played with. Tell Alex what changed, and propose reading the plans from the old version (`git show <commit>:<file>`). A run with `+changes` can't be recovered exactly.
- **More than 15 games:** all of them count for the results, but only the best 10 to 15 get a page. Suggest which, with a reason each: every deck appears, and so do close games, upsets and odd ones.

If Alex named no run, or one of these came up, put a short plan to Alex and wait. Otherwise go on.

## 2. Read the games

Per deck, read its rules (the numbered comment at the top of its class in `forge-ai`), its decklist and the text of its key cards. Then read every chosen game from start to end, and note per deck, with game and turn:

- plays that show the plan working;
- plays that look bad.

**Put every bad play on trial** before it goes on the page. Read the text of all cards involved, on both sides, and look for what forced or explains it: goad, evasion, mana, a deck rule. Most suspects walk free. The rest get a kind:

| Kind | Verdict |
|---|---|
| `clear` | There was a better play, and the log and card text prove it |
| `debatable` | It looks odd, but there is something to say for it, or the log can't settle it |
| `small` | Not the best play, but it hardly mattered |

Alex distills these kinds later, so keep them apart strictly.

Done when every chosen game is read in full and every noted play has a verdict.

## 3. Write the page

Fill `showcase.js`, `stories.js` and `decks.js`, and the title and search text in `index.html`. Then:

    node S images <folder>
    node S check <folder>

Then hold every sentence next to the log: who, which card, which round, each number, each "first", "only" and "every". Done when `check` is clean and every claim has been found in a log or on a card.

## 4. Preview

Show it with `/my:preview`, and look at screenshots of the front page, a game and a deck page yourself, on phone and desktop width. (Chrome's `--screenshot` comes out black on a page that opens scrolled down, such as `#games`; screenshot it inside an iframe.) Tell Alex which plays are worth a look first. Change it until Alex is happy.

## 5. Put it online

Only after Alex's yes, for each time it goes online or changes there. Use the claude-artifacts server: `guide` for pages first, then `publish_files` with everything in the folder except `work/` and `about.md`.

- A new page starts private; Alex shares it.
- An existing one keeps its link: `list_files` first, compare with what you have, then send only the changed files.
- Search the files for names and email addresses first. Players are called by their deck, and nobody's name goes on the page.

Write the link and version in `about.md`. `alex-pod/showcases/` is ignored by git, so nothing there needs a commit.
