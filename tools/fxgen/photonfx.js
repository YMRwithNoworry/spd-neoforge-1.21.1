'use strict';
// Photon2 .fx 资源的最小构造库：只依赖 tools/fxgen/nbt.js。
// 字段名/取值全部来自 build/fxschema.txt（由 FxSchemaProbe 在真实游戏里 dump 出来的 Photon2 2.2.6 结构）。

const { B, S, I, L, F, D, Str, C, IntArr, Lst, writeFx } = require('./nbt');

const CIRCLE = 'photon:textures/particle/circle.png';
const DEFAULT_UID = 1;

/** 空变换（编辑器用它做父子关系；运行时不需要，但保持结构完整更安全）。 */
function transform(pos = [0, 0, 0], rot = [0, 0, 0, 1], scale = [1, 1, 1]) {
  return C({
    _childrenId: Lst(8, []),
    _parentId: Str('_NULL_'),
    localPosition: Lst(5, pos.map(F)),
    localRotation: Lst(5, rot.map(F)),
    localScale: Lst(5, scale.map(F)),
  });
}

/** 常量数值函数：{data:{number}, type:"constant"}。 */
function constant(value, kind = 'f') {
  const number = kind === 'i' ? I(Math.round(value)) : kind === 'd' ? D(value) : F(value);
  return C({ data: C({ number }), type: Str('constant') });
}

/** 随机常量：字段名为 a / b（见 RandomConstant）。 */
function random(a, b, kind = 'f') {
  const mk = (v) => (kind === 'i' ? I(Math.round(v)) : kind === 'd' ? D(v) : F(v));
  return C({ data: C({ a: mk(a), b: mk(b) }), type: Str('random') });
}

/** 颜色（ARGB int）。 */
function color(argb) {
  return C({ data: C({ number: I(argb | 0) }), type: Str('color') });
}

const rgb = (r, g, b, a = 1) => {
  const to = (x) => Math.round(Math.max(0, Math.min(1, x)) * 255);
  return (((to(a) & 0xff) << 24) | ((to(r) & 0xff) << 16) | ((to(g) & 0xff) << 8) | (to(b) & 0xff)) | 0;
};

/** 渐变：stops = [{t, color:[r,g,b,a]}]，t ∈ [0,1]。 */
function gradient(stops) {
  return C({
    // type 必须与 data 平级：Photon2 用 Codec.dispatch(...) 读 type 再决定怎么解 data，
    // 放进 data 里会报 "Input does not contain a key [type]"。
    data: C({
      // LDLib2 的 GradientColor：a = 若干 Vector2f(时间, 透明度)，rgb = 若干 Vector4f(时间, r, g, b)
      gradientColor: C({
        a: Lst(5, stops.flatMap((s) => [F(s.t), F(s.color[3])])),
        rgb: Lst(5, stops.flatMap((s) => [F(s.t), F(s.color[0]), F(s.color[1]), F(s.color[2])])),
      }),
    }),
    type: Str('gradient'),
  });
}

/** 曲线：keys = [{t, v}]，t ∈ [0,1]。 */
function curve(keys) {
  return C({
    data: C({
      curve: C({
        keys: Lst(10, keys.map((k) => C({ time: F(k.t), value: F(k.v) }))),
      }),
      type: Str('curve'),
    }),
  });
}

/** 贴图材质。 */
/**
 * 贴图材质。
 *
 * <p>{@code hdr.color} 的默认值必须是**黑**：Photon2 会把它叠加到每一个粒子上（它自己的默认
 * 就是 {@code [0,0,0,1]} = 不加）。早期版本默认白色，等于给每个粒子额外加一份白光加一份高饱和
 * 主题色，结果整个屏幕被染成亮红 —— 正是「廉价红黑粒子乱炸」。颜色一律由 {@code startColor}
 * 与 {@code colorOverLifetime} 负责。</p>
 */
function textureMaterial({ texture = CIRCLE, hdrColor = [0, 0, 0, 1], hdrMode = 'MULTIPLICATIVE', pixelArt = false, discardThreshold = 0.01 } = {}) {
  return C({
    data: C({
      discardThreshold: F(discardThreshold),
      hdr: C({ color: Lst(5, hdrColor.map(F)), hdrMode: Str(hdrMode) }),
      pixelArt: C({ _enable: B(pixelArt) }),
      texture: Str(texture),
    }),
    type: Str('texture'),
  });
}

/** 材质槽（含混合模式）。 */
function materialSlot({
  uid = DEFAULT_UID,
  material = textureMaterial(),
  srcColorFactor = 'SRC_ALPHA',
  dstColorFactor = 'ONE_MINUS_SRC_ALPHA',
  srcAlphaFactor = 'ONE',
  dstAlphaFactor = 'ZERO',
  blendFunc = 'ADD',
  cull = true,
  depthMask = false,
  depthTest = true,
} = {}) {
  return C({
    blendMode: C({
      blendFunc: Str(blendFunc),
      dstAlphaFactor: Str(dstAlphaFactor),
      dstColorFactor: Str(dstColorFactor),
      enableBlend: B(true),
      srcAlphaFactor: Str(srcAlphaFactor),
      srcColorFactor: Str(srcColorFactor),
    }),
    cull: B(cull),
    depthMask: B(depthMask),
    depthTest: B(depthTest),
    material,
  });
}

/**
 * Photon2 的 {@code ParticleRendererSetting.Mode} 枚举合法取值。
 *
 * <p>写错一个枚举名不会报错，只会让 Photon2 反序列化时把字段留成 null，
 * 然后在渲染阶段抛 {@code NullPointerException: ... because "renderMode" is null} 直接崩客户端。
 * 踩过的坑：{@code HorizontalBillboard} 并不存在（正确名字是 {@code Horizontal}）。
 * 所以这里做一次硬校验，让错误在生成阶段就暴露。</p>
 */
const RENDER_MODES = new Set([
  'None', 'Billboard', 'Horizontal', 'Vertical', 'VerticalBillboard', 'StretchedBillboard', 'Model',
]);

/**
 * 渲染器设置（粒子/拖尾/光束共用）。
 *
 * <p><b>注意</b>：{@code cull} 与 {@code customMask} 在 Photon2 里是 {@code ToggleGroup}
 * （IToggleConfigurable），序列化后必须是 {@code {_enable:0b}} <b>复合标签</b>；
 * 如果这里被 {@code extra} 里的同名布尔覆盖成裸 BYTE，Photon2 反序列化时会
 * {@code ClassCastException: ByteTag cannot be cast to CompoundTag}，整份 .fx 静默失效。
 * 这个坑真实踩过一次，所以这里显式做一次归一化。</p>
 */
function rendererSettings({ slots = [materialSlot()], layer = 'Translucent', extra = {} } = {}) {
  const merged = { ...extra };
  const mode = merged.renderMode ?? 'Billboard';
  if (!RENDER_MODES.has(mode)) {
    throw new Error('未知的 Photon2 渲染模式 "' + mode + '"，合法值：' + [...RENDER_MODES].join(', '));
  }
  merged.renderMode = Str(mode);
  // 允许调用方用 extra.cull / extra.customMask 传布尔，但必须转成复合并保留其它子字段
  for (const key of ['cull', 'customMask']) {
    const v = merged[key];
    if (typeof v === 'boolean') {
      merged[key] = C({ _enable: B(v) });
    } else if (v === undefined) {
      merged[key] = C({ _enable: B(false) });
    }
  }
  return C({
    compositeMode: Str('INHERIT'),
    layer: Str(layer),
    materials: C({ payload: Lst(10, slots), uid: I(0) }),
    orderInLayer: I(0),
    useGPUInstance: B(false),
    vertexSortingMode: Str('NONE'),
    // renderMode 必须**显式**写出：Photon2 的 ParticleRendererSetting.renderMode 是普通枚举字段，
    // NBT 里没有它就会保持 null，渲染时直接 NullPointerException
    // （TileParticleRenderer.computeBillboardQuaternion 读 Mode.quaternion）。
    // 这个坑被“burst 发射器粒子数恒为 0、渲染器根本没跑”掩盖过很久，务必不要删掉这一行。
    renderMode: Str('Billboard'),
    // 同理，朝向设置也一并给全，免得将来某条路径读到 null。
    facingMode: Str('DEFAULT'),
    facingDirection: C({
      mode: Str('DERIVE_FROM_VELOCITY'),
      minSpeedThreshold: F(0.01),
      customDirection: Lst(5, [F(0), F(1), F(0)]),
    }),
    ...merged,
  });
}

const toggle = (enable, extra = {}) => C({ _enable: B(enable), ...extra });

/** NumberFunction3：三个方向各一个 NumberFunction（同构列表）。 */
const fn3 = (a, b = a, c = a) => Lst(10, [a, b, c].map((x) => (x && typeof x === 'object' && x.t ? x : constant(x, 'd'))));

const lights = (enable = true, sky = 15, block = 15) =>
  C({
    _enable: B(enable),
    blockLight: constant(block, 'i'),
    skyLight: constant(sky, 'i'),
  });

/** 把对象包成 Photon2 的 {type, data} 顶层结构。 */
function wrap(type, name, data, version = 2) {
  return C({ data: C({ config: data, name: Str(name), transform: transform(), version: I(version) }), type: Str(type) });
}

/** 粒子发射器。 */
function particle(name, cfg = {}) {
  const {
    duration = 100,
    looping = true,
    prewarm = 0,
    maxParticles = 600,
    parallelUpdate = false,
    emissionRate = 0,
    distanceRate = 0,
    bursts = [],
    emissionMode = 'Exacting',
    startDelay = null,
    startLifetime = null,
    startSpeed = null,
    startSize = null,
    startRotation = null,
    startColor = null,
    simulationSpace = 'Local',
    shape = null,
    renderer = null,
    lightsOn = true,
    lightsSky = 15,
    lightsBlock = 15,
    colorOverLifetime = null,
    sizeOverLifetime = null,
    rotationOverLifetime = null,
    velocityOverLifetime = null,
    forceOverLifetime = null,
    externalForces = null,
    physics = null,
    noise = null,
    trails = null,
    uvAnimation = null,
    subEmitters = null,
    extraConfig = {},
  } = cfg;

  /*
   * Photon2 的 EmissionSetting.Burst 在离线手写的 NBT 里无法正确复现（实测：所有用 bursts 的
   * 发射器粒子数恒为 0，而用 emissionRate 的图层正常）。所以这里把「一次性爆发」翻译成
   * 「在 duration 内以恒定速率发射」：总量 = count，时长 = duration。
   *
   * 实测标定（见 docs/VFX.md「粒子数的实测标定」）：存活粒子数 ≈ 0.5 × emissionRate × 已运行 tick，
   * 上限是 maxParticles。所以要在 duration 内放出 total 个，rate = 2 × total / duration。
   */
  const burstTotal = bursts.reduce((sum, b) => sum + (b.count || 0), 0);
  const effectiveRate = emissionRate > 0
    ? emissionRate
    : (burstTotal > 0 ? (burstTotal * 2) / Math.max(1, duration) : 0);

  const config = {
    duration: I(duration),
    looping: B(looping),
    prewarm: I(prewarm),
    // 爆发被翻译成速率之后，maxParticles 必须容得下总量，否则会被截断
    maxParticles: I(Math.max(maxParticles, burstTotal)),
    parallelUpdate: B(parallelUpdate),
    startDelay: startDelay ?? constant(0, 'i'),
    startLifetime: startLifetime ?? constant(20, 'i'),
    startSpeed: startSpeed ?? constant(1),
    startSize: startSize ? (Array.isArray(startSize) ? fn3(...startSize) : startSize) : fn3(0.1),
    startRotation: startRotation ? (Array.isArray(startRotation) ? fn3(...startRotation) : startRotation) : fn3(0),
    startColor: startColor ?? color(-1),
    simulationSpace: Str(simulationSpace),
    emission: C({
      bursts: C({ payload: Lst(10, []), uid: I(0) }),
      distanceRate: distanceRate ? constant(distanceRate) : constant(0),
      emissionMode: Str(emissionMode),
      emissionRate: constant(effectiveRate),
    }),
    shape: shape ?? C({
      position: Lst(10, [constant(0), constant(0), constant(0)]),
      rotation: Lst(10, [constant(0), constant(0), constant(0)]),
      scale: Lst(10, [constant(1), constant(1), constant(1)]),
      shape: C({ data: C({ angle: F(25), arc: F(360), radius: F(0.5), radiusThickness: F(1), shapeArc: C({ arcMode: Str('Random'), arcSpeed: constant(1), arcSpread: F(0) }) }), type: Str('cone') }),
    }),
    renderer: renderer ?? rendererSettings(),
    lights: lights(lightsOn, lightsSky, lightsBlock),
    physics: physics ?? toggle(false),
    noise: noise ?? toggle(false),
    uvAnimation: uvAnimation ?? toggle(false),
    colorOverLifetime: colorOverLifetime ?? toggle(false),
    colorBySpeed: toggle(false),
    sizeOverLifetime: sizeOverLifetime ?? toggle(false),
    sizeBySpeed: toggle(false),
    rotationOverLifetime: rotationOverLifetime ?? toggle(false),
    rotationBySpeed: toggle(false),
    velocityOverLifetime: velocityOverLifetime ?? toggle(false),
    forceOverLifetime: forceOverLifetime ?? toggle(false),
    externalForces: externalForces ?? toggle(false),
    inheritVelocity: toggle(false),
    lifetimeByEmitterSpeed: toggle(false),
    trails: trails ?? toggle(false),
    subEmitters: subEmitters ?? toggle(false),
    additionalGPUDataSetting: toggle(false),
    customSpace: Str(''),
    ...extraConfig,
  };
  return wrap('particle_emitter', name, config);
}

/** 一次爆发发射（EmissionSetting.Burst）。 */
function emissionBurst({ time = 0, count = 10, cycles = 1, interval = 1, probability = 1 } = {}) {
  return C({
    time: F(time),
    count: C({ data: C({ a: I(count), b: I(count) }), type: Str('random') }),
    cycles: I(cycles),
    interval: F(interval),
    probability: F(probability),
  });
}

/** 拖尾发射器（沿节点路径生成带状拖尾）。 */
function trail(name, cfg = {}) {
  const {
    duration = 100,
    looping = true,
    time = 20,
    minVertexDistance = 0.1,
    widthOverTrail = null,
    colorOverTrail = null,
    uvMode = 'Stretch',
    space = 'Local',
    smoothInterpolation = true,
    renderer = null,
  } = cfg;
  return wrap('trail_emitter', name, {
    duration: I(duration),
    looping: B(looping),
    startDelay: I(0),
    time: I(time),
    minVertexDistance: F(minVertexDistance),
    widthOverTrail: widthOverTrail ?? constant(0.2),
    colorOverTrail: colorOverTrail ?? gradient([{ t: 0, color: [1, 1, 1, 1] }, { t: 1, color: [1, 1, 1, 1] }]),
    uvMode: Str(uvMode),
    // 拖尾在 Local 空间构建：根节点由技能编排每 tick 移动，用 Local 才不会和世界坐标重复变换
    space: Str(space),
    sorting: Str('OlderOnTop'),
    smoothInterpolation: B(smoothInterpolation),
    lights: lights(true),
    uvAnimation: toggle(false),
    renderer: renderer ?? rendererSettings(),
  });
}

/** AraTrail（物理拖尾）。 */
function araTrail(name, cfg = {}) {
  const {
    duration = 100,
    looping = true,
    time = 1,
    thickness = 0.2,
    thicknessOverLength = null,
    thicknessOverTime = null,
    colorOverTime = null,
    colorOverLength = null,
    initialColor = null,
    minDistance = 0.025,
    smoothingDistance = 0.05,
    smoothness = 1,
    alignment = 'View',
    textureMode = 'Stretch',
    highQualityCorners = false,
    cornerRoundness = 5,
    renderer = null,
    gravity = null,
    damping = null,
  } = cfg;
  return wrap('ara_trail_emitter', name, {
    duration: I(duration),
    looping: B(looping),
    emit: B(true),
    time: F(time),
    thickness: F(thickness),
    thicknessOverLength: thicknessOverLength ?? constant(1),
    thicknessOverTime: thicknessOverTime ?? constant(1),
    thicknessOverSegmentTime: constant(1),
    colorOverTime: colorOverTime ?? color(-1),
    colorOverLength: colorOverLength ?? color(-1),
    colorOverSegmentTime: color(-1),
    initialColor: initialColor ?? color(-1),
    initialThickness: F(1),
    initialVelocity: Lst(5, [F(0), F(0), F(0)]),
    minDistance: F(minDistance),
    smoothingDistance: F(smoothingDistance),
    smoothness: I(smoothness),
    highQualityCorners: B(highQualityCorners),
    cornerRoundness: I(cornerRoundness),
    alignment: Str(alignment),
    textureMode: Str(textureMode),
    space: Str('World'),
    sorting: Str('OlderOnTop'),
    section: toggle(false),
    tileAnchor: F(1),
    uvFactor: F(1),
    uvWidthFactor: F(1),
    timeInterval: F(0.05),
    customSpace: Str(''),
    // AraPhysicsSetting 的字段类型很不一样，写错就是 "Not a list" 直接整份 .fx 失效：
    //   gravity 是 Vector3f（= 3 个 FLOAT 的列表），damping / inertia / warmup / velocitySmoothing 是裸 float
    physicsSetting: gravity == null && damping == null
      ? toggle(false)
      : toggle(true, {
          gravity: Lst(5, [F(0), F(gravity ?? 0), F(0)]),
          damping: F(damping ?? 0),
        }),
    additionalGPUDataSetting: toggle(false),
    renderer: renderer ?? rendererSettings(),
  });
}

/**
 * 光束发射器：沿本地 −Z 轴从原点打到 {@code end}。
 *
 * <p>{@code end} 是必填项（Photon2 的默认值是 {@code (0,0,-3)}）；不写的话整条光束没有长度。</p>
 */
function beam(name, cfg = {}) {
  const {
    duration = 100,
    looping = true,
    width = 0.2,
    emitRate = 1,
    color: beamColor = null,
    end = [0, 0, -8],
    raycast = 'NONE',
    renderer = null,
    extra = {},
  } = cfg;
  return wrap('beam_emitter', name, {
    duration: I(duration),
    looping: B(looping),
    startDelay: I(0),
    width: constant(width),
    emitRate: constant(emitRate),
    color: beamColor ?? color(-1),
    end: Lst(5, [F(end[0]), F(end[1]), F(end[2])]),
    raycast: Str(raycast),
    raycastBlockMode: Str('VISUAL'),
    raycastFluidMode: Str('NONE'),
    lights: lights(true),
    uvAnimation: toggle(false),
    renderer: renderer ?? rendererSettings(),
    ...extra,
  });
}

/** 力场对象（在范围内给粒子施力）。 */
function forceField(name, cfg = {}) {
  const {
    shape = 'Sphere',
    startRange = 0,
    endRange = 1,
    direction = [0, 0, 0],
    gravity = 0,
    gravityFocus = 0,
    drag = 0,
    rotationSpeed = 0,
    rotationAttraction = 0.5,
  } = cfg;
  return wrap('force_field', name, {
    shape: Str(shape),
    startRange: F(startRange),
    endRange: F(endRange),
    directionX: constant(direction[0]),
    directionY: constant(direction[1]),
    directionZ: constant(direction[2]),
    gravity: constant(gravity),
    gravityFocus: F(gravityFocus),
    friction: constant(drag),
    rotationSpeed: constant(rotationSpeed),
    rotationAttraction: F(rotationAttraction),
    rotationRandomnessX: F(0),
    rotationRandomnessZ: F(0),
    multiplyDragByParticleSize: B(true),
    multiplyDragByParticleVelocity: B(true),
  });
}

/** 空对象（做父节点/分组用）。 */
function empty(name) {
  return wrap('empty', name, {}, 0);
}

/**
 * 组装成一份 .fx 数据。
 *
 * 注意：Photon2 的 FX.deserializeNBT 读的是根标签里的 **fxData** 子标签
 * （见 FX.java：getCompound("fxData") → FXData.deserializeNBT），不是直接读 fxObjects。
 */
function fx(objects) {
  return C({ fxData: C({ fxObjects: Lst(10, objects) }) });
}

module.exports = {
  CIRCLE, transform, constant, random, color, rgb, gradient, curve, fn3,
  textureMaterial, materialSlot, rendererSettings, toggle, lights,
  particle, emissionBurst, trail, araTrail, beam, forceField, empty, fx, writeFx,
};
