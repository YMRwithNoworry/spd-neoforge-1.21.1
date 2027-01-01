const main = document.querySelector('#main');
const finder = document.querySelector('#finder');
const viewer = document.querySelector('#viewer');
const query = document.querySelector('#query');
const results = document.querySelector('#results');
const arrow = '<svg viewBox="0 0 24 24"><path d="M4 12h16m-7-7 7 7-7 7"/></svg>';
const groups = {
  world: ['世界探索', '从主世界的地下设施到异域竞技场，按目的地选择路线。'],
  fight: ['战斗指南', '识别感染状态，选择武器，提前熟悉首领的攻击信号。']
};
function links(ids) {
  return '<div class="links">' + ids.map(id => {
    const g = guides[id];
    return `<a href="#${id}"><img alt="" src="img/${g.icon}.png"><span>${g.title}</span>${arrow}</a>`;
  }).join('') + '</div>';
}
function cards(ids) {
  return '<div class="cards">' + ids.map(id => {
    const g = guides[id];
    return `<a href="#${id}"><img src="img/${g.image}.webp" alt=""><span>${g.title}${arrow}</span></a>`;
  }).join('') + '</div>';
}
function home() {
  return `<section class="hero">
    <div class="wrap">
      <div class="edition">MINECRAFT 1.21.1 <i></i> NEOFORGE</div>
      <h1>SPD <span>模组百科</span></h1>
      <p>从第一把怨铸剑到彼岸的新生，探索感染世界的生存指南。</p>
      <div class="actions"><a href="#start">新手入门 ${arrow}</a><a href="#index">浏览全部词条</a></div>
      <a class="location" href="#newborn"><svg viewBox="0 0 24 24"><path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.5"/></svg>彼岸 · 新生</a>
    </div>
  </section>
  <div class="wrap home">
    ${portals()}
    <h2>精选指南 <a href="#index">全部词条 ${arrow}</a></h2>
    ${cards(['weapon','lab','salt','arena'])}
    <h2>机制速查</h2>
    ${links(['infection','mobs','craft','newborn','survey','sea'])}
  </div>`;
}
function section([heading, body, image, caption, outputs], i) {
  const paragraphs = body.split('\n').map(line => line.startsWith('/')
    ? `<button class="command"><code>${line}</code><span>复制</span></button>`
    : `<p>${annotate(line)}</p>`).join('');
  const figure = image ? `<figure><button class="zoom" aria-label="放大截图"><img loading="lazy" src="img/${image}.webp" alt="${caption}"></button><figcaption>${caption}</figcaption></figure>` : '';
  return `<section id="part${i}"><h2>${heading}</h2>${paragraphs}${guideRecipes(outputs)}${figure}</section>`;
}
function article(id, g) {
  const toc = g.sections.map(([title],i) => `<a href="#${id}/${i}">${title}</a>`).join('');
  return `<div class="wrap page"><a class="back" href="#home">← 首页</a>
    <div class="article"><article><h1><img src="img/${g.icon}.png" alt="">${g.title}</h1>
    <p class="intro">${g.intro}</p>${id==='craft'?'<a class="term" href="#craft">查看全部配方图 →</a>':''}${g.sections.map(section).join('')}</article>
    <aside><strong>本页目录</strong>${toc}</aside></div>${related('相关图鉴',groupsByGuide[id])}<h2>继续阅读</h2>${links(g.next)}</div>`;
}
function render() {
  finder.close();
  viewer.close();
  const [id, index] = location.hash.slice(1).split('/');
  const g = Object.hasOwn(guides, id) && guides[id];
  const group = Object.hasOwn(groups, id) && groups[id];
  const inItems = id === 'items' || id === 'item';
  const inMobs = id === 'bestiary' || id === 'mob';
  const active = inItems ? 'items' : inMobs ? 'bestiary' : g ? g.group : group ? id : 'home';
  document.querySelectorAll('nav a').forEach(a => a.classList.toggle('active', a.hash === '#' + active));
  if (id==='item' && Object.hasOwn(items,index)) {
    main.innerHTML = itemPage(index);
  } else if (id==='mob' && Object.hasOwn(creatures,index)) {
    main.innerHTML = creaturePage(index);
  } else if (inItems || inMobs) {
    main.innerHTML = library(inMobs,index);
  } else if (id === 'craft' && !/^\d+$/.test(index)) {
    main.innerHTML = recipeBook(index);
    main.querySelector('#recipe-search').addEventListener('input',filterRecipes);
  } else if (g) {
    main.innerHTML = article(id, g);
  } else if (group || id === 'index') {
    const ids = Object.keys(guides).filter(key => !group || guides[key].group === id);
    main.innerHTML = `<div class="wrap page"><a class="back" href="#home">← 首页</a><h1>${group ? group[0] : '全部词条'}</h1>
      ${group ? '<p class="intro">' + group[1] + '</p>' + cards(ids) : portals()+links(ids)}</div>`;
  } else {
    main.innerHTML = home();
  }
  document.title = main.querySelector('h1').textContent + ' · SPD Wiki';
  main.focus({preventScroll:true});
  const part = g && document.getElementById('part' + index);
  if (part) part.scrollIntoView();
  else window.scrollTo(0,0);
}
function search() {
  const term = query.value.trim().toLowerCase();
  results.replaceChildren();
  if (term) {
    const key = term.replace(/^spd:/,'');
    const hits = [];
    for (const id of [...creatureIds,...itemIds]) {
      const name = (items[id] || creatures[id]).name.toLowerCase();
      const category = items[id]?.category || profiles[id][0];
      const aliases = id==='grudge_remains_spear' ? '怨骸长矛' : '';
      const direct = id===key || name===key || aliases===key;
      const partial = name.includes(key) || id.includes(key) || aliases.includes(key) || category.includes(key);
      const detail = items[id] ? describe(id) : profiles[id].join(' ');
      if (direct || partial || detail.toLowerCase().includes(key)) {
        hits.push({id,category,rank:direct ? 0 : partial ? 1 : 2,length:name.length});
      }
    }
    hits.sort((a,b) => a.rank-b.rank || a.length-b.length);
    for (const {id,category} of hits) results.insertAdjacentHTML('beforeend',chip(id,' · '+category));
  }
  for (const [id,g] of Object.entries(guides)) {
    const part = g.sections.findIndex(s => s.slice(0,4).join(' ').toLowerCase().includes(term));
    const direct = (g.title + g.intro).toLowerCase().includes(term);
    if (!direct && part < 0) continue;
    const a = document.createElement('a');
    a.href = '#' + id + (direct ? '' : '/' + part);
    a.textContent = g.title + (direct ? '　' + g.intro : ' › ' + g.sections[part][0]);
    a.onclick = () => finder.close();
    results.append(a);
  }
  if (!results.children.length) results.textContent = '没有匹配的词条，试试「门禁卡」「反应釜」或「新生」。';
}
function openSearch() {
  query.value = '';
  search();
  finder.showModal();
  query.focus();
}
document.querySelector('#search').onclick = openSearch;
query.oninput = search;
query.onkeydown = event => {
  if (event.key === 'Enter' && !event.isComposing) results.querySelector('a')?.click();
};
document.onkeydown = event => {
  if (event.key === '/' && !finder.open && !viewer.open) {
    event.preventDefault();
    openSearch();
  }
};
for (const dialog of [finder, viewer]) {
  dialog.onclick = e => {
    if (e.target === dialog || e.target.hasAttribute('data-close')) dialog.close();
  };
}
main.onclick = async event => {
  const picture = event.target.closest('.zoom')?.querySelector('img');
  if (picture) {
    const img = viewer.querySelector('img');
    img.src = picture.src;
    img.alt = picture.alt;
    viewer.showModal();
  }
  const button = event.target.closest('.command');
  if (button) {
    const code = button.querySelector('code');
    try {
      await navigator.clipboard.writeText(code.textContent);
      button.lastChild.textContent = '已复制';
    } catch {
      window.getSelection().selectAllChildren(code);
      button.lastChild.textContent = '请手动复制';
    }
  }
};
window.addEventListener('hashchange',render);
render();
