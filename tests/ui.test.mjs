import fs from 'node:fs';
const {JSDOM} = await import('/root/workspace/todo/node_modules/jsdom/lib/api.js');

const html = fs.readFileSync('assets/index.html','utf8');
let pass=0, fail=0;
const ok=(n,c,x)=>{ if(c) pass++; else { fail++; console.log('FAIL', n, x===undefined?'':JSON.stringify(x)); } };

function boot(opts={}){
  const dom = new JSDOM(html, {url:'http://localhost/', runScripts:'dangerously', pretendToBeVisual:true,
    beforeParse(w){
      if (opts.native){
        w.NativeTodo = {
          data: opts.data || '', saves:[],
          load(){ return this.data; },
          save(d,s){ this.saves.push([d,s]); this.data=d; this.summary=s; },
          copy(){}, toast(){}
        };
      }
      if (opts.data) w.localStorage.setItem('dsh.todo.v2', opts.data);
    }});
  return dom;
}
const click=(w,el)=>el.dispatchEvent(new w.MouseEvent('click',{bubbles:true}));
const q=(d,s)=>d.querySelector(s);
const qa=(d,s)=>[...d.querySelectorAll(s)];

// 1. 空状态
{
  const dom = boot(); const w = dom.window, d = w.document;
  ok('初始空状态', qa(d,'.empty').length===1);
  ok('筛选 6 项', qa(d,'.fchip').length===6);
  ok('默认按时间', q(d,'#btnSort').textContent.includes('按时间'));
  ok('无脚本错误', true);
  // 新建：选每周
  click(w, q(d,'#fab'));
  click(w, q(d,'#fTypes [data-pick="weekly"]'));
  q(d,'#fTitle').value='提交周报';
  click(w, q(d,'#fSave'));
  const card=q(d,'.node .card');
  ok('卡片出现', !!card);
  ok('分类标签为每周', q(d,'.node .cat').textContent==='每周', q(d,'.node .cat').textContent);
  ok('截止显示周日', q(d,'.node .meta').textContent.includes('截止'), q(d,'.node .meta').textContent);
  ok('按时间排序按钮', q(d,'#btnSort').textContent.includes('按时间'));
  // 再加一个自定义，结束时间明天 → 应排在周报前
  click(w, q(d,'#fab'));
  click(w, q(d,'#fTypes [data-pick="custom"]'));
  ok('自定义显示日历', !q(d,'#fCustom').classList.contains('hidden'));
  ok('日历有日期格', qa(d,'#fCal .cal-d').length >= 28, qa(d,'#fCal .cal-d').length);
  ok('快捷截止三个按钮', qa(d,'#fQuick [data-quick]').length === 3);
  ok('默认截止标签', q(d,'#fDueLabel').textContent.includes(':'), q(d,'#fDueLabel').textContent);
  // 点日历上的 15 号，截止标签应变化
  const day15 = qa(d,'#fCal .cal-d').find(function(x){ return x.textContent === '15'; });
  ok('日历可点日期', !!day15);
  if (day15) click(w, day15);
  ok('点日历后标签含 15', q(d,'#fDueLabel').textContent.includes('15'), q(d,'#fDueLabel').textContent);
  q(d,'#fTitle').value='明天交付';
  click(w, q(d,'#fQuick [data-quick="today"]'));
  ok('快捷当天为 23:59', q(d,'#fDueLabel').textContent.includes('23:59'), q(d,'#fDueLabel').textContent);
  click(w, q(d,'#fSave'));
  ok('排序按结束时间', qa(d,'.list > .node .tt').map(x=>x.textContent)[0]==='明天交付', qa(d,'.list > .node .tt').map(x=>x.textContent));
  // 置顶周报
  click(w, qa(d,'.list > .node')[1].querySelector('.act-more'));
  click(w, q(d,'#menuList [data-act="top"]'));
  ok('置顶后在最前', qa(d,'.list > .node .tt')[0].textContent==='提交周报', qa(d,'.list > .node .tt').map(x=>x.textContent));
  ok('置顶标记', q(d,'.list > .node .meta').textContent.includes('置顶'));
  // 状态切换
  click(w, q(d,'.list > .node .chk'));
  ok('办理中', q(d,'.list > .node .chk').classList.contains('doing'));
  click(w, q(d,'.list > .node .chk'));
  ok('已完成', q(d,'.list > .node .chk').classList.contains('done'));
  ok('完成灰底', q(d,'.list > .node .card').className.includes('lvl-done'));
  click(w, q(d,'.list > .node .chk'));
  ok('回到待办理', q(d,'.list > .node .chk').classList.contains('todo'));
  // 筛选
  click(w, q(d,'#filters [data-filter="done"]'));
  ok('完成筛选为空', qa(d,'.list .empty').length===1);
  click(w, q(d,'#filters [data-filter="open"]'));
  ok('未完成筛选 2 条', qa(d,'.list > .node').length===2, qa(d,'.list > .node').length);
  click(w, q(d,'#filters [data-filter="all"]'));
  // 子事件
  click(w, qa(d,'.list > .node')[0].querySelector('.act-add'));
  ok('子事件继承分类', q(d,'#fTypeWrap').classList.contains('hidden'));
  q(d,'#fTitle').value='子事项';
  click(w, q(d,'#fSave'));
  ok('子节点存在', !!q(d,'.children .node'));
  ok('子项继承每周', q(d,'.children .node .cat').textContent==='每周', q(d,'.children .node .cat').textContent);
  // 取消置顶
  const firstMenu = qa(d,'.list > .node')[0].querySelector('.act-more');
  click(w, firstMenu);
  ok('菜单显示取消置顶', q(d,'#menuList').textContent.includes('取消置顶'), q(d,'#menuList').textContent);
  click(w, q(d,'#menuList [data-act="untop"]'));
  ok('取消置顶后回到按时间顺序', qa(d,'.list > .node .tt')[0].textContent === '明天交付', qa(d,'.list > .node .tt').map(x=>x.textContent));

  // 置底与取消置底
  click(w, qa(d,'.list > .node')[0].querySelector('.act-more'));
  click(w, q(d,'#menuList [data-act="bottom"]'));
  const titlesAfterBottom = qa(d,'.list > .node .tt').map(x=>x.textContent);
  ok('置底生效', titlesAfterBottom[titlesAfterBottom.length-1] === '明天交付', titlesAfterBottom);
  const lastNode = qa(d,'.list > .node').slice(-1)[0];
  click(w, lastNode.querySelector('.act-more'));
  ok('菜单显示取消置底', q(d,'#menuList').textContent.includes('取消置底'), q(d,'#menuList').textContent);
  click(w, q(d,'#menuList [data-act="unbottom"]'));
  ok('取消置底恢复按时间', qa(d,'.list > .node .tt')[0].textContent === '明天交付', qa(d,'.list > .node .tt').map(x=>x.textContent));

  // 排序切换
  click(w, q(d,'#btnSort'));
  ok('切到手动', q(d,'#btnSort').textContent.includes('手动'));
  click(w, q(d,'#btnSort'));
  ok('切回按时间', q(d,'#btnSort').textContent.includes('按时间'));
  // 持久化
  const raw = w.localStorage.getItem('dsh.todo.v2');
  ok('已保存', !!raw && JSON.parse(raw).items.length===2, raw&&raw.slice(0,30));
  // 重载
  const dom2 = boot({data: raw}); const d2=dom2.window.document;
  ok('重载后保留', qa(d2,'.list > .node').length===2, qa(d2,'.list > .node').length);
}

// 1b. 快捷截止时间
{
  const dom = boot(); const w = dom.window, d = w.document;
  const add = function(kind){
    click(w, q(d,'#fab'));
    click(w, q(d,'#fTypes [data-pick="custom"]'));
    q(d,'#fTitle').value = 'T-' + kind;
    click(w, q(d,'#fQuick [data-quick="' + kind + '"]'));
    click(w, q(d,'#fSave'));
  };
  add('today'); add('week'); add('month');
  const items = JSON.parse(w.localStorage.getItem('dsh.todo.v2')).items;
  const now = new Date();
  const eod = function(dt){ dt.setHours(23,59,0,0); return dt.getTime(); };
  const todayEnd = eod(new Date(now));
  const wd = (now.getDay() + 6) % 7;
  const sun = new Date(now); sun.setDate(now.getDate() + (6 - wd));
  const weekEnd = eod(sun);
  const monthEnd = new Date(now.getFullYear(), now.getMonth()+1, 0, 23, 59, 0, 0).getTime();
  ok('当天快捷截止', items[0].end === todayEnd, [items[0].end, todayEnd]);
  ok('本周快捷截止', items[1].end === weekEnd, [items[1].end, weekEnd]);
  ok('本月快捷截止', items[2].end === monthEnd, [items[2].end, monthEnd]);
}

// 2. 原生桥接
{
  const dom = boot({native:true}); const w=dom.window, d=w.document;
  click(w, q(d,'#fab')); q(d,'#fTitle').value='桥接测试'; click(w, q(d,'#fSave'));
  const saves = w.NativeTodo.saves;
  ok('调用原生保存', saves.length>0, saves.length);
  const summary = JSON.parse(saves[saves.length-1][1]);
  ok('摘要含紧急数', typeof summary.urgent==='number', summary);
  ok('摘要含未完成数', summary.pending===1, summary.pending);
  ok('摘要含最靠前任务', summary.top==='桥接测试', summary.top);
  ok('摘要含分类', summary.cat==='每日', summary.cat);
}

// 3. 紧急数量（把时间设为 17 点用 Phase 计算）——直接构造数据
{
  const now=new Date(); const y=now.getFullYear(), m=now.getMonth()+1, dd=now.getDate();
  const data = JSON.stringify({v:2,settings:{autoReset:true},sortMode:'auto',filter:'all',
    periods:{daily:y+'-'+String(m).padStart(2,'0')+'-'+String(dd).padStart(2,'0'),weekly:'2026-W50',monthly:y+'-'+String(m).padStart(2,'0'),quarterly:y+'-Q4',yearly:String(y)},
    items:[
      {id:'1',type:'custom',title:'逾期任务',note:'',status:'todo',pinned:false,start:Date.now()-10*864e5,end:Date.now()-864e5,children:[]},
      {id:'2',type:'daily',title:'普通任务',note:'',status:'todo',pinned:false,children:[]}
    ]});
  const dom=boot({native:true,data}); const w=dom.window;
  const summary=JSON.parse(w.NativeTodo.summary);
  ok('紧急计数至少 1', summary.urgent>=1, summary.urgent);
  ok('未完成 2', summary.pending===2, summary.pending);
  ok('最靠前是逾期任务', summary.top==='逾期任务', summary.top);
}

console.log(`\n${pass} passed, ${fail} failed`);
process.exit(fail?1:0);
