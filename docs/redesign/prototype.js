const lines={
  dot:'M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16M12 10v4',
  left:'M15 5l-7 7 7 7',right:'M9 5l7 7-7 7',down:'M5 9l7 7 7-7',arrow:'M5 12h14m-6-6 6 6-6 6',
  pin:'M12 22S4.5 15.4 4.5 9.6a7.5 7.5 0 1 1 15 0C19.5 15.4 12 22 12 22ZM15 9.5a3 3 0 1 1-6 0 3 3 0 1 1 6 0Z',
  ok:'M4 12l5 5L20 6',x:'M6 6l12 12M18 6 6 18',zoom:'M3 9V4h6m6 0h6v5m0 6v5h-6m-6 0H3v-5',
  edit:'M4 20l1-5L16 4a2.8 2.8 0 0 1 4 4L9 19Z M14 6l4 4M12 20h8',
  home:'M3 10l9-7 9 7v9q0 2-2 2h-4v-7H9v7H5q-2 0-2-2Z',
  bank:'M3 4Q8 3 12 6q5-3 9-2v15q-5-1-9 2-4-3-9-2ZM12 6v15',
  score:'M3 18V6a3 3 0 0 1 3-3h12a3 3 0 0 1 3 3v12a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3Zm5-2v-4m4 4V8m4 8v-6',
  filter:'M4 6h8m4 0h4M4 18h4m4 0h8M16 6a2 2 0 1 1-4 0 2 2 0 1 1 4 0ZM12 18a2 2 0 1 1-4 0 2 2 0 1 1 4 0Z',
  grid:'M3 3h7v7H3ZM14 3h7v7h-7ZM3 14h7v7H3ZM14 14h7v7h-7Z',
  clock:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM12 7v6l3 2',
  check:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM8 12l3 3 5-6'
}
const icon=(name,size=20)=>`<svg width="${size}" height="${size}" viewBox="0 0 24 24" aria-hidden="true" class="${name==='down'?'chev':''}" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="${lines[name]}"/></svg>`
const art={
    route:`<path fill="#128666" d="M4 18l17-9 22 7 15-6 2 39-18 8-22-8-16 6z"/><path fill="#b1efd1" d="M4 15l17-8v39L4 52z"/><path fill="#53c49d" d="M21 7l22 7v39l-22-7z"/><path fill="#95e6c2" d="M43 14l15-7 2 39-17 7z"/><path stroke="#fff" fill="none" stroke-width="4.5" d="M6 36l14-9 22 5 16-13M21 7v39M7 16l36 36"/><path fill="#006b57" d="M42 42S28 27 28 19a14 14 0 1 1 28 0c0 8-14 23-14 23Z"/><circle cx="42" cy="19" r="6" fill="#ffe683"/>`,
    timer:`<rect x="24" y="2" width="15" height="7" rx="3" fill="#e48b1b"/><path stroke="#e48b1b" stroke-width="6" d="M32 7v8M51 16l4-5"/><circle cx="32" cy="36" r="25" fill="#f08722"/><circle cx="32" cy="33" r="25" fill="#ffc34e"/><circle cx="32" cy="33" r="19" fill="#fffce9"/><path fill="#fedd87" d="M32 15a18 18 0 0 1 17 22l-17-4z"/><path stroke="#143f50" stroke-width="3.8" d="M32 20v13l10 5"/><circle cx="32" cy="33" r="3.8" fill="#143f50"/>`,
    book:`<g transform="rotate(-10,30,32)"><rect x="10" y="7" width="39" height="50" rx="6" fill="#cf4c35"/><rect x="12" y="8" width="38" height="46" rx="5" fill="#fff5dd"/><rect x="13" y="5" width="39" height="45" rx="6" fill="#ff8067"/><path stroke="#a23f36" stroke-width="2.5" d="M18 6v42"/><rect x="23" y="15" width="22" height="6" rx="2" fill="#fff5e2"/><path stroke="#fff5e2" stroke-width="3" d="M25 27h12"/></g><circle cx="47" cy="45" r="13" fill="#ffeddc"/><path stroke="#ca3e29" stroke-width="4.5" d="M42 40l10 10m0-10L42 50"/>`,
    recall:`<g transform="rotate(-11,30,30)"><rect x="6" y="10" width="41" height="43" rx="6" fill="#9293e9"/><rect x="8" y="9" width="40" height="41" rx="6" fill="#c4c4ff"/></g><g transform="rotate(10,35,35)"><rect x="16" y="12" width="41" height="44" rx="7" fill="#3e63b6"/><rect x="16" y="9" width="41" height="44" rx="7" fill="#658eea"/><path fill="#fff" d="M35 14l4 10 10 4-10 4-4 10-4-10-10-4 10-4z"/><path stroke="#cce6ff" stroke-width="3" d="M27 47h21"/></g>`,
    signal:`<g transform="rotate(9 35 32)"><path fill="#638ba5" d="M28 42h7v23h-7z"/><path d="M20 16H8q3 9 13 10M20 30H8q3 9 13 10M20 44H8q3 9 13 10M43 16h12q-3 9-13 10M43 30h12q-3 9-13 10M43 44h12q-3 9-13 10" fill="#467798"/><rect x="18" y="4" width="27" height="55" rx="10" fill="#234c66"/><rect x="19" y="4" width="23" height="52" rx="9" fill="#386280"/><circle cx="30.5" cy="15" r="6" fill="#ff836c"/><circle cx="30.5" cy="30" r="6" fill="#ffda72"/><circle cx="30.5" cy="45" r="6" fill="#6ee6b7"/></g><path fill="#f6bb3c" d="M48 2l2 5 5 2-5 2-2 5-2-5-5-2 5-2z"/>`,
    bridge:`<circle fill="#ffc262" cx="42" cy="23" r="14"/><path fill="#fffbeb" d="M14 20a7 7 0 0 1 8-7 10 10 0 0 1 19 4h-7v4H14Z"/><path fill="#669c88" d="M14 51q5-20 16-12 10-16 18-3 14-15 18 4v21H15Z"/><path fill="#fffae4" d="M32 46V30h25v16Z"/><path fill="#194c54" d="M23 30q9-1 14-10h14q4 7 13 10zm13 4h5v7h-5zm9 0h6v7h-6z"/><path fill="#d69755" d="M1 51q31-20 63-6v15H48q-7-19-22 1H1Z"/><path fill="none" stroke="#236573" stroke-width="4" d="M2 52Q34 31 64 46"/><path stroke="#59bfa8" stroke-width="3.5" d="M5 60h38m5 0h16"/>`,
    notebook:`<path d="M3 44q17-3 31 13c11-9 17-10 28-10v6q-18-1-28 8-14-10-31-11Z" fill="#2a8871"/><g transform="rotate(10 32 33)"><rect x="11" y="9" width="38" height="46" rx="5" fill="#298f7a"/><rect x="13" y="6" width="39" height="46" rx="5" fill="#fffdf6"/><path stroke="#107761" stroke-width="3" d="M20 4v7M28 4v7M36 4v7M44 4v7"/><path stroke="#7ba8a2" stroke-width="2" d="M22 22h20M22 29h12M22 36h16"/><circle cx="45" cy="40" r="11" fill="#ffb449"/><path d="M40 40l4 4 7-9" fill="none" stroke="#7a3f0c" stroke-width="2.5"/></g><path fill="#ed8042" d="M54 5l2 5 5 2-5 2-2 5-2-5-5-2 5-2z"/>`
}
const graphic=k=>`<svg class="${k==='notebook'?'book':''}" viewBox="0 0 64 64" aria-hidden="true" stroke-linecap="round" stroke-linejoin="round">${art[k]}</svg>`

const phones=Array.from(document.querySelectorAll('.phone'))
const ui=id=>document.getElementById(id)
const ABC='ABCD'
const img=id=>'../../shared/src/commonMain/assets/bank/'+id+'.png'
const tag=(s,cl='sub')=>`<span class="${cl}">${s}</span>`
const btn=(action,label,cl='',attrs='')=>`<button data-act="${action}" class="${cl}" ${attrs}>${label}</button>`
const section=(title,action,label)=>`<div class="section split"><h3>${title}</h3>${btn(action,label+icon('right',15),'link')}</div>`
const nav=v=>`<nav class="panelnav">${[['home','学习'],['bank','题库'],['score','成绩']].map(([k,label])=>btn('root:'+k,icon(k)+label,k===v?'here':'')).join('')}</nav>`
const bar=(title,action='',label='')=>`<div class="appbar">${btn('back',icon('left',22),'back','aria-label="返回"')}<h2>${title}</h2>${action?btn(action,label,'badge'):'<div style="width:48px"></div>'}</div>`
const city=s=>btn('pop:city',icon('pin')+(s.city||'选择考区')+icon('down'),'city')
const rights=`<p class="info">非官方学习题 · 题库 20261224.1<br>核查基准日 2026-12-24 · 未涵盖全部考点</p>`
const empty=(title,text,act='root:home',label='回到学习')=>`<div class="empty"><h3>${title}</h3><p>${text}</p>${btn(act,label,'cta')}</div>`
const phonePage=(body,end='')=>`<div class="page">${body}</div>${end}`
const foot=(left,right)=>`<div class="foot">${left}${right}</div>`
const region=id=>id.startsWith('JS')?'江苏':'全国'
const images=s=>Object.keys(bank).filter(i=>bank[i].alt && (s.city||region(i)==='全国'))
const rows=[
  ['T005','自测',3],['JS001','练习',2],['P061','自测',2],['T065','练习',1],
  ['T034','练习',1],['T001','自测',1]
]
const available=(s,corrected=false)=>s.first?[]:rows.slice(...(corrected?[4,6]:[0,4])).filter(([i])=>s.city||region(i)==='全国')
const filtered=s=>available(s,s.corrected).filter(([id,src])=>(!s.src||src===s.src)&&(!s.area||s.area===region(id)))
const thumb=id=>bank[id].alt?`<img alt="" src="${img(id)}">`:`<span class="thumb">${icon('bank')}</span>`
const item=([i,src,n])=>btn('detail:'+i,thumb(i)+`<div><b>${bank[i].topic}</b>${tag(src+' · '+region(i)+' · '+bank[i].category)}</div>`+tag('错 '+n+' 次','wrong')+icon('right'),'list')
function home(s){
  const pending=available(s),total=s.city?292:262
  const hero=s.resume?
    `<span class="heroCaption">南京自测 · 已答 63 / 100</span><div class="fig"><b>12:36</b>剩余</div>${btn('pop:resume',(s.city==='南京'?'继续自测':'切回南京并续考')+icon('arrow'))}`:
    s.first?`<span class="heroCaption">随机练习</span><div class="fig"><b>10</b>题一轮</div>${btn('start','开始练习'+icon('arrow'))}`:
    `<span class="heroCaption">全国随机 · 第 4 题</span><div class="fig"><b>03</b>/ 10 已答</div>${btn('start','继续练习'+icon('arrow'))}`
  const used=s.first?0:s.city==='南京'?86:s.city?79:73
  return `<div class="appbar"><div class="row"><span class="brand">科目一</span>${tag('C1/C2 初次申领')}</div>${city(s)}</div>`+
  phonePage(`<div class="hero ${s.resume?'time':''}">${hero}</div>
    <div class="meter"><div class="split"><span>已练 <b>${used}</b> / ${total} 题</span><span>待重练 <b>${pending.length}</b> 题</span></div><div class="track"><i style="width:${used*100/total}%"></i></div></div>
    ${s.city?'':'<p class="info">当前仅全国题，选择南京或昆山后加入地方题。</p>'}
    <div class="edition">非官方学习题 · 20261224.1 · 核查 2026-12-24</div>
    <div class="quick">${[[s.resume?'start':'pop:practice','route',s.resume?'继续练习':'练习设置'],['pop:test','timer','限时自测'],['book','book','错题本'],['pop:recall','recall','背诵卡']].map(([a,k,t])=>btn(a,graphic(k)+t)).join('')}</div>
    ${section('专项学习','root:bank','全部题库')}
    <div class="pair">${btn('cards:images','<b>看图速记</b>'+tag(images(s).length+' 题')+graphic('signal'))}${btn(s.city?'cards:js':'pop:city','<b>江苏法规</b>'+tag(s.city?'全省 22 题':'先选考区')+graphic('bridge'))}</div>
    ${s.first?'':section('最近错题','book','错题本')+pending.slice(0,2).map(item).join('')}
    <div class="info">学习资料未涵盖全部考点</div>`,nav('home'))
}
function book(s){
  const list=filtered(s),n=filtered({...s,corrected:false}).length
  return bar('错题本','pop:rule','归集规则')+phonePage(`<div class="bookhero">${graphic('notebook')}<div class="fig">待重练 <b>${n}</b> 题</div>${btn(n?'retry':s.first?'start':'clear',(n?'开始重练':s.first?'去练习':'清除筛选')+icon('arrow',17),'cta')}</div>
    <div class="tabs">${['待重练','已纠正'].map((t,i)=>btn('tab:'+i,t+' '+available(s,!!i).length,s.corrected===!!i?'active':'')).join('')}</div>
    <div class="picker split">${btn('pop:src',icon('filter')+(s.src?s.src+'错题':'全部来源')+icon('down'))}${btn('pop:area',(s.area||'全部范围')+icon('down'))}</div>
    ${list.length?list.map(item).join(''):s.first?empty('还没有错题','练习和交卷后答错的题会收在这里。','start','做一轮练习'):empty('当前筛选下没有题目','试试其他来源或范围。','clear','清除筛选')}
    <p class="info">${s.city||'未选考区'} · ${s.city?'全国、江苏及适用属地':'仅全国题'}<br>同一题只列一次，按最近作答区分状态。</p>`)
}

function paper(s){
  const {v,ids,index,answer,shown}=s.p,id=ids[index],q=bank[id]
  const recall=v==='cards',detail=v==='detail',exam=v==='exam'
  const correct=q.options.findIndex(o=>!o[1]),wrong=answer>=0&&answer!==correct
  const title=detail?'错题解析':exam?'南京自测':s.p.label
  const appbar=bar(title,exam?'pop:resume':detail?'cards:one':'pop:progress',exam?'剩余 12:36':detail?'背这题':icon('grid',18)+(recall?'进度':'题号'))
  const total=exam?100:ids.length,number=exam?64:index+1
  const progress=`<div class="progress">${ids.map((_,i)=>`<i class="${i<index?'done':i===index?'now':''}"></i>`).join('')}</div>`
  const scene=q.alt?btn('pop:zoom',`<img src="${img(id)}" alt="${q.alt}"><span class="zoomicon">${icon('zoom',19)}</span>`,'scene','aria-label="放大题图。'+q.alt+'"'):''
  const options=q.options.map(([txt],i)=>{
    const a=answer===i,state=shown?(correct===i?'correct':a?'incorrect':''):a?'selected':''
    const content=`<span>${ABC[i]}</span>${txt}${state?icon(state==='incorrect'?'x':state==='selected'?'dot':'ok',19):''}`
    return (shown||recall)?`<div class="option ${state}">${content}</div>`:btn('pick:'+i,content,'option '+state,'aria-pressed="'+a+'"')
  }).join('')
  const feedback=shown?`<div class="explain">
    ${wrong?`<div class="note error"><h3>${icon('x')}你的选择 · ${ABC[answer]}</h3><b>${q.options[answer][0]}</b><p>${q.options[answer][1]}</p></div>`:''}
    <div class="note"><h3>${icon('check')}${!wrong&&!recall?'回答正确':'正确答案'} · ${ABC[correct]}</h3><b>${q.options[correct][0]}</b><p>${q.reason}</p></div>
    <details><summary>各选项为什么错</summary>${q.options.map(([t,m],i)=>m?`<p><b>${ABC[i]}　${t}</b><br>${m}</p>`:'').join('')}</details>
    <div class="info">《${q.title}》${q.article}<br>复核日 ${q.date} · ${id}</div></div>`:''
  const head=`<div class="qhead split"><div class="row">${tag(q.options.length===2?'判断题':'单选题','tag')}${region(id)}${exam?'':' · '+q.category}</div>${detail?'':`<span><strong>${String(number).padStart(2,'0')}</strong> / ${total}</span>`}</div>`
  const last=index===ids.length-1
  const primary=exam?btn('pop:demo','下一题','cta'):detail?btn('context','看原题','cta'):!shown?btn('reveal',recall?'揭晓答案':'提交答案','cta',!recall&&answer<0?'disabled':''):btn(last?'back':'step:1',last?'返回':recall?'下一张':'下一题','cta')
  const secondary=recall?btn('step:-1','上一张','secondary',index===0?'disabled':''):detail?btn('back','返回','secondary'):shown?btn('context','看原题','secondary'):btn('back',exam?'暂离':'退出','secondary')
  return appbar+(detail||exam?'':progress)+phonePage(shown?`<h3 class="feedbackTitle">${q.topic}</h3>${detail?tag('最近错选 · '+rows.find(r=>r[0]===id)[1]+'　累计错 '+rows.find(r=>r[0]===id)[2]+' 次'):tag('第 '+number+' / '+total+' 题 · '+region(id))}${feedback}<details class="context"><summary>回看题干与选项</summary>${head}<h3 class="question">${q.stem}</h3>${scene}${options}</details>`:head+`<h3 class="question">${q.stem}</h3>${scene}${options}`,foot(secondary,primary))
}
function library(s){
  const score=s.p.v==='score'
  const records=`<h3>最近自测</h3>${[['南京',92,100,'38 分 20 秒'],['昆山',17,20,'7 分 17 秒']].map(([c,n,l,t])=>btn('pop:result:'+c,`<div><b>${c} · ${l} 题</b>${tag('用时 '+t+' · 主动交卷')}</div><strong>${n} / ${l}</strong>`+icon('right'),'list')).join('')}<p class="info">仅本机最近 20 场 · 分数为演示数据</p>`
  const library=`<div class="bookhero">${graphic('notebook')}<div class="fig">可查阅 <b>${s.city?292:262}</b> 题</div>${btn('cards:images','看图速记'+icon('arrow'),'cta')}</div>
    ${rights}${section('按范围查看','pop:city','切换考区')}
    ${[['全国','262 题','all'],...(s.city?[['江苏全省','22 题','js'],[s.city==='南京'?'南京':'苏州全市 · 适用昆山','8 题','local']]:[])].map(([name,n,k])=>btn(k==='local'?'pop:demo':'cards:'+k,'<div><b>'+name+'</b></div>'+tag(n)+icon('right'),'list')).join('')}
    <p class="info">原型只收录了 18 道图题和 2 道文字题。点击范围可预览节选。</p>`
  return `<div class="appbar"><span class="brand">${score?'成绩':'题库'}</span>${city(s)}</div>`+phonePage(score?s.first?empty('暂无自测成绩','完成一场自测后，在这里回顾用时和错题。'):records:library,nav(s.p.v))
}

function modal(s,key,arg){
  const p=s.p,cur=p.ids?.[p.index],pick=(act,label)=>btn(act,label+icon('right',18),'list')
  let title='',text=''
  const go=(a,l)=>btn(a,l,'cta')
  switch(key){
    case 'city':
      title='考试地'
      text='<p>全国题适用于两地。选择后加入江苏 22 题和对应属地 8 题。</p>'+pick('city:南京','江苏 · 南京')+pick('city:昆山','江苏 · 昆山')+pick('city:','暂不选择 · 仅全国')
      break
    case 'src':
      title='按错选来源筛选'
      text=pick('src:','全部来源')+pick('src:练习','练习错过')+pick('src:自测','自测错过')
      break
    case 'area':
      title='按适用范围筛选'
      text=pick('area:','全部范围')+pick('area:全国','全国')+(s.city?pick('area:江苏','江苏全省'):'')
      break
    case 'rule':
      title='错题如何归集'
      text='<p>练习或自测交卷后答错的题，按最近一次作答分为待重练、已纠正。未作答的题不会收录。来源筛选看你在哪里错过，同题只列一次。</p>'+go('close','知道了')
      break
    case 'zoom':
      title='查看题图'
      text=`<div class="scroller"><img src="${img(cur)}" alt="${bank[cur].alt}"></div><p>左右滑动查看全图。${bank[cur].alt}</p>`+go('close','收起题图')
      break
    case 'progress':
      title=p.label
      text=`<p>第 ${p.index+1} / ${p.ids.length} 题 · ${p.v==='cards'?'按顺序翻看，揭晓不会记录作答。':'逐题提交，提交后才能查看解析。'}</p>`+go('close','继续')
      break
    case 'practice':
      title='练习设置'
      text=pick('start',s.first?'全国随机 · 10 题':'继续全国随机 · 第 4 / 10 题')+pick('pop:demo','顺序练习')+pick('book','错题重练')
      break
    case 'recall':
      title='背诵卡'
      text=pick('cards:images','看图速记 · '+images(s).length+' 题')+pick('cards:all','全国 · 样题')+(s.city?pick('cards:js','江苏全省 · 样题'):'')+pick('pop:demo','精选专题 · 6 组')
      break
    case 'test':
      if(s.resume)return modal(s,'resume')
      title='限时自测'
      text=s.city?`<p>${s.city} · 非官方学习题，未覆盖所有考点。开卷后退出仍计时。本机可保留一卷进度及最近 20 场成绩，交卷后选错的题将归入错题本。</p>`+pick('pop:demo','20 题短测 · 9 分钟 · 默认')+pick('pop:demo','100 题长测 · 45 分钟'):'<p>先选择南京或昆山，才能加入对应地方题。</p>'+go('pop:city','选择考区')
      break
    case 'resume':
      title='南京自测 · 100 题'
      text='<p>已答 63 题，剩余 12 分 36 秒。正式应用在离开时仍计时。这里仅示意续考，时间固定。</p>'+go('exam',s.city==='南京'?'继续自测':'切回南京并续考')
      break
    case 'result':
      title=arg+' · 自测回顾'
      text=`<p>${arg==='南京'?'答对 92 题，错选 6 题，未答 2 题。':'答对 17 题，错选 3 题，未答 0 题。'}仅反映本次学习情况。</p>`+go('result:'+arg,(s.city===arg?'':'切回'+arg+'并')+'看错题示例')
      break
    case 'retry':
      title='替换当前练习？'
      text=`<p>本轮按${s.area||'当前适用范围'}、${s.src||'全部来源'}重练 ${filtered({...s,corrected:false}).length} 题。已提交记录保留，原练习将结束。</p>`+go('confirm:'+arg,'开始重练')+btn('close','继续保留原练习','secondary')
      break
    default:
      title='交互提案'
      text='<p>本处仅示意入口。试试「自测中断」状态，或从首页体验图题、解析和重练。</p>'+go('close','返回')
  }
  return `<div class="sheet"><div class="drawer" role="dialog" aria-label="${title}"><div class="split"><h3>${title}</h3>${btn('close',icon('x',23),'','aria-label="关闭"')}</div>${text}</div></div>`
}
const practice=first=>({v:'practice',ids:['T001','T003','T034','T005','T039','P061','T065','A012','T070','T077'],label:'随机练习',index:first?0:3,answer:first?-1:1})
function render(s,y=0){
  const v=s.p.v
  s.el.innerHTML=v==='home'?home(s):v==='book'?book(s):['score','bank'].includes(v)?library(s):paper(s)
  const body=s.el.querySelector('.page')
  body.scrollTop=y==='explain'?0:y
}
function act(s,action){
  const [k,a='',b='']=action.split(':'),p=s.p,body=s.el.querySelector('.page')
  const current=p.ids?.[p.index]
  let y=body.scrollTop
  const push=next=>{s.stack.push({p,y});s.p=next;y=0}
  const sheet=(key,arg='')=>s.el.insertAdjacentHTML('beforeend',modal(s,key,arg))
  s.el.querySelector('.sheet')?.remove()
  switch(k){
    case 'close':return
    case 'pop':return sheet(a,b)
    case 'root':s.stack=[];s.p={v:a};y=0;break
    case 'back':{
      const last=s.stack.pop()
      s.p=last?.p||{v:'home'};y=last?.y||0;break
    }
    case 'city':s.city=a;s.area='';y=0;break
    case 'start':push(practice(s.first));break
    case 'book':push({v:'book'});break
    case 'tab':s.corrected=!!Number(a);break
    case 'clear':s.src=s.area='';break
    case 'area':case 'src':s[k]=a;break
    case 'detail':case 'result':{
      const id=k==='result'?'T005':a
      if(k==='result')s.city=a
      push({v:'detail',ids:[id],index:0,answer:id==='T005'?1:bank[id].options.findIndex(o=>o[1]),shown:true})
      y='explain';break
    }
    case 'retry':return sheet('retry')
    case 'confirm':push({v:'practice',ids:filtered({...s,corrected:false}).map(row=>row[0]),index:0,answer:-1,label:'错题重练'});break
    case 'cards':{
      const ids=a==='images'?images(s):a==='one'?[current]:Object.keys(bank).filter(id=>region(id)===(a==='js'?'江苏':'全国'))
      push({v:'cards',ids,index:0,answer:-1,label:a==='images'?'看图速记':a==='one'?'背这题':'背诵节选'});break
    }
    case 'exam':s.city='南京';if(p.v!=='exam')push({v:'exam',ids:['T039'],index:0,answer:-1});break
    case 'pick':p.answer=Number(a);break
    case 'step':p.index+=Number(a);p.answer=-1;p.shown=false;y=0;break
    case 'context':{
      const d=body.querySelector('.context')
      d.open=true;body.scrollTop=d.offsetTop-body.offsetTop;return
    }
    case 'reveal':p.shown=true;y='explain';break
  }
  render(s,y)
}
const tabs=Array.from(document.querySelectorAll('.mobile button'))
tabs.forEach((el,i)=>el.onclick=()=>phones.forEach((f,j)=>{f.classList.toggle('chosen',j===i);tabs[j].classList.toggle('currentTab',j===i)}))
function reset(){
  phones.forEach((el,i)=>{
    const first=ui('scene').value==='first',resume=ui('scene').value==='resume'
    const s={first,resume,city:first?'':resume?'昆山':'南京',corrected:false,el,stack:[],p:[{v:'home'},practice(first),{v:'book'}][i]}
    el.onclick=e=>{
      const target=e.target.closest('[data-act]')
      if(target)act(s,target.dataset.act)
      else if(e.target.classList.contains('sheet'))act(s,'close')
    }
    render(s)
    if(location.hash.includes('review')&&i===1)act(s,'reveal')
  })
}
const system=matchMedia('(prefers-color-scheme: dark)')
function theme(){document.body.classList.toggle('night',ui('theme').value==='night'||ui('theme').value==='auto'&&system.matches)}
ui('reset').onclick=ui('scene').onchange=reset
ui('theme').onchange=system.onchange=theme
ui('theme').value=location.hash.includes('night')?'night':'day'
ui('scene').value=location.hash.includes('first')?'first':location.hash.includes('resume')?'resume':'study'
theme()
reset()
