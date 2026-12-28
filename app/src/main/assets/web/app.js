'use strict';
let W={},L='en',N={},cur='surahs',stack=[],timer=0,sur=null,shown='';
const $=s=>document.querySelector(s),app=$('#app');
const g=(k,d='')=>Native.get(k,d),on=(k,d)=>g(k,d?'1':'0')==='1';
const t=(k,o={})=>{let s=(W[L]&&W[L][k])||W.en[k]||k;for(const x in o)s=s.replaceAll('{'+x+'}',o[x]);return s};
const e=s=>String(s).replace(/[&<>"']/g,c=>'&#'+c.charCodeAt(0)+';');
const cache={};
const load=async p=>cache[p]||(cache[p]=fetch('/data/'+p).then(r=>{if(!r.ok)throw 0;return r.json()}).catch(()=>{delete cache[p];return null}));
const arNum=n=>'\u{FD3F}'+String(n).replace(/\d/g,d=>'٠١٢٣٤٥٦٧٨٩'[d])+'\u{FD3E}';
const P={back:'M15 5l-7 7 7 7',list:'M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01',down:'M12 4v11M7 11l5 5 5-5M5 20h14',ok:'M5 12.500l4.500 4.500L19 7.500',book:'M12 7c-2.500-2-5.500-2.500-9-2v13c3.500-.5 6.500 0 9 2 2.500-2 5.500-2.500 9-2V5c-3.500-.5-6.500 0-9 2zM12 7v13',clock:'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2',cal:'M7 5h10a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3zM4 10h16M8 3v4M16 3v4',dua:'M7 21v-5l-2-4V7M17 21v-5l2-4V7M12 13V4M12 13c-2 0-3 2-3 4v4M12 13c2 0 3 2 3 4v4',more:'M5 12h.01M12 12h.01M19 12h.01',athaan:'M4 9v6h4l5 4V5L8 9zM16 9a4 4 0 0 1 0 6M18.500 6.500a8 8 0 0 1 0 11',sound:'M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4',vibrate:'M10 4h4a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM4 9v6M20 9v6',off:'M6 16V11a6 6 0 0 1 9-5.200M18 11v5l2 2H8M10 21h4M4 4l16 16',silent:'M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM9 9l6 6M15 9l-6 6',pin:'M12 21s7-6 7-11a7 7 0 0 0-14 0c0 5 7 11 7 11zM12 7.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5z',compass:'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM15.500 8.500l-2 5-5 2 2-5z',user:'M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 20c1-4 4-6 8-6s7 2 8 6',x:'M6 6l12 12M18 6L6 18',next:'M9 5l7 7-7 7'};
const ic=(n,s=24)=>`<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${n==='more'?3.5:2}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${P[n]}"/></svg>`;
const so=(d,s)=>`<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="${d}"/></svg>`;
const PLAY='M7 4.500l13 7.500-13 7.500z',PAUSE='M7 5h3.500v14H7zM13.500 5H17v14h-3.500z',FWD='M5 5l10 7-10 7zM16.500 5H19v14h-2.500z',REW='M19 5L9 12l10 7zM5 5h2.500v14H5z';
const LOGO='<svg width="104" height="104" viewBox="0 0 112 112" role="img" aria-label="Open Mushaf on a rehal stand"><path d="M56 8l3.200 7.100 7.800.8-5.800 5.200 1.700 7.600L56 24.800l-6.900 3.900 1.700-7.600-5.800-5.200 7.800-.8z" fill="#ffd35c"/><path d="M56 46C45 37 28 35 12 38v34c16-3 33-1 44 8 11-9 28-11 44-8V38c-16-3-33-1-44 8z" fill="#ffd35c"/><path d="M56 47v32" stroke="#0e5a46" stroke-width="3"/><path d="M21 48c9-1 18 0 26 4M21 57c9-1 18 0 26 4M91 48c-9-1-18 0-26 4M91 57c-9-1-18 0-26 4" stroke="#0e5a46" stroke-width="2.600" fill="none" stroke-linecap="round"/><path d="M30 80l44 24M82 80l-44 24" stroke="#ffd35c" stroke-width="7" stroke-linecap="round"/></svg>';
const ib=(a,i,l)=>`<button class="ib" data-a="${a}" aria-label="${e(l)}">${i}</button>`;
const name=s=>(N.names&&N.names[s-1])||'';
const toast=m=>{const x=$('#toast');x.textContent=m;x.hidden=false;clearTimeout(toast.t);toast.t=setTimeout(()=>x.hidden=true,5000)};
window.insets=(a,b,c,d)=>{const s=document.documentElement.style;s.setProperty('--t',a+'px');s.setProperty('--r',b+'px');s.setProperty('--b',c+'px');s.setProperty('--l',d+'px')};

async function lang(l){L=l;document.documentElement.lang=l;N.names=await load('names/'+l+'.json')||await load('names/en.json');N.ar=await load('names/ar.json')}
const NAV=[['surahs','book','quran'],['prayers','clock','prayers'],['calendar','cal','calendar'],['duas','dua','duas'],['more','more','more']];
function nav(){const h=!NAV.some(x=>x[0]===cur);$('#nav').hidden=h;if(!h)$('#nav').innerHTML=NAV.map(([p,i,k])=>`<button data-go="${p}" ${p===cur?'aria-current="page"':''}><i>${ic(i,22)}</i>${t(k)}</button>`).join('')}
async function go(p,keep){clearInterval(timer);if(cur==='qibla')Native.compass(false);closeSheet();if(!keep)stack=[];cur=p;app.className=p==='player'||p==='qibla'||p==='start'?'green':'';nav();await pages[p]();const s=app.querySelector('.scroll');if(s)s.scrollTop=0}
const push=p=>{const from=cur;go(p,true);stack.push(from)};
window.back=()=>{if(!$('#sheet').hidden){closeSheet();return true}if(cur==='start')return false;if(stack.length){const p=stack.pop(),s=stack;go(p,true);stack=s;return true}if(cur!=='surahs'){go('surahs');return true}return false};
let booted;const boot=new Promise(r=>booted=r);
window.openPage=async p=>{await boot;if(!g('done'))return;const q=p.split('/');if(q[0]==='verse'){sur=+q[1];N.jump=+q[2];push('player')}else if(p==='player')push('player');else if(pages[p])go(p)};
window.resumed=()=>{if(['prayers'].includes(cur))pages[cur]();else if(cur==='start'&&step===3&&Native.allowed('battery'))stepNext()};

let step=0;
const pages={
start(){
 const perm=[null,['pin','p_location','p_location_why'],['sound','p_notif','p_notif_why'],['clock','p_battery','p_battery_why']][step];
 app.innerHTML=step===0?`<div class="start"><div style="text-align:center">${LOGO}<div style="font-size:34px;font-weight:800">Quran</div></div><div class="w"><h1 style="font-size:22px;text-align:center">Choose your language</h1><button class="lang d" data-a="lang:en">English</button><button class="lang" lang="si" data-a="lang:si">සිංහල</button><button class="lang" lang="ta" data-a="lang:ta">தமிழ்</button></div><p style="color:var(--soft);text-align:center">You can change this anytime in Settings.</p></div>`
 :`<div class="start"><div>${LOGO}</div><div class="w" style="text-align:center"><h1 style="font-size:26px">${t(perm[1])}</h1><p style="font-size:18px">${t(perm[2])}</p></div><div class="w"><button class="cta" style="justify-content:center" data-a="allow">${t('allow')}</button><button style="min-height:48px;font-weight:600" data-a="skip">${t('not_now')}</button></div></div>`;
},
async surahs(){
 const s=+g('lastS','0'),a=g('lastA','1'),v=JSON.parse(Native.votd());
 app.innerHTML=`<div class="scroll"><div class="head"><div class="w"><h1>${t('surahs')}</h1>${s?`<button class="cta" style="margin-top:14px" data-a="resume" id="cont"><span>${t('continue',{x:e(name(s))+' '+s+':'+a})}</span>${so(PLAY,24)}</button>`:''}<input class="search" type="search" placeholder="${t('find_surah')}" aria-label="${t('find_surah')}"></div></div><div class="w"><button class="vod" data-a="open:${v[0]}:${v[1]}"><span class="lab">${t('votd')}</span><div class="ar" lang="ar" id="va"></div><div id="vt" dir="auto"></div><div class="src">${e(name(v[0]))} ${v[0]}:${v[1]}</div></button><div class="list" id="ls"></div></div></div>`;
 const n=N.count=N.count||await load('counts.json')||[],en=await load('names/en.json')||[];
 const draw=q=>{q=q.toLowerCase().replace(/[^\p{L}\p{M}\p{N}]/gu,'');$('#ls').innerHTML=n.map((c,i)=>[c,i]).filter(([c,i])=>!q||String(i+1)===q||(name(i+1)+'|'+en[i]).toLowerCase().replace(/[^\p{L}\p{M}\p{N}|]/gu,'').includes(q)).map(([c,i])=>`<button class="row" data-a="open:${i+1}:1"><span class="num">${i+1}</span><span class="g1"><b>${e(name(i+1))}</b><small>${t('n_verses',{n:c})}</small></span><span class="ar" lang="ar">${N.ar?e(N.ar[i]):''}</span></button>`).join('')};
 draw('');app.querySelector('.search').oninput=x=>draw(x.target.value);
 const [x,y]=await Promise.all([load('ar/'+v[0]+'.json'),load(g('trans','en')+'/'+v[0]+'.json')]);
 if($('#va')){$('#va').textContent=x?x[v[1]-1]:'';$('#vt').textContent=y?y[v[1]-1]:''}
},
async player(){
 const st=JSON.parse(Native.state());if(!sur)sur=st.s;const s=sur,[x,y]=await Promise.all([load('ar/'+s+'.json'),load(g('trans','en')+'/'+s+'.json')]);
 if(cur!=='player'||!x)return;
 app.innerHTML=`<div class="play"><div class="bar">${ib('back',ic('back'),t('back'))}<div><h1>${e(name(s))}</h1><small>${t('surah_n',{s,n:x.length})}</small></div>${ib('dl',ic('down'),t('download'))}</div>
 <div id="page" class="ar" lang="ar">${x.map((v,i)=>`<span class="v" data-v="${i+1}">${e(v)} <em>${arNum(i+1)}</em></span> `).join('')}</div>
 <div id="tr"><div class="lab" id="tl"></div><div id="tx" dir="auto"></div></div>
 <div class="ctl"><input type="range" min="0" max="1000" value="0" aria-label="${t('play')}"><div class="ts"><span id="t0">0:00</span><span id="rn"></span><span id="t1">0:00</span></div>
 <div class="btns">${ib('verses',ic('list'),t('choose_verse'))}${ib('prev',so(REW,26),t('prev_verse'))}<button class="pp" data-a="toggle" aria-label="${t('play')}"></button>${ib('next',so(FWD,26),t('next_verse'))}${ib('reciters',ic('user'),t('choose_reciter'))}</div></div></div>`;
 N.tr=y;N.len=x.length;shown='';N.pick=N.jump||(st.s===s?st.a:1);if(st.active&&st.s===s&&!N.jump)N.started=s;N.jump=0;N.err='';
 const sl=app.querySelector('input');sl.oninput=()=>{N.drag=true;sl.style.setProperty('--p',sl.value/10+'%')};sl.onchange=()=>{N.drag=false;if(N.dur)Native.seek(sl.value/1000*N.dur)};
 const r=(await load('reciters.json')||[]).find(z=>z.id===g('reciter','7'));$('#rn').textContent=r?r.name:'';dlIcon();tick();timer=setInterval(tick,200);
},
prayers(){
 const d=JSON.parse(Native.day(0)),w=new Date(d.date+'T12:00'),K=['fajr','sunrise','dhuhr','asr','maghrib','isha'];
 const date=`${t('wd'+w.getDay())} ${L==='en'?w.getDate()+' '+t('gm'+(w.getMonth()+1)):t('gm'+(w.getMonth()+1))+' '+w.getDate()}`;
 const late=!Native.allowed('notifications')||!Native.allowed('battery')||!Native.allowed('exact');
 app.innerHTML=`<div class="scroll"><div class="head"><div class="w"><div style="display:flex;justify-content:space-between;gap:12px;align-items:flex-start"><div><div style="display:flex;gap:6px;font-weight:600;align-items:center">${ic('pin',18)}${e(d.place||t('set_place'))}</div><div style="font-size:14px;color:var(--soft)">${date}<br>${e(d.hijri)}</div></div><button class="pill" data-a="qibla">${ic('compass',22)}${t('qibla')}</button></div>
 ${d.times?`<div style="margin-top:16px;color:var(--soft)">${t('until',{p:t(K[d.next])})}</div><h1 class="big" id="cd"></h1><div>${t(K[d.next])} ${d.nextClock}, ${t('iqamah')} ${d.nextIqamah}</div>`:`<button class="cta" style="margin-top:16px" data-a="locate">${t(d.place?'no_place':'set_place')}</button>`}</div></div>
 <div class="w" style="padding:12px 16px 20px">${late?`<button class="warn" data-go="more">${t('warn_late')}</button>`:''}${d.times?K.map((k,i)=>{const m=g('m_'+k,'athaan');return `<div class="pr ${d.next===i&&d.nextToday?'on':''}"><span>${t(k)}</span><span>${d.times[i]}</span>${i===1?'<span class="ib"></span>':ib('mode:'+k,ic(m,22),t(k)+': '+t(m))}</div>`}).join(''):''}
 <button class="cta mint" style="margin-top:8px" data-a="masjids"><span style="display:flex;gap:10px;align-items:center">${ic('pin',22)}${t('masjids')}</span></button>${d.times?`<p class="note">${d.lanka?t('src_acju',{z:e(zones[d.zone]||'')}):t('src_calc',{z:e(d.method)})}</p>`:''}</div></div>`;
 clearInterval(timer);if(d.nextAt){const f=()=>{const m=Math.ceil((d.nextAt-Date.now())/60000);if(m<=0){clearInterval(timer);setTimeout(()=>cur==='prayers'&&pages.prayers(),1500);return}const c=$('#cd');if(c)c.textContent=m>=60?t('hm',{h:Math.floor(m/60),m:m%60}):t('mins',{m})};f();timer=setInterval(f,1000)}
},
qibla(){
 const q=Native.qibla();if(!q){go('prayers');locate();return}const o=JSON.parse(q);N.q=o;N.hit=false;
 const c=t('nesw').split(','),tk=[...Array(24)].map((_,i)=>`<path d="M150 ${i%6?22:22}V${i%6?30:38}" transform="rotate(${i*15} 150 150)" stroke="#7fae9f" stroke-width="${i%6?2:3}" stroke-linecap="round"/>`).join('');
 const ok=Native.compass(true);
 app.innerHTML=`<div class="bar">${ib('back',ic('back'),t('back'))}<div><h1>${t('qibla')}</h1></div><span class="ib"></span></div><div class="qib"><div class="pill" id="qs" aria-live="polite" style="background:#2d7561;color:var(--page)">${ok?'':t('comp_none',{d:Math.round(o.deg)})}</div>
 <svg viewBox="0 0 300 300" role="img" aria-label="${t('qibla')} ${Math.round(o.deg)}°"><circle cx="150" cy="150" r="140" fill="#0a4737"/><g id="dial">${tk}${c.map((x,i)=>`<g transform="rotate(${i*90} 150 150)"><text x="150" y="62" text-anchor="middle" font-size="20" font-weight="700" fill="${i?'#fffdf7':'#ffd35c'}" class="cd">${x}</text></g>`).join('')}<g transform="rotate(${o.deg} 150 150)"><path d="M150 66l22 50-22-11-22 11z" fill="#ffd35c"/><path d="M150 104V205" stroke="#ffd35c" stroke-width="7" stroke-linecap="round"/><rect x="134" y="12" width="32" height="32" rx="3" fill="#14110d"/><path d="M134 20h32v5h-32zM152 32h7v12h-7z" fill="#ffd35c"/></g></g><circle cx="150" cy="150" r="12" fill="#ffd35c"/><circle cx="150" cy="150" r="5" fill="#0a4737"/></svg>
 <div><div style="font-size:18px">${t('from_north',{d:Math.round(o.deg),p:e(g('place'))})}<br>${t('km',{k:(o.km).toLocaleString('en')})}</div><p id="qn" style="color:var(--soft);margin-top:12px">${ok?t('comp_ok'):''}</p></div></div>`;
},
masjids(){
 app.innerHTML=`<div class="bar" style="background:var(--g);color:var(--page)">${ib('back',ic('back'),t('back'))}<div><h1>${t('masjids')}</h1></div><span class="ib"></span></div><div class="scroll"><div class="w list" id="ml"><p class="note">${t('loading')}</p></div></div>`;Native.nearby();
},
calendar(){
 const n=JSON.parse(Native.today());if(!N.cal)N.cal=[n.y,n.m];const o=JSON.parse(Native.month(...N.cal)),s=new Date(o.start+'T12:00');N.cal=[o.y,o.m];
 const cells=[];for(let i=0;i<s.getDay();i++)cells.push('<span></span>');const evs=[];
 for(let d=1;d<=o.days;d++){const x=new Date(s);x.setDate(x.getDate()+d-1);const ev='e_'+o.m+'_'+d in W.en?'e_'+o.m+'_'+d:'';const now=n.y===o.y&&n.m===o.m&&n.d===d;if(ev)evs.push(`<div class="set"><span><b>${t(ev)}</b></span><span>${x.getDate()} ${t('gm'+(x.getMonth()+1))}</span></div>`);cells.push(`<div class="day ${now?'now':ev?'ev':''}"><b>${d}</b><small${x.getDate()===1?' class="m1"':''}>${x.getDate()}</small></div>`)}
 const z=new Date(s);z.setDate(z.getDate()+o.days-1);const gm=x=>t('gm'+(x.getMonth()+1));
 app.innerHTML=`<div class="head"><div class="w" style="display:flex;align-items:center">${ib('cal:-1',ic('back'),t('back'))}<div style="flex:1;text-align:center"><h1 style="font-size:24px">${t('hm'+o.m)} ${o.y}</h1><small style="color:var(--soft)">${gm(s)===gm(z)?gm(s):gm(s)+', '+gm(z)} ${z.getFullYear()}</small></div>${ib('cal:1',ic('next'),t('next_prayer'))}</div></div><div class="scroll" id="cg"><div class="w" style="padding:14px 14px 24px"><div class="grid" style="margin-bottom:6px">${t('days').split(',').map(x=>`<b style="font-size:13px;color:var(--g)">${x}</b>`).join('')}</div><div class="grid">${cells.join('')}</div>${evs.length?`<div style="margin-top:14px">${evs.join('')}</div>`:''}${o.expected?`<p class="note"><b>${t('expected')}.</b> ${t('expected_why')}</p>`:''}</div></div>`;
 let x0=null;const c=$('#cg');c.ontouchstart=v=>x0=v.touches[0].clientX;c.ontouchend=v=>{const d=v.changedTouches[0].clientX-x0;if(Math.abs(d)>70)calMove(d<0?1:-1)};
},
async duas(){
 app.innerHTML=`<div class="scroll"><div class="head"><div class="w"><h1>${t('duas')}</h1></div></div><div class="w list" id="du"></div></div>`;
 const hl=await load('hadith.json')||[],HL=L==='en'?'en':L;
 let hh='';for(const [k,r] of hl){hh+=`<h2 class="sec" style="font-size:18px">${t(k)}</h2>`+r.map(h=>{const x=h[HL]||h.en;return `<div class="vod" style="margin:10px 0 0;width:100%"><div class="ar" lang="ar" style="font-size:22px">${e(h.ar)}</div><div style="margin-top:8px" ${h[HL]?'':'lang="en"'}>${e(x.text)}</div>${h[HL]?'':`<div class="src">${t('in_english')}</div>`}<div class="src">${e(x.grade)}. ${e(x.by)}</div></div>`}).join('')}
 $('#du').innerHTML=`<div class="seg"><button data-a="dt:q" aria-pressed="true">${t('duas_quran')}</button><button data-a="dt:s" aria-pressed="false">${t('duas_sunnah')}</button></div><div id="dq"><p class="note">${t('duas_note')}</p></div><div id="ds" hidden><p class="note">${t('duas_hnote')}</p>${hh}</div>`;
 const l=await load('duas.json')||[];
 for(const [k,r] of l){if(cur!=='duas')return;let h=`<h2 class="sec" style="font-size:18px">${t(k)}</h2>`;for(const [s,a] of r){const [x,y]=await Promise.all([load('ar/'+s+'.json'),load(g('trans','en')+'/'+s+'.json')]);if(x)h+=`<button class="vod" style="margin:10px 0 0;width:100%" data-a="open:${s}:${a}"><div class="ar" lang="ar">${e(x[a-1])}</div><div>${y?e(y[a-1]):''}</div><div class="src">${e(name(s))} ${s}:${a}</div></button>`}const u=$('#dq');if(u)u.insertAdjacentHTML('beforeend',h)}
},
async more(){
 const K=['fajr','dhuhr','asr','maghrib','isha'],d=JSON.parse(Native.day(0)),rec=await load('reciters.json')||[],src=await load('sources.json')||{};if(cur!=='more')return;
 const y=app.querySelector('.scroll')?app.querySelector('.scroll').scrollTop:0;
 const sel=(k,l,o,v)=>`<label class="set"><span>${l}</span><select data-s="${k}">${o.map(([a,b])=>`<option value="${a}" ${String(a)===String(v)?'selected':''}>${e(b)}</option>`).join('')}</select></label>`;
 const sw=(k,l,df)=>`<button class="set" role="switch" aria-checked="${on(k,df)}" data-a="sw:${k}:${df?1:0}"><span>${l}</span><span class="sw"></span></button>`;
 const pm=(k,l,a)=>{const ok=Native.allowed(k);return `<button class="set" data-a="${ok?'none':a}"><span>${l}</span><b style="color:var(--g)">${ok?t('on'):t('fix')}</b></button>`};
 const tr=['en','si','ta'].filter(x=>src[x]);
 app.innerHTML=`<div class="scroll"><div class="head"><div class="w"><h1>${t('settings')}</h1></div></div><div class="w list">${t('draft')&&L!=='en'?`<p class="warn">${t('draft')}</p>`:''}
 ${sel('lang',t('language'),[['en','English'],['si','සිංහල'],['ta','தமிழ்']],L)}${sel('trans',t('translation'),[...tr.map(x=>[x,src[x].label]),...own().map(x=>['d'+x[0],x[2]])],g('trans','en'))}<button class="set" data-a="moretr"><span>${t('more_tr')}</span>${ic('next',18)}</button>${sel('reciter',t('reciter'),rec.map(r=>[r.id,r.name]),g('reciter','7'))}${sw('large',t('large'),false)}${sw('audhu',t('audhu'),true)}${sw('autonext',t('autonext'),false)}${sw('verseNotif',t('verseNotif'),true)}
 <h2 class="sec">${t('perms')}</h2>${pm('location',t('p_location'),'app')}${pm('notifications',t('p_notif'),'nset')}${pm('battery',t('p_battery'),'bat')}${Native.hasLive()?pm('live',t('p_live'),'lset'):''}
 <h2 class="sec">${t('reminders')}</h2>${K.map(k=>sel('m_'+k,t(k),['athaan','sound','vibrate','silent','off'].map(m=>[m,t(m)]),g('m_'+k,'athaan'))).join('')}<h2 class="sec">${t('athaan')}</h2>${[0,1].map(f=>{const o=Native.ownAthaan(!!f);return `<div class="set"><span><b>${t(f?'ath_fajr':'athaan')}</b><br><small>${o?t('ath_own'):f?'Ahmed Nawaf Al-Majlad':'Ahmed Al-Kourdi'}</small></span><button class="pill" data-a="ath:${f}">${t('test')}</button></div><button class="set" data-a="${o?'athreset':'athown'}:${f}"><span>${t(o?'ath_reset':'ath_choose')}</span>${ic('next',18)}</button>`}).join('')}${sw('athaanAlways',t('ath_always'),false)}<p class="note">${t('ath_note')}</p>${sw('countdown',t('countdown'),true)}${sw('votd',t('votd_on'),true)}${sw('jumuah',t('jumuah_on'),true)}${sw('kahf',t('kahf'),true)}
 <h2 class="sec">${t('widgets')}</h2><button class="set" data-a="wadd"><span>${t('w_add')}</span>${ic('next',18)}</button>${sw('bigGlass',t('w_glass'),false)}
 <h2 class="sec">${t('iq_after')}</h2>${K.map(k=>sel('iq_'+k,t(k),[...Array(13)].map((_,i)=>[i*5,i*5]),g('iq_'+k,{fajr:30,maghrib:10}[k]||15))).join('')}<p class="note">${t('iq_note')}</p>
 <h2 class="sec">${t('place')}</h2><button class="set" data-a="locate"><span>${e(d.place||t('set_place'))}</span><b style="color:var(--g)">${t('update_place')}</b></button>${d.lanka?sel('zone',t('zone'),[['',t('auto')],...Object.keys(zones).sort().map(z=>[z,zones[z]])],g('zone')):sw('hanafi',t('hanafi'),false)}${sel('hijriAdj',t('hijri_adj'),[-2,-1,0,1,2].map(x=>[x,x>0?'+'+x:x]),g('hijriAdj','0'))}
 <h2 class="sec">${t('about')}</h2><div class="note" lang="en">Quran ${e(Native.version())}. Built by Tuan Naziq Abdeen with Claude.<br><br>Arabic text: King Fahd Complex encoding, Hafs. Checked against a second copy in every build.<br>${tr.map(x=>e(src[x].credit)).join('<br>')}<br>Recitation and verse timings: quran.com and QuranicAudio. A'udhu billah: EveryAyah.<br>Everyday duas: HadeethEnc.com.<br>More translations: quran.com. Masjids: © OpenStreetMap contributors. Your phone looks up the name of your town, and your location is sent to OpenStreetMap when you open the masjid list.<br>Athaan: Ahmed Al-Kourdi. Fajr: Ahmed Nawaf Al-Majlad. Both published by IslamWeb (islamweb.net), used without profit as IslamWeb allows, volume levelled.<br>Prayer times in Sri Lanka: All Ceylon Jamiyyathul Ulama timetable. This is not an official ACJU app.<br>Fonts: Amiri, Figtree, Noto Sans (SIL Open Font License).<br><br>Hijri dates: in Sri Lanka each new month follows the announced moon sighting. After an announcement at the end of the month the calendar is updated online and the app picks it up by itself, with no new install. If a month has not been updated, or you have a concern about anything in the app, please ask at github.com/tuannaziq/quran-app/issues.</div></div></div>`;
 app.querySelector('.scroll').scrollTop=y;
}};
let zones={};
const calMove=n=>{N.cal[1]+=n;if(N.cal[1]>12){N.cal[1]=1;N.cal[0]++}if(N.cal[1]<1){N.cal[1]=12;N.cal[0]--}pages.calendar()};
const ms=x=>{x=Math.max(0,Math.floor(x/1000));const h=Math.floor(x/3600),m=Math.floor(x/60)%60;return (h?h+':'+String(m).padStart(2,'0'):m)+':'+String(x%60).padStart(2,'0')};
function tick(){
 if(cur!=='player')return;const st=JSON.parse(Native.state());
 if(st.s!==sur&&st.playing&&!N.jump){if(N.follow===sur){sur=st.s;N.follow=st.s;pages.player();return}}
 const mine=st.s===sur&&(st.playing||N.started===sur);if(st.playing&&st.s===sur)N.follow=sur;
 const a=mine?st.a:N.pick,key=a+'|'+mine;
 if(key!==shown){shown=key;app.querySelectorAll('#page .on').forEach(x=>x.classList.remove('on'));const v=app.querySelector(`#page [data-v="${a}"]`);if(v){v.classList.add('on');const p=$('#page'),r=v.getBoundingClientRect(),q=p.getBoundingClientRect();if(r.top<q.top+10||r.bottom>q.bottom-10)p.scrollBy({top:r.top-q.top-Math.max(20,(q.height-r.height)/3),behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth'})}
  $('#tl').textContent=t('verse_x',{x:sur+':'+a});$('#tx').textContent=N.tr?N.tr[a-1]:'';$('#tr').scrollTop=0;N.pick=a}
 const b=$('.pp'),pl=st.playing&&st.s===sur;if(b.dataset.p!==String(pl)){b.dataset.p=pl;b.innerHTML=so(pl?PAUSE:PLAY,32);b.setAttribute('aria-label',t(pl?'pause':'play'))}
 const dur=mine?st.dur:0,pos=mine?st.pos:0;N.dur=dur;$('#t0').textContent=ms(pos);$('#t1').textContent=ms(dur);const sl=app.querySelector('input');if(!N.drag){sl.value=dur?pos/dur*1000:0;sl.style.setProperty('--p',sl.value/10+'%')}
 if(st.dl===String(sur)){const x=app.querySelector('[data-a=dl]');x.innerHTML=`<b style="font-size:13px">${st.pct}%</b>`;N.dling=true}else if(N.dling){N.dling=false;dlIcon()}
 if(st.error&&st.error!==N.err)toast(t(st.error));N.err=st.error;
}
// Controls at the bottom of every main screen while something is playing or paused
let mk='';
function mini(){
 if(!W.en)return;
 const m=$('#mini'),st=JSON.parse(Native.state()),show=st.active&&!$('#nav').hidden,c=$('#cont');if(c)c.hidden=!!st.active;
 if(m.hidden!==!show){m.hidden=!show;mk=''}if(!show)return;
 const k=[st.s,st.a,st.playing,L,g('reciter','7')].join();if(k===mk)return;mk=k;
 m.innerHTML=`<button class="g1" data-a="nowp"><b>${e(name(st.s))} ${st.s}:${st.a}</b><small>${e((N.recs||[]).filter(r=>r.id===g('reciter','7')).map(r=>r.name)[0]||'')}</small></button>${ib('mtog',so(st.playing?PAUSE:PLAY,26),t(st.playing?'pause':'play'))}${ib('mstop',ic('x',22),t('stop'))}`;
}
setInterval(()=>{if(!document.hidden)mini()},400);
const have=()=>JSON.parse(Native.downloaded()).includes(sur);
function dlIcon(){const b=app.querySelector('[data-a=dl]');if(b){b.innerHTML=ic(have()?'ok':'down');b.setAttribute('aria-label',t(have()?'downloaded':'download'))}}
window.gotMasjids=l=>{if(cur!=='masjids')return;const b=`<button class="cta mint" style="margin-top:14px" data-a="maps"><span>${t('in_maps')}</span></button>`;N.ms=(l||[]).sort((a,b)=>a[1]-b[1]).slice(0,60);
 $('#ml').innerHTML=(l===null?`<p class="note">${t('need_net')}</p>`:!l.length?`<p class="note">${t('no_masjids')}</p>`:N.ms.map((m,i)=>`<button class="row" data-a="dir:${i}"><span class="num"><svg width="22" height="22" viewBox="0 0 24 24" aria-hidden="true" style="transform:rotate(${m[2]}deg)"><path d="M12 3l6 17-6-4-6 4z" fill="currentColor"/></svg></span><span class="g1"><b dir="auto">${e(m[0]||t('masjid'))}</b><small>${m[1]<1000?Math.round(m[1]/10)*10+' m':(m[1]/1000).toFixed(1)+' km'}</small></span>${ic('next',18)}</button>`).join('')+`<p class="note">${t('osm')}</p>`)+b};
const own=()=>{try{return JSON.parse(g('ownTr','[]'))}catch(x){return []}};
window.gotTranslations=l=>{N.trl=l;if(!$('#tl2'))return;if(!l){$('#tl2').innerHTML=`<p class="note">${t('need_net')}</p>`;return}l.sort((a,b)=>a[1].localeCompare(b[1])||a[2].localeCompare(b[2]));drawTr('')};
const drawTr=q=>{const x=$('#tl2');if(x&&N.trl)x.innerHTML=N.trl.filter(y=>(y[1]+' '+y[2]).toLowerCase().includes(q.toLowerCase())).map(y=>`<button class="set" data-a="gettr:${y[0]}"><span><b>${e(y[1].replace(/^./,c=>c.toUpperCase()))}</b><br><small>${e(y[2])}</small></span>${own().some(z=>z[0]===y[0])?ic('ok'):ic('down')}</button>`).join('')};
window.translationDone=(id,ok)=>{N.trb=0;if(!ok){toast(t('dl_failed'));drawTr('');return}const x=(N.trl||[]).find(y=>y[0]===id);if(x&&!own().some(y=>y[0]===id))Native.set('ownTr',JSON.stringify([...own(),[id,x[1],x[1].replace(/^./,c=>c.toUpperCase())+', '+x[2]]]));for(const k in cache)if(k.startsWith('d'+id+'/'))delete cache[k];Native.set('trans','d'+id);closeSheet();if(cur==='more')pages.more();toast(t('downloaded').split('.')[0]+'.')};
window.athaanPicked=ok=>{toast(t(ok?'ath_ok':'ath_bad'));if(cur==='more')pages.more()};
window.downloadDone=(s,ok)=>{if(!ok)toast(t('dl_failed'));if(cur==='player')dlIcon()};
function start(v){N.started=sur;N.pick=v;shown='';Native.play(sur,v)}
function sheet(title,html){const s=$('#sheet');s.innerHTML=`<div role="dialog" aria-modal="true" aria-label="${e(title)}"><header><span>${e(title)}</span>${ib('close',ic('x'),t('close'))}</header>${html}</div>`;s.hidden=false;const o=s.querySelector('.on');if(o)o.scrollIntoView({block:'center'})}
function closeSheet(){if($('#sheet [data-a=athstop]'))Native.stopAthaan();$('#sheet').innerHTML='';$('#sheet').hidden=true}
function locate(){if(!Native.allowed('location')){Native.ask('location');return}toast(t('finding'));Native.locate()}
window.asked=(w,ok)=>{if(cur==='start'){if(w==='location'&&ok)Native.locate();stepNext()}else if(w==='location'){if(ok)locate();else Native.appSettings()}};
window.located=ok=>{if(!ok&&cur!=='start')toast(t('no_place'));if(['prayers','more'].includes(cur))pages[cur]();else if(cur==='qibla')pages.qibla()};
function stepNext(){step++;while(step<4&&Native.allowed([0,'location','notifications','battery'][step])){if(step===1)Native.locate();step++}if(step>3){Native.set('done','1');go('surahs')}else pages.start()}
let ang=null;
window.heading=(h,acc,tilt)=>{
 if(cur!=='qibla')return;const d=((N.q.deg-h+540)%360)-180,di=$('#dial');if(!di)return;
 if(ang===null)ang=-h;let x=((-h-ang+540)%360)-180;ang+=x*.35;di.setAttribute('transform',`rotate(${ang} 150 150)`);
 const flat=tilt<40,good=Math.abs(d)<=3&&flat&&acc>1,s=$('#qs');
 s.textContent=!flat?t('comp_flat'):Math.abs(d)<=3?t('facing'):t(d<0?'turn_left':'turn_right');s.style.background=good?'var(--y)':'#2d7561';s.style.color=good?'var(--ink)':'var(--page)';
 $('#qn').textContent=acc<2?t('comp_bad'):t('comp_ok');if(good&&!N.hit)Native.buzz();N.hit=good;
};
const acts={
 async lang(l){Native.set('lang',l);Native.set('trans',l);await lang(l);stepNext()},
 allow(){step===3?Native.askBattery():Native.ask(step===1?'location':'notifications')},skip(){stepNext()},
 back(){window.back()},close:closeSheet,none(){},
 wadd(){Native.addWidget()},nowp(){const s=JSON.parse(Native.state());sur=s.s;N.jump=0;push('player')},mtog(){Native.player('toggle');setTimeout(mini,150)},mstop(){N.started=0;Native.player('stop');setTimeout(mini,150)},
 resume(){sur=+g('lastS','1');N.jump=+g('lastA','1');push('player')},
 open(s,a){sur=+s;N.jump=+a;push('player')},
 toggle(){const st=JSON.parse(Native.state());if(st.s===sur&&(st.playing||N.started===sur&&st.dur))Native.player('toggle');else start(N.pick)},
 next(){step1(1)},prev(){step1(-1)},
 verses(){sheet(t('choose_verse'),`<div class="vg">${[...Array(N.len)].map((_,i)=>`<button data-a="verse:${i+1}" ${i+1===N.pick?'class="on"':''}>${i+1}</button>`).join('')}</div>`)},
 verse(v){closeSheet();start(+v)},
 async reciters(){const r=await load('reciters.json')||[],c=g('reciter','7');sheet(t('choose_reciter'),`<div class="scroll">${r.map(x=>`<button class="set" data-a="rec:${x.id}"><span>${e(x.name)}</span>${x.id===c?ic('ok'):''}</button>`).join('')}</div>`)},
 rec(i){const p=JSON.parse(Native.state()),was=p.playing&&p.s===sur;Native.set('reciter',i);closeSheet();N.jump=N.pick;pages.player().then(()=>{if(was)start(N.pick)})},
 dl(){if(have()){Native.delete(sur);dlIcon()}else Native.download(sur)},
 qibla(){push('qibla')},locate,masjids(){Native.qibla()?push('masjids'):locate()},maps(){if(!Native.masjids())toast(t('no_maps'))},dir(i){const m=N.ms[i];if(!Native.directions(m[3],m[4],m[0]||t('masjid')))toast(t('no_maps'))},
 ath(f){Native.testAthaan(f==='1');sheet(t('athaan'),`<p class="note" style="font-size:16px">${t('ath_note')}</p><button class="cta" style="justify-content:center" data-a="athstop">${t('stop')}</button>`)},athstop(){Native.stopAthaan();closeSheet()},athown(f){Native.pickAthaan(f==='1')},athreset(f){Native.resetAthaan(f==='1');pages.more()},
 moretr(){sheet(t('more_tr'),`<input class="search" type="search" style="background:var(--mint);margin:0 0 6px;flex:none" placeholder="${t('find')}" aria-label="${t('find')}"><div class="scroll" id="tl2"><p class="note">${t('loading')}</p></div>`);$('#sheet .search').oninput=x=>drawTr(x.target.value);N.trl?gotTranslations(N.trl):Native.translations()},
 gettr(i){i=+i;if(own().some(z=>z[0]===i)){Native.set('trans','d'+i);closeSheet();pages.more();return}if(N.trb)return;N.trb=1;toast(t('loading'));Native.getTranslation(i)},
 mode(k){const m=['athaan','sound','vibrate','silent','off'];Native.set('m_'+k,m[(m.indexOf(g('m_'+k,'athaan'))+1)%5]);toast(t(k)+': '+t(g('m_'+k,'athaan')));pages.prayers()},
 dt(x){$('#dq').hidden=x!=='q';$('#ds').hidden=x!=='s';app.querySelectorAll('.seg button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.a==='dt:'+x));app.querySelector('.scroll').scrollTop=0},
 cal(n){calMove(+n)},sw(k,d){Native.set(k,on(k,d==='1')?'0':'1');pages.more()},
 app(){Native.appSettings()},nset(){Native.notificationSettings()},lset(){Native.liveSettings()},
 bat(){sheet(t('p_battery'),`<p class="note" style="font-size:16px">${t('p_battery_why')}</p><button class="cta" style="justify-content:center" data-a="bat1">${t('allow')}</button><p class="note" style="font-size:16px">${t('battery_how')}</p><button class="cta mint" data-a="app">${t('open_settings')}</button>`)},bat1(){closeSheet();Native.askBattery()}
};
function step1(n){const st=JSON.parse(Native.state());if(st.playing&&st.s===sur)Native.player(n>0?'next':'prev');else{N.started=0;N.pick=Math.max(1,Math.min(N.len,N.pick+n));shown=''}}
document.addEventListener('click',x=>{
 if(x.target.id==='sheet'){closeSheet();return}
 const b=x.target.closest('[data-go]');if(b){go(b.dataset.go);return}
 const v=x.target.closest('#page [data-v]');if(v){start(+v.dataset.v);return}
 const a=x.target.closest('[data-a]');if(a){const [f,...r]=a.dataset.a.split(':');acts[f](...r)}
});
document.addEventListener('change',async x=>{const k=x.target.dataset&&x.target.dataset.s;if(!k)return;Native.set(k,x.target.value);if(k==='lang'){/^d/.test(g('trans','en'))||Native.set('trans',x.target.value);await lang(x.target.value);nav()}pages.more()});
(async()=>{W=await (await fetch('/words.json')).json();zones=(await load('acju-zones.json')||{zones:{}}).zones;N.recs=await load('reciters.json')||[];await lang(g('lang','en'));if(g('done')){Native.allowed('location')&&!g('lat')&&Native.locate();await go('surahs')}else await go('start');booted()})();
