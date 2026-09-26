'use strict';
// SPD 感染视觉语言的“图层库”。
//
// 一个 .fx 往往由多个发射器叠出来（核心光、液滴、碎片、触手、地面裂纹…）。
// 这里把每种图层写成函数，技能文件只负责挑图层、给颜色和参数，这样 10 个技能能保持同一套视觉语言。

const P = require('./photonfx');
const { B, I, F, C, Str } = require('./nbt');
const { constant, color, gradient, rgb, textureMaterial, materialSlot, rendererSettings, toggle, particle } = P;

/** SPD 调色板：黑色液态金属 / 暗红感染核心 / 少量白色高亮。 */
const PALETTE = {
  ink: [0.03, 0.02, 0.03],           // 黑液（近黑，但在白天也能看出体积）
  inkRed: [0.24, 0.02, 0.04],        // 黑中带淡红：感染物在暗背景下的“可见底线”
  core: [0.68, 0.06, 0.08],          // 暗红核心
  coreHot: [1.0, 0.24, 0.18],        // 高亮核心
  danger: [0.88, 0.07, 0.09],        // 危险脉冲
  white: [1.0, 0.97, 0.95],          // 少量白高亮
  rust: [0.44, 0.06, 0.06],          // 干涸锈红（地面裂纹用它才看得见）
  smoke: [0.05, 0.045, 0.05],        // 烟
};

const A = (c, a) => [c[0], c[1], c[2], a];

/** 形状：点。 */
const shapeDot = () => C({
  position: P.fn3(0),
  rotation: P.fn3(0),
  scale: P.fn3(1),
  shape: C({ data: C({}), type: Str('dot') }),
});

/** 形状：球（半径、厚度）。 */
const shapeSphere = (radius = 0.4, thickness = 1) => C({
  position: P.fn3(0),
  rotation: P.fn3(0),
  scale: P.fn3(1),
  shape: C({ data: C({ radius: F(radius), radiusThickness: F(thickness) }), type: Str('sphere') }),
});

/** 形状：圆锥（角度、半径）。 */
const shapeCone = (angle = 25, radius = 0.2, arc = 360) => C({
  position: P.fn3(0),
  rotation: P.fn3(0),
  scale: P.fn3(1),
  shape: C({
    data: C({
      angle: F(angle),
      arc: F(arc),
      radius: F(radius),
      radiusThickness: F(1),
      shapeArc: C({ arcMode: Str('Random'), arcSpeed: constant(1), arcSpread: F(0) }),
    }),
    type: Str('cone'),
  }),
});

/** 形状：圆盘（地面用，扁平）。 */
const shapeCircle = (radius = 1, arc = 360) => C({
  position: P.fn3(0),
  rotation: P.fn3(0),
  scale: P.fn3(1),
  shape: C({
    data: C({
      arc: F(arc),
      radius: F(radius),
      radiusThickness: F(1),
      shapeArc: C({ arcMode: Str('Random'), arcSpeed: constant(1), arcSpread: F(0) }),
    }),
    type: Str('circle'),
  }),
});

/** 形状：圆柱（液柱 / 柱状喷发）。 */
const shapeCylinder = (radius = 0.3, thickness = 1) => C({
  position: P.fn3(0),
  rotation: P.fn3(0),
  scale: P.fn3(1),
  shape: C({
    data: C({
      arc: F(360),
      radius: F(radius),
      radiusThickness: F(thickness),
      shapeArc: C({ arcMode: Str('Random'), arcSpeed: constant(1), arcSpread: F(0) }),
    }),
    type: Str('cylinder'),
  }),
});

/**
 * 形状：盒（体积内的随机点）。
 *
 * <p>注意：Photon2 的 {@code Box} 形状本身只有 {@code emitFrom} 一个参数，
 * 尺寸是靠 {@code ShapeSetting.scale} 控制的 —— 所以这里把 x/y/z 写进 scale，
 * 而不是写 {@code x}/{@code y}/{@code z}（那些键会被忽略，形状会变成默认大小）。</p>
 */
const shapeBox = (x = 0.5, y = 0.5, z = 0.5, emitFrom = 'Volume') => C({
  position: P.fn3(0),
  rotation: P.fn3(0),
  scale: P.fn3(P.constant(x, 'd'), P.constant(y, 'd'), P.constant(z, 'd')),
  shape: C({ data: C({ emitFrom: Str(emitFrom) }), type: Str('box') }),
});

/**
 * 材质的 hdr 颜色一律留黑（Photon2 自己的默认值 = 不额外加色）。
 *
 * <p>踩过的坑：把图层主题色写进 {@code hdr.color} 会让**每一个**粒子都额外叠一份高饱和红，
 * 整个屏幕变成「廉价红黑粒子乱炸」。颜色只走 {@code startColor} / {@code colorOverLifetime}。</p>
 *
 * <p>下面两个槽都用普通 alpha 混合而不是纯加色：几十个半透明粒子重叠时，加色会直接饱和成
 * 一片亮红/亮白。只有白热核心（{@link additiveSlot}）才用加色。</p>
 */
const glowSlot = () => materialSlot({
  material: textureMaterial({ hdrColor: [0, 0, 0, 1], hdrMode: 'ADDITIVE', discardThreshold: 0.0 }),
  depthMask: false,
  srcColorFactor: 'SRC_ALPHA',
  dstColorFactor: 'ONE_MINUS_SRC_ALPHA',
  blendFunc: 'ADD',
});

/** 真正的加色槽：只给「白热核心 / 冲击闪」这类极短、极少的图层用。 */
const additiveSlot = () => materialSlot({
  material: textureMaterial({ hdrColor: [0, 0, 0, 1], hdrMode: 'ADDITIVE', discardThreshold: 0.0 }),
  depthMask: false,
  srcColorFactor: 'SRC_ALPHA',
  dstColorFactor: 'ONE',
  blendFunc: 'ADD',
});

/** 标准材质槽：液体（半透明、略有遮挡感）。 */
const liquidSlot = () => materialSlot({
  material: textureMaterial({ hdrColor: [0, 0, 0, 1], hdrMode: 'MULTIPLICATIVE', discardThreshold: 0.05 }),
  depthMask: false,
  srcColorFactor: 'SRC_ALPHA',
  dstColorFactor: 'ONE_MINUS_SRC_ALPHA',
  blendFunc: 'ADD',
  cull: false,
});

/**
 * 颜色随生命。
 *
 * <p>Photon2 的 {@code ColorOverLifetimeSetting} 是 {@code IToggleConfigurable}：序列化后只有
 * {@code _enable} 与 {@code color} 两个键，{@code color} 又是完整的
 * {@code {data:{gradientColor:{a:[…],rgb:[…]}}, type:"gradient"}}。
 * 缺掉 {@code type} 会让 Photon2 在反序列化时抛 {@code Input does not contain a key [type]}，
 * 进而整份 .fx 静默失效 —— 这是本项目踩过的坑，改这里务必跑一次 -PvalidateVfx。</p>
 */
const colorOverLifetime = (stops) => toggle(true, { color: gradient(stops) });

/** 渐亮 → 峰值 → 熄灭。 */
const fadeInOut = (rgbColor, peak = 0.9, tail = 0.15) => colorOverLifetime([
  { t: 0.0, color: A(rgbColor, 0.0) },
  { t: 0.15, color: A(rgbColor, peak) },
  { t: 0.6, color: A(rgbColor, peak * 0.8) },
  { t: 1.0, color: A(rgbColor, tail) },
]);

/** 一直亮（持续技能用）。 */
const steady = (rgbColor, alpha = 0.8) => colorOverLifetime([
  { t: 0.0, color: A(rgbColor, alpha * 0.6) },
  { t: 0.3, color: A(rgbColor, alpha) },
  { t: 1.0, color: A(rgbColor, alpha * 0.6) },
]);

// ---------------------------------------------------------------------------
// 图层
// ---------------------------------------------------------------------------

/** 核心光：短促、极亮、加色。 */
function coreGlow(name, cfg = {}) {
  const {
    durationTicks = 30, bursts = [{ time: 0, count: 12 }], lifetime = 14, speed = 0.4,
    // 尺寸刻意压小：核心光常出现在离摄像机很近的地方，超过半格就会糊住整个视野。
    size = 0.3, color: c = PALETTE.coreHot, maxParticles = 120, shape = shapeDot(),
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping: false,
    maxParticles,
    emissionRate: 0,
    bursts,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    simulationSpace: 'Local',
    shape,
    colorOverLifetime: fadeInOut(c, 1.0, 0.0),
    renderer: rendererSettings({ slots: [additiveSlot()], layer: 'Translucent' }),
  });
}

/** 液滴：受重力、较小的黑色液滴。 */
function droplets(name, cfg = {}) {
  const {
    durationTicks = 40, emissionRate = 0, bursts = [{ time: 0, count: 40 }], lifetime = 40,
    speed = 3.0, size = 0.08, c = PALETTE.ink, shape = shapeSphere(0.3, 1), maxParticles = 400,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping: false,
    maxParticles,
    emissionRate,
    bursts,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape,
    // 重力：让液滴落回地面（PhysicsSetting 的字段是 gravity / friction，没有 drag）
    physics: toggle(true, {
      gravity: constant(-9.8),
      friction: constant(0.02),
    }),
    colorOverLifetime: fadeInOut(PALETTE.inkRed, 0.9, 0.0),
    renderer: rendererSettings({ slots: [liquidSlot()], layer: 'Translucent' }),
  });
}

/** 碎片：高速、细长、黑色小片。 */
function shards(name, cfg = {}) {
  const {
    durationTicks = 30, bursts = [{ time: 0, count: 30 }], lifetime = 26, speed = 6.0,
    size = 0.05, c = PALETTE.ink, shape = shapeSphere(0.2, 1), maxParticles = 260,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping: false,
    maxParticles,
    emissionRate: 0,
    bursts,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape,
    renderer: rendererSettings({
      slots: [liquidSlot()],
      layer: 'Translucent',
      extra: { renderMode: 'StretchedBillboard', velocityScale: 0.5, lengthScale: 1.2 },
    }),
    colorOverLifetime: fadeInOut(c, 0.85, 0.0),
  });
}

/** 触手 / 神经：细长、向外伸展。 */
function tendrils(name, cfg = {}) {
  const {
    durationTicks = 60, emissionRate = 12, lifetime = 40, speed = 1.2, size = 0.22,
    c = PALETTE.ink, shape = shapeCone(18, 0.25), maxParticles = 200, looping = true,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping,
    maxParticles,
    emissionRate,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape,
    renderer: rendererSettings({
      slots: [liquidSlot()],
      layer: 'Translucent',
      extra: { renderMode: 'StretchedBillboard', velocityScale: 0.6, lengthScale: 1.4 },
    }),
    colorOverLifetime: steady(c, 0.85),
  });
}

/** 冲击波环：地面上的扩张圆盘 + 边缘环。 */
function shockRing(name, cfg = {}) {
  const {
    durationTicks = 24, radius = 4.5, lifetime = 22, c = PALETTE.core, count = 140,
    speed = 4.5, maxParticles = 300,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping: false,
    maxParticles,
    emissionRate: 0,
    bursts: [{ time: 0, count }],
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(0.30, 'd'), constant(0.30, 'd'), constant(0.30, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape: shapeCircle(radius, 360),
    renderer: rendererSettings({
      slots: [additiveSlot()],
      layer: 'Translucent',
      extra: { renderMode: 'Horizontal' },
    }),
    colorOverLifetime: fadeInOut(c, 0.9, 0.0),
  });
}

/** 地面裂纹：贴着地面铺开的暗红线条（扁平发射器 + 环状扩散）。 */
function groundCracks(name, cfg = {}) {
  const {
    durationTicks = 100, radius = 6, emissionRate = 20, lifetime = 60, c = PALETTE.rust,
    shape = null, maxParticles = 500, looping = true,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping,
    maxParticles,
    emissionRate,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(0.05),
    startSize: [constant(0.35, 'd'), constant(0.02, 'd'), constant(0.35, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape: shape ?? shapeCircle(radius, 360),
    renderer: rendererSettings({
      slots: [liquidSlot()],
      layer: 'Translucent',
      extra: { renderMode: 'Horizontal', cull: true },
    }),
    colorOverLifetime: steady(c, 0.7),
  });
}

/** 烟：缓慢上升的黑雾。 */
function smoke(name, cfg = {}) {
  const {
    durationTicks = 80, emissionRate = 5, lifetime = 100, speed = 0.3, size = 0.9,
    c = PALETTE.smoke, shape = shapeBox(1.5, 0.5, 1.5), maxParticles = 200, looping = false,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping,
    maxParticles,
    emissionRate,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape,
    renderer: rendererSettings({ slots: [liquidSlot()], layer: 'Translucent', extra: { cull: false } }),
    colorOverLifetime: fadeInOut(c, 0.55, 0.0),
  });
}

/** 上升余烬：极小的暗红点，向上飘。 */
function embers(name, cfg = {}) {
  const {
    durationTicks = 60, emissionRate = 14, lifetime = 50, speed = 0.25, size = 0.04,
    c = PALETTE.core, shape = shapeBox(0.8, 0.3, 0.8), maxParticles = 200, looping = true,
  } = cfg;
  return particle(name, {
    duration: durationTicks,
    looping,
    maxParticles,
    emissionRate,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape,
    physics: toggle(true, { gravity: constant(0.4), friction: constant(0.3) }),
    renderer: rendererSettings({ slots: [additiveSlot()], layer: 'Translucent' }),
    colorOverLifetime: fadeInOut(c, 0.9, 0.0),
  });
}

/** 脉冲环：围绕中心的一圈细光（用于领域边缘、日蚀环）。 */
function pulseRing(name, cfg = {}) {
  const {
    durationTicks = 60, radius = 3, count = 90, lifetime = 30, c = PALETTE.danger,
    speed = 0.6, size = 0.12, looping = false, interval = 0, maxParticles = 300,
  } = cfg;
  const bursts = interval > 0
    ? Array.from({ length: Math.max(1, Math.floor(durationTicks / interval)) }, (_, i) => ({ time: i * interval, count }))
    : [{ time: 0, count }];
  return particle(name, {
    duration: durationTicks,
    looping,
    maxParticles,
    emissionRate: 0,
    bursts,
    startLifetime: constant(lifetime, 'i'),
    startSpeed: constant(speed),
    startSize: [constant(size, 'd'), constant(size, 'd'), constant(size, 'd')],
    startColor: color(rgb(...A(c, 1))),
    shape: shapeCircle(radius, 360),
    renderer: rendererSettings({
      slots: [additiveSlot()],
      layer: 'Translucent',
      extra: { renderMode: 'Horizontal' },
    }),
    colorOverLifetime: fadeInOut(c, 0.9, 0.0),
  });
}

// ---------------------------------------------------------------------------
// 拖尾 / 光束 / 力场
//
// 这三种 Photon2 对象是「让特效看起来像有生命的液体与神经」的关键，而不是圆点粒子：
//   Trail     —— 沿特效根节点的运动轨迹生成带状拖尾（黑潮爬行、神经线）
//   AraTrail  —— 带物理的粗拖尾，会下垂、会黏（黑液、触手）
//   Beam      —— 两点之间的光束（连接线、矛的飞行轨迹）
//   ForceField—— 在范围内给附近粒子施力（恨意领域的“向中心吸引”）
// ---------------------------------------------------------------------------

/**
 * 神经线 / 连接线：细、暗、几乎不发光。
 *
 * <p><b>只允许挂在会移动的特效上</b>（技能编排里用 {@code cueFlying} 的那种）。
 * Photon2 的 Trail 是沿根节点的运动轨迹生成带状的：根节点不动时轨迹退化成一个点，
 * 生成的四边形会变成铺满屏幕的巨大半透明矩形 —— 这个现象在真机上实拍确认过。</p>
 */
function nerveRibbon(name, cfg = {}) {
  const {
    durationTicks = 100, looping = true, life = 20, minVertexDistance = 0.12,
    width = 0.09, c = PALETTE.ink, alpha = 0.9, color = null, renderer = null,
    space = 'Local',
  } = cfg;
  return P.trail(name, {
    duration: durationTicks,
    looping,
    time: life,
    minVertexDistance,
    widthOverTrail: constant(width),
    // 拖尾两端都收细，看起来才像一根被拉长的血管而不是一条塑料带
    colorOverTrail: color ?? gradient([
      { t: 0.0, color: A(c, 0.0) },
      { t: 0.12, color: A(c, alpha) },
      { t: 0.75, color: A(c, alpha * 0.8) },
      { t: 1.0, color: A(c, 0.0) },
    ]),
    renderer: renderer ?? rendererSettings({ slots: [glowSlot()], layer: 'Translucent' }),
  });
}

/** 黑液拖尾：粗、会下垂、带物理，是「黏稠液体」的主要视觉承担者。 */
function liquidRibbon(name, cfg = {}) {
  const {
    durationTicks = 60, looping = false, thickness = 0.45, time = 1.0,
    c = PALETTE.ink, alpha = 0.95, minDistance = 0.03,
    gravity = -6.0, damping = 0.6, renderer = null, cornerRoundness = 6,
  } = cfg;
  return P.araTrail(name, {
    duration: durationTicks,
    looping,
    time,
    thickness,
    thicknessOverLength: constant(1),
    thicknessOverTime: constant(1),
    // 生命初期最粗最亮，之后收细并在末端淡出
    colorOverTime: gradient([
      { t: 0.0, color: A(c, alpha) },
      { t: 0.4, color: A(c, alpha * 0.85) },
      { t: 1.0, color: A(c, alpha * 0.25) },
    ]),
    initialColor: rgb(...A(c, alpha)),
    minDistance,
    gravity,
    damping,
    cornerRoundness,
    renderer: renderer ?? rendererSettings({ slots: [liquidSlot()], layer: 'Translucent' }),
  });
}

/** 感染光束：两点之间的能量束（不是激光——用窄而柔的暗红）。 */
function infectionBeam(name, cfg = {}) {
  const {
    durationTicks = 40, looping = true, width = 0.16, emitRate = 1,
    end = [0, 0, -8], c = PALETTE.inkRed, renderer = null,
  } = cfg;
  return P.beam(name, {
    duration: durationTicks,
    looping,
    width,
    emitRate,
    end,
    // 注意：beam 的 color 要的是 Color 复合标签（{data:{number},type:"color"}），
    // 直接写 ARGB 整数会报「Not a map: -16251640」。
    color: color(rgb(...A(c, 1))),
    renderer: renderer ?? rendererSettings({ slots: [glowSlot()], layer: 'Translucent' }),
  });
}

/** 向心引力场：半径内的粒子被缓慢吸向中心（恨意领域、神经网络的汇聚）。 */
function pullField(name, cfg = {}) {
  const {
    startRange = 0, endRange = 8, strength = 0.6, drag = 0.05, rotation = 0.12,
    shape = 'Sphere',
  } = cfg;
  return P.forceField(name, {
    shape,
    startRange,
    endRange,
    direction: [0, 0, 0],
    gravity: -strength,
    gravityFocus: 0.5,
    drag,
    rotationSpeed: rotation,
    rotationAttraction: 0.4,
  });
}

module.exports = {
  PALETTE, A, Str, I, F, C, B,
  shapeDot, shapeSphere, shapeCone, shapeCircle, shapeCylinder, shapeBox,
  glowSlot, liquidSlot, additiveSlot, fadeInOut, steady, colorOverLifetime,
  coreGlow, droplets, shards, tendrils, shockRing, groundCracks, smoke, embers, pulseRing,
  nerveRibbon, liquidRibbon, infectionBeam, pullField,
  particle, constant, color, gradient, rgb, textureMaterial, materialSlot, rendererSettings, toggle,
};
