#!/usr/bin/env node
// The findings of a tuning, in tuning/<deck>-<date>/findings.json. The agent judges the plays; this adds the facts and
// refuses what is incomplete.
//   node findings.mjs new <deck>                            a new tuning; prints its folder
//   node findings.mjs add <folder> <round> <run> <file>     add the plays of a round: a JSON list, all fields below
//   node findings.mjs set <folder> <id> name=value ...      status=, reproduced=yes|no, fix=, decision=, group=, ...
//   node findings.mjs check <folder> [end]                  is everything filled in? With "end": is nothing open? That ends the tuning.
//   node findings.mjs report <folder>                       writes report.md
// A play: game, turn, group, topic, cause, layer, happened, better; when debatable also options (a list) and
// recommendation. Optional: player (another deck than the tuned one), again (the id of an earlier finding that came back).
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const POD = path.dirname(fileURLToPath(import.meta.url));

export const VALUES = {
  group: ['big', 'debatable', 'small'],
  topic: ['goal', 'commander', 'engine', 'attacking', 'blocking', 'turn-order', 'protection', 'wipes', 'removal', 'big-cards',
    'graveyard', 'loose-cards', 'mana', 'mulligan'],
  cause: ['missing-rule', 'wrong-rule', 'rule-ignored', 'forge-bug', 'time-limit'],
  layer: ['forge', 'table', 'card', 'deck'],
  status: ['open', 'fixed', 'not-fixed', 'waiting-for-alex', 'decided'],
  reproduced: ['yes', 'no'],
};
const JUDGED = ['game', 'turn', 'group', 'topic', 'cause', 'layer', 'happened', 'better'];
const ALLOWED = [...JUDGED, 'options', 'recommendation', 'player', 'again'];
const SETTABLE = ['status', 'reproduced', 'fix', 'decision', 'group', 'topic', 'cause', 'layer', 'happened', 'better', 'recommendation'];

const fail = problems => { throw new Error([].concat(problems).join('\n')); };
const text = v => typeof v === 'string' && v.trim() !== '';
const tsv = file => !fs.existsSync(file) ? [] : fs.readFileSync(file, 'utf8').split(/\r?\n/).filter(Boolean).map(l => l.split('\t'));
const now = () => new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 19);

function read(folder) {
  return JSON.parse(fs.readFileSync(path.join(folder, 'findings.json'), 'utf8'));
}
function write(folder, data) {
  data.updated = now();
  fs.writeFileSync(path.join(folder, 'findings.json'), JSON.stringify(data, null, 2) + '\n');
}

export function problemsOf(f, all = []) {
  const name = f.id ?? `game ${f.game}, turn ${f.turn}`;
  const result = [];
  for (const [field, values] of Object.entries(VALUES)) {
    if (f[field] !== undefined && !values.includes(f[field])) result.push(`${name}: ${field} is ${f[field]}; use ${values.join(', ')}`);
  }
  for (const field of JUDGED) {
    if (f[field] === undefined || (['happened', 'better'].includes(field) && !text(f[field]))) result.push(`${name}: ${field} is missing`);
  }
  if (f.group === 'debatable') {
    if (!Array.isArray(f.options) || f.options.length < 2 || !f.options.every(text)) result.push(`${name}: a debatable play needs options, a list of at least two`);
    if (!text(f.recommendation)) result.push(`${name}: a debatable play needs a recommendation`);
    if (f.status === 'fixed' && !text(f.decision)) result.push(`${name}: a debatable play is only changed after a decision of Alex`);
  }
  if (f.status === 'fixed' && !text(f.fix)) result.push(`${name}: fixed, but what is the fix?`);
  if (f.status === 'fixed' && f.group === 'big' && !f.reproduced) result.push(`${name}: fixed, but did the old code repeat it on the position? Set reproduced`);
  if (f.status === 'decided' && !text(f.decision)) result.push(`${name}: decided, but what is the decision?`);
  if (f.again !== undefined && !all.some(o => o.id === f.again)) result.push(`${name}: again names ${f.again}, which does not exist`);
  return result;
}

export function create(deck, pod = POD) {
  if (!fs.existsSync(path.join(pod, 'decks', deck + '.dck'))) fail(`No deck ${deck} in decks/`);
  const folder = path.join(pod, 'tuning', `${deck}-${now().slice(0, 10)}`);
  if (fs.existsSync(path.join(folder, 'findings.json'))) fail(`${folder} exists already`);
  fs.mkdirSync(folder, { recursive: true });
  write(folder, { deck, started: now(), updated: '', rounds: [], findings: [] });
  return folder;
}

export function add(folder, round, run, plays, pod = POD) {
  const data = read(folder);
  const results = path.join(pod, 'results', run);
  if (!fs.existsSync(path.join(results, 'settings.txt'))) fail(`No run ${run} in results/`);
  if (!Array.isArray(plays)) fail('Expected a list of plays');
  const settings = Object.fromEntries(fs.readFileSync(path.join(results, 'settings.txt'), 'utf8').split(/\r?\n/).filter(Boolean).map(l => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1)]));
  const games = new Map(tsv(path.join(results, 'results.tsv')).slice(1).map(g => [Number(g[0]), { seed: Number(g[1]), seats: g[2].split(','), end: g[3], turns: Number(g[5]) }]));
  const problems = [];
  let next = data.findings.filter(f => f.round === round).length;
  const added = plays.map(play => {
    const game = games.get(play.game);
    if (!game) problems.push(`game ${play.game} is not in run ${run}`);
    else if (!Number.isInteger(play.turn) || play.turn < 1 || (game.turns > 0 && play.turn > game.turns)) problems.push(`game ${play.game} has no turn ${play.turn}`);
    else if (play.player && !game.seats.includes(play.player)) problems.push(`${play.player} is not in game ${play.game}`);
    for (const field of Object.keys(play)) if (!ALLOWED.includes(field)) problems.push(`game ${play.game}, turn ${play.turn}: unknown field ${field}`);
    const position = path.join(results, 'positions', `game-${play.game}`, `turn-${play.turn}.txt`);
    if (game && !fs.existsSync(position)) problems.push(`game ${play.game}, turn ${play.turn}: no saved position; play rounds with positions=yes`);
    const finding = { id: `r${round}-${++next}`, round, run, ...play, player: play.player ?? data.deck, seed: game?.seed, seats: game?.seats,
      status: play.group === 'debatable' ? 'waiting-for-alex' : 'open' };
    problems.push(...problemsOf(finding, data.findings));
    return finding;
  });
  if (problems.length) fail(problems);
  if (!data.rounds.some(r => r.round === round && r.run === run)) {
    data.rounds.push({ round, run, code: settings.code, games: games.size,
      stopped: [...games].filter(([, g]) => g.end === 'UNFINISHED').map(([n]) => n),
      crashed: [...games].filter(([, g]) => g.end === 'CRASHED').map(([n]) => n),
      slowDecisions: tsv(path.join(results, 'slow-decisions.tsv')).map(s => ({ game: Number(s[0]), turn: Number(s[1]), player: s[2], seconds: Number(s[3]), cutOff: s[4] === 'cut-off', where: s[5] })) });
  }
  data.findings.push(...added);
  write(folder, data);
  return added;
}

export function set(folder, id, changes, pod = POD) {
  const data = read(folder);
  const f = data.findings.find(o => o.id === id) ?? fail(`No finding ${id}`);
  for (const field of Object.keys(changes)) if (!SETTABLE.includes(field)) fail(`${field} cannot be set; use ${SETTABLE.join(', ')}`);
  Object.assign(f, changes);
  const problems = problemsOf(f, data.findings);
  if (problems.length) fail(problems);
  if (f.reproduced === 'yes') {
    // results/ is not in git, and later rounds check the fix again on this position
    const kept = path.join(folder, 'positions', id + '.txt');
    if (!fs.existsSync(kept)) {
      fs.mkdirSync(path.dirname(kept), { recursive: true });
      fs.copyFileSync(path.join(pod, 'results', f.run, 'positions', `game-${f.game}`, `turn-${f.turn}.txt`), kept);
    }
  }
  write(folder, data);
  return f;
}

export function check(folder, atEnd = false) {
  const data = read(folder);
  const problems = data.findings.flatMap(f => problemsOf(f, data.findings));
  if (atEnd) problems.push(...data.findings.filter(f => f.status === 'open').map(f => `${f.id} is still open`));
  if (atEnd && !problems.length) write(folder, data); // the end of the tuning, for its times
  return problems;
}

export function report(folder, pod = POD) {
  const { deck, started, updated, rounds, findings } = read(folder);
  const line = f => `- **${f.id}** (game ${f.game}, turn ${f.turn}${f.player === deck ? '' : ', ' + f.player}; ${f.topic}, ${f.cause}, ${f.layer})${f.again ? `, again ${f.again}` : ''}: ${f.happened} Better: ${f.better}`;
  const part = (title, list, more = () => []) => list.length === 0 ? [] : ['', `## ${title}`, '', ...list.flatMap(f => [line(f), ...more(f).map(m => '  - ' + m)])];
  const count = (r, group) => findings.filter(f => f.round === r && f.group === group).length;
  const numbers = [...new Set(rounds.map(r => r.round))].sort((a, b) => a - b);
  const out = [`# Tuning of ${deck}`, '', `${started.replace('T', ' ')} to ${updated.replace('T', ' ')}`, '',
    '| Round | Games | Big | Debatable | Small |', '|---|---|---|---|---|',
    ...numbers.map(n => `| ${n} | ${rounds.filter(r => r.round === n).reduce((s, r) => s + r.games, 0)} | ${count(n, 'big')} | ${count(n, 'debatable')} | ${count(n, 'small')} |`)];
  out.push(...part('Waiting for Alex', findings.filter(f => f.status === 'waiting-for-alex'), f => [...(f.options ?? []).map((o, i) => `Option ${i + 1}: ${o}`), ...(f.recommendation ? [`Recommended: ${f.recommendation}`] : [])]));
  out.push(...part('Not fixed', findings.filter(f => f.status === 'not-fixed' || f.status === 'open'), f => f.fix ? [`Tried: ${f.fix}`] : []));
  out.push(...part('Fixed', findings.filter(f => f.status === 'fixed'), f => [`Fix: ${f.fix}${f.reproduced === 'no' ? ' (the mistake did not come back on the position; the full game was replayed)' : ''}`]));
  out.push(...part('Decided', findings.filter(f => f.status === 'decided'), f => [`Decision: ${f.decision}`]));
  const flags = rounds.flatMap(r => [
    ...(r.stopped.length ? [`- Round ${r.round}: stopped at the time limit: game ${r.stopped.join(', ')}`] : []),
    ...(r.crashed.length ? [`- Round ${r.round}: crashed: game ${r.crashed.join(', ')}`] : []),
    ...r.slowDecisions.map(s => `- Round ${r.round}: game ${s.game}, turn ${s.turn}, ${s.player} ${s.cutOff ? 'was cut off after' : 'took'} ${s.seconds} s in ${s.where}`)]);
  if (flags.length) out.push('', '## Time limits and crashes', '', ...flags);
  const kinds = {};
  for (const [start, , seconds, , command] of tsv(path.join(pod, '.tools', 'times.tsv')).slice(1)) {
    if (start < started || start > updated) continue;
    const kind = command.split(' ').slice(0, command.startsWith('sim.sh') ? 2 : 1).join(' ');
    (kinds[kind] ??= { times: 0, seconds: 0 }).times++;
    kinds[kind].seconds += Number(seconds);
  }
  const minutes = s => (s / 60).toFixed(1);
  if (Object.keys(kinds).length) {
    out.push('', '## Time', '', `${minutes((new Date(updated) - new Date(started)) / 1000)} minutes from start to end. Of the scripts, which can overlap:`, '',
      '| Command | Times | Minutes |', '|---|---|---|', ...Object.entries(kinds).sort((a, b) => b[1].seconds - a[1].seconds).map(([k, v]) => `| \`${k}\` | ${v.times} | ${minutes(v.seconds)} |`));
  }
  const result = out.join('\n') + '\n';
  fs.writeFileSync(path.join(folder, 'report.md'), result);
  return result;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [command, folder, ...rest] = process.argv.slice(2);
  try {
    if (command === 'new' && folder) console.log(create(folder));
    else if (command === 'add' && rest.length === 3) {
      if (!/^[1-9]$/.test(rest[0])) fail('The round is a number');
      for (const f of add(folder, Number(rest[0]), rest[1], JSON.parse(fs.readFileSync(rest[2], 'utf8')))) console.log(`${f.id}  game ${f.game}, turn ${f.turn}: ${f.group}, ${f.topic}`);
    } else if (command === 'set' && rest.length > 1) {
      const f = set(folder, rest[0], Object.fromEntries(rest.slice(1).map(a => a.includes('=') ? [a.slice(0, a.indexOf('=')), a.slice(a.indexOf('=') + 1)] : fail(`Expected name=value, got ${a}`))));
      console.log(`${f.id}: ${f.status}`);
    } else if (command === 'check' && folder) {
      const problems = check(folder, rest[0] === 'end');
      if (problems.length) fail(problems);
      console.log('Complete');
    } else if (command === 'report' && folder) console.log(report(folder));
    else fail('Usage: new | add | set | check | report; see the top of findings.mjs');
  } catch (e) {
    console.error(e.message);
    process.exit(1);
  }
}
