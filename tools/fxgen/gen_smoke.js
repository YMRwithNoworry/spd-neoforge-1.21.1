'use strict';
// 冒烟测试：生成一份结构最简的 .fx，用来确认离线手写的 NBT 能被 Photon2 真正解析。

const fs = require('node:fs');
const path = require('node:path');
const P = require('./photonfx');

const outDir = process.argv[2] || 'src/main/resources/assets/spd/fx';
fs.mkdirSync(outDir, { recursive: true });

const fx = P.fx([
  P.particle('free_motes', {
    duration: 100,
    looping: true,
    maxParticles: 64,
    emissionRate: 4,
    startLifetime: P.constant(40, 'i'),
    startSpeed: P.constant(0.02),
    startSize: [P.constant(0.05, 'd'), P.constant(0.05, 'd'), P.constant(0.05, 'd')],
    startColor: P.color(P.rgb(0.35, 0.04, 0.06, 0.85)),
    renderer: P.rendererSettings({
      slots: [P.materialSlot({ material: P.textureMaterial({ hdrColor: [0.5, 0.1, 0.1, 1] }) })],
    }),
  }),
]);

const file = path.join(outDir, 'smoke_free_motes.fx');
fs.writeFileSync(file, P.writeFx(fx));
console.log('wrote', file, fs.statSync(file).size, 'bytes');
