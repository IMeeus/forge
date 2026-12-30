import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { beforeEach, test } from 'node:test';
import { add, check, create, report, set } from './findings.mjs';

let pod, folder;
const play = { game: 0, turn: 5, group: 'big', topic: 'attacking', cause: 'missing-rule', layer: 'deck', happened: 'He stayed home.', better: 'Attack.' };
const debatable = { ...play, turn: 6, group: 'debatable', options: ['Wait', 'Cast it'], recommendation: 'Wait' };

beforeEach(() => {
  pod = fs.mkdtempSync(path.join(os.tmpdir(), 'findings-'));
  const file = (name, content) => { fs.mkdirSync(path.dirname(path.join(pod, name)), { recursive: true }); fs.writeFileSync(path.join(pod, name), content); };
  file('decks/ozai.dck', '');
  file('results/r/settings.txt', 'code=abc\npool=custom\n');
  file('results/r/results.tsv', 'game\tseed\tseats\tend\twinner\tturns\trounds\tmillis\tbehavior-failures\n0\t7\tozai,dina,jace,thanos\tWON\tozai\t30\t8\t1000\t0\n1\t8\tozai,dina,jace,thanos\tUNFINISHED\t\t0\t0\t300000\t0\n');
  file('results/r/slow-decisions.tsv', '1\t12\tdina\t60\tcut-off\tCardBehavior.judgeDeluge\n');
  for (const turn of [5, 6]) file(`results/r/positions/game-0/turn-${turn}.txt`, 'turn=' + turn);
  folder = create('ozai', pod);
});

test('the facts are added to the judgment', () => {
  const [big, open] = add(folder, 1, 'r', [play, debatable], pod);
  assert.equal(big.id, 'r1-1');
  assert.equal(big.seed, 7);
  assert.equal(big.status, 'open');
  assert.equal(open.status, 'waiting-for-alex');
  const { rounds } = JSON.parse(fs.readFileSync(path.join(folder, 'findings.json')));
  assert.deepEqual(rounds[0].stopped, [1]);
  assert.equal(rounds[0].slowDecisions[0].cutOff, true);
  assert.equal(rounds[0].code, 'abc');
});

test('nothing is written when one play is wrong, and every problem is named', () => {
  assert.throws(() => add(folder, 1, 'r', [play, { ...play, group: 'clear' }, { ...play, turn: 31 }, { ...debatable, options: [] }, { ...play, better: '' }], pod), e =>
    /group is clear/.test(e.message) && /no turn 31/.test(e.message) && /needs options/.test(e.message) && /better is missing/.test(e.message));
  assert.equal(JSON.parse(fs.readFileSync(path.join(folder, 'findings.json'))).findings.length, 0);
});

test('fixed needs a fix and a repeated mistake, and keeps the position', () => {
  add(folder, 1, 'r', [play, debatable], pod);
  assert.throws(() => set(folder, 'r1-1', { status: 'fixed' }, pod), /what is the fix[^]*did the old code/);
  set(folder, 'r1-1', { status: 'fixed', reproduced: 'yes', fix: 'Attacks when nobody can block.' }, pod);
  assert.equal(fs.readFileSync(path.join(folder, 'positions/r1-1.txt'), 'utf8'), 'turn=5');
  assert.throws(() => set(folder, 'r1-2', { status: 'fixed', fix: 'x' }, pod), /decision of Alex/);
});

test('a tuning ends without open findings, and the report shows what waits', () => {
  add(folder, 1, 'r', [play, debatable], pod);
  assert.deepEqual(check(folder), []);
  assert.deepEqual(check(folder, true), ['r1-1 is still open']);
  set(folder, 'r1-1', { status: 'not-fixed', fix: 'A higher limit.' }, pod);
  assert.deepEqual(check(folder, true), []);
  const text = report(folder, pod);
  for (const part of ['| 1 | 2 | 1 | 1 | 0 |', '## Waiting for Alex', 'Option 2: Cast it', '## Not fixed', 'Tried: A higher limit.', 'stopped at the time limit: game 1', 'cut off after 60 s']) assert.ok(text.includes(part), part);
});
