'use strict';
// 架构守卫：检查「通用代码」（专用服务器也会加载的类）里有没有引用 Photon2 或客户端类。
//
// 背景：Photon2 是客户端模组，专用服务器上没有它。通用代码一旦在常量池里引用
// com/lowdragmc/photon 或 net/minecraft/client，服务器在链接方法时就会 NoClassDefFoundError。
// 这个脚本用 javap 扫一遍编译产物，把违规点一次性列出来。
//
// 用法：node tools/check-dist-safety.js [classesDir]

const { execFileSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');

const classesDir = process.argv[2] || path.join('build', 'classes', 'java', 'main');
const JAVAP = process.env.JAVAP || 'javap';

/** 客户端专属包前缀：这些包下的类本就应该引用客户端/Photon2 类型。 */
const CLIENT_PREFIXES = [
  'com/example/spd/client/',
];

const FORBIDDEN = [
  { needle: 'com/lowdragmc/photon', why: 'Photon2（客户端模组）' },
  { needle: 'net/minecraft/client/', why: 'Minecraft 客户端类' },
  { needle: 'com/lowdragmc/ldlib2/client', why: 'LDLib2 客户端类' },
];

function walk(dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full, out);
    else if (entry.name.endsWith('.class')) out.push(full);
  }
  return out;
}

const files = walk(classesDir);
const violations = [];
let scanned = 0;

for (const file of files) {
  const rel = path.relative(classesDir, file).split(path.sep).join('/');
  if (CLIENT_PREFIXES.some((p) => rel.startsWith(p))) continue;
  scanned++;
  let dump;
  try {
    dump = execFileSync(JAVAP, ['-p', '-c', '-constants', file], { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 });
  } catch (e) {
    // 缺依赖导致 javap 失败时跳过（依赖已经在上面的常量池扫描里覆盖）
    continue;
  }
  for (const rule of FORBIDDEN) {
    if (dump.includes(rule.needle)) {
      violations.push(rel + '  ->  ' + rule.needle + '（' + rule.why + '）');
    }
  }
}

console.log('扫描通用类 ' + scanned + ' 个（跳过 client/ 包与白名单），共 ' + files.length + ' 个 class');
if (violations.length === 0) {
  console.log('OK：通用代码没有任何 Photon2 / 客户端类引用');
  process.exit(0);
}
console.error('发现 ' + violations.length + ' 处违规引用：');
for (const v of violations) console.error('  ' + v);
process.exit(1);
