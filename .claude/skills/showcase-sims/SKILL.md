---
name: showcase-sims
description: Make a showcase of a run of the table simulator (alex-pod), a web page for friends that shows how the AI plays each deck, what happened in the games, and which plays they can help decide on. Use when Alex wants to showcase, share or visualize simulated games, or change an existing showcase or its design.
---

A showcase is a **portrait of how the AI currently plays**, in a fixed format: the plan of each deck, how that works out in the run, the plays that wait for a decision, and the story of each game. Readers are friends who know Magic but not this project. It is not a power ranking and not a before and after.

**The run is the witness.** Everything about a game follows from the logs and boards of the run, the card text and the deck's rules; hands may be shown where they explain a play. The findings of `/run-sims` and `/tune-deck` supply the mistakes and choices. Playing or replaying games needs Alex's yes first.

**The template is the format.** Making a showcase is filling in data files. `index.html` stays the template, and `check` compares them. When the content doesn't fit, change the content. A wish for the design is its own job, at the end of this file.

The skill only reads the AI's code and the findings. Fixing a play is `/tune-deck`.

`PAGE.md` has the sections, the amounts and the data files. Read it before step 3. `S` below is `.claude/skills/showcase-sims/showcase.mjs`.

## 1. Start from the run

    node S new <run> alex-pod/showcases/<date>-<subject> [sauron-dark-lord=sauron ...]

`<run>` is a folder in `alex-pod/results/`; the pairs give a deck a shorter key. It makes the page, a readable log per game in `work/`, and the data files with what is known already: the turns of each game that need a text, and the open choices and big mistakes of each deck, with their boards. That is a snapshot: findings added later are not on the page.

- **It stops because logs are missing:** tell Alex. The rest needs logs.
- **The run was not read for its findings** (`node findings.mjs unread <run> everyone` in `alex-pod`): propose `/run-sims` first.
- **It prints FLAG:** the behavior may not be what this run played with. Read the plans from the version of the run (`git show <commit>:<file>`), and look up which mistakes were fixed since. A run with `+changes` can't be recovered exactly: tell Alex.
- **More than 15 games:** all of them count for the results, but only the best 10 to 15 get a page. Suggest which, with a reason each: every deck appears, and so do close games, upsets and odd ones.

If Alex named no run, or one of these came up, put a short plan to Alex and wait. Otherwise go on.

## 2. Read the games

Per deck, read its rules (the numbered comment above its class in `forge-ai`), its decklist and the text of its key cards. Then read every chosen game from start to end. Note per game what turned it, and per deck, with game and turn, where a part of the plan worked and where it didn't.

Something that looks like a mistake and is not in the findings goes to Alex or `/run-sims`, not straight onto the page.

Done when every chosen game is read in full and every part of every plan has its evidence, for or against.

## 3. Write the page

Fill `showcase.js`, `stories.js` and `decks.js`, and the title and search text in `index.html`. Then:

    node S images <folder>
    node S check <folder>

Then hold every sentence next to the log: who, which card, which round, each number, each "first", "only" and "every". Done when `check` is clean and every claim has been found in a log or on a card.

## 4. Preview

Show it with `/my:preview`, and look at screenshots of the front page, a game and a deck page with an open choice yourself, on phone and desktop width. (Chrome's `--screenshot` comes out black on a page that opens scrolled down, such as `#games`; screenshot it inside an iframe.) Tell Alex which choices are worth a look first. Change the content until Alex is happy.

What Alex or a friend decides on a choice goes into the findings, through `/tune-deck`.

## 5. Put it online

Only after Alex's yes, for each time it goes online or changes there. Use the claude-artifacts server: `guide` for pages first, then `publish_files` with everything in the folder except `work/`, `about.md` and other files that `index.html` doesn't load.

- A new page starts private; Alex shares it.
- An existing one keeps its link: `list_files` first, compare with what you have, then send only the changed files.
- Search the files for names and email addresses first. Players are called by their deck, and nobody's name goes on the page.

Write the link and version in `about.md`. `alex-pod/showcases/` is ignored by git, so nothing there needs a commit.

## Changing the design

Only when Alex asks for it.

1. Change `template/index.html`, and `PAGE.md` and `check` where they describe what changes.
2. `node S compare <folder>` makes `compare.html`: the last committed template next to the new one, with the content of that showcase. Preview it, and name everything that disappeared or moved, also what seemed unimportant.
3. After Alex's yes: commit, copy the template to the showcases that should follow, fill in their title and search text again, and run `check`.
