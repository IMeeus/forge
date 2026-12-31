// The mechanical part of a showcase; see SKILL.md and PAGE.md.
//   node showcase.mjs new <run> <folder> [log-name=key ...]   the page, its data files to fill in, and readable logs
//   node showcase.mjs images <folder>                         card images and large art
//   node showcase.mjs check <folder>                          data, format and page, on phone and desktop width
//   node showcase.mjs compare <folder>                        a changed template next to the committed one, with this data
import fs from 'node:fs';import path from 'node:path';import os from 'node:os';import {execFile,execFileSync} from 'node:child_process';import {fileURLToPath,pathToFileURL} from 'node:url';
import {boardOf,forReaders,findingsOf} from './findings.mjs';
const HERE=path.dirname(fileURLToPath(import.meta.url)),REPO=path.resolve(HERE,'../../..'),POD=path.join(REPO,'alex-pod');
const [cmd,...args]=process.argv.slice(2);
const stop=m=>{console.error('STOP: '+m);process.exit(1)};
const slug=n=>n.toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'');
const read=f=>fs.readFileSync(f,'utf8');
const load=(dir,...names)=>new Function(names.map(f=>read(path.join(dir,f+'.js'))).join('\n')+';return{DATA,MUST,BOARDS,OPEN,SHOW,STORIES,DECKS}')();
const FILES=['games','boards','showcase','stories','decks'];
const TEMPLATE=HERE+'/template/index.html';
// the page without what every showcase fills in itself
const bare=h=>h.replace(/\r\n/g,'\n').replace(/<title>[^<]*/,'<title>').replace(/(claude:search" content=")[^"]*/,'$1');
const cardsIn=x=>{const s=new Set();const walk=v=>{if(typeof v==='string')for(const m of v.matchAll(/\[\[([^\]|]+)/g))s.add(m[1]);else if(v&&typeof v==='object')for(const[k,w]of Object.entries(v)){if((k==='c'||k==='card'||k==='n')&&typeof w==='string'&&w)s.add(w);walk(w)}};walk(x);return s};

// a moment always gets a text from this much life lost by one player in a turn, or this many permanents gone in a turn
const SWING=15,WIPE=5;
// big mistakes on a deck page
const TOP=5;

const CHROME=[process.env.CHROME,'C:/Program Files/Google/Chrome/Application/chrome.exe','C:/Program Files (x86)/Google/Chrome/Application/chrome.exe','/usr/bin/google-chrome'].find(p=>p&&fs.existsSync(p));

const commands={
new(run,dir,...pairs){
 if(!run||!dir)stop('new <run> <folder> [log-name=key ...]');
 const R=path.join(POD,'results',run);if(!fs.existsSync(R+'/results.tsv'))stop('no run '+R);
 if(fs.existsSync(dir))stop(dir+' already exists');
 const rows=read(R+'/results.tsv').trim().split(/\r?\n/).slice(1).map(l=>l.split('\t')).sort((a,b)=>a[0]-b[0]);
 const done=rows.filter(r=>r[3]==='WON'),odd=rows.filter(r=>r[3]!=='WON'),gone=done.filter(r=>!fs.existsSync(`${R}/game-${r[0]}.log`));
 if(!done.length)stop('no finished games');
 if(gone.length)stop(`${gone.length} of ${done.length} finished games have no log (the run was played without logs=yes): ${gone.slice(0,20).map(r=>+r[0]+1).join(', ')}`);
 const given=Object.fromEntries(pairs.map(p=>p.split('='))),names=[...new Set(done.flatMap(r=>r[2].split(',')))].sort();
 const key=Object.fromEntries(names.map(n=>[n,given[n]||n.replace(/\W/g,'')]));
 for(const n in given)if(!key[n])stop('no deck '+n+' in this run');
 for(const k of Object.values(key))if(!/^\w+$/.test(k))stop('a key is letters and digits only: '+k);
 if(new Set(Object.values(key)).size<names.length)stop('two decks have the same key');
 const cmdr=Object.fromEntries(names.map(n=>[n,read(`${POD}/decks/${n}.dck`).split(/\[Commander\]/i)[1].split('[')[0].trim().split(/\r?\n/).map(l=>l.replace(/^\d+\s+/,'').split('|')[0].trim())]));
 const sub=s=>names.toSorted((a,b)=>b.length-a.length).reduce((t,n)=>t.replace(new RegExp(`(?<![\\w-])${n}(?![\\w-])`,'g'),'{'+key[n]+'}'),s);
 fs.mkdirSync(dir+'/work',{recursive:true});fs.mkdirSync(dir+'/art');fs.mkdirSync(dir+'/cards');fs.copyFileSync(TEMPLATE,dir+'/index.html');
 const data={},hints={},must={},rounds={};
 for(const row of done){const i=+row[0]+1,seats=row[2].split(','),life=Object.fromEntries(seats.map(s=>[s,40])),L=read(`${R}/game-${row[0]}.log`).split(/\r?\n/);
  const spells=Object.fromEntries(seats.map(s=>[key[s],0])),cmds=Object.fromEntries(seats.map(s=>[key[s],[]])),left=Object.fromEntries(seats.map(s=>[key[s],[]])),here={},swing=[],turns=[],out={},why={};let t=null,first,prev=99,round=0,hit=[0];
  const ids={},lines=[];let mana=0;const lands={};
  for(const l of L){let m;
   if(m=l.match(/^Turn: Turn (\d+) \((.+)\)/)){if(t)lines.push(`  [${mana} mana spent, ${lands[t.p]||0} lands played so far; life ${seats.map(s=>key[s]+' '+life[s]).join(', ')}]`);mana=0;
    first??=seats.indexOf(m[2]);const p=(seats.indexOf(m[2])-first+seats.length)%seats.length;if(p<=prev)round++;prev=p;turns.push(t={n:+m[1],p:m[2],round,life:{...life},lost:{},gone:[]});lines.push(`== turn ${m[1]}, round ${round}, {${key[m[2]]}}`);continue}
   if(m=l.match(/^Game Outcome: (\S+) has lost (.*)/)){why[m[1]]=m[2];lines.push(sub(l));continue}
   if(!t){if(/^Mulligan: .*kept/.test(l))lines.push(sub(l));continue}
   if(m=l.match(/^Life: Life: (\S+) (-?\d+) > (-?\d+)/)){life[m[1]]=+m[3];t.life={...life};if(m[2]-m[3]>0)t.lost[m[1]]=(t.lost[m[1]]||0)+(m[2]-m[3]);if(m[2]-m[3]>hit[0])hit=[m[2]-m[3],key[m[1]],t.n];if(+m[3]<=0&&!out[m[1]])out[m[1]]={t:t.n,p:t.p}}
   if(m=l.match(/^Add To Stack: (\S+) cast (.+)/))if(m[1]in life){spells[key[m[1]]]++;if(cmdr[m[1]].some(c=>m[2].startsWith(c))){cmds[key[m[1]]].push(t.n);here[m[1]]=true}}
   if(m=l.match(/^Zone Change: (.+) \((\d+)\) was put into \w+ from Battlefield/)){t.gone.push(m[1].replace(/ Token$/,''));const o=seats.find(s=>here[s]&&cmdr[s].some(c=>m[1]===c));if(o&&(ids[o]??=m[2])===m[2]){left[key[o]].push(t.n);here[o]=false}}
   if(m=l.match(/^Land: (\S+) played/))lands[m[1]]=(lands[m[1]]||0)+1;
   if(/^Mana:/.test(l)){mana++;continue}
   if(!l.trim()||/^(Phase|Match|Mulligan):/.test(l)||/didn't block/.test(l))continue;
   lines.push('  '+sub(l).replace(/ \[Zone Changer.*/,'').slice(0,500))}
  if(turns.length!==turns.at(-1)?.n)stop(`game ${i}: the log misses turns`);
  // repeated lines become one with a count
  const short=[];for(const l of lines){const p=short.at(-1);if(p?.[0]===l)p[1]++;else short.push([l,1])}
  fs.writeFileSync(`${dir}/work/game-${i}.txt`,short.map(([l,n])=>n>1?`${l} (x${n})`:l).join('\n'));
  data[i]={seats:seats.map(s=>key[s]),winner:key[row[4]],turns:turns.map(t=>[key[t.p],t.round,...seats.map(s=>t.life[s])]),spells,cmd:cmds,left,hit};
  rounds[row[0]]=turns.map(t=>t.round);
  const lost=seats.filter(s=>s!==row[4]);
  hints[i]={known:lost.filter(s=>out[s]).sort((a,b)=>out[a].t-out[b].t).map(s=>key[out[s].p]+'>'+key[s]).join(' '),not:lost.filter(s=>!out[s]).map(s=>key[s]+' ('+(why[s]||'reason not in the log')+')')};
  // the moments that always get a text; a player who goes out takes the board along, so that is not a wipe
  must[i]=turns.map(t=>({t:t.n,out:lost.filter(s=>out[s]?.t===t.n).map(s=>key[s]),lost:Object.fromEntries(Object.entries(t.lost).filter(([,n])=>n>=SWING).map(([s,n])=>[key[s],n])),gone:t.gone.length>=WIPE?t.gone.length:0})).filter(m=>m.out.length||Object.keys(m.lost).length||m.gone);
  fs.appendFileSync(`${dir}/work/game-${i}.txt`,'\n\nMOMENTS THAT NEED A TEXT\n'+must[i].map(m=>`turn ${m.t}: `+[m.out.length?m.out.join(' and ')+' out':'',...Object.entries(m.lost).map(([k,n])=>k+' loses '+n),m.gone?m.gone+' permanents leave the board':''].filter(Boolean).join(', ')).join('\n')+(hints[i].not.length?'\nalso: '+hints[i].not.join(', '):'')+'\n')}
 fs.writeFileSync(dir+'/games.js','// Made by showcase.mjs. turns: [player, round, life of each seat at the end of the turn]; cmd: turns in which the commander was cast; left: turns in which it left the board; hit: most life lost at once\nconst DATA={\n'+Object.entries(data).map(([i,d])=>i+':'+JSON.stringify(d)).join(',\n')+'};\n');
 const wins=n=>Object.values(data).filter(d=>d.winner===key[n]).length,q=JSON.stringify;
 const order=names.toSorted((a,b)=>wins(b)-wins(a));
 fs.writeFileSync(dir+'/showcase.js',`const SHOW={\nh1:'',\nintro:'',\nnote:'',\nmomentsTitle:'Moments of the night',\norder:${q(order.map(n=>key[n]))},\ndecks:{\n${order.map(n=>`${key[n]}:{name:'',card:${q(cmdr[n][0])},color:''}`).join(',\n')}},\nmoments:[],\n// ko is a guess: whoever's turn it was. Check each one in the log.\ngames:{\n${Object.keys(data).map(i=>`${i}:{ko:'${hints[i].known}',end:''}`+(hints[i].not.length?', // turn not in the life totals, add it to ko and out: '+hints[i].not.join(', '):',')).join('\n')}\n}};\n`);
 fs.appendFileSync(dir+'/games.js',`// the turns that always get a text in stories.js: a player out, ${SWING} or more life lost in one turn, ${WIPE} or more permanents gone\nconst MUST={\n`+Object.entries(must).map(([i,m])=>i+':'+q(m)).join(',\n')+'};\n');
 fs.writeFileSync(dir+'/stories.js','const STORIES={\n'+Object.entries(must).map(([i,m])=>`${i}:{lead:'',a:[''],s:[\n${m.map(m=>` {t:${m.t},c:'',h:'',x:''}`).join(',\n')}]}`).join(',\n')+'};\n');
 // option 1 is what the AI does now; the other side is what the finding recommends
 const compared=(f,say)=>{const m=f.recommendation.match(/^(?:the )?(?:option (\d)|(first|second|third|fourth)(?: option)?)[:.,]?\s*/i),n=m?m[1]?+m[1]-1:['first','second','third','fourth'].indexOf(m[2].toLowerCase()):1,o=f.options[n]||f.options[1],why=f.recommendation.slice(m?.[0].length||0),now=f.options[0];
  return{ai:{x:say(f.choice,f),end:say(f.result,f),g:n?say(now.gains,f):'',r:n?say(now.risks,f):''},ours:{x:say(o.option,f),why:say(why[0]?.toUpperCase()+why.slice(1),f),g:say(o.gains,f),r:say(o.risks,f)}}};
 // what is known about each deck, with the words of the tuning still in it: the texts are to be rewritten for friends
 const boards={},open={},decks={};
 for(const n of order){const k=key[n],F=findingsOf(n,run),say=(s,f)=>forReaders(s,{names:key,round:t=>f.run===run?rounds[f.game]?.[t-1]:undefined,run:f.run,game:f.game});
  open[k]={choices:F.choices.map(f=>f.id),big:F.big.map(f=>({id:f.id,here:f.here.length>0,games:f.games})),};
  for(const f of F.choices)if(f.position)boards[k+'-'+f.id]=boardOf(f.position,n,key);
  const w=f=>f.here.map(s=>`${s.game+1}:${s.turn}`);
  decks[k]={lead:'',plan:{intro:'',early:'',commander:'',fight:'',cards:[],save:''},now:[],
   choices:F.choices.map(f=>({id:f.id,h:'',situation:say(f.situation,f),...compared(f,say),w:w(f)})),
   bad:F.big.slice(0,TOP).map(f=>({id:f.id,h:'',c:'',x:say(f.happened,f),better:say(f.better,f),also:f.also.filter(d=>key[d]).map(d=>key[d]),w:w(f)}))}}
 fs.writeFileSync(dir+'/boards.js','// Made by showcase.mjs from the findings of each deck\n// the board before each choice, and the open findings: choices, and big mistakes with the ones of this run first\nconst BOARDS={\n'+Object.entries(boards).map(([i,b])=>q(i)+':'+q(b)).join(',\n')+'};\nconst OPEN='+q(open)+';\n');
 fs.writeFileSync(dir+'/decks.js','const DECKS='+JSON.stringify(decks,null,1)+';\n');fs.writeFileSync(dir+'/artists.js','const ARTISTS={};\n');
 const settings=fs.existsSync(R+'/settings.txt')?read(R+'/settings.txt'):'',code=(settings.match(/^code=(.*)/m)||[])[1]||'';
 fs.writeFileSync(dir+'/about.md',`# Showcase\n\n- Run: ${run}\n- Code: ${code||'unknown'}\n- Made: ${new Date().toLocaleDateString('sv')}\n- Online: not yet\n- Online version: none\n`);
 console.log(`${done.length} finished games, logs in ${dir}/work`);
 if(odd.length)console.log('left out, not finished: '+odd.map(r=>`game ${+r[0]+1} (${r[3]})`).join(', '));
 for(const n of order)console.log(`${key[n]}: ${n}, ${cmdr[n].join(' + ')}, ${wins(n)} of ${Object.values(data).filter(d=>d.seats.includes(key[n])).length}`);
 console.log('\n'+(settings||'no settings.txt'));
 const hash=code.split('+')[0];if(code.includes('+changes'))console.log('FLAG: played with uncommitted changes, so the exact behavior is not in git');
 if(!hash)console.log('FLAG: the code version is unknown');
 else try{const git=(...a)=>execFileSync('git',['-C',REPO,...a],{encoding:'utf8'}),paths=['forge-ai/src/main','forge-game/src/main','alex-pod/decks','alex-pod/styles'];
  const log=git('log','--oneline',hash+'..HEAD','--',...paths),dirty=git('status','--short','--',...paths);
  console.log(log||dirty?`FLAG: behavior, engine or decks changed since the run:\n${log}${dirty}`:'Behavior, engine and decks are unchanged since the run.')}catch(e){console.log('FLAG: cannot compare with commit '+hash)}},

async images(dir){
 if(!dir)stop('images <folder>');
 const {SHOW,STORIES,DECKS,BOARDS}=load(dir,...FILES),M=path.join(os.homedir(),'src/mtg-editor/data');
 const {DatabaseSync}=await import('node:sqlite'),db=new DatabaseSync(M+'/mtg.db',{readOnly:true});
 const wait=ms=>new Promise(f=>setTimeout(f,ms));
 const get=async u=>{for(let i=0;i<4;i++){await wait(i?31000:u.includes('api.')?120:20);const r=await fetch(u,{headers:{'User-Agent':'card-page/1.0',Accept:'*/*'}});if(r.ok)return r;if(r.status!==429)throw new Error(r.status)}throw new Error('429')};
 const face=async n=>{const c=await(await get('https://api.scryfall.com/cards/named?exact='+encodeURIComponent(n))).json();const f=c.image_uris?c:c.card_faces[0];return{...f,artist:f.artist||c.artist}};
 const others=fs.readdirSync(path.dirname(path.resolve(dir))).map(d=>path.join(path.dirname(path.resolve(dir)),d,'cards'));
 const save=async(u,f)=>fs.writeFileSync(f,Buffer.from(await(await get(u)).arrayBuffer()));
 let local=0,net=0,bad=0;const cards=cardsIn([SHOW,STORIES,DECKS,BOARDS]);cards.delete('');
 for(const n of cards){const f=`${dir}/cards/${slug(n)}.jpg`;if(fs.existsSync(f))continue;try{
  const have=others.map(d=>`${d}/${slug(n)}.jpg`).find(p=>fs.existsSync(p));if(have){fs.copyFileSync(have,f);local++;continue}
  const ids=['prints','set_prints'].flatMap(t=>db.prepare(`select id from ${t} where oracle_id in (select oracle_id from cards where name=?)`).all(n)).map(r=>r.id),p=ids.map(i=>`${M}/img/${i}.jpg`).find(p=>fs.existsSync(p));
  if(p){fs.copyFileSync(p,f);local++}else{await save((await face(n)).image_uris.normal,f);net++}}catch(e){bad++;console.log('no image:',n,e.message)}}
 const old=new Function(read(dir+'/artists.js')+';return ARTISTS')(),artists={};
 for(const n of new Set([...SHOW.order.map(k=>SHOW.decks[k].card),...SHOW.moments.map(m=>m.c)])){const f=`${dir}/art/${slug(n)}.jpg`;try{
  if(!fs.existsSync(f)||!old[n]){const c=await face(n);await save(c.image_uris.art_crop,f);old[n]=c.artist;net++}artists[n]=old[n]}catch(e){bad++;console.log('no art:',n,e.message)}}
 fs.writeFileSync(dir+'/artists.js','const ARTISTS='+JSON.stringify(artists,null,1)+';\n');
 console.log(`${cards.size} cards, ${Object.keys(artists).length} large; ${local} from the local copy, ${net} from Scryfall, ${bad} missing`);if(bad)process.exitCode=1},

async check(dir){
 if(!dir)stop('check <folder>');
 const {DATA,MUST,BOARDS,OPEN,SHOW,STORIES,DECKS}=load(dir,...FILES),bad=[],no=(c,m)=>c||bad.push(m),keys=new Set(SHOW.order);
 for(const f of ['h1','intro','note'])no(SHOW[f],'SHOW.'+f+' is empty');
 for(const k of SHOW.order){const d=SHOW.decks[k];for(const f of ['name','color'])no(d[f],`deck ${k}: ${f} is empty`);no(DECKS[k],`deck ${k}: no page in decks.js`)}
 for(const [i,g] of Object.entries(SHOW.games)){const D=DATA[i];if(!D){bad.push(`game ${i}: not in the run`);continue}
  no(g.end,`game ${i}: end is empty`);no(STORIES[i],`game ${i}: no page in stories.js`);
  const ko=g.ko.split(' ').filter(Boolean).map(x=>x.split('>')),lost=ko.map(x=>x[1]);
  no([...lost].sort().join()===D.seats.filter(s=>s!==D.winner).sort().join(),`game ${i}: ko must name each loser once`);
  let last=0;for(const s of lost){const t=g.out?.[s]||D.turns.findIndex(t=>t[2+D.seats.indexOf(s)]<=0)+1;no(t,`game ${i}: ${s} never drops to 0 life, give the turn in out`);no(t>=last,`game ${i}: ko is not in order at ${s}`);last=t}
  if(!STORIES[i])continue;let t=0;no(STORIES[i].lead&&STORIES[i].a?.length,`game ${i}: lead or summary is empty`);STORIES[i].s.forEach((m,n)=>{no(m.t>=t&&m.t<=D.turns.length,`game ${i}, moment ${n+1}: turn ${m.t} is out of order or range`);no(m.c&&m.h&&m.x,`game ${i}, moment ${n+1}: incomplete`);t=m.t})}
 for(const i in STORIES)no(SHOW.games[i],`game ${i}: in stories.js but not in SHOW.games`);
 const where=(w,at,k)=>{const[g,n]=w.split(':');no(STORIES[g]&&(!n||+n>=1&&+n<=DATA[g].turns.length),`${at}: link ${w} goes nowhere`);if(k)no(DATA[g]?.seats.includes(k),`${at}: ${k} was not in game ${g}`)};
 const count=(l,min,max,at)=>no(l?.length>=min&&l.length<=max,`${at}: ${l?.length??'no'} in place of ${min===max?min:min+' to '+max}`),long=(s,max,at)=>no((s||'').length<=max,`${at}: ${(s||'').length} characters, at most ${max}`);
 // the front page
 count(SHOW.moments,5,5,'moments on the front page');for(const m of SHOW.moments){no(m.p&&m.c&&m.num&&m.h&&m.x&&m.w,'front page, "'+m.h+'": incomplete');if(m.w)where(m.w,'front page');long(m.x,260,'front page, "'+m.h+'"')}
 // every fixed moment has its text, and at most two were added
 for(const i in STORIES){const own=STORIES[i].s,must=MUST[i].map(m=>m.t).concat(Object.values(SHOW.games[i]?.out||{}));
  for(const t of new Set(must))no(own.some(m=>m.t===t),`game ${i}: turn ${t} has no text`);const extra=own.filter(m=>!must.includes(m.t));no(extra.length<=2,`game ${i}: ${extra.length} moments added, at most 2: turns ${extra.map(m=>m.t).join(', ')}`);
  count(STORIES[i].a,2,3,`game ${i}, paragraphs of the game in short`);for(const m of own)long(m.x,420,`game ${i}, turn ${m.t}`)}
 // deck pages
 for(const k in DECKS){const D=DECKS[k],at=`deck ${k}`;no(D.lead,at+': lead is empty');no(D.plan.intro,at+': the plan has no intro');count(['early','commander','fight','save'].filter(p=>D.plan[p]),2,4,at+', parts of the plan');for(const p of ['early','commander','fight','save'])long(D.plan[p],480,at+', plan '+p);
  count(D.plan.cards,3,6,at+', key cards');count(D.now,4,6,at+', points of how it plays');
  for(const e of D.now){no(['works','sometimes','not'].includes(e.k),`${at}, "${e.h}": unknown sign ${e.k}`);no(e.h&&e.x,at+': a point is incomplete');count(e.w,1,3,`${at}, "${e.h}", links`);long(e.x,360,`${at}, "${e.h}"`)}
  const same=(a,b)=>[...a].sort().join()===[...b].sort().join();no(same(D.choices.map(c=>c.id),OPEN[k].choices),at+': every play that waits for a decision belongs on the page: '+OPEN[k].choices.join(', '));
  for(const c of D.choices){const a=`${at}, ${c.id}`;no(c.h?.endsWith('?'),a+': the title is a question');no(c.situation&&c.ai?.x&&c.ai.end&&c.ours?.x&&c.ours.why&&c.ours.g&&c.ours.r&&!c.ai.g===!c.ai.r,a+': incomplete')}
  count(D.bad,Math.min(TOP,OPEN[k].big.length),TOP,at+', big mistakes');const known=new Map(OPEN[k].big.map(b=>[b.id,b]));for(const e of D.bad)no(known.has(e.id),`${at}: ${e.id} is not an open big mistake`);
  no(OPEN[k].big.filter(b=>b.here).slice(0,TOP).every(b=>D.bad.some(e=>e.id===b.id)),at+': the big mistakes of this run come first');for(const e of D.bad)no(e.h&&e.c&&e.x&&e.better,`${at}, ${e.id}: incomplete`);
  for(const e of [...D.now,...D.choices,...D.bad])for(const w of e.w||[])where(w,`${at}, "${e.h||e.id}"`,k);
  for(const m of JSON.stringify(D).matchAll(/.{0,40}\b(?:[Ww]e|us|[Oo]ur|rules? \d+|turn \d+|sauron-dark-lord)\b.{0,20}/g))bad.push(`${at}: wording of the tuning: ${m[0]}`)}
 for(const c of cardsIn([SHOW,STORIES,DECKS,BOARDS]))no(fs.existsSync(`${dir}/cards/${slug(c)}.jpg`),'no image: '+c);
 for(const c of [...SHOW.order.map(k=>SHOW.decks[k].card),...SHOW.moments.map(m=>m.c)])no(fs.existsSync(`${dir}/art/${slug(c)}.jpg`),'no large art: '+c);
 for(const m of JSON.stringify([SHOW,STORIES,DECKS]).matchAll(/(?<!\$)\{(\w+)\}/g))no(keys.has(m[1]),'unknown player '+m[0]);
 const html=read(dir+'/index.html');no(bare(html)===bare(read(TEMPLATE)),'index.html is not the template: only its title and search text may differ, content belongs in the data files');const desc=(html.match(/claude:search" content="([^"]*)/)||[])[1]||'';no(!/<title>TITLE</.test(html)&&desc!=='SEARCH TEXT','title or search text of index.html is not filled in');no(desc.length<=600,'the search text is over 600 characters');
 if(bad.length){console.log(bad.join('\n'));console.log(bad.length+' problems; the page itself is not tested yet');process.exitCode=1;return}
 // the page itself, in Chrome without a window
 const chrome=CHROME;if(!chrome)stop('Chrome not found, set CHROME');
 const T=path.resolve(dir,'work/test.html'),routes=['','games',...Object.keys(STORIES).map(i=>'game-'+i),...SHOW.order.map(k=>'deck-'+k),...SHOW.order.flatMap(k=>DECKS[k].choices.map(c=>'deck-'+k+'-'+c.id))];
 fs.writeFileSync(T,`<body><pre id=o></pre><script>(async()=>{const o=[],Z=ms=>new Promise(r=>setTimeout(r,ms)),W=+location.hash.slice(1);let n=0,ok=0;try{
const f=document.createElement('iframe');f.style='width:'+W+'px;height:800px;border:0';f.src='../index.html';document.body.append(f);await new Promise(r=>f.onload=r);const w=f.contentWindow,d=f.contentDocument;w.onerror=m=>{o.push('script error on '+w.location.hash+': '+m)};const links=new Set();
for(const h of ${JSON.stringify(routes)}){w.location.hash=h;await Z(120);if(h.split('-').length>2&&h.startsWith('deck-')){const q=d.querySelector('dialog.choice'),a=q?.querySelector('.ask');if(!q?.open)o.push('#'+h+': the choice is not open');else if(a.scrollWidth>a.clientWidth)o.push('#'+h+': the choice is wider than its window')}for(const e of d.querySelectorAll('details'))e.open=true;await Z(20);const m=d.getElementById('main'),t=m.innerText;if(!t.trim())o.push('#'+h+': empty');if(d.documentElement.scrollWidth>W)o.push('#'+h+': wider than the screen');const x=t.match(/\\[\\[|\\]\\]|\\*\\*|\\{\\w+\\}|undefined|NaN/);if(x)o.push('#'+h+': '+x[0]+' on the page');for(const a of m.querySelectorAll('a[href^="#"]'))links.add(a.getAttribute('href'))}
for(const l of links){n++;const m=l.match(/^#game-(\\d+)(?:-(\\d+))?$/);w.location.hash=l;await Z(120);const h=d.querySelector('h1')?.textContent||'',b=d.querySelector('.rail button.on')?.textContent;if(m?!h.startsWith('Game '+m[1]+':')||(m[2]&&b!==m[2]):l.startsWith('#deck-')&&h!==w.eval('SHOW').decks[l.split('-')[1]].name)o.push('link '+l+' lands on '+h+' '+b);else ok++}}catch(e){o.push(e.stack)}
document.body.innerHTML='<pre id=o></pre>';document.getElementById('o').textContent='RESULT '+ok+' of '+n+' links right\\n'+o.join('\\n')+'\\nEND'})()</script>`);
 const tmp=fs.mkdtempSync(path.join(os.tmpdir(),'showcase-'));
 const res=await Promise.all([360,1300].map(W=>new Promise(f=>execFile(chrome,['--headless=new','--disable-gpu','--allow-file-access-from-files','--disable-web-security','--user-data-dir='+tmp+'/'+W,'--window-size=1400,900','--virtual-time-budget=120000','--dump-dom',pathToFileURL(T)+'#'+W],{timeout:110000,maxBuffer:1e8},(e,out)=>f([W,(out||'').match(/RESULT (\d+) of (\d+)[^]*?(?=\nEND)/)])))));
 for(const[W,m]of res){const good=m&&m[1]===m[2]&&m[0].trim().split('\n').length===1;console.log(W+' px: '+(good?'OK, ':'')+(m?m[0].replace('RESULT ','').trim():'no answer from Chrome'));if(!good)process.exitCode=1}
 fs.rmSync(T);try{fs.rmSync(tmp,{recursive:true,force:true,maxRetries:5,retryDelay:300})}catch{}},

compare(dir){
 if(!dir)stop('compare <folder>');
 const {SHOW}=load(dir,...FILES),old=execFileSync('git',['-C',REPO,'show','HEAD:.claude/skills/showcase-sims/template/index.html'],{encoding:'utf8',maxBuffer:1e8});
 const head=read(dir+'/index.html'),title=head.match(/<title>[^<]*/)[0],own=h=>h.replace(/<title>[^<]*/,()=>title);
 fs.writeFileSync(dir+'/before.html',own(old));fs.writeFileSync(dir+'/after.html',own(read(TEMPLATE)));
 const pages=['','games',...Object.keys(SHOW.games).slice(0,1).map(i=>'game-'+i),...SHOW.order.map(k=>'deck-'+k)];
 fs.writeFileSync(dir+'/compare.html',`<!DOCTYPE html><meta charset="utf-8"><title>Before and after</title><style>body{margin:0;background:#000;color:#fff;font:16px system-ui;display:grid;grid-template:auto 1fr/1fr 1fr;height:100vh;gap:6px}nav{grid-column:1/-1;padding:8px}nav a{color:#fff;margin-right:16px}iframe{width:100%;height:100%;border:0}</style><nav>Before (left), after (right): ${pages.map(p=>`<a href="#${p}">${p||'home'}</a>`).join('')}</nav><iframe></iframe><iframe></iframe><script>const f=document.querySelectorAll('iframe'),go=()=>{f[0].src='before.html'+location.hash;f[1].src='after.html'+location.hash};addEventListener('hashchange',go);go()</script>`);
 console.log(path.resolve(dir,'compare.html'))}
};
if(!Object.hasOwn(commands,cmd??''))stop('use new, images, check or compare');
await commands[cmd](...args);
