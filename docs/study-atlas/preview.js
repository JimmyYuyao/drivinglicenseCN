(function () {
'use strict'
const $ = id => document.getElementById(id)
const art = '../../shared/src/commonMain/assets/'
const paths = {
  pin:'M20 10c0 6-8 12-8 12S4 16 4 10a8 8 0 1 1 16 0ZM15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0',
  home:'m3 10 9-8 9 8v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z',
  book:'M12 6Q7 2 2 5v15q5-3 10 1 5-4 10-1V5q-5-3-10 1v15',
  score:'M4 21h16M5 16v-5m7 5V3m7 13V7', next:'m9 5 7 7-7 7', back:'m15 5-7 7 7 7',
  search:'M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-2 6 6 6',
  close:'m6 6 12 12M6 18 18 6', arrow:'M3 12h17m-6-6 6 6-6 6', sun:'M8 12a4 4 0 1 1 8 0 4 4 0 1 1-8 0ZM12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5',
  bars:'M3 19v-3m5 3v-7m5 7V8m5 11V4', battery:'M1 6h19v12H1zM23 11v2M5 10h11v4H5z'
}
const svg = name => '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+paths[name]+'" stroke="currentColor" stroke-width="2" fill="none" stroke-linecap="round" stroke-linejoin="round"/></svg>'
const btn = (label, act, cls='', extra='') => '<button type="button" data-go="'+act+'" class="'+cls+'" '+extra+'>'+label+'</button>'
const statusBar = '<div class="status">9:41<span>'+svg('bars')+svg('battery')+'</span></div>'
const byId = id => sample.find(q=>q.id===id)
const scope = {NATIONAL:'全国', JIANGSU:'江苏', NANJING:'南京', SUZHOU_CITYWIDE:'苏州全市'}
const city = () => $('region').value
const allowed = q => ['全国',...(city()==='仅全国'?[]:['江苏',city()==='昆山'?'苏州全市':'南京'])].includes(scope[q.scope])
const available = () => groups.filter(([,a,b])=>allowed(byId(a))&&allowed(byId(b)))
const image = id => '<img src="'+art+'bank/'+id+'.png" alt="'+byId(id).image+'">'
const text = (value) => String(value).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')
const row = (s,caption,act) => btn(s+'<span class="mini">'+caption+' '+svg('next')+'</span>',act,'entry')
const place = () => btn(svg('pin')+city()+' ⌄','place')
const dock = active => '<div class="dock">'+['学习','题库','成绩'].map((s,i)=>btn(svg(['home','book','score'][i])+s,i===2?'tip成绩':i===1?'bank':'home',i===active?'active':'')).join('')+'</div>'
const top = (label,right='') => '<div class="top">'+btn(svg('back'),'back','back','aria-label="返回"')+'<h3>'+label+'</h3><div class="count">'+right+'</div></div>'
function mount(id,content){$(id).innerHTML=statusBar+content}
function move(id){$(id).scrollIntoView({block:'nearest'})}
function pop(markup){$('inside').innerHTML=markup;$('modal').showModal()}
function showHome(){
  const total=city()==='仅全国'?454:490
  mount('home','<div class="scroll"><div class="top"><h2>科目一<span class="context">C1/C2 初领</span></h2>'+place()+'</div>'+
  '<div class="hero"></div><div class="task"><div class="row"><h3>随机练习</h3><span class="count">已答 4 / 10 题</span></div>'+
  btn('继续'+city()+'练习 '+svg('arrow'),'play','primary')+
  '<div class="row stats"><span>已练 <strong>128</strong> / '+total+' 题</span><span>待重练 <b>6 题</b></span></div><div class="track"><i style="width:'+12800/total+'%"></i></div></div>'+
  '<div class="tools">'+['练习设置','限时自测','错题本','背诵卡'].map((s,i)=>btn('<img alt="" src="'+art+'home/'+['route','timer','book','recall'][i]+'.png">'+s,'tip'+s)).join('')+'</div>'+
  '<div class="section"><div class="row"><h3>易混对照</h3>'+btn('全部 '+available().length+' 组 '+svg('next'),'directory')+'</div>'+
  btn(image('T039')+image('T077'),'featured','teaser','aria-label="打开障碍路段会车对照"')+
  row('障碍路段会车','两道图题','featured')+row('看图速记',total===490?'76 张':'72 张','tip看图速记')+row('江苏法规',total===490?'26 题':'先选考区','tip江苏法规')+row('最近错题','错题本','tip错题本')+
  '<p class="mini spacer">非官方学习题 · 20261225.1<br>核查于 2026-12-25 · 仅覆盖部分考点</p></div></div>'+dock(0))
}
let query='实习期', page=0, offset=0, group=0, selected={}, practice='', attempt=null
function fold(s){return s.trim().replace(/[０-９Ａ-Ｚａ-ｚ]/g,c=>String.fromCharCode(c.charCodeAt(0)-65248)).toUpperCase()}
function mark(s,key){
  const index=fold(s).indexOf(key)
  return index<0?text(s):text(s.slice(0,index))+'<mark>'+text(s.slice(index,index+key.length))+'</mark>'+text(s.slice(index+key.length))
}
function showBank(){
 mount('bank','<div class="top"><h2>题库</h2>'+place()+'</div><div class="search">'+svg('search')+'<input id="search" type="search" placeholder="搜题号、考点或题干" aria-label="搜题号、考点或题干" maxlength="80" autocomplete="off">'+btn(svg('close'),'clear','','aria-label="清空"')+'</div><div class="scroll" id="results"></div>'+dock(1))
 const field=$('search');field.value=query
 function sync(){query=field.value;page=offset=0;results()}
 field.oninput=e=>{if(!e.isComposing)sync()};field.oncompositionend=sync
 field.onkeydown=e=>{if(!e.isComposing&&e.key==='Enter')field.blur()}
 results()
}
function results(){
 const key=fold(query),root=$('results')
 const exact=/^(?:[ABMPT]|JS|NJ|SZ)[0-9]{3}$/.test(key)
 const found = sample.filter(allowed).map(q=>[q,exact?(q.id===key?0:9):fold(q.topic).includes(key)?1:fold(q.stem).includes(key)?2:9]).filter(([,rank])=>rank<9).sort((a,b)=>a[1]-b[1]||a[0].id.localeCompare(b[0].id))
 const pages=Math.ceil(found.length/8)
 const browse='<div class="zone"><h3 class="spacer">试试这些词</h3>'+['会车','实习期','T162','C1'].map(k=>row(k,'查找','word'+k)).join('')+row('易混对照',available().length+' 组','directory')+'<h3 class="spacer">按范围浏览</h3>'+row('全国','454 题','tip全国')+(city()==='仅全国'?row('考试地','选择考区','place'):row('江苏','26 题','tip江苏法规')+row(city()==='南京'?'南京':'苏州全市','10 题','tip属地'))+'</div>'
 root.innerHTML=!key?browse:'<div class="matches"><div class="info"><span role="status">样题中找到 '+found.length+' 题</span><span>'+(pages?'第 '+(page+1)+' / '+pages+' 页':'')+'</span></div>'+
  found.slice(8*page,8*page+8).map(([q,r])=>btn('<span class="row"><b>'+q.id+'</b><span class="chip">'+q.category+'</span><span class="mini">'+scope[q.scope]+' · '+['题号','考点','题干'][r]+'命中</span>'+svg('next')+'</span><span class="excerpt">'+mark(q.stem,key)+'</span>','open'+q.id,'result')).join('')+
  (pages>1?'<div class="pager">'+btn('上一页','prev','',page?'':'disabled')+btn('下一页','next','',page+1<pages?'':'disabled')+'</div>':'')+
  (found.length?'':'<p class="spacer">当前样题中没有匹配结果。换个词，或核对考试地和题号。</p>'+btn('清空搜索','clear','alt spacer'))+'</div>'
 root.scrollTop=offset
}
function options(q,sel,kind,read=false){
 return '<div class="options '+(q.options.length===2?'two':'')+'">'+q.options.map(([s],i)=>{
  const label='<b>'+String.fromCharCode(i+65)+'</b>'+text(s)
  return read?'<div class="opt">'+label+'</div>':btn(sel===i?'<b>✓</b>'+String.fromCharCode(i+65)+' '+text(s):label,kind+q.id+'-'+i,'opt '+(sel===i?'chosen':''),'aria-pressed="'+(sel===i)+'"')
 }).join('')+'</div>'
}
function explain(q,sel){
 const i=q.options.findIndex(o=>o[1]===null),bad=sel!=null&&sel!==i
 const label=k=>String.fromCharCode(65+k)+'　'+text(q.options[k][0])
 return (bad?'<div class="analysis bad"><b>你选了 '+label(sel)+'</b><p>'+text(q.options[sel][1])+'</p></div>':'')+
  '<div class="analysis"><b>'+(i===sel?'✓ 答对了 · ':'正确答案　')+label(i)+'</b><p>'+text(q.reason)+'</p></div><details><summary>其他错因与依据</summary>'+q.options.map((o,k)=>k===sel||k===i?'':'<p>'+label(k)+'　'+text(o[1])+'</p>').join('')+'<p>'+text(q.source)+' '+text(q.article)+' · '+q.id+' · 核查于 '+q.review+'</p></details>'
}
function item(q){return '<div class="prompt"><h3>'+q.id+'<span>'+scope[q.scope]+' · '+(q.options.length===2?'判断题':'单选题')+'</span></h3><p class="stem">'+text(q.stem)+'</p>'+(q.image?btn(image(q.id),'zoom'+q.id,'picture'):'')+'</div>'}
function detail(q,revealed=false){
 mount('bank',top('查看原题',q.id)+'<div class="scroll zone">'+item(q)+(revealed?explain(q):'')+options(q,null,'',true)+'</div><div class="bottom">'+btn(revealed?'收起解析':'查看解析',(revealed?'open':'reason')+q.id,'primary')+'</div>')
}
function play(id,answered=false){
 const q=byId(id);practice=id
 mount('home',top('随机练习',id==='T039'?'5 / 10':'6 / 10')+'<div class="scroll zone"><div class="track"><i style="width:'+(id==='T039'?50:60)+'%"></i></div>'+
  (answered?explain(q,attempt)+item(q)+options(q,null,'',true):item(q)+options(q,attempt,'pick'))+'</div><div class="bottom">'+btn(answered?(id==='T039'?'下一题':'回到学习页'):'提交答案',answered?'more':'submit','primary',attempt==null?'disabled':'')+'</div>')
}
function directory(){
 pop('<h2>易混对照</h2>'+available().map(([name,a,b],i)=>row(name,a+' / '+b,'group'+i)).join(''))
}
function verdict(q){
 const answer=q.options.findIndex(o=>o[1]===null)
 const pick=selected[q.id],wrong=pick!=null&&answer!==pick
 const note=pick==null?'未试选':(wrong?'选错了':'✓ 答对了')+' · 选了 '+String.fromCharCode(pick+65)
 return '<div class="analysis verdict"><span class="mini">'+q.id+' · '+note+'</span><b>'+text(q.topic)+'</b><p>'+text(q.reason)+'</p><strong>答案 '+String.fromCharCode(answer+65)+'　'+text(q.options[answer][0])+'</strong></div>'
}
function comparison(pics){
 return '<div class="twins">'+pics.map(verdict).join('')+'</div>'+pics.map(q=>{
  const opt=selected[q.id],why=q.options[opt]?.[1]
  return (why?'<div class="analysis bad"><b>'+q.id+' · 你选了 '+String.fromCharCode(65+opt)+'</b><p>'+text(why)+'</p></div>':'')+
  '<details><summary>'+q.id+'　原题、错因和依据</summary><p>'+text(q.stem)+'</p>'+
  q.options.map(([s,m],k)=>'<p><b>'+String.fromCharCode(65+k)+'　'+text(s)+'</b><br>'+text(m??q.reason)+'</p>').join('')+'<p>'+text(q.source)+' '+text(q.article)+' · 核查于 '+q.review+'</p></details>'
 }).join('')
}
function pair(reveal=false){
 const list=available(),[name,a,b]=list[group]
 const pics=[a,b].map(byId)
 mount('pair',top('易混对照',(group+1)+' / '+list.length)+'<div class="scroll zone" id="reading"><div class="row"><h2 class="pairTitle">'+name+'</h2>'+btn('选组 '+svg('next'),'directory','mini')+'</div>'+
 '<p class="mini">'+(reveal?'对照原题条件和两道题的理由。':'先想一想，也可以试选。这里不记分。')+'</p>'+
 (pics.every(q=>q.image)?'<div class="duo">'+pics.map((q,j)=>btn(image(q.id)+'<span class="tag">'+(j?'第二题':'第一题')+' · '+q.id+'</span>','zoom'+q.id)).join('')+'</div>':'')+
 (reveal?comparison(pics):pics.map((q,j)=>'<section class="case"><h3>'+(j?'第二题':'第一题')+'<span>'+q.id+' · '+scope[q.scope]+'</span></h3><p class="stem">'+text(q.stem)+'</p>'+options(q,selected[q.id],'try')+'</section>').join(''))+
 (reveal?'':btn('一起揭晓','reveal','primary','id="reveal"'))+'</div>'+
 (reveal?'<div class="bottom">'+btn('重看','repeat','alt')+btn(group===list.length-1?'回到首组':'下一组','nextGroup','primary')+'</div>':''))
 const images=Array.from($('reading').querySelectorAll('img')), action=$('reveal')
 if(!action||!images.length)return
 function ready(){if(!action.isConnected)return;action.disabled=images.some(img=>!img.complete||!img.naturalWidth);action.textContent=action.disabled?'等待两张原图就绪':'一起揭晓'}
 for(const img of images){img.onload=ready;img.onerror=()=>{if(action.isConnected){action.textContent='图片暂不可用，请换组';action.disabled=true}}}ready()
}
let returnPanel='home'
function openGroup(i){group=i;selected={};pair();move('pair')}
function reset(){group=page=offset=0;attempt=null;selected={};query='实习期';showHome();showBank();pair()}
document.addEventListener('click',e=>{
 const b=e.target.closest('button[data-go]');if(!b)return
 const act=b.dataset.go,panel=b.closest('.device')?.id,z=act.match(/^(pick|try)(\w+)-(\d)$/)
 if(z){
  const [,kind,id,i]=z
  const pos=b.closest('.scroll').scrollTop
  if(kind==='try'){selected[id]=+i;pair()}else{attempt=+i;play(id)}
  $(panel).querySelector('.scroll').scrollTop=pos
  $(panel).querySelector('[data-go="'+act+'"]').focus({preventScroll:true})
  return
 }
 if((act==='directory'||act==='featured')&&panel!=='pair')returnPanel=panel
 if(act==='place')return pop('<h2>切换考试地</h2>'+['南京','昆山','仅全国'].map((s,i)=>row(s,s===city()?'已选':'','city'+i)).join(''))
 if(act.startsWith('city')){$('modal').close();$('region').selectedIndex=Number(act.slice(4));changeCity();return}
 if(act.startsWith('group')){$('modal').close();return openGroup(+act.slice(5))}
 if(act.startsWith('zoom'))return pop(image(act.slice(4)))
 if(act.startsWith('tip'))return pop('<h2>'+act.slice(3)+'</h2>此入口沿用现有应用流程。本稿可试用继续练习、题库查找和双题对照。')
 if(act.startsWith('open')){offset=$('results')?.scrollTop??offset;return detail(byId(act.slice(4)))}
 if(act.startsWith('reason'))return detail(byId(act.slice(6)),true)
 if(act.startsWith('word')){query=act.slice(4);page=offset=0;return showBank()}
 switch(act){
 case 'home':query='';page=offset=0;showBank();showHome();move('home');break
 case 'bank':query='';page=offset=0;showBank();move('bank');break
 case 'back':if(panel==='bank')showBank();else if(panel==='home')showHome();else {group=0;selected={};pair();move(returnPanel)}break
 case 'play':attempt=null;play('T039');break
 case 'submit':play(practice,true);break
 case 'more':attempt=null;practice==='T039'?play('T077'):showHome();break
 case 'clear':query='';$('search').value='';offset=page=0;results();$('search').focus({preventScroll:true});break
 case 'prev':case 'next':page+=act==='prev'?-1:1;offset=0;results();break
 case 'featured':openGroup(3);break
 case 'directory':directory();break
 case 'reveal':pair(true);break
 case 'repeat':openGroup(group);break
 case 'nextGroup':openGroup((group+1)%available().length);break
 }
})
function changeCity(){reset();query='';showBank()}
$('region').onchange=changeCity
$('reset').onclick=()=>{$('region').selectedIndex=0;reset()}
const root=document.documentElement, params=new URLSearchParams(location.search)
function theme(dark){root.classList.toggle('dark',dark);$('theme').textContent=dark?'日间':'夜间'}
function size(big){root.classList.toggle('large',big);$('size').setAttribute('aria-pressed',String(big))}
theme(params.has('night')||(!params.has('day')&&matchMedia('(prefers-color-scheme:dark)').matches))
size(params.has('large'))
$('theme').onclick=()=>theme(!root.classList.contains('dark'))
$('size').onclick=()=>size(!root.classList.contains('large'))
reset()
})()
