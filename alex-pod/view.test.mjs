import assert from 'node:assert/strict';
import test from 'node:test';
import { board, together, view } from './view.mjs';

const position = `p0life=31
p0battlefield=Swamp|Set:TLA|Tapped;Swamp|Set:TLA|Tapped;Mountain|Set:TLA;Grizzly Bears|Set:LEA|SummonSick
p0hand=Shock|Set:M21;Swamp|Set:TLA
p0library=Forest|Set:TLA;Island|Set:TLA
p1life=12
p1battlefield=Swamp|Set:TLA
p1hand=Opt|Set:ELD
# decks=ozai,dina
# cast=0|2|Ozai, the Phoenix King
`;

test('the same names are counted', () => assert.equal(together(['a', 'b', 'a']), '2x a; b'));

test('a board shows our lands by name and the hands of everyone', () => {
  const text = board(position, 'ozai').join('\n');
  assert.match(text, /ozai 31 \| 2x Swamp\(T\); Mountain \| Grizzly Bears 2\/2 \[\(S\)\]/);
  assert.match(text, /HAND Shock; Swamp/);
  assert.match(text, /NEXT Forest; Island/);
  assert.match(text, /dina 12 \| land \|/);
  assert.match(text, /HAND Opt/);
  assert.match(text, /cast=0\|2\|Ozai/);
});

test('our turns are complete, those of the others are short', () => {
  const lines = view(`Turn: Turn 3 (ozai)
Phase: ozai's Main phase, precombat
Land: ozai played Swamp (80)
Damage: Shock (5) deals 2 damage to dina.
Turn: Turn 4 (dina)
Phase: dina's Main phase, precombat
Land: dina played Forest (81)
Add To Stack: dina cast Opt
Damage: Opt (6) deals 1 damage to ozai.`, 'ozai', () => position);
  const text = lines.join('\n');
  assert.match(text, /=== T3 ozai\n[^]*HAND Shock[^]*\[Main 1\]\nLand: ozai played Swamp#80\nDamage: Shock#5 deals 2/);
  assert.doesNotMatch(text, /Forest#81/);
  assert.match(text, /\+ dina cast Opt/);
  assert.match(text, /1 damage to ozai/);
});

test('repeated lines are counted', () => {
  const lines = view('Turn: Turn 3 (ozai)\n' + "Life: You can't lose the game.\n".repeat(5), 'ozai');
  assert.equal(lines.at(-1), '   (4 more times)');
});

test('the lines of who cannot lose the game are left out', () => {
  const line = "Replacement Effect: You can't lose the game and your opponents can't win the game.";
  const lines = view(['Turn: Turn 3 (ozai)', 'Phase: ozai\'s Main phase, precombat', line, 'Land: ozai played Swamp (80)', line, line].join('\n'), 'ozai');
  assert.deepEqual(lines, ['\n=== T3 ozai', '[Main 1]', 'Land: ozai played Swamp#80']);
});
