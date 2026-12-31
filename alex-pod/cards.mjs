#!/usr/bin/env node
// The cards of a deck as Forge knows them, and the decks that look like it. For importing a deck and for getting to know one.
//   node cards.mjs <deck>                    the text of every card, commander first; basic lands are only counted
//   node cards.mjs <deck> without=<other>    only the cards that the other deck doesn't have, and the commander
//   node cards.mjs compare <deck>            the decks with the same commander or mostly the same cards, and what differs
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const POD = path.dirname(fileURLToPath(import.meta.url));
const SCRIPTS = path.join(POD, '..', 'forge-gui', 'res', 'cardsfolder');
const BASICS = new Set(['Plains', 'Island', 'Swamp', 'Mountain', 'Forest', 'Wastes']);
/** From this share of the same cards on, a deck is worth naming. */
const ALIKE = 0.5;

/** The commanders and all cards with their counts, from the text of a .dck file. */
export function parseDeck(text) {
  const deck = { commanders: [], cards: new Map() };
  let section = '';
  for (const line of text.split(/\r?\n/)) {
    const card = /^(\d+) (.+)$/.exec(line.trim());
    if (/^\[.*\]$/.test(line.trim())) section = line.trim();
    else if (card && section !== '[metadata]') {
      if (section === '[Commander]') deck.commanders.push(card[2]);
      deck.cards.set(card[2], (deck.cards.get(card[2]) ?? 0) + Number(card[1]));
    }
  }
  return deck;
}

/** How many cards two decks share, and which ones only one of them has. */
export function compare(a, b) {
  let same = 0;
  for (const [name, n] of a.cards) same += Math.min(n, b.cards.get(name) ?? 0);
  const only = (x, y) => [...x.cards].filter(([name, n]) => n > (y.cards.get(name) ?? 0)).map(([name, n]) => {
    const more = n - (y.cards.get(name) ?? 0);
    return more > 1 ? `${more} ${name}` : name;
  });
  return { same, sameCommander: a.commanders.length > 0 && a.commanders.slice().sort().join() === b.commanders.slice().sort().join(), onlyA: only(a, b), onlyB: only(b, a) };
}

/** One line for a card: every face with its cost, type, size and text. */
export function describe(script) {
  return script.split(/^ALTERNATE\s*$/m).filter(face => /^Name:/m.test(face)).map(face => {
    const field = name => new RegExp(`^${name}:(.*)$`, 'm').exec(face)?.[1].trim();
    return [field('Name'), field('ManaCost') ?? '', [field('Types'), field('PT'), field('Loyalty')].filter(Boolean).join(' '), field('Oracle') ?? ''].join(' | ');
  }).join('\n    // ') + (/AI:RemoveDeck:All/.test(script) ? '\n    (Forge\'s AI never plays this by itself)' : '');
}

const fail = message => { throw new Error(message); };
const load = deck => {
  const file = path.join(POD, 'decks', deck + '.dck');
  return fs.existsSync(file) ? parseDeck(fs.readFileSync(file, 'utf8')) : fail(`No deck ${deck} in decks/`);
};

const plain = name => name.normalize('NFD').replace(/[^A-Za-z0-9]/g, '').toLowerCase();

/** The script of each card. A file is named after its card, so only files with such a name are read; all of them when that finds nothing. */
function scripts(names) {
  const files = fs.readdirSync(SCRIPTS, { recursive: true }).filter(f => f.endsWith('.txt')).map(f => ({ file: f, name: plain(path.basename(f, '.txt')) }));
  const found = new Map();
  for (const name of names) {
    const front = name.split(' // ')[0];
    const has = ({ file }) => {
      const text = fs.readFileSync(path.join(SCRIPTS, file), 'utf8');
      if (!text.split(/\r?\n/).includes(`Name:${front}`)) return false;
      found.set(name, text);
      return true;
    };
    if (!files.filter(f => f.name.startsWith(plain(front))).some(has)) files.some(has);
  }
  return found;
}

function main(args) {
  if (args[0] === 'compare' && args[1]) {
    const deck = load(args[1]);
    let found = false;
    for (const other of fs.readdirSync(path.join(POD, 'decks')).filter(f => f.endsWith('.dck')).map(f => f.slice(0, -4)).sort()) {
      if (other === args[1]) continue;
      const c = compare(deck, load(other));
      if (!c.sameCommander && c.same < ALIKE * 100) continue;
      found = true;
      console.log(`${other}: ${c.sameCommander ? 'the same commander' : `another commander, ${load(other).commanders.join(' + ')}`}, ${c.same} of 100 cards the same`);
      console.log(`  only in ${args[1]}: ${c.onlyA.join('; ') || 'nothing'}\n  only in ${other}: ${c.onlyB.join('; ') || 'nothing'}`);
    }
    if (!found) console.log('No deck with the same commander or half of the same cards');
    return;
  }
  if (!args[0] || args[0] === 'compare') fail('Usage: node cards.mjs <deck> [without=<other>]  or  node cards.mjs compare <deck>');
  const deck = load(args[0]);
  const without = args.find(a => a.startsWith('without='))?.slice(8);
  const known = without ? load(without).cards : new Map();
  const names = [...deck.commanders, ...[...deck.cards.keys()].filter(n => !deck.commanders.includes(n) && !known.has(n)).sort()];
  const byName = scripts(names.filter(n => !BASICS.has(n)));
  for (const name of names) {
    if (BASICS.has(name)) console.log(`${deck.cards.get(name)} ${name}`);
    else console.log((deck.commanders.includes(name) ? 'COMMANDER ' : '') + (byName.has(name) ? describe(byName.get(name)) : `${name}: NOT FOUND`));
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try { main(process.argv.slice(2)); } catch (e) { console.error(e.message); process.exit(1); }
}
