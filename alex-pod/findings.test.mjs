import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { beforeEach, test } from 'node:test';
import { add, alone, check, end, list, numbersOf, read, report, set, shared, start, unread } from './findings.mjs';

let pod;
const play = { game: 0, turn: 5, group: 'big', topic: 'attacking', cause: 'missing-rule', layer: 'deck', happened: 'He stayed home.', better: 'Attack.' };
const option = (o, gains = 'Safety.', risks = 'A slow game.') => ({ option: o, gains, risks });
const forAlex = { situation: 'He had 8 mana.', choice: 'He waited.', result: 'He lost.', options: [option('Wait.'), option('Cast it.')], recommendation: 'Wait' };
const { happened, better, ...rest } = play;
const debatable = { ...rest, turn: 6, group: 'debatable', ...forAlex };
const kept = (deck, id) => fs.readFileSync(path.join(pod, 'tuning', deck, 'positions', id + '.txt'), 'utf8');
const find = (deck, id) => read(deck, pod).findings.find(f => f.id === id);

beforeEach(() => {
  pod = fs.mkdtempSync(path.join(os.tmpdir(), 'findings-'));
  const file = (name, content) => { fs.mkdirSync(path.dirname(path.join(pod, name)), { recursive: true }); fs.writeFileSync(path.join(pod, name), content); };
  for (const deck of ['ozai', 'dina', 'jace', 'thanos', 'sauron']) file(`decks/${deck}.dck`, '');
  for (const run of ['a', 'b']) {
    file(`results/${run}/settings.txt`, `code=code-${run}\npool=custom\n`);
    file(`results/${run}/results.tsv`, 'game\tseed\tseats\tend\twinner\tturns\trounds\tmillis\tbehavior-failures\n'
      + '0\t7\tozai,dina,jace,thanos\tWON\tozai\t30\t8\t1000\t0\n1\t8\tozai,dina,jace,sauron\tUNFINISHED\t\t0\t0\t300000\t0\n2\t9\tdina,jace,thanos,sauron\tWON\tdina\t30\t8\t1000\t0\n');
    file(`results/${run}/slow-decisions.tsv`, '1\t12\tdina\t60\tcut-off\tCardBehavior.judgeDeluge\n');
    for (const game of [0, 1, 2]) for (const turn of [5, 6]) file(`results/${run}/positions/game-${game}/turn-${turn}.txt`, `${run} ${game}:${turn}`);
  }
});

test('the facts are added to the judgment, and every position is kept', () => {
  add('a', '0-1', 'ozai', [play, debatable], pod);
  const { looks, findings: [big, waiting] } = read('ozai', pod);
  assert.equal(big.id, 'r1-1');
  assert.equal(big.seed, 7);
  assert.equal(big.status, 'open');
  assert.equal(waiting.status, 'waiting-for-alex');
  assert.equal(kept('ozai', 'r1-2'), 'a 0:6');
  assert.deepEqual(looks[0].games, [0, 1]);
  assert.deepEqual(looks[0].stopped, [1]);
  assert.equal(looks[0].slowDecisions[0].cutOff, true);
  assert.equal(looks[0].code, 'code-a');
});

test('nothing is written when one play is wrong, and every problem is named', () => {
  assert.throws(() => add('a', '0', 'ozai', [play, { ...play, group: 'clear' }, { ...play, turn: 31 }, { ...debatable, options: [] }, { ...play, better: '' },
    { ...play, game: 1 }, { ...play, player: 'sauron' }, { game: 0, turn: 5, again: 'r9-9' }], pod), e =>
    [/group is clear/, /no turn 31/, /needs options/, /better is missing/, /game 1 is not one of/, /sauron is not in game 0/, /r9-9, which is not in the list/].every(p => p.test(e.message)));
  assert.equal(fs.existsSync(path.join(pod, 'tuning')), false);
});

test('a look goes on with the games that were not read yet', () => {
  assert.deepEqual(unread('a', 'ozai', pod), [0, 1]);
  add('a', '0', 'ozai', [play], pod);
  assert.deepEqual(unread('a', 'ozai', pod), [1]);
  assert.deepEqual(unread('a', 'everyone', pod), [0, 1, 2]);
  assert.throws(() => add('a', '0', 'ozai', [], pod), /already added/);
  assert.throws(() => add('a', '2', 'ozai', [], pod), /ozai is not in game 2/);
  assert.throws(() => add('a', '3', 'ozai', [], pod), /not finished/);
  add('a', '1', 'ozai', [{ ...play, game: 1 }], pod);
  assert.equal(read('ozai', pod).looks.length, 1);
  assert.equal(find('ozai', 'r1-2').game, 1);
  assert.deepEqual(numbersOf('1,3-5'), [1, 3, 4, 5]);
});

test('reading everyone fills the list of whoever made the play', () => {
  assert.throws(() => add('a', '0-2', 'everyone', [play], pod), /player is missing/);
  add('a', '0-2', 'everyone', [{ ...play, player: 'jace' }, { ...play, player: 'dina', game: 2 }], pod);
  assert.equal(find('jace', 'r1-1').happened, 'He stayed home.');
  assert.equal(find('dina', 'r1-1').game, 2);
  assert.deepEqual(read('thanos', pod).looks[0].games, [0, 2]);
  assert.deepEqual(read('ozai', pod).findings, []);
  assert.deepEqual(unread('a', 'everyone', pod), []);
});

test('a mistake noticed of another deck does not count as reading that deck', () => {
  add('a', '0', 'ozai', [{ ...play, player: 'jace' }], pod);
  assert.deepEqual(read('jace', pod).looks[0].games, []);
  assert.deepEqual(unread('a', 'jace', pod), [0, 1, 2]);
  assert.match(list('jace', false, pod), /1 open, .*none of its games were read/);
});

test('a play seen again is counted, and opens what was closed with its new position', () => {
  add('a', '0-1', 'ozai', [{ ...play, also: ['1:6'] }, debatable], pod);
  assert.match(list('ozai', false, pod), /r1-1 {2}open, big, 2 times in 2 games/);
  set('ozai', 'r1-1', { status: 'fixed', reproduced: 'yes', fix: 'Attacks when nobody can block.' }, pod);
  add('b', '0-1', 'ozai', [{ game: 1, turn: 6, again: 'r1-1', happened: 'With a blocker.' }, { game: 0, turn: 5, again: 'r1-2' }], pod);
  const f = find('ozai', 'r1-1');
  assert.equal(f.status, 'open');
  assert.equal(f.reproduced, undefined);
  assert.equal(f.seen.length, 2);
  assert.equal(kept('ozai', 'r1-1-3'), 'b 1:6');
  assert.equal(kept('ozai', 'r1-1'), 'a 0:5');
  assert.equal(find('ozai', 'r1-2').status, 'waiting-for-alex');
  assert.equal(find('ozai', 'r1-2').seen.length, 1);
});

test('each status needs its reason', () => {
  add('a', '0', 'ozai', [play, debatable], pod);
  assert.throws(() => set('ozai', 'r1-1', { status: 'fixed' }, pod), /fix is empty[^]*did the old code/);
  assert.throws(() => set('ozai', 'r1-1', { status: 'solved' }, pod), /reproduced=no/);
  assert.throws(() => set('ozai', 'r1-2', { status: 'open' }, pod), /decision of Alex/);
  set('ozai', 'r1-1', { status: 'solved', reproduced: 'no' }, pod);
  set('ozai', 'r1-2', { status: 'open', decision: 'Cast it' }, pod);
  assert.deepEqual(check('ozai', pod), []);
});

test('a mistake whose fix is not ours to decide can be handed to Alex', () => {
  add('a', '0', 'ozai', [play], pod);
  assert.throws(() => set('ozai', 'r1-1', { status: 'waiting-for-alex' }, pod), /situation is missing[^]*needs options[^]*needs a recommendation/);
  set('ozai', 'r1-1', { status: 'waiting-for-alex', ...forAlex }, pod);
  assert.equal(find('ozai', 'r1-1').happened, undefined);
  assert.match(list('ozai', false, pod), /He waited\. He lost\.[^]*Option 2: Cast it\. Gains: Safety\. Risks: A slow game\./);
  set('ozai', 'r1-1', { status: 'open', decision: 'Change it' }, pod);
});

test('a play for Alex says what each option gains and risks', () => {
  assert.throws(() => add('a', '0', 'ozai', [{ ...debatable, options: ['Wait', 'Cast it'] }], pod), /each with option, gains, risks/);
  assert.throws(() => add('a', '0', 'ozai', [{ ...debatable, happened: 'He waited.' }], pod), /in place of happened/);
});

test('a mistake that several decks make has one name', () => {
  const named = { ...play, layer: 'table', shared: 'attacks-who-cannot-lose' };
  assert.throws(() => add('a', '0', 'ozai', [{ ...named, layer: 'deck' }, { ...named, shared: 'Oops' }], pod), /not of layer deck[^]*shared is a few words/);
  add('a', '0', 'ozai', [named], pod);
  assert.match(alone(pod)[0], /ozai r1-1: no other deck/);
  add('a', '0', 'jace', [named], pod);
  assert.deepEqual(alone(pod), []);
  assert.deepEqual(shared(pod).get('attacks-who-cannot-lose').map(w => w.deck), ['jace', 'ozai']);
  set('ozai', 'r1-1', { shared: '' }, pod);
  assert.equal(find('ozai', 'r1-1').shared, undefined);
});

test('a tuning may end with open findings, and the report shows them', () => {
  assert.match(start('ozai', pod), /has begun/);
  assert.match(start('ozai', pod), /goes on/);
  add('a', '0-1', 'ozai', [play, debatable, { ...play, turn: 6, happened: 'Too late.' }], pod);
  set('ozai', 'r1-3', { status: 'not-fixed', fix: 'A higher limit.' }, pod);
  end('ozai', pod);
  assert.throws(() => end('ozai', pod), /No tuning/);
  const text = fs.readFileSync(report('ozai', pod), 'utf8');
  for (const part of ['| code-a | 2 | 2 | 1 | 0 |', '## Waiting for Alex', '  - Choice: He waited.', 'Option 2: Cast it.', '## Open', '## Not fixed', 'Why: A higher limit.', 'stopped at the time limit: game 1', 'cut off after 60 s', '## Tunings']) assert.ok(text.includes(part), part);
});
