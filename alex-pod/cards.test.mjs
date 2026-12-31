import test from 'node:test';
import assert from 'node:assert/strict';
import { compare, describe, parseDeck } from './cards.mjs';

const deck = (commander, ...cards) => parseDeck(`[metadata]\nName=x\n[Commander]\n1 ${commander}\n[Main]\n${cards.join('\n')}\n`);

test('a deck is its commander and the counts of all its cards', () => {
  const d = deck('Ashling, the Limitless', '8 Forest', '1 Sol Ring');
  assert.deepEqual(d.commanders, ['Ashling, the Limitless']);
  assert.equal(d.cards.get('Forest'), 8);
  assert.equal(d.cards.size, 3);
});

test('the same cards under another commander are recognized', () => {
  const c = compare(deck('Mass of Mysteries', '1 Ashling, the Limitless', '8 Forest'), deck('Ashling, the Limitless', '1 Mass of Mysteries', '8 Forest'));
  assert.equal(c.same, 10);
  assert.equal(c.sameCommander, false);
  assert.deepEqual([c.onlyA, c.onlyB], [[], []]);
});

test('what only one deck has is named, with how many more', () => {
  const c = compare(deck('Terra', '4 Plains', '1 Anger'), deck('Terra', '2 Plains', '1 Overkill'));
  assert.equal(c.sameCommander, true);
  assert.equal(c.same, 3);
  assert.deepEqual([c.onlyA, c.onlyB], [['2 Plains', 'Anger'], ['Overkill']]);
});

test('a card shows every face, and that the AI never plays it', () => {
  const text = describe('Name:A\nManaCost:1 W\nTypes:Creature\nPT:1/1\nOracle:Front.\nAI:RemoveDeck:All\n\nALTERNATE\n\nName:B\nManaCost:no cost\nTypes:Creature\nPT:2/2\nOracle:Back.\n');
  assert.match(text, /^A \| 1 W \| Creature 1\/1 \| Front\.\n {4}\/\/ B \| no cost \| Creature 2\/2 \| Back\./);
  assert.match(text, /never plays/);
});
