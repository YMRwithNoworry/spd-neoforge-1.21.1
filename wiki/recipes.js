// 图集顺序与 ingredients.png 的 16 像素格一一对应。
const ingredientAtlas = [
  'iron_ingot','spider_eye','wind_charge','stick','redstone','amethyst_shard',
  'ghast_tear','copper_ingot','fermented_spider_eye','echo_shard','glass','wither_rose',
  'ender_pearl','potion','iron_block','blaze_powder','blue_ice','mob_drops',
  'stone_substitutes','coal','raw_iron','raw_gold','raw_copper','gold_ingot'
];
const stations = {all:'全部',table:'工作台',blast:'高炉',vessel:'黯蚀反应釜',socket:'武器镶嵌'};
const vesselId = 'dark_erosion_reaction_vessel';
const recipes = [];
for (const id of [vesselId,...itemIds.filter(k=>k!==vesselId)]) {
  for (const [kind,rows,count] of items[id].recipes || []) {
    const station = kind==='高炉' ? 'blast' : kind==='黯蚀反应釜' ? 'vessel' : 'table';
    recipes.push({id,station,rows,count,shaped:kind==='工作台'});
  }
}
for (const metal of ['iron','copper','gold']) {
  recipes.push({id:'minecraft:'+metal+'_ingot',station:'vessel',rows:[['minecraft:raw_'+metal]],count:1});
}
recipes.push({id:'random',station:'vessel',rows:[['dark_gold_silt']]});
for (const id of ['grudge_forged_sword','grudge_forged_axe']) {
  for (const crystal of itemIds.filter(k=>items[k].effect)) {
    recipes.push({id,station:'socket',rows:[[id,crystal]],count:1});
  }
}

function ingredientName(id) {
  return items[id]?.name || vanilla[id.replace('minecraft:','')];
}
function slot(id,count=1) {
  if (!id) return '<span class="slot"></span>';
  const label = ingredientName(id)+' ×'+count;
  const number = count>1 ? `<b>${count}</b>` : '';
  if (items[id]) return `<a class="slot" href="#item/${id}" title="${label}" aria-label="${label}">${sprite(id)}${number}</a>`;
  if (id==='random') return '<span class="slot" title="随机副产物，可能为空">?</span>';
  const index = ingredientAtlas.indexOf(id.replace('minecraft:',''));
  const position = index*100/(ingredientAtlas.length-1);
  return `<span class="slot" role="img" title="${label}" aria-label="${label}"><i style="background-position:${position}% 0"></i>${number}</span>`;
}
function machineDiagram(station,input,n,result) {
  const reactor = station==='vessel';
  const fuel = slot('minecraft:coal');
  const flame = '<img class="flame" src="img/lit.png" alt="">';
  const inputs = `<div class="feed">${slot(input,n)}${reactor?'':flame}${fuel}</div>`;
  if (!reactor) return inputs+'<img class="flow" src="img/burn.png" alt="">'+result;
  return inputs+'<div class="meter"></div><div class="storage">'+result+slot().repeat(15)+'</div>';
}
function craftingDiagram(rows,shaped,result) {
  const cells = Array(9).fill('');
  if (shaped) {
    const offset = rows[0].length===1 ? 1 : 0;
    rows.forEach((row,i)=>row.forEach((id,j)=>cells[i*3+j+offset]=id));
  } else {
    rows.flat().forEach((id,i)=>cells[i]=id);
  }
  return `<div class="pattern">${cells.map(id=>slot(id)).join('')}</div>
    <img class="flow" src="img/burn.png" alt="">${result}`;
}
function ingredientLink(id) {
  return items[id] ? `<a href="#item/${id}">${items[id].name}</a>` : ingredientName(id);
}
function recipe({id,station,rows,count,shaped}) {
  const amounts = new Map();
  for (const k of rows.flat()) if (k) amounts.set(k,(amounts.get(k)||0)+1);
  const parts = [...amounts].map(([k,n])=>ingredientLink(k)+' ×'+n);
  const result = slot(id,count);
  const machine = station==='vessel' || station==='blast';
  const input = rows[0][0];
  const diagram = machine ? machineDiagram(station,input,amounts.get(input),result)
                          : craftingDiagram(rows,shaped,result);
  const detail = {
    table:shaped?'按图摆放':'任意摆放',
    blast:'5 秒 · 燃料以煤炭为例 · 经验 1',
    vessel:'10 秒 · 仅用煤炭',
    socket:'无序 · 仅限未镶嵌武器'
  };
  const device = station==='vessel' ? ingredientLink(vesselId) : stations[station];
  let note = '';
  if (station==='vessel') note = id==='random' ? '仅抽取副产物，20% 概率为空。' : '另有 80% 概率获得一种副产物。';
  if (station==='socket') note = items[rows[0][1]].effect;
  if (amounts.has('mob_drops')) note = '图中以腐肉为例。当前版本掉落物标签加载异常，可能无法合成。';
  if (amounts.has('stone_substitutes')) note = '可用石头或'+stones.map(ingredientLink).join('、')+'。';
  const title = station==='socket' ? '镶嵌'+ingredientName(rows[0][1])+'的' : '';
  return `<section class="formula">
    <strong>${title}${ingredientLink(id)}${count?' ×'+count:''}</strong>
    <div class="device">${device} · ${detail[station]}</div>
    <div class="bench ${station}">${diagram}</div>
    <div>${parts.join('　')}</div>${note?`<div class="hint">${note}</div>`:''}
  </section>`;
}
function recipeGrid(list) {
  return '<div class="recipe-grid">'+list.map(recipe).join('')+'</div>';
}
function recipeSection(title,list) {
  if (!list.length) return '';
  const heading = `<h2>${title}<a href="#craft">全部配方 →</a></h2>`;
  if (list.length<=3) return heading+recipeGrid(list);
  return heading+recipeGrid(list.slice(0,3))+
    `<details class="more-recipes"><summary>其余 ${list.length-3} 条${title}</summary>${recipeGrid(list.slice(3))}</details>`;
}
function usesIngredient(recipe,ids) {
  return recipe.rows.some(row=>row.some(k=>ids.includes(k)));
}
function itemRecipes(id) {
  const made = recipes.filter(r=>r.station!=='socket' && r.id===id);
  const uses = recipes.filter(r=>r.station!=='socket' && usesIngredient(r,[id]));
  const sockets = recipes.filter(r=>r.station==='socket' && usesIngredient(r,[id]));
  let html = recipeSection('制作方式',made)+recipeSection('材料用途',uses)+recipeSection('镶嵌配方',sockets);
  if (stones.includes(id)) {
    const alternatives = recipes.filter(r=>usesIngredient(r,['stone_substitutes'])).map(r=>({
      ...r, rows:r.rows.map(row=>row.map(k=>k==='stone_substitutes' ? id : k))
    }));
    html += recipeSection('可替代石头的配方',alternatives);
  }
  if (id===vesselId) {
    html += recipeSection('釜内加工',recipes.filter(r=>r.station==='vessel'));
  }
  if (id===vesselId || [...made,...uses].some(r=>r.station==='vessel')) {
    html += '<a class="term" href="#craft/vessel">反应釜副产物概率 →</a>';
  }
  return html;
}
function dropRecipes(drops) {
  if (!drops?.length) return '';
  const ids = drops.map(([id])=>id);
  const uses = recipes.filter(r=>usesIngredient(r,ids));
  uses.sort((a,b)=>Number(b.id==='grudge_remains_spear')-Number(a.id==='grudge_remains_spear'));
  return recipeSection('掉落物用途',uses);
}
function guideRecipes(outputs) {
  if (!outputs) return '';
  const list = outputs.flatMap(id=>recipes.filter(r=>r.id===id && r.station!=='socket'));
  return recipeGrid(list);
}
function recipeBook(index) {
  const active = Object.hasOwn(stations,index) ? index : 'all';
  const tabs = Object.entries(stations).map(([key,name])=>
    `<a href="#craft/${key}" class="${key===active?'on':''}">${name}</a>`).join('');
  const list = recipes.filter(r=>active==='all'||r.station===active);
  const tips = {
    all:'点击模组材料或成品查看获取方式。格子右下角的数字表示堆叠数量。',
    table:'按图摆放时请保留空格。标有“任意摆放”的配方只需把每份材料分开放入空格。',
    socket:'把未镶嵌的怨铸剑或怨铸斧与一枚晶石放入合成栏。每把武器只能镶嵌一次。',
    blast:'左上放粗品，左下放燃料，右侧取出黯蚀液金。也可以用黯蚀反应釜加工。',
    vessel:'左上放原料，左下放煤炭，右侧留出空位。一枚煤炭可连续加工 8 轮。每轮独立抽取一次副产物。'
  };
  const odds = active==='vessel' ? `<p class="odds">${annotate('74% 获得金锭、铁锭、青金石、红石粉、赤怨矿脉或六种恨意矿中的一种（等概率，1–2 个），5% 获得钻石 ×1，1% 获得下界合金锭 ×1，20% 没有副产物。黯金沉泥只抽副产物。')}</p>` : '';
  return `<div class="wrap page"><a class="back" href="#home">← 首页</a>
    <h1>合成与加工</h1><div class="tabs">${tabs}<a href="#craft/0">阅读制作攻略 →</a></div>
    <p class="intro">${tips[active]}</p>${odds}
    <div class="recipe-search"><input id="recipe-search" type="search" aria-label="筛选配方" placeholder="输入材料或产物名称"><span aria-live="polite">${list.length} 条配方</span></div>
    ${recipeGrid(list)}${related('相关图鉴',groupsByGuide.craft)}</div>`;
}
function filterRecipes(event) {
  const term = event.target.value.trim();
  let count = 0;
  for (const card of document.querySelectorAll('.formula')) {
    card.hidden = !card.textContent.includes(term);
    if (!card.hidden) count++;
  }
  document.querySelector('.recipe-search span').textContent = count ? count+' 条配方' : '未找到配方';
}
