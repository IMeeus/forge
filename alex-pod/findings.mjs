#!/usr/bin/env node
// The findings of a deck: every odd play that was seen of it, in tuning/<deck>/findings.json. One lasting list per deck, that
// looks add to and tunings work through. The agent judges the plays; this adds the facts and refuses what is incomplete.
//   node findings.mjs list <deck> [all]                 what is open and what waits for Alex, most seen first; "all" also what is closed
//   node findings.mjs unread <run> <deck>|everyone      the finished games of a run that were not read yet
//   node findings.mjs add <run> <games> <deck>|everyone <file>
//                                                       add the plays of games that were read, such as 0-9 or 3,5: of this deck, or
//                                                       of everyone at the table. The file is a JSON list, empty when nothing was odd
//   node findings.mjs set <deck> <id> [<file>] name=value ...
//                                                       status=, reproduced=yes|no, fix=, decision=, shared=, group=, ...; the file is a JSON
//                                                       object with fields, for longer text and for options
//   node findings.mjs shared                            the mistakes that several decks make, with their findings
//   node findings.mjs start <deck>                      a tuning begins, or goes on when the last one has not ended
//   node findings.mjs end <deck>                        a tuning ends
//   node findings.mjs check <deck>|everyone             is everything filled in?
//   node findings.mjs report <deck>|everyone            writes report.md
// A new play: game, turn, group, topic, cause, layer, happened, better.
// A play for Alex to decide (debatable, or handed to him later) has situation, choice and result in place of happened, recommendation in
// place of better, and options: a list of at least two { option, gains, risks }, the first being how it goes now.
// A mistake that several decks make has the same name in each list, in shared: a few words such as attacks-who-cannot-lose.
// A play that is in the list already: game, turn and again (its id), and happened when this time adds something.
// Both: player (whose play it was; may be left out for the deck that was read) and also (the same mistake elsewhere: ["7:31"], game:turn).
// Seen again after it was closed, a finding is open again. A play that Alex decided on, or that waits for him, only gets counted.
// Status: open; fixed; solved (it no longer happens, without a fix of its own); not-fixed (tried, or not worth it: say so in fix);
// waiting-for-alex; decided (the play stays as it is).
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const POD = path.dirname(fileURLToPath(import.meta.url));
export const EVERYONE = 'everyone';

export const VALUES = {
  group: ['big', 'debatable', 'small'],
  topic: ['goal', 'commander', 'engine', 'attacking', 'blocking', 'turn-order', 'protection', 'wipes', 'removal', 'big-cards',
    'graveyard', 'loose-cards', 'mana', 'mulligan'],
  cause: ['missing-rule', 'wrong-rule', 'rule-ignored', 'forge-bug', 'time-limit'],
  layer: ['forge', 'table', 'card', 'deck'],
  status: ['open', 'fixed', 'solved', 'not-fixed', 'waiting-for-alex', 'decided'],
  reproduced: ['yes', 'no'],
};
const JUDGED = ['game', 'turn', 'group', 'topic', 'cause', 'layer', 'happened', 'better'];
const STORY = ['situation', 'choice', 'result']; // in place of happened, when Alex has to decide
const OPTION = ['option', 'gains', 'risks'];
const ALLOWED = [...JUDGED, ...STORY, 'options', 'recommendation', 'shared', 'player', 'also'];
const ALLOWED_AGAIN = ['game', 'turn', 'again', 'happened', 'player', 'also'];
const SETTABLE = ['status', 'reproduced', 'fix', 'decision', 'group', 'topic', 'cause', 'layer', 'happened', 'better', ...STORY, 'options', 'recommendation', 'shared'];
const REOPENS = ['fixed', 'solved', 'not-fixed'];

const fail = problems => { throw new Error([].concat(problems).join('\n')); };
const text = v => typeof v === 'string' && v.trim() !== '';
const tsv = file => !fs.existsSync(file) ? [] : fs.readFileSync(file, 'utf8').split(/\r?\n/).filter(Boolean).map(l => l.split('\t'));
const now = () => new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 19);
const spread = numbers => numbers.length ? numbers.join(', ') : 'none';

const folderOf = (deck, pod) => path.join(pod, 'tuning', deck);
const fileOf = (deck, pod) => path.join(folderOf(deck, pod), 'findings.json');

export function read(deck, pod = POD) {
  if (fs.existsSync(fileOf(deck, pod))) return JSON.parse(fs.readFileSync(fileOf(deck, pod), 'utf8'));
  if (!fs.existsSync(path.join(pod, 'decks', deck + '.dck'))) fail(`No deck ${deck} in decks/`);
  return { deck, tunings: [], looks: [], findings: [] };
}
function write(data, pod) {
  fs.mkdirSync(folderOf(data.deck, pod), { recursive: true });
  fs.writeFileSync(fileOf(data.deck, pod), JSON.stringify(data, null, 2) + '\n');
}

/** The decks that have a list. */
export function listed(pod = POD) {
  const folder = path.join(pod, 'tuning');
  return !fs.existsSync(folder) ? [] : fs.readdirSync(folder).filter(d => fs.existsSync(fileOf(d, pod))).sort();
}

const forAlex = f => f.group === 'debatable' || f.status === 'waiting-for-alex' || f.options !== undefined;
/** What happened, in one text. */
export const told = f => f.happened ?? STORY.map(s => f[s]).join(' ');

export function problemsOf(f) {
  const name = f.id ?? `game ${f.game}, turn ${f.turn}`;
  const result = [];
  for (const [field, values] of Object.entries(VALUES)) {
    if (f[field] !== undefined && !values.includes(f[field])) result.push(`${name}: ${field} is ${f[field]}; use ${values.join(', ')}`);
  }
  for (const field of [...JUDGED.filter(j => !['happened', 'better'].includes(j)), ...(forAlex(f) ? STORY : ['happened', 'better'])]) {
    if (f[field] === undefined || (['better', 'happened', ...STORY].includes(field) && !text(f[field]))) result.push(`${name}: ${field} is missing`);
  }
  if (f.shared !== undefined) {
    if (!/^[a-z0-9]+(-[a-z0-9]+)+$/.test(f.shared)) result.push(`${name}: shared is a few words such as attacks-who-cannot-lose, not ${f.shared}`);
    if (f.layer === 'deck') result.push(`${name}: what several decks do wrong is not of layer deck`);
  }
  if (forAlex(f)) {
    if (f.happened !== undefined) result.push(`${name}: a play for Alex to decide has ${STORY.join(', ')} in place of happened`);
    if (!Array.isArray(f.options) || f.options.length < 2 || !f.options.every(o => o && OPTION.every(k => text(o[k])) && Object.keys(o).length === OPTION.length)) {
      result.push(`${name}: a play for Alex to decide needs options, a list of at least two, each with ${OPTION.join(', ')}`);
    }
    if (!text(f.recommendation)) result.push(`${name}: a play for Alex to decide needs a recommendation`);
    if (f.group === 'debatable' && ['open', 'fixed'].includes(f.status) && !text(f.decision)) result.push(`${name}: a debatable play is only changed after a decision of Alex`);
  }
  if (['fixed', 'not-fixed'].includes(f.status) && !text(f.fix)) result.push(`${name}: ${f.status}, but fix is empty`);
  if (f.status === 'fixed' && f.group === 'big' && !f.reproduced) result.push(`${name}: fixed, but did the old code repeat it on the position? Set reproduced`);
  if (f.status === 'solved' && f.reproduced !== 'no') result.push(`${name}: solved means that it did not come back: set reproduced=no`);
  if (f.status === 'decided' && !text(f.decision)) result.push(`${name}: decided, but what is the decision?`);
  return result;
}

/** What a run says about its games. */
export function readRun(run, pod = POD) {
  const folder = path.join(pod, 'results', run);
  if (!fs.existsSync(path.join(folder, 'settings.txt'))) fail(`No run ${run} in results/`);
  const settings = Object.fromEntries(fs.readFileSync(path.join(folder, 'settings.txt'), 'utf8').split(/\r?\n/).filter(Boolean)
    .map(l => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1)]));
  const games = new Map(tsv(path.join(folder, 'results.tsv')).slice(1)
    .map(g => [Number(g[0]), { seed: Number(g[1]), seats: g[2].split(','), end: g[3], turns: Number(g[5]) }]));
  const slow = tsv(path.join(folder, 'slow-decisions.tsv'))
    .map(s => ({ game: Number(s[0]), turn: Number(s[1]), player: s[2], seconds: Number(s[3]), cutOff: s[4] === 'cut-off', where: s[5] }));
  return { run, folder, settings, games, slow };
}

const position = (r, game, turn) => path.join(r.folder, 'positions', `game-${game}`, `turn-${turn}.txt`);
const readGames = (data, run) => data.looks.find(l => l.run === run)?.games ?? [];

export function unread(run, who, pod = POD) {
  const { games } = readRun(run, pod);
  const lists = new Map();
  const isRead = (deck, n) => {
    if (!lists.has(deck)) lists.set(deck, readGames(read(deck, pod), run));
    return lists.get(deck).includes(n);
  };
  return [...games].filter(([n, g]) => (who === EVERYONE ? g.seats : g.seats.filter(d => d === who)).some(d => !isRead(d, n))).map(([n]) => n).sort((a, b) => a - b);
}

/** "0-9" or "3,5,7-8". */
export function numbersOf(which) {
  return which.split(',').flatMap(part => {
    const m = part.match(/^(\d+)(?:-(\d+))?$/) ?? fail(`Expected games such as 0-9 or 3,5, got ${which}`);
    const from = Number(m[1]), to = Number(m[2] ?? m[1]);
    return Array.from({ length: to - from + 1 }, (_, i) => from + i);
  });
}

/** The look of a deck at a run: its number goes into the ids. Games holds those in which all plays of this deck were read. */
function lookAt(data, r) {
  let look = data.looks.find(l => l.run === r.run);
  if (!look) data.looks.push(look = { look: Math.max(0, ...data.looks.map(l => l.look)) + 1, run: r.run, date: now().slice(0, 10), code: r.settings.code,
    games: [], stopped: [], crashed: [], slowDecisions: [] });
  return look;
}

export function add(run, which, who, plays, pod = POD) {
  const r = readRun(run, pod), chosen = numbersOf(which), problems = [];
  if (!Array.isArray(plays)) fail('Expected a list of plays');
  const lists = new Map(), copies = [], added = [];
  const list = deck => { if (!lists.has(deck)) lists.set(deck, read(deck, pod)); return lists.get(deck); };
  if (who !== EVERYONE) list(who);

  for (const n of chosen) {
    const game = r.games.get(n);
    if (!game) { problems.push(`game ${n} is not finished in run ${run}`); continue; }
    const readers = who === EVERYONE ? game.seats : [who];
    for (const deck of readers) {
      if (!game.seats.includes(deck)) problems.push(`${deck} is not in game ${n}`);
      else if (readGames(list(deck), run).includes(n) && who !== EVERYONE) problems.push(`game ${n} was already added for ${deck}`);
    }
    if (who === EVERYONE && readers.every(d => readGames(list(d), run).includes(n))) problems.push(`game ${n} was already added`);
  }
  if (problems.length) fail(problems);

  for (const play of plays) {
    const name = `game ${play.game}, turn ${play.turn}`, before = problems.length;
    const player = play.player ?? (who === EVERYONE ? undefined : who);
    if (!player) { problems.push(`${name}: player is missing: whose play was it?`); continue; }
    for (const field of Object.keys(play)) {
      if (!(play.again === undefined ? ALLOWED : ALLOWED_AGAIN).includes(field)) problems.push(`${name}: unknown field ${field}${play.again === undefined ? '' : ' with again'}`);
    }
    const places = [{ game: play.game, turn: play.turn }];
    for (const a of [].concat(play.also ?? [])) {
      const m = String(a).match(/^(\d+):(\d+)$/);
      if (m) places.push({ game: Number(m[1]), turn: Number(m[2]) }); else problems.push(`${name}: also is a list of game:turn, not ${a}`);
    }
    for (const p of places) {
      const game = r.games.get(p.game);
      if (!chosen.includes(p.game)) problems.push(`${name}: game ${p.game} is not one of the games ${which}`);
      else if (!Number.isInteger(p.turn) || p.turn < 1 || (game.turns > 0 && p.turn > game.turns)) problems.push(`game ${p.game} has no turn ${p.turn}`);
      else if (!game.seats.includes(player)) problems.push(`${player} is not in game ${p.game}`);
      else if (!fs.existsSync(position(r, p.game, p.turn))) problems.push(`game ${p.game}, turn ${p.turn}: no saved position; play with positions=yes`);
    }
    if (problems.length > before) continue;

    const data = list(player);
    const keep = (p, file) => copies.push([position(r, p.game, p.turn), path.join(folderOf(player, pod), 'positions', file + '.txt')]);
    const sighting = p => ({ run, ...p, seed: r.games.get(p.game).seed });
    if (play.again !== undefined) {
      const f = data.findings.find(o => o.id === play.again);
      if (!f) { problems.push(`${name}: again names ${play.again}, which is not in the list of ${player}`); continue; }
      f.seen ??= [];
      for (const [i, p] of places.entries()) f.seen.push({ ...sighting(p), ...(i === 0 && text(play.happened) ? { happened: play.happened } : {}) });
      const reopened = REOPENS.includes(f.status);
      if (reopened) {
        // the fix holds on the first position, so this one is needed as well
        f.status = 'open';
        delete f.reproduced;
        keep(places[0], `${f.id}-${f.seen.length - places.length + 2}`);
      }
      added.push({ deck: player, id: f.id, game: play.game, turn: play.turn, what: `seen again, ${f.status}${reopened ? ' again' : ''}` });
    } else {
      const look = lookAt(data, r).look, prefix = `r${look}-`;
      const id = prefix + (Math.max(0, ...data.findings.filter(f => f.id.startsWith(prefix)).map(f => Number(f.id.slice(prefix.length)))) + 1);
      const { also, player: _, ...judged } = play;
      const f = { id, run, ...judged, seed: r.games.get(play.game).seed, seats: r.games.get(play.game).seats,
        status: play.group === 'debatable' ? 'waiting-for-alex' : 'open', ...(places.length > 1 ? { seen: places.slice(1).map(sighting) } : {}) };
      const wrong = problemsOf({ ...f, id: undefined });
      if (wrong.length) { problems.push(...wrong); continue; }
      data.findings.push(f);
      keep(places[0], id);
      added.push({ deck: player, id, game: play.game, turn: play.turn, what: `${play.group}, ${play.topic}` });
    }
  }
  if (problems.length) fail(problems);

  for (const data of lists.values()) {
    const mine = chosen.filter(n => (who === EVERYONE ? r.games.get(n).seats.includes(data.deck) : data.deck === who) && !readGames(data, run).includes(n));
    if (!mine.length) continue;
    const look = lookAt(data, r);
    look.games = [...look.games, ...mine].sort((a, b) => a - b);
    look.stopped.push(...mine.filter(n => r.games.get(n).end === 'UNFINISHED'));
    look.crashed.push(...mine.filter(n => r.games.get(n).end === 'CRASHED'));
    look.slowDecisions.push(...r.slow.filter(s => mine.includes(s.game)));
  }
  for (const [from, to] of copies) { // results/ is not in git
    fs.mkdirSync(path.dirname(to), { recursive: true });
    fs.copyFileSync(from, to);
  }
  for (const data of lists.values()) if (data.looks.length) write(data, pod);
  return added;
}

export function set(deck, id, changes, pod = POD) {
  const data = read(deck, pod);
  const f = data.findings.find(o => o.id === id) ?? fail(`No finding ${id} of ${deck}`);
  for (const field of Object.keys(changes)) if (!SETTABLE.includes(field)) fail(`${field} cannot be set; use ${SETTABLE.join(', ')}`);
  Object.assign(f, changes);
  if (forAlex(f) && STORY.every(s => text(f[s])) && changes.happened === undefined) delete f.happened;
  if (f.shared === '') delete f.shared;
  const problems = problemsOf(f);
  if (problems.length) fail(problems);
  write(data, pod);
  return f;
}

export function start(deck, pod = POD) {
  const data = read(deck, pod);
  const last = data.tunings.at(-1);
  if (last && !last.ended) return `The tuning of ${last.started} goes on`;
  data.tunings.push({ started: now() });
  write(data, pod);
  return `Tuning ${data.tunings.length} of ${deck} has begun`;
}

export function end(deck, pod = POD) {
  const data = read(deck, pod);
  const last = data.tunings.at(-1);
  if (!last || last.ended) fail(`No tuning of ${deck} is going on`);
  const problems = data.findings.flatMap(problemsOf);
  if (problems.length) fail(problems);
  last.ended = now();
  write(data, pod);
}

export const check = (deck, pod = POD) => read(deck, pod).findings.flatMap(problemsOf);

/** Name of a shared mistake -> [{ deck, finding }]. */
export function shared(pod = POD) {
  const result = new Map();
  for (const deck of listed(pod)) for (const finding of read(deck, pod).findings) {
    if (finding.shared) result.set(finding.shared, [...(result.get(finding.shared) ?? []), { deck, finding }]);
  }
  return result;
}
/** A name that only one deck has is a typing mistake, or the finding of the other deck was not named yet. */
export const alone = (pod = POD) => [...shared(pod)].filter(([, who]) => new Set(who.map(w => w.deck)).size < 2)
  .map(([name, who]) => `${who[0].deck} ${who[0].finding.id}: no other deck has the shared mistake ${name}`);

const times = f => 1 + (f.seen?.length ?? 0);
const gamesOf = f => new Set([f, ...(f.seen ?? [])].map(s => `${s.run} ${s.game}`)).size;
const ORDER = { big: 0, debatable: 1, small: 2 };
const sorted = list => [...list].sort((a, b) => ORDER[a.group] - ORDER[b.group] || gamesOf(b) - gamesOf(a));
const options = f => [...f.options.map((o, i) => `Option ${i + 1}: ${o.option} Gains: ${o.gains} Risks: ${o.risks}`), `Recommended: ${f.recommendation}`];
const often = f => times(f) === 1 ? '' : `, ${times(f)} times in ${gamesOf(f)} game${gamesOf(f) === 1 ? '' : 's'}`;

export function list(deck, all = false, pod = POD) {
  const { looks, tunings, findings } = read(deck, pod);
  const count = status => findings.filter(f => f.status === status).length;
  const read_ = looks.reduce((s, l) => s + l.games.length, 0);
  const out = [`${deck}: ${count('open')} open, ${count('waiting-for-alex')} waiting for Alex, ${count('not-fixed')} not fixed, ${count('fixed') + count('solved') + count('decided')} closed; `
    + `${read_ ? `${read_} games read` : 'none of its games were read'}, ${tunings.length} tuning${tunings.length === 1 ? '' : 's'}`];
  const part = (status, more = () => []) => {
    for (const f of sorted(findings.filter(o => o.status === status))) {
      out.push(`${f.id}  ${status}, ${f.group}${often(f)} | ${f.topic}, ${f.cause}, ${f.layer}${f.shared ? `, shared: ${f.shared}` : ''} | ${f.run} ${f.game}:${f.turn} | ${told(f)}${forAlex(f) ? '' : ` Better: ${f.better}`}`, ...more(f).map(l => '      ' + l));
    }
  };
  const noted = f => [...(f.decision ? [`Decision: ${f.decision}`] : []), ...(f.fix ? [`Noted: ${f.fix}`] : [])];
  part('open', noted);
  part('waiting-for-alex', options);
  if (all) for (const status of ['not-fixed', 'fixed', 'solved', 'decided']) part(status, noted);
  return out.join('\n');
}

export function report(deck, pod = POD) {
  const { tunings, looks, findings } = read(deck, pod);
  const where = f => `${f.run} game ${f.game}, turn ${f.turn}`;
  const line = f => `- **${f.id}** (${where(f)}; ${f.group}, ${f.topic}, ${f.cause}, ${f.layer}${f.shared ? `, shared: ${f.shared}` : ''}${often(f)})${forAlex(f) ? '' : `: ${f.happened} Better: ${f.better}`}`;
  const story = f => forAlex(f) ? STORY.map(s => `${s[0].toUpperCase()}${s.slice(1)}: ${f[s]}`) : [];
  const again = f => f.seen?.length ? [`Also: ${f.seen.map(s => where(s) + (s.happened ? ` (${s.happened})` : '')).join('; ')}`] : [];
  const part = (title, status, more = () => []) => {
    const chosen = sorted(findings.filter(f => f.status === status));
    return chosen.length === 0 ? [] : ['', `## ${title}`, '', ...chosen.flatMap(f => [line(f), ...story(f), ...again(f), ...more(f)].map((m, i) => i ? '  - ' + m : m))];
  };
  const decided = f => f.decision ? [`Decision: ${f.decision}`] : [];
  const note = word => f => [...decided(f), ...(f.fix ? [`${word}: ${f.fix}`] : [])];
  const count = (l, group) => findings.filter(f => f.id.startsWith(`r${l.look}-`) && f.group === group).length;
  const out = [`# Findings of ${deck}`, '', 'Made by `findings.mjs report`. New are the findings that were first seen in that look.', '',
    '| Look | Date | Run | Code | Games read | New: big | Debatable | Small |', '|---|---|---|---|---|---|---|---|',
    ...looks.map(l => `| ${l.look} | ${l.date} | ${l.run} | ${l.code} | ${l.games.length} | ${count(l, 'big')} | ${count(l, 'debatable')} | ${count(l, 'small')} |`)];
  out.push(...part('Waiting for Alex', 'waiting-for-alex', options));
  out.push(...part('Open', 'open', note('Noted')));
  out.push(...part('Not fixed', 'not-fixed', note('Why')));
  out.push(...part('Fixed', 'fixed', f => [...decided(f), `Fix: ${f.fix}${f.reproduced === 'no' ? ' (the mistake did not come back on the position)' : ''}`]));
  out.push(...part('Solved by something else', 'solved', note('Noted')));
  out.push(...part('Decided', 'decided', decided));
  const flags = looks.flatMap(l => [
    ...(l.stopped.length ? [`- ${l.run}: stopped at the time limit: game ${l.stopped.join(', ')}`] : []),
    ...(l.crashed.length ? [`- ${l.run}: crashed: game ${l.crashed.join(', ')}`] : []),
    ...l.slowDecisions.map(s => `- ${l.run}: game ${s.game}, turn ${s.turn}, ${s.player} ${s.cutOff ? 'was cut off after' : 'took'} ${s.seconds} s in ${s.where}`)]);
  if (flags.length) out.push('', '## Time limits and crashes', '', ...flags);
  if (tunings.length) {
    const commands = tsv(path.join(pod, '.tools', 'times.tsv')).slice(1);
    const minutes = s => (s / 60).toFixed(1);
    out.push('', '## Tunings', '', 'The minutes of the scripts can overlap.', '', '| Started | Minutes | Of the scripts |', '|---|---|---|');
    for (const t of tunings) {
      const kinds = {};
      for (const [started, , seconds, , command] of commands) {
        if (started < t.started || started > (t.ended ?? now())) continue;
        const kind = command.split(' ').slice(0, command.startsWith('sim.sh') ? 2 : 1).join(' ');
        (kinds[kind] ??= { times: 0, seconds: 0 }).times++;
        kinds[kind].seconds += Number(seconds);
      }
      const parts = Object.entries(kinds).sort((a, b) => b[1].seconds - a[1].seconds).map(([k, v]) => `\`${k}\` ${v.times}x ${minutes(v.seconds)}`);
      out.push(`| ${t.started.replace('T', ' ')} | ${t.ended ? minutes((new Date(t.ended) - new Date(t.started)) / 1000) : 'not ended'} | ${parts.join(', ')} |`);
    }
  }
  const file = path.join(folderOf(deck, pod), 'report.md');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, out.join('\n') + '\n');
  return file;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [command, first, ...rest] = process.argv.slice(2);
  const decks = () => first === EVERYONE ? listed() : [first];
  try {
    if (command === 'shared') {
      for (const [name, who] of shared()) console.log([name, ...who.map(({ deck, finding: f }) => `  ${deck} ${f.id}  ${f.status}, ${f.group}: ${told(f)}`)].join('\n'));
    } else if (command === 'list' && first) console.log(list(first, rest[0] === 'all'));
    else if (command === 'unread' && rest.length === 1) console.log(spread(unread(first, rest[0])));
    else if (command === 'add' && rest.length === 3) {
      const added = add(first, rest[0], rest[1], JSON.parse(fs.readFileSync(rest[2], 'utf8')));
      for (const f of added) console.log(`${f.deck} ${f.id}  game ${f.game}, turn ${f.turn}: ${f.what}`);
      console.log(`Added: ${added.length} plays. Still unread in ${first}: ${spread(unread(first, rest[1]))}`);
    } else if (command === 'set' && rest.length > 1) {
      const file = rest[1].includes('=') ? {} : JSON.parse(fs.readFileSync(rest[1], 'utf8'));
      const f = set(first, rest[0], Object.assign(file, Object.fromEntries(rest.slice(rest[1].includes('=') ? 1 : 2).map(a => a.includes('=') ? [a.slice(0, a.indexOf('=')), a.slice(a.indexOf('=') + 1)] : fail(`Expected name=value, got ${a}`)))));
      console.log(`${f.id}: ${f.status}`);
    } else if (command === 'start' && first) console.log(start(first));
    else if (command === 'end' && first) { end(first); console.log('Ended'); } else if (command === 'check' && first) {
      const problems = [...decks().flatMap(d => check(d).map(p => `${d} ${p}`)), ...(first === EVERYONE ? alone() : [])];
      if (problems.length) fail(problems);
      console.log('Complete');
    } else if (command === 'report' && first) for (const d of decks()) console.log(report(d));
    else fail('Usage: list | unread | add | set | shared | start | end | check | report; see the top of findings.mjs');
  } catch (e) {
    console.error(e.message);
    process.exit(1);
  }
}
