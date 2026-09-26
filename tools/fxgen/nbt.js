'use strict';
// 最小 NBT 写入器（Minecraft 1.20.2+ 的 1.21.1 格式），只需要本模组用到的标签类型。

const TAG = {
  END: 0, BYTE: 1, SHORT: 2, INT: 3, LONG: 4, FLOAT: 5, DOUBLE: 6,
  BYTE_ARRAY: 7, STRING: 8, LIST: 9, COMPOUND: 10, INT_ARRAY: 11, LONG_ARRAY: 12,
};

class Buf {
  constructor() { this.chunks = []; this.len = 0; }
  push(b) { this.chunks.push(b); this.len += b.length; }
  u8(v) { const b = Buffer.alloc(1); b.writeUInt8(v & 0xff); this.push(b); }
  i16(v) { const b = Buffer.alloc(2); b.writeInt16BE(v); this.push(b); }
  i32(v) { const b = Buffer.alloc(4); b.writeInt32BE(v); this.push(b); }
  i64(v) { const b = Buffer.alloc(8); b.writeBigInt64BE(BigInt(v)); this.push(b); }
  f32(v) { const b = Buffer.alloc(4); b.writeFloatBE(v); this.push(b); }
  f64(v) { const b = Buffer.alloc(8); b.writeDoubleBE(v); this.push(b); }
  str(s) { const b = Buffer.from(s, 'utf8'); this.i16(b.length); this.push(b); }
  out() { return Buffer.concat(this.chunks, this.len); }
}

const B = (v) => ({ t: TAG.BYTE, v: v ? 1 : 0 });
const S = (v) => ({ t: TAG.SHORT, v });
const I = (v) => ({ t: TAG.INT, v });
const L = (v) => ({ t: TAG.LONG, v });
const F = (v) => ({ t: TAG.FLOAT, v });
const D = (v) => ({ t: TAG.DOUBLE, v });
const Str = (v) => ({ t: TAG.STRING, v });
const C = (v) => ({ t: TAG.COMPOUND, v });
const IntArr = (v) => ({ t: TAG.INT_ARRAY, v, isArray: true });
// 列表元素类型由声明决定（NBT 列表要求同构）
const Lst = (elemType, v) => ({ t: TAG.LIST, elemType, v });

function infer(v) {
  if (v && typeof v === 'object' && typeof v.t === 'number') return v;
  if (typeof v === 'boolean') return B(v);
  if (typeof v === 'number') return Number.isInteger(v) && Math.abs(v) < 2 ** 31 ? I(v) : F(v);
  if (typeof v === 'string') return Str(v);
  if (Array.isArray(v)) throw new Error('bare arrays need an explicit tag');
  if (v && typeof v === 'object') return C(v);
  throw new Error('cannot infer tag for ' + v);
}

function writeTag(buf, tag) {
  switch (tag.t) {
    case TAG.BYTE: buf.u8(tag.v); break;
    case TAG.SHORT: buf.i16(tag.v); break;
    case TAG.INT: buf.i32(tag.v); break;
    case TAG.LONG: buf.i64(tag.v); break;
    case TAG.FLOAT: buf.f32(tag.v); break;
    case TAG.DOUBLE: buf.f64(tag.v); break;
    case TAG.STRING: buf.str(tag.v); break;
    case TAG.INT_ARRAY:
      buf.i32(tag.v.length);
      for (const x of tag.v) buf.i32(x);
      break;
    case TAG.COMPOUND:
      for (const [k, raw] of Object.entries(tag.v)) {
        // 值可能已经是显式标签（本项目里绝大多数都是），此时不能再包一层 COMPOUND，
        // 否则每个嵌套复合标签都会被多包一层 {t,v}。
        const child = raw && typeof raw === 'object' && typeof raw.t === 'number' ? raw : infer(raw);
        buf.u8(child.t);
        buf.str(k);
        writeTag(buf, child);
      }
      buf.u8(TAG.END);
      break;
    case TAG.LIST:
      buf.u8(tag.elemType);
      buf.i32(tag.v.length);
      for (const raw of tag.v) {
        writeTag(buf, raw && typeof raw === 'object' && typeof raw.t === 'number' ? raw : infer(raw));
      }
      break;
    default:
      throw new Error('unsupported tag type ' + tag.t);
  }
}

/** 把复合标签写成 gzip 压缩的 NBT 字节（.fx 就是这个格式）。 */
function writeCompound(compound) {
  const buf = new Buf();
  buf.u8(TAG.COMPOUND);
  buf.str('');
  writeTag(buf, compound && typeof compound.t === 'number' ? compound : C(compound));
  return buf.out();
}

const zlib = require('node:zlib');
function writeFx(compound) {
  return zlib.gzipSync(writeCompound(compound), { level: 9, mtime: 0 });
}

module.exports = { TAG, B, S, I, L, F, D, Str, C, IntArr, Lst, writeCompound, writeFx };
