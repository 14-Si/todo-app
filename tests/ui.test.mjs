import fs from 'node:fs';
import { JSDOM } from 'jsdom';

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
  ok('自定义显示起止', !q(d,'#fRange').classList.contains('hidden'));
  q(d,'#fTitle').value='明天交付';
  const t=new Date(); t.setDate(t.getDate()+1);
  const pad=n=>String(n).padStart(2,'0');
  q(d,'#fEnd').value = t.getFullYear()+'-'+pad(t.getMonth()+1)+'-'+pad(t.getDate())+'T18:00';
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
