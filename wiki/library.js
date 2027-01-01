const categories = ['武器与装备','材料与矿石','镶嵌晶石','探索道具','工业设施','自然方块','建筑方块','刷怪蛋'];
const families = ['地面感染者','水下感染者','空中生物','伙伴与士兵','首领与强敌'];
const itemIds = Object.keys(items);
const creatureIds = Object.keys(creatures);
function portals() {
  return `<div class="portals">
    <a href="#items"><span><strong>物品图鉴</strong><small>${itemIds.length} 件物品与方块 · 获取与合成</small></span>
      <div>${sprite('grudge_forged_sword')}${sprite('dawn_orb')}${sprite('salt_crystal_chestplate')}</div></a>
    <a href="#bestiary"><span><strong>生物图鉴</strong><small>${creatureIds.length} 种生物 · 属性与掉落</small></span></a>
  </div>`;
}
const stones = ['lingering_regret','grudge_eroded_rock','grudge_abyssal_deepslate','grudge_stigma','cyst','grudge_abyssal_rock'];
const vanilla = {
  iron_ingot:'铁锭',spider_eye:'蜘蛛眼',wind_charge:'风弹',stick:'木棍',redstone:'红石粉',
  amethyst_shard:'紫水晶碎片',ghast_tear:'恶魂之泪',copper_ingot:'铜锭',fermented_spider_eye:'发酵蛛眼',
  echo_shard:'回响碎片',glass:'玻璃',wither_rose:'凋灵玫瑰',ender_pearl:'末影珍珠',potion:'任意药水',
  iron_block:'铁块',blaze_powder:'烈焰粉',blue_ice:'蓝冰',mob_drops:'怪物掉落物',stone_substitutes:'替代石材'
};
const cardsByGrade = ['laboratory_keycard','laboratory_keycard_c','laboratory_keycard_b','laboratory_keycard_a'];
const ores = {diamond:'钻石 ×1',emerald:'绿宝石 ×1',iron:'粗铁 ×1',gold:'粗金 ×1',redstone:'红石粉 ×4–5',lapis:'青金石 ×4–9'};
const armor = {helmet:3,chestplate:8,leggings:6,boots:3};
const tools = {axe:[9,0.9],hoe:[1,3],pickaxe:[4,1.2],shovel:[4.5,1],sword:[6,1.6]};
const groupsByGuide = {
  start:['lingering_regret','grudge_bone_handle','grudge_forged_sword','origin'],
  craft:['dark_erosion_reaction_vessel','grudge_condensate','grudge_forged_ingot','grudge_bone_handle'],
  mobs:['grievewraith','origin','crimson_ripper','grudge_remains_crawler'],
  infection:['mold_zombie','grudge_remains_crawler','grudge_thorns'],
  survey:['resonance_probe','resonance_node','hatefire_core','awakened_grievewraith'],
  weapon:['grudge_forged_sword','grudge_remains_spear','bloodthirst_sickle'],
  lab:[...cardsByGrade,'laboratory_door','server_block'],
  salt:['salt_crystal_block','salt_crystal','lightning_salt_crystal','branch'],
  sea:['purifying_water','abyssal_drowned','grudge_guardian','dark_gold_silt'],
  arena:['soldier','spirit','forge_spawn','forging_gaze'],
  newborn:['newborn','dawn_orb','shadowless_orb','afterlife_crystal']
};
function guideFor(id) {
  if (profiles[id]) return profiles[id][3];
  if (id.endsWith('_spawn_egg')) return guideFor(id.slice(0,-10));
  if (/salt|cluster/.test(id)) return 'salt';
  if (/laboratory|server_block|liquid_pipe|storage_tank/.test(id)) return 'lab';
  if (/resonance|hatefire/.test(id)) return 'survey';
  if (/orb|afterlife/.test(id)) return 'newborn';
  if (/coral|kelp|sea_|abyssal|purifying|silt/.test(id)) return 'sea';
  if (['武器与装备','镶嵌晶石'].includes(items[id]?.category)) return 'weapon';
  return items[id]?.category === '自然方块' ? 'infection' : 'craft';
}
function describe(id) {
  const item = items[id];
  const type = id.split('_').at(-1);
  if (item.effect) return item.effect + ' 与一把未镶嵌的怨铸剑或怨铸斧无序合成，武器只接受一次镶嵌。';
  if (id.startsWith('grudge_forged_') && tools[type]) {
    const [damage,speed] = tools[type];
    return notes[id] + ` 主手攻击 ${damage}，攻击速度 ${speed}，耐久 250。`;
  }
  if (id.startsWith('salt_crystal_') && armor[type]) return `护甲 ${armor[type]} 点，韧性 2 点，击退抗性 10%。使用完整的盐晶块制作和修理，整套需要 24 块。`;
  if (cardsByGrade.includes(id)) {
    const i = cardsByGrade.indexOf(id);
    return ['在实验室入口两侧木桶里领取。','通过 D 级门后在木桶里领取。','通过 C 级门后在木桶里领取。','通过 B 级门后在木桶里领取。可开启机房尽头的门。'][i]
      + ' 可开启 ' + ['D','C','B','A'].slice(0,i+1).join('、') + ' 级门。手持右键刷卡，可重复使用。';
  }
  if (id.endsWith('_spawn_egg')) {
    const mob = creatures[id.slice(0,-10)];
    return mob ? '创造模式下对方块表面使用，生成' + mob.name + '。下方可查看基础属性与能力。' : '怨蚀蠹虫已在本版本停用，保留刷怪蛋物品。';
  }
  if (id.startsWith('hateful_') && id.endsWith('_ore')) {
    const ore = id.split('_')[1];
    return `在感染群系地下寻找。使用${['iron','lapis'].includes(ore)?'石':'铁'}镐或更好的镐，通常掉落${ores[ore]}。精准采集可保留矿石，时运可增加产量。`;
  }
  if (notes[id]) return notes[id];
  if (id.startsWith('laboratory')) return '地下实验室内的建筑构件。使用镐采集，可搭配实验室门禁建造走廊和出入口。';
  if (id.startsWith('bloodmarrow')) return '怨渊海的珊瑚群落成员，适合搭配恨脉海刺布置水下观察室。';
  if (id.startsWith('grievetangle')) return '怨渊海海床上的水下植被。藻林遮挡视线，穿行时留意怨渊溺尸。';
  if (id === 'hatevein_sea_pickle') return '水下可叠放 1 至 4 株，亮度依次为 6、9、12、15。脱水后停止发光。用骨粉可在附近海床增殖。';
  if (id.endsWith('_grass')) return '感染地表常见的低矮植物。血雨会加速周围感染植被的蔓延。';
  if (id.startsWith('grudge_marrow')) return '怨髓木系列，可用斧采集。原料来自怨林中的怨髓原木。';
  if (id.startsWith('grudge_eroded')) return '怨蚀石建筑构件，可用镐采集。配方中的石材可选石头或下方列出的感染石材。';
  return '残冠竞技场风格的建筑构件。可搭配同材质的整块、楼梯和台阶修筑看台。';
}
const routes = new Map();
for (const id of [...itemIds,...creatureIds]) {
  const name = (items[id] || creatures[id]).name;
  if (name.length >= 2 && name !== '怨骸') routes.set(name,id);
}
routes.set('怨骸长矛','grudge_remains_spear');
routes.set('裁决母炉','forging_gaze');
routes.set('觉醒怨骸末影','awakened_grievewraith');
const termPattern = new RegExp([...routes.keys()].sort((a,b)=>b.length-a.length).join('|'),'g');
function href(id) {
  return (items[id] ? '#item/' : '#mob/') + id;
}
function annotate(text, current) {
  const seen = new Set([current]);
  return text.replace(termPattern, name => {
    const id = routes.get(name);
    if (seen.has(id)) return name;
    seen.add(id);
    return `<a class="term" href="${href(id)}">${name}</a>`;
  });
}
function sprite(id) {
  const n = itemIds.indexOf(id);
  return `<i class="sprite" style="background-position:${n%15*100/14}% ${Math.floor(n/15)*100/9}%"></i>`;
}
function chip(id,extra='') {
  const obj = items[id] || creatures[id];
  const art = items[id] ? sprite(id) : `<img src="img/mobs/${id}.webp" alt="">`;
  return `<a class="chip" href="${href(id)}">${art}<span>${obj.name}${extra}</span></a>`;
}
function related(title,ids) {
  if (!ids?.length) return '';
  return `<h2>${title}</h2><div class="chips">${ids.map(id=>chip(id)).join('')}</div>`;
}
function library(isMob,filter) {
  const title = isMob ? '生物图鉴' : '物品图鉴';
  const all = isMob ? creatureIds : itemIds;
  const cat = id => isMob ? profiles[id][0] : items[id].category;
  const url = isMob ? '#bestiary' : '#items';
  const options = ['全部',...(isMob ? families : categories)];
  const active = options[Number(filter)] || '全部';
  const tabs = options.map((c,i)=>`<a class="${active===c?'on':''}" href="${url}/${i}">${c} ${i?all.filter(k=>cat(k)===c).length:all.length}</a>`).join('');
  const content = options.slice(1).filter(c=>active==='全部'||c===active).map(c=>{
    const ids = all.filter(k=>cat(k)===c);
    if (!isMob) return related(c,ids);
    return `<h2>${c}</h2><div class="portraits">${ids.map(k=>{
      const {name,stats}=creatures[k];
      return `<a href="#mob/${k}"><img loading="lazy" src="img/mobs/${k}.webp" alt=""><strong>${name}</strong><small>生命 ${stats[2]}　护甲 ${stats[4]}</small></a>`;
    }).join('')}</div>`;
  }).join('');
  return `<div class="wrap page"><a class="back" href="#home">← 首页</a><h1>${title}</h1><div class="tabs">${tabs}</div>${content}</div>`;
}
function recipe([kind,rows,count]) {
  const amounts = new Map();
  for (const id of rows.flat()) if (id) amounts.set(id,(amounts.get(id)||0)+1);
  const ingredient = id => items[id] ? items[id].name : vanilla[id.replace('minecraft:','')];
  const parts = [...amounts].map(([id,n])=>items[id]?chip(id,' ×'+n):`<span>${ingredient(id)} ×${n}</span>`);
  const diagram = kind==='工作台' ? `<div class="pattern" style="--columns:${rows[0].length}">${rows.flat().map(id=>{
    if (!id) return '<span></span>';
    if (items[id]) return `<a aria-label="${ingredient(id)}" title="${ingredient(id)}" href="#item/${id}">${sprite(id)}</a>`;
    return `<span>${ingredient(id)}</span>`;
  }).join('')}</div>` : '';
  const device = kind==='黯蚀反应釜' ? '<a class="term" href="#item/dark_erosion_reaction_vessel">黯蚀反应釜</a> · 煤炭 · 10 秒' : kind;
  return `<div class="formula">${diagram}<div><strong>${device}　产出 ×${count}</strong><div class="chips">${parts.join('')}</div></div></div>`;
}
function itemPage(id) {
  const item = items[id];
  const drops = creatureIds.flatMap(k=>(creatures[k].drops||[]).filter(row=>row[0]===id).map(([,n,rate])=>chip(k,` · ${rate} ×${n}`)));
  const more = new Set();
  const add = ids => ids.forEach(k=>more.add(k));
  if (id.endsWith('_spawn_egg') && creatures[id.slice(0,-10)]) more.add(id.slice(0,-10));
  if (item.effect) add(['grudge_forged_sword','grudge_forged_axe']);
  if (['grudge_forged_sword','grudge_forged_axe'].includes(id)) add(itemIds.filter(k=>items[k].effect));
  if (id.startsWith('laboratory') || id==='server_block') add([...cardsByGrade,'laboratory_door','server_block']);
  if (item.recipes?.some(r=>r[1].flat().includes('stone_substitutes'))) add(stones);
  if (stones.includes(id)) add(itemIds.filter(k=>k.startsWith('grudge_eroded_rock_')));
  if (id==='dark_erosion_reaction_vessel') add(itemIds.filter(k=>items[k].recipes?.some(r=>r[0]==='黯蚀反应釜')));
  const guide = guideFor(id);
  add(groupsByGuide[guide]);
  more.delete(id);
  for (const k of item.uses || []) more.delete(k);
  return `<div class="wrap page entry"><a class="back" href="#items/${categories.indexOf(item.category)+1}">← 物品图鉴 / ${item.category}</a>
  <div class="identity">${sprite(id)}<div><h1>${item.name}</h1><code>spd:${id}</code></div></div>
  <p>${annotate(describe(id),id)}</p>
  ${drops.length?'<h2>生物掉落</h2><div class="chips">'+drops.join('')+'</div>':''}
  ${item.recipes?'<h2>制作方式</h2>'+item.recipes.map(recipe).join(''):''}
  ${related('可用于制作',item.uses)}${related('相关图鉴',[...more])}
  <h2>相关攻略</h2>${links([guide])}</div>`;
}
function creaturePage(id) {
  const {name,stats,spawn,drops} = creatures[id];
  const [family,place,skills,guide] = profiles[id];
  const [width,height,hp,attack,defense,toughness,range,speed,kb] = stats;
  const values = [['生命值',hp+' 点'],['基础攻击',attack===null?'无':attack+' 点'],['护甲',defense],['护甲韧性',toughness],['追踪范围',range+' 格'],['移速属性',speed],['击退抗性',Math.round(kb*100)+'%'],['宽 × 高',width+' × '+height]];
  const egg = id+'_spawn_egg';
  const more = new Set(groupsByGuide[guide]);
  if (items[egg]) more.add(egg);
  more.delete(id);
  return `<div class="wrap page entry"><a class="back" href="#bestiary/${families.indexOf(family)+1}">← 生物图鉴 / ${family}</a>
    <div class="specimen"><button class="zoom" aria-label="放大实机图"><img src="img/mobs/${id}.webp" alt="${name}实机截图"></button>
    <div><h1>${name}</h1><code>spd:${id}</code><dl>${values.map(([k,v])=>`<div><dt>${k}</dt><dd>${v}</dd></div>`).join('')}</dl></div></div>
    <small>图为游戏测试场实拍。表中为基础属性，尺寸单位为格。技能、装备、难度与形态会影响实际表现。</small>
    <h2>出没地点</h2><p>${annotate(place,id)}</p>
    ${spawn?`<small>群系追加生成权重 ${spawn[0]} · 每组 ${spawn[1]===spawn[2]?spawn[1]:spawn[1]+'–'+spawn[2]} 只。权重用于候选生物间的抽选，实际出现还受环境和额外判定影响。</small>`:''}
    <h2>能力与应对</h2><p>${annotate(skills,id)}</p>
    ${drops?.length?'<h2>基础掉落表</h2><div class="chips">'+drops.map(([k,n,rate])=>chip(k,` ×${n} · ${rate}`)).join('')+'</div>':''}
    ${related('相关图鉴',[...more])}<h2>相关攻略</h2>${links([guide])}</div>`;
}
