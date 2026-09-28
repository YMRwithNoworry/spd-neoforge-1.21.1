'use strict';
// 生成 SPD 的全部 .fx 资源。
//
// 用法：node tools/fxgen/gen.js [输出目录]
// 默认输出到 src/main/resources/assets/spd/fx/。
//
// Photon2 的 .fx 是它自己的 gzip 压缩 NBT；这里离线按它 2.2.6 的真实结构生成
// （结构由 client/vfx/FxSchemaProbe 在游戏内 dump 得到，另见 build/fxschema.txt）。
// 生成后用 client/vfx/VfxAssetValidator 在游戏内走 Photon2 的真实加载路径校验。

const fs = require('node:fs');
const path = require('node:path');
const P = require('./photonfx');
const L = require('./layers');

const outDir = process.argv[2] || path.join('src', 'main', 'resources', 'assets', 'spd', 'fx');
fs.mkdirSync(outDir, { recursive: true });

const { PALETTE: C, A } = L;

/**
 * 血雨专用的发射体积：把盒子抬到玩家上方，粒子在世界空间里自由下落。
 *
 * <p>与技能的图层不同，血雨是<b>常驻环境层</b>：它跟着玩家走，但粒子一旦生成就留在世界里，
 * 所以 simulationSpace 用 World（Local 会让雨滴跟着玩家"平移"，玩家一走雨就斜得不像雨）。
 * Box 形状的尺寸走 ShapeSetting.scale，位置靠 position 抬高 —— 见 layers.js 的 shapeBox 注释。</p>
 */
const rainBox = (x, y, z, offsetY) => L.C({
  position: P.fn3(P.constant(0, 'd'), P.constant(offsetY, 'd'), P.constant(0, 'd')),
  rotation: P.fn3(0),
  scale: P.fn3(P.constant(x, 'd'), P.constant(y, 'd'), P.constant(z, 'd')),
  shape: L.C({ data: L.C({ emitFrom: L.Str('Volume') }), type: L.Str('box') }),
});

/** 雨滴：细长、竖直、被重力拽着往下掉（StretchedBillboard 把速度方向拉成条）。 */
const rainDrop = (name, cfg) => L.particle(name, Object.assign({
  looping: true,
  simulationSpace: 'World',
  startSpeed: P.constant(0.4),
  startSize: [P.constant(0.06, 'd'), P.constant(0.06, 'd'), P.constant(0.06, 'd')],
  startColor: P.color(P.rgb(...A(C.inkRed, 0.85))),
  physics: P.toggle(true, { gravity: P.constant(-9.8), friction: P.constant(0.0) }),
  colorOverLifetime: L.fadeInOut(C.inkRed, 0.8, 0.0),
  renderer: P.rendererSettings({
    slots: [L.liquidSlot()], layer: 'Translucent',
    extra: { renderMode: 'StretchedBillboard', velocityScale: 0.9, lengthScale: 2.4, cull: false },
  }),
}, cfg));

/** 所有技能 → 特效 id → 对象列表。 */
const EFFECTS = {

  // ------------------------------------------------------------------
  // 01 感染爆发
  // ------------------------------------------------------------------
  infection_burst_omen: () => [
    // 预兆：体表渗出极细的黑雾，几乎不动
    L.smoke('omen_seep', {
      durationTicks: 30, emissionRate: 6, lifetime: 40, speed: 0.05, size: 0.9,
      c: A(C.inkRed, 1), shape: L.shapeBox(0.7, 0.9, 0.7), maxParticles: 90, looping: true,
    }),
    L.embers('omen_motes', {
      durationTicks: 30, emissionRate: 10, lifetime: 34, speed: 0.06, size: 0.03,
      c: A(C.core, 1), shape: L.shapeBox(0.6, 0.8, 0.6), maxParticles: 90, looping: true,
    }),
  ],

  infection_burst_charge: () => [
    // 蓄力：大量黑色液滴与碎片被“吸”向核心（用向内的初速度 + 无重力做回流）
    L.particle('charge_inflow_drops', {
      duration: 36, looping: false, maxParticles: 500,
      emissionRate: 30,
      startLifetime: P.constant(24, 'i'),
      startSpeed: P.constant(0),
      startSize: [P.constant(0.07, 'd'), P.constant(0.07, 'd'), P.constant(0.07, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(2.6, 1),
      velocityOverLifetime: P.toggle(true, {
        space: L.Str('World'),
        radial: P.constant(-3.2),
        orbital: P.fn3(0, 1.2, 0),
      }),
      colorOverLifetime: L.fadeInOut(C.inkRed, 0.9, 0.2),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    L.particle('charge_inflow_specks', {
      duration: 36, looping: false, maxParticles: 400,
      emissionRate: 14,
      startLifetime: P.constant(20, 'i'),
      startSpeed: P.constant(0),
      startSize: [P.constant(0.06, 'd'), P.constant(0.06, 'd'), P.constant(0.06, 'd')],
      startColor: P.color(P.rgb(...A(C.danger, 1))),
      shape: L.shapeSphere(2.2, 1),
      velocityOverLifetime: P.toggle(true, {
        space: L.Str('World'),
        radial: P.constant(-2.4),
      }),
      colorOverLifetime: L.fadeInOut(C.danger, 1.0, 0.0),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
    // 蓄力：缓慢扩张的黑红能量环
    L.pulseRing('charge_ring', {
      durationTicks: 34, radius: 2.2, count: 110, lifetime: 30, c: A(C.core, 1), speed: -0.8,
      size: 0.2, looping: true, interval: 6, maxParticles: 300,
    }),
    // 「大量液滴被吸向感染核心」：力场负责把附近所有粒子都往中心拉，
    // 比只给每个粒子一个固定的向内初速度更有“正在被吸入”的动态感。
    L.pullField('charge_pull', { startRange: 0, endRange: 3.4, strength: 3.0, drag: 0.02, rotation: 0.4 }),
  ],

  infection_burst_core: () => [
    // 核心逐渐变亮：白热中心 + 暗红外晕
    L.coreGlow('core_white', {
      durationTicks: 34, bursts: [{ time: 0, count: 10 }, { time: 10, count: 10 }, { time: 20, count: 14 }],
      lifetime: 12, speed: 0.05, size: 0.5, color: C.white, maxParticles: 80,
    }),
    L.coreGlow('core_red', {
      durationTicks: 34, bursts: [{ time: 0, count: 14 }, { time: 12, count: 14 }, { time: 22, count: 18 }],
      lifetime: 16, speed: 0.12, size: 0.24, color: C.coreHot, maxParticles: 120,
    }),
  ],

  infection_burst_blast: () => [
    // 爆发第一层：白热核心闪光。这是整个技能最亮的一瞬间，负责把「爆炸发生了」喊出来。
    // 尺寸刻意克制：0.95 时白色会把黑液 / 暗红两层全盖住，实拍成一颗纯白球；
    // 现在是「亮而短」，让黑色液滴与暗红能量在它冷却后接管画面。
    L.coreGlow('blast_flash', {
      durationTicks: 12, bursts: [{ time: 0, count: 38 }], lifetime: 7, speed: 0.5,
      size: 0.62, color: C.white, maxParticles: 90,
    }),
    // 第二层：一圈更小的纯白亮点，落在核心外沿 —— 「少量白色高亮」的感染视觉语言。
    L.coreGlow('blast_glint', {
      durationTicks: 12, bursts: [{ time: 0, count: 18 }], lifetime: 7, speed: 2.6,
      size: 0.16, color: C.white, maxParticles: 40, shape: L.shapeSphere(0.25, 1),
    }),
    // 黑色液滴四散：尺寸给足才有「黏稠液体被炸开」的体积感，太小只会变成一地小点。
    L.droplets('blast_drops', {
      durationTicks: 22, bursts: [{ time: 0, count: 84 }], lifetime: 44, speed: 5.0,
      size: 0.15, c: A(C.ink, 1), shape: L.shapeSphere(0.35, 1), maxParticles: 260,
    }),
    // 黑色碎片：高速拉长，负责“碎裂”的方向感
    L.shards('blast_shards', {
      durationTicks: 20, bursts: [{ time: 0, count: 64 }], lifetime: 30, speed: 8.0,
      size: 0.09, c: A(C.ink, 1), shape: L.shapeSphere(0.3, 1), maxParticles: 220,
    }),
    // 暗红能量
    L.coreGlow('blast_energy', {
      durationTicks: 18, bursts: [{ time: 0, count: 46 }], lifetime: 24, speed: 3.0,
      size: 0.26, color: C.danger, maxParticles: 200,
    }),
    // 少量烟雾：刻意压小压稀，否则会把上面几层全糊住（实拍踩过）
    L.smoke('blast_smoke', {
      durationTicks: 30, emissionRate: 12, lifetime: 70, speed: 0.6, size: 0.75,
      c: A(C.smoke, 1), shape: L.shapeBox(1.2, 0.4, 1.2), maxParticles: 80,
    }),
  ],

  infection_burst_shockwave: () => [
    // 快速扩张的冲击波（地面附近向外扩散）
    L.shockRing('shock_ring', { durationTicks: 22, radius: 5.5, lifetime: 20, c: A(C.core, 1), count: 160, speed: 5.5, maxParticles: 320 }),
    L.shockRing('shock_dust', { durationTicks: 26, radius: 6.5, lifetime: 26, c: A(C.inkRed, 1), count: 120, speed: 6.5, maxParticles: 260 }),
  ],

  infection_burst_residue: () => [
    // 残留：缓慢漂浮的黑雾与液滴
    L.smoke('residue_mist', {
      durationTicks: 40, emissionRate: 6, lifetime: 90, speed: 0.12, size: 1.5,
      c: A(C.smoke, 1), shape: L.shapeCircle(3.5, 360), maxParticles: 90, looping: false,
    }),
    L.embers('residue_motes', {
      durationTicks: 40, emissionRate: 8, lifetime: 70, speed: 0.08, size: 0.035,
      c: A(C.core, 1), shape: L.shapeCircle(3.0, 360), maxParticles: 110, looping: false,
    }),
  ],

  // ------------------------------------------------------------------
  // 02 恨意领域
  // ------------------------------------------------------------------
  hatred_field_seed: () => [
    // 展开：一圈暗红涟漪从中心推开
    L.pulseRing('seed_ripple', { durationTicks: 40, radius: 1.0, count: 40, lifetime: 30, c: A(C.core, 1), speed: 0.35, size: 0.14, looping: false, maxParticles: 120 }),
    L.smoke('seed_mist', { durationTicks: 40, emissionRate: 10, lifetime: 60, speed: 0.1, size: 1.6, c: A(C.inkRed, 1), shape: L.shapeCircle(1.5, 360), maxParticles: 80, looping: false }),
  ],

  hatred_field_core: () => [
    // 常驻核心：非常淡的黑红
    L.smoke('field_core_mist', {
      durationTicks: 100, emissionRate: 4, lifetime: 120, speed: 0.02, size: 3.0,
      c: A(C.inkRed, 1), shape: L.shapeSphere(1.2, 1), maxParticles: 60, looping: true,
    }),
    L.coreGlow('field_core_ember', {
      durationTicks: 100, bursts: [{ time: 0, count: 6 }], lifetime: 60, speed: 0.02,
      size: 0.4, color: A(C.core, 1), maxParticles: 40,
    }),
    // 「所有粒子拥有缓慢向中心吸引的运动趋势」：这是领域里唯一一个力场，负责这件事
    L.pullField('field_pull', { startRange: 0, endRange: 9, strength: 0.35, drag: 0.08, rotation: 0.06 }),
  ],

  hatred_field_ground: () => [
    // 地面：黑色感染裂纹
    L.groundCracks('field_cracks', { durationTicks: 100, radius: 8, emissionRate: 26, lifetime: 90, c: A(C.rust, 1), maxParticles: 600 }),
    L.groundCracks('field_cracks_fine', { durationTicks: 100, radius: 5, emissionRate: 18, lifetime: 60, c: A(C.core, 1), maxParticles: 400 }),
  ],

  hatred_field_motes: () => [
    // 空气：大量极细小黑色颗粒，缓慢向中心吸引
    L.particle('field_motes', {
      duration: 100, looping: true, maxParticles: 420,
      emissionRate: 22,
      startLifetime: P.constant(120, 'i'),
      startSpeed: P.constant(0),
      startSize: [P.constant(0.03, 'd'), P.constant(0.03, 'd'), P.constant(0.03, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(8.0, 1),
      velocityOverLifetime: P.toggle(true, { space: L.Str('World'), radial: P.constant(-0.25), orbital: P.fn3(0, 0.15, 0) }),
      colorOverLifetime: L.steady(A(C.core, 1), 0.5),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
  ],

  hatred_field_rim: () => [
    // 边缘：极薄的红黑环，一呼一吸
    L.pulseRing('field_rim', { durationTicks: 100, radius: 9.0, count: 120, lifetime: 40, c: A(C.danger, 1), speed: 0.0, size: 0.1, looping: true, interval: 20, maxParticles: 300 }),
  ],

  // ------------------------------------------------------------------
  // 03 黑潮
  // ------------------------------------------------------------------
  black_tide_gather: () => [
    // 汇聚：体表液体向口部聚集，明显黏稠
    L.particle('gather_glob', {
      duration: 30, looping: false, maxParticles: 260,
      emissionRate: 18,
      startLifetime: P.constant(26, 'i'),
      startSpeed: P.constant(0),
      startSize: [P.constant(0.12, 'd'), P.constant(0.12, 'd'), P.constant(0.12, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(1.4, 1),
      velocityOverLifetime: P.toggle(true, { space: L.Str('World'), radial: P.constant(-1.6) }),
      colorOverLifetime: L.fadeInOut(C.inkRed, 0.9, 0.3),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    L.pulseRing('gather_ring', { durationTicks: 30, radius: 1.2, count: 40, lifetime: 24, c: A(C.core, 1), speed: -0.5, size: 0.1, looping: false, maxParticles: 140 }),
  ],

  black_tide_creep: () => [
    // 爬行：贴地高速推进的黑色液面（用扁平圆柱 + 前进方向的初速度）
    L.particle('creep_surface', {
      duration: 28, looping: false, maxParticles: 600,
      emissionRate: 60,
      startLifetime: P.constant(18, 'i'),
      startSpeed: P.constant(6.0),
      startSize: [P.constant(0.9, 'd'), P.constant(0.06, 'd'), P.constant(0.9, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeCircle(1.4, 360),
      simulationSpace: 'Local',
      colorOverLifetime: L.steady(A(C.inkRed, 1), 0.85),
      renderer: P.rendererSettings({
        slots: [L.liquidSlot()],
        layer: 'Translucent',
        extra: { renderMode: 'Horizontal', cull: false },
      }),
    }),
    // 黑潮的“生命感”主要来自这条拖尾：沿地面爬行时在身后拉出一道粗的黑色液带。
    // 它靠 Trail 的机理工作 —— 所以 black_tide_creep 用的是 cueFlying（真的在移动）。
    L.liquidRibbon('creep_ribbon', {
      durationTicks: 28, looping: false, thickness: 1.3, c: A(C.ink, 1), alpha: 0.95, gravity: -4.0,
    }),
    L.groundCracks('creep_veins', { durationTicks: 28, radius: 2.5, emissionRate: 30, lifetime: 30, c: A(C.rust, 1), maxParticles: 400 }),
  ],

  black_tide_wall: () => [
    // 浪墙：抬升的黑色液墙
    L.particle('wall_body', {
      // 读起来要像「一堵液体」而不是「一个黑方块」，关键在三点：
      //   1. 每个粒子的尺寸要有随机差异 —— 全部同尺寸 + 都朝摄像机（Billboard）会严丝合缝地
      //      叠成一个圆角矩形，实拍就是这样，改了几轮尺寸/密度都没用；
      //   2. 有初速度让它们散开、互相错位；
      //   3. 数量给足，靠重叠形成连续表面。
      duration: 20, looping: false, maxParticles: 600,
      emissionRate: 62,
      startLifetime: P.constant(13, 'i'),
      // 速度：1.6 会把液墙吹散成一地孤立液滴（实拍），0.5 又完全不动、糊成一块。
      // 0.8 是「整片在推进但表面不规则」的那个点。
      startSpeed: P.constant(0.8),
      startSize: [P.random(0.45, 0.95), P.random(0.8, 1.5), P.random(0.22, 0.45)],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeBox(3.6, 2.0, 0.6),
      colorOverLifetime: L.steady(A(C.inkRed, 1), 0.9),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent', extra: { cull: false } }),
    }),
    L.coreGlow('wall_glow', {
      durationTicks: 20, bursts: [{ time: 0, count: 30 }], lifetime: 18, speed: 0.4,
      size: 0.35, color: A(C.core, 1), maxParticles: 160,
    }),
    L.tendrils('wall_tendrils', { durationTicks: 20, emissionRate: 20, lifetime: 16, speed: 1.5, size: 0.1, c: A(C.ink, 1), shape: L.shapeBox(3.0, 1.2, 0.3), maxParticles: 200, looping: false }),
    // 浪墙扑下去时身后拖出的厚重液带
    L.liquidRibbon('wall_ribbon', {
      durationTicks: 20, looping: false, thickness: 0.9, c: A(C.ink, 1), alpha: 0.95, gravity: -8.0,
    }),
  ],

  black_tide_crash: () => [
    // 扑击：液墙拍下去
    L.droplets('crash_drops', { durationTicks: 22, bursts: [{ time: 0, count: 120 }], lifetime: 40, speed: 4.0, size: 0.11, c: A(C.ink, 1), shape: L.shapeBox(3.0, 1.2, 1.0), maxParticles: 400 }),
    L.coreGlow('crash_flash', { durationTicks: 16, bursts: [{ time: 0, count: 26 }], lifetime: 12, speed: 1.2, size: 0.5, color: A(C.coreHot, 1), maxParticles: 120 }),
    L.smoke('crash_mist', { durationTicks: 26, emissionRate: 16, lifetime: 60, speed: 0.4, size: 1.4, c: A(C.smoke, 1), shape: L.shapeBox(3.0, 0.5, 1.5), maxParticles: 120, looping: false }),
  ],

  black_tide_splash: () => [
    // 命中之后的飞溅与小型触手
    L.droplets('splash_drops', { durationTicks: 26, bursts: [{ time: 0, count: 70 }], lifetime: 36, speed: 3.0, size: 0.08, c: A(C.ink, 1), shape: L.shapeCircle(1.6, 360), maxParticles: 300 }),
    L.tendrils('splash_tendrils', { durationTicks: 30, emissionRate: 14, lifetime: 30, speed: 1.0, size: 0.09, c: A(C.ink, 1), shape: L.shapeCircle(1.2, 360), maxParticles: 200, looping: false }),
    L.groundCracks('splash_stain', { durationTicks: 34, radius: 2.4, emissionRate: 22, lifetime: 50, c: A(C.rust, 1), maxParticles: 300 }),
  ],

  // ------------------------------------------------------------------
  // 04 感染之矛
  // ------------------------------------------------------------------
  spears_tendrils: () => [
    // 背后展开的触手/尖刺，低活性摆动
    L.tendrils('tendril_fan', { durationTicks: 60, emissionRate: 26, lifetime: 50, speed: 0.5, size: 0.16, c: A(C.ink, 1), shape: L.shapeCone(45, 1.4, 360), maxParticles: 400 }),
    L.tendrils('tendril_fan_inner', { durationTicks: 60, emissionRate: 16, lifetime: 44, speed: 0.35, size: 0.1, c: A(C.inkRed, 1), shape: L.shapeCone(30, 0.9, 360), maxParticles: 260 }),
  ],

  spears_lock: () => [
    // 锁定：每根触手末端暗红高亮
    L.coreGlow('lock_tips', {
      durationTicks: 26, bursts: [{ time: 0, count: 18 }, { time: 8, count: 18 }, { time: 16, count: 24 }],
      // 数量收一点：加色混合下几十个重叠会从「暗红」堆成刺眼的橙，和感染语言的暗红对不上。
      lifetime: 12, speed: 0.15, size: 0.22, color: A(C.danger, 1), maxParticles: 120,
      shape: L.shapeCone(50, 2.0, 360),
    }),
    L.pulseRing('lock_ring', { durationTicks: 26, radius: 2.4, count: 80, lifetime: 20, c: A(C.core, 1), speed: -0.6, size: 0.1, looping: true, interval: 8, maxParticles: 240 }),
    // 触手末端的一点白热：telegraph 必须一眼可见，纯暗红在夜里不够醒目。
    // 这也是「少量白色高亮」在战斗技能里的落点。
    L.coreGlow('lock_glint', {
      durationTicks: 26, bursts: [{ time: 0, count: 12 }, { time: 12, count: 16 }], lifetime: 6, speed: 0.1,
      size: 0.1, color: C.white, maxParticles: 40, shape: L.shapeCone(50, 2.0, 360),
    }),
  ],

  spears_volley: () => [
    // 齐射：全部触手瞬间拉直
    L.shards('volley_spikes', { durationTicks: 16, bursts: [{ time: 0, count: 60 }], lifetime: 12, speed: 14.0, size: 0.12, c: A(C.ink, 1), shape: L.shapeCone(12, 2.0, 360), maxParticles: 200 }),
    L.coreGlow('volley_flash', { durationTicks: 12, bursts: [{ time: 0, count: 20 }], lifetime: 8, speed: 0.8, size: 0.4, color: A(C.white, 1), maxParticles: 80 }),
  ],

  spears_trail: () => [
    // 飞行拖尾：黑色主体 + 红色核心 + 液滴
    L.particle('trail_body', {
      duration: 34, looping: true, maxParticles: 400,
      emissionRate: 90,
      startLifetime: P.constant(14, 'i'),
      startSpeed: P.constant(0.2),
      startSize: [P.constant(0.16, 'd'), P.constant(0.16, 'd'), P.constant(0.16, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeDot(),
      colorOverLifetime: L.fadeInOut(C.inkRed, 0.9, 0.0),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    L.particle('trail_core', {
      duration: 34, looping: true, maxParticles: 260,
      emissionRate: 60,
      startLifetime: P.constant(10, 'i'),
      startSpeed: P.constant(0.05),
      startSize: [P.constant(0.07, 'd'), P.constant(0.07, 'd'), P.constant(0.07, 'd')],
      startColor: P.color(P.rgb(...A(C.coreHot, 1))),
      shape: L.shapeDot(),
      colorOverLifetime: L.fadeInOut(C.coreHot, 1.0, 0.0),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
    // 矛本体是一条会飞的黑色液带 + 一根暗红能量束：
    // 配合 cueFlying 的位移，Trail 才会真的拉出轨迹而不是缩成一个点。
    L.liquidRibbon('spear_ribbon', {
      durationTicks: 34, looping: false, thickness: 0.5, c: A(C.ink, 1), alpha: 0.95,
      gravity: -1.5, damping: 1.2, cornerRoundness: 8,
    }),
    L.infectionBeam('spear_core_beam', {
      durationTicks: 34, width: 0.07, end: [0, 0, -1.6], c: A(C.coreHot, 1),
    }),
  ],

  spears_hit: () => [
    // 命中：小型感染爆炸
    L.coreGlow('hit_flash', { durationTicks: 16, bursts: [{ time: 0, count: 22 }], lifetime: 10, speed: 0.7, size: 0.4, color: A(C.coreHot, 1), maxParticles: 90 }),
    L.droplets('hit_drops', { durationTicks: 20, bursts: [{ time: 0, count: 40 }], lifetime: 30, speed: 3.0, size: 0.07, c: A(C.ink, 1), shape: L.shapeSphere(0.3, 1), maxParticles: 200 }),
    L.tendrils('hit_tendrils', { durationTicks: 24, emissionRate: 12, lifetime: 24, speed: 1.4, size: 0.08, c: A(C.ink, 1), shape: L.shapeSphere(0.4, 1), maxParticles: 140, looping: false }),
    L.groundCracks('hit_stain', { durationTicks: 30, radius: 1.6, emissionRate: 18, lifetime: 40, c: A(C.rust, 1), maxParticles: 220 }),
  ],

  // ------------------------------------------------------------------
  // 05 血肉重构
  // ------------------------------------------------------------------
  reconstruction_wound: () => [
    // 创口：黑色液体从内部流出
    L.particle('wound_oozing', {
      duration: 26, looping: true, maxParticles: 260,
      emissionRate: 30,
      startLifetime: P.constant(30, 'i'),
      startSpeed: P.constant(0.3),
      startSize: [P.constant(0.18, 'd'), P.constant(0.18, 'd'), P.constant(0.18, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(0.6, 1),
      physics: P.toggle(true, { gravity: P.constant(-3.0), friction: P.constant(0.5) }),
      colorOverLifetime: L.fadeInOut(C.inkRed, 0.95, 0.1),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    L.coreGlow('wound_glow', { durationTicks: 20, bursts: [{ time: 0, count: 12 }], lifetime: 16, speed: 0.1, size: 0.25, color: A(C.core, 1), maxParticles: 60 }),
  ],

  reconstruction_sinew: () => [
    // 细丝连接附近组织
    L.tendrils('sinew_threads', { durationTicks: 56, emissionRate: 26, lifetime: 40, speed: 0.6, size: 0.05, c: A(C.ink, 1), shape: L.shapeSphere(0.9, 1), maxParticles: 400 }),
    L.tendrils('sinew_red', { durationTicks: 56, emissionRate: 14, lifetime: 34, speed: 0.45, size: 0.035, c: A(C.core, 1), shape: L.shapeSphere(0.8, 1), maxParticles: 260 }),
  ],

  reconstruction_growth: () => [
    // 骨骼先出现 → 黑色肉体生长
    L.particle('growth_bone', {
      duration: 62, looping: false, maxParticles: 400,
      emissionRate: 20,
      startLifetime: P.constant(40, 'i'),
      startSpeed: P.constant(0.12),
      startSize: [P.constant(0.1, 'd'), P.constant(0.5, 'd'), P.constant(0.1, 'd')],
      startColor: P.color(P.rgb(...A(C.rust, 1))),
      shape: L.shapeSphere(0.8, 1),
      colorOverLifetime: L.fadeInOut(C.rust, 0.9, 0.2),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    L.particle('growth_flesh', {
      duration: 62, looping: false, maxParticles: 600,
      emissionRate: 40,
      startLifetime: P.constant(30, 'i'),
      startSpeed: P.constant(0.2),
      startSize: [P.constant(0.3, 'd'), P.constant(0.3, 'd'), P.constant(0.3, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(0.9, 1),
      colorOverLifetime: L.fadeInOut(C.inkRed, 0.95, 0.3),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
  ],

  reconstruction_shell: () => [
    // 甲壳硬化：一圈骤然收紧的暗红高亮
    L.pulseRing('shell_ring', { durationTicks: 32, radius: 1.4, count: 70, lifetime: 20, c: A(C.coreHot, 1), speed: -1.2, size: 0.12, looping: false, maxParticles: 200 }),
    L.coreGlow('shell_glint', { durationTicks: 20, bursts: [{ time: 0, count: 18 }], lifetime: 12, speed: 0.5, size: 0.3, color: A(C.white, 1), maxParticles: 80 }),
    L.groundCracks('shell_settle', { durationTicks: 30, radius: 1.8, emissionRate: 14, lifetime: 36, c: A(C.rust, 1), maxParticles: 160 }),
  ],

  // ------------------------------------------------------------------
  // 06 伪装爆裂（前 80% 克制，最后 20% 爆发）
  // ------------------------------------------------------------------
  mimic_calm: () => [
    // 伪装：几乎看不见的细微抖动
    L.embers('calm_tremble', {
      durationTicks: 80, emissionRate: 2, lifetime: 60, speed: 0.02, size: 0.02,
      c: A(C.inkRed, 1), shape: L.shapeBox(0.35, 0.3, 0.35), maxParticles: 40, looping: true,
    }),
  ],

  mimic_crack: () => [
    // 细裂纹渗出黑液
    L.particle('crack_line', {
      duration: 46, looping: true, maxParticles: 200,
      emissionRate: 8,
      startLifetime: P.constant(40, 'i'),
      startSpeed: P.constant(0.05),
      startSize: [P.constant(0.05, 'd'), P.constant(0.28, 'd'), P.constant(0.05, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeBox(0.4, 0.4, 0.4),
      colorOverLifetime: L.fadeInOut(C.ink, 0.9, 0.2),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    L.coreGlow('crack_red', { durationTicks: 46, bursts: [{ time: 0, count: 4 }], lifetime: 30, speed: 0.03, size: 0.06, color: A(C.danger, 1), maxParticles: 40 }),
  ],

  mimic_erupt: () => [
    // 最后 20%：整个身体从内部打开
    L.coreGlow('erupt_flash', { durationTicks: 18, bursts: [{ time: 0, count: 46 }], lifetime: 10, speed: 0.9, size: 1.0, color: A(C.white, 1), maxParticles: 120 }),
    L.droplets('erupt_drops', { durationTicks: 26, bursts: [{ time: 0, count: 110 }], lifetime: 44, speed: 6.0, size: 0.1, c: A(C.ink, 1), shape: L.shapeSphere(0.6, 1), maxParticles: 400 }),
    L.shards('erupt_debris', { durationTicks: 26, bursts: [{ time: 0, count: 80 }], lifetime: 36, speed: 7.5, size: 0.07, c: A(C.ink, 1), shape: L.shapeSphere(0.5, 1), maxParticles: 300 }),
    L.coreGlow('erupt_red', { durationTicks: 24, bursts: [{ time: 0, count: 60 }], lifetime: 26, speed: 4.0, size: 0.18, color: A(C.danger, 1), maxParticles: 260 }),
    L.shockRing('erupt_wave', { durationTicks: 24, radius: 4.0, lifetime: 20, c: A(C.core, 1), count: 130, speed: 5.0, maxParticles: 280 }),
  ],

  mimic_tendrils: () => [
    // 大量黑色触手向外爆发
    L.tendrils('erupt_tendrils', { durationTicks: 42, emissionRate: 34, lifetime: 36, speed: 2.2, size: 0.13, c: A(C.ink, 1), shape: L.shapeSphere(0.7, 1), maxParticles: 400, looping: false }),
    L.smoke('erupt_smoke', { durationTicks: 40, emissionRate: 14, lifetime: 70, speed: 0.5, size: 1.2, c: A(C.smoke, 1), shape: L.shapeSphere(1.0, 1), maxParticles: 120, looping: false }),
  ],

  // ------------------------------------------------------------------
  // 07 感染传染
  // ------------------------------------------------------------------
  chain_mist: () => [
    // 感染雾
    L.smoke('chain_mist', { durationTicks: 40, emissionRate: 14, lifetime: 70, speed: 0.15, size: 1.1, c: A(C.inkRed, 1), shape: L.shapeSphere(0.8, 1), maxParticles: 140, looping: false }),
    L.embers('chain_motes', { durationTicks: 40, emissionRate: 10, lifetime: 50, speed: 0.1, size: 0.035, c: A(C.core, 1), shape: L.shapeSphere(0.8, 1), maxParticles: 120, looping: false }),
  ],

  chain_link: () => [
    // 连接线：像神经/血管，不像激光
    L.tendrils('link_thread', { durationTicks: 44, emissionRate: 60, lifetime: 16, speed: 0.35, size: 0.055, c: A(C.ink, 1), shape: L.shapeDot(), maxParticles: 500 }),
    L.particle('link_pulse', {
      duration: 44, looping: true, maxParticles: 260,
      emissionRate: 14,
      startLifetime: P.constant(12, 'i'),
      startSpeed: P.constant(0.15),
      startSize: [P.constant(0.05, 'd'), P.constant(0.05, 'd'), P.constant(0.05, 'd')],
      startColor: P.color(P.rgb(...A(C.danger, 1))),
      shape: L.shapeDot(),
      colorOverLifetime: L.fadeInOut(C.danger, 1.0, 0.0),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
    // 连接线要像“神经 / 血管”而不是激光：用一根细光束打底，外面裹一层不规则的神经拖尾。
    L.infectionBeam('link_beam', {
      durationTicks: 44, width: 0.05, end: [0, 0, -1.0], c: A(C.ink, 1),
    }),
  ],

  chain_flow: () => [
    // 快速移动的感染流
    L.particle('flow_stream', {
      duration: 44, looping: true, maxParticles: 420,
      emissionRate: 70,
      startLifetime: P.constant(14, 'i'),
      startSpeed: P.constant(0.2),
      startSize: [P.constant(0.09, 'd'), P.constant(0.09, 'd'), P.constant(0.09, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeDot(),
      colorOverLifetime: L.fadeInOut(C.inkRed, 1.0, 0.0),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    // 感染流从 A 爬到 B：飞行中的粗拖尾才有“黏稠能量在移动”的感觉
    L.liquidRibbon('flow_ribbon', {
      durationTicks: 44, looping: false, thickness: 0.7, c: A(C.ink, 1), alpha: 0.95,
      gravity: -3.0, damping: 1.0,
    }),
  ],

  chain_arrival: () => [
    // 抵达：目标身上一圈黑红扩散
    L.pulseRing('arrival_ring', { durationTicks: 34, radius: 0.6, count: 60, lifetime: 26, c: A(C.core, 1), speed: 1.4, size: 0.12, looping: false, maxParticles: 200 }),
    L.smoke('arrival_mist', { durationTicks: 34, emissionRate: 14, lifetime: 60, speed: 0.2, size: 1.0, c: A(C.inkRed, 1), shape: L.shapeSphere(0.6, 1), maxParticles: 120, looping: false }),
    L.coreGlow('arrival_flash', { durationTicks: 16, bursts: [{ time: 0, count: 16 }], lifetime: 10, speed: 0.5, size: 0.3, color: A(C.coreHot, 1), maxParticles: 80 }),
  ],

  // ------------------------------------------------------------------
  // 08 黑色日蚀
  // ------------------------------------------------------------------
  eclipse_dim: () => [
    // 环境压暗：低处缓慢扩散的黑雾（屏幕层的暗化由客户端后处理负责）
    L.smoke('dim_shroud', { durationTicks: 100, emissionRate: 6, lifetime: 200, speed: 0.05, size: 1.6, c: A(C.smoke, 1), shape: L.shapeSphere(1.8, 1), maxParticles: 70, looping: true }),
  ],

  eclipse_sphere: () => [
    // 巨大黑色球体逐渐扩大
    L.particle('sphere_body', {
      duration: 110, looping: true, maxParticles: 700,
      emissionRate: 40,
      startLifetime: P.constant(70, 'i'),
      startSpeed: P.constant(0.05),
      startSize: [P.constant(1.4, 'd'), P.constant(1.4, 'd'), P.constant(1.4, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(3.2, 1),
      colorOverLifetime: L.steady(A(C.ink, 1), 0.98),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent', extra: { cull: false } }),
    }),
    L.particle('sphere_shell', {
      duration: 110, looping: true, maxParticles: 500,
      emissionRate: 26,
      startLifetime: P.constant(60, 'i'),
      startSpeed: P.constant(0.02),
      startSize: [P.constant(1.7, 'd'), P.constant(1.7, 'd'), P.constant(1.7, 'd')],
      startColor: P.color(P.rgb(...A(C.inkRed, 1))),
      shape: L.shapeSphere(3.4, 0.15),
      colorOverLifetime: L.steady(A(C.inkRed, 1), 0.8),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent', extra: { cull: false } }),
    }),
  ],

  eclipse_rim: () => [
    // 边缘暗红环
    L.pulseRing('rim_ring', { durationTicks: 100, radius: 3.4, count: 140, lifetime: 40, c: A(C.core, 1), speed: 0.05, size: 0.16, looping: true, interval: 12, maxParticles: 400 }),
    L.coreGlow('rim_ember', { durationTicks: 100, bursts: [{ time: 0, count: 20 }], lifetime: 50, speed: 0.1, size: 0.3, color: A(C.danger, 1), maxParticles: 140 }),
  ],

  eclipse_shadow: () => [
    // 地面巨大阴影
    L.particle('shadow_disc', {
      duration: 84, looping: true, maxParticles: 240,
      emissionRate: 6,
      startLifetime: P.constant(80, 'i'),
      startSpeed: P.constant(0),
      startSize: [P.constant(9.0, 'd'), P.constant(0.02, 'd'), P.constant(9.0, 'd')],
      startColor: P.color(P.rgb(...A([0.0, 0.0, 0.0], 1))),
      shape: L.shapeCircle(9.0, 360),
      colorOverLifetime: L.steady([0.0, 0.0, 0.0], 0.85),
      renderer: P.rendererSettings({
        slots: [L.liquidSlot()],
        layer: 'Translucent',
        extra: { renderMode: 'Horizontal', cull: false },
      }),
    }),
    L.groundCracks('shadow_cracks', { durationTicks: 84, radius: 8.0, emissionRate: 20, lifetime: 70, c: A(C.rust, 1), maxParticles: 400 }),
  ],

  eclipse_ring: () => [
    // 巨大黑色环从 Boss 周围向外扩散
    L.shockRing('eclipse_wave_a', { durationTicks: 60, radius: 14.0, lifetime: 50, c: A(C.ink, 1), count: 260, speed: 8.0, maxParticles: 520 }),
    L.shockRing('eclipse_wave_b', { durationTicks: 60, radius: 18.0, lifetime: 56, c: A(C.core, 1), count: 220, speed: 10.0, maxParticles: 460 }),
    L.smoke('eclipse_after', { durationTicks: 60, emissionRate: 20, lifetime: 100, speed: 0.3, size: 3.0, c: A(C.smoke, 1), shape: L.shapeCircle(8.0, 360), maxParticles: 160, looping: false }),
  ],

  // ------------------------------------------------------------------
  // 09 凝视
  // ------------------------------------------------------------------
  gaze_lock: () => [
    // 极轻微：只留一点暗红余烬在 Boss 周围
    L.embers('lock_ember', { durationTicks: 150, emissionRate: 2, lifetime: 60, speed: 0.02, size: 0.03, c: A(C.danger, 1), shape: L.shapeSphere(0.5, 1), maxParticles: 40, looping: true }),
  ],

  gaze_eye: () => [
    // 眼睛逐渐变亮（挂在实体眼位，交给 EntityEffectExecutor 使用）
    L.coreGlow('eye_glow', { durationTicks: 140, bursts: [{ time: 0, count: 4 }, { time: 40, count: 6 }, { time: 90, count: 10 }], lifetime: 40, speed: 0.01, size: 0.09, color: A(C.coreHot, 1), maxParticles: 60 }),
    L.embers('eye_ember', { durationTicks: 140, emissionRate: 3, lifetime: 30, speed: 0.03, size: 0.02, c: A(C.danger, 1), shape: L.shapeDot(), maxParticles: 40, looping: true }),
  ],

  gaze_blink: () => [
    // 瞬移前的一瞬间：极短的黑闪核心
    L.coreGlow('blink_core', { durationTicks: 16, bursts: [{ time: 0, count: 14 }], lifetime: 8, speed: 0.2, size: 0.5, color: A([0.0, 0.0, 0.0], 1), maxParticles: 60 }),
    L.smoke('blink_smoke', { durationTicks: 20, emissionRate: 12, lifetime: 40, speed: 0.3, size: 1.2, c: A(C.ink, 1), shape: L.shapeSphere(0.8, 1), maxParticles: 80, looping: false }),
  ],

  // ------------------------------------------------------------------
  // 10 感染神经网络
  // ------------------------------------------------------------------
  network_strands: () => [
    // 神经线缓慢出现，黑色几乎不发光
    // 终极技能要有存在感：原来的 0.06～0.07 在正常视距下几乎看不见，
    // 现在加粗到能读出「一条条神经」的轮廓，并且把地面的那一层也加密。
    L.tendrils('strand_fan', { durationTicks: 200, emissionRate: 34, lifetime: 120, speed: 0.35, size: 0.13, c: A(C.ink, 1), shape: L.shapeCone(65, 5.0, 360), maxParticles: 700 }),
    L.tendrils('strand_ground', { durationTicks: 200, emissionRate: 28, lifetime: 110, speed: 0.3, size: 0.11, c: A(C.ink, 1), shape: L.shapeCircle(8.0, 360), maxParticles: 600 }),
    // 网络向内吸引：这是“所有粒子缓慢向中心汇聚”的力场实现
    L.pullField('strand_pull', { startRange: 0, endRange: 8, strength: 0.5, drag: 0.05, rotation: 0.1 }),
  ],

  network_pulse: () => [
    // 红色能量沿神经线流动，像脉搏
    L.particle('pulse_flow', {
      duration: 120, looping: true, maxParticles: 520,
      emissionRate: 40,
      startLifetime: P.constant(40, 'i'),
      startSpeed: P.constant(0.4),
      startSize: [P.constant(0.11, 'd'), P.constant(0.11, 'd'), P.constant(0.11, 'd')],
      startColor: P.color(P.rgb(...A(C.danger, 1))),
      shape: L.shapeCone(65, 5.0, 360),
      colorOverLifetime: L.fadeInOut(C.danger, 1.0, 0.0),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
    L.particle('pulse_flow_ground', {
      duration: 120, looping: true, maxParticles: 380,
      emissionRate: 26,
      startLifetime: P.constant(36, 'i'),
      startSpeed: P.constant(0.3),
      startSize: [P.constant(0.06, 'd'), P.constant(0.06, 'd'), P.constant(0.06, 'd')],
      startColor: P.color(P.rgb(...A(C.core, 1))),
      shape: L.shapeCircle(6.0, 360),
      colorOverLifetime: L.fadeInOut(C.core, 1.0, 0.0),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
  ],

  network_contract: () => [
    // 所有神经线同时向中心收缩
    L.particle('contract_inflow', {
      duration: 54, looping: false, maxParticles: 700,
      emissionRate: 60,
      startLifetime: P.constant(30, 'i'),
      startSpeed: P.constant(0),
      startSize: [P.constant(0.08, 'd'), P.constant(0.08, 'd'), P.constant(0.08, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 1))),
      shape: L.shapeSphere(6.0, 1),
      velocityOverLifetime: P.toggle(true, { space: L.Str('World'), radial: P.constant(-6.0), orbital: P.fn3(0, 1.0, 0) }),
      colorOverLifetime: L.fadeInOut(C.core, 0.95, 0.1),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
    L.pulseRing('contract_ring', { durationTicks: 54, radius: 5.0, count: 130, lifetime: 22, c: A(C.danger, 1), speed: -3.0, size: 0.12, looping: true, interval: 12, maxParticles: 400 }),
    // 全体神经线同时向中心收缩：用力场做“吸”，比只给粒子一个初速度更明显
    L.pullField('contract_pull', { startRange: 0, endRange: 7, strength: 2.5, drag: 0.02, rotation: 0.3 }),
  ],

  network_core: () => [
    // 核心变成高亮白红
    L.coreGlow('net_core_white', { durationTicks: 46, bursts: [{ time: 0, count: 30 }, { time: 20, count: 40 }], lifetime: 16, speed: 0.3, size: 0.9, color: C.white, maxParticles: 140 }),
    L.coreGlow('net_core_red', { durationTicks: 46, bursts: [{ time: 0, count: 40 }, { time: 20, count: 50 }], lifetime: 22, speed: 0.6, size: 0.5, color: C.coreHot, maxParticles: 200 }),
  ],

  network_detonation: () => [
    // 全场爆发
    L.shockRing('net_wave_a', { durationTicks: 44, radius: 16.0, lifetime: 34, c: A(C.ink, 1), count: 280, speed: 11.0, maxParticles: 560 }),
    L.shockRing('net_wave_b', { durationTicks: 44, radius: 12.0, lifetime: 30, c: A(C.core, 1), count: 240, speed: 8.0, maxParticles: 480 }),
    L.coreGlow('net_flash', { durationTicks: 20, bursts: [{ time: 0, count: 60 }], lifetime: 10, speed: 1.2, size: 0.6, color: C.white, maxParticles: 160 }),
    L.smoke('net_after', { durationTicks: 50, emissionRate: 14, lifetime: 110, speed: 0.4, size: 4.0, c: A(C.smoke, 1), shape: L.shapeCircle(10.0, 360), maxParticles: 200, looping: false }),
  ],

  network_shards: () => [
    // 神经线断裂的碎片
    L.shards('net_shards', { durationTicks: 40, bursts: [{ time: 0, count: 90 }], lifetime: 34, speed: 7.0, size: 0.07, c: A(C.ink, 1), shape: L.shapeSphere(4.0, 1), maxParticles: 320 }),
    L.droplets('net_shard_drops', { durationTicks: 40, bursts: [{ time: 0, count: 70 }], lifetime: 44, speed: 5.0, size: 0.08, c: A(C.ink, 1), shape: L.shapeSphere(4.0, 1), maxParticles: 300 }),
  ],

  // ------------------------------------------------------------------
  // 11 血雨天气：常驻环境层（不是技能，由 weather/SpdBloodRain 驱动）
  //    预兆 → 正雨 → 地面血雾 / 溅射，四份资源叠出"在血里淋着"的观感。
  // ------------------------------------------------------------------
  blood_rain_omen: () => [
    // 天色先压下来：头顶一层几乎不动的暗红纱幕
    L.particle('omen_veil', {
      duration: 80, looping: true, maxParticles: 20,
      emissionRate: 3,
      startLifetime: P.constant(70, 'i'),
      startSpeed: P.constant(0.5),
      startSize: [P.constant(11.0, 'd'), P.constant(11.0, 'd'), P.constant(11.0, 'd')],
      startColor: P.color(P.rgb(...A(C.inkRed, 0.55))),
      simulationSpace: 'World',
      shape: rainBox(40, 2, 40, 18),
      colorOverLifetime: L.fadeInOut(C.ink, 0.4, 0.0),
      renderer: P.rendererSettings({
        slots: [L.liquidSlot()], layer: 'Translucent',
        extra: { renderMode: 'Horizontal', cull: false },
      }),
    }),
    // 第一滴血：稀疏、但每一滴都看得清
    rainDrop('omen_first_drops', {
      duration: 80, maxParticles: 200,
      emissionRate: 30,
      startLifetime: P.constant(30, 'i'),
      startSize: [P.constant(0.09, 'd'), P.constant(0.09, 'd'), P.constant(0.09, 'd')],
      shape: rainBox(26, 20, 26, 8),
    }),
  ],

  blood_rain_drops: () => [
    // 正雨：18×26×18 的柱体跟着玩家，粒子在世界空间下落
    rainDrop('rain_drops_a', {
      duration: 200, maxParticles: 620,
      emissionRate: 190,
      startLifetime: P.constant(30, 'i'),
      shape: rainBox(26, 20, 26, 8),
    }),
    // 远景层：更小更淡、落得更慢，制造"雨幕有厚度"的纵深
    rainDrop('rain_drops_far', {
      duration: 200, maxParticles: 420,
      emissionRate: 90,
      startLifetime: P.constant(46, 'i'),
      startSize: [P.constant(0.04, 'd'), P.constant(0.04, 'd'), P.constant(0.04, 'd')],
      startColor: P.color(P.rgb(...A(C.ink, 0.6))),
      colorOverLifetime: L.fadeInOut(C.ink, 0.5, 0.0),
      shape: rainBox(46, 24, 46, 10),
    }),
  ],

  blood_rain_mist: () => [
    // 贴地血雾：低、宽、慢，负责"空气里全是血"的底子
    L.particle('rain_mist_low', {
      duration: 200, looping: true, maxParticles: 150,
      emissionRate: 16,
      startLifetime: P.constant(70, 'i'),
      startSpeed: P.constant(0.25),
      startSize: [P.constant(3.2, 'd'), P.constant(3.2, 'd'), P.constant(3.2, 'd')],
      startColor: P.color(P.rgb(...A(C.inkRed, 0.4))),
      simulationSpace: 'World',
      shape: rainBox(24, 2.5, 24, 0.8),
      colorOverLifetime: L.fadeInOut(C.inkRed, 0.3, 0.0),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent', extra: { cull: false } }),
    }),
  ],

  blood_rain_splash: () => [
    // 落地溅射：贴地一层小液滴，随机向上炸开后又被重力拽回
    L.particle('splash_drops', {
      duration: 200, looping: true, maxParticles: 260,
      emissionRate: 110,
      startLifetime: P.constant(11, 'i'),
      startSpeed: P.constant(2.0),
      startSize: [P.constant(0.05, 'd'), P.constant(0.05, 'd'), P.constant(0.05, 'd')],
      startColor: P.color(P.rgb(...A(C.core, 0.9))),
      simulationSpace: 'World',
      shape: rainBox(20, 0.3, 20, 0.15),
      physics: P.toggle(true, { gravity: P.constant(-9.8), friction: P.constant(0.0) }),
      colorOverLifetime: L.fadeInOut(C.core, 0.9, 0.0),
      renderer: P.rendererSettings({ slots: [L.liquidSlot()], layer: 'Translucent' }),
    }),
    // 溅起的白高光：极少量，让"打在血里"有亮点
    L.particle('splash_sparkle', {
      duration: 200, looping: true, maxParticles: 90,
      emissionRate: 26,
      startLifetime: P.constant(8, 'i'),
      startSpeed: P.constant(1.4),
      startSize: [P.constant(0.03, 'd'), P.constant(0.03, 'd'), P.constant(0.03, 'd')],
      startColor: P.color(P.rgb(...A(C.white, 0.5))),
      simulationSpace: 'World',
      shape: rainBox(16, 0.3, 16, 0.15),
      physics: P.toggle(true, { gravity: P.constant(-9.8), friction: P.constant(0.0) }),
      colorOverLifetime: L.fadeInOut(C.white, 0.5, 0.0),
      renderer: P.rendererSettings({ slots: [L.glowSlot()], layer: 'Translucent' }),
    }),
  ],
};


// ---------------------------------------------------------------------------

let written = 0;
for (const [name, build] of Object.entries(EFFECTS)) {
  const objects = build();
  const file = path.join(outDir, name + '.fx');
  fs.writeFileSync(file, P.writeFx(P.fx(objects)));
  written++;
  console.log('  ' + name + '.fx  (' + objects.length + ' objects)');
}
console.log('已生成 ' + written + ' 个 .fx 到 ' + outDir);
