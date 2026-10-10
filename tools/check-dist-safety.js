'use strict';
// 直接扫描 class 常量池，覆盖字段、签名、方法句柄等链接引用。
// 无需逐类启动 javap，也不会因为工具失败而静默跳过检查。
const fs = require('node:fs');
const path = require('node:path');
const classesDir = process.argv[2] || path.join('build', 'classes', 'java', 'main');
const CLIENT_PREFIXES = ['com/example/spd/client/'];
const FORBIDDEN = [
  { needle: 'com/lowdragmc/photon', why: 'Photon2' },
  { needle: 'net/minecraft/client/', why: 'Minecraft 客户端类' },
  { needle: 'com/lowdragmc/ldlib2/client', why: 'LDLib2 客户端类' },
  { needle: 'com/lowdragmc/lowdraglib2/client', why: 'LDLib2 客户端类' },
];
function walk(dir) {
  return fs.readdirSync(dir, { withFileTypes: true }).flatMap(entry => {
    const file = path.join(dir, entry.name);
    return entry.isDirectory() ? walk(file) : file.endsWith('.class') ? [file] : [];
  });
}
function constants(file) {
  const bytes = fs.readFileSync(file);
  if (bytes.readUInt32BE(0) !== 0xCAFEBABE) throw new Error('无效 class: ' + file);
  const count = bytes.readUInt16BE(8);
  const strings = [];
  let offset = 10;
  for (let index = 1; index < count; index++) {
    const tag = bytes.readUInt8(offset++);
    switch (tag) {
      case 1: {
        const length = bytes.readUInt16BE(offset);
        offset += 2;
        strings.push(bytes.toString('utf8', offset, offset + length));
        offset += length;
        break;
      }
      case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18:
        offset += 4; break;
      case 5: case 6: offset += 8; index++; break;
      case 7: case 8: case 16: case 19: case 20: offset += 2; break;
      case 15: offset += 3; break;
      default: throw new Error('未知常量池类型 ' + tag + ': ' + file);
    }
    if (offset > bytes.length) throw new Error('常量池越界: ' + file);
  }
  return strings;
}
const files = walk(classesDir);
if (files.length === 0) throw new Error('没有编译产物，请先构建');
const violations = [];
let scanned = 0;
for (const file of files) {
  const rel = path.relative(classesDir, file).split(path.sep).join('/');
  if (CLIENT_PREFIXES.some(prefix => rel.startsWith(prefix))) continue;
  scanned++;
  const strings = constants(file);
  for (const rule of FORBIDDEN) {
    if (strings.some(value => value.includes(rule.needle))) violations.push(rel + ' -> ' + rule.why);
  }
}
console.log('扫描通用类 ' + scanned + ' 个，共 ' + files.length + ' 个 class');
if (violations.length) {
  console.error(violations.join('\n'));
  process.exit(1);
}
console.log('OK：通用代码没有 Photon2 / 客户端类引用');
