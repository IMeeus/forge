#!/usr/bin/env node
// What was worth seeing in a run, for a showcase: a short story of each game, and its best moments. It says what happened in one run,
// so it is kept with the run, in results/<run>/highlights.json. Mistakes and decisions outlive a run: those are in findings.mjs.
//   node highlights.mjs add <run> <games> <deck>|everyone <file>    adds games such as 0-9 or 3,5; a game that is there is replaced
//   node highlights.mjs missing <run>                               the finished games without highlights
//   node highlights.mjs list <run>
// The file: { "stories": [{ game, story }], "highlights": [{ game, turn, player, kind, happened, why, cards }] }
// Read for everyone, each game needs a story; read for one deck there are none, because only that deck was read in full.
// A highlight: happened says what the table saw, why says what makes it worth seeing, cards are the names of the cards to show
// (at most 4). At most 3 a game, and none when nothing stood out. Games are counted from 0, as in findings.mjs.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { EVERYONE, numbersOf, readRun } from './findings.mjs';

const POD = path.dirname(fileURLToPath(import.meta.url));
export const KINDS = ['good-play', 'combo', 'turning-point', 'funny'];
const FIELDS = ['game', 'turn', 'player', 'kind', 'happened', 'why', 'cards'];
const MOST = 3, MOST_CARDS = 4;

const text = v => typeof v === 'string' && v.trim() !== '';
const fail = problems => { throw new Error([].concat(problems).join('\n')); };
const fileOf = r => path.join(r.folder, 'highlights.json');

/** [{ game, who, story, highlights }], in the order of the games. */
export function read(run, pod = POD) {
  const file = fileOf(readRun(run, pod));
  return fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')).games : [];
}

export function missing(run, pod = POD) {
  const there = read(run, pod).map(g => g.game);
  return [...readRun(run, pod).games.keys()].filter(n => !there.includes(n)).sort((a, b) => a - b);
}

export function add(run, which, who, { stories = [], highlights = [], ...rest }, pod = POD) {
  const r = readRun(run, pod), chosen = numbersOf(which), problems = Object.keys(rest).map(f => `unknown field ${f}`);
  for (const n of chosen) {
    const game = r.games.get(n), mine = stories.filter(s => s.game === n), count = highlights.filter(h => h.game === n).length;
    if (!game) { problems.push(`game ${n} is not finished in run ${run}`); continue; }
    if (who !== EVERYONE && !game.seats.includes(who)) problems.push(`${who} is not in game ${n}`);
    if (who !== EVERYONE && mine.length) problems.push(`game ${n}: a story needs everyone to be read`);
    if (who === EVERYONE && (mine.length !== 1 || !text(mine[0].story))) problems.push(`game ${n}: needs one story`);
    if (count > MOST) problems.push(`game ${n}: ${count} highlights; keep the best ${MOST}`);
  }
  for (const s of stories) if (!chosen.includes(s.game)) problems.push(`the story of game ${s.game} is not one of the games ${which}`);
  const logs = new Map();
  const log = n => { if (!logs.has(n)) logs.set(n, fs.readFileSync(path.join(r.folder, `game-${n}.log`), 'utf8')); return logs.get(n); };
  for (const h of highlights) {
    const name = `game ${h.game}, turn ${h.turn}`, game = r.games.get(h.game);
    if (!chosen.includes(h.game)) { problems.push(`${name}: not one of the games ${which}`); continue; }
    if (!game) continue;
    for (const field of Object.keys(h)) if (!FIELDS.includes(field)) problems.push(`${name}: unknown field ${field}`);
    if (!Number.isInteger(h.turn) || h.turn < 1 || (game.turns > 0 && h.turn > game.turns)) problems.push(`game ${h.game} has no turn ${h.turn}`);
    if (!game.seats.includes(h.player)) problems.push(`${name}: ${h.player} is not in this game`);
    else if (who !== EVERYONE && h.player !== who) problems.push(`${name}: only ${who} was read, not ${h.player}`);
    if (!KINDS.includes(h.kind)) problems.push(`${name}: kind is ${h.kind}; use ${KINDS.join(', ')}`);
    for (const field of ['happened', 'why']) if (!text(h[field])) problems.push(`${name}: ${field} is missing`);
    if (!Array.isArray(h.cards) || !h.cards.length || h.cards.length > MOST_CARDS) problems.push(`${name}: cards is a list of 1 to ${MOST_CARDS} names`);
    else for (const card of h.cards) if (!log(h.game).includes(card)) problems.push(`${name}: the log of this game has no card ${card}`);
  }
  if (problems.length) fail(problems);

  const games = read(run, pod).filter(g => !chosen.includes(g.game));
  for (const n of chosen) {
    const story = stories.find(s => s.game === n)?.story;
    games.push({ game: n, who, ...(story ? { story } : {}),
      highlights: highlights.filter(h => h.game === n).sort((a, b) => a.turn - b.turn).map(({ game, ...h }) => h) });
  }
  games.sort((a, b) => a.game - b.game);
  fs.writeFileSync(fileOf(r), JSON.stringify({ run, games }, null, 2) + '\n');
  return games;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [command, run, ...rest] = process.argv.slice(2);
  const none = () => missing(run).join(', ') || 'none';
  try {
    if (command === 'add' && rest.length === 3) {
      add(run, rest[0], rest[1], JSON.parse(fs.readFileSync(rest[2], 'utf8')));
      console.log(`Added. Without highlights in ${run}: ${none()}`);
    } else if (command === 'missing' && run) console.log(none());
    else if (command === 'list' && run) {
      for (const g of read(run)) console.log([`game ${g.game}: ${g.story ?? `(only ${g.who} was read)`}`, ...g.highlights.map(h =>
        `  ${g.game}:${h.turn} ${h.player}, ${h.kind} | ${h.happened} Why: ${h.why} [${h.cards.join('; ')}]`)].join('\n'));
    } else fail('Usage: add | missing | list; see the top of highlights.mjs');
  } catch (e) {
    console.error(e.message);
    process.exit(1);
  }
}
