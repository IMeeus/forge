#!/usr/bin/env node
// Shows a game log compactly, to judge how one deck plays: at each of its turns the hands and the board, then what happened.
//   node view.mjs <run> <game> <deck>            the whole game
//   node view.mjs <run> <game>:<turn> <deck>     one turn; with several, 4:23,4:24
//   ... new                                      those turns as sim.sh turn played them again (turns/ in the run)
//   node view.mjs <run> kept[:r1-4,r2-2] <deck>  the kept positions that sim.sh turn from= played, or only these; without hands and board
// Hands and boards need a run with positions=yes. NEXT is the top of the library. (T) is tapped, (S) summoning sick.
// Left out: what only concerns the other players, and repeated lines. When in doubt, read the log itself.
import fs from 'node:fs';
import path from 'node:path';

const pod = import.meta.dirname;
const cardsFolder = path.join(pod, '../forge-gui/res/cardsfolder');

/** The same names together: "3x Mountain; Swamp". */
export function together(list) {
  const counts = new Map();
  for (const x of list) counts.set(x, (counts.get(x) || 0) + 1);
  return [...counts].map(([name, n]) => (n > 1 ? `${n}x ${name}` : name)).join('; ');
}

const folders = new Map(), cards = new Map();
/** Type and power/toughness from the card's script, which is named after the card; empty when it isn't found. */
function card(name) {
  if (cards.has(name)) return cards.get(name);
  const file = name.normalize('NFD').toLowerCase().replace(/[^a-z0-9 -]/g, '').replace(/[ -]+/g, '_');
  const folder = path.join(cardsFolder, file[0] || '_');
  if (!folders.has(folder)) folders.set(folder, fs.existsSync(folder) ? fs.readdirSync(folder) : []);
  const found = folders.get(folder).find(f => f === file + '.txt') || folders.get(folder).find(f => f.startsWith(file + '_'));
  const text = found ? fs.readFileSync(path.join(folder, found), 'utf8') : '';
  const line = key => (text.match(new RegExp(`^${key}:(.*?)\\r?$`, 'm')) || ['', ''])[1];
  const result = { types: line('Types'), size: line('PT') };
  cards.set(name, result);
  return result;
}

/** Life, lands, board and hand of everyone at the start of a turn. */
export function board(text, deck) {
  const values = {}, ours = [];
  for (const line of text.split(/\r?\n/)) {
    if (/^# (cast|damage|missing|monarch)=/.test(line)) ours.push(line.slice(2));
    const i = line.indexOf('=');
    if (i > 0 && !line.startsWith('#')) values[line.slice(0, i)] = line.slice(i + 1);
  }
  const names = text.match(/^# decks=(.*?)\r?$/m)[1].split(',');
  const list = (i, zone) => (values[`p${i}${zone}`] || '').split(';').filter(Boolean);
  const plain = (i, zone) => list(i, zone).map(c => c.split('|')[0]);
  const out = [];
  names.forEach((name, i) => {
    const mine = name === deck, lands = [], others = [];
    for (const text of list(i, 'battlefield')) {
      const [full, ...rest] = text.split('|');
      const token = /^t:/i.test(full);
      const title = token ? full.split(',').slice(0, 3).join(',') : full;
      const { types, size } = token ? { types: '', size: '' } : card(full);
      const state = rest.filter(x => !/^(Set|Art|Id|Owner|Collector|NoSet|IsRingBearer)/.test(x))
        .map(x => ({ Tapped: '(T)', SummonSick: '(S)' }[x] || x)).join('|');
      if (types.includes('Land') && !types.includes('Creature')) lands.push((mine ? title : 'land') + (state.includes('(T)') ? '(T)' : ''));
      else others.push(title + (size ? ` ${size}` : '') + (state ? ` [${state}]` : ''));
    }
    out.push(`  ${name} ${values[`p${i}life`]} | ${together(lands)}${values[`p${i}manapool`] ? ' POOL ' + values[`p${i}manapool`] : ''} | ${together(others)}`);
    out.push(`    HAND ${plain(i, 'hand').join('; ')}`);
    if (mine) out.push(`    GRAVEYARD ${plain(i, 'graveyard').join('; ')} | EXILE ${plain(i, 'exile').join('; ')} | NEXT ${plain(i, 'library').slice(0, 3).join('; ')}`);
  });
  return [`  ${ours.join('  ')}`, ...out];
}

const STEPS = { 'Main phase, precombat': 'Main 1', 'Main phase, postcombat': 'Main 2', 'Beginning of Combat': 'Combat' };

/** The lines of a log worth reading for this deck. position(turn) gives the text of a saved position, or nothing. */
export function view(log, deck, position = () => '') {
  const out = [];
  let step = '', said = true, whose = '', mana = [], died = [], last = '', repeats = 0;
  const say = line => {
    if (line === last) { repeats++; return; }
    if (repeats) out.push(`   (${repeats} more times)`);
    repeats = 0; last = line; out.push(line);
  };
  const flush = () => {
    if (mana.length) say('   mana: ' + together(mana));
    if (died.length) say('   to the graveyard: ' + together(died));
    mana = []; died = [];
  };
  for (let l of log.split(/\r?\n/)) {
    if (!l) continue;
    const mine = whose === deck, about = l.includes(deck);
    let m;
    if ((m = l.match(/^Turn: Turn (\d+) \((.*)\)/))) {
      flush();
      whose = m[2]; step = ''; said = true;
      say(`\n=== T${m[1]} ${whose}`);
      const text = whose === deck ? position(Number(m[1])) : '';
      if (text) board(text, deck).forEach(say);
      continue;
    }
    if ((m = l.match(/^Phase: .*?(?:'s|') (.*?)( [Ss]tep)?$/))) { step = STEPS[m[1]] || m[1]; said = false; continue; }
    if (l.startsWith('Mana:')) {
      if (mine || about) mana.push(l.replace('Mana: ', '').replace(/ \(\d+\)/, '').replace(/ - .*?Add/, ' ').slice(0, 40));
      continue;
    }
    if (/^Mulligan/.test(l) || /If you would lose unspent mana/.test(l)) continue;
    if (!mine && !about) { // the others among themselves: what they cast, who they attack, what dies
      if (/^(Damage|Land|Replacement)/.test(l) || /^Add To Stack: .* triggered/.test(l) || /^Resolve Stack: (When|At )/.test(l)) continue;
      if (/^Zone Change: .*Graveyard from Battlefield/.test(l)) { died.push(l.slice(13).replace(/ \(\d+\) .*/, '')); continue; }
      if (/^Resolve Stack/.test(l)) l = l.slice(0, 120);
    }
    if (/^Replacement Effect:.*(enters tapped|reveal|choose a color|can't lose the game)/.test(l)) continue;
    flush();
    if (!said) { say(`[${step}]`); said = true; }
    l = l.replace(/ \[(Card|Phase|Zone Changer|Attacker|Damage Source|Number Attackers|Attackers|Damaged)[^]*\]$/, '')
      .replace('Add To Stack: ', '+ ').replace('Resolve Stack: ', '= ').replace('Zone Change: ', '').replace('Life: Life:', 'Life:')
      .replace(/ \((\d+)\)/g, '#$1');
    say(l.length > 330 ? l.slice(0, 330) + '…' : l);
  }
  flush();
  if (repeats) out.push(`   (${repeats} more times)`);
  return out;
}

if (process.argv[1] && fs.realpathSync(process.argv[1]) === fs.realpathSync(import.meta.filename)) {
  const [run, which, deck, played] = process.argv.slice(2);
  const folder = path.join(pod, 'results', run || '');
  if (!deck || (played && played !== 'new') || !fs.existsSync(folder)) {
    console.error('node view.mjs <run> <game>[:<turn>,...]|kept[:<id>,...] <deck> [new]');
    process.exit(1);
  }
  const read = file => (fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '');
  const need = file => { if (!fs.existsSync(file)) { console.error('No ' + file); process.exit(1); } return read(file); };
  const position = game => turn => read(path.join(folder, `positions/game-${game}/turn-${turn}.txt`));
  if (/^kept(:|$)/.test(which)) {
    const kept = path.join(folder, 'turns/kept');
    if (!fs.existsSync(kept)) { console.error('No ' + kept); process.exit(1); }
    const files = which === 'kept' ? fs.readdirSync(kept) : which.slice(5).split(',').map(id => id + '.log');
    for (const file of files) {
      need(path.join(kept, file));
      console.log('##### kept position ' + file.replace('.log', ''));
      console.log(view(read(path.join(kept, file)), deck).join('\n'));
    }
  } else for (const one of which.split(',')) {
    const [game, turn] = one.split(':');
    let log = need(path.join(folder, played ? `turns/game-${game}/turn-${turn}.log` : `game-${game}.log`));
    if (turn && !played) {
      const parts = log.split(/^(?=Turn: Turn )/m).filter(p => p.startsWith(`Turn: Turn ${turn} (`));
      if (!parts.length) { console.error(`Game ${game} has no turn ${turn}`); process.exit(1); }
      log = parts.join('');
    }
    console.log(`##### ${run} game ${one}${played ? ', played again' : ''}`);
    console.log(view(log, deck, position(game)).join('\n'));
  }
}
