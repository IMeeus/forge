// The mechanical part of a showcase; see SKILL.md and PAGE.md.
//   node showcase.mjs new <run> <folder> [log-name=key ...]   page skeleton, games.js and readable logs
//   node showcase.mjs images <folder>                         card images and large art
//   node showcase.mjs check <folder>                          data and page, on phone and desktop width
import fs from 'node:fs';import path from 'node:path';import os from 'node:os';import {execFile,execFileSync} from 'node:child_process';import {fileURLToPath,pathToFileURL} from 'node:url';
const HERE=path.dirname(fileURLToPath(import.meta.url)),REPO=path.resolve(HERE,'../../..'),POD=path.join(REPO,'alex-pod');
const [cmd,...args]=process.argv.slice(2);
const stop=m=>{console.error('STOP: '+m);process.exit(1)};
const slug=n=>n.toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'');
const read=f=>fs.readFileSync(f,'utf8');
const load=(dir,...names)=>new Function(names.map(f=>read(path.join(dir,f+'.js'))).join('\n')+';return{DATA,SHOW,STORIES,DECKS}')();
const cardsIn=x=>{const s=new Set();const walk=v=>{if(typeof v==='string')for(const m of v.matchAll(/\[\[([^\]|]+)/g))s.add(m[1]);else if(v&&typeof v==='object')for(const[k,w]of Object.entries(v)){if((k==='c'||k==='card')&&typeof w==='string')s.add(w);walk(w)}};walk(x);return s};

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
 fs.mkdirSync(dir+'/work',{recursive:true});fs.mkdirSync(dir+'/art');fs.mkdirSync(dir+'/cards');fs.copyFileSync(HERE+'/template/index.html',dir+'/index.html');
 const data={},hints={};
 for(const row of done){const i=+row[0]+1,seats=row[2].split(','),life=Object.fromEntries(seats.map(s=>[s,40])),L=read(`${R}/game-${row[0]}.log`).split(/\r?\n/);
  const spells=Object.fromEntries(seats.map(s=>[key[s],0])),cmds=Object.fromEntries(seats.map(s=>[key[s],[]])),turns=[],out={},why={};let t=null,first,prev=99,round=0,hit=[0];
  const lines=[];let mana=0;const lands={};
  for(const l of L){let m;
   if(m=l.match(/^Turn: Turn (\d+) \((.+)\)/)){if(t)lines.push(`  [${mana} mana spent, ${lands[t.p]||0} lands played so far; life ${seats.map(s=>key[s]+' '+life[s]).join(', ')}]`);mana=0;
    first??=seats.indexOf(m[2]);const p=(seats.indexOf(m[2])-first+seats.length)%seats.length;if(p<=prev)round++;prev=p;turns.push(t={n:+m[1],p:m[2],round,life:{...life}});lines.push(`== turn ${m[1]}, round ${round}, {${key[m[2]]}}`);continue}
   if(m=l.match(/^Game Outcome: (\S+) has lost (.*)/)){why[m[1]]=m[2];lines.push(sub(l));continue}
   if(!t){if(/^Mulligan: .*kept/.test(l))lines.push(sub(l));continue}
   if(m=l.match(/^Life: Life: (\S+) (-?\d+) > (-?\d+)/)){life[m[1]]=+m[3];t.life={...life};if(m[2]-m[3]>hit[0])hit=[m[2]-m[3],key[m[1]],t.n];if(+m[3]<=0&&!out[m[1]])out[m[1]]={t:t.n,p:t.p}}
   if(m=l.match(/^Add To Stack: (\S+) cast (.+)/))if(m[1]in life){spells[key[m[1]]]++;if(cmdr[m[1]].some(c=>m[2].startsWith(c)))cmds[key[m[1]]].push(t.n)}
   if(m=l.match(/^Land: (\S+) played/))lands[m[1]]=(lands[m[1]]||0)+1;
   if(/^Mana:/.test(l)){mana++;continue}
   if(!l.trim()||/^(Phase|Match|Mulligan):/.test(l)||/didn't block/.test(l))continue;
   lines.push('  '+sub(l).replace(/ \[Zone Changer.*/,'').slice(0,500))}
  if(turns.length!==turns.at(-1)?.n)stop(`game ${i}: the log misses turns`);
  // repeated lines become one with a count
  const short=[];for(const l of lines){const p=short.at(-1);if(p?.[0]===l)p[1]++;else short.push([l,1])}
  fs.writeFileSync(`${dir}/work/game-${i}.txt`,short.map(([l,n])=>n>1?`${l} (x${n})`:l).join('\n'));
  data[i]={seats:seats.map(s=>key[s]),winner:key[row[4]],turns:turns.map(t=>[key[t.p],t.round,...seats.map(s=>t.life[s])]),spells,cmd:cmds,hit};
  const lost=seats.filter(s=>s!==row[4]);
  hints[i]={known:lost.filter(s=>out[s]).sort((a,b)=>out[a].t-out[b].t).map(s=>key[out[s].p]+'>'+key[s]).join(' '),not:lost.filter(s=>!out[s]).map(s=>key[s]+' ('+(why[s]||'reason not in the log')+')')}}
 fs.writeFileSync(dir+'/games.js','// Made by showcase.mjs. turns: [player, round, life of each seat at the end of the turn]; cmd: turns in which the commander was cast; hit: most life lost at once\nconst DATA={\n'+Object.entries(data).map(([i,d])=>i+':'+JSON.stringify(d)).join(',\n')+'};\n');
 const wins=n=>Object.values(data).filter(d=>d.winner===key[n]).length,q=JSON.stringify;
 const order=names.toSorted((a,b)=>wins(b)-wins(a));
 fs.writeFileSync(dir+'/showcase.js',`const SHOW={\nh1:'',\nintro:'',\nnote:'',\nmomentsTitle:'Moments of the night',\norder:${q(order.map(n=>key[n]))},\ndecks:{\n${order.map(n=>`${key[n]}:{name:'',card:${q(cmdr[n][0])},color:'',plan:'',went:''}`).join(',\n')}},\nmoments:[],\n// ko is a guess: whoever's turn it was. Check each one in the log.\ngames:{\n${Object.keys(data).map(i=>`${i}:{ko:'${hints[i].known}',end:''}`+(hints[i].not.length?', // turn not in the life totals, add it to ko and out: '+hints[i].not.join(', '):',')).join('\n')}\n}};\n`);
 fs.writeFileSync(dir+'/stories.js','const STORIES={\n};\n');fs.writeFileSync(dir+'/decks.js','const DECKS={\n};\n');fs.writeFileSync(dir+'/artists.js','const ARTISTS={};\n');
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
 const {SHOW,STORIES,DECKS}=load(dir,'games','showcase','stories','decks'),M=path.join(os.homedir(),'src/mtg-editor/data');
 const {DatabaseSync}=await import('node:sqlite'),db=new DatabaseSync(M+'/mtg.db',{readOnly:true});
 const wait=ms=>new Promise(f=>setTimeout(f,ms));
 const get=async u=>{for(let i=0;i<4;i++){await wait(i?31000:600);const r=await fetch(u,{headers:{'User-Agent':'card-page/1.0',Accept:'*/*'}});if(r.ok)return r;if(r.status!==429)throw new Error(r.status)}throw new Error('429')};
 const face=async n=>{const c=await(await get('https://api.scryfall.com/cards/named?exact='+encodeURIComponent(n))).json();const f=c.image_uris?c:c.card_faces[0];return{...f,artist:f.artist||c.artist}};
 const save=async(u,f)=>fs.writeFileSync(f,Buffer.from(await(await get(u)).arrayBuffer()));
 let local=0,net=0,bad=0;const cards=cardsIn([SHOW,STORIES,DECKS]);cards.delete('');
 for(const n of cards){const f=`${dir}/cards/${slug(n)}.jpg`;if(fs.existsSync(f))continue;try{
  const ids=['prints','set_prints'].flatMap(t=>db.prepare(`select id from ${t} where oracle_id in (select oracle_id from cards where name=?)`).all(n)).map(r=>r.id),p=ids.map(i=>`${M}/img/${i}.jpg`).find(p=>fs.existsSync(p));
  if(p){fs.copyFileSync(p,f);local++}else{await save((await face(n)).image_uris.normal,f);net++}}catch(e){bad++;console.log('no image:',n,e.message)}}
 const old=new Function(read(dir+'/artists.js')+';return ARTISTS')(),artists={};
 for(const n of new Set([...SHOW.order.map(k=>SHOW.decks[k].card),...SHOW.moments.map(m=>m.c)])){const f=`${dir}/art/${slug(n)}.jpg`;try{
  if(!fs.existsSync(f)||!old[n]){const c=await face(n);await save(c.image_uris.art_crop,f);old[n]=c.artist;net++}artists[n]=old[n]}catch(e){bad++;console.log('no art:',n,e.message)}}
 fs.writeFileSync(dir+'/artists.js','const ARTISTS='+JSON.stringify(artists,null,1)+';\n');
 console.log(`${cards.size} cards, ${Object.keys(artists).length} large; ${local} from the local copy, ${net} from Scryfall, ${bad} missing`);if(bad)process.exitCode=1},

async check(dir){
 if(!dir)stop('check <folder>');
 const {DATA,SHOW,STORIES,DECKS}=load(dir,'games','showcase','stories','decks'),bad=[],no=(c,m)=>c||bad.push(m),keys=new Set(SHOW.order);
 for(const f of ['h1','intro','note'])no(SHOW[f],'SHOW.'+f+' is empty');
 no(SHOW.moments.length,'no moments on the front page');
 for(const k of SHOW.order){const d=SHOW.decks[k];for(const f of ['name','color','plan','went'])no(d[f],`deck ${k}: ${f} is empty`);no(DECKS[k],`deck ${k}: no page in decks.js`)}
 for(const [i,g] of Object.entries(SHOW.games)){const D=DATA[i];if(!D){bad.push(`game ${i}: not in the run`);continue}
  no(g.end,`game ${i}: end is empty`);no(STORIES[i],`game ${i}: no page in stories.js`);
  const ko=g.ko.split(' ').filter(Boolean).map(x=>x.split('>')),lost=ko.map(x=>x[1]);
  no([...lost].sort().join()===D.seats.filter(s=>s!==D.winner).sort().join(),`game ${i}: ko must name each loser once`);
  let last=0;for(const s of lost){const t=g.out?.[s]||D.turns.findIndex(t=>t[2+D.seats.indexOf(s)]<=0)+1;no(t,`game ${i}: ${s} never drops to 0 life, give the turn in out`);no(t>=last,`game ${i}: ko is not in order at ${s}`);last=t}
  if(!STORIES[i])continue;let t=0;no(STORIES[i].lead&&STORIES[i].a?.length,`game ${i}: lead or summary is empty`);STORIES[i].s.forEach((m,n)=>{no(m.t>=t&&m.t<=D.turns.length,`game ${i}, moment ${n+1}: turn ${m.t} is out of order or range`);no(m.c&&m.h&&m.x,`game ${i}, moment ${n+1}: incomplete`);t=m.t})}
 for(const i in STORIES)no(SHOW.games[i],`game ${i}: in stories.js but not in SHOW.games`);
 const where=(w,at,k)=>{const[g,m]=w.split('-');no(STORIES[g]&&(!m||STORIES[g].s[m-1]),`${at}: link ${w} goes nowhere`);if(k)no(DATA[g]?.seats.includes(k),`${at}: ${k} was not in game ${g}`)};
 for(const m of SHOW.moments)if(m.w)where(m.w,'front page');
 for(const k in DECKS){for(const e of [...DECKS[k].good,...DECKS[k].bad])for(const w of e.w||[])where(w,`${k}, "${e.h}"`,k);
  for(const e of DECKS[k].bad){no(['clear','debatable','small'].includes(e.k),`${k}, "${e.h}": unknown kind ${e.k}`);no(e.w?.length,`${k}, "${e.h}": no link to the game`);if(e.k==='debatable')no(/\*\*Why debatable:\*\*/.test(e.x.join(' ')),`${k}, "${e.h}": says not why it is debatable`)}}
 for(const c of cardsIn([SHOW,STORIES,DECKS]))no(fs.existsSync(`${dir}/cards/${slug(c)}.jpg`),'no image: '+c);
 for(const c of [...SHOW.order.map(k=>SHOW.decks[k].card),...SHOW.moments.map(m=>m.c)])no(fs.existsSync(`${dir}/art/${slug(c)}.jpg`),'no large art: '+c);
 for(const m of JSON.stringify([SHOW,STORIES,DECKS]).matchAll(/(?<!\$)\{(\w+)\}/g))no(keys.has(m[1]),'unknown player '+m[0]);
 const html=read(dir+'/index.html'),desc=(html.match(/claude:search" content="([^"]*)/)||[])[1]||'';no(!/<title>TITLE</.test(html)&&desc!=='SEARCH TEXT','title or search text of index.html is not filled in');no(desc.length<=600,'the search text is over 600 characters');
 if(bad.length){console.log(bad.join('\n'));console.log(bad.length+' problems; the page itself is not tested yet');process.exitCode=1;return}
 // the page itself, in Chrome without a window
 const chrome=[process.env.CHROME,'C:/Program Files/Google/Chrome/Application/chrome.exe','C:/Program Files (x86)/Google/Chrome/Application/chrome.exe','/usr/bin/google-chrome'].find(p=>p&&fs.existsSync(p));if(!chrome)stop('Chrome not found, set CHROME');
 const T=path.resolve(dir,'work/test.html'),routes=['','games',...Object.keys(STORIES).map(i=>'game-'+i),...SHOW.order.map(k=>'deck-'+k)];
 fs.writeFileSync(T,`<body><pre id=o></pre><script>(async()=>{const o=[],Z=ms=>new Promise(r=>setTimeout(r,ms)),W=+location.hash.slice(1);let n=0,ok=0;try{
const f=document.createElement('iframe');f.style='width:'+W+'px;height:800px;border:0';f.src='../index.html';document.body.append(f);await new Promise(r=>f.onload=r);const w=f.contentWindow,d=f.contentDocument;w.onerror=m=>{o.push('script error: '+m)};const links=new Set();
for(const h of ${JSON.stringify(routes)}){w.location.hash=h;await Z(120);const m=d.getElementById('main'),t=m.innerText;if(!t.trim())o.push('#'+h+': empty');if(d.documentElement.scrollWidth>W)o.push('#'+h+': wider than the screen');const x=t.match(/\\[\\[|\\]\\]|\\*\\*|\\{\\w+\\}|undefined|NaN/);if(x)o.push('#'+h+': '+x[0]+' on the page');for(const a of m.querySelectorAll('a[href^="#"]'))links.add(a.getAttribute('href'))}
for(const l of links){n++;const m=l.match(/^#game-(\\d+)(?:-(\\d+))?$/);w.location.hash=l;await Z(120);const h=d.querySelector('h1')?.textContent||'',b=d.querySelector('.rail button.on')?.textContent;if(m?!h.startsWith('Game '+m[1]+':')||(m[2]&&b!==m[2]):l.startsWith('#deck-')&&!d.querySelector('.dhero'))o.push('link '+l+' lands on '+h+' '+b);else ok++}}catch(e){o.push(e.stack)}
document.body.innerHTML='<pre id=o></pre>';document.getElementById('o').textContent='RESULT '+ok+' of '+n+' links right\\n'+o.join('\\n')+'\\nEND'})()</script>`);
 const tmp=fs.mkdtempSync(path.join(os.tmpdir(),'showcase-'));
 const res=await Promise.all([360,1300].map(W=>new Promise(f=>execFile(chrome,['--headless=new','--disable-gpu','--allow-file-access-from-files','--disable-web-security','--user-data-dir='+tmp+'/'+W,'--window-size=1400,900','--virtual-time-budget=120000','--dump-dom',pathToFileURL(T)+'#'+W],{timeout:110000,maxBuffer:1e8},(e,out)=>f([W,(out||'').match(/RESULT (\d+) of (\d+)[^]*?(?=\nEND)/)])))));
 for(const[W,m]of res){const good=m&&m[1]===m[2]&&m[0].trim().split('\n').length===1;console.log(W+' px: '+(good?'OK, ':'')+(m?m[0].replace('RESULT ','').trim():'no answer from Chrome'));if(!good)process.exitCode=1}
 fs.rmSync(T);try{fs.rmSync(tmp,{recursive:true,force:true,maxRetries:5,retryDelay:300})}catch{}}
};
if(!Object.hasOwn(commands,cmd??''))stop('use new, images or check');
await commands[cmd](...args);
