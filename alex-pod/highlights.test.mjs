import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { beforeEach, test } from 'node:test';
import { add, missing, read } from './highlights.mjs';

let pod;
const story = game => ({ game, story: 'Ozai won with fire.' });
const moment = { game: 0, turn: 5, player: 'ozai', kind: 'combo', happened: 'Everything burned.', why: 'It is his plan.', cards: ['Insurrection'] };

beforeEach(() => {
  pod = fs.mkdtempSync(path.join(os.tmpdir(), 'highlights-'));
  const run = path.join(pod, 'results', 'a');
  fs.mkdirSync(run, { recursive: true });
  fs.writeFileSync(path.join(run, 'settings.txt'), 'pool=custom\n');
  fs.writeFileSync(path.join(run, 'results.tsv'), 'game\tseed\tseats\tend\twinner\tturns\n0\t7\tozai,dina\tWON\tozai\t30\n1\t8\tdina,jace\tWON\tdina\t30\n');
  for (const n of [0, 1]) fs.writeFileSync(path.join(run, `game-${n}.log`), 'ozai cast Insurrection (12)');
});

test('stories and highlights are kept per game, and a game can be written again', () => {
  add('a', '0', 'everyone', { stories: [story(0)], highlights: [{ ...moment, turn: 9 }, moment] }, pod);
  assert.deepEqual(missing('a', pod), [1]);
  add('a', '1', 'everyone', { stories: [story(1)] }, pod);
  assert.deepEqual(read('a', pod)[0].highlights.map(h => h.turn), [5, 9]);
  add('a', '0', 'everyone', { stories: [story(0)], highlights: [moment] }, pod);
  assert.deepEqual(read('a', pod).map(g => g.highlights.length), [1, 0]);
});

test('nothing is written when something is wrong, and every problem is named', () => {
  assert.throws(() => add('a', '0-1', 'everyone', { stories: [story(0)], highlights: [{ ...moment, turn: 31 }, { ...moment, kind: 'nice' }, { ...moment, player: 'jace' },
    { ...moment, cards: ['Insurection'] }, { ...moment, why: '' }] }, pod), e =>
    [/no turn 31/, /kind is nice/, /jace is not in this game/, /no card Insurection/, /why is missing/, /game 1: needs one story/, /5 highlights; keep the best 3/].every(p => p.test(e.message)));
  assert.deepEqual(read('a', pod), []);
});

test('a look at one deck has only its highlights, without stories', () => {
  assert.throws(() => add('a', '0', 'ozai', { stories: [story(0)] }, pod), /needs everyone/);
  assert.throws(() => add('a', '0', 'ozai', { highlights: [{ ...moment, player: 'dina' }] }, pod), /only ozai was read/);
  add('a', '0', 'ozai', { highlights: [moment] }, pod);
  assert.equal(read('a', pod)[0].who, 'ozai');
});
