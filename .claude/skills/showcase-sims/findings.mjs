// What a showcase takes from the lists of findings (alex-pod/tuning): the plays that wait for Alex, the big mistakes, and boards.
import fs from 'node:fs';import path from 'node:path';import {fileURLToPath} from 'node:url';
const REPO=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../../..'),POD=path.join(REPO,'alex-pod'),CARDS=path.join(REPO,'forge-gui/res/cardsfolder');
const read=f=>fs.readFileSync(f,'utf8');
const list=deck=>{const f=`${POD}/tuning/${deck}/findings.json`;return fs.existsSync(f)?JSON.parse(read(f)).findings:[]};

/** The open findings of a deck: every play that waits for Alex and all big mistakes, those of this run first, then what was seen in most games. */
export function findingsOf(deck,run){
 const withFacts=list(deck).map(f=>{const seen=[f,...(f.seen||[])];return{...f,here:seen.filter(s=>s.run===run),games:new Set(seen.map(s=>s.run+':'+s.game)).size}});
 const order=(a,b)=>!!b.here.length-!!a.here.length||b.games-a.games;
 const others=fs.readdirSync(POD+'/tuning').filter(d=>d!==deck&&fs.existsSync(`${POD}/tuning/${d}/findings.json`));
 return{choices:withFacts.filter(f=>f.status==='waiting-for-alex').sort((a,b)=>b.games-a.games||!!b.here.length-!!a.here.length).map(f=>{const p=`${POD}/tuning/${deck}/positions/${f.id}.txt`;return{...f,position:fs.existsSync(p)?p:''}}),
  big:withFacts.filter(f=>f.status==='open'&&f.group==='big').sort(order).map(f=>({...f,also:f.shared?others.filter(d=>list(d).some(o=>o.shared===f.shared&&o.status==='open')):[]}))}}

// cards: Forge's own script of a card tells whether it is a land
const folders={},scripts=new Map();
const script=n=>{if(scripts.has(n))return scripts.get(n);const s=n.split(' // ')[0].normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/['’.,!:()"]/g,'').replace(/[^a-z0-9]+/g,'_'),d=`${CARDS}/${s[0]}`;
 folders[d]??=fs.existsSync(d)?fs.readdirSync(d):[];const f=folders[d].includes(s+'.txt')?s+'.txt':folders[d].find(f=>f.startsWith(s+'_'));const t=f?read(`${d}/${f}`):'';scripts.set(n,t);return t};
const isLand=n=>/^Types:.*\bLand\b/m.test(script(n));
let names;const cardNames=()=>names??=[...new Set(fs.readdirSync(POD+'/decks').filter(f=>f.endsWith('.dck')).flatMap(f=>read(`${POD}/decks/${f}`).split(/\r?\n/).map(l=>l.match(/^\d+\s+([^|]+)/)?.[1].trim().split(' // ')[0]).filter(Boolean)))].filter(n=>!/^(Forest|Island|Swamp|Plains|Mountain)$/.test(n)).sort((a,b)=>b.length-a.length);
const plain=s=>s.replace(/[.*+?^${}()|[\]\\]/g,'\\$&');let finder;

const COLORS={W:'white',U:'blue',B:'black',R:'red',G:'green',C:'colorless'};
const roundsOf=new Map();
/** The round of each turn in a game of another run, when its log is still there. */
const otherRound=(run,game,turn)=>{const k=run+':'+game;if(!roundsOf.has(k)){const f=`${POD}/results/${run}/game-${game}.log`,r=`${POD}/results/${run}/results.tsv`;let out=[];if(fs.existsSync(f)&&fs.existsSync(r)){const seats=read(r).split(/\r?\n/).map(l=>l.split('\t')).find(l=>l[0]===String(game))?.[2].split(',')||[];let first,prev=99,n=0;
  out=[...read(f).matchAll(/^Turn: Turn \d+ \((.+?)\)/gm)].map(m=>{first??=seats.indexOf(m[1]);const p=(seats.indexOf(m[1])-first+seats.length)%seats.length;if(p<=prev)n++;prev=p;return n})}roundsOf.set(k,out)}return roundsOf.get(k)[turn-1]};
/** A text of a finding for the page: cards and players as links, rounds for turns. "we" and rule numbers stay, for the writer to replace. */
export function forReaders(s,{names:key,round,run,game}){if(!s)return'';
 finder??=new RegExp('(?<![\\w\\[])('+cardNames().map(plain).join('|')+')(?!\\w)','g');
 const players=new RegExp('(?<![\\w-])('+Object.keys(key).sort((a,b)=>b.length-a.length).map(plain).join('|')+')(?![\\w-])','g');
 return s.replace(/^As now: ([a-z])/,(_,c)=>c.toUpperCase()).replace(/\{([WUBRGC])\}/g,(_,c)=>'one '+COLORS[c]+' mana')
  .replace(/\b(on |On )?turn (\d+)/g,(m,o,t)=>{const r=round(+t)??otherRound(run,game,+t);return r?(o==='On '?'In ':o?'in ':'')+'round '+r:m})
  .replace(finder,'[[$1]]').split(/(\[\[[^\]]+\]\])/).map((p,i)=>i%2?p:p.replace(players,(_,n)=>'{'+key[n]+'}').replace(/'/g,'’').replace(/(^|[\s(/])-(\d)/g,'$1−$2')).join('')}

// a token in a saved position: "t:Shark Token,P:5,T:5,..." or the name of its script, "w_1_1_soldier_flying"
const token=s=>{let m;if(m=s.match(/^t:([^,]+),P:(\d+),T:(\d+)/))return{t:m[1].replace(/ Token$/,''),pt:[+m[2],+m[3]]};
 const words=w=>w.replace(/^a_|^c_a_|_draw$/g,'').split('_').filter(x=>!/^(flying|toxic|noblock|trample|lifegain|lifelink|sac|double|strike|firebending|haste|menace|vigilance|deathtouch|\d+)$/.test(x)).map(x=>x[0].toUpperCase()+x.slice(1)).join(' ');
 if(m=s.match(/^T:[a-z]+_(\w+?)_(\w+?)_(.+)$/))if(/^(\d+|x)$/.test(m[1])&&/^(\d+|x)$/.test(m[2]))return{t:words(m[3]),pt:[+m[1]||0,+m[2]||0]};
 if(m=s.match(/^T:(.+)$/))return{t:words(m[1])}};
/** A saved position as the page shows it: the player who chooses first, with hand and lands; of the others only what is in play. */
export function boardOf(file,deck,key){
 const lines=read(file).split(/\r?\n/),L=Object.fromEntries(lines.filter(l=>/^(# decks|p\d\w+)=/.test(l)).map(l=>[l.slice(0,l.indexOf('=')),l.slice(l.indexOf('=')+1)])),decks=L['# decks'].split(',');
 return decks.map((d,i)=>{const out=[],ground={};let lands=0;
  for(const c of (L[`p${i}battlefield`]||'').split(';').filter(Boolean)){const[n,...a]=c.split('|'),k=token(n),with_=Object.fromEntries((a.find(x=>x.startsWith('Counters:'))||'').slice(9).split(',').filter(Boolean).map(x=>x.split('=')));
   if(!k&&isLand(n)&&!with_.P1P1){lands++;ground[n]=(ground[n]||0)+1;continue}
   const e=a.includes('FaceDown')?{t:'Face-down card'}:k?{t:k.t}:{n};if(k?.pt)e.pt=(k.pt[0]+ +(with_.P1P1||0))+'/'+(k.pt[1]+ +(with_.P1P1||0));else if(with_.P1P1)e.b='+'+with_.P1P1;if(with_.LOYALTY)e.b=with_.LOYALTY;if(a.includes('Tapped'))e.x=1;
   const id=JSON.stringify(e),same=out.find(o=>o.id===id);same?same.q++:out.push({id,q:1,e})}
  return{p:key[d]||d,life:+L[`p${i}life`],lands,board:out.map(({q,e})=>q>1?{...e,q}:e),...(d===deck?{ground:Object.entries(ground).map(([n,q])=>q>1?q+' '+n:n),hand:(L[`p${i}hand`]||'').split(';').filter(Boolean).map(c=>({n:c.split('|')[0]}))}:{})}}).sort((a,b)=>!!b.hand-!!a.hand)}
