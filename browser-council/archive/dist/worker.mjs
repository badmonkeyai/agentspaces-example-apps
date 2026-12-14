var __defProp = Object.defineProperty;
var __export = (target, all) => {
  for (var name in all)
    __defProp(target, name, { get: all[name], enumerable: true });
};

// archive/src/index.ts
import { DurableObject as DurableObject2 } from "cloudflare:workers";

// ../../agentspaces-typescript/packages/workers/build/src/cell.js
import { DurableObject } from "cloudflare:workers";

// ../../agentspaces-typescript/build/src/cbor.js
var cbor_exports = {};
__export(cbor_exports, {
  CborDecimal: () => CborDecimal,
  CborDouble: () => CborDouble,
  CborFloat32: () => CborFloat32,
  canonicalMap: () => canonicalMap,
  dumps: () => dumps,
  loads: () => loads,
  readDocument: () => readDocument,
  setEntry: () => setEntry
});

// ../../agentspaces-typescript/build/src/bytes.js
var bytes_exports = {};
__export(bytes_exports, {
  compare: () => compare,
  concat: () => concat,
  copy: () => copy,
  equals: () => equals,
  fromBase64: () => fromBase64,
  fromHex: () => fromHex,
  fromUtf8: () => fromUtf8,
  int32be: () => int32be,
  randomBytes: () => randomBytes,
  randomUuid: () => randomUuid,
  readInt32be: () => readInt32be,
  toBase64: () => toBase64,
  toBase64Url: () => toBase64Url,
  toHex: () => toHex,
  utf8: () => utf8
});
var ENCODER = new TextEncoder();
var DECODER = new TextDecoder("utf-8");
var HEX = "0123456789abcdef";
var B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
function utf8(text) {
  return ENCODER.encode(text);
}
function fromUtf8(bytes, start = 0, end = bytes.length) {
  return DECODER.decode(bytes.subarray(start, end));
}
function toHex(bytes) {
  let out = "";
  for (const b of bytes) {
    out += HEX[b >> 4] + HEX[b & 15];
  }
  return out;
}
function fromHex(hex2) {
  if (hex2.length % 2 !== 0 || !/^[0-9a-fA-F]*$/.test(hex2)) {
    throw new Error("not a hex string");
  }
  const out = new Uint8Array(hex2.length / 2);
  for (let i = 0; i < out.length; i++) {
    out[i] = parseInt(hex2.substr(i * 2, 2), 16);
  }
  return out;
}
function toBase64(bytes) {
  let out = "";
  let i = 0;
  for (; i + 2 < bytes.length; i += 3) {
    const n = bytes[i] << 16 | bytes[i + 1] << 8 | bytes[i + 2];
    out += B64[n >> 18] + B64[n >> 12 & 63] + B64[n >> 6 & 63] + B64[n & 63];
  }
  if (i < bytes.length) {
    const n = bytes[i] << 16 | (i + 1 < bytes.length ? bytes[i + 1] : 0) << 8;
    out += B64[n >> 18] + B64[n >> 12 & 63] + (i + 1 < bytes.length ? B64[n >> 6 & 63] : "=") + "=";
  }
  return out;
}
function fromBase64(text) {
  const clean2 = text.replace(/\s+/g, "").replace(/-/g, "+").replace(/_/g, "/").replace(/=+$/, "");
  if (!/^[A-Za-z0-9+/]*$/.test(clean2) || clean2.length % 4 === 1) {
    throw new Error("not a base64 string");
  }
  const out = new Uint8Array(Math.floor(clean2.length * 3 / 4));
  let bits = 0;
  let value = 0;
  let index = 0;
  for (const ch of clean2) {
    value = value << 6 | B64.indexOf(ch);
    bits += 6;
    if (bits >= 8) {
      bits -= 8;
      out[index++] = value >> bits & 255;
    }
  }
  return out;
}
function toBase64Url(bytes) {
  return toBase64(bytes).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}
function concat(...parts) {
  let length2 = 0;
  for (const p of parts) {
    length2 += p.length;
  }
  const out = new Uint8Array(length2);
  let offset = 0;
  for (const p of parts) {
    out.set(p, offset);
    offset += p.length;
  }
  return out;
}
function equals(a, b) {
  if (a.length !== b.length) {
    return false;
  }
  for (let i = 0; i < a.length; i++) {
    if (a[i] !== b[i]) {
      return false;
    }
  }
  return true;
}
function compare(a, b) {
  const n = Math.min(a.length, b.length);
  for (let i = 0; i < n; i++) {
    if (a[i] !== b[i]) {
      return a[i] < b[i] ? -1 : 1;
    }
  }
  return a.length === b.length ? 0 : a.length < b.length ? -1 : 1;
}
function copy(bytes) {
  return new Uint8Array(bytes);
}
function int32be(value) {
  const out = new Uint8Array(4);
  new DataView(out.buffer).setInt32(0, value, false);
  return out;
}
function readInt32be(bytes, offset = 0) {
  return new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength).getInt32(offset, false);
}
function randomBytes(length2) {
  const out = new Uint8Array(length2);
  for (let offset = 0; offset < length2; offset += 65536) {
    globalThis.crypto.getRandomValues(out.subarray(offset, Math.min(length2, offset + 65536)));
  }
  return out;
}
function randomUuid() {
  if (typeof globalThis.crypto.randomUUID === "function") {
    return globalThis.crypto.randomUUID();
  }
  const b = randomBytes(16);
  b[6] = b[6] & 15 | 64;
  b[8] = b[8] & 63 | 128;
  const h = toHex(b);
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}

// ../../agentspaces-typescript/build/src/cbor.js
var STRICT_UTF8 = new TextDecoder("utf-8", { fatal: true, ignoreBOM: true });
function strictText(data, start, end) {
  try {
    return STRICT_UTF8.decode(data.subarray(start, end));
  } catch {
    throw new RangeError(`CBOR text at offset ${start} is not valid shortest-form UTF-8`);
  }
}
var JACKSON_CHUNK_UNITS = 3996;
var CborDouble = class {
  value;
  constructor(value) {
    this.value = value;
  }
};
var CborFloat32 = class extends CborDouble {
  constructor(value) {
    super(Math.fround(value));
  }
};
var EXPONENT_LIMIT = 2 ** 31 - 1;
var CborDecimal = class extends CborDouble {
  /** The power of ten, within -(2^31-1) to 2^31-1. */
  exponent;
  /** The mantissa, not divisible by ten unless zero: a number when it is a safe integer, else a bigint. */
  mantissa;
  /**
   * @param exponent the power of ten, an integer
   * @param mantissa the integer the power of ten scales
   * @throws RangeError when the normalized exponent leaves -(2^31-1) to 2^31-1
   */
  constructor(exponent, mantissa) {
    if (!Number.isSafeInteger(exponent) || typeof mantissa === "number" && !Number.isSafeInteger(mantissa)) {
      throw new RangeError(`a decimal needs an integer exponent and mantissa: ${exponent}, ${mantissa}`);
    }
    let m = BigInt(mantissa);
    let e = exponent;
    if (m === 0n) {
      e = 0;
    } else {
      while (m % 10n === 0n) {
        m /= 10n;
        e += 1;
      }
    }
    if (e < -EXPONENT_LIMIT || e > EXPONENT_LIMIT) {
      throw new RangeError(`a decimal's exponent must lie within -(2^31-1) to 2^31-1: ${e}`);
    }
    super(Number(`${m}e${e}`));
    this.exponent = e;
    this.mantissa = integer(m);
  }
};
var MAX_BIGNUM_BYTES = 1e3;
function head(major, value) {
  if (value < 24) {
    return Uint8Array.of(major << 5 | value);
  }
  if (value < 256) {
    return Uint8Array.of(major << 5 | 24, value);
  }
  if (value < 65536) {
    const b2 = new Uint8Array(3);
    b2[0] = major << 5 | 25;
    new DataView(b2.buffer).setUint16(1, value, false);
    return b2;
  }
  if (value < 4294967296) {
    const b2 = new Uint8Array(5);
    b2[0] = major << 5 | 26;
    new DataView(b2.buffer).setUint32(1, value, false);
    return b2;
  }
  const b = new Uint8Array(9);
  b[0] = major << 5 | 27;
  new DataView(b.buffer).setBigUint64(1, BigInt(value), false);
  return b;
}
var SAFE_MAX = BigInt(Number.MAX_SAFE_INTEGER);
var LONG_MIN = -(1n << 63n);
var LONG_MAX = (1n << 63n) - 1n;
function headBig(major, value) {
  if (value <= SAFE_MAX) {
    return head(major, Number(value));
  }
  const b = new Uint8Array(9);
  b[0] = major << 5 | 27;
  new DataView(b.buffer).setBigUint64(1, value, false);
  return b;
}
function integer(value) {
  return value >= -SAFE_MAX && value <= SAFE_MAX ? Number(value) : value;
}
var SORTED_MAPS = /* @__PURE__ */ new WeakSet();
var ARRIVAL_ORDER = /* @__PURE__ */ new WeakMap();
function canonicalKeyOrder(keys) {
  return keys.map((key) => ({ key, bytes: utf8(key) })).sort((a, b) => a.bytes.length - b.bytes.length || compare(a.bytes, b.bytes)).map(({ key }) => key);
}
function canonicalMap(value) {
  const out = {};
  for (const key of canonicalKeyOrder(Object.keys(value))) {
    setEntry(out, key, value[key]);
  }
  SORTED_MAPS.add(out);
  return out;
}
function setEntry(map2, key, value) {
  Object.defineProperty(map2, key, { value, enumerable: true, writable: true, configurable: true });
}
function keysOf(map2) {
  const own = Object.keys(map2);
  if (SORTED_MAPS.has(map2)) {
    return canonicalKeyOrder(own);
  }
  const arrived = ARRIVAL_ORDER.get(map2);
  if (arrived === void 0) {
    return own;
  }
  const kept = arrived.filter((key) => Object.prototype.hasOwnProperty.call(map2, key));
  const known = new Set(arrived);
  return kept.concat(own.filter((key) => !known.has(key)));
}
function dumps(value) {
  const parts = [];
  encode(value, parts);
  return concat(...parts);
}
var NULL = Uint8Array.of(246);
var TRUE = Uint8Array.of(245);
var FALSE = Uint8Array.of(244);
var MAP_START = Uint8Array.of(191);
var BREAK = Uint8Array.of(255);
var TEXT_START = Uint8Array.of(127);
var NAN64 = Uint8Array.of(251, 127, 248, 0, 0, 0, 0, 0, 0);
var NAN32 = Uint8Array.of(250, 127, 192, 0, 0);
function float64(value) {
  if (Number.isNaN(value)) {
    return NAN64;
  }
  const b = new Uint8Array(9);
  b[0] = 251;
  new DataView(b.buffer).setFloat64(1, value, false);
  return b;
}
function float32(value) {
  if (Number.isNaN(value)) {
    return NAN32;
  }
  const b = new Uint8Array(5);
  b[0] = 250;
  new DataView(b.buffer).setFloat32(1, value, false);
  return b;
}
function encode(value, out) {
  if (value === null || value === void 0) {
    out.push(NULL);
  } else if (value === true) {
    out.push(TRUE);
  } else if (value === false) {
    out.push(FALSE);
  } else if (value instanceof CborDecimal) {
    encodeDecimal(value, out);
  } else if (value instanceof CborFloat32) {
    out.push(float32(value.value));
  } else if (value instanceof CborDouble) {
    out.push(float64(value.value));
  } else if (typeof value === "bigint") {
    encodeInteger(value, out);
  } else if (typeof value === "number") {
    if (!Number.isSafeInteger(value) || Object.is(value, -0)) {
      out.push(float64(value));
    } else {
      out.push(value >= 0 ? head(0, value) : head(1, -1 - value));
    }
  } else if (value instanceof Uint8Array) {
    out.push(head(2, value.length), value);
  } else if (typeof value === "string") {
    encodeText(value, out);
  } else if (Array.isArray(value)) {
    out.push(head(4, value.length));
    for (const item of value) {
      encode(item, out);
    }
  } else if (value instanceof Map) {
    out.push(MAP_START);
    for (const [key, item] of value) {
      if (typeof key !== "string") {
        throw new RangeError(`a map key is text, not ${typeof key}`);
      }
      encodeText(key, out);
      encode(item, out);
    }
    out.push(BREAK);
  } else {
    out.push(MAP_START);
    const map2 = value;
    for (const key of keysOf(map2)) {
      encodeText(key, out);
      encode(map2[key], out);
    }
    out.push(BREAK);
  }
}
var TAG_BIGNUM = Uint8Array.of(194);
var TAG_NEGATIVE_BIGNUM = Uint8Array.of(195);
var TAG_DECIMAL_PAIR = Uint8Array.of(196, 130);
function encodeInteger(value, out) {
  if (value >= 0n && value <= LONG_MAX) {
    out.push(headBig(0, value));
    return;
  }
  if (value < 0n && value >= LONG_MIN) {
    out.push(headBig(1, -1n - value));
    return;
  }
  const negative = value < 0n;
  let digits = (negative ? -value : value).toString(16);
  if (digits.length % 2 !== 0) {
    digits = `0${digits}`;
  }
  if (parseInt(digits.substring(0, 2), 16) >= 128) {
    digits = `00${digits}`;
  }
  const bytes = fromHex(digits);
  if (bytes.length > MAX_BIGNUM_BYTES) {
    throw new RangeError(`a bignum holds at most ${MAX_BIGNUM_BYTES} bytes (S9)`);
  }
  out.push(negative ? TAG_NEGATIVE_BIGNUM : TAG_BIGNUM, head(2, bytes.length), bytes);
}
function encodeDecimal(value, out) {
  out.push(TAG_DECIMAL_PAIR);
  encodeInteger(BigInt(value.exponent), out);
  encodeInteger(BigInt(value.mantissa), out);
}
var LONE_SURROGATE = /\p{Cs}/u;
function jacksonChunks(text) {
  const lengths = [];
  let start = 0;
  while (text.length - start > JACKSON_CHUNK_UNITS) {
    let end = start + JACKSON_CHUNK_UNITS;
    const last = text.charCodeAt(end - 1);
    if (last >= 55296 && last <= 56319) {
      end -= 1;
    }
    lengths.push(end - start);
    start = end;
  }
  lengths.push(text.length - start);
  return lengths;
}
function encodeText(text, out) {
  if (LONE_SURROGATE.test(text)) {
    throw new RangeError("a text holding a lone surrogate has no UTF-8 encoding");
  }
  if (text.length <= JACKSON_CHUNK_UNITS) {
    const encoded = utf8(text);
    out.push(head(3, encoded.length), encoded);
    return;
  }
  out.push(TEXT_START);
  let start = 0;
  for (const length2 of jacksonChunks(text)) {
    const chunk = utf8(text.slice(start, start + length2));
    out.push(head(3, chunk.length), chunk);
    start += length2;
  }
  out.push(BREAK);
}
function loads(data) {
  const view = new DataView(data.buffer, data.byteOffset, data.byteLength);
  const [value, end] = decode(data, view, 0, 0);
  if (end !== data.length) {
    throw new RangeError(`trailing bytes after CBOR item at offset ${end}`);
  }
  return value;
}
function readDocument(bytes) {
  try {
    return { value: loads(bytes) };
  } catch {
    return null;
  }
}
function need(data, offset, count) {
  if (offset + count > data.length) {
    throw new RangeError("truncated CBOR item");
  }
}
var MAX_DEPTH = 64;
function enter(depth, offset) {
  if (depth >= MAX_DEPTH) {
    throw new RangeError(`CBOR nesting past ${MAX_DEPTH} levels at offset ${offset}`);
  }
}
function argument(data, view, initial, offset) {
  const info = initial & 31;
  let value;
  let width;
  if (info < 24) {
    return [BigInt(info), offset];
  } else if (info === 24) {
    need(data, offset, 1);
    value = BigInt(data[offset]);
    width = 1;
  } else if (info === 25) {
    need(data, offset, 2);
    value = BigInt(view.getUint16(offset, false));
    width = 2;
  } else if (info === 26) {
    need(data, offset, 4);
    value = BigInt(view.getUint32(offset, false));
    width = 4;
  } else if (info === 27) {
    need(data, offset, 8);
    value = view.getBigUint64(offset, false);
    width = 8;
  } else if (info === 31) {
    return [null, offset];
  } else {
    throw new RangeError(`reserved CBOR head 0x${initial.toString(16)} at offset ${offset - 1}`);
  }
  const floor = width === 1 ? 24n : 1n << BigInt(width * 4);
  if (value < floor) {
    throw new RangeError(`a CBOR head longer than its argument needs at offset ${offset - 1}`);
  }
  return [value, offset + width];
}
function length(data, value, offset) {
  if (value > BigInt(data.length - offset)) {
    throw new RangeError("truncated CBOR item");
  }
  return Number(value);
}
function decode(data, view, offset, depth) {
  const initial = data[offset];
  if (initial === void 0) {
    throw new RangeError("truncated CBOR");
  }
  const major = initial >> 5;
  const start = offset;
  offset += 1;
  if (major === 7) {
    switch (initial) {
      case 244:
        return [false, offset];
      case 245:
        return [true, offset];
      case 246:
        return [null, offset];
      case 250: {
        need(data, offset, 4);
        const value = view.getFloat32(offset, false);
        if (Number.isNaN(value) && view.getUint32(offset, false) !== 2143289344) {
          throw new RangeError(`a float32 NaN other than 7FC00000 at offset ${start}`);
        }
        return [new CborFloat32(value), offset + 4];
      }
      case 251: {
        need(data, offset, 8);
        const value = view.getFloat64(offset, false);
        if (Number.isNaN(value) && view.getBigUint64(offset, false) !== 0x7ff8000000000000n) {
          throw new RangeError(`a float64 NaN other than 7FF8000000000000 at offset ${start}`);
        }
        return [new CborDouble(value), offset + 8];
      }
      case 249:
        throw new RangeError(`a half-precision float at offset ${start}`);
      case 255:
        throw new RangeError(`a break outside an indefinite item at offset ${start}`);
      default:
        throw new RangeError(`the CBOR simple value 0x${initial.toString(16)} at offset ${start}`);
    }
  }
  const [arg, after] = argument(data, view, initial, offset);
  offset = after;
  if (arg === null) {
    if (major === 3) {
      return indefiniteText(data, view, offset);
    }
    if (major === 5) {
      return map(data, view, offset, depth, start);
    }
    throw new RangeError(`an indefinite-length item of major type ${major} at offset ${start}`);
  }
  switch (major) {
    case 0:
      if (arg > LONG_MAX) {
        throw new RangeError(`an integer past a Java long at offset ${start}; the encoding writes it as a bignum`);
      }
      return [integer(arg), offset];
    case 1:
      if (arg > LONG_MAX) {
        throw new RangeError(`an integer past a Java long at offset ${start}; the encoding writes it as a bignum`);
      }
      return [integer(-1n - arg), offset];
    case 2: {
      const n = length(data, arg, offset);
      return [Uint8Array.prototype.slice.call(data, offset, offset + n), offset + n];
    }
    case 3: {
      const n = length(data, arg, offset);
      const text = strictText(data, offset, offset + n);
      if (text.length > JACKSON_CHUNK_UNITS) {
        throw new RangeError(`a definite text past ${JACKSON_CHUNK_UNITS} UTF-16 units at offset ${start}`);
      }
      return [text, offset + n];
    }
    case 4: {
      enter(depth, start);
      const n = length(data, arg, offset);
      const items = [];
      for (let i = 0; i < n; i++) {
        const [item, next2] = decode(data, view, offset, depth + 1);
        items.push(item);
        offset = next2;
      }
      return [items, offset];
    }
    case 5:
      throw new RangeError(`a definite-length map at offset ${start}; the encoding writes every map indefinite`);
    default:
      return tagged(data, view, start, arg, offset, depth);
  }
}
function map(data, view, offset, depth, start) {
  enter(depth, start);
  const result = /* @__PURE__ */ Object.create(null);
  const order = [];
  for (; ; ) {
    const initial = data[offset];
    if (initial === void 0) {
      throw new RangeError("truncated CBOR");
    }
    if (initial === 255) {
      ARRIVAL_ORDER.set(result, order);
      return [result, offset + 1];
    }
    if (initial >> 5 !== 3) {
      throw new RangeError(`a map key at offset ${offset} is no text string`);
    }
    const [key, afterKey] = decode(data, view, offset, depth + 1);
    const name = key;
    if (Object.prototype.hasOwnProperty.call(result, name)) {
      throw new RangeError(`the map key ${JSON.stringify(name)} occurs twice at offset ${offset}`);
    }
    const [item, afterValue] = decode(data, view, afterKey, depth + 1);
    result[name] = item;
    order.push(name);
    offset = afterValue;
  }
}
function tagged(data, view, start, tag, offset, depth) {
  if (tag === 2n || tag === 3n) {
    return bignum(data, view, start, tag === 3n, offset);
  }
  if (tag !== 4n) {
    throw new RangeError(`this wire refuses CBOR tag ${tag} at offset ${start}; only tags 2, 3 and 4 decode`);
  }
  if (data[offset] !== 130) {
    throw new RangeError(`CBOR tag 4 at offset ${start} encloses no two-element array`);
  }
  enter(depth, offset);
  offset += 1;
  const exponentHead = data[offset];
  if (exponentHead === void 0 || exponentHead >> 5 > 1) {
    throw new RangeError(`the exponent of CBOR tag 4 at offset ${start} is no plain integer`);
  }
  const [exponent, afterExponent] = decode(data, view, offset, depth + 1);
  const mantissaHead = data[afterExponent];
  let mantissa;
  let next2;
  if (mantissaHead === 194 || mantissaHead === 195) {
    [mantissa, next2] = bignum(data, view, afterExponent, mantissaHead === 195, afterExponent + 1);
  } else if (mantissaHead !== void 0 && mantissaHead >> 5 <= 1) {
    [mantissa, next2] = decode(data, view, afterExponent, depth + 1);
  } else {
    throw new RangeError(`the mantissa of CBOR tag 4 at offset ${start} is neither an integer nor a bignum`);
  }
  const e = Number(exponent);
  const m = BigInt(mantissa);
  if (e < -EXPONENT_LIMIT || e > EXPONENT_LIMIT) {
    throw new RangeError(`the exponent of CBOR tag 4 at offset ${start} leaves -(2^31-1) to 2^31-1`);
  }
  if (m === 0n ? e !== 0 : m % 10n === 0n) {
    throw new RangeError(`the decimal at offset ${start} is not normalized`);
  }
  return [new CborDecimal(e, m), next2];
}
function bignum(data, view, start, negative, offset) {
  const initial = data[offset];
  if (initial === void 0 || initial >> 5 !== 2 || (initial & 31) === 31) {
    throw new RangeError(`the bignum at offset ${start} encloses no definite byte string`);
  }
  const [arg, after] = argument(data, view, initial, offset + 1);
  const n = length(data, arg, after);
  if (n > MAX_BIGNUM_BYTES) {
    throw new RangeError(`the bignum at offset ${start} holds more than ${MAX_BIGNUM_BYTES} bytes (S9)`);
  }
  const bytes = data.subarray(after, after + n);
  if (n === 0 || bytes[0] >= 128 || n > 1 && bytes[0] === 0 && bytes[1] < 128) {
    throw new RangeError(`the bignum at offset ${start} is not BigInteger.toByteArray of its magnitude`);
  }
  const magnitude = BigInt(`0x${toHex(bytes)}`);
  if (magnitude <= (negative ? LONG_MAX + 1n : LONG_MAX)) {
    throw new RangeError(`the bignum at offset ${start} holds a value a Java long holds`);
  }
  return [negative ? -magnitude : magnitude, after + n];
}
function indefiniteText(data, view, offset) {
  const start = offset - 1;
  const chunks = [];
  for (; ; ) {
    const initial = data[offset];
    if (initial === void 0) {
      throw new RangeError("truncated CBOR");
    }
    if (initial === 255) {
      offset += 1;
      break;
    }
    if (initial >> 5 !== 3 || (initial & 31) === 31) {
      throw new RangeError(`an indefinite-length CBOR text string holds a chunk at offset ${offset} that is no definite text string`);
    }
    const [arg, after] = argument(data, view, initial, offset + 1);
    const n = length(data, arg, after);
    chunks.push(strictText(data, after, after + n));
    offset = after + n;
  }
  const text = chunks.join("");
  const expected = jacksonChunks(text);
  if (text.length <= JACKSON_CHUNK_UNITS || expected.length !== chunks.length || expected.some((units, i) => chunks[i].length !== units)) {
    throw new RangeError(`the indefinite text at offset ${start} is not in Jackson's chunks`);
  }
  return [text, offset];
}

// ../../agentspaces-typescript/build/src/emitter.js
var Emitter = class {
  listeners = /* @__PURE__ */ new Map();
  on(event, listener) {
    const list = this.listeners.get(event) ?? [];
    list.push(listener);
    this.listeners.set(event, list);
    return this;
  }
  addListener(event, listener) {
    return this.on(event, listener);
  }
  once(event, listener) {
    const wrapper = (...args) => {
      this.off(event, wrapper);
      listener(...args);
    };
    wrapper.original = listener;
    return this.on(event, wrapper);
  }
  off(event, listener) {
    const list = this.listeners.get(event);
    if (list) {
      const index = list.findIndex((l) => l === listener || l.original === listener);
      if (index >= 0) {
        list.splice(index, 1);
      }
    }
    return this;
  }
  removeListener(event, listener) {
    return this.off(event, listener);
  }
  removeAllListeners(event) {
    if (event === void 0) {
      this.listeners.clear();
    } else {
      this.listeners.delete(event);
    }
    return this;
  }
  /** Calls each listener in order; returns whether any listened. A listener's throw propagates, as in Node. */
  emit(event, ...args) {
    const list = this.listeners.get(event);
    if (!list || list.length === 0) {
      return false;
    }
    for (const listener of [...list]) {
      listener(...args);
    }
    return true;
  }
  listenerCount(event) {
    return this.listeners.get(event)?.length ?? 0;
  }
};
var StackStore = class {
  current;
  get() {
    return this.current;
  }
  run(value, fn) {
    const previous = this.current;
    this.current = value;
    try {
      return fn();
    } finally {
      this.current = previous;
    }
  }
};
var factory = () => {
  const asyncContext = globalThis.AsyncContext;
  return asyncContext ? new asyncContext.Variable() : new StackStore();
};
function contextStore() {
  let made = null;
  let madeBy = null;
  const store = () => {
    if (made === null || madeBy !== factory) {
      made = factory();
      madeBy = factory;
    }
    return made;
  };
  return {
    get: () => store().get(),
    run: (value, fn) => store().run(value, fn)
  };
}

// ../../agentspaces-typescript/node_modules/@noble/hashes/_u64.js
var U32_MASK64 = /* @__PURE__ */ (() => BigInt(2 ** 32 - 1))();
var _32n = /* @__PURE__ */ BigInt(32);
function fromBig(n, le = false) {
  if (le)
    return { h: Number(n & U32_MASK64), l: Number(n >> _32n & U32_MASK64) };
  return { h: Number(n >> _32n & U32_MASK64) | 0, l: Number(n & U32_MASK64) | 0 };
}
function split(lst, le = false) {
  const len = lst.length;
  let Ah = new Uint32Array(len);
  let Al = new Uint32Array(len);
  for (let i = 0; i < len; i++) {
    const { h, l } = fromBig(lst[i], le);
    [Ah[i], Al[i]] = [h, l];
  }
  return [Ah, Al];
}
var fromNumH = (n) => n / 2 ** 32 | 0;
var fromNumL = (n) => n >>> 0;
function setU64FromNum(view, byteOffset, n, isLE) {
  const h = fromNumH(n);
  const l = fromNumL(n);
  view.setUint32(byteOffset, isLE ? l : h, isLE);
  view.setUint32(byteOffset + 4, isLE ? h : l, isLE);
}
var shrSH = (h, _l, s) => h >>> s;
var shrSL = (h, l, s) => h << 32 - s | l >>> s;
var rotrSH = (h, l, s) => h >>> s | l << 32 - s;
var rotrSL = (h, l, s) => h << 32 - s | l >>> s;
var rotrBH = (h, l, s) => h << 64 - s | l >>> s - 32;
var rotrBL = (h, l, s) => h >>> s - 32 | l << 64 - s;
function add(Ah, Al, Bh, Bl) {
  const l = (Al >>> 0) + (Bl >>> 0);
  return { h: Ah + Bh + (l / 2 ** 32 | 0) | 0, l: l | 0 };
}
var add3L = (Al, Bl, Cl) => (Al >>> 0) + (Bl >>> 0) + (Cl >>> 0);
var add3H = (low, Ah, Bh, Ch) => Ah + Bh + Ch + (low / 2 ** 32 | 0) | 0;
var add4L = (Al, Bl, Cl, Dl) => (Al >>> 0) + (Bl >>> 0) + (Cl >>> 0) + (Dl >>> 0);
var add4H = (low, Ah, Bh, Ch, Dh) => Ah + Bh + Ch + Dh + (low / 2 ** 32 | 0) | 0;
var add5L = (Al, Bl, Cl, Dl, El) => (Al >>> 0) + (Bl >>> 0) + (Cl >>> 0) + (Dl >>> 0) + (El >>> 0);
var add5H = (low, Ah, Bh, Ch, Dh, Eh) => Ah + Bh + Ch + Dh + Eh + (low / 2 ** 32 | 0) | 0;

// ../../agentspaces-typescript/node_modules/@noble/hashes/utils.js
function isBytes(a) {
  return a instanceof Uint8Array || ArrayBuffer.isView(a) && a.constructor.name === "Uint8Array" && "BYTES_PER_ELEMENT" in a && a.BYTES_PER_ELEMENT === 1;
}
var atitle = (title) => title ? `"${title}" ` : "";
function anumber(n, title = "") {
  if (typeof n !== "number")
    throw new TypeError(atitle(title) + "expected number, got " + typeof n);
  if (!Number.isSafeInteger(n) || n < 0)
    throw new RangeError(atitle(title) + "expected integer >= 0, got " + n);
  return n;
}
function abytes(value, length2, title = "") {
  if (isBytes(value) && (length2 === void 0 || value.length === length2))
    return value;
  if (length2 !== void 0)
    anumber(length2, "length");
  const bytes = isBytes(value);
  const ofLen = length2 !== void 0 ? ` of length ${length2}` : "";
  const got = bytes ? `length=${value.length}` : `type=${typeof value}`;
  const message = atitle(title) + "expected Uint8Array" + ofLen + ", got " + got;
  if (!bytes)
    throw new TypeError(message);
  throw new RangeError(message);
}
function ahash(h) {
  if (typeof h !== "function" || typeof h.create !== "function")
    throw new TypeError("expected hash wrapped by utils.createHasher");
  anumber(h.outputLen);
  anumber(h.blockLen);
  if (h.outputLen < 1 || h.blockLen < 1)
    throw new Error("hash blockLen / outputLen must be >= 1");
}
var aobject = (value, label) => {
  if (value === null || typeof value !== "object" || Array.isArray(value))
    throw new TypeError((label === "object" ? "" : `"${label}" `) + "expected object, got type=" + typeof value);
};
var aopts = (value, label) => {
  aobject(value, label);
  const proto = Object.getPrototypeOf(value);
  if (proto !== Object.prototype && proto !== null)
    throw new TypeError(`"${label}" expected plain object`);
  if (Object.hasOwn(value, "__proto__"))
    throw new TypeError(`"${label}.__proto__" is not allowed`);
};
function aexists(instance, checkFinished = true) {
  if (instance.destroyed)
    throw new Error("hash was destroyed");
  if (checkFinished && instance.finished)
    throw new Error("digest() was already called");
}
function aoutput(out, instance) {
  abytes(out, void 0, "output");
  const min = instance.outputLen;
  if (!(out.length >= min)) {
    throw new RangeError('"output" expected length >= ' + min);
  }
}
function clean(...arrays) {
  for (let i = 0; i < arrays.length; i++) {
    arrays[i].fill(0);
  }
}
function createView(arr) {
  return new DataView(arr.buffer, arr.byteOffset, arr.byteLength);
}
function rotr(word, shift) {
  return word << 32 - shift | word >>> shift;
}
var hasHexBuiltin = /* @__PURE__ */ (() => (
  // @ts-ignore
  typeof Uint8Array.from([]).toHex === "function" && typeof Uint8Array.fromHex === "function"
))();
var hexes = /* @__PURE__ */ Array.from({ length: 256 }, (_, i) => i.toString(16).padStart(2, "0"));
function bytesToHex(bytes) {
  abytes(bytes);
  if (hasHexBuiltin)
    return bytes.toHex();
  let hex2 = "";
  for (let i = 0; i < bytes.length; i++) {
    hex2 += hexes[bytes[i]];
  }
  return hex2;
}
function asciiToBase16(ch) {
  return ch >= 48 && ch <= 57 ? ch - 48 : ch >= 65 && ch <= 70 ? ch - (65 - 10) : ch >= 97 && ch <= 102 ? ch - (97 - 10) : void 0;
}
function hexToBytes(hex2) {
  if (typeof hex2 !== "string")
    throw new TypeError("hex string expected, got " + typeof hex2);
  if (hasHexBuiltin) {
    try {
      return Uint8Array.fromHex(hex2);
    } catch (error) {
      if (error instanceof SyntaxError)
        throw new RangeError(error.message);
      throw error;
    }
  }
  const hl = hex2.length;
  const al = hl / 2;
  if (hl % 2)
    throw new RangeError("hex string expected, got unpadded hex of length " + hl);
  const array = new Uint8Array(al);
  for (let ai = 0, hi = 0; ai < al; ai++, hi += 2) {
    const n1 = asciiToBase16(hex2.charCodeAt(hi));
    const n2 = asciiToBase16(hex2.charCodeAt(hi + 1));
    if (n1 === void 0 || n2 === void 0) {
      const char = hex2[hi] + hex2[hi + 1];
      throw new RangeError('hex string expected, got non-hex character "' + char + '" at index ' + hi);
    }
    array[ai] = n1 * 16 + n2;
  }
  return array;
}
function concatBytes(...arrays) {
  let sum = 0;
  for (let i = 0; i < arrays.length; i++) {
    const a = arrays[i];
    abytes(a);
    sum += a.length;
  }
  const res = new Uint8Array(sum);
  for (let i = 0, pad = 0; i < arrays.length; i++) {
    const a = arrays[i];
    res.set(a, pad);
    pad += a.length;
  }
  return res;
}
function checkOpts(defaults2, opts, title = "opts") {
  aopts(defaults2, "defaults");
  if (opts !== void 0)
    aopts(opts, title);
  const merged = Object.assign(/* @__PURE__ */ Object.create(null), defaults2, opts);
  return merged;
}
function createHasher(hashCons, info = {}) {
  if (typeof hashCons !== "function")
    throw new TypeError('"hashCons" expected function, got type=' + typeof hashCons);
  info = checkOpts({}, info, "info");
  const hashC = (msg, opts) => hashCons(opts).update(msg).digest();
  const tmp = hashCons(void 0);
  hashC.outputLen = tmp.outputLen;
  hashC.blockLen = tmp.blockLen;
  hashC.canXOF = tmp.canXOF;
  hashC.create = (opts) => hashCons(opts);
  Object.assign(hashC, info);
  return Object.freeze(hashC);
}
function randomBytes2(bytesLength = 32) {
  anumber(bytesLength, "bytesLength");
  const cr = typeof globalThis === "object" ? globalThis.crypto : null;
  if (typeof cr?.getRandomValues !== "function")
    throw new Error("crypto.getRandomValues must be defined");
  if (bytesLength > 65536)
    throw new RangeError(`"bytesLength" expected <= 65536, got ${bytesLength}`);
  return cr.getRandomValues(new Uint8Array(bytesLength));
}
var oidNist = (suffix) => ({
  // Current NIST hashAlgs suffixes used here fit in one DER subidentifier octet.
  // Larger suffix values would need base-128 OID encoding and a different length byte.
  oid: Uint8Array.from([6, 9, 96, 134, 72, 1, 101, 3, 4, 2, suffix])
});

// ../../agentspaces-typescript/node_modules/@noble/hashes/_md.js
function Chi(a, b, c) {
  return a & b ^ ~a & c;
}
function Maj(a, b, c) {
  return a & b ^ a & c ^ b & c;
}
var HashMD = class {
  blockLen;
  outputLen;
  canXOF = false;
  padOffset;
  isLE;
  // For partial updates less than block size
  buffer;
  view;
  finished = false;
  length = 0;
  pos = 0;
  destroyed = false;
  constructor(blockLen, outputLen, padOffset, isLE) {
    this.blockLen = blockLen;
    this.outputLen = outputLen;
    this.padOffset = padOffset;
    this.isLE = isLE;
    this.buffer = new Uint8Array(blockLen);
    this.view = createView(this.buffer);
  }
  update(data) {
    aexists(this);
    abytes(data);
    const { view, buffer, blockLen } = this;
    const len = data.length;
    let processed = false;
    for (let pos = 0; pos < len; ) {
      const take = Math.min(blockLen - this.pos, len - pos);
      if (take === blockLen) {
        const dataView = createView(data);
        for (; blockLen <= len - pos; pos += blockLen)
          this.process(dataView, pos);
        processed = true;
        continue;
      }
      buffer.set(pos === 0 && take === len ? data : data.subarray(pos, pos + take), this.pos);
      this.pos += take;
      pos += take;
      if (this.pos === blockLen) {
        this.process(view, 0);
        this.pos = 0;
        processed = true;
      }
    }
    this.length += data.length;
    if (processed)
      this.roundClean();
    return this;
  }
  digestInto(out) {
    aexists(this);
    aoutput(out, this);
    this.finished = true;
    const { buffer, view, blockLen, isLE } = this;
    let { pos } = this;
    buffer[pos++] = 128;
    buffer.fill(0, pos);
    if (this.padOffset > blockLen - pos) {
      this.process(view, 0);
      buffer.fill(0);
    }
    setU64FromNum(view, blockLen - 8, this.length * 8, isLE);
    this.process(view, 0);
    this.roundClean();
    const oview = out === buffer ? view : createView(out);
    const len = this.outputLen;
    const outLen = len / 4;
    const state = this.get();
    if (len % 4 || outLen > state.length)
      throw new Error("invalid outputLen");
    for (let i = 0; i < outLen; i++)
      oview.setUint32(4 * i, state[i], isLE);
  }
  digest() {
    const { buffer, outputLen } = this;
    this.digestInto(buffer);
    const res = buffer.slice(0, outputLen);
    this.destroy();
    return res;
  }
  _cloneIntoMeta(to) {
    const { buffer, length: length2, finished, destroyed, pos } = this;
    to.destroyed = destroyed;
    to.finished = finished;
    to.length = length2;
    to.pos = pos;
    if (pos)
      to.buffer.set(buffer);
    return to;
  }
  clone() {
    return this._cloneInto();
  }
};
var SHA256_IV = /* @__PURE__ */ Uint32Array.from([
  1779033703,
  3144134277,
  1013904242,
  2773480762,
  1359893119,
  2600822924,
  528734635,
  1541459225
]);
var SHA512_IV = /* @__PURE__ */ Uint32Array.from([
  1779033703,
  4089235720,
  3144134277,
  2227873595,
  1013904242,
  4271175723,
  2773480762,
  1595750129,
  1359893119,
  2917565137,
  2600822924,
  725511199,
  528734635,
  4215389547,
  1541459225,
  327033209
]);

// ../../agentspaces-typescript/node_modules/@noble/hashes/sha2.js
var SHA256_K = /* @__PURE__ */ Uint32Array.from([
  1116352408,
  1899447441,
  3049323471,
  3921009573,
  961987163,
  1508970993,
  2453635748,
  2870763221,
  3624381080,
  310598401,
  607225278,
  1426881987,
  1925078388,
  2162078206,
  2614888103,
  3248222580,
  3835390401,
  4022224774,
  264347078,
  604807628,
  770255983,
  1249150122,
  1555081692,
  1996064986,
  2554220882,
  2821834349,
  2952996808,
  3210313671,
  3336571891,
  3584528711,
  113926993,
  338241895,
  666307205,
  773529912,
  1294757372,
  1396182291,
  1695183700,
  1986661051,
  2177026350,
  2456956037,
  2730485921,
  2820302411,
  3259730800,
  3345764771,
  3516065817,
  3600352804,
  4094571909,
  275423344,
  430227734,
  506948616,
  659060556,
  883997877,
  958139571,
  1322822218,
  1537002063,
  1747873779,
  1955562222,
  2024104815,
  2227730452,
  2361852424,
  2428436474,
  2756734187,
  3204031479,
  3329325298
]);
var SHA256_W = /* @__PURE__ */ new Uint32Array(64);
var SHA2_32B = class extends HashMD {
  // We cannot use array here since array allows indexing by variable
  // which means optimizer/compiler cannot use registers.
  // Numeric initializers matter: starting the fields as `undefined` changes
  // V8's field representation and makes sha256 3x slower (measured).
  A = 0;
  B = 0;
  C = 0;
  D = 0;
  E = 0;
  F = 0;
  G = 0;
  H = 0;
  constructor(outputLen, IV) {
    super(64, outputLen, 8, false);
    this.A = IV[0] | 0;
    this.B = IV[1] | 0;
    this.C = IV[2] | 0;
    this.D = IV[3] | 0;
    this.E = IV[4] | 0;
    this.F = IV[5] | 0;
    this.G = IV[6] | 0;
    this.H = IV[7] | 0;
  }
  get() {
    const { A, B, C, D, E, F, G, H } = this;
    return [A, B, C, D, E, F, G, H];
  }
  // prettier-ignore
  set(A, B, C, D, E, F, G, H) {
    this.A = A | 0;
    this.B = B | 0;
    this.C = C | 0;
    this.D = D | 0;
    this.E = E | 0;
    this.F = F | 0;
    this.G = G | 0;
    this.H = H | 0;
  }
  _cloneInto(to) {
    (to ||= new this.constructor()).set(...this.get());
    return this._cloneIntoMeta(to);
  }
  process(view, offset) {
    for (let i = 0; i < 16; i++, offset += 4)
      SHA256_W[i] = view.getUint32(offset, false);
    for (let i = 16; i < 64; i++) {
      const W15 = SHA256_W[i - 15];
      const W2 = SHA256_W[i - 2];
      const s0 = rotr(W15, 7) ^ rotr(W15, 18) ^ W15 >>> 3;
      const s1 = rotr(W2, 17) ^ rotr(W2, 19) ^ W2 >>> 10;
      SHA256_W[i] = s1 + SHA256_W[i - 7] + s0 + SHA256_W[i - 16] | 0;
    }
    let { A, B, C, D, E, F, G, H } = this;
    for (let i = 0; i < 64; i++) {
      const sigma1 = rotr(E, 6) ^ rotr(E, 11) ^ rotr(E, 25);
      const T1 = H + sigma1 + Chi(E, F, G) + SHA256_K[i] + SHA256_W[i] | 0;
      const sigma0 = rotr(A, 2) ^ rotr(A, 13) ^ rotr(A, 22);
      const T2 = sigma0 + Maj(A, B, C) | 0;
      H = G;
      G = F;
      F = E;
      E = D + T1 | 0;
      D = C;
      C = B;
      B = A;
      A = T1 + T2 | 0;
    }
    A = A + this.A | 0;
    B = B + this.B | 0;
    C = C + this.C | 0;
    D = D + this.D | 0;
    E = E + this.E | 0;
    F = F + this.F | 0;
    G = G + this.G | 0;
    H = H + this.H | 0;
    this.set(A, B, C, D, E, F, G, H);
  }
  roundClean() {
    clean(SHA256_W);
  }
  destroy() {
    this.destroyed = true;
    this.set(0, 0, 0, 0, 0, 0, 0, 0);
    clean(this.buffer);
  }
};
var _SHA256 = class extends SHA2_32B {
  constructor() {
    super(32, SHA256_IV);
  }
};
var K512 = /* @__PURE__ */ (() => split([
  "0x428a2f98d728ae22",
  "0x7137449123ef65cd",
  "0xb5c0fbcfec4d3b2f",
  "0xe9b5dba58189dbbc",
  "0x3956c25bf348b538",
  "0x59f111f1b605d019",
  "0x923f82a4af194f9b",
  "0xab1c5ed5da6d8118",
  "0xd807aa98a3030242",
  "0x12835b0145706fbe",
  "0x243185be4ee4b28c",
  "0x550c7dc3d5ffb4e2",
  "0x72be5d74f27b896f",
  "0x80deb1fe3b1696b1",
  "0x9bdc06a725c71235",
  "0xc19bf174cf692694",
  "0xe49b69c19ef14ad2",
  "0xefbe4786384f25e3",
  "0x0fc19dc68b8cd5b5",
  "0x240ca1cc77ac9c65",
  "0x2de92c6f592b0275",
  "0x4a7484aa6ea6e483",
  "0x5cb0a9dcbd41fbd4",
  "0x76f988da831153b5",
  "0x983e5152ee66dfab",
  "0xa831c66d2db43210",
  "0xb00327c898fb213f",
  "0xbf597fc7beef0ee4",
  "0xc6e00bf33da88fc2",
  "0xd5a79147930aa725",
  "0x06ca6351e003826f",
  "0x142929670a0e6e70",
  "0x27b70a8546d22ffc",
  "0x2e1b21385c26c926",
  "0x4d2c6dfc5ac42aed",
  "0x53380d139d95b3df",
  "0x650a73548baf63de",
  "0x766a0abb3c77b2a8",
  "0x81c2c92e47edaee6",
  "0x92722c851482353b",
  "0xa2bfe8a14cf10364",
  "0xa81a664bbc423001",
  "0xc24b8b70d0f89791",
  "0xc76c51a30654be30",
  "0xd192e819d6ef5218",
  "0xd69906245565a910",
  "0xf40e35855771202a",
  "0x106aa07032bbd1b8",
  "0x19a4c116b8d2d0c8",
  "0x1e376c085141ab53",
  "0x2748774cdf8eeb99",
  "0x34b0bcb5e19b48a8",
  "0x391c0cb3c5c95a63",
  "0x4ed8aa4ae3418acb",
  "0x5b9cca4f7763e373",
  "0x682e6ff3d6b2b8a3",
  "0x748f82ee5defb2fc",
  "0x78a5636f43172f60",
  "0x84c87814a1f0ab72",
  "0x8cc702081a6439ec",
  "0x90befffa23631e28",
  "0xa4506cebde82bde9",
  "0xbef9a3f7b2c67915",
  "0xc67178f2e372532b",
  "0xca273eceea26619c",
  "0xd186b8c721c0c207",
  "0xeada7dd6cde0eb1e",
  "0xf57d4f7fee6ed178",
  "0x06f067aa72176fba",
  "0x0a637dc5a2c898a6",
  "0x113f9804bef90dae",
  "0x1b710b35131c471b",
  "0x28db77f523047d84",
  "0x32caab7b40c72493",
  "0x3c9ebe0a15c9bebc",
  "0x431d67c49c100d4c",
  "0x4cc5d4becb3e42b6",
  "0x597f299cfc657e2a",
  "0x5fcb6fab3ad6faec",
  "0x6c44198c4a475817"
].map((n) => BigInt(n))))();
var SHA512_Kh = /* @__PURE__ */ (() => K512[0])();
var SHA512_Kl = /* @__PURE__ */ (() => K512[1])();
var SHA512_W_H = /* @__PURE__ */ new Uint32Array(80);
var SHA512_W_L = /* @__PURE__ */ new Uint32Array(80);
var SHA2_64B = class extends HashMD {
  // We cannot use array here since array allows indexing by variable
  // which means optimizer/compiler cannot use registers.
  // h -- high 32 bits, l -- low 32 bits
  // Numeric initializers matter: starting the fields as `undefined` changes
  // V8's field representation and slows hashing down (measured on sha256).
  Ah = 0;
  Al = 0;
  Bh = 0;
  Bl = 0;
  Ch = 0;
  Cl = 0;
  Dh = 0;
  Dl = 0;
  Eh = 0;
  El = 0;
  Fh = 0;
  Fl = 0;
  Gh = 0;
  Gl = 0;
  Hh = 0;
  Hl = 0;
  constructor(outputLen, IV) {
    super(128, outputLen, 16, false);
    this.Ah = IV[0] | 0;
    this.Al = IV[1] | 0;
    this.Bh = IV[2] | 0;
    this.Bl = IV[3] | 0;
    this.Ch = IV[4] | 0;
    this.Cl = IV[5] | 0;
    this.Dh = IV[6] | 0;
    this.Dl = IV[7] | 0;
    this.Eh = IV[8] | 0;
    this.El = IV[9] | 0;
    this.Fh = IV[10] | 0;
    this.Fl = IV[11] | 0;
    this.Gh = IV[12] | 0;
    this.Gl = IV[13] | 0;
    this.Hh = IV[14] | 0;
    this.Hl = IV[15] | 0;
  }
  // prettier-ignore
  get() {
    const { Ah, Al, Bh, Bl, Ch, Cl, Dh, Dl, Eh, El, Fh, Fl, Gh, Gl, Hh, Hl } = this;
    return [Ah, Al, Bh, Bl, Ch, Cl, Dh, Dl, Eh, El, Fh, Fl, Gh, Gl, Hh, Hl];
  }
  // prettier-ignore
  set(Ah, Al, Bh, Bl, Ch, Cl, Dh, Dl, Eh, El, Fh, Fl, Gh, Gl, Hh, Hl) {
    this.Ah = Ah | 0;
    this.Al = Al | 0;
    this.Bh = Bh | 0;
    this.Bl = Bl | 0;
    this.Ch = Ch | 0;
    this.Cl = Cl | 0;
    this.Dh = Dh | 0;
    this.Dl = Dl | 0;
    this.Eh = Eh | 0;
    this.El = El | 0;
    this.Fh = Fh | 0;
    this.Fl = Fl | 0;
    this.Gh = Gh | 0;
    this.Gl = Gl | 0;
    this.Hh = Hh | 0;
    this.Hl = Hl | 0;
  }
  _cloneInto(to) {
    (to ||= new this.constructor()).set(...this.get());
    return this._cloneIntoMeta(to);
  }
  process(view, offset) {
    for (let i = 0; i < 16; i++, offset += 4) {
      SHA512_W_H[i] = view.getUint32(offset);
      SHA512_W_L[i] = view.getUint32(offset += 4);
    }
    for (let i = 16; i < 80; i++) {
      const W15h = SHA512_W_H[i - 15] | 0;
      const W15l = SHA512_W_L[i - 15] | 0;
      const s0h = rotrSH(W15h, W15l, 1) ^ rotrSH(W15h, W15l, 8) ^ shrSH(W15h, W15l, 7);
      const s0l = rotrSL(W15h, W15l, 1) ^ rotrSL(W15h, W15l, 8) ^ shrSL(W15h, W15l, 7);
      const W2h = SHA512_W_H[i - 2] | 0;
      const W2l = SHA512_W_L[i - 2] | 0;
      const s1h = rotrSH(W2h, W2l, 19) ^ rotrBH(W2h, W2l, 61) ^ shrSH(W2h, W2l, 6);
      const s1l = rotrSL(W2h, W2l, 19) ^ rotrBL(W2h, W2l, 61) ^ shrSL(W2h, W2l, 6);
      const SUMl = add4L(s0l, s1l, SHA512_W_L[i - 7], SHA512_W_L[i - 16]);
      const SUMh = add4H(SUMl, s0h, s1h, SHA512_W_H[i - 7], SHA512_W_H[i - 16]);
      SHA512_W_H[i] = SUMh | 0;
      SHA512_W_L[i] = SUMl | 0;
    }
    let { Ah, Al, Bh, Bl, Ch, Cl, Dh, Dl, Eh, El, Fh, Fl, Gh, Gl, Hh, Hl } = this;
    for (let i = 0; i < 80; i++) {
      const sigma1h = rotrSH(Eh, El, 14) ^ rotrSH(Eh, El, 18) ^ rotrBH(Eh, El, 41);
      const sigma1l = rotrSL(Eh, El, 14) ^ rotrSL(Eh, El, 18) ^ rotrBL(Eh, El, 41);
      const CHIh = Eh & Fh ^ ~Eh & Gh;
      const CHIl = El & Fl ^ ~El & Gl;
      const T1ll = add5L(Hl, sigma1l, CHIl, SHA512_Kl[i], SHA512_W_L[i]);
      const T1h = add5H(T1ll, Hh, sigma1h, CHIh, SHA512_Kh[i], SHA512_W_H[i]);
      const T1l = T1ll | 0;
      const sigma0h = rotrSH(Ah, Al, 28) ^ rotrBH(Ah, Al, 34) ^ rotrBH(Ah, Al, 39);
      const sigma0l = rotrSL(Ah, Al, 28) ^ rotrBL(Ah, Al, 34) ^ rotrBL(Ah, Al, 39);
      const MAJh = Ah & Bh ^ Ah & Ch ^ Bh & Ch;
      const MAJl = Al & Bl ^ Al & Cl ^ Bl & Cl;
      Hh = Gh | 0;
      Hl = Gl | 0;
      Gh = Fh | 0;
      Gl = Fl | 0;
      Fh = Eh | 0;
      Fl = El | 0;
      ({ h: Eh, l: El } = add(Dh | 0, Dl | 0, T1h | 0, T1l | 0));
      Dh = Ch | 0;
      Dl = Cl | 0;
      Ch = Bh | 0;
      Cl = Bl | 0;
      Bh = Ah | 0;
      Bl = Al | 0;
      const All = add3L(T1l, sigma0l, MAJl);
      Ah = add3H(All, T1h, sigma0h, MAJh);
      Al = All | 0;
    }
    ({ h: Ah, l: Al } = add(this.Ah | 0, this.Al | 0, Ah | 0, Al | 0));
    ({ h: Bh, l: Bl } = add(this.Bh | 0, this.Bl | 0, Bh | 0, Bl | 0));
    ({ h: Ch, l: Cl } = add(this.Ch | 0, this.Cl | 0, Ch | 0, Cl | 0));
    ({ h: Dh, l: Dl } = add(this.Dh | 0, this.Dl | 0, Dh | 0, Dl | 0));
    ({ h: Eh, l: El } = add(this.Eh | 0, this.El | 0, Eh | 0, El | 0));
    ({ h: Fh, l: Fl } = add(this.Fh | 0, this.Fl | 0, Fh | 0, Fl | 0));
    ({ h: Gh, l: Gl } = add(this.Gh | 0, this.Gl | 0, Gh | 0, Gl | 0));
    ({ h: Hh, l: Hl } = add(this.Hh | 0, this.Hl | 0, Hh | 0, Hl | 0));
    this.set(Ah, Al, Bh, Bl, Ch, Cl, Dh, Dl, Eh, El, Fh, Fl, Gh, Gl, Hh, Hl);
  }
  roundClean() {
    clean(SHA512_W_H, SHA512_W_L);
  }
  destroy() {
    this.destroyed = true;
    clean(this.buffer);
    this.set(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
  }
};
var _SHA512 = class extends SHA2_64B {
  constructor() {
    super(64, SHA512_IV);
  }
};
var sha256 = /* @__PURE__ */ createHasher(
  () => new _SHA256(),
  /* @__PURE__ */ oidNist(1)
);
var sha512 = /* @__PURE__ */ createHasher(
  () => new _SHA512(),
  /* @__PURE__ */ oidNist(3)
);

// ../../agentspaces-typescript/node_modules/@noble/curves/utils.js
function aarray(item, title, inner = () => {
}) {
  if (!Array.isArray(item))
    throw new TypeError(`"${title}" expected array, got type=${typeof item}`);
  for (let i = 0; i < item.length; i++)
    inner(item[i], `${title}[${i}]`);
  return item;
}
var abytes2 = (value, length2, title) => abytes(value, length2, title);
var anumber2 = anumber;
function aobject2(value, title = "object") {
  if (value === null || typeof value !== "object" || Array.isArray(value))
    throw new TypeError(title === "object" ? "expected valid options object" : `"${title}" expected object, got type=${typeof value}`);
  return value;
}
function afunction(value, title) {
  if (typeof value !== "function")
    throw new TypeError(`"${title}" is invalid: expected function, got ${typeof value}`);
  return value;
}
var bytesToHex2 = bytesToHex;
var concatBytes2 = (...arrays) => concatBytes(...arrays);
var hexToBytes2 = (hex2) => hexToBytes(hex2);
var isBytes2 = isBytes;
var randomBytes3 = (bytesLength) => randomBytes2(bytesLength);
var _0n = /* @__PURE__ */ BigInt(0);
var _1n = /* @__PURE__ */ BigInt(1);
var atitle2 = (title) => title ? `"${title}" ` : "";
function abool(value, title = "") {
  if (typeof value !== "boolean")
    throw new TypeError(atitle2(title) + "expected boolean, got type=" + typeof value);
  return value;
}
function abignumber(n) {
  if (typeof n === "bigint") {
    if (!isPosBig(n))
      throw new RangeError("positive bigint expected, got " + n);
  } else
    anumber2(n);
  return n;
}
function asafenumber(value, title = "") {
  if (typeof value !== "number") {
    const prefix = title && `"${title}" `;
    throw new TypeError(prefix + "expected number, got type=" + typeof value);
  }
  if (!Number.isSafeInteger(value)) {
    const prefix = title && `"${title}" `;
    throw new RangeError(prefix + "expected safe integer, got " + value);
  }
}
function hexToNumber(hex2) {
  if (typeof hex2 !== "string")
    throw new TypeError("hex string expected, got " + typeof hex2);
  return hex2 === "" ? _0n : BigInt("0x" + hex2);
}
function bytesToNumberBE(bytes) {
  return hexToNumber(bytesToHex(bytes));
}
function bytesToNumberLE(bytes) {
  return hexToNumber(bytesToHex(copyBytes(abytes(bytes)).reverse()));
}
function numberToBytesBE(n, len) {
  anumber(len);
  if (len === 0)
    throw new Error("zero output length is invalid");
  n = abignumber(n);
  const expectedLen = len * 2;
  const hex2 = n.toString(16);
  if (hex2.length > expectedLen)
    throw new RangeError("number is too large");
  return hexToBytes(hex2.padStart(expectedLen, "0"));
}
function numberToBytesLE(n, len) {
  return numberToBytesBE(n, len).reverse();
}
function copyBytes(bytes) {
  return Uint8Array.from(abytes2(bytes));
}
function isPosBig(n) {
  return typeof n === "bigint" && _0n <= n;
}
function inRange(n, min, max) {
  return isPosBig(n) && isPosBig(min) && isPosBig(max) && min <= n && n < max;
}
function aInRange(title, n, min, max) {
  if (!inRange(n, min, max))
    throw new RangeError("expected valid " + title + ": " + min + " <= n < " + max + ", got " + n);
}
function bitLen(n) {
  if (n < _0n)
    throw new Error("expected non-negative bigint, got " + n);
  return n === _0n ? 0 : n.toString(2).length;
}
var bitMask = (n) => {
  asafenumber(n, "n");
  return (_1n << BigInt(n)) - _1n;
};
function validateObject(object, fields = {}, optFields = {}, title = "object") {
  aobject2(object, title);
  aobject2(fields, "fields");
  aobject2(optFields, "optFields");
  function checkField(fieldName, expectedType, isOpt) {
    const label = title === "object" ? `param "${String(fieldName)}"` : `"${title}.${String(fieldName)}"`;
    const val = object[fieldName];
    if (!Object.hasOwn(object, fieldName) && (isOpt ? val !== void 0 : expectedType !== "function")) {
      throw new TypeError(`${label} is invalid: expected own property`);
    }
    if (isOpt && val === void 0)
      return;
    const current = typeof val;
    if (current !== expectedType || val === null)
      throw new TypeError(`${label} is invalid: expected ${expectedType}, got ${current}`);
  }
  const iter = (f, isOpt) => Object.entries(f).forEach(([k, v]) => checkField(k, v, isOpt));
  iter(fields, false);
  iter(optFields, true);
}

// ../../agentspaces-typescript/node_modules/@noble/curves/abstract/modular.js
var _0n2 = /* @__PURE__ */ BigInt(0);
var _1n2 = /* @__PURE__ */ BigInt(1);
var _2n = /* @__PURE__ */ BigInt(2);
var _3n = /* @__PURE__ */ BigInt(3);
var _4n = /* @__PURE__ */ BigInt(4);
var _5n = /* @__PURE__ */ BigInt(5);
var _7n = /* @__PURE__ */ BigInt(7);
var _8n = /* @__PURE__ */ BigInt(8);
var _9n = /* @__PURE__ */ BigInt(9);
var _15n = /* @__PURE__ */ BigInt(15);
var _16n = /* @__PURE__ */ BigInt(16);
var POW_WINDOWED_MIN = /* @__PURE__ */ BigInt("0x10000000000000000");
function mod(a, b) {
  if (b <= _0n2)
    throw new Error("mod: expected positive modulus, got " + b);
  const result = a % b;
  return result >= _0n2 ? result : b + result;
}
function pow(num2, power, modulo) {
  if (modulo <= _1n2)
    throw new Error("pow: expected modulus > 1, got " + modulo);
  if (typeof power !== "bigint")
    throw new TypeError("invalid exponent: expected bigint, got " + typeof power);
  if (power < _0n2)
    throw new Error("invalid exponent, negatives unsupported");
  if (power === _0n2)
    return _1n2;
  if (power === _1n2)
    return num2;
  let d = num2 % modulo;
  if (d < _0n2)
    d += modulo;
  if (power < POW_WINDOWED_MIN) {
    let p2 = _1n2;
    while (power > _0n2) {
      if (power & _1n2)
        p2 = p2 * d % modulo;
      d = d * d % modulo;
      power >>= _1n2;
    }
    return p2;
  }
  const digits = [];
  while (power > _0n2) {
    digits.push(Number(power & _15n));
    power >>= _4n;
  }
  const table = new Array(16);
  table[0] = _1n2;
  table[1] = d;
  for (let i = 2; i < 16; i++)
    table[i] = table[i - 1] * d % modulo;
  let p = table[digits[digits.length - 1]];
  for (let w = digits.length - 2; w >= 0; w--) {
    p = p * p % modulo;
    p = p * p % modulo;
    p = p * p % modulo;
    p = p * p % modulo;
    const digit = digits[w];
    if (digit !== 0)
      p = p * table[digit] % modulo;
  }
  return p;
}
function pow2(x, power, modulo) {
  if (modulo <= _1n2)
    throw new Error("pow2: expected modulus > 1, got " + modulo);
  if (power < _0n2)
    throw new Error("pow2: expected non-negative exponent, got " + power);
  let res = x;
  while (power-- > _0n2) {
    res *= res;
    res %= modulo;
  }
  return res;
}
function invert(number, modulo) {
  if (number === _0n2)
    throw new Error("invert: expected non-zero number");
  if (modulo <= _1n2)
    throw new Error("invert: expected modulus > 1, got " + modulo);
  let a = mod(number, modulo);
  let b = modulo;
  let x = _0n2, u = _1n2;
  while (a !== _0n2) {
    const q = b / a;
    const r = b - a * q;
    const m = x - u * q;
    b = a, a = r, x = u, u = m;
  }
  const gcd = b;
  if (gcd !== _1n2)
    throw new Error("invert: does not exist");
  return mod(x, modulo);
}
function assertIsSquare(Fp2, root, n) {
  const F = Fp2;
  if (!F.eql(F.sqr(root), n))
    throw new Error("Cannot find square root");
}
function aoddModulus(order, fnName) {
  if ((order & _1n2) === _0n2)
    throw new Error(fnName + ": expected odd modulus, got " + order);
}
function sqrt3mod4(Fp2, n) {
  const F = Fp2;
  const p1div4 = (F.ORDER + _1n2) / _4n;
  const root = F.pow(n, p1div4);
  assertIsSquare(F, root, n);
  return root;
}
function sqrt5mod8(Fp2, n) {
  const F = Fp2;
  const p5div8 = (F.ORDER - _5n) / _8n;
  const n2 = F.mul(n, _2n);
  const v = F.pow(n2, p5div8);
  const nv = F.mul(n, v);
  const i = F.mul(F.mul(nv, _2n), v);
  const root = F.mul(nv, F.sub(i, F.ONE));
  assertIsSquare(F, root, n);
  return root;
}
function sqrt9mod16(P) {
  const Fp_ = Field(P);
  const tn = tonelliShanks(P);
  const c1 = tn(Fp_, Fp_.neg(Fp_.ONE));
  const c2 = tn(Fp_, c1);
  const c3 = tn(Fp_, Fp_.neg(c1));
  const c4 = (P + _7n) / _16n;
  return ((Fp2, n) => {
    const F = Fp2;
    let tv1 = F.pow(n, c4);
    let tv2 = F.mul(tv1, c1);
    const tv3 = F.mul(tv1, c2);
    const tv4 = F.mul(tv1, c3);
    const e1 = F.eql(F.sqr(tv2), n);
    const e2 = F.eql(F.sqr(tv3), n);
    tv1 = F.cmov(tv1, tv2, e1);
    tv2 = F.cmov(tv4, tv3, e2);
    const e3 = F.eql(F.sqr(tv2), n);
    const root = F.cmov(tv1, tv2, e3);
    assertIsSquare(F, root, n);
    return root;
  });
}
function tonelliShanks(P) {
  if (P < _3n)
    throw new Error("sqrt is not defined for small field");
  aoddModulus(P, "tonelliShanks");
  let Q = P - _1n2;
  let S = 0;
  while (Q % _2n === _0n2) {
    Q /= _2n;
    S++;
  }
  let Z = _2n;
  const _Fp = Field(P);
  while (FpLegendre(_Fp, Z) === 1) {
    if (Z++ > 1e3)
      throw new Error("Cannot find square root: probably non-prime P");
  }
  if (S === 1)
    return sqrt3mod4;
  let cc = _Fp.pow(Z, Q);
  const Q1div2 = (Q + _1n2) / _2n;
  return function tonelliSlow(Fp2, n) {
    const F = Fp2;
    if (F.is0(n))
      return n;
    if (FpLegendre(F, n) !== 1)
      throw new Error("Cannot find square root");
    let M = S;
    let c = F.mul(F.ONE, cc);
    let t = F.pow(n, Q);
    let R = F.pow(n, Q1div2);
    while (!F.eql(t, F.ONE)) {
      if (F.is0(t))
        throw new Error("Cannot find square root: probably non-prime P");
      let i = 1;
      let t_tmp = F.sqr(t);
      while (!F.eql(t_tmp, F.ONE)) {
        i++;
        t_tmp = F.sqr(t_tmp);
        if (i === M)
          throw new Error("Cannot find square root");
      }
      const exponent = _1n2 << BigInt(M - i - 1);
      const b = F.pow(c, exponent);
      M = i;
      c = F.sqr(b);
      t = F.mul(t, c);
      R = F.mul(R, b);
    }
    return R;
  };
}
function FpSqrt(P) {
  aoddModulus(P, "Fp.sqrt");
  if (P % _4n === _3n)
    return sqrt3mod4;
  if (P % _8n === _5n)
    return sqrt5mod8;
  if (P % _16n === _9n)
    return sqrt9mod16(P);
  return tonelliShanks(P);
}
var isNegativeLE = (num2, modulo) => (mod(num2, modulo) & _1n2) === _1n2;
var FIELD_FIELDS = [
  "create",
  "isValid",
  "is0",
  "neg",
  "inv",
  "sqrt",
  "sqr",
  "eql",
  "add",
  "sub",
  "mul",
  "pow",
  "div",
  "addN",
  "subN",
  "mulN",
  "sqrN"
];
function validateField(field) {
  aobject2(field, "field");
  if (typeof field.ORDER !== "bigint")
    throw new TypeError('param "ORDER" is invalid: expected bigint, got ' + typeof field.ORDER);
  asafenumber(field.BYTES, "BYTES");
  asafenumber(field.BITS, "BITS");
  for (const name of FIELD_FIELDS)
    afunction(field[name], "field." + name);
  if (field.BYTES < 1 || field.BITS < 1)
    throw new Error("invalid field: expected BYTES/BITS > 0");
  if (field.ORDER <= _1n2)
    throw new Error("invalid field: expected ORDER > 1, got " + field.ORDER);
  return field;
}
function FpInvertBatch(Fp2, nums, passZero = false) {
  validateField(Fp2);
  aarray(nums, "nums");
  abool(passZero, "passZero");
  const F = Fp2;
  const inverted = new Array(nums.length).fill(passZero ? F.ZERO : void 0);
  const multipliedAcc = nums.reduce((acc, num2, i) => {
    if (F.is0(num2))
      return acc;
    inverted[i] = acc;
    return F.mul(acc, num2);
  }, F.ONE);
  const invertedAcc = F.inv(multipliedAcc);
  nums.reduceRight((acc, num2, i) => {
    if (F.is0(num2))
      return acc;
    inverted[i] = F.mul(acc, inverted[i]);
    return F.mul(acc, num2);
  }, invertedAcc);
  return inverted;
}
function FpLegendre(Fp2, n) {
  validateField(Fp2);
  const F = Fp2;
  aoddModulus(F.ORDER, "FpLegendre");
  const p1mod2 = (F.ORDER - _1n2) / _2n;
  const powered = F.pow(n, p1mod2);
  const yes = F.eql(powered, F.ONE);
  const zero = F.eql(powered, F.ZERO);
  const no = F.eql(powered, F.neg(F.ONE));
  if (!yes && !zero && !no)
    throw new Error("invalid Legendre symbol result");
  return yes ? 1 : zero ? 0 : -1;
}
function nLength(n, nBitLength) {
  if (nBitLength !== void 0)
    anumber2(nBitLength);
  if (n <= _0n2)
    throw new Error("invalid n length: expected positive n, got " + n);
  if (nBitLength !== void 0 && nBitLength < 1)
    throw new Error("invalid n length: expected positive bit length, got " + nBitLength);
  const bits = bitLen(n);
  if (nBitLength !== void 0 && nBitLength < bits)
    throw new Error(`invalid n length: expected nBitLength (${nBitLength}) >= bitLen(n) (${bits})`);
  const _nBitLength = nBitLength !== void 0 ? nBitLength : bits;
  const nByteLength = Math.ceil(_nBitLength / 8);
  return { nBitLength: _nBitLength, nByteLength };
}
var FIELD_SQRT = /* @__PURE__ */ new WeakMap();
var _Field = class {
  ORDER;
  BITS;
  BYTES;
  isLE;
  ZERO = _0n2;
  ONE = _1n2;
  _lengths;
  _mod;
  constructor(ORDER, opts = {}) {
    if (ORDER <= _1n2)
      throw new Error("invalid field: expected ORDER > 1, got " + ORDER);
    let _nbitLength = void 0;
    this.isLE = false;
    if (opts != null && typeof opts === "object") {
      if (typeof opts.BITS === "number")
        _nbitLength = opts.BITS;
      if (typeof opts.sqrt === "function")
        Object.defineProperty(this, "sqrt", { value: opts.sqrt, enumerable: true });
      if (typeof opts.isLE === "boolean")
        this.isLE = opts.isLE;
      if (opts.allowedLengths)
        this._lengths = Object.freeze(opts.allowedLengths.slice());
      if (typeof opts.modFromBytes === "boolean")
        this._mod = opts.modFromBytes;
    }
    const { nBitLength, nByteLength } = nLength(ORDER, _nbitLength);
    if (nByteLength > 2048)
      throw new Error("invalid field: expected ORDER of <= 2048 bytes");
    this.ORDER = ORDER;
    this.BITS = nBitLength;
    this.BYTES = nByteLength;
    Object.freeze(this);
  }
  create(num2) {
    return mod(num2, this.ORDER);
  }
  isValid(num2) {
    if (typeof num2 !== "bigint")
      throw new TypeError("invalid field element: expected bigint, got " + typeof num2);
    return _0n2 <= num2 && num2 < this.ORDER;
  }
  is0(num2) {
    return num2 === _0n2;
  }
  // is valid and invertible
  isValidNot0(num2) {
    return !this.is0(num2) && this.isValid(num2);
  }
  isOdd(num2) {
    return (num2 & _1n2) === _1n2;
  }
  neg(num2) {
    return mod(-num2, this.ORDER);
  }
  eql(lhs, rhs) {
    return lhs === rhs;
  }
  sqr(num2) {
    return mod(num2 * num2, this.ORDER);
  }
  add(lhs, rhs) {
    return mod(lhs + rhs, this.ORDER);
  }
  sub(lhs, rhs) {
    return mod(lhs - rhs, this.ORDER);
  }
  mul(lhs, rhs) {
    return mod(lhs * rhs, this.ORDER);
  }
  pow(num2, power) {
    return pow(num2, power, this.ORDER);
  }
  div(lhs, rhs) {
    return mod(lhs * invert(rhs, this.ORDER), this.ORDER);
  }
  // Same as above, but doesn't normalize
  sqrN(num2) {
    return num2 * num2;
  }
  addN(lhs, rhs) {
    return lhs + rhs;
  }
  subN(lhs, rhs) {
    return lhs - rhs;
  }
  mulN(lhs, rhs) {
    return lhs * rhs;
  }
  inv(num2) {
    return invert(num2, this.ORDER);
  }
  sqrt(num2) {
    let sqrt = FIELD_SQRT.get(this);
    if (!sqrt)
      FIELD_SQRT.set(this, sqrt = FpSqrt(this.ORDER));
    return sqrt(this, num2);
  }
  toBytes(num2) {
    return this.isLE ? numberToBytesLE(num2, this.BYTES) : numberToBytesBE(num2, this.BYTES);
  }
  fromBytes(bytes, skipValidation = false) {
    abytes2(bytes);
    const { _lengths: allowedLengths, BYTES, isLE, ORDER, _mod: modFromBytes } = this;
    if (allowedLengths) {
      if (bytes.length < 1 || !allowedLengths.includes(bytes.length) || bytes.length > BYTES) {
        throw new Error("Field.fromBytes: expected " + allowedLengths + " bytes, got " + bytes.length);
      }
      const padded = new Uint8Array(BYTES);
      padded.set(bytes, isLE ? 0 : padded.length - bytes.length);
      bytes = padded;
    }
    if (bytes.length !== BYTES)
      throw new Error("Field.fromBytes: expected " + BYTES + " bytes, got " + bytes.length);
    let scalar = isLE ? bytesToNumberLE(bytes) : bytesToNumberBE(bytes);
    if (modFromBytes)
      scalar = mod(scalar, ORDER);
    if (!skipValidation) {
      if (!this.isValid(scalar))
        throw new Error("invalid field element: outside of range 0..ORDER");
    }
    return scalar;
  }
  // TODO: we don't need it here, move out to separate fn
  invertBatch(lst) {
    return FpInvertBatch(this, lst, true);
  }
  // We can't move this out because Fp6, Fp12 implement it
  // and it's unclear what to return in there.
  cmov(a, b, condition) {
    abool(condition, "condition");
    return condition ? b : a;
  }
};
function Field(ORDER, opts = {}) {
  Object.freeze(_Field.prototype);
  return new _Field(ORDER, opts);
}

// ../../agentspaces-typescript/node_modules/@noble/curves/abstract/curve.js
var _0n3 = /* @__PURE__ */ BigInt(0);
var _1n3 = /* @__PURE__ */ BigInt(1);
var _4n2 = /* @__PURE__ */ BigInt(4);
var BLIND_BYTES = 16;
var BLIND_BITS = 128;
var FW_WINDOW = 5;
var TABLE_BYTES_MAX = /* @__PURE__ */ (() => 2 ** 31)();
function validatePointCons(Point) {
  const pc = Point;
  if (typeof pc !== "function")
    throw new TypeError('"Point" expected constructor, got type=' + typeof Point);
  afunction(pc.fromAffine, "Point.fromAffine");
  afunction(pc.fromBytes, "Point.fromBytes");
  afunction(pc.fromHex, "Point.fromHex");
  aobject2(pc.BASE, "Point.BASE");
  aobject2(pc.ZERO, "Point.ZERO");
  validateField(pc.Fp);
  validateField(pc.Fn);
}
function normalizeZ(c, points) {
  validatePointCons(c);
  validateMSMPoints(points, c);
  const invertedZs = FpInvertBatch(c.Fp, points.map((p) => p.Z));
  return points.map((p, i) => c.fromAffine(p.toAffine(invertedZs[i])));
}
function validateW(W, bits, min = 1) {
  if (!Number.isSafeInteger(W) || W < min || W > bits)
    throw new Error("invalid window size, expected [" + min + ".." + bits + "], got W=" + W);
}
function validateTableBytes(numPoints, fpBytes) {
  const bytes = numPoints * (4 * fpBytes + 128);
  if (bytes > TABLE_BYTES_MAX)
    throw new Error("invalid window size: table would need ~" + Math.ceil(bytes / 2 ** 20) + " MiB, max " + TABLE_BYTES_MAX / 2 ** 20 + " MiB");
}
function probeRandomBytes(randomBytes4, length2) {
  if (randomBytes4 === void 0)
    return void 0;
  afunction(randomBytes4, "randomBytes");
  try {
    const probe = randomBytes4(length2);
    if (!isBytes2(probe) || probe.length !== length2)
      return void 0;
  } catch {
    return void 0;
  }
  return randomBytes4;
}
function validateMSMPoints(points, c) {
  aarray(points, "points");
  points.forEach((p, i) => {
    if (!(p instanceof c))
      throw new Error("invalid point at index " + i);
  });
}
function validateMSMScalars(scalars, field, maxScalar) {
  if (!Array.isArray(scalars))
    throw new Error("array of scalars expected");
  scalars.forEach((s, i) => {
    const ok = maxScalar === void 0 ? field.isValid(s) : isPosBig(s) && s < maxScalar;
    if (!ok)
      throw new Error("invalid scalar at index " + i);
  });
}
var pointWindowSizes = /* @__PURE__ */ new WeakMap();
function getWindowSize(P) {
  return pointWindowSizes.get(P) || 1;
}
function oddMultiples(p, size) {
  const dbl = p.double();
  const t = [p];
  for (let j = 1; j < size; j++)
    t.push(t[j - 1].add(dbl));
  return t;
}
function wnafDigits(n, W) {
  const size = 2 ** W;
  const half = size / 2;
  const mask = BigInt(size - 1);
  const d = [];
  while (n > _0n3) {
    let w = 0;
    if (n & _1n3) {
      w = Number(n & mask);
      if (w >= half)
        w -= size;
      n -= BigInt(w);
    }
    d.push(w);
    n >>= _1n3;
  }
  return d;
}
function signedWindowDigits(n, W, windows) {
  const size = 2 ** W;
  const half = size / 2;
  const mask = BigInt(size - 1);
  const shiftBy = BigInt(W);
  const d = [];
  for (let w = 0; w < windows; w++) {
    let v = Number(n & mask);
    n >>= shiftBy;
    if (v > half) {
      v -= size;
      n += _1n3;
    }
    d.push(v);
  }
  if (n !== _0n3)
    throw new Error("invalid wnaf");
  return d;
}
function wnafWalk(zero, tables, digits) {
  let max = 0;
  for (const d of digits)
    max = Math.max(max, d.length);
  let acc = zero;
  for (let bit = max - 1; bit >= 0; bit--) {
    if (bit !== max - 1)
      acc = acc.double();
    for (let i = 0; i < digits.length; i++) {
      const w = digits[i][bit];
      if (w) {
        const item = tables[i][Math.abs(w) - 1 >> 1];
        acc = acc.add(w < 0 ? item.negate() : item);
      }
    }
  }
  return acc;
}
var ScalarMultiplier = class {
  Point;
  BASE;
  ZERO;
  randomBytes;
  wnafPrecomputes = /* @__PURE__ */ new WeakMap();
  baseCanBeBlinded;
  bits;
  // Parametrized with a given Point class (not individual point)
  constructor(Point, randomBytes4) {
    validatePointCons(Point);
    this.randomBytes = probeRandomBytes(randomBytes4, BLIND_BYTES);
    this.Point = Point;
    this.BASE = Point.BASE;
    this.ZERO = Point.ZERO;
    this.bits = Point.Fn.BITS;
  }
  /**
   * Creates a signed fixed-window wNAF precomputation table: for every window w, the
   * multiples `[1..2^(W−1)]⋅2^(w⋅W)⋅P`, flattened. All doublings are baked into the table,
   * so cached multiplication is additions-only. `windows = ceil(bits/W) + 1`: the extra
   * window absorbs the final carry of signed-digit recoding.
   * For a 256-bit curve and W=6, the table is 44⋅32 = 1408 points.
   * @param point - Point instance
   * @param W - window size
   * @param bits - scalar bitlength the table must cover
   */
  buildWnafTable(point, W, bits) {
    const windows = Math.ceil(bits / W) + 1;
    const half = 2 ** (W - 1);
    const comp = [];
    let base = point;
    for (let w = 0; w < windows; w++) {
      let acc = base;
      for (let i = 0; i < half; i++) {
        comp.push(acc);
        acc = acc.add(base);
      }
      base = comp[comp.length - 1].double();
    }
    return { W, bits, windows, comp };
  }
  /**
   * Implements ec multiplication using precomputed signed fixed-window wNAF tables.
   * Constant-time: fixed window count with one table addition per window — zero digits feed
   * the fake accumulator — and no doublings; the lookup scans the whole window slice.
   * Scalar bounds are validated by the public entry points ({@link ScalarMultiplier.mulCT},
   * {@link ScalarMultiplier.mulCTBlinded}, {@link ScalarMultiplier.mulUnsafe});
   * signedWindowDigits throws if `n` exceeds the table.
   * @returns real and fake (for const-time) points
   */
  wnafCachedCT(precomputes, n) {
    const { W, windows, comp } = precomputes;
    const half = 2 ** (W - 1);
    const digits = signedWindowDigits(n, W, windows);
    let p = this.ZERO;
    let f = this.BASE;
    for (let w = 0; w < windows; w++) {
      const digit = digits[w];
      const start = w * half;
      const idx = Math.abs(digit) - 1;
      let sel = comp[start];
      for (let i = 1; i < half; i++)
        sel = i === idx ? comp[start + i] : sel;
      const neg = sel.negate();
      if (digit === 0)
        f = f.add(comp[start]);
      else
        p = p.add(digit < 0 ? neg : sel);
    }
    return { p, f };
  }
  // Cache key is point identity plus (W, bits); at most two entries exist per point (public-width
  // `Fn.BITS` and blinded `Fn.BITS + BLIND_BITS`). Callers must not reuse the same point with
  // incompatible `transform(...)` layouts and expect a separate cache entry.
  getWnafPrecomputes(W, point, bits, transform) {
    let entries = this.wnafPrecomputes.get(point);
    let comp = entries?.find((entry2) => entry2.W === W && entry2.bits === bits);
    if (!comp) {
      comp = this.buildWnafTable(point, W, bits);
      if (typeof transform === "function")
        comp = { ...comp, comp: transform(comp.comp) };
      if (!entries) {
        entries = [];
        this.wnafPrecomputes.set(point, entries);
      }
      entries.push(comp);
    }
    return comp;
  }
  assertPoint(point) {
    if (!(point instanceof this.Point))
      throw new TypeError('"point" expected Point instance, got type=' + typeof point);
  }
  // Shared prologue of the constant-time entry points. Rejects scalar 0: in key/signature-style
  // callers a zero scalar means broken upstream plumbing, and concrete Points already reject it.
  // Uses inRange instead of Fn.isValidNot0: validateField() only certifies the arithmetic subset.
  validateMulInput(point, scalar) {
    this.assertPoint(point);
    if (!inRange(scalar, _1n3, this.Point.Fn.ORDER))
      throw new Error("invalid scalar");
  }
  // Constant-time dispatch shared by mulCT / mulCTBlinded. Un-precomputed points (W===1, e.g.
  // ECDH peer keys) skip building a throwaway cached table in favor of a small fixed-window
  // multiply. `n` must be < 2^bits.
  runCT(point, n, bits, transform) {
    const W = getWindowSize(point);
    if (W === 1)
      return this.fixedWindowCT(point, n, bits);
    return this.wnafCachedCT(this.getWnafPrecomputes(W, point, bits, transform), n);
  }
  mulCT(point, scalar, transform) {
    this.validateMulInput(point, scalar);
    return this.runCT(point, scalar, this.bits, transform);
  }
  mulCTBlinded(point, scalar, transform) {
    this.validateMulInput(point, scalar);
    if (this.randomBytes === void 0)
      throw new Error("randomBytes is required for scalar blinding");
    const bits = this.Point.Fn.BITS + BLIND_BITS;
    const blind = this.randomBytes(BLIND_BYTES);
    if (!isBytes2(blind) || blind.length !== BLIND_BYTES)
      throw new Error("randomBytes returned invalid byte array");
    blind[0] = blind[0] & 63 | 128;
    const n = scalar + bytesToNumberBE(blind) * this.Point.Fn.ORDER;
    return this.runCT(point, n, bits, transform);
  }
  /**
   * Constant-time multiplication `n*point` for an un-precomputed point, via a small fixed window.
   * A cached wNAF table only pays off when reused; a flat 2^FW_WINDOW table (`size-1` adds) is
   * far cheaper to build for a single use. The point-operation sequence is independent of `n`:
   * build the table, then per window exactly FW_WINDOW doublings, a data-oblivious scan over
   * every table entry, and one addition (adds the identity when the window digit is 0 — never
   * skipped).
   *
   * `n` must be `< 2^bits`. Assumes complete addition (adding the identity costs the same as any
   * add), which holds for the Weierstrass/Edwards point types used here. The table is left in
   * projective form (no normalizeZ): normalizing this small a table costs more than the
   * mixed-add savings it would buy for a single multiply.
   * @returns real point `p`; `f` duplicates it only to match {@link wnafCachedCT}'s return shape
   * (this path needs no fake accumulator — its op-count is already scalar-independent).
   */
  fixedWindowCT(point, n, bits) {
    const W = FW_WINDOW;
    const size = 1 << W;
    const mask = bitMask(W);
    const table = new Array(size);
    table[0] = this.ZERO;
    for (let i = 1; i < size; i++)
      table[i] = table[i - 1].add(point);
    const windows = Math.ceil(bits / W);
    let acc = this.ZERO;
    for (let window = windows - 1; window >= 0; window--) {
      if (window !== windows - 1)
        for (let d = 0; d < W; d++)
          acc = acc.double();
      const digit = Number(n >> BigInt(window * W) & mask);
      let sel = table[0];
      for (let i = 1; i < size; i++)
        sel = i === digit ? table[i] : sel;
      acc = acc.add(sel);
    }
    return { p: acc, f: acc };
  }
  shouldBlind(point, cofactor) {
    if (this.randomBytes === void 0)
      return false;
    if (cofactor === _1n3)
      return true;
    if (point !== this.BASE)
      return false;
    if (this.baseCanBeBlinded === void 0)
      this.baseCanBeBlinded = this.mulUnsafe(this.BASE, this.Point.Fn.ORDER).is0();
    return this.baseCanBeBlinded;
  }
  mulSecret(point, scalar, cofactor, transform) {
    return this.shouldBlind(point, cofactor) ? this.mulCTBlinded(point, scalar, transform) : this.mulCT(point, scalar, transform);
  }
  mulUnsafe(point, scalar, transform) {
    this.assertPoint(point);
    if (!isPosBig(scalar))
      throw new Error("invalid scalar");
    const W = getWindowSize(point);
    if (W === 1 || scalar >= this.Point.Fn.ORDER)
      return mulAddUnsafe(this.Point, [point], [scalar], true);
    const precomputes = this.getWnafPrecomputes(W, point, this.bits, transform);
    return this.wnafCachedCT(precomputes, scalar).p;
  }
  // Remembers the window size used for precomputed wNAF multiplication of the given point
  // and drops any previously built tables. Usually only the base point is precomputed.
  // W=1 resets the point to the un-precomputed (table-less) paths.
  // W is additionally capped so tables stay under ~2 GiB ({@link TABLE_BYTES_MAX}).
  setWindowSize(point, W) {
    this.assertPoint(point);
    validateW(W, this.bits);
    const windows = Math.ceil((this.bits + BLIND_BITS) / W) + 1;
    validateTableBytes(windows * 2 ** (W - 1), this.Point.Fp.BYTES);
    pointWindowSizes.set(point, W);
    this.wnafPrecomputes.delete(point);
  }
  // True when a window size is set: tables themselves are built lazily on first multiply.
  hasWindowSize(point) {
    return getWindowSize(point) !== 1;
  }
};
function mulAddUnsafe(c, points, scalars, allowOversized = false) {
  validatePointCons(c);
  validateMSMPoints(points, c);
  abool(allowOversized, "allowOversized");
  validateMSMScalars(scalars, c.Fn, allowOversized ? c.Fn.ORDER ** _4n2 : void 0);
  if (points.length !== scalars.length)
    throw new Error("arrays of points and scalars must have equal length");
  const tables = points.map((p) => oddMultiples(p, 4));
  const digits = scalars.map((n) => wnafDigits(n, 4));
  return wnafWalk(c.ZERO, tables, digits);
}
function createField(order, field, isLE) {
  if (field) {
    if (field.ORDER !== order)
      throw new Error("Field.ORDER must match order: Fp == p, Fn == n");
    validateField(field);
    return field;
  } else {
    return Field(order, { isLE });
  }
}
function createCurveFields(type, CURVE, curveOpts = {}, FpFnLE) {
  if (type !== "weierstrass" && type !== "edwards")
    throw new Error('expected curve type "weierstrass" or "edwards"');
  if (FpFnLE === void 0)
    FpFnLE = type === "edwards";
  if (!CURVE || typeof CURVE !== "object")
    throw new Error(`expected valid ${type} CURVE object`);
  validateObject(curveOpts);
  for (const p of ["p", "n", "h"]) {
    const val = CURVE[p];
    if (!(isPosBig(val) && val !== _0n3))
      throw new Error(`CURVE.${p} must be positive bigint`);
  }
  const Fp2 = createField(CURVE.p, curveOpts.Fp, FpFnLE);
  const Fn = createField(CURVE.n, curveOpts.Fn, FpFnLE);
  const _b = type === "weierstrass" ? "b" : "d";
  const params = ["Gx", "Gy", "a", _b];
  for (const p of params) {
    if (!Fp2.isValid(CURVE[p]))
      throw new Error(`CURVE.${p} must be valid field element of CURVE.Fp`);
  }
  CURVE = Object.freeze(Object.assign({}, CURVE));
  return { CURVE, Fp: Fp2, Fn };
}
function createKeygen(randomSecretKey, getPublicKey) {
  return function keygen(seed) {
    const secretKey = randomSecretKey(seed);
    return { secretKey, publicKey: getPublicKey(secretKey) };
  };
}

// ../../agentspaces-typescript/node_modules/@noble/curves/abstract/edwards.js
var _0n4 = /* @__PURE__ */ BigInt(0);
var _1n4 = /* @__PURE__ */ BigInt(1);
var _2n2 = /* @__PURE__ */ BigInt(2);
var _4n3 = /* @__PURE__ */ BigInt(4);
var _8n2 = /* @__PURE__ */ BigInt(8);
function isEdValidXY(Fp2, CURVE, x, y) {
  const x2 = Fp2.sqr(x);
  const y2 = Fp2.sqr(y);
  const left = Fp2.add(Fp2.mul(CURVE.a, x2), y2);
  const right = Fp2.add(Fp2.ONE, Fp2.mul(CURVE.d, Fp2.mul(x2, y2)));
  return Fp2.eql(left, right);
}
function edwards(params, extraOpts = {}) {
  validateObject(extraOpts, {}, {}, "extraOpts");
  const opts = extraOpts;
  const validated = createCurveFields("edwards", params, opts, opts.FpFnLE);
  const { Fp: Fp2, Fn } = validated;
  let CURVE = validated.CURVE;
  const { h: cofactor } = CURVE;
  if (FpLegendre(Fp2, CURVE.a) !== 1)
    throw new Error("edwards: CURVE.a must be a square in Fp for complete addition formulas");
  if (FpLegendre(Fp2, CURVE.d) !== -1)
    throw new Error("edwards: CURVE.d must be a non-square in Fp for complete addition formulas");
  validateObject(opts, {}, { uvRatio: "function", randomBytes: "function" });
  const randomBytes4 = opts.randomBytes === void 0 ? randomBytes3 : opts.randomBytes;
  const MASK = _2n2 << BigInt(Fp2.BYTES * 8) - _1n4;
  function isOdd(n) {
    if (!Fp2.isOdd)
      throw new Error("Field does not have .isOdd()");
    return Fp2.isOdd(n);
  }
  const uvRatio2 = opts.uvRatio === void 0 ? (u, v) => {
    try {
      return { isValid: true, value: Fp2.sqrt(Fp2.div(u, v)) };
    } catch (e) {
      return { isValid: false, value: _0n4 };
    }
  } : opts.uvRatio;
  if (!isEdValidXY(Fp2, CURVE, CURVE.Gx, CURVE.Gy))
    throw new Error("bad curve params: generator point");
  const mulA = Fp2.eql(CURVE.a, Fp2.neg(Fp2.ONE)) ? (x) => Fp2.neg(x) : Fp2.eql(CURVE.a, Fp2.ONE) ? (x) => x : (x) => Fp2.mul(CURVE.a, x);
  function acoord(title, n, banZero = false) {
    const min = banZero ? _1n4 : _0n4;
    aInRange("coordinate " + title, n, min, MASK);
    return n;
  }
  function aedpoint(other) {
    if (!(other instanceof Point))
      throw new Error("EdwardsPoint expected");
  }
  class Point {
    static BASE = new Point(CURVE.Gx, CURVE.Gy, Fp2.ONE, Fp2.mul(CURVE.Gx, CURVE.Gy));
    static ZERO = new Point(Fp2.ZERO, Fp2.ONE, Fp2.ONE, Fp2.ZERO);
    static Fp = Fp2;
    static Fn = Fn;
    X;
    Y;
    Z;
    T;
    constructor(X, Y, Z, T) {
      this.X = acoord("x", X);
      this.Y = acoord("y", Y);
      this.Z = acoord("z", Z, true);
      this.T = acoord("t", T);
      Object.freeze(this);
    }
    static CURVE() {
      return CURVE;
    }
    /**
     * Create one extended Edwards point from affine coordinates.
     * Does NOT validate that the point is on-curve or torsion-free.
     * Use `.assertValidity()` on adversarial inputs.
     */
    static fromAffine(p) {
      if (p instanceof Point)
        throw new Error("extended point not allowed");
      const { x, y } = p || {};
      acoord("x", x);
      acoord("y", y);
      return new Point(x, y, Fp2.ONE, Fp2.mul(x, y));
    }
    // Uses algo from RFC8032 5.1.3.
    static fromBytes(bytes, zip215 = false) {
      const len = Fp2.BYTES;
      const { a, d } = CURVE;
      bytes = copyBytes(abytes2(bytes, len, "point"));
      abool(zip215, "zip215");
      const normed = copyBytes(bytes);
      const lastByte = bytes[len - 1];
      normed[len - 1] = lastByte & ~128;
      const y = bytesToNumberLE(normed);
      const max = zip215 ? MASK : Fp2.ORDER;
      aInRange("point.y", y, _0n4, max);
      const y2 = Fp2.sqr(y);
      const u = Fp2.sub(y2, Fp2.ONE);
      const v = Fp2.sub(Fp2.mulN(d, y2), a);
      let { isValid, value: x } = uvRatio2(u, v);
      if (!isValid)
        throw new Error("bad point: invalid y coordinate");
      const isXOdd = isOdd(x);
      const isLastByteOdd = (lastByte & 128) !== 0;
      if (!zip215 && Fp2.is0(x) && isLastByteOdd)
        throw new Error("bad point: x=0 and x_0=1");
      if (isLastByteOdd !== isXOdd)
        x = Fp2.neg(x);
      return Point.fromAffine({ x, y });
    }
    static fromHex(hex2, zip215 = false) {
      return Point.fromBytes(hexToBytes2(hex2), zip215);
    }
    get x() {
      return this.toAffine().x;
    }
    get y() {
      return this.toAffine().y;
    }
    precompute(windowSize = 6, isLazy = true) {
      wnaf.setWindowSize(this, windowSize);
      if (!isLazy)
        this.multiply(_2n2);
      return this;
    }
    // Useful in fromAffine() - not for fromBytes(), which always created valid points.
    assertValidity() {
      const p = this;
      const { a, d } = CURVE;
      if (p.is0())
        throw new Error("bad point: ZERO");
      const { X, Y, Z, T } = p;
      const X2 = Fp2.sqr(X);
      const Y2 = Fp2.sqr(Y);
      const Z2 = Fp2.sqr(Z);
      const Z4 = Fp2.sqr(Z2);
      const aX2 = Fp2.mul(X2, a);
      const left = Fp2.mul(Fp2.add(aX2, Y2), Z2);
      const right = Fp2.add(Z4, Fp2.mul(d, Fp2.mul(X2, Y2)));
      if (!Fp2.eql(left, right))
        throw new Error("bad point: equation left != right (1)");
      const XY = Fp2.mul(X, Y);
      const ZT = Fp2.mul(Z, T);
      if (!Fp2.eql(XY, ZT))
        throw new Error("bad point: equation left != right (2)");
    }
    // Compare one point to another.
    equals(other) {
      aedpoint(other);
      const { X: X1, Y: Y1, Z: Z1 } = this;
      const { X: X2, Y: Y2, Z: Z2 } = other;
      const X1Z2 = Fp2.mul(X1, Z2);
      const X2Z1 = Fp2.mul(X2, Z1);
      const Y1Z2 = Fp2.mul(Y1, Z2);
      const Y2Z1 = Fp2.mul(Y2, Z1);
      return Fp2.eql(X1Z2, X2Z1) && Fp2.eql(Y1Z2, Y2Z1);
    }
    is0() {
      return this.equals(Point.ZERO);
    }
    negate() {
      return new Point(Fp2.neg(this.X), this.Y, this.Z, Fp2.neg(this.T));
    }
    // Fast algo for doubling Extended Point.
    // https://hyperelliptic.org/EFD/g1p/auto-twisted-extended.html#doubling-dbl-2008-hwcd
    // Cost: 4M + 4S + 1*a + 6add + 1*2.
    double() {
      const { X: X1, Y: Y1, Z: Z1 } = this;
      const A = Fp2.sqr(X1);
      const B = Fp2.sqr(Y1);
      const C = Fp2.mul(Fp2.sqr(Z1), _2n2);
      const D = mulA(A);
      const x1y1 = Fp2.addN(X1, Y1);
      const E = Fp2.sub(Fp2.subN(Fp2.sqr(x1y1), A), B);
      const G = Fp2.addN(D, B);
      const F = Fp2.subN(G, C);
      const H = Fp2.subN(D, B);
      const X3 = Fp2.mul(E, F);
      const Y3 = Fp2.mul(G, H);
      const T3 = Fp2.mul(E, H);
      const Z3 = Fp2.mul(F, G);
      return new Point(X3, Y3, Z3, T3);
    }
    // Fast algo for adding 2 Extended Points.
    // https://hyperelliptic.org/EFD/g1p/auto-twisted-extended.html#addition-add-2008-hwcd
    // Cost: 9M + 1*a + 1*d + 7add.
    add(other) {
      aedpoint(other);
      const { d } = CURVE;
      const { X: X1, Y: Y1, Z: Z1, T: T1 } = this;
      const { X: X2, Y: Y2, Z: Z2, T: T2 } = other;
      const A = Fp2.mul(X1, X2);
      const B = Fp2.mul(Y1, Y2);
      const C = Fp2.mul(Fp2.mulN(T1, d), T2);
      const D = Fp2.mul(Z1, Z2);
      const E = Fp2.sub(Fp2.subN(Fp2.mulN(Fp2.addN(X1, Y1), Fp2.addN(X2, Y2)), A), B);
      const F = Fp2.subN(D, C);
      const G = Fp2.addN(D, C);
      const H = Fp2.sub(B, mulA(A));
      const X3 = Fp2.mul(E, F);
      const Y3 = Fp2.mul(G, H);
      const T3 = Fp2.mul(E, H);
      const Z3 = Fp2.mul(F, G);
      return new Point(X3, Y3, Z3, T3);
    }
    subtract(other) {
      aedpoint(other);
      return this.add(other.negate());
    }
    // Constant-time multiplication.
    multiply(scalar) {
      if (!Fn.isValidNot0(scalar))
        throw new RangeError("invalid scalar: expected 1 <= sc < curve.n");
      const { p, f } = wnaf.mulSecret(this, scalar, cofactor, normalize);
      return normalize([p, f])[0];
    }
    // Non-constant-time multiplication. Uses double-and-add algorithm.
    // It's faster, but should only be used when you don't care about
    // an exposed private key e.g. sig verification.
    // Keeps the same subgroup-scalar contract: 0 is allowed for public-scalar callers, but
    // n and larger values are rejected instead of being reduced mod n to the identity point.
    multiplyUnsafe(scalar) {
      if (!Fn.isValid(scalar))
        throw new RangeError("invalid scalar: expected 0 <= sc < curve.n");
      if (scalar === _0n4)
        return Point.ZERO;
      if (this.is0() || scalar === _1n4)
        return this;
      return wnaf.mulUnsafe(this, scalar, normalize);
    }
    // Checks if point is of small order.
    // If you add something to small order point, you will have "dirty"
    // point with torsion component.
    // Clears cofactor and checks if the result is 0.
    isSmallOrder() {
      return this.clearCofactor().is0();
    }
    // Multiplies point by curve order and checks if the result is 0.
    // Returns `false` is the point is dirty.
    isTorsionFree() {
      return wnaf.mulUnsafe(this, CURVE.n).is0();
    }
    // Converts Extended point to default (x, y) coordinates.
    // Can accept precomputed Z^-1 - for example, from invertBatch.
    toAffine(invertedZ) {
      const p = this;
      let iz = invertedZ;
      if (iz != null && typeof iz !== "bigint")
        throw new TypeError('"invertedZ" expected bigint, got type=' + typeof iz);
      const { X, Y, Z } = p;
      const is0 = p.is0();
      if (iz == null)
        iz = is0 ? Fp2.create(_8n2) : Fp2.inv(Z);
      const x = Fp2.mul(X, iz);
      const y = Fp2.mul(Y, iz);
      const zz = Fp2.mul(Z, iz);
      if (is0)
        return { x: Fp2.ZERO, y: Fp2.ONE };
      if (!Fp2.eql(zz, Fp2.ONE))
        throw new Error("invZ was invalid");
      return { x, y };
    }
    clearCofactor() {
      if (cofactor === _1n4)
        return this;
      if (cofactor === _2n2)
        return this.double();
      if (cofactor === _4n3)
        return this.double().double();
      if (cofactor === _8n2)
        return this.double().double().double();
      return this.multiplyUnsafe(cofactor);
    }
    toBytes() {
      const { x, y } = this.toAffine();
      const bytes = Fp2.toBytes(y);
      bytes[bytes.length - 1] |= isOdd(x) ? 128 : 0;
      return bytes;
    }
    toHex() {
      return bytesToHex2(this.toBytes());
    }
    toString() {
      return `<Point ${this.is0() ? "ZERO" : this.toHex()}>`;
    }
  }
  const normalize = (points) => normalizeZ(Point, points);
  const wnaf = new ScalarMultiplier(Point, randomBytes4);
  if (wnaf.bits >= 6)
    Point.BASE.precompute(6);
  Object.freeze(Point.prototype);
  Object.freeze(Point);
  return Point;
}
function eddsa(Point, cHash, eddsaOpts = {}) {
  validatePointCons(Point);
  if (typeof cHash !== "function")
    throw new Error('"hash" function param is required');
  const hash = cHash;
  const opts = eddsaOpts;
  validateObject(opts, {}, {
    adjustScalarBytes: "function",
    randomBytes: "function",
    domain: "function",
    prehash: "function",
    zip215: "boolean",
    mapToCurve: "function",
    toMontgomery: "function",
    toMontgomerySecret: "function"
  });
  const { prehash } = opts;
  const { BASE, Fp: Fp2, Fn } = Point;
  const outputLen = hash.outputLen;
  const expectedLen = 2 * Fp2.BYTES;
  if (outputLen !== void 0) {
    asafenumber(outputLen, "hash.outputLen");
    if (outputLen !== expectedLen)
      throw new Error(`hash.outputLen must be ${expectedLen}, got ${outputLen}`);
  }
  const randomBytes4 = opts.randomBytes === void 0 ? randomBytes3 : opts.randomBytes;
  const toMontgomery2 = opts.toMontgomery;
  const toMontgomerySecret2 = opts.toMontgomerySecret;
  const adjustScalarBytes2 = opts.adjustScalarBytes === void 0 ? (bytes) => bytes : opts.adjustScalarBytes;
  const domain = opts.domain === void 0 ? (data, ctx, phflag) => {
    abool(phflag, "phflag");
    if (ctx.length || phflag)
      throw new Error("Contexts/pre-hash are not supported");
    return data;
  } : opts.domain;
  function modN_LE(hash2) {
    return Fn.create(bytesToNumberLE(hash2));
  }
  function getPrivateScalar(key) {
    const len = lengths.secretKey;
    abytes2(key, lengths.secretKey, "secretKey");
    const hashed = abytes2(hash(key), 2 * len, "hashedSecretKey");
    const head2 = adjustScalarBytes2(hashed.slice(0, len));
    const prefix = hashed.slice(len, 2 * len);
    const scalar = modN_LE(head2);
    return { head: head2, prefix, scalar };
  }
  function getExtendedPublicKey(secretKey) {
    const { head: head2, prefix, scalar } = getPrivateScalar(secretKey);
    const point = BASE.multiply(scalar);
    const pointBytes = point.toBytes();
    return { head: head2, prefix, scalar, point, pointBytes };
  }
  function getPublicKey(secretKey) {
    return getExtendedPublicKey(secretKey).pointBytes;
  }
  function hashDomainToScalar(context = Uint8Array.of(), ...msgs) {
    const msg = concatBytes2(...msgs);
    return modN_LE(hash(domain(msg, abytes2(context, void 0, "context"), !!prehash)));
  }
  function sign(msg, secretKey, options = {}) {
    validateObject(options, {}, {}, "options");
    msg = copyBytes(abytes2(msg, void 0, "message"));
    if (prehash)
      msg = prehash(msg);
    const { prefix, scalar, pointBytes } = getExtendedPublicKey(secretKey);
    const r = hashDomainToScalar(options.context, prefix, msg);
    const R = BASE.multiply(r).toBytes();
    const k = hashDomainToScalar(options.context, R, pointBytes, msg);
    const s = Fn.create(r + k * scalar);
    if (!Fn.isValid(s))
      throw new Error("sign failed: invalid s");
    const rs = concatBytes2(R, Fn.toBytes(s));
    return abytes2(rs, lengths.signature, "result");
  }
  const verifyOpts = {
    zip215: opts.zip215
  };
  function verify(sig, msg, publicKey, options = verifyOpts) {
    validateObject(options);
    const { context } = options;
    const zip215 = options.zip215 === void 0 ? !!verifyOpts.zip215 : options.zip215;
    const len = lengths.signature;
    sig = abytes2(sig, len, "signature");
    msg = abytes2(msg, void 0, "message");
    publicKey = abytes2(publicKey, lengths.publicKey, "publicKey");
    if (zip215 !== void 0)
      abool(zip215, "zip215");
    if (prehash)
      msg = prehash(msg);
    const mid = len / 2;
    const r = sig.subarray(0, mid);
    const s = bytesToNumberLE(sig.subarray(mid, len));
    let A, R, SB;
    try {
      A = Point.fromBytes(publicKey, zip215);
      R = Point.fromBytes(r, zip215);
      SB = BASE.multiplyUnsafe(s);
    } catch (error) {
      return false;
    }
    if (!zip215 && A.isSmallOrder())
      return false;
    const k = hashDomainToScalar(context, r, publicKey, msg);
    const RkA = R.add(A.multiplyUnsafe(k));
    return RkA.subtract(SB).clearCofactor().is0();
  }
  const _size = Fp2.BYTES;
  const lengths = {
    secretKey: _size,
    publicKey: _size,
    signature: 2 * _size,
    seed: _size
  };
  function randomSecretKey(seed) {
    seed = seed === void 0 ? randomBytes4(lengths.seed) : seed;
    return abytes2(seed, lengths.seed, "seed");
  }
  function isValidSecretKey(key) {
    return isBytes2(key) && key.length === lengths.secretKey;
  }
  function isValidPublicKey(key, zip215) {
    try {
      return !!Point.fromBytes(key, zip215 === void 0 ? verifyOpts.zip215 : zip215);
    } catch (error) {
      return false;
    }
  }
  const utils = {
    getExtendedPublicKey,
    randomSecretKey,
    isValidSecretKey,
    isValidPublicKey,
    /** Converts an Edwards public key to a companion Montgomery public key. */
    toMontgomery(publicKey) {
      if (toMontgomery2 === void 0)
        throw new Error("Montgomery conversion is not supported for this curve");
      return toMontgomery2(Point.fromBytes(publicKey));
    },
    toMontgomerySecret(secretKey) {
      if (toMontgomerySecret2 === void 0)
        throw new Error("Montgomery conversion is not supported for this curve");
      return toMontgomerySecret2(secretKey);
    }
  };
  Object.freeze(lengths);
  Object.freeze(utils);
  return Object.freeze({
    keygen: createKeygen(randomSecretKey, getPublicKey),
    getPublicKey,
    sign,
    verify,
    utils,
    Point,
    lengths
  });
}

// ../../agentspaces-typescript/node_modules/@noble/curves/abstract/montgomery.js
var _0n5 = /* @__PURE__ */ BigInt(0);
var _1n5 = /* @__PURE__ */ BigInt(1);
var _2n3 = /* @__PURE__ */ BigInt(2);
function cmask(P, swap) {
  return P + swap - (swap >> _1n5 << _1n5);
}
function cswap(P) {
  const offset = BigInt(6) * P;
  return (mask, x_2, x_3) => {
    const sum = x_2 + x_3;
    const d = offset + x_3 - x_2;
    const a = (d * mask + x_2) % P;
    return { x_2: a, x_3: sum - a };
  };
}
function validateOpts(curve) {
  validateObject(curve, {
    P: "bigint",
    type: "string",
    adjustScalarBytes: "function",
    powPminus2: "function"
  }, {
    randomBytes: "function",
    scalarMultBase: "function"
  });
  return Object.freeze({ ...curve });
}
function montgomery(curveDef) {
  const CURVE = validateOpts(curveDef);
  const { P, type, adjustScalarBytes: adjustScalarBytes2, powPminus2, randomBytes: rand } = CURVE;
  const mulBaseHook = CURVE.scalarMultBase;
  const is25519 = type === "x25519";
  if (!is25519 && type !== "x448")
    throw new Error("invalid type");
  const randomBytes_ = rand === void 0 ? randomBytes3 : rand;
  const montgomeryBits = is25519 ? 255 : 448;
  const swap = cswap(P);
  const fieldLen = is25519 ? 32 : 56;
  const Gu = is25519 ? BigInt(9) : BigInt(5);
  const a24 = is25519 ? BigInt(121665) : BigInt(39081);
  const minScalar = is25519 ? _2n3 ** BigInt(254) : _2n3 ** BigInt(447);
  const maxAdded = is25519 ? BigInt(8) * (_2n3 ** BigInt(251) - _1n5) : BigInt(4) * (_2n3 ** BigInt(445) - _1n5);
  const maxScalar = minScalar + maxAdded + _1n5;
  const modP = (n) => mod(n, P);
  const GuBytes = encodeU(Gu);
  function encodeU(u) {
    return numberToBytesLE(modP(u), fieldLen);
  }
  function decodeU(u) {
    const _u = copyBytes(abytes2(u, fieldLen, "uCoordinate"));
    if (is25519)
      _u[31] &= 127;
    return modP(bytesToNumberLE(_u));
  }
  function decodeScalar(scalar) {
    return bytesToNumberLE(adjustScalarBytes2(copyBytes(abytes2(scalar, fieldLen, "scalar"))));
  }
  const lowOrderU = new Set(is25519 ? [
    _0n5,
    _1n5,
    P - _1n5,
    BigInt("325606250916557431795983626356110631294008115727848805560023387167927233504"),
    BigInt("39382357235489614581723060781553021112529911719440698176882885853963445705823")
  ] : [_0n5, _1n5, P - _1n5]);
  function scalarMult(scalar, u) {
    const pointU = decodeU(u);
    if (lowOrderU.has(pointU))
      throw new Error("invalid private or public key received");
    const pu = montgomeryLadder(pointU, decodeScalar(scalar));
    if (pu === _0n5)
      throw new Error("invalid private or public key received");
    return encodeU(pu);
  }
  function scalarMultBase(scalar) {
    if (mulBaseHook === void 0)
      return scalarMult(scalar, GuBytes);
    const k = decodeScalar(scalar);
    aInRange("scalar", k, minScalar, maxScalar);
    const pu = modP(mulBaseHook(k));
    if (pu === _0n5)
      throw new Error("invalid private or public key received");
    return encodeU(pu);
  }
  const getPublicKey = scalarMultBase;
  const getSharedSecret = scalarMult;
  function montgomeryLadder(u, scalar) {
    aInRange("u", u, _0n5, P);
    aInRange("scalar", scalar, minScalar, maxScalar);
    const k = scalar;
    const x_1 = u;
    let x_2 = _1n5;
    let z_2 = _0n5;
    let x_3 = u;
    let z_3 = _1n5;
    const kx = k ^ k >> _1n5;
    for (let t = BigInt(montgomeryBits - 1); t >= _0n5; t--) {
      const mask2 = cmask(P, kx >> t);
      ({ x_2, x_3 } = swap(mask2, x_2, x_3));
      ({ x_2: z_2, x_3: z_3 } = swap(mask2, z_2, z_3));
      const A = x_2 + z_2;
      const AA = modP(A * A);
      const B = x_2 - z_2;
      const BB = modP(B * B);
      const E = AA - BB;
      const C = x_3 + z_3;
      const D = x_3 - z_3;
      const DA = modP(D * A);
      const CB = modP(C * B);
      const dacb = DA + CB;
      const da_cb = DA - CB;
      x_3 = modP(dacb * dacb);
      z_3 = modP(x_1 * modP(da_cb * da_cb));
      x_2 = modP(AA * BB);
      z_2 = modP(E * (AA + modP(a24 * E)));
    }
    const mask = cmask(P, k);
    ({ x_2, x_3 } = swap(mask, x_2, x_3));
    ({ x_2: z_2, x_3: z_3 } = swap(mask, z_2, z_3));
    const z2 = powPminus2(z_2);
    return modP(x_2 * z2);
  }
  const lengths = {
    secretKey: fieldLen,
    publicKey: fieldLen,
    seed: fieldLen
  };
  const randomSecretKey = (seed) => {
    seed = seed === void 0 ? randomBytes_(fieldLen) : seed;
    abytes2(seed, lengths.seed, "seed");
    return seed;
  };
  const utils = { randomSecretKey };
  Object.freeze(lengths);
  Object.freeze(utils);
  return Object.freeze({
    keygen: createKeygen(randomSecretKey, getPublicKey),
    getSharedSecret,
    getPublicKey,
    scalarMult,
    scalarMultBase,
    utils,
    GuBytes: GuBytes.slice(),
    lengths
  });
}

// ../../agentspaces-typescript/node_modules/@noble/curves/ed25519.js
var _0n6 = /* @__PURE__ */ BigInt(0);
var _1n6 = /* @__PURE__ */ BigInt(1);
var _2n4 = /* @__PURE__ */ BigInt(2);
var _3n2 = /* @__PURE__ */ BigInt(3);
var _5n2 = /* @__PURE__ */ BigInt(5);
var _8n3 = /* @__PURE__ */ BigInt(8);
var ed25519_CURVE_p = /* @__PURE__ */ BigInt("0x7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffed");
var ed25519_CURVE = /* @__PURE__ */ (() => ({
  p: ed25519_CURVE_p,
  n: BigInt("0x1000000000000000000000000000000014def9dea2f79cd65812631a5cf5d3ed"),
  h: _8n3,
  a: BigInt("0x7fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffec"),
  d: BigInt("0x52036cee2b6ffe738cc740797779e89800700a4d4141d8ab75eb4dca135978a3"),
  Gx: BigInt("0x216936d3cd6e53fec0a4e231fdd6dc5c692cc7609525a7b2c9562d608f25d51a"),
  Gy: BigInt("0x6666666666666666666666666666666666666666666666666666666666666658")
}))();
function ed25519_pow_2_252_3(x) {
  const _10n = BigInt(10), _20n = BigInt(20), _40n = BigInt(40), _80n = BigInt(80);
  const P = ed25519_CURVE_p;
  const x2 = x * x % P;
  const b2 = x2 * x % P;
  const b4 = pow2(b2, _2n4, P) * b2 % P;
  const b5 = pow2(b4, _1n6, P) * x % P;
  const b10 = pow2(b5, _5n2, P) * b5 % P;
  const b20 = pow2(b10, _10n, P) * b10 % P;
  const b40 = pow2(b20, _20n, P) * b20 % P;
  const b80 = pow2(b40, _40n, P) * b40 % P;
  const b160 = pow2(b80, _80n, P) * b80 % P;
  const b240 = pow2(b160, _80n, P) * b80 % P;
  const b250 = pow2(b240, _10n, P) * b10 % P;
  const pow_p_5_8 = pow2(b250, _2n4, P) * x % P;
  return { pow_p_5_8, b2 };
}
function adjustScalarBytes(bytes) {
  bytes[0] &= 248;
  bytes[31] &= 127;
  bytes[31] |= 64;
  return bytes;
}
var ED25519_SQRT_M1 = /* @__PURE__ */ BigInt("19681161376707505956807079304988542015446066515923890162744021073123829784752");
function uvRatio(u, v) {
  const P = ed25519_CURVE_p;
  const v3 = mod(v * v * v, P);
  const v7 = mod(v3 * v3 * v, P);
  const pow3 = ed25519_pow_2_252_3(u * v7).pow_p_5_8;
  let x = mod(u * v3 * pow3, P);
  const vx2 = mod(v * x * x, P);
  const root1 = x;
  const root2 = mod(x * ED25519_SQRT_M1, P);
  const useRoot1 = vx2 === u;
  const useRoot2 = vx2 === mod(-u, P);
  const noRoot = vx2 === mod(-u * ED25519_SQRT_M1, P);
  if (useRoot1)
    x = root1;
  if (useRoot2 || noRoot)
    x = root2;
  if (isNegativeLE(x, P))
    x = mod(-x, P);
  return { isValid: useRoot1 || useRoot2, value: x };
}
var ed25519_Point = /* @__PURE__ */ edwards(ed25519_CURVE, { uvRatio });
var Fp = /* @__PURE__ */ (() => ed25519_Point.Fp)();
function toMontgomery(point) {
  const { y } = point;
  return Fp.toBytes(Fp.div(_1n6 + y, _1n6 - y));
}
function toMontgomerySecret(secretKey) {
  const size = ed25519_Point.Fp.BYTES;
  abytes(secretKey, size);
  return adjustScalarBytes(sha512(secretKey.subarray(0, size))).subarray(0, size);
}
function ed(opts) {
  return eddsa(ed25519_Point, sha512, Object.assign({ adjustScalarBytes, toMontgomery, toMontgomerySecret, zip215: true }, opts));
}
var ed25519 = /* @__PURE__ */ ed({});
var x25519 = /* @__PURE__ */ (() => {
  const P = ed25519_CURVE_p;
  const powPminus2 = (x) => {
    const { pow_p_5_8, b2 } = ed25519_pow_2_252_3(x);
    return mod(pow2(pow_p_5_8, _3n2, P) * b2, P);
  };
  return montgomery({
    P,
    type: "x25519",
    powPminus2,
    adjustScalarBytes,
    // ~3x faster fixed-base: [k]B on the birationally-equivalent Edwards curve using cached
    // base tables, mapped back via u = (1+y)/(1-y) = (Z+Y)/(Z-Y) with one Fermat inversion.
    // Same construction as libsodium's crypto_scalarmult_curve25519_base.
    scalarMultBase: (k) => {
      const kn = mod(k, ed25519_Point.Fn.ORDER);
      if (kn === _0n6)
        return _0n6;
      const p = ed25519_Point.BASE.multiply(kn);
      return mod((p.Z + p.Y) * powPminus2(mod(p.Z - p.Y, P)), P);
    }
  });
})();

// ../../agentspaces-typescript/node_modules/@noble/hashes/hmac.js
var _HMAC = class {
  oHash;
  iHash;
  blockLen;
  outputLen;
  canXOF = false;
  finished = false;
  destroyed = false;
  constructor(hash, key) {
    ahash(hash);
    abytes(key, void 0, "key");
    this.iHash = hash.create();
    if (typeof this.iHash.update !== "function")
      throw new Error("expected Hash instance");
    this.blockLen = this.iHash.blockLen;
    this.outputLen = this.iHash.outputLen;
    const blockLen = this.blockLen;
    const pad = new Uint8Array(blockLen);
    pad.set(key.length > blockLen ? hash.create().update(key).digest() : key);
    for (let i = 0; i < pad.length; i++)
      pad[i] ^= 54;
    this.iHash.update(pad);
    this.oHash = hash.create();
    for (let i = 0; i < pad.length; i++)
      pad[i] ^= 54 ^ 92;
    this.oHash.update(pad);
    clean(pad);
  }
  update(buf) {
    aexists(this);
    this.iHash.update(buf);
    return this;
  }
  digestInto(out) {
    aexists(this);
    aoutput(out, this);
    this.finished = true;
    const buf = out.subarray(0, this.outputLen);
    this.iHash.digestInto(buf);
    this.oHash.update(buf);
    this.oHash.digestInto(buf);
    this.destroy();
  }
  digest() {
    const out = new Uint8Array(this.oHash.outputLen);
    this.digestInto(out);
    return out;
  }
  _cloneInto(to) {
    to ||= Object.create(Object.getPrototypeOf(this), {});
    const { oHash, iHash, finished, destroyed, blockLen, outputLen, canXOF } = this;
    to = to;
    to.finished = finished;
    to.destroyed = destroyed;
    to.blockLen = blockLen;
    to.outputLen = outputLen;
    to.canXOF = canXOF;
    to.oHash = oHash._cloneInto(to.oHash);
    to.iHash = iHash._cloneInto(to.iHash);
    return to;
  }
  clone() {
    return this._cloneInto();
  }
  destroy() {
    this.destroyed = true;
    this.oHash.destroy();
    this.iHash.destroy();
  }
};
var hmac = /* @__PURE__ */ (() => {
  const hmac_ = ((hash, key, message) => new _HMAC(hash, key).update(message).digest());
  hmac_.create = (hash, key) => new _HMAC(hash, key);
  return hmac_;
})();

// ../../agentspaces-typescript/node_modules/@noble/hashes/hkdf.js
var HKDF_COUNTER = /* @__PURE__ */ Uint8Array.of(0);
var EMPTY_BUFFER = /* @__PURE__ */ Uint8Array.of();
function expand(hash, prk, info, length2 = 32, _recycled) {
  ahash(hash);
  anumber(length2, "length");
  abytes(prk, void 0, "prk");
  const olen = hash.outputLen;
  if (prk.length < olen)
    throw new Error('"prk" must be at least HashLen octets');
  if (length2 > 255 * olen)
    throw new Error("Length must be <= 255*HashLen");
  const blocks = Math.ceil(length2 / olen);
  if (info === void 0)
    info = EMPTY_BUFFER;
  else
    abytes(info, void 0, "info");
  if (!blocks) {
    if (_recycled)
      clean(prk);
    return new Uint8Array();
  }
  const okm = _recycled && blocks === 1 ? prk : new Uint8Array(blocks * olen);
  const { iHash, oHash } = hmac.create(hash, prk);
  const T = _recycled ? prk : new Uint8Array(olen);
  const worker = blocks > 1 ? _recycled?.iHash || hash.create() : void 0;
  for (let counter = 0; counter < blocks - 1; counter++) {
    HKDF_COUNTER[0] = counter + 1;
    const iWork = iHash._cloneInto(worker);
    if (counter)
      iWork.update(T);
    iWork.update(info).update(HKDF_COUNTER).digestInto(T);
    oHash._cloneInto(worker).update(T).digestInto(T);
    okm.set(T, olen * counter);
  }
  HKDF_COUNTER[0] = blocks;
  if (blocks > 1)
    iHash.update(T);
  iHash.update(info).update(HKDF_COUNTER).digestInto(T);
  oHash.update(T).digestInto(T);
  okm.set(T, olen * (blocks - 1));
  iHash.destroy();
  oHash.destroy();
  worker?.destroy();
  if (T !== okm)
    clean(T);
  clean(HKDF_COUNTER);
  if (length2 === okm.length)
    return okm;
  const res = okm.slice(0, length2);
  clean(okm);
  return res;
}
var hkdf = (hash, ikm, salt, info, length2) => {
  ahash(hash);
  if (salt === void 0)
    salt = new Uint8Array(hash.outputLen);
  const HMAC = hmac.create(hash, salt).update(ikm);
  return expand(hash, HMAC.digest(), info, length2, HMAC);
};

// ../../agentspaces-typescript/build/src/crypto.js
var nobleCrypto = {
  name: "noble",
  ed25519PublicKey: (seed) => ed25519.getPublicKey(seed),
  ed25519Sign: (seed, message) => ed25519.sign(message, seed),
  ed25519Verify(publicKey, message, signature) {
    try {
      return publicKey.length === 32 && signature.length === 64 && ed25519.verify(signature, message, publicKey, { zip215: false });
    } catch {
      return false;
    }
  },
  sha256: (data) => sha256(data),
  sha512: (data) => sha512(data),
  hmacSha256: (key, data) => hmac(sha256, key, data),
  hkdfSha256: (ikm, salt, info, length2) => hkdf(sha256, ikm, salt, info, length2),
  x25519PublicKey: (privateKey) => x25519.getPublicKey(privateKey),
  x25519: (privateKey, publicKey) => x25519.getSharedSecret(privateKey, publicKey),
  randomBytes
};
var installed = nobleCrypto;
function cryptoPort() {
  return installed;
}

// ../../agentspaces-typescript/build/src/wire.js
var WIRE_VERSION = 3;
var MAX_FRAME_BYTES = 8 * 1024 * 1024;
var MAX_CLAIM_EPOCH_JUMP = 1 << 20;
var MAX_CLAIM_HOLD_MILLIS = 24 * 60 * 60 * 1e3;
var MAX_HLC_SKEW_MILLIS = 10 * 60 * 1e3;
var MAX_CLAIM_PREDATES_ISSUE_MILLIS = MAX_HLC_SKEW_MILLIS;
var CLAIM_SETTLE_WINDOW_MILLIS = 200;
var LOGICAL_LIMIT = 65536;
var FAR_FUTURE_MARGIN_MILLIS = 5e3;
var FAR_FUTURE_HOSTILE_MILLIS = 60 * 60 * 1e3;
var PHYSICAL_MAX = (1n << 63n) - 1n;
var DECODED_LOGICAL_MAX = 2147483647;
var CANONICAL_DIGITS = /^(?:0|[1-9][0-9]*)$/;
var CANONICAL_NODE = /^[^:\u0000-\u001f\u007f\p{Cs}]+$/u;
var MAX_STAMP_UNITS = 3996;
var MAX_NODE_UNITS = MAX_STAMP_UNITS - 31;
function decodeHlc(stamp) {
  if (typeof stamp !== "string" || stamp.length > MAX_STAMP_UNITS) {
    return null;
  }
  const first = stamp.indexOf(":");
  const second = first < 0 ? -1 : stamp.indexOf(":", first + 1);
  if (second < 0) {
    return null;
  }
  const physicalText = stamp.slice(0, first);
  const logicalText = stamp.slice(first + 1, second);
  const node = stamp.slice(second + 1);
  if (!CANONICAL_DIGITS.test(physicalText) || !CANONICAL_DIGITS.test(logicalText) || !CANONICAL_NODE.test(node)) {
    return null;
  }
  if (physicalText.length > 19 || logicalText.length > 10) {
    return null;
  }
  const physical = BigInt(physicalText);
  const logical = Number(logicalText);
  if (physical > PHYSICAL_MAX || logical > DECODED_LOGICAL_MAX) {
    return null;
  }
  return { physical, logical, node };
}
function parseHlc(stamp) {
  const decoded = decodeHlc(stamp);
  return decoded === null || decoded.logical > LOGICAL_LIMIT ? null : decoded;
}
var MAX_FRAME_AGE_MILLIS = 5 * 60 * 1e3;
var FRAME_FILTER_CAPACITY = 4096;
var FrameFilter = class {
  capacity;
  seen = /* @__PURE__ */ new Set();
  stale = 0;
  /** Far-future frames past the margin (ASF-020): Java strikes their senders. */
  framesFarFuture = 0;
  /** Far-future frames inside FAR_FUTURE_MARGIN_MILLIS: Java strikes nobody for them. */
  framesFarFutureSkewed = 0;
  replayed = 0;
  /** Frames whose stamp decodes with a counter above LOGICAL_LIMIT. */
  framesLogicalRefused = 0;
  /** Frames whose stamp does not decode at all (HLC round four, 2026-11-08). */
  framesUndecodable = 0;
  constructor(capacity = FRAME_FILTER_CAPACITY) {
    this.capacity = capacity;
  }
  admit(env, nowMillis) {
    const stamp = decodeHlc(env["stamp"]);
    if (stamp === null) {
      this.framesUndecodable += 1;
      return false;
    }
    const now = BigInt(Math.trunc(nowMillis));
    if (now - stamp.physical > BigInt(MAX_FRAME_AGE_MILLIS)) {
      this.stale += 1;
      return false;
    }
    const key = `${String(env["from"])}|${String(env["stamp"])}`;
    if (this.seen.has(key)) {
      this.replayed += 1;
      return false;
    }
    this.seen.add(key);
    if (this.seen.size > this.capacity) {
      const eldest = this.seen.values().next().value;
      if (eldest !== void 0) {
        this.seen.delete(eldest);
      }
    }
    const lead = stamp.physical - now - BigInt(MAX_HLC_SKEW_MILLIS);
    if (lead > 0n) {
      if (lead <= BigInt(FAR_FUTURE_MARGIN_MILLIS)) {
        this.framesFarFutureSkewed += 1;
      } else {
        this.framesFarFuture += 1;
      }
      return false;
    }
    if (stamp.logical > LOGICAL_LIMIT) {
      this.framesLogicalRefused += 1;
      return false;
    }
    return true;
  }
};
var hlcState = /* @__PURE__ */ new Map();
function clockOf(node) {
  if (!CANONICAL_NODE.test(node)) {
    throw new Error(`not an HLC node (empty, a colon, a control character, or a lone surrogate): ${JSON.stringify(node)}`);
  }
  if (node.length > MAX_NODE_UNITS) {
    throw new Error(`an HLC node holds at most ${MAX_NODE_UNITS} UTF-16 units: ${node.length}`);
  }
  return hlcState.get(node) ?? [0, -1];
}
function hlcNow(node, nowMillis) {
  const wall = nowMillis ?? Date.now();
  let [physical, logical] = clockOf(node);
  if (wall > physical) {
    physical = wall;
    logical = 0;
  } else if (logical < LOGICAL_LIMIT) {
    logical += 1;
  } else {
    physical += 1;
    logical = 0;
  }
  hlcState.set(node, [physical, logical]);
  return `${physical}:${logical}:${node}`;
}
function hlcPhysical(stamp) {
  return Number(requireHlc(stamp).physical);
}
function decodedPhysical(stamp) {
  const decoded = decodeHlc(stamp);
  return decoded === null ? null : Number(decoded.physical);
}
function requireHlc(stamp) {
  const parsed = parseHlc(stamp);
  if (parsed === null) {
    throw new Error(`not an acceptable HLC stamp: ${String(stamp)}`);
  }
  return parsed;
}
function hlcObserve(node, stamp, nowMillis) {
  const [currentPhysical, currentLogical] = clockOf(node);
  const parsed = parseHlc(stamp);
  if (parsed === null) {
    return;
  }
  const cap = BigInt(Math.trunc(nowMillis ?? Date.now()) + MAX_HLC_SKEW_MILLIS - 1);
  const physical = Number(parsed.physical < cap ? parsed.physical : cap);
  const logical = parsed.logical;
  if (physical > currentPhysical || physical === currentPhysical && logical > currentLogical) {
    hlcState.set(node, [physical, logical]);
  }
}
function compareHlc(a, b) {
  const pa = decodeHlc(a);
  const pb = decodeHlc(b);
  if (pa === null || pb === null) {
    if (pa !== null || pb !== null) {
      return pa === null ? -1 : 1;
    }
    const sa = String(a), sb = String(b);
    return sa < sb ? -1 : sa > sb ? 1 : 0;
  }
  return compareParsed(pa, pb);
}
function compareParsed(a, b) {
  if (a.physical !== b.physical) {
    return a.physical < b.physical ? -1 : 1;
  }
  if (a.logical !== b.logical) {
    return a.logical - b.logical;
  }
  return a.node < b.node ? -1 : a.node > b.node ? 1 : 0;
}
function envelope(group, kind, sender, stamp, body, to = null) {
  return { ver: WIRE_VERSION, group, kind, from: sender, to, stamp, body };
}
function groupAdWantEnvelope(group, sender, stamp, to = null) {
  return envelope(group, "GROUP_AD_WANT", sender, stamp, new Uint8Array(), to);
}
function relayFrameBody(target, frame, path = null, hop = null) {
  if (path === null) {
    return dumps({ target, frame });
  }
  return dumps({ target, frame, path: [...path], hop: hop ?? 0 });
}
var RELAY_SIGNAL_CAPABILITY = "aspace:cap/relay-signal";
function relaySignalBody(target, failedHop, reason = "unreachable") {
  return dumps({
    capability: RELAY_SIGNAL_CAPABILITY,
    payload: dumps({ target, failedHop, reason })
  });
}
var INLINE_PAYLOAD_LIMIT = 64 * 1024;
function blockWantBody(cid) {
  return dumps({ cid });
}
function blockBody(cid, bytes) {
  return dumps({ cid, bytes });
}
function encodeFrame(env, identity) {
  const canonical = dumps(env);
  return dumps({
    envelope: env,
    senderPublicKey: identity.publicRaw,
    signature: identity.sign(canonical)
  });
}
function decodeFrame(frame) {
  const decoded = decodeFrameDetailed(frame, {});
  return decoded === null ? null : decoded.env;
}
function decodeFrameDetailed(frame, channel) {
  const verified = verifyFrame(frame, channel);
  if (verified === null) {
    return null;
  }
  const body = decodeBody(verified.env);
  return body === null ? null : { ...verified, body };
}
function verifyFrame(frame, channel) {
  let decoded;
  try {
    decoded = loads(frame);
  } catch {
    return null;
  }
  const arrived = decoded;
  if (typeof decoded !== "object" || decoded === null || Array.isArray(decoded) || decoded instanceof Uint8Array || decoded instanceof CborDouble || typeof arrived["envelope"] !== "object" || arrived["envelope"] === null || arrived["envelope"]["ver"] !== WIRE_VERSION) {
    return null;
  }
  let signed;
  try {
    signed = conform(decoded, SIGNED_FRAME);
  } catch {
    return null;
  }
  const envelopeBytes = dumps(signed["envelope"]);
  if (!equals(dumps(signed), frame)) {
    return null;
  }
  const env = signed["envelope"];
  const key = signed["senderPublicKey"];
  const signature = signed["signature"];
  const kind = env["kind"];
  const hello = kind === "SESSION_HELLO" || kind === "CHANNEL_HELLO";
  if (key === null && signature === null) {
    const attested = channel.attestedPeer ?? null;
    return !hello && attested !== null && attested === env["from"] ? { env, auth: "ATTESTED" } : null;
  }
  if (key === null && signature instanceof Uint8Array) {
    const session = channel.session ?? null;
    if (hello || session === null || signature.length !== 32 || session.peer !== env["from"]) {
      return null;
    }
    const expected = cryptoPort().hmacSha256(session.key, envelopeBytes);
    return equals(expected, signature) ? { env, auth: "SESSION" } : null;
  }
  if (!(key instanceof Uint8Array) || key.length !== 32 || !(signature instanceof Uint8Array)) {
    return null;
  }
  if (deriveId(key) !== env["from"] || !Identity.verify(key, envelopeBytes, signature)) {
    return null;
  }
  return { env, auth: "SIGNED" };
}
function decodeBody(env) {
  const schema2 = BODIES.get(String(env["kind"]));
  if (schema2 === void 0) {
    return {};
  }
  return readRecord(env["body"], schema2);
}
function pingBody(nonce) {
  return dumps({ nonce });
}
function ackBody(nonce) {
  return dumps({ nonce, onBehalf: null });
}
function rumorBody(streamId, itemId, hops, payload) {
  return dumps({ streamId, itemId, hopsRemaining: hops, payload });
}
function channelHelloBody(acceptsBare, attestedRemote) {
  return dumps({ acceptsBare, attestedRemote });
}
function digestBody(digests) {
  return dumps({ digests: canonicalMap(digests) });
}
function digestRecord(fields) {
  const value = { digests: fields.digests ?? null };
  for (const key of ["hashes", "want", "tree", "ids", "budget", "sketch"]) {
    const field = fields[key];
    if (field !== null && field !== void 0) {
      value[key] = field;
    }
  }
  return dumps(conform(value, DIGEST));
}
function pullRespBody(deltas, remainder = null) {
  const value = { deltas };
  if (remainder !== null) {
    value["remainder"] = remainder;
  }
  return dumps(conform(value, PULL_RESP));
}
function probeBody(kind, nonce, root, hashes, onBehalf = null) {
  const value = kind === "PING" ? { nonce } : { nonce, onBehalf };
  if (root !== null) {
    value["root"] = root;
  }
  if (hashes !== null) {
    value["hashes"] = hashes;
  }
  return dumps(conform(value, kind === "PING" ? PING : ACK));
}
function peerAdvertisement(group, identity, issuedIso, ttlIso = "PT10M", resourceHints = {}) {
  return {
    id: `aspace://${group}/peer/${identity.peerId}`,
    issuer: identity.peerId,
    group,
    issued: issuedIso,
    ttl: ttlIso,
    endpoints: [],
    roles: [],
    resourceHints: canonicalMap(resourceHints)
  };
}
function signedPeerAd(ad, identity) {
  const adBytes = dumps(conform(ad, PEER_ADVERTISEMENT));
  return dumps({
    adBytes,
    publicKey: identity.publicRaw,
    signature: identity.sign(adBytes)
  });
}
var CARD_SPILL_THRESHOLD_BYTES = 65536;
var CARD_SPILL_WARN_BYTES = 57344;
var CARD_SPILL_PIECE_SIZE = 65536;
var CARD_SPILL_MAX_FETCH_BYTES = 16777216;
var CARD_SPILL_MAX_SIZE = Number.MAX_SAFE_INTEGER;
function appCardForView(card, gateOpen) {
  if (card["spill"] !== void 0) {
    throw new Error("the gate applies to a full card; a stub exists only behind an open gate");
  }
  if (gateOpen) {
    return card;
  }
  const out = { ...card };
  delete out["origin"];
  delete out["formats"];
  if (out["host"]?.["signOn"] === "idp") {
    delete out["host"];
  }
  return out;
}
function spillKindOf(card) {
  if ("shape" in card) {
    return "AppCard";
  }
  if ("agent" in card) {
    return "AgentCard";
  }
  throw new Error("only an AppCard and an AgentCard spill");
}
function cardSpillParts(card) {
  return nonEmptyParts(spillKindOf(card), cardParts(card));
}
function nonEmptyParts(kind, parts) {
  const set = kind === "AppCard" ? APP_CARD_SPILL_SET : AGENT_CARD_SPILL_SET;
  return set.filter((field) => {
    const value = parts[field];
    return value !== void 0 && value !== null && !(Array.isArray(value) && value.length === 0);
  });
}
function cardParts(card) {
  if (card["spill"] !== void 0) {
    throw new Error("a stub's parts are in its spill document; resolve the card first");
  }
  const kind = spillKindOf(card);
  const parts = {};
  for (const field of kind === "AppCard" ? APP_CARD_SPILL_SET : AGENT_CARD_SPILL_SET) {
    if (card[field] !== void 0) {
      parts[field] = card[field];
    }
  }
  return parts;
}
function cardStub(card, spill) {
  const kind = spillKindOf(card);
  const expected = cardSpillParts(card);
  if (JSON.stringify(spill["parts"]) !== JSON.stringify(expected)) {
    throw new Error(`a stub moves every non-empty part [${expected.join(", ")}]: [${String(spill["parts"])}]`);
  }
  const stub = { ...card };
  for (const field of kind === "AppCard" ? APP_CARD_SPILL_SET : AGENT_CARD_SPILL_SET) {
    if (kind === "AppCard" && field !== "ui") {
      stub[field] = [];
    } else {
      delete stub[field];
    }
  }
  stub["spill"] = spill;
  return stub;
}
function cardComplete(stub, parts) {
  const spill = stub["spill"];
  if (spill === void 0) {
    throw new Error("only a stub completes; this card carries its parts inline");
  }
  const kind = spillKindOf(stub);
  const held = nonEmptyParts(kind, parts);
  if (JSON.stringify(held) !== JSON.stringify(spill["parts"])) {
    throw new Error(`the parts document holds [${held.join(", ")}] where the stub names [${String(spill["parts"])}]`);
  }
  const full = { ...stub };
  delete full["spill"];
  for (const field of kind === "AppCard" ? APP_CARD_SPILL_SET : AGENT_CARD_SPILL_SET) {
    if (parts[field] !== void 0) {
      full[field] = parts[field];
    }
  }
  return full;
}
function storedAd(adType, ad, identity) {
  const schema2 = AD_TYPES.get(adType);
  if (schema2 === void 0) {
    throw new Error(`no receiver reads an advertisement of type ${adType}`);
  }
  const adBytes = dumps(conform(ad, schema2));
  return {
    adType,
    adBytes,
    publicKey: identity.publicRaw,
    signature: identity.sign(adBytes)
  };
}
function rosterToken(peerId) {
  const digest = cryptoPort().sha256(utf8(peerId));
  return new DataView(digest.buffer, digest.byteOffset, 8).getBigInt64(0, false);
}
function aggregateShareFrame(epochId, value, weight) {
  return {
    share: { epochId, value: new CborDouble(value), weight: new CborDouble(weight) },
    extremum: null,
    histogram: null,
    roster: null
  };
}
function aggregateExtremumFrame(epochId, max, value) {
  return {
    share: null,
    extremum: { epochId, max, value: new CborDouble(value) },
    histogram: null,
    roster: null
  };
}
function aggregateRosterFrame(epochId, members) {
  return {
    share: null,
    extremum: null,
    histogram: null,
    roster: { epochId, members }
  };
}
function contentId(block) {
  return deriveId(block);
}
function signView(entryId, spaceId, typeName, payload, issuer, issued, keyEpoch = null, tags = {}, payloadRef = null) {
  const view = {
    entryId,
    spaceId,
    type: typeName,
    payload,
    payloadRef,
    issuer,
    issued,
    tags: canonicalMap(tags)
  };
  if (keyEpoch !== null) {
    view["keyEpoch"] = keyEpoch;
  }
  return view;
}
function signViewOf(record) {
  const view = {
    entryId: record["entryId"],
    spaceId: record["spaceId"],
    type: record["type"],
    payload: record["payload"],
    payloadRef: record["payloadRef"] ?? null,
    issuer: record["issuer"],
    issued: record["issued"],
    tags: record["tags"] ?? {}
  };
  if (record["keyEpoch"] !== void 0 && record["keyEpoch"] !== null) {
    view["keyEpoch"] = record["keyEpoch"];
  }
  return view;
}
function verifyRecord(record, issuerPublicRaw, certificate) {
  if (!(issuerPublicRaw instanceof Uint8Array) || issuerPublicRaw.length !== 32) {
    return false;
  }
  const issuer = record["issuer"];
  if (typeof issuer !== "string" || !issuer.startsWith(deriveId(issuerPublicRaw) + "/")) {
    return false;
  }
  const signature = record["sig"];
  if (!(signature instanceof Uint8Array)) {
    return false;
  }
  const view = dumps(signViewOf(record));
  if (certificate === null || certificate === void 0) {
    return Identity.verify(issuerPublicRaw, view, signature);
  }
  const signedAt = decodedPhysical(record["issued"]);
  if (signedAt === null) {
    return false;
  }
  if (!verifyAgentCertificateCovering(certificate, issuerPublicRaw, issuer, signedAt)) {
    return false;
  }
  return Identity.verify(certificate["agentPublicKey"], view, signature);
}
function sortedDots(dots) {
  return [...dots].sort((a, b) => {
    const ra = String(a["replica"] ?? "");
    const rb = String(b["replica"] ?? "");
    if (ra !== rb)
      return ra < rb ? -1 : 1;
    return Number(a["counter"] ?? 0) - Number(b["counter"] ?? 0);
  });
}
function stateSignView(spaceId, entryId, adds, removes, leaseStamp, leaseValue, completed, signer = null, signedAt = null) {
  const view = {
    spaceId,
    entryId,
    adds: sortedDots(adds),
    removes: sortedDots(removes),
    leaseStamp,
    leaseValue,
    completed
  };
  if (signer !== null) {
    view["signer"] = signer;
  }
  if (signedAt !== null) {
    view["signedAt"] = signedAt;
  }
  return view;
}
function leaseStampOf(dto) {
  const stamp = dto["leaseStamp"];
  return stamp === null || stamp === void 0 ? null : String(stamp);
}
function signState(dto, identity, agent = null, nowMillis) {
  const record = dto["record"] ?? {};
  let signer = null;
  let signedAt = null;
  let certificate = null;
  if (agent !== null) {
    signer = agent.agentId;
    signedAt = hlcNow(agent.agentId, nowMillis);
    certificate = agent.certificateCovering(hlcPhysical(signedAt));
    if (certificate === null) {
      throw new Error(`${agent.agentId} holds no certificate covering ${signedAt}`);
    }
  }
  const view = stateSignView(String(record["spaceId"]), String(record["entryId"]), dto["adds"] ?? [], dto["removes"] ?? [], leaseStampOf(dto), dto["leaseValue"], Boolean(dto["completed"]), signer, signedAt);
  const signed = {};
  for (const [key, value] of Object.entries(dto)) {
    if (!["stateSig", "agentCertificate", "stateCertificate", "signer", "signedAt"].includes(key)) {
      signed[key] = value;
    }
  }
  signed["stateSig"] = (agent ?? identity).sign(dumps(view));
  if (dto["agentCertificate"] !== void 0 && dto["agentCertificate"] !== null) {
    signed["agentCertificate"] = dto["agentCertificate"];
  }
  if (agent !== null) {
    signed["stateCertificate"] = certificate;
    signed["signer"] = signer;
    signed["signedAt"] = signedAt;
  }
  return signed;
}
function entryDelta(spaceName, group, typeName, payload, identity, agentName, leaseMillis, agent = null, nowMillis, tags = {}, payloadRef = null) {
  const entryId = randomUuid();
  const spaceId = spaceIdLocal(`${group}/${spaceName}`);
  const issuer = agent !== null ? agent.agentId : identity.agent(agentName);
  const issued = hlcNow(issuer, nowMillis);
  const view = signView(entryId, spaceId, typeName, payload, issuer, issued, null, tags, payloadRef);
  let certificate = null;
  if (agent !== null) {
    certificate = agent.certificateCovering(hlcPhysical(issued));
    if (certificate === null) {
      throw new Error(`${issuer} holds no certificate covering ${issued}`);
    }
  }
  const signature = (agent ?? identity).sign(dumps(view));
  const expires = (nowMillis ?? Date.now()) + leaseMillis;
  const lease = { holder: issuer, expiresAtMillis: expires, kind: "WRITE" };
  const record = {
    entryId,
    spaceId,
    type: typeName,
    payload,
    payloadRef,
    issuer,
    issued,
    lease,
    tags: view["tags"],
    sig: signature
  };
  const adds = [{ replica: identity.peerId, counter: 1 }];
  const leaseValue = { holder: issuer, expiresAtMillis: expires, kind: "WRITE" };
  const unsigned = {
    record,
    issuerPublicKey: identity.publicRaw,
    adds,
    removes: [],
    leaseStamp: issued,
    leaseValue,
    completed: false
  };
  if (certificate !== null) {
    unsigned["agentCertificate"] = certificate;
  }
  const dto = signState(unsigned, identity, agent, nowMillis);
  const delta = dumps({ state: dto, claimEntry: null, claim: null });
  return { entryId, body: rumorBody(`space:${spaceName}`, `w:${entryId}`, 6, delta) };
}
function takeClaim(entryId, spaceId, epoch, stamp, holder, bid, expiresAtMillis) {
  return {
    entryId,
    spaceId,
    epoch,
    stamp,
    holder,
    bid: new CborDouble(bid),
    expiresAtMillis
  };
}
function canonicalClaim(claim) {
  return conformed(claim, TAKE_CLAIM);
}
function signedClaim(claim, identity, agent = null) {
  const canonical = canonicalClaim(claim);
  if (canonical === null) {
    throw new Error("a claim needs a non-empty entryId and spaceId, a canonical stamp, an agent id holder, an epoch of 1 or more, an integer expiry, and a finite float64 bid");
  }
  const signed = {
    claim: canonical,
    holderKey: identity.publicRaw,
    signature: (agent ?? identity).sign(dumps(canonical))
  };
  if (agent !== null) {
    const certificate = agent.certificateCovering(hlcPhysical(claim["stamp"]));
    if (certificate === null) {
      throw new Error(`${agent.agentId} holds no certificate covering ${String(claim["stamp"])}`);
    }
    signed["holderCertificate"] = certificate;
  }
  return signed;
}
function verifyClaimProof(signed) {
  const claim = signed["claim"];
  const holderKey = signed["holderKey"];
  const signature = signed["signature"];
  if (!(holderKey instanceof Uint8Array) || holderKey.length !== 32 || !(signature instanceof Uint8Array)) {
    return false;
  }
  const canonical = canonicalClaim(claim);
  if (canonical === null) {
    return false;
  }
  const holder = canonical["holder"];
  if (!holder.startsWith(deriveId(holderKey) + "/")) {
    return false;
  }
  const certificate = signed["holderCertificate"];
  if (certificate === void 0 || certificate === null) {
    return Identity.verify(holderKey, dumps(canonical), signature);
  }
  const stamped = decodedPhysical(claim["stamp"]);
  if (stamped === null) {
    return false;
  }
  if (!verifyAgentCertificateCovering(certificate, holderKey, holder, stamped)) {
    return false;
  }
  return Identity.verify(certificate["agentPublicKey"], dumps(canonical), signature);
}
function claimDelta(entryId, signed) {
  return dumps({ state: null, claimEntry: entryId, claim: signed });
}
function num(value) {
  return value instanceof CborDouble ? value.value : Number(value ?? 0);
}
function claimNumber(value) {
  if (typeof value === "number") {
    return value;
  }
  if (value instanceof CborDouble) {
    return value.value;
  }
  if (typeof value === "bigint") {
    return Number(value);
  }
  return Number.NaN;
}
function javaDoubleCompare(a, b) {
  if (a < b) {
    return -1;
  }
  if (a > b) {
    return 1;
  }
  const bitsA = Number.isNaN(a) ? 2 : Object.is(a, -0) ? 0 : 1;
  const bitsB = Number.isNaN(b) ? 2 : Object.is(b, -0) ? 0 : 1;
  return bitsA - bitsB;
}
function compareLong(a, b) {
  const x = BigInt(a);
  const y = BigInt(b);
  return x < y ? -1 : x > y ? 1 : 0;
}
function compareClaims(a, b) {
  const byEpoch = compareLong(b["epoch"], a["epoch"]);
  if (byEpoch !== 0) {
    return byEpoch;
  }
  const byBid = javaDoubleCompare(num(a["bid"]), num(b["bid"]));
  if (byBid !== 0) {
    return byBid;
  }
  const byStamp = compareParsed(requireHlc(a["stamp"]), requireHlc(b["stamp"]));
  if (byStamp !== 0) {
    return byStamp;
  }
  if (String(a["holder"]) !== String(b["holder"])) {
    return String(a["holder"]) < String(b["holder"]) ? -1 : 1;
  }
  return compareLong(b["expiresAtMillis"], a["expiresAtMillis"]);
}
function mergeClaims(a, b) {
  if (a === void 0) {
    return b;
  }
  return compareClaims(a["claim"], b["claim"]) <= 0 ? a : b;
}

// ../../agentspaces-typescript/build/src/records.js
var UndecodableError = class extends RangeError {
};
var INT_MIN = -(2 ** 31);
var INT_MAX = 2 ** 31 - 1;
var LONG_MIN2 = -(1n << 63n);
var LONG_MAX2 = (1n << 63n) - 1n;
var PRIMITIVES = /* @__PURE__ */ new Set(["int", "long", "double", "boolean"]);
var listOf = (kind) => ({ listOf: kind });
var setOf = (kind) => ({ setOf: kind });
var mapOf = (kind) => ({ mapOf: kind });
var enumOf = (...names) => ({ enumOf: names });
var schema = (record, fields, check) => ({ record, fields, check });
var required = (fields) => fields.map(([name, kind, presence]) => [name, kind, presence ?? "nonNull"]);
function isAgentId(text) {
  if (typeof text !== "string") {
    return false;
  }
  const slash = text.indexOf("/");
  if (slash <= 0 || slash === text.length - 1) {
    return false;
  }
  const local = text.substring(slash + 1);
  return !local.includes("/") && !local.includes(":");
}
var INSTANT = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d{3}|\d{6}|\d{9}))?Z$/;
function isJavaInstant(text) {
  const match = typeof text === "string" ? INSTANT.exec(text) : null;
  if (match === null) {
    return false;
  }
  const [, year, month, day, hour, minute, second] = match.map(Number);
  const date = /* @__PURE__ */ new Date(0);
  date.setUTCFullYear(year, month - 1, day);
  date.setUTCHours(hour, minute, second, 0);
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day || date.getUTCHours() !== hour || date.getUTCMinutes() !== minute || date.getUTCSeconds() !== second) {
    return false;
  }
  const digits = match[7];
  return digits === void 0 || !/^0+$/.test(digits) && !(digits.length > 3 && digits.endsWith("000"));
}
var DURATION = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)(?:\.(\d{1,9}))?S)?$/;
function isJavaDuration(text) {
  if (text === "PT0S") {
    return true;
  }
  const match = typeof text === "string" ? DURATION.exec(text) : null;
  if (match === null || text === "PT") {
    return false;
  }
  const [, hours, minutes, seconds, fraction] = match;
  const canonical = (digits) => digits === void 0 || /^(?:0|[1-9]\d*)$/.test(digits);
  if (!canonical(hours) || !canonical(minutes) || !canonical(seconds)) {
    return false;
  }
  if (hours !== void 0 && hours === "0") {
    return false;
  }
  if (minutes !== void 0 && (minutes === "0" || Number(minutes) > 59)) {
    return false;
  }
  if (seconds !== void 0) {
    if (Number(seconds) > 59 || fraction !== void 0 && fraction.endsWith("0")) {
      return false;
    }
    if (seconds === "0" && fraction === void 0) {
      return false;
    }
  }
  return true;
}
function isMap(value) {
  return typeof value === "object" && value !== null && !Array.isArray(value) && !(value instanceof Uint8Array) && !(value instanceof CborDouble);
}
function refuse(path, why) {
  throw new UndecodableError(`${path}: ${why}`);
}
function bySetOrder(a, b) {
  return a.length - b.length || compare(a, b);
}
function conform(value, kind, path = "$") {
  if (typeof kind === "string") {
    switch (kind) {
      case "int":
      case "Integer":
        if (typeof value !== "number" || !Number.isInteger(value) || value < INT_MIN || value > INT_MAX) {
          refuse(path, "not an int");
        }
        return value;
      case "long":
      case "Long":
        if (!(typeof value === "number" && Number.isSafeInteger(value) || typeof value === "bigint" && value >= LONG_MIN2 && value <= LONG_MAX2)) {
          refuse(path, "not a long");
        }
        return value;
      case "double":
        if (!(value instanceof CborDouble) || value instanceof CborFloat32 || value instanceof CborDecimal) {
          refuse(path, "not a float64");
        }
        return value;
      case "boolean":
        if (typeof value !== "boolean") {
          refuse(path, "not a boolean");
        }
        return value;
      case "String":
        if (typeof value !== "string") {
          refuse(path, "not text");
        }
        return value;
      case "id":
        if (typeof value !== "string" || value.length === 0) {
          refuse(path, "not a non-empty id");
        }
        return value;
      case "AgentId":
        if (!isAgentId(value)) {
          refuse(path, "not an agent id");
        }
        return value;
      case "stamp":
        if (decodeHlc(value) === null) {
          refuse(path, "not a canonical stamp");
        }
        return value;
      case "Instant":
        if (!isJavaInstant(value)) {
          refuse(path, "not an Instant as Java prints it");
        }
        return value;
      case "Duration":
        if (!isJavaDuration(value)) {
          refuse(path, "not a Duration as Java prints it");
        }
        return value;
      case "bytes":
        if (!(value instanceof Uint8Array)) {
          refuse(path, "not a byte string");
        }
        return value;
    }
  }
  if ("enumOf" in kind) {
    if (typeof value !== "string" || !kind.enumOf.includes(value)) {
      refuse(path, "not a constant of the enum");
    }
    return value;
  }
  if ("listOf" in kind) {
    if (!Array.isArray(value)) {
      refuse(path, "not an array");
    }
    return value.map((item, i) => conform(item, kind.listOf, `${path}[${i}]`));
  }
  if ("setOf" in kind) {
    if (!Array.isArray(value)) {
      refuse(path, "not an array");
    }
    const items = value.map((item, i) => {
      const conformed2 = conform(item, kind.setOf, `${path}[${i}]`);
      return { conformed: conformed2, bytes: dumps(conformed2) };
    }).sort((a, b) => bySetOrder(a.bytes, b.bytes));
    if (items.some((item, i) => i > 0 && equals(item.bytes, items[i - 1].bytes))) {
      refuse(path, "an element twice in a set");
    }
    return items.map((item) => item.conformed);
  }
  if ("mapOf" in kind) {
    if (!isMap(value)) {
      refuse(path, "not a map");
    }
    const out = {};
    for (const key of Object.keys(value)) {
      setEntry(out, key, conform(value[key], kind.mapOf, `${path}.${key}`));
    }
    return canonicalMap(out);
  }
  return conformRecord(value, kind, path);
}
function conformRecord(value, kind, path) {
  if (!isMap(value)) {
    refuse(path, `not a ${kind.record}`);
  }
  const out = {};
  const named = /* @__PURE__ */ new Set();
  for (const [name, fieldKind, presence = "always"] of kind.fields) {
    named.add(name);
    const item = value[name];
    const where = `${path}.${name}`;
    if (item === void 0) {
      if (presence === "always" || presence === "nonNull" || PRIMITIVES.has(fieldKind)) {
        refuse(where, "absent");
      }
      continue;
    }
    if (item === null) {
      if (presence !== "always" || PRIMITIVES.has(fieldKind)) {
        refuse(where, "null");
      }
      out[name] = null;
      continue;
    }
    if (presence === "omitEmpty" && Array.isArray(item) && item.length === 0) {
      refuse(where, "written empty");
    }
    out[name] = conform(item, fieldKind, where);
  }
  for (const key of Object.keys(value)) {
    if (!named.has(key)) {
      refuse(`${path}.${key}`, `a field ${kind.record} does not name`);
    }
  }
  if (kind.check !== void 0 && !kind.check(out, path)) {
    refuse(path, `a ${kind.record} Java's constructor refuses`);
  }
  return out;
}
function decodeRecord(bytes, kind) {
  const conformed2 = conform(loads(bytes), kind);
  if (!equals(dumps(conformed2), bytes)) {
    throw new UndecodableError(`${typeof kind === "object" && "record" in kind ? kind.record : "the carrier"} is not in the wire encoding's form`);
  }
  return conformed2;
}
function readRecord(bytes, kind) {
  if (!(bytes instanceof Uint8Array)) {
    return null;
  }
  try {
    return decodeRecord(bytes, kind);
  } catch {
    return null;
  }
}
function readList(bytes, kind) {
  if (!(bytes instanceof Uint8Array)) {
    return null;
  }
  try {
    return decodeRecord(bytes, listOf(kind));
  } catch {
    return null;
  }
}
function conformed(value, kind) {
  try {
    return conformRecord(value, kind, "$");
  } catch {
    return null;
  }
}
var KINDS = [
  "PING",
  "PING_REQ",
  "ACK",
  "RUMOR",
  "DIGEST",
  "PULL_RESP",
  "QUERY",
  "QUERY_HIT",
  "BLOCK_WANT",
  "BLOCK",
  "PIPE_DATA",
  "BATCH",
  "HAVE",
  "GRAFT",
  "PRUNE",
  "RELAY_FRAME",
  "CHANNEL_HELLO",
  "SESSION_HELLO",
  "GROUP_AD_WANT",
  "GROUP_AD"
];
var ENVELOPE = schema("Envelope", [
  ["ver", "int"],
  ["group", "id", "nonNull"],
  ["kind", enumOf(...KINDS), "nonNull"],
  ["from", "id", "nonNull"],
  ["to", "id"],
  ["stamp", "stamp", "nonNull"],
  ["body", "bytes", "nonNull"]
]);
var SIGNED_FRAME = schema("WireCodec.Signed", [
  ["envelope", ENVELOPE, "nonNull"],
  ["senderPublicKey", "bytes"],
  ["signature", "bytes"]
]);
var HAVE_ITEM = schema("Bodies.HaveItem", [["streamId", "String"], ["hash", "bytes"]]);
var PING = schema("Bodies.Ping", [
  ["nonce", "long"],
  ["root", "bytes", "omitNull"],
  ["hashes", mapOf("bytes"), "omitNull"],
  ["have", listOf(HAVE_ITEM), "omitNull"]
]);
var PING_REQ = schema("Bodies.PingReq", [["target", "id"], ["nonce", "long"]]);
var ACK = schema("Bodies.Ack", [
  ["nonce", "long"],
  ["onBehalf", "id"],
  ["root", "bytes", "omitNull"],
  ["hashes", mapOf("bytes"), "omitNull"],
  ["have", listOf(HAVE_ITEM), "omitNull"]
]);
var RUMOR = schema("Bodies.Rumor", [
  ["streamId", "String"],
  ["itemId", "String"],
  ["hopsRemaining", "int"],
  ["payload", "bytes"]
]);
var TREE_NODES_MAX = 256;
var IDS_MAX = 4096;
var TREE_LEAF_MAX = 32;
var TREE_PATH_MAX = 64;
var TREE_NODES_BYTES = 384;
function checkTreeNode(node, path) {
  const nibbles = node["path"];
  if (nibbles.length > TREE_PATH_MAX) {
    refuse(`${path}.path`, `a path holds at most ${TREE_PATH_MAX} nibbles, not ${nibbles.length}`);
  }
  if (nibbles.some((b) => b > 15)) {
    refuse(`${path}.path`, "a path byte is a nibble from 0 to 15");
  }
  const set = ["count", "nodes", "lines"].filter((k) => node[k] !== void 0).length;
  if (set !== 1) {
    refuse(path, `a tree node holds exactly one of count, nodes and lines, not ${set}`);
  }
  const count = node["count"];
  if (count !== void 0 && (typeof count === "bigint" ? count < 0n : count < 0)) {
    refuse(`${path}.count`, "a count is not negative");
  }
  const nodes = node["nodes"];
  if (nodes !== void 0) {
    const bytes = nodes;
    if (bytes.length !== TREE_NODES_BYTES) {
      refuse(`${path}.nodes`, `nodes are exactly ${TREE_NODES_BYTES} bytes, not ${bytes.length}`);
    }
    const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    let sum = 0n;
    for (let child = 0; child < 16; child++) {
      const at = child * 24;
      const childCount2 = view.getBigUint64(at + 16);
      if (childCount2 > (1n << 63n) - 1n) {
        refuse(`${path}.nodes`, "a child's count is past every set a member can hold");
      }
      if (childCount2 === 0n && bytes.subarray(at, at + 16).some((b) => b !== 0)) {
        refuse(`${path}.nodes`, "an empty child carries 16 zero bytes");
      }
      sum += childCount2;
      if (sum > (1n << 63n) - 1n) {
        refuse(`${path}.nodes`, "the children's counts overflow");
      }
    }
    if (sum <= BigInt(TREE_LEAF_MAX)) {
      refuse(`${path}.nodes`, `an inner node holds more than ${TREE_LEAF_MAX} slots, not ${sum}`);
    }
  }
  const lines = node["lines"];
  if (typeof lines === "string" && lines.length > 0) {
    let previous = null;
    for (const line of lines.split("\n")) {
      if (line.length === 0) {
        refuse(`${path}.lines`, "lines hold no empty line");
      }
      for (let i = 0; i < line.length; i++) {
        const code = line.charCodeAt(i);
        if (code < 32 || code === 127) {
          refuse(`${path}.lines`, "a line holds no control character");
        }
      }
      const bytes = new TextEncoder().encode(line);
      if (previous !== null && compare(previous, bytes) >= 0) {
        refuse(`${path}.lines`, "lines are in strictly ascending order");
      }
      previous = bytes;
    }
  }
  return true;
}
var TREE_NODE = schema("Bodies.TreeNode", [
  ["path", "bytes", "nonNull"],
  ["count", "Long", "omitNull"],
  ["nodes", "bytes", "omitNull"],
  ["lines", "String", "omitNull"]
], checkTreeNode);
function checkDigest(digest, path) {
  for (const [stream, nodes] of Object.entries(digest["tree"] ?? {})) {
    if (nodes.length > TREE_NODES_MAX) {
      refuse(`${path}.tree.${stream}`, `a tree carries at most ${TREE_NODES_MAX} nodes per stream`);
    }
  }
  for (const [stream, named] of Object.entries(digest["ids"] ?? {})) {
    const ids = named;
    if (ids.length > IDS_MAX) {
      refuse(`${path}.ids.${stream}`, `a fetch names at most ${IDS_MAX} ids per stream`);
    }
    if (new Set(ids).size !== ids.length) {
      refuse(`${path}.ids.${stream}`, "a fetch names an id twice in one stream");
    }
  }
  const budget = digest["budget"];
  if (budget !== void 0 && (typeof budget === "bigint" ? budget <= 0n : budget <= 0)) {
    refuse(`${path}.budget`, "a budget is a positive number of bytes");
  }
  return true;
}
var DIGEST = schema("Bodies.Digest", [
  ["digests", mapOf("bytes")],
  ["hashes", mapOf("bytes"), "omitNull"],
  ["want", listOf("String"), "omitNull"],
  ["tree", mapOf(listOf(TREE_NODE)), "omitNull"],
  ["ids", mapOf(listOf("id")), "omitNull"],
  ["budget", "Long", "omitNull"],
  ["sketch", mapOf("bytes"), "omitNull"]
], checkDigest);
var PULL_RESP = schema("Bodies.PullResp", [["deltas", mapOf("bytes")], ["remainder", mapOf("Long"), "omitNull"]], (resp, path) => {
  for (const [stream, left] of Object.entries(resp["remainder"] ?? {})) {
    if (typeof left === "bigint" ? left < 0n : left < 0) {
      refuse(`${path}.remainder.${stream}`, "a remainder is not negative");
    }
  }
  return true;
});
var RELAY_FRAME = schema("Bodies.RelayFrame", [
  ["target", "id"],
  ["frame", "bytes"],
  ["path", listOf("id"), "omitNull"],
  ["hop", "Integer", "omitNull"]
]);
var SESSION_HELLO = schema("Bodies.SessionHello", [
  ["ephemeralKey", "bytes"],
  ["nonce", "bytes"],
  ["remote", "id"],
  ["echo", "bytes"]
]);
var CHANNEL_HELLO = schema("Bodies.ChannelHello", [["acceptsBare", "boolean"], ["attestedRemote", "id"]]);
var BLOCK_WANT = schema("BlockExchange.Want", [["cid", "String"]]);
var BLOCK = schema("BlockExchange.Block", [["cid", "String"], ["bytes", "bytes"]]);
var PIPE_FRAME = schema("CapabilityPipes.PipeFrame", [["capability", "String"], ["payload", "bytes"]]);
var RELAY_SIGNAL = schema("PeerNode.RelaySignal", [["target", "id"], ["failedHop", "id"], ["reason", "String"]]);
var AGENT_CERTIFICATE = schema("AgentCertificate", [
  ["agent", "AgentId", "nonNull"],
  ["agentPublicKey", "bytes", "nonNull"],
  ["issued", "Instant", "nonNull"],
  ["ttl", "Duration", "nonNull"],
  ["peerSignature", "bytes"],
  ["encryptionPublicKey", "bytes", "omitNull"]
], (c) => c["ttl"] !== "PT0S" && (c["encryptionPublicKey"] === void 0 || c["encryptionPublicKey"].length === 32));
var MEMBERSHIP = enumOf("OPEN", "INVITE", "POLICY");
var STRATEGY = enumOf("LEASE_RACE", "AUCTION", "ORDERED");
var AD_HEAD = required([
  ["id", "String"],
  ["issuer", "id"],
  ["group", "id"],
  ["issued", "Instant"],
  ["ttl", "Duration"]
]);
var ENDPOINT = schema("PeerAdvertisement.Endpoint", [
  ["transport", "String", "nonNull"],
  ["address", "String", "nonNull"],
  ["priority", "int"]
]);
var PEER_ADVERTISEMENT = schema("PeerAdvertisement", [
  ["id", "String", "nonNull"],
  ["issuer", "id", "nonNull"],
  ["group", "id", "nonNull"],
  ["issued", "Instant", "nonNull"],
  ["ttl", "Duration", "nonNull"],
  ["endpoints", listOf(ENDPOINT), "nonNull"],
  ["roles", setOf(enumOf("RENDEZVOUS", "RELAY")), "nonNull"],
  ["resourceHints", mapOf("String"), "nonNull"]
]);
var GOSSIP_PARAMETERS = schema("GroupAdvertisement.GossipParameters", required([["fanout", "int"], ["period", "Duration"]]));
var GROUP_ADVERTISEMENT = schema("GroupAdvertisement", required([
  ...AD_HEAD,
  ["name", "String"],
  ["membershipPolicy", MEMBERSHIP],
  ["defaultStrategy", STRATEGY],
  ["gossip", GOSSIP_PARAMETERS]
]));
var SIGNED_GROUP_ADVERTISEMENT = schema("SignedGroupAdvertisement", [
  ["advertisement", GROUP_ADVERTISEMENT, "nonNull"],
  ["founderPublicKey", "bytes", "nonNull"],
  ["signature", "bytes", "nonNull"]
]);
var SPACE_ADVERTISEMENT = schema("SpaceAdvertisement", required([
  ...AD_HEAD,
  ["spaceName", "String"],
  ["schemaHints", listOf("String")],
  ["strategy", STRATEGY],
  ["admission", enumOf("GROUP", "ALLOWLIST", "CREDENTIAL", "AUTHORIZER")],
  ["replication", enumOf("FULL", "TAG_SHARDED")]
]));
var CAPABILITY_ADVERTISEMENT = schema("CapabilityAdvertisement", required([
  ...AD_HEAD,
  ["capabilityType", "String"],
  ["version", "String"],
  ["binding", "String"],
  ["parameters", mapOf("String")],
  ["costHints", mapOf("String")]
]));
var ASSET_CARD = schema("AssetCard", required([
  ...AD_HEAD,
  ["asset", "String"],
  ["uri", "String"],
  ["description", "String"],
  ["shape", "String"],
  ["freshness", "String"],
  ["costHints", mapOf("String")],
  ["access", mapOf("String")]
]));
var MODEL_CARD = schema("ModelCard", required([
  ...AD_HEAD,
  ["name", "String"],
  ["version", "String"],
  ["tasks", listOf("String")],
  ["modality", "String"],
  ["limits", mapOf("String")],
  ["licence", "String"],
  ["provenance", mapOf("String")],
  ["evals", mapOf("String")],
  ["costHints", mapOf("String")],
  ["residency", mapOf("String")],
  ["engine", "String"],
  ["servers", listOf("id")]
]));
var CONTRACT = schema("CardAction.Contract", required([
  ["pre", listOf("String")],
  ["post", listOf("String")],
  ["cost", "String"],
  ["methods", listOf("String")]
]));
var CARD_ACTION = schema("CardAction", required([
  ["name", "String"],
  ["description", "String"],
  ["consumes", listOf("String")],
  ["produces", listOf("String")],
  ["space", "String", "omitNull"],
  ["kind", "String"],
  ["contract", CONTRACT, "omitNull"]
]));
var APP_CARD_KINDS = ["peer", "fed", "gateway", "assembled", "dynamic"];
var APP_CARD_SHAPES = ["web", "desktop", "static", "a2ui"];
var APP_CARD_TRANSPORTS = ["views", "a2a"];
var APP_CARD_SIGN_ONS = ["idp", "none"];
var APP_CARD_STATUSES = ["serving", "stopped"];
var UI_ROLES = ["panel", "control", "row"];
var APP_CARD_SPILL_SET = ["reads", "actions", "views", "ui"];
var AGENT_CARD_SPILL_SET = ["actions", "ui"];
var CARD_SPILL_ROOT_LENGTH = 59;
var APP_CARD_MAX_TERMS = 64;
var APP_CARD_MAX_FORMATS = 16;
var APP_CARD_MAX_FORMAT_LENGTH = 256;
var UI_MAX_COMPONENTS = 32;
var UI_MAX_CONTROLS = 16;
var ORIGIN_MAX_SYSTEM = 64;
var ORIGIN_MAX_REF = 256;
var ORIGIN_MAX_VERSION = 64;
var ORIGIN_MAX_ATTRS = 8;
var ORIGIN_MAX_ATTR_KEY = 128;
var ORIGIN_MAX_ATTR_VALUE = 256;
function isJavaBlank(text) {
  return typeof text === "string" && /^[\t\n\v\f\r\x1c-\x20\u1680\u2000-\u2006\u2008-\u200a\u2028\u2029\u205f\u3000]*$/.test(text);
}
var CONTROL = /[\x00-\x1f\x7f]/;
var WHITESPACE_OR_CONTROL = /[\x00-\x20\x7f\x85\xa0\u1680\u2000-\u200a\u2028\u2029\u202f\u205f\u3000]/;
var MEDIA_TYPE = /^[a-z0-9][a-z0-9!#$&^_.+-]{0,126}\/[a-z0-9][a-z0-9!#$&^_.+-]{0,126}$/;
var SCHEME = /^[a-z][a-z0-9+.-]*$/;
var ORIGIN_SYSTEM = /^[a-z0-9](?:[a-z0-9.-]{0,62}[a-z0-9])?$/;
var ORIGIN_KEY_TAIL = /^[a-z0-9.-]+$/;
var BASE32 = "abcdefghijklmnopqrstuvwxyz234567";
function isSpillRoot(text) {
  if (typeof text !== "string" || text.length !== CARD_SPILL_ROOT_LENGTH || text[0] !== "b") {
    return false;
  }
  const cid = [];
  let buffer = 0;
  let bits = 0;
  for (const ch of text.slice(1)) {
    const value = BASE32.indexOf(ch);
    if (value < 0) {
      return false;
    }
    buffer = buffer << 5 | value;
    bits += 5;
    if (bits >= 8) {
      bits -= 8;
      cid.push(buffer >> bits & 255);
    }
  }
  return cid.length === 36 && (buffer & (1 << bits) - 1) === 0 && cid[0] === 1 && cid[1] === 85 && cid[2] === 18 && cid[3] === 32;
}
function checkFormats(formats, path) {
  if (formats.length === 0 || formats.length > APP_CARD_MAX_FORMATS) {
    refuse(path, `holds 1 to ${APP_CARD_MAX_FORMATS} entries, or is absent`);
  }
  if (new Set(formats).size !== formats.length) {
    refuse(path, "repeats an entry");
  }
  formats.forEach((value, i) => {
    const f = value;
    const where = `${path}[${i}]`;
    if (f.length === 0 || f.length > APP_CARD_MAX_FORMAT_LENGTH) {
      refuse(where, `is 1 to ${APP_CARD_MAX_FORMAT_LENGTH} code units`);
    }
    const colon = f.indexOf(":");
    if (colon < 0) {
      if (!MEDIA_TYPE.test(f)) {
        refuse(where, "a media type is lower-case type/subtype with no parameter");
      }
    } else if (!SCHEME.test(f.slice(0, colon)) || WHITESPACE_OR_CONTROL.test(f)) {
      refuse(where, "a vocabulary IRI has a scheme and no whitespace or control character");
    }
  });
}
function checkStub(card, path, spillSet, lists) {
  let last = -1;
  for (const part of card["spill"]["parts"]) {
    const at = spillSet.indexOf(part);
    if (at < 0) {
      refuse(`${path}.spill.parts`, `names ${part}, outside the spill set ${spillSet.join(", ")}`);
    }
    if (at <= last) {
      refuse(`${path}.spill.parts`, `breaks the field order of ${spillSet.join(", ")}`);
    }
    last = at;
  }
  for (const field of spillSet) {
    const value = card[field];
    if (lists.includes(field) ? value.length > 0 : value !== void 0) {
      refuse(`${path}.${field}`, "a stub holds its placeholder here; the value is in the parts document");
    }
  }
}
var UI_COMPONENT = schema("UiDeclaration.Component", required([
  ["id", "String"],
  ["catalogId", "String"],
  ["component", "String"],
  ["entry", "String"],
  ["controls", listOf("String")],
  ["role", enumOf(...UI_ROLES)]
]), (c, path) => {
  for (const field of ["id", "catalogId", "component"]) {
    if (isJavaBlank(c[field])) {
      refuse(`${path}.${field}`, "a ui component names an id, a catalog, and a component");
    }
  }
  return c["controls"].length <= UI_MAX_CONTROLS;
});
var UI_ENTRIES = schema("UiDeclaration.Entries", required([["reads", listOf("String")], ["writes", listOf("String")]]));
var UI_DECLARATION = schema("UiDeclaration", required([
  ["protocol", "String"],
  ["version", "String"],
  ["components", listOf(UI_COMPONENT)],
  ["entries", UI_ENTRIES],
  ["catalogIds", listOf("String")]
]));
var CARD_SPILL = schema("CardSpill", required([["root", "String"], ["size", "long"], ["parts", listOf("String")]]), (s, path) => {
  if (!isSpillRoot(s["root"])) {
    refuse(`${path}.root`, "not a content root of codec raw over sha2-256");
  }
  const size = Number(s["size"]);
  if (!(size >= 1 && size <= CARD_SPILL_MAX_SIZE)) {
    refuse(`${path}.size`, "lies outside 1 to 2^53 - 1");
  }
  const parts = s["parts"];
  if (parts.length === 0) {
    refuse(`${path}.parts`, "names at least one field");
  }
  if (new Set(parts).size !== parts.length) {
    refuse(`${path}.parts`, "repeats a name");
  }
  return true;
});
var CHAT_THREAD_SCOPES = ["exact", "tree", "all"];
var CHAT_THREAD_MAX_SPACE = 128;
var CHAT_THREAD_MAX_KEY = 128;
var AGENT_CARD_MAX_THREADS = 16;
var JAVA_WHITESPACE = /[\t\n\v\f\r\x1c-\x20\u1680\u2000-\u2006\u2008-\u200a\u2028\u2029\u205f\u3000]/;
function isThreadName(text, max) {
  return text.length > 0 && text.length <= max && !JAVA_WHITESPACE.test(text);
}
var CHAT_THREAD = schema("ChatThread", required([
  ["space", "String"],
  ["key", "String"],
  ["scope", enumOf(...CHAT_THREAD_SCOPES)]
]), (t, path) => {
  if (!isThreadName(t["space"], CHAT_THREAD_MAX_SPACE)) {
    refuse(`${path}.space`, `1 to ${CHAT_THREAD_MAX_SPACE} characters with no white space`);
  }
  const key = t["key"];
  if (t["scope"] === "all" ? key.length > 0 : !isThreadName(key, CHAT_THREAD_MAX_KEY)) {
    refuse(`${path}.key`, t["scope"] === "all" ? "empty when the scope is all" : `1 to ${CHAT_THREAD_MAX_KEY} characters with no white space`);
  }
  return true;
});
function checkThreads(threads, path) {
  if (threads.length > AGENT_CARD_MAX_THREADS) {
    refuse(path, `names at most ${AGENT_CARD_MAX_THREADS} threads`);
  }
  const seen = new Set(threads.map((t) => JSON.stringify([t["space"], t["key"], t["scope"]])));
  if (seen.size !== threads.length) {
    refuse(path, "repeats a thread");
  }
}
var AGENT_CARD = schema("AgentCard", required([
  ...AD_HEAD,
  ["agent", "AgentId"],
  ["description", "String"],
  ["goals", listOf("String")],
  ["consumes", listOf("String")],
  ["produces", listOf("String")],
  ["costHints", mapOf("String")],
  ["spaceBindings", mapOf("String")],
  ["agentPublicKey", "bytes", "omitNull"],
  ["actions", listOf(CARD_ACTION), "omitNull"],
  ["agentCertificate", AGENT_CERTIFICATE, "omitNull"],
  ["ui", UI_DECLARATION, "omitNull"],
  ["spill", CARD_SPILL, "omitNull"],
  // v0.1.38: appended last, absent when empty, so a card without threads keeps its v0.1.37 bytes
  ["threads", listOf(CHAT_THREAD), "omitEmpty"]
]), (card, path) => {
  if (card["spill"] !== void 0) {
    checkStub(card, path, AGENT_CARD_SPILL_SET, []);
  }
  if (card["threads"] !== void 0) {
    checkThreads(card["threads"], `${path}.threads`);
  }
  return true;
});
var AGENT_CARD_PARTS = schema("AgentCard.Parts", [
  ["actions", listOf(CARD_ACTION), "omitNull"],
  ["ui", UI_DECLARATION, "omitNull"]
]);
var APP_CARD_UI = schema("AppCard.Ui", required([
  ["protocol", "String"],
  ["version", "String"],
  ["catalogIds", listOf("String")],
  ["agent", "String"],
  ["transport", enumOf(...APP_CARD_TRANSPORTS)],
  ["surfaces", listOf("String")],
  ["components", listOf(UI_COMPONENT), "omitEmpty"]
]), (ui, path) => {
  for (const field of ["protocol", "version"]) {
    if (isJavaBlank(ui[field])) {
      refuse(`${path}.${field}`, "blank");
    }
  }
  return ui["catalogIds"].length <= APP_CARD_MAX_TERMS && ui["surfaces"].length <= APP_CARD_MAX_TERMS && (ui["components"] ?? []).length <= UI_MAX_COMPONENTS;
});
var APP_CARD_HOST = schema("AppCard.Host", required([
  ["url", "String"],
  ["port", "int"],
  ["hostAgent", "String"],
  ["path", "String"],
  ["signOn", enumOf(...APP_CARD_SIGN_ONS)],
  ["publishedBy", "String"],
  ["publishedAt", "Instant"],
  ["status", enumOf(...APP_CARD_STATUSES)]
]), (h, path) => {
  for (const field of ["url", "path"]) {
    if (isJavaBlank(h[field])) {
      refuse(`${path}.${field}`, "blank");
    }
  }
  return h["port"] >= 0 && h["port"] <= 65535;
});
var APP_CARD_ORIGIN = schema("AppCard.Origin", required([
  ["system", "String"],
  ["ref", "String"],
  ["version", "String"],
  ["attrs", mapOf("String"), "omitNull"]
]), (o, path) => {
  const system = o["system"];
  const ref = o["ref"];
  const version = o["version"];
  if (!ORIGIN_SYSTEM.test(system)) {
    refuse(`${path}.system`, `1 to ${ORIGIN_MAX_SYSTEM} of [a-z0-9.-], starting and ending with a letter or digit`);
  }
  if (ref.length === 0 || ref.length > ORIGIN_MAX_REF || CONTROL.test(ref)) {
    refuse(`${path}.ref`, `1 to ${ORIGIN_MAX_REF} code units with no control character`);
  }
  if (version.length > ORIGIN_MAX_VERSION || CONTROL.test(version)) {
    refuse(`${path}.version`, `0 to ${ORIGIN_MAX_VERSION} code units with no control character`);
  }
  const attrs = o["attrs"];
  if (attrs !== void 0) {
    const keys = Object.keys(attrs);
    if (keys.length === 0 || keys.length > ORIGIN_MAX_ATTRS) {
      refuse(`${path}.attrs`, `holds 1 to ${ORIGIN_MAX_ATTRS} entries, or is absent`);
    }
    const prefix = `${system}.`;
    for (const key of keys) {
      if (key.length > ORIGIN_MAX_ATTR_KEY || !key.startsWith(prefix) || !ORIGIN_KEY_TAIL.test(key.slice(prefix.length))) {
        refuse(`${path}.attrs.${key}`, `a key is ${prefix} then [a-z0-9.-]+, at most ${ORIGIN_MAX_ATTR_KEY} code units`);
      }
      const value = attrs[key];
      if (value.length > ORIGIN_MAX_ATTR_VALUE || CONTROL.test(value)) {
        refuse(`${path}.attrs.${key}`, `a value is 0 to ${ORIGIN_MAX_ATTR_VALUE} code units with no control character`);
      }
    }
  }
  return true;
});
var withinTerms = (card) => ["reads", "actions", "views"].every((field) => card[field].length <= APP_CARD_MAX_TERMS);
var APP_CARD = schema("AppCard", required([
  ...AD_HEAD,
  ["name", "String"],
  ["kind", enumOf(...APP_CARD_KINDS)],
  ["shape", enumOf(...APP_CARD_SHAPES)],
  ["owner", "String"],
  ["reads", listOf("String")],
  ["actions", listOf("String")],
  ["idpClient", "String"],
  ["url", "String"],
  ["pkg", "String"],
  ["version", "String"],
  ["views", listOf("String")],
  ["ui", APP_CARD_UI, "omitNull"],
  ["host", APP_CARD_HOST, "omitNull"],
  ["origin", APP_CARD_ORIGIN, "omitNull"],
  ["formats", listOf("String"), "omitNull"],
  ["spill", CARD_SPILL, "omitNull"]
]), (card, path) => {
  for (const field of ["name", "version"]) {
    if (isJavaBlank(card[field])) {
      refuse(`${path}.${field}`, "blank");
    }
  }
  if (!withinTerms(card)) {
    refuse(path, `an AppCard carries at most ${APP_CARD_MAX_TERMS} reads, actions, and views`);
  }
  if (card["formats"] !== void 0) {
    checkFormats(card["formats"], `${path}.formats`);
  }
  const spill = card["spill"];
  if (spill !== void 0) {
    checkStub(card, path, APP_CARD_SPILL_SET, ["reads", "actions", "views"]);
  }
  if (card["shape"] === "a2ui" && card["ui"] === void 0 && !(spill?.["parts"] ?? []).includes("ui")) {
    refuse(`${path}.ui`, "an a2ui app names its surfaces in ui");
  }
  return true;
});
var APP_CARD_PARTS = schema("AppCard.Parts", required([
  ["reads", listOf("String")],
  ["actions", listOf("String")],
  ["views", listOf("String")],
  ["ui", APP_CARD_UI, "omitNull"]
]), withinTerms);
var AD_TYPES = /* @__PURE__ */ new Map([
  ["PeerAdvertisement", PEER_ADVERTISEMENT],
  ["GroupAdvertisement", GROUP_ADVERTISEMENT],
  ["SpaceAdvertisement", SPACE_ADVERTISEMENT],
  ["CapabilityAdvertisement", CAPABILITY_ADVERTISEMENT],
  ["AgentCard", AGENT_CARD],
  ["AssetCard", ASSET_CARD],
  ["ModelCard", MODEL_CARD],
  ["AppCard", APP_CARD]
]);
var STORED_AD = schema("AdCache.StoredAd", [
  ["adType", "String", "nonNull"],
  ["adBytes", "bytes", "nonNull"],
  ["publicKey", "bytes", "nonNull"],
  ["signature", "bytes", "nonNull"]
]);
var AD_CACHE_DELTA = schema("AdCache.Delta", [["ads", listOf(STORED_AD)]]);
var SIGNED_PEER_AD = schema("PeerNode.SignedPeerAd", [
  ["adBytes", "bytes", "nonNull"],
  ["publicKey", "bytes", "nonNull"],
  ["signature", "bytes", "nonNull"]
]);
var AD_QUERY = schema("DiscoveryService.AdQuery", [
  ["queryId", "String"],
  ["asker", "id"],
  ["adType", "String"],
  ["fieldEquals", mapOf("String")]
]);
var QUERY_HITS = schema("DiscoveryService.QueryHits", [["queryId", "String"], ["hits", listOf(STORED_AD)]]);
var SIGNED_REVOCATION = schema("RevocationRegistry.SignedRevocation", [
  ["adBytes", "bytes", "nonNull"],
  ["publicKey", "bytes", "nonNull"],
  ["signature", "bytes", "nonNull"]
]);
var REVOCATION_ADVERTISEMENT = schema("RevocationAdvertisement", required([
  ...AD_HEAD,
  ["revoked", "id"],
  ["reason", "String"],
  ["successor", "id", "always"],
  ["evidence", "bytes", "omitNull"]
]));
var REVOCATION_TARGET = schema("CredentialRevocation.Target", required([
  ["kind", "String"],
  ["agent", "AgentId", "omitNull"],
  ["keyFingerprint", "bytes", "omitNull"],
  ["x509Issuer", "String", "omitNull"],
  ["x509Serial", "String", "omitNull"],
  ["certificateFingerprint", "bytes", "omitNull"],
  ["credentialHash", "bytes", "omitNull"]
]));
var CREDENTIAL_REVOCATION = schema("CredentialRevocation", required([
  ...AD_HEAD,
  ["target", REVOCATION_TARGET],
  ["reason", "String"],
  ["effectiveFrom", "Instant", "omitNull"],
  ["evidence", "bytes", "omitNull"]
]));
var DELEGATION = schema("JoinCredentials.Delegation", [
  ["founderKey", "bytes"],
  ["inviteKey", "bytes"],
  ["group", "id"],
  ["notAfterMillis", "long"],
  ["label", "String"],
  ["signature", "bytes"]
]);
var DELEGATED_CREDENTIAL = schema("JoinCredentials.DelegatedCredential", [
  ["delegation", DELEGATION],
  ["signature", "bytes"]
]);
var DOT = schema("Dot", [["replica", "String", "nonNull"], ["counter", "long"]], (d) => typeof d["counter"] === "bigint" ? d["counter"] > 0n : d["counter"] > 0);
var LEASE_INFO = schema("LeaseInfo", [
  ["holder", "AgentId", "nonNull"],
  ["expiresAtMillis", "long"],
  ["kind", enumOf("WRITE", "TAKE"), "nonNull"]
], (l) => typeof l["expiresAtMillis"] === "bigint" ? l["expiresAtMillis"] > 0n : l["expiresAtMillis"] > 0);
var ENTRY_RECORD = schema("EntryRecord", [
  ["entryId", "id", "nonNull"],
  ["spaceId", "id", "nonNull"],
  ["type", "String", "nonNull"],
  ["payload", "bytes"],
  ["payloadRef", "String"],
  ["issuer", "AgentId", "nonNull"],
  ["issued", "stamp", "nonNull"],
  ["lease", LEASE_INFO, "nonNull"],
  ["tags", mapOf("String"), "nonNull"],
  ["sig", "bytes"],
  ["keyEpoch", "Long", "omitNull"]
], (r) => r["payload"] === null !== (r["payloadRef"] === null) && (r["payload"] === null || r["payload"].length <= INLINE_PAYLOAD_LIMIT) && (r["keyEpoch"] === void 0 || Number(r["keyEpoch"]) >= 1));
var TAKE_CLAIM = schema("TakeClaim", [
  ["entryId", "id", "nonNull"],
  ["spaceId", "id", "nonNull"],
  ["epoch", "long"],
  ["stamp", "stamp", "nonNull"],
  ["holder", "AgentId", "nonNull"],
  ["bid", "double"],
  ["expiresAtMillis", "long"]
], (c) => (typeof c["epoch"] === "bigint" ? c["epoch"] > 0n : c["epoch"] > 0) && Number.isFinite(c["bid"].value));
var SIGNED_CLAIM = schema("SpaceWire.SignedClaim", [
  ["claim", TAKE_CLAIM],
  ["holderKey", "bytes"],
  ["signature", "bytes"],
  ["holderCertificate", AGENT_CERTIFICATE, "omitNull"]
]);
var ENTRY_STATE = schema("SpaceWire.EntryStateDto", [
  ["record", ENTRY_RECORD, "omitNull"],
  ["issuerPublicKey", "bytes"],
  ["adds", listOf(DOT)],
  ["removes", listOf(DOT)],
  ["leaseStamp", "stamp"],
  ["leaseValue", LEASE_INFO],
  ["completed", "boolean"],
  ["stateSig", "bytes"],
  ["agentCertificate", AGENT_CERTIFICATE, "omitNull"],
  ["stateCertificate", AGENT_CERTIFICATE, "omitNull"],
  ["signer", "String", "omitNull"],
  ["signedAt", "stamp", "omitNull"],
  ["entryId", "id", "omitNull"]
]);
var SPACE_DELTA = schema("SpaceWire.Delta", [["state", ENTRY_STATE], ["claimEntry", "id"], ["claim", SIGNED_CLAIM]]);
var SYNC_DELTA = schema("SpaceWire.SyncDelta", [["states", listOf(ENTRY_STATE)], ["claims", mapOf(SIGNED_CLAIM)]]);
var CLAIM_COMMAND = schema("OrderedTakes.ClaimCommand", [
  ["entryId", "id"],
  ["claim", TAKE_CLAIM],
  ["holderKey", "bytes"],
  ["signature", "bytes"],
  ["holderCertificate", AGENT_CERTIFICATE, "omitNull"]
]);
var AGGREGATE_SHARE = schema("PushSumAggregate.Share", [
  ["epochId", "String"],
  ["value", "double"],
  ["weight", "double"]
]);
var AGGREGATE_EXTREMUM = schema("PushSumAggregate.Extremum", [
  ["epochId", "String"],
  ["max", "boolean"],
  ["value", "double"]
]);
var AGGREGATE_HISTOGRAM = schema("PushSumAggregate.Histogram", [
  ["epochId", "String"],
  ["lo", "double"],
  ["hi", "double"],
  ["buckets", listOf("double")]
]);
var AGGREGATE_ROSTER = schema("PushSumAggregate.Roster", [["epochId", "String"], ["members", listOf("long")]]);
var AGGREGATE_FRAME = schema("PushSumAggregate.Frame", [
  ["share", AGGREGATE_SHARE],
  ["extremum", AGGREGATE_EXTREMUM],
  ["histogram", AGGREGATE_HISTOGRAM],
  ["roster", AGGREGATE_ROSTER]
]);
var SEM_QUERY = schema("SemanticDiscovery.SemQuery", [["nonce", "long"], ["text", "String"], ["limit", "int"]]);
var SEM_HIT = schema("SemanticDiscovery.SemHit", [
  ["adType", "String"],
  ["adBytes", "bytes"],
  ["publicKey", "bytes"],
  ["signature", "bytes"]
]);
var SEM_RESPONSE = schema("SemanticDiscovery.SemResponse", [["nonce", "long"], ["hits", listOf(SEM_HIT)]]);
var RAFT_REQUEST_VOTE = schema("RaftMessages.RequestVote", [
  ["term", "long"],
  ["candidate", "id"],
  ["lastLogIndex", "long"],
  ["lastLogTerm", "long"]
]);
var RAFT_VOTE_REPLY = schema("RaftMessages.VoteReply", [["term", "long"], ["granted", "boolean"]]);
var RAFT_LOG_ENTRY = schema("RaftMessages.LogEntry", [["term", "long"], ["command", "bytes"]]);
var RAFT_APPEND_ENTRIES = schema("RaftMessages.AppendEntries", [
  ["term", "long"],
  ["leader", "id"],
  ["prevLogIndex", "long"],
  ["prevLogTerm", "long"],
  ["entries", listOf(RAFT_LOG_ENTRY)],
  ["leaderCommit", "long"]
]);
var RAFT_APPEND_REPLY = schema("RaftMessages.AppendReply", [
  ["term", "long"],
  ["follower", "id"],
  ["success", "boolean"],
  ["matchIndex", "long"]
]);
var RAFT_CLIENT_SUBMIT = schema("RaftMessages.ClientSubmit", [["command", "bytes"]]);
var RAFT_FRAME = schema("RaftMessages.Frame", [
  ["requestVote", RAFT_REQUEST_VOTE],
  ["voteReply", RAFT_VOTE_REPLY],
  ["appendEntries", RAFT_APPEND_ENTRIES],
  ["appendReply", RAFT_APPEND_REPLY],
  ["clientSubmit", RAFT_CLIENT_SUBMIT]
]);
var RTC_SIGNAL = schema("RtcSignal", [
  ["v", "int"],
  ["fp", listOf("String"), "omitNull"],
  ["mid", "String", "omitNull"],
  ["sdp", "String", "omitNull"],
  ["sid", "bytes"],
  ["cand", "String", "omitNull"],
  ["code", "Integer", "omitNull"],
  ["kind", "String"]
]);
var BODIES = /* @__PURE__ */ new Map([
  ["PING", PING],
  ["PING_REQ", PING_REQ],
  ["ACK", ACK],
  ["RUMOR", RUMOR],
  ["DIGEST", DIGEST],
  ["PULL_RESP", PULL_RESP],
  ["QUERY", AD_QUERY],
  ["QUERY_HIT", QUERY_HITS],
  ["BLOCK_WANT", BLOCK_WANT],
  ["BLOCK", BLOCK],
  ["PIPE_DATA", PIPE_FRAME],
  ["RELAY_FRAME", RELAY_FRAME],
  ["CHANNEL_HELLO", CHANNEL_HELLO],
  ["SESSION_HELLO", SESSION_HELLO],
  ["GROUP_AD", SIGNED_GROUP_ADVERTISEMENT]
]);

// ../../agentspaces-typescript/build/src/identity.js
var ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
var SPKI_PREFIX = fromHex("302a300506032b6570032100");
var PKCS8_PREFIX = fromHex("302e020100300506032b657004220420");
var ED25519_ALGORITHM = fromHex("300506032b6570");
function base58btc(data) {
  let zeros = 0;
  while (zeros < data.length && data[zeros] === 0) {
    zeros++;
  }
  let n = BigInt("0x" + (toHex(data) || "0"));
  let encoded = "";
  while (n > 0n) {
    encoded = ALPHABET[Number(n % 58n)] + encoded;
    n /= 58n;
  }
  return "1".repeat(zeros) + encoded;
}
function multibase(data) {
  return "z" + base58btc(data);
}
function deriveId(material) {
  return multibase(cryptoPort().sha256(material));
}
var ASPACE_URI_PREFIX = "aspace://";
function foundingFields(name, founder, issuedIso, ttlIso, membershipPolicy, defaultStrategy, fanout, periodIso) {
  return {
    name,
    founder,
    issued: issuedIso,
    ttl: ttlIso,
    membershipPolicy,
    defaultStrategy,
    gossip: { fanout, period: periodIso }
  };
}
function foundingFieldsOf(ad) {
  const gossip = ad["gossip"] ?? {};
  return foundingFields(String(ad["name"]), String(ad["issuer"]), String(ad["issued"]), String(ad["ttl"]), String(ad["membershipPolicy"]), String(ad["defaultStrategy"]), Number(gossip["fanout"]), String(gossip["period"]));
}
function foundingDocument(fields, signature) {
  return { fields, signature };
}
function groupIdFromFoundingDocument(documentBytes) {
  return deriveId(documentBytes);
}
function verifySignedGroupAd(signed) {
  const wrapper = signed instanceof Uint8Array ? readRecord(signed, SIGNED_GROUP_ADVERTISEMENT) : conformed(signed, SIGNED_GROUP_ADVERTISEMENT);
  if (wrapper === null) {
    return null;
  }
  const advertisement = wrapper["advertisement"];
  const key = wrapper["founderPublicKey"];
  const signature = wrapper["signature"];
  if (key.length !== 32) {
    return null;
  }
  const group = advertisement["group"];
  if (typeof group !== "string" || deriveId(key) !== advertisement["issuer"]) {
    return null;
  }
  const fields = foundingFieldsOf(advertisement);
  if (!Identity.verify(key, dumps(fields), signature)) {
    return null;
  }
  const derived = groupIdFromFoundingDocument(dumps(foundingDocument(fields, signature)));
  if (derived !== group || advertisement["id"] !== ASPACE_URI_PREFIX + group) {
    return null;
  }
  return group;
}
function spaceIdLocal(name) {
  return deriveId(utf8("local:" + name));
}
var INSTANT2 = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d{1,9}))?Z$/;
var DURATION2 = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)(?:\.(\d{1,9}))?S)?$/;
function parseInstantMillis(iso) {
  const match = typeof iso === "string" ? INSTANT2.exec(iso) : null;
  if (!match) {
    throw new Error(`not an ISO-8601 instant: ${String(iso)}`);
  }
  const [, year, month, day, hour, minute, second, fraction] = match;
  let millis = Date.UTC(Number(year), Number(month) - 1, Number(day), Number(hour), Number(minute), Number(second));
  if (fraction) {
    millis += Number(fraction.padEnd(9, "0").slice(0, 3));
  }
  return millis;
}
function parseDurationMillis(iso) {
  const match = typeof iso === "string" && iso !== "PT" ? DURATION2.exec(iso) : null;
  if (!match) {
    throw new Error(`not an ISO-8601 duration: ${String(iso)}`);
  }
  const [, hours, minutes, seconds, fraction] = match;
  let millis = (Number(hours ?? 0) * 3600 + Number(minutes ?? 0) * 60 + Number(seconds ?? 0)) * 1e3;
  if (fraction) {
    millis += Number(fraction.padEnd(9, "0").slice(0, 3));
  }
  return millis;
}
var MAX_DRIFT_MILLIS = 10 * 60 * 1e3;
function agentCertificate(agent, agentPublicKey, issued, ttl, peerSignature = null, encryptionPublicKey = null) {
  const certificate = { agent, agentPublicKey, issued, ttl, peerSignature };
  if (encryptionPublicKey !== null) {
    certificate["encryptionPublicKey"] = encryptionPublicKey;
  }
  return certificate;
}
function certificateBody(certificate) {
  const encryption = certificate["encryptionPublicKey"];
  return agentCertificate(String(certificate["agent"]), certificate["agentPublicKey"], String(certificate["issued"]), String(certificate["ttl"]), null, encryption instanceof Uint8Array ? encryption : null);
}
function certificateCovers(certificate, signingMillis) {
  const issued = parseInstantMillis(certificate["issued"]);
  return issued <= signingMillis && signingMillis < issued + parseDurationMillis(certificate["ttl"]);
}
function verifyAgentCertificateCovering(certificate, peerPublicRaw, expectedAgent, signingMillis) {
  try {
    if (typeof certificate !== "object" || certificate === null || Array.isArray(certificate) || !certificateCovers(certificate, signingMillis)) {
      return false;
    }
  } catch {
    return false;
  }
  return verifyAgentCertificate(certificate, peerPublicRaw, expectedAgent, signingMillis);
}
function instantIso(millis) {
  const text = new Date(millis).toISOString();
  return millis % 1e3 === 0 ? text.replace(/\.000Z$/, "Z") : text;
}
function durationIso(millis) {
  if (!Number.isSafeInteger(millis) || millis < 0) {
    throw new RangeError(`a duration is a non-negative whole number of milliseconds: ${millis}`);
  }
  const hours = Math.floor(millis / 36e5);
  const minutes = Math.floor(millis % 36e5 / 6e4);
  const seconds = Math.floor(millis % 6e4 / 1e3);
  const fraction = millis % 1e3;
  let text = "PT";
  if (hours > 0) {
    text += `${hours}H`;
  }
  if (minutes > 0) {
    text += `${minutes}M`;
  }
  if (seconds > 0 || fraction > 0 || text === "PT") {
    text += fraction === 0 ? `${seconds}S` : `${seconds}.${String(fraction).padStart(3, "0").replace(/0+$/, "")}S`;
  }
  return text;
}
function signAgentCertificate(body, peer) {
  if (!String(body["agent"]).startsWith(peer.peerId + "/")) {
    throw new Error(`certificate for ${String(body["agent"])} cannot be issued by ${peer.peerId}`);
  }
  const unsigned = certificateBody(body);
  return { ...unsigned, peerSignature: peer.sign(dumps(unsigned)) };
}
function verifyAgentCertificate(certificate, peerPublicRaw, expectedAgent, nowMillis) {
  try {
    if (typeof certificate !== "object" || certificate === null || Array.isArray(certificate)) {
      return false;
    }
    const cert = certificate;
    const signature = cert["peerSignature"];
    const agentKey = cert["agentPublicKey"];
    const agent = cert["agent"];
    const encryption = cert["encryptionPublicKey"];
    if (!(signature instanceof Uint8Array) || !(agentKey instanceof Uint8Array) || agentKey.length !== 32 || encryption !== void 0 && encryption !== null && (!(encryption instanceof Uint8Array) || encryption.length !== 32) || !(peerPublicRaw instanceof Uint8Array) || peerPublicRaw.length !== 32 || typeof agent !== "string" || agent !== expectedAgent || !agent.startsWith(deriveId(peerPublicRaw) + "/")) {
      return false;
    }
    const expires = parseInstantMillis(cert["issued"]) + parseDurationMillis(cert["ttl"]);
    if (nowMillis >= expires) {
      return false;
    }
    return Identity.verify(peerPublicRaw, dumps(certificateBody(cert)), signature);
  } catch {
    return false;
  }
}
var AgentIdentity = class _AgentIdentity {
  agentId;
  key;
  peer;
  ttl;
  clock;
  encryptionPublicKey;
  static RETAINED = 256;
  publicRaw;
  current;
  issued;
  /**
   * With `peer`, `ttl`, and `clock` this is a renewing identity
   * (`Identity.renewingSubordinate`, SPEC §4.2, v0.1.13): it re-issues its
   * certificate for the same key at half-life, lazily on every sign and
   * lookup, and keeps up to RETAINED earlier certificates.
   */
  constructor(agentId, key, certificate, peer = null, ttl = null, clock = Date.now, encryptionPublicKey = null) {
    this.agentId = agentId;
    this.key = key;
    this.peer = peer;
    this.ttl = ttl;
    this.clock = clock;
    this.encryptionPublicKey = encryptionPublicKey;
    this.publicRaw = key.publicRaw;
    this.current = certificate;
    this.issued = [certificate];
  }
  /** The newest certificate. */
  get certificate() {
    return this.current;
  }
  /** Re-issues the certificate when half its lifetime has passed; returns whether it did. */
  renewIfDue(nowMillis = this.clock()) {
    if (this.peer === null || this.ttl === null) {
      return false;
    }
    const issued = parseInstantMillis(this.current["issued"]);
    const ttl = parseDurationMillis(this.current["ttl"]);
    if (nowMillis < issued + Math.floor(ttl / 2)) {
      return false;
    }
    const body = agentCertificate(this.agentId, this.publicRaw, instantIso(nowMillis), this.ttl, null, this.encryptionPublicKey);
    this.current = signAgentCertificate(body, this.peer);
    this.issued.push(this.current);
    if (this.issued.length > _AgentIdentity.RETAINED) {
      this.issued.splice(0, this.issued.length - _AgentIdentity.RETAINED);
    }
    return true;
  }
  /** The newest held certificate covering `signingMillis`, or null. */
  certificateCovering(signingMillis) {
    this.renewIfDue();
    for (let i = this.issued.length - 1; i >= 0; i--) {
      try {
        if (certificateCovers(this.issued[i], signingMillis)) {
          return this.issued[i];
        }
      } catch {
      }
    }
    return null;
  }
  sign(message) {
    this.renewIfDue();
    return this.key.sign(message);
  }
};
function seedFromPkcs8(pkcs8) {
  if (pkcs8.length >= 48 && equals(pkcs8.subarray(0, 16), PKCS8_PREFIX)) {
    return pkcs8.slice(16, 48);
  }
  const algorithmAt = 5;
  if (pkcs8.length >= 48 && pkcs8[0] === 48 && pkcs8[2] === 2 && pkcs8[3] === 1 && (pkcs8[4] === 0 || pkcs8[4] === 1) && equals(pkcs8.subarray(algorithmAt, algorithmAt + 7), ED25519_ALGORITHM) && pkcs8[12] === 4 && pkcs8[13] === 34 && pkcs8[14] === 4 && pkcs8[15] === 32) {
    return pkcs8.slice(16, 48);
  }
  throw new Error("not an Ed25519 PKCS#8 private key");
}
var Identity = class _Identity {
  seed;
  publicRaw;
  peerId;
  constructor(seed) {
    this.seed = seed;
    this.publicRaw = cryptoPort().ed25519PublicKey(seed);
    this.peerId = deriveId(this.publicRaw);
  }
  static generate() {
    return new _Identity(cryptoPort().randomBytes(32));
  }
  static fromPkcs8(pkcs8) {
    return new _Identity(seedFromPkcs8(pkcs8));
  }
  /**
   * Ed25519.fromSeed: the identity whose private key is the RFC 8032 32-byte
   * seed (an HKDF output, for instance); the public key follows from it.
   */
  static fromSeed(seed) {
    if (seed.length !== 32) {
      throw new Error(`an Ed25519 seed is 32 bytes, not ${seed.length}`);
    }
    return new _Identity(new Uint8Array(seed));
  }
  sign(message) {
    return cryptoPort().ed25519Sign(this.seed, message);
  }
  /**
   * The AgentID string form: '<peerId>/<localName>'. Throws for a local name that is empty or holds a
   * "/" or a ":", which Java's AgentId grammar refuses and no receiver decodes (HLC round six,
   * 2026-11-08, R5).
   */
  agent(localName) {
    if (localName.length === 0 || localName.includes("/") || localName.includes(":")) {
      throw new Error(`an agent's local name is non-empty and holds no "/" and no ":": ${JSON.stringify(localName)}`);
    }
    return `${this.peerId}/${localName}`;
  }
  /**
   * PeerIdentity.subordinate: certifies a fresh (or given) agent key for
   * '<peerId>/<localName>' from `issued` for `ttl` (java.time text forms).
   */
  subordinate(localName, issued, ttl = "PT1H", key = _Identity.generate()) {
    const body = agentCertificate(this.agent(localName), key.publicRaw, issued, ttl);
    return new AgentIdentity(this.agent(localName), key, signAgentCertificate(body, this));
  }
  /**
   * PeerIdentity.renewingSubordinate (SPEC §4.2, v0.1.13): an agent key whose
   * certificate this peer re-issues at half-life; `encryptionPublicKey`
   * certifies an X25519 key too (SPEC §11a.2a).
   */
  renewingSubordinate(localName, ttl = "PT24H", key = _Identity.generate(), clock = Date.now, encryptionPublicKey = null) {
    const body = agentCertificate(this.agent(localName), key.publicRaw, instantIso(clock()), ttl, null, encryptionPublicKey);
    return new AgentIdentity(this.agent(localName), key, signAgentCertificate(body, this), this, ttl, clock, encryptionPublicKey);
  }
  /** The private key as PKCS#8 DER (version 1, 48 bytes), the form Java's keystore writes. */
  pkcs8() {
    return concat(PKCS8_PREFIX, this.seed);
  }
  /** The public key as X.509 SubjectPublicKeyInfo DER. */
  spki() {
    return concat(SPKI_PREFIX, this.publicRaw);
  }
  static verify(publicRaw, message, signature) {
    if (!(publicRaw instanceof Uint8Array) || !(message instanceof Uint8Array) || !(signature instanceof Uint8Array)) {
      return false;
    }
    return cryptoPort().ed25519Verify(publicRaw, message, signature);
  }
};

// ../../agentspaces-typescript/build/src/seed.js
function schemeOf(seed) {
  return (seed.scheme ?? "tcp").toLowerCase();
}
function seedAddress(seed) {
  const host = seed.host.includes(":") ? `[${seed.host}]` : seed.host;
  return `${host}:${seed.port}${seed.path ?? ""}`;
}
function seedUrl(seed) {
  return `${schemeOf(seed)}://${seedAddress(seed)}`;
}
function parseSeed(text, defaultPort = 7500, defaultScheme = null) {
  let rest = text.trim();
  let scheme = defaultScheme;
  const prefix = /^([a-zA-Z][a-zA-Z0-9+.-]*):\/\//.exec(rest);
  if (prefix) {
    scheme = prefix[1].toLowerCase();
    rest = rest.substring(prefix[0].length);
  }
  let path;
  const bracketEnd = rest.startsWith("[") ? rest.indexOf("]") : -1;
  const slash = rest.indexOf("/", bracketEnd + 1);
  if (slash >= 0) {
    path = rest.substring(slash);
    rest = rest.substring(0, slash);
  }
  let host;
  let port = defaultPort;
  const v6 = /^\[([^\]]+)\](?::(\d+))?$/.exec(rest);
  if (v6) {
    host = v6[1];
    if (v6[2]) {
      port = Number(v6[2]);
    }
  } else {
    const colon = rest.lastIndexOf(":");
    if (colon < 0 || rest.indexOf(":") !== colon) {
      host = rest;
    } else {
      host = rest.substring(0, colon);
      port = Number(rest.substring(colon + 1));
    }
  }
  if (!Number.isInteger(port) || port <= 0 || port > 65535 || host.length === 0) {
    throw new Error(`not a seed address: ${text}`);
  }
  const seed = { host, port };
  if (scheme !== null) {
    seed.scheme = scheme;
  }
  if (path !== void 0 && path.length > 0) {
    seed.path = path;
  }
  return seed;
}

// ../../agentspaces-typescript/build/src/beacon.js
var MAX_DOCUMENT_BYTES = 64 * 1024;
var FORBIDDEN_PARAMETERS = [
  "content-key",
  "contentkey",
  "credential",
  "membership",
  "hints",
  "secret",
  "invite-secret",
  "join-credential"
];
function jsonString(text, signed) {
  let out = '"';
  for (const ch of text) {
    const code = ch.codePointAt(0);
    if (ch === '"') {
      out += '\\"';
    } else if (ch === "\\") {
      out += "\\\\";
    } else if (code < 32) {
      switch (ch) {
        case "\b":
          out += "\\b";
          break;
        case "	":
          out += "\\t";
          break;
        case "\n":
          out += "\\n";
          break;
        case "\f":
          out += "\\f";
          break;
        case "\r":
          out += "\\r";
          break;
        default:
          out += "\\u" + code.toString(16).toUpperCase().padStart(4, "0");
      }
    } else if (signed && (code > 65535 || code >= 55296 && code <= 57343)) {
      for (let i = 0; i < ch.length; i++) {
        out += "\\u" + ch.charCodeAt(i).toString(16).toUpperCase();
      }
    } else {
      out += ch;
    }
  }
  return out + '"';
}
var INT_RANGE = [-(2 ** 31), 2 ** 31 - 1];
var LONG_MIN3 = -(1n << 63n);
var LONG_MAX3 = (1n << 63n) - 1n;
function holdsJavaInteger(value, long) {
  return typeof value === "bigint" ? long && value >= LONG_MIN3 && value <= LONG_MAX3 : typeof value === "number" && (long ? Number.isSafeInteger(value) : Number.isInteger(value) && value >= INT_RANGE[0] && value <= INT_RANGE[1]);
}
function jsonInteger(value, what, long = false) {
  if (!holdsJavaInteger(value, long)) {
    throw new Error(`${what} must be an integer a Java ${long ? "long" : "int"} holds, not ${String(value)}`);
  }
  return String(value);
}
function jsonObject(fields, signed) {
  return "{" + fields.filter(([, v]) => v !== null).map(([k, v]) => jsonString(k, signed) + ":" + v).join(",") + "}";
}
function jsonSortedMap(map2, signed, value) {
  if (map2 === null || map2 === void 0) {
    return null;
  }
  const keys = Object.keys(map2).sort((a, b) => a < b ? -1 : a > b ? 1 : 0);
  return "{" + keys.map((k) => jsonString(k, signed) + ":" + value(map2[k], k)).join(",") + "}";
}
function optionalString(value, what, signed) {
  if (value === null || value === void 0) {
    return null;
  }
  if (typeof value !== "string") {
    throw new Error(`${what} must be a string`);
  }
  return jsonString(value, signed);
}
function jsonSeed(seed, signed) {
  return jsonObject([
    ["transport", optionalString(seed.transport, "seed.transport", signed) ?? "null"],
    ["address", optionalString(seed.address, "seed.address", signed) ?? "null"],
    ["priority", jsonInteger(seed.priority, "seed.priority")]
  ], signed);
}
function jsonGroup(group, signed) {
  if (typeof group.name !== "string") {
    throw new Error("a group needs a name");
  }
  return jsonObject([
    ["name", jsonString(group.name, signed)],
    ["id", optionalString(group.id, "group.id", signed)],
    ["founding", optionalString(group.founding, "group.founding", signed)],
    ["seeds", "[" + (group.seeds ?? []).map((seed) => jsonSeed(seed, signed)).join(",") + "]"],
    ["wire", jsonSortedMap(group.wire, signed, (v, k) => v === null ? "null" : jsonInteger(v, `wire.${k}`))],
    ["multicast", optionalString(group.multicast, "group.multicast", signed)],
    ["parameters", jsonSortedMap(group.parameters, signed, (v, k) => optionalString(v, `parameters.${k}`, signed) ?? "null")],
    ["invite", optionalString(group.invite, "group.invite", signed)]
  ], signed);
}
function documentFields(document, signed) {
  return [
    ["v", jsonInteger(document.v, "v")],
    ["issuer", optionalString(document.issuer, "issuer", signed)],
    ["issuerKey", optionalString(document.issuerKey, "issuerKey", signed)],
    ["issued", optionalString(document.issued, "issued", signed)],
    ["ttl", jsonInteger(document.ttl, "ttl", true)],
    ["groups", "[" + (document.groups ?? []).map((group) => jsonGroup(group, signed)).join(",") + "]"]
  ];
}
function canonicalDocumentBytes(document) {
  return utf8(jsonObject(documentFields(document, true), true));
}
function documentJson(document) {
  return jsonObject([
    ...documentFields(document, false),
    ["signature", optionalString(document.signature, "signature", false)]
  ], false);
}
function refuseForbidden(group) {
  for (const key of Object.keys(group.parameters ?? {})) {
    if (FORBIDDEN_PARAMETERS.includes(key.toLowerCase())) {
      throw new Error(`a beacon document never carries '${key}'`);
    }
  }
}
function textMember(value, what) {
  if (value === null || value === void 0) {
    return null;
  }
  if (typeof value !== "string") {
    throw new Error(`not a beacon document: ${what} is not text`);
  }
  return value;
}
function intMember(value, what) {
  if (value === null || value === void 0) {
    return 0;
  }
  if (!holdsJavaInteger(value, false)) {
    throw new Error(`not a beacon document: ${what} is no integer a Java int holds`);
  }
  return value;
}
function longMember(value, what) {
  if (value === null || value === void 0) {
    return 0;
  }
  if (!holdsJavaInteger(value, true)) {
    throw new Error(`not a beacon document: ${what} is no integer a Java long holds`);
  }
  return value;
}
function listMember(value, what) {
  if (value === null || value === void 0) {
    return [];
  }
  if (!Array.isArray(value)) {
    throw new Error(`not a beacon document: ${what} is not an array`);
  }
  return value;
}
function mapMember(value, what, check) {
  if (value === null || value === void 0) {
    return null;
  }
  if (typeof value !== "object" || Array.isArray(value)) {
    throw new Error(`not a beacon document: ${what} is not an object`);
  }
  const map2 = value;
  for (const key of Object.keys(map2)) {
    check(map2[key], `${what}.${key}`);
  }
  return map2;
}
function parseBeaconDocument(json) {
  const document = readDocument2(typeof json === "string" ? json : fromUtf8(json));
  if (document.signature === null) {
    return document;
  }
  const canonical = documentJson(document);
  if (typeof json === "string" ? canonical !== json : !equals(utf8(canonical), json)) {
    throw new Error("a signed beacon document is not its canonical JSON");
  }
  if (!canonicalBase64(document.signature) || !canonicalBase64(document.issuerKey)) {
    throw new Error("a signed beacon document's signature or key is not canonical base64");
  }
  return document;
}
function exactIntegers(_key, value, context) {
  if (typeof value !== "number") {
    return value;
  }
  const source = context?.source ?? "";
  if (!/^-?\d+$/.test(source)) {
    return Number.NaN;
  }
  return Number.isSafeInteger(value) ? value : BigInt(source);
}
function readDocument2(text) {
  const raw = JSON.parse(text, exactIntegers);
  if (typeof raw !== "object" || raw === null || Array.isArray(raw)) {
    throw new Error("not a beacon document");
  }
  const r = raw;
  const v = intMember(r["v"], "v");
  if (v < 1) {
    throw new Error(`not a beacon document: v=${String(r["v"])}`);
  }
  const groups = [];
  for (const g of listMember(r["groups"], "groups")) {
    if (typeof g !== "object" || g === null || Array.isArray(g)) {
      throw new Error("not a beacon document: a group is not an object");
    }
    const group = g;
    if (typeof group["name"] !== "string") {
      throw new Error("not a beacon document: a group has no name");
    }
    const seeds = [];
    for (const s of listMember(group["seeds"], "seeds")) {
      if (typeof s !== "object" || s === null || Array.isArray(s)) {
        throw new Error("not a beacon document: a seed is not an object");
      }
      const seed = s;
      seeds.push({
        transport: textMember(seed["transport"], "seed.transport"),
        address: textMember(seed["address"], "seed.address"),
        priority: intMember(seed["priority"], "seed.priority")
      });
    }
    const parsed = {
      name: group["name"],
      id: textMember(group["id"], "group.id"),
      founding: textMember(group["founding"], "group.founding"),
      seeds,
      wire: mapMember(group["wire"], "wire", (value, what) => {
        if (value !== null) {
          intMember(value, what);
        }
      }),
      multicast: textMember(group["multicast"], "group.multicast"),
      parameters: mapMember(group["parameters"], "parameters", (value, what) => textMember(value, what)),
      invite: textMember(group["invite"], "group.invite")
    };
    refuseForbidden(parsed);
    groups.push(parsed);
  }
  return {
    v,
    issuer: textMember(r["issuer"], "issuer"),
    issuerKey: textMember(r["issuerKey"], "issuerKey"),
    issued: textMember(r["issued"], "issued"),
    ttl: longMember(r["ttl"], "ttl"),
    groups,
    // Jackson reads a number or a boolean as its text, which is then no canonical JSON
    signature: textMember(r["signature"], "the signature")
  };
}
function canonicalBase64(text) {
  try {
    return text === null || text === void 0 || toBase64(fromBase64(text)) === text;
  } catch {
    return false;
  }
}
function documentSigner(document) {
  if (!document.issuerKey || !document.signature || !document.issuer) {
    return null;
  }
  try {
    const key = fromBase64(document.issuerKey);
    if (key.length !== 32) {
      return null;
    }
    const signer = deriveId(key);
    if (signer !== document.issuer) {
      return null;
    }
    const signature = fromBase64(document.signature);
    return Identity.verify(key, canonicalDocumentBytes(document), signature) ? signer : null;
  } catch {
    return null;
  }
}
var ASPACE = "aspace://";
function bareGroupId(value) {
  if (typeof value !== "string") {
    return null;
  }
  let id = value.trim();
  if (id.toLowerCase().startsWith(ASPACE)) {
    id = id.substring(ASPACE.length);
  }
  const slash = id.indexOf("/");
  if (slash >= 0) {
    id = id.substring(0, slash);
  }
  return id === "" ? null : id;
}
function groupFromDocument(document, options = {}) {
  const wanted = bareGroupId(options.groupId);
  if (wanted !== null) {
    const group = document.groups.find((g) => bareGroupId(g.id) === wanted);
    if (group === void 0) {
      throw new Error(`the beacon document carries no group ${wanted}`);
    }
    return group;
  }
  if (options.name) {
    const group = document.groups.find((g) => g.name === options.name);
    if (group === void 0) {
      throw new Error(`the beacon document carries no group named '${options.name}'`);
    }
    return group;
  }
  if (document.groups.length === 1) {
    return document.groups[0];
  }
  throw new Error(document.groups.length === 0 ? "the beacon document carries no group" : `the beacon document carries ${document.groups.length} groups; say which`);
}
function seedsFor(group, schemes) {
  const wanted = new Set([...schemes].map((s) => s.toLowerCase()));
  const out = [];
  group.seeds.forEach((s, index) => {
    const scheme = (s.transport ?? "tcp").toLowerCase();
    if (!wanted.has(scheme) || s.address === null) {
      return;
    }
    try {
      out.push({ seed: { ...parseSeed(s.address), scheme }, priority: s.priority, index });
    } catch {
    }
  });
  return out.sort((a, b) => a.priority - b.priority || a.index - b.index).map((o) => o.seed);
}
var BeaconUnavailableError = class extends Error {
  constructor(message, options) {
    super(message, options);
    this.name = "BeaconUnavailableError";
  }
};
async function fetchBeaconDocument(url, options = {}) {
  const target = new URL(url);
  if (target.protocol !== "https:" && !(options.allowPlain && target.protocol === "http:")) {
    throw new Error(`refusing to fetch a beacon document over ${target.protocol.replace(":", "")} (set allowPlain for http)`);
  }
  const doFetch = options.fetch ?? fetch;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), options.timeoutMs ?? 1e4);
  let bytes;
  try {
    let response;
    try {
      response = await doFetch(target, {
        signal: controller.signal,
        redirect: "error",
        headers: { accept: "application/json" }
      });
    } catch (e) {
      throw new BeaconUnavailableError(`GET ${target} failed: ${e instanceof Error ? e.message : String(e)}`, { cause: e });
    }
    if (!response.ok) {
      throw new BeaconUnavailableError(`GET ${target} answered ${response.status}`);
    }
    const declared = Number(response.headers.get("content-length") ?? 0);
    if (declared > MAX_DOCUMENT_BYTES) {
      throw new Error(`the beacon document is ${declared} bytes; at most ${MAX_DOCUMENT_BYTES} is read`);
    }
    bytes = await readCapped(response, MAX_DOCUMENT_BYTES, controller);
  } finally {
    clearTimeout(timer);
  }
  const document = parseBeaconDocument(bytes);
  const signer = documentSigner(document);
  if (signer === null) {
    throw new Error(`the beacon document at ${target} does not verify`);
  }
  if (options.beaconPeer && signer !== options.beaconPeer) {
    throw new Error(`the beacon document at ${target} is signed by ${signer}, not the pinned ${options.beaconPeer}`);
  }
  return document;
}
async function readCapped(response, cap, controller) {
  const body = response.body;
  if (body === null) {
    return new Uint8Array(0);
  }
  const chunks = [];
  let total = 0;
  const reader = body.getReader();
  for (; ; ) {
    const { done, value } = await reader.read();
    if (done) {
      break;
    }
    total += value.byteLength;
    if (total > cap) {
      controller.abort();
      throw new Error(`the beacon document exceeds ${cap} bytes`);
    }
    chunks.push(new Uint8Array(value));
  }
  return concat(...chunks);
}

// ../../agentspaces-typescript/build/src/pdt/cids.js
var DAG_CBOR = 113;
var RAW = 85;
var BINARY_LENGTH = 36;
var TEXT_LENGTH = 59;
var B32 = "abcdefghijklmnopqrstuvwxyz234567";
var B32_INDEX = new Map([...B32].map((ch, i) => [ch, i]));
function base32Decode(text) {
  const out = [];
  let buffer = 0, bits = 0;
  for (const ch of text) {
    const value = B32_INDEX.get(ch);
    if (value === void 0) {
      throw new Error(`not a base32 character: ${ch}`);
    }
    buffer = (buffer << 5 | value) & 65535;
    bits += 5;
    if (bits >= 8) {
      out.push(buffer >>> bits - 8 & 255);
      bits -= 8;
    }
  }
  if ((buffer & (1 << bits) - 1) !== 0) {
    throw new Error("base32 padding bits are not zero");
  }
  return Uint8Array.from(out);
}
function parse(cid) {
  if (typeof cid !== "string" || cid.length !== TEXT_LENGTH || cid[0] !== "b") {
    throw new Error(`not a CID: ${String(cid).slice(0, 80)}`);
  }
  const bin = base32Decode(cid.slice(1));
  if (bin.length !== BINARY_LENGTH || bin[0] !== 1 || bin[2] !== 18 || bin[3] !== 32) {
    throw new Error(`not a sha2-256 CIDv1: ${cid}`);
  }
  if (bin[1] !== DAG_CBOR && bin[1] !== RAW) {
    throw new Error(`unknown codec 0x${bin[1].toString(16)} in ${cid}`);
  }
  return { codec: bin[1], digest: bin.subarray(4) };
}
function isCid(cid) {
  if (typeof cid !== "string") {
    return false;
  }
  try {
    parse(cid);
    return true;
  } catch {
    return false;
  }
}

// ../../agentspaces-typescript/build/src/revocation.js
var PEER_STREAM = "revocations";
var CREDENTIAL_STREAM = "credential-revocations";
var STREAMS = [PEER_STREAM, CREDENTIAL_STREAM];
var KEY_COMPROMISE = "key-compromise";
var REASONS = [KEY_COMPROMISE, "retired", "superseded", "privilege-withdrawn", "unspecified"];
var FOUNDER = 3;
var OWN_PEER = 1;
var MAX_ISSUED_SKEW_MILLIS = 10 * 60 * 1e3;
var MAX_RETAINED = 4096;
var hex = (bytes) => toHex(bytes);
function canonicalTarget(target) {
  switch (target["kind"]) {
    case "AGENT":
      return String(target["agent"]);
    case "AGENT_KEY":
      return `${String(target["agent"])}#${hex(target["keyFingerprint"])}`;
    case "X509_LEAF":
      return hex(target["certificateFingerprint"]);
    default:
      return hex(target["credentialHash"]);
  }
}
function revocationId(group, target) {
  return `aspace://${group}/revocation/${String(target["kind"]).toLowerCase()}/${canonicalTarget(target)}`;
}
function validTarget(target) {
  if (typeof target !== "object" || target === null || Array.isArray(target)) {
    return false;
  }
  const t = target;
  const sized = (key) => t[key] instanceof Uint8Array && t[key].length === 32;
  switch (t["kind"]) {
    case "AGENT":
      return typeof t["agent"] === "string";
    case "AGENT_KEY":
      return typeof t["agent"] === "string" && sized("keyFingerprint");
    case "X509_LEAF":
      return sized("certificateFingerprint");
    case "JOIN_CREDENTIAL":
      return sized("credentialHash");
    default:
      return false;
  }
}
function refusesAt(ad, signingMillis) {
  if (ad["reason"] === KEY_COMPROMISE || signingMillis === null) {
    return true;
  }
  return signingMillis >= parseInstantMillis(ad["effectiveFrom"] ?? ad["issued"]);
}
var Registry = class {
  founder;
  group;
  peers = /* @__PURE__ */ new Map();
  credentials = /* @__PURE__ */ new Map();
  constructor(founder, group = () => null) {
    this.founder = founder;
    this.group = group;
  }
  /** Verifies and accepts one rumor payload, a SignedRevocation read strictly (HLC round six, 2026-11-08, F3). */
  accept(stream, payload, nowMillis) {
    const signed = readRecord(payload, SIGNED_REVOCATION);
    return signed !== null && this.acceptSigned(stream, signed, nowMillis);
  }
  exportSigned() {
    return {
      [PEER_STREAM]: [...this.peers.values()].map((x) => x.signed),
      [CREDENTIAL_STREAM]: [...this.credentials.values()].map((x) => x.signed)
    };
  }
  restoreSigned(snapshot, nowMillis) {
    for (const stream of STREAMS)
      for (const signed of snapshot[stream] ?? [])
        this.acceptSigned(stream, signed, nowMillis);
  }
  /**
   * Verifies and accepts one decoded SignedRevocation {adBytes, publicKey, signature}. The
   * revocation its `adBytes` hold reads strictly as the stream's record, a RevocationAdvertisement on
   * the peer stream and a CredentialRevocation on the credential stream (HLC round six, 2026-11-08, F3).
   */
  acceptSigned(stream, signed, nowMillis) {
    const s = conformed(signed, SIGNED_REVOCATION);
    if (s === null || stream !== PEER_STREAM && stream !== CREDENTIAL_STREAM) {
      return false;
    }
    const adBytes = s["adBytes"];
    const key = s["publicKey"];
    const signature = s["signature"];
    const ad = readRecord(adBytes, stream === PEER_STREAM ? REVOCATION_ADVERTISEMENT : CREDENTIAL_REVOCATION);
    if (key.length !== 32 || ad === null) {
      return false;
    }
    const issued = parseInstantMillis(ad["issued"]);
    const group = this.group();
    if (deriveId(key) !== ad["issuer"] || !Identity.verify(key, adBytes, signature) || issued > nowMillis + MAX_ISSUED_SKEW_MILLIS || group !== null && ad["group"] !== group) {
      return false;
    }
    const hash = toHex(cryptoPort().sha256(adBytes));
    if (stream === PEER_STREAM) {
      const founder = this.founder();
      if (founder === null || ad["issuer"] !== founder) {
        return false;
      }
      return keep(this.peers, ad["revoked"], { rank: FOUNDER, issued, hash, ad, signed: s });
    }
    const target = ad["target"];
    if (!validTarget(target) || !REASONS.includes(String(ad["reason"])) || ad["id"] !== revocationId(String(ad["group"]), target)) {
      return false;
    }
    try {
      if (ad["effectiveFrom"] != null && parseInstantMillis(ad["effectiveFrom"]) > issued) {
        return false;
      }
    } catch {
      return false;
    }
    let rank;
    if (ad["issuer"] === this.founder()) {
      rank = FOUNDER;
    } else if ((target["kind"] === "AGENT" || target["kind"] === "AGENT_KEY") && String(target["agent"]).startsWith(`${String(ad["issuer"])}/`)) {
      rank = OWN_PEER;
    } else {
      return false;
    }
    return keep(this.credentials, `${String(target["kind"])}:${canonicalTarget(target)}`, { rank, issued, hash, ad, signed: s });
  }
  peerRevoked(peerId) {
    return this.peers.has(peerId);
  }
  /**
   * RevocationView.refuses: a newly arriving signature by `agentId` is refused
   * when its peer is revoked, or an agent-wide or (given the key) key
   * revocation refuses `signingMillis` under the freeze rule.
   */
  refuses(agentId, agentKey, signingMillis) {
    if (typeof agentId !== "string" || !agentId.includes("/")) {
      return false;
    }
    if (this.peerRevoked(agentId.slice(0, agentId.indexOf("/")))) {
      return true;
    }
    const whole = this.credentials.get(`AGENT:${agentId}`);
    if (whole !== void 0 && refusesAt(whole.ad, signingMillis)) {
      return true;
    }
    if (agentKey instanceof Uint8Array) {
      const fingerprint = toHex(cryptoPort().sha256(agentKey));
      const one = this.credentials.get(`AGENT_KEY:${agentId}#${fingerprint}`);
      if (one !== void 0 && refusesAt(one.ad, signingMillis)) {
        return true;
      }
    }
    return false;
  }
};
function outranks(a, b) {
  if (a.rank !== b.rank)
    return a.rank > b.rank;
  if (a.issued !== b.issued)
    return a.issued > b.issued;
  return a.hash > b.hash;
}
function keep(table, key, candidate) {
  const held = table.get(key);
  if (held === void 0) {
    if (table.size >= MAX_RETAINED) {
      return false;
    }
    table.set(key, candidate);
    return true;
  }
  if (outranks(candidate, held)) {
    table.set(key, candidate);
  }
  return false;
}

// ../../agentspaces-typescript/build/src/serving.js
function javaStringHash(text) {
  let h = 0;
  for (let i = 0; i < text.length; i++) {
    h = Math.imul(h, 31) + text.charCodeAt(i) | 0;
  }
  return h;
}
function javaLongHash(value) {
  const v = BigInt.asUintN(64, BigInt(value));
  return Number(BigInt.asIntN(32, v ^ v >> 32n));
}
function javaBooleanHash(value) {
  return value ? 1231 : 1237;
}
function javaRecordHash(components) {
  let h = 0;
  for (const c of components) {
    h = Math.imul(h, 31) + c | 0;
  }
  return h;
}
function javaObjectsHash(components) {
  let h = 1;
  for (const c of components) {
    h = Math.imul(h, 31) + c | 0;
  }
  return h;
}
function dotHash(dot) {
  return javaRecordHash([javaStringHash(String(dot["replica"] ?? "")), javaLongHash(Number(dot["counter"] ?? 0))]);
}
function dotSetHash(dots) {
  const seen = /* @__PURE__ */ new Set();
  let h = 0;
  for (const dot of Array.isArray(dots) ? dots : []) {
    if (dot === null || typeof dot !== "object") {
      continue;
    }
    const d = dot;
    const key = `${String(d["replica"] ?? "")}\0${Number(d["counter"] ?? 0)}`;
    if (seen.has(key)) {
      continue;
    }
    seen.add(key);
    h = h + dotHash(d) | 0;
  }
  return h;
}
function hlcHash(encoded) {
  const first = encoded.indexOf(":");
  const second = encoded.indexOf(":", first + 1);
  const physicalText = encoded.slice(0, first);
  const physical = /^[0-9]+$/.test(physicalText) ? BigInt(physicalText) : 0n;
  const logical = Number(encoded.slice(first + 1, second)) | 0;
  const node = encoded.slice(second + 1);
  return javaRecordHash([javaLongHash(physical), logical, javaStringHash(node)]);
}
function javaHex(value) {
  return (value >>> 0).toString(16);
}
function stateHash(dto) {
  return javaHex(javaObjectsHash([
    dotSetHash(dto["adds"]),
    dotSetHash(dto["removes"]),
    hlcHash(String(dto["leaseStamp"] ?? "0:0:")),
    javaBooleanHash(Boolean(dto["completed"]))
  ]));
}
function javaDoubleString(value) {
  if (Number.isNaN(value)) {
    return "NaN";
  }
  if (!Number.isFinite(value)) {
    return value > 0 ? "Infinity" : "-Infinity";
  }
  if (value === 0) {
    return Object.is(value, -0) ? "-0.0" : "0.0";
  }
  if (Math.abs(value) === Number.MIN_VALUE) {
    return value > 0 ? "4.9E-324" : "-4.9E-324";
  }
  const magnitude = Math.abs(value);
  if (magnitude >= 1e-3 && magnitude < 1e7) {
    const plain2 = value.toFixed(20).replace(/0+$/, "");
    const shortest = String(value);
    const text = shortest.includes("e") ? plain2 : shortest;
    return text.includes(".") ? text : `${text}.0`;
  }
  const [mantissa, exponent] = value.toExponential().split("e");
  return `${mantissa.includes(".") ? mantissa : `${mantissa}.0`}E${Number(exponent)}`;
}
function numeric(value) {
  return value instanceof CborDouble ? value.value : Number(value ?? 0);
}
function claimHash(claim) {
  return `${Math.trunc(numeric(claim["epoch"]))}:${String(claim["stamp"] ?? "")}:${javaDoubleString(numeric(claim["bid"]))}:${Math.trunc(numeric(claim["expiresAtMillis"]))}`;
}
function digestLines(summary) {
  const keys = [...summary.keys()].sort((a, b) => a < b ? -1 : a > b ? 1 : 0);
  let out = "";
  for (const key of keys) {
    out += `${key}=${summary.get(key)}
`;
  }
  return out;
}
function parseDigestLines(digest) {
  return new Set(new TextDecoder().decode(digest).split("\n"));
}
function adDigest(keys) {
  const lines = utf8(digestLines(keys));
  const hash = cryptoPort().sha256(lines);
  const out = new Uint8Array(hash.length + lines.length);
  out.set(hash, 0);
  out.set(lines, hash.length);
  return out;
}
function parseAdDigestKeys(digest) {
  if (digest.length <= 32) {
    return /* @__PURE__ */ new Set();
  }
  return new Set(new TextDecoder().decode(digest.subarray(32)).split("\n").filter((line) => line.length > 0));
}
function revocationLine(key, adBytes) {
  return `${key}=${[...cryptoPort().sha256(adBytes)].map((b) => b.toString(16).padStart(2, "0")).join("")}`;
}

// ../../agentspaces-typescript/build/src/session.js
var SESSION_HELLO_MAX_AGE_MILLIS = 3e4;
var SESSION_HELLO_RETRY_MILLIS = 5e3;
var SESSION_HINT = "wire.session";
var SESSION_MAC_LENGTH = 32;
var SESSION_INFO = utf8("agentspaces session v1");
function sessionHelloBody(ephemeralKey, nonce, remote, echo) {
  return dumps({ ephemeralKey, nonce, remote, echo });
}
function parseSessionHello(body) {
  const hello = readRecord(body, SESSION_HELLO);
  if (hello === null) {
    return null;
  }
  const key = hello["ephemeralKey"];
  const nonce = hello["nonce"];
  const remote = hello["remote"];
  if (key === null || key.length !== 32 || nonce === null || nonce.length < 16 || nonce.length > 64 || remote === null) {
    return null;
  }
  return { ephemeralKey: key, nonce, remote, echo: hello["echo"] };
}
function deriveSessionKey(ownPrivate, ownPeerId, ownNonce, remoteKey, remotePeerId, remoteNonce) {
  const crypto = cryptoPort();
  const shared = crypto.x25519(ownPrivate, remoteKey);
  const selfFirst = ownPeerId < remotePeerId;
  const first = selfFirst ? ownPeerId : remotePeerId;
  const second = selfFirst ? remotePeerId : ownPeerId;
  const firstNonce = selfFirst ? ownNonce : remoteNonce;
  const secondNonce = selfFirst ? remoteNonce : ownNonce;
  const info = concat(SESSION_INFO, utf8(first), new Uint8Array([0]), utf8(second), new Uint8Array([0]), firstNonce, secondNonce);
  return crypto.hkdfSha256(shared, new Uint8Array(0), info, SESSION_MAC_LENGTH);
}
function encodeSessionFrame(env, key) {
  return dumps({ envelope: env, senderPublicKey: null, signature: cryptoPort().hmacSha256(key, dumps(env)) });
}
var Session = class {
  ownPeerId;
  ephemeralPrivate;
  ephemeralPublic;
  nonce;
  helloSent = false;
  helloSentAtMillis = 0;
  /** Whether this end's hello was the answering one. */
  answered = false;
  remote = null;
  remoteKey = null;
  remoteNonce = null;
  key = null;
  confirmed = false;
  constructor(ownPeerId) {
    this.ownPeerId = ownPeerId;
    const crypto = cryptoPort();
    this.ephemeralPrivate = crypto.randomBytes(32);
    this.ephemeralPublic = crypto.x25519PublicKey(this.ephemeralPrivate);
    this.nonce = crypto.randomBytes(32);
  }
  /** The hello body for the remote peer (opening when `echo` is null, answering otherwise). */
  hello(remote, echo) {
    return sessionHelloBody(this.ephemeralPublic, this.nonce, remote, echo);
  }
  /** Whether an opening hello may go out now (PeerNode.maybeSessionHello's guard). */
  mayOpen(nowMillis) {
    return this.key === null && !this.answered && !(this.helloSent && nowMillis - this.helloSentAtMillis < SESSION_HELLO_RETRY_MILLIS);
  }
  /** Marks a hello as sent. */
  sent(nowMillis, answering) {
    this.helloSent = true;
    this.helloSentAtMillis = nowMillis;
    this.answered = answering;
  }
  /**
   * Takes the remote's half (PeerNode.onSessionHello's core): refuses a second
   * peer or a repeat; applies the tie rule when both ends opened at once; an
   * answer must echo this end's nonce. Returns what to do: "answer" (send the
   * answering hello), "confirmed" (an answer arrived; the key is confirmed),
   * or null (ignore).
   */
  accept(from, hello) {
    if (this.key !== null || this.remote !== null && this.remote !== from) {
      return null;
    }
    const opening = hello.echo === null;
    if (opening) {
      if (this.helloSent && !this.answered && this.ownPeerId < from) {
        return null;
      }
    } else if (!this.helloSent || this.answered || !equals(hello.echo, this.nonce)) {
      return null;
    }
    this.remote = from;
    this.remoteKey = hello.ephemeralKey;
    this.remoteNonce = hello.nonce;
    this.key = deriveSessionKey(this.ephemeralPrivate, this.ownPeerId, this.nonce, hello.ephemeralKey, from, hello.nonce);
    this.confirmed = !opening;
    return opening ? "answer" : "confirmed";
  }
  /** Undoes `accept` when the answer could not be sent, so the opener opens again. */
  retract() {
    this.key = null;
    this.remote = null;
    this.remoteKey = null;
    this.remoteNonce = null;
    this.confirmed = false;
  }
  /** The key to tag a frame for `to` with, or null while unconfirmed or for another peer. */
  keyFor(to, kind) {
    return this.confirmed && this.key !== null && to !== null && to === this.remote && kind !== "SESSION_HELLO" && kind !== "CHANNEL_HELLO" ? this.key : null;
  }
  /** A frame tagged for `to`, or the fully signed frame. */
  encode(env, sign) {
    const key = this.keyFor(env["to"], String(env["kind"]));
    return key === null ? sign(env) : encodeSessionFrame(env, key);
  }
  /** The established session for the decoder, or null. */
  established() {
    return this.key === null || this.remote === null ? null : { peer: this.remote, key: this.key };
  }
};

// ../../agentspaces-typescript/build/src/social.js
var social_exports = {};
__export(social_exports, {
  CODE_LENGTH: () => CODE_LENGTH,
  DEFAULT_HOST: () => DEFAULT_HOST,
  DELEGATED_PREFIX: () => DELEGATED_PREFIX,
  EXPIRY_SKEW_MILLIS: () => EXPIRY_SKEW_MILLIS,
  GroupSecret: () => GroupSecret,
  INVITE_PREFIX: () => INVITE_PREFIX,
  InviteKey: () => InviteKey,
  JOIN_HINT: () => JOIN_HINT,
  SALT: () => SALT,
  SECRET_LENGTH: () => SECRET_LENGTH,
  base32CrockfordDecode: () => base32CrockfordDecode,
  base32CrockfordEncode: () => base32CrockfordEncode,
  credentialHash: () => credentialHash,
  credentialView: () => credentialView,
  delegate: () => delegate,
  delegatedCredentialAdmits: () => delegatedCredentialAdmits,
  delegationGroup: () => delegationGroup,
  delegationHash: () => delegationHash,
  delegationVerifies: () => delegationVerifies,
  delegationView: () => delegationView,
  describeDelegation: () => describeDelegation,
  hintsFor: () => hintsFor,
  issueDelegated: () => issueDelegated,
  parseDelegatedCredential: () => parseDelegatedCredential,
  parseDelegation: () => parseDelegation
});
var CROCKFORD = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
var CROCKFORD_DECODE = /* @__PURE__ */ new Map();
for (let i = 0; i < CROCKFORD.length; i++) {
  CROCKFORD_DECODE.set(CROCKFORD[i], i);
}
CROCKFORD_DECODE.set("O", 0);
CROCKFORD_DECODE.set("I", 1);
CROCKFORD_DECODE.set("L", 1);
function base32CrockfordEncode(bytes) {
  let out = "";
  let buffer = 0;
  let bits = 0;
  for (const b of bytes) {
    buffer = (buffer << 8 | b) & 65535;
    bits += 8;
    while (bits >= 5) {
      out += CROCKFORD[buffer >> bits - 5 & 31];
      bits -= 5;
    }
  }
  if (bits > 0) {
    out += CROCKFORD[buffer << 5 - bits & 31];
  }
  return out;
}
function base32CrockfordDecode(text) {
  const out = [];
  let buffer = 0;
  let bits = 0;
  for (const c of text.toUpperCase()) {
    if (c === "-" || c === " ") {
      continue;
    }
    const value = CROCKFORD_DECODE.get(c);
    if (value === void 0) {
      throw new Error(`not a Crockford base32 character: '${c}'`);
    }
    buffer = (buffer << 5 | value) & 65535;
    bits += 5;
    if (bits >= 8) {
      out.push(buffer >> bits - 8 & 255);
      bits -= 8;
    }
  }
  return Uint8Array.from(out);
}
var SALT = "aspace-inv1";
var SECRET_LENGTH = 16;
var CODE_LENGTH = 10;
var GroupSecret = class _GroupSecret {
  secret;
  constructor(secret) {
    this.secret = secret;
  }
  /** A fresh secret. */
  static random() {
    return new _GroupSecret(cryptoPort().randomBytes(SECRET_LENGTH));
  }
  /** A secret from its 16 bytes. */
  static of(bytes) {
    if (bytes.length !== SECRET_LENGTH) {
      throw new Error(`a group secret is ${SECRET_LENGTH} bytes, not ${bytes.length}`);
    }
    return new _GroupSecret(Uint8Array.from(bytes));
  }
  /** The bytes, a copy. */
  bytes() {
    return Uint8Array.from(this.secret);
  }
  /** The invite signing key's 32-byte Ed25519 seed (RFC 8032 private key). */
  inviteSeed() {
    return this.derive("invite-sign", 32);
  }
  /** The invite signing key pair, as an identity that signs. */
  inviteIdentity() {
    return Identity.fromSeed(this.inviteSeed());
  }
  /** The raw public half of the invite signing key. */
  invitePublicKey() {
    return this.inviteIdentity().publicRaw;
  }
  /** The group's content key, epoch 0, 32 bytes. */
  contentKey() {
    return this.derive("content-key", 32);
  }
  /** The content key as the starter's `content-key` property takes it. */
  contentKeyBase64() {
    return toBase64(this.contentKey());
  }
  /** The lookup code: 80 bits of a one-way derivation, 16 Crockford base32 characters. */
  code() {
    return base32CrockfordEncode(this.derive("lookup", CODE_LENGTH));
  }
  equals(other) {
    return equals(this.secret, other.secret);
  }
  toString() {
    return `GroupSecret[${this.code()}]`;
  }
  derive(info, length2) {
    return cryptoPort().hkdfSha256(this.secret, utf8(SALT), utf8(info), length2);
  }
};
var INVITE_PREFIX = "aspace-inv1-";
var DEFAULT_HOST = "s.agentspaces.dev";
var InviteKey = class _InviteKey {
  secret;
  delegation;
  host;
  code;
  constructor(host, code, secret, delegation = null) {
    this.secret = secret;
    this.delegation = delegation;
    this.host = host.trim().toLowerCase();
    this.code = code.trim().toUpperCase();
  }
  /** A key for a secret at a host (the default beacon when none is given). */
  static of(secret, delegation = null, host = DEFAULT_HOST) {
    return new _InviteKey(host, secret.code(), secret, delegation);
  }
  /** The compact rendering. */
  compact() {
    let out = INVITE_PREFIX + this.code + "-" + base32CrockfordEncode(this.secret.bytes());
    if (this.delegation !== null) {
      out += "-" + base32CrockfordEncode(fromBase64(this.delegation));
    }
    if (this.host !== DEFAULT_HOST) {
      out += "@" + this.host;
    }
    return out;
  }
  /** The URL rendering. */
  url() {
    let out = `https://${this.host}/j/${this.code}#${base32CrockfordEncode(this.secret.bytes())}`;
    if (this.delegation !== null) {
      out += "." + base32CrockfordEncode(fromBase64(this.delegation));
    }
    return out;
  }
  /** The beacon's base URL. */
  beaconUrl(scheme = "https") {
    return `${scheme}://${this.host}`;
  }
  /** The document URL at the beacon (`/j/<code>`), what the server receives. */
  documentUrl(scheme = "https") {
    return `${scheme}://${this.host}/j/${this.code}`;
  }
  /** The same key with a delegation. */
  withDelegation(delegation) {
    return new _InviteKey(this.host, this.code, this.secret, delegation);
  }
  /** The same key at another host (a self-hosted beacon). */
  withHost(host) {
    return new _InviteKey(host, this.code, this.secret, this.delegation);
  }
  /**
   * Parses either rendering; spaces, line wraps, and case are forgiven. The
   * code must be the one the secret derives, else the text is not a key.
   */
  static parse(text) {
    let t = text.trim();
    const lower = t.toLowerCase();
    if (lower.startsWith("https://") || lower.startsWith("http://")) {
      return _InviteKey.parseUrl(t);
    }
    t = t.replace(/[ \n\r\t]/g, "");
    if (!t.toLowerCase().startsWith(INVITE_PREFIX)) {
      throw new Error(`not an invite key: it does not start with ${INVITE_PREFIX}`);
    }
    let rest = t.substring(INVITE_PREFIX.length);
    let host = DEFAULT_HOST;
    const at = rest.lastIndexOf("@");
    if (at >= 0) {
      host = rest.substring(at + 1).trim();
      rest = rest.substring(0, at);
    }
    const segments = rest.split("-");
    if (segments.length < 2 || segments.length > 3) {
      throw new Error("not an invite key: expected code-secret[-delegation]");
    }
    const secret = secretOf(segments[1]);
    const code = segments[0].toUpperCase();
    if (code !== secret.code()) {
      throw new Error("not an invite key: the code does not belong to the secret");
    }
    const delegation = segments.length === 3 ? toBase64(base32CrockfordDecode(segments[2])) : null;
    return new _InviteKey(host, code, secret, delegation);
  }
  static parseUrl(text) {
    const url = new URL(text.replace(/ /g, ""));
    const path = url.pathname;
    const j = path.indexOf("/j/");
    const fragment = url.hash.startsWith("#") ? url.hash.substring(1) : url.hash;
    if (j < 0 || fragment.trim() === "") {
      throw new Error("not an invite link: expected https://host/j/<code>#<secret>");
    }
    let code = path.substring(j + 3);
    const slash = code.indexOf("/");
    if (slash >= 0) {
      code = code.substring(0, slash);
    }
    const dot = fragment.indexOf(".");
    const secret = secretOf(dot < 0 ? fragment : fragment.substring(0, dot));
    if (code.toUpperCase() !== secret.code()) {
      throw new Error("not an invite link: the code does not belong to the secret");
    }
    const delegation = dot < 0 ? null : toBase64(base32CrockfordDecode(fragment.substring(dot + 1)));
    const host = url.hostname + (url.port !== "" && url.port !== "443" ? ":" + url.port : "");
    return new _InviteKey(host, code, secret, delegation);
  }
  toString() {
    return `${INVITE_PREFIX}${this.code}-\u2026${this.host === DEFAULT_HOST ? "" : "@" + this.host}`;
  }
};
function secretOf(segment) {
  const bytes = base32CrockfordDecode(segment);
  if (bytes.length !== SECRET_LENGTH) {
    throw new Error(`not an invite key: the secret is ${bytes.length} bytes`);
  }
  return GroupSecret.of(bytes);
}
var JOIN_HINT = "aspace:join";
var DELEGATED_PREFIX = "d1:";
var EXPIRY_SKEW_MILLIS = 10 * 60 * 1e3;
function delegationRecord(d) {
  return {
    founderKey: d.founderKey,
    inviteKey: d.inviteKey,
    group: d.group,
    notAfterMillis: d.notAfterMillis,
    label: d.label,
    signature: d.signature
  };
}
function delegationView(inviteKey, group, notAfterMillis, label) {
  return dumps({ inviteKey, group, notAfterMillis, label });
}
function credentialView(candidate, group) {
  return dumps({ candidate, group });
}
function delegationOf(value) {
  return {
    founderKey: value["founderKey"],
    inviteKey: value["inviteKey"],
    group: value["group"],
    notAfterMillis: Number(value["notAfterMillis"]),
    label: value["label"] ?? "",
    signature: value["signature"]
  };
}
function parseDelegation(delegation) {
  try {
    const value = readRecord(fromBase64(delegation.trim()), DELEGATION);
    return value === null || !complete(value) ? null : delegationOf(value);
  } catch {
    return null;
  }
}
function complete(value) {
  return value["founderKey"] !== null && value["inviteKey"] !== null && value["group"] !== null && value["signature"] !== null;
}
function parseDelegatedCredential(credential) {
  try {
    const value = readRecord(fromBase64(stripPrefix(credential.trim())), DELEGATED_CREDENTIAL);
    const delegation = value?.["delegation"];
    if (value === null || delegation === null || delegation === void 0 || !complete(delegation) || value["signature"] === null) {
      return null;
    }
    return { delegation: delegationOf(delegation), signature: value["signature"] };
  } catch {
    return null;
  }
}
function describeDelegation(delegation) {
  const d = parseDelegation(delegation);
  if (d === null) {
    return null;
  }
  return {
    founder: deriveId(d.founderKey),
    inviteKey: d.inviteKey,
    group: d.group,
    notAfterMillis: d.notAfterMillis,
    label: d.label
  };
}
function delegationGroup(delegation) {
  const d = parseDelegation(delegation);
  if (d === null) {
    throw new Error("not a delegation");
  }
  return d.group;
}
function delegate(founder, group, inviteKey, notAfterMillis, label) {
  if (inviteKey.length !== 32) {
    throw new Error("an invite key is a raw 32-byte Ed25519 public key");
  }
  const signature = founder.sign(delegationView(inviteKey, group, notAfterMillis, label));
  return toBase64(dumps(delegationRecord({
    founderKey: founder.publicRaw,
    inviteKey,
    group,
    notAfterMillis,
    label,
    signature
  })));
}
function issueDelegated(delegation, inviteSeed, candidate) {
  const parsed = parseDelegation(delegation);
  if (parsed === null) {
    throw new Error("not a delegation string");
  }
  const signer = inviteSeed instanceof Identity ? inviteSeed : Identity.fromSeed(inviteSeed);
  const signature = signer.sign(credentialView(candidate, parsed.group));
  return DELEGATED_PREFIX + toBase64(dumps({ delegation: delegationRecord(parsed), signature }));
}
function credentialHash(credential) {
  return sha2562(fromBase64(stripPrefix(credential.trim())));
}
function delegationHash(delegationOrCredential) {
  const trimmed = delegationOrCredential.trim();
  const delegation = trimmed.startsWith(DELEGATED_PREFIX) ? parseDelegatedCredential(trimmed)?.delegation ?? null : parseDelegation(trimmed);
  return delegation === null ? null : sha2562(dumps(delegationRecord(delegation)));
}
function delegatedCredentialAdmits(credential, candidate, groupAdIssuer, groupId, nowMillis = Date.now()) {
  const parsed = parseDelegatedCredential(credential);
  if (parsed === null || !credential.trim().startsWith(DELEGATED_PREFIX)) {
    return false;
  }
  if (!delegationVerifies(parsed.delegation, groupAdIssuer, groupId, nowMillis)) {
    return false;
  }
  return Identity.verify(parsed.delegation.inviteKey, credentialView(candidate, groupId), parsed.signature);
}
function delegationVerifies(delegation, groupAdIssuer, groupId, nowMillis = Date.now()) {
  if (delegation.founderKey.length !== 32 || delegation.inviteKey.length !== 32) {
    return false;
  }
  if (deriveId(delegation.founderKey) !== groupAdIssuer || delegation.group !== groupId) {
    return false;
  }
  if (nowMillis - EXPIRY_SKEW_MILLIS > delegation.notAfterMillis) {
    return false;
  }
  return Identity.verify(delegation.founderKey, delegationView(delegation.inviteKey, delegation.group, delegation.notAfterMillis, delegation.label), delegation.signature);
}
function hintsFor(key, delegation, self) {
  return { [JOIN_HINT]: issueDelegated(delegation, key.secret.inviteSeed(), self) };
}
function stripPrefix(encoded) {
  return encoded.startsWith(DELEGATED_PREFIX) ? encoded.substring(DELEGATED_PREFIX.length) : encoded;
}
function sha2562(bytes) {
  return cryptoPort().sha256(bytes);
}

// ../../agentspaces-typescript/build/src/warrants.js
var SPACE = "warrants";
var ROLES_HINT = "aspace:roles";
var AUTHZ_HINT = "wire.authz";
var AUTHZ_HINT_VALUE = "1";
var SIGNING_LABEL = "aspace-warrants-v1";
var BOOK_TYPE = "ai.badmonkey.agentspaces.api.warrants.RoleBook#v1";
var GRANT_TYPE = "ai.badmonkey.agentspaces.api.warrants.RoleGrant#v1";
var CREDENTIAL_TYPE = "ai.badmonkey.agentspaces.space.replicated.SpaceCredential#v1";
var MAX_DRIFT_MILLIS2 = 10 * 60 * 1e3;
var DEFAULT_GRANT_LIFETIME_MILLIS = 7 * 24 * 3600 * 1e3;
var MAX_GRANT_LIFETIME_MILLIS = 30 * 24 * 3600 * 1e3;
var BOOK_LEASE_MILLIS = 365 * 24 * 3600 * 1e3;
var RENEW_EVERY_MILLIS = 24 * 3600 * 1e3;
var MAX_CHAIN = 4;
var MAX_HINT_GRANTS = 4;
var MAX_HINT_BYTES = 2048;
var PEER_PREFIX = "peer:";
var AGENT_PREFIX = "agent:";
var DELEGATION_PREFIX = "delegation:";
var PEER_ASKS = "*";
var NANOS_PER_MILLI = 1000000n;
var MAX_DRIFT_NANOS = BigInt(MAX_DRIFT_MILLIS2) * NANOS_PER_MILLI;
var MAX_GRANT_LIFETIME_NANOS = BigInt(MAX_GRANT_LIFETIME_MILLIS) * NANOS_PER_MILLI;
var BUILT_IN_ROLES = ["officer", "steward", "member", "observer"];
var OFFICER = "officer";
var STEWARD = "steward";
var MEMBER = "member";
var OBSERVER = "observer";
var CUSTOM_ROLE_NAME = /^[a-z][a-z0-9._-]{0,63}$/;
function validRoleName(name) {
  return typeof name === "string" && CUSTOM_ROLE_NAME.test(name);
}
function isBuiltInRole(name) {
  return BUILT_IN_ROLES.includes(name);
}
var POSTURES = ["open", "guarded", "closed"];
function isPosture(name) {
  return typeof name === "string" && POSTURES.includes(name);
}
function memberMay(posture, verb, whose) {
  if (posture === "closed") {
    return false;
  }
  switch (verb) {
    case READ:
      return true;
    case WRITE:
      return whose === OWN;
    case TAKE:
      return posture === "open" || whose === OWN;
    default:
      return false;
  }
}
var READ = "read";
var WRITE = "write";
var TAKE = "take";
var OP = "op";
var OWN = "own";
var ANY = "any";
var STAMP = "stamp";
var EVERY_SPACE = "*";
var MAX_SPACE = 128;
var MAX_KIND = 256;
var MAX_TAG = 64;
var MAX_STAMP = 16;
var MAX_SCOPE = 256;
var MAX_TEXT = 1024;
var OPERATIONS = [
  "RAFT_VOTER",
  "RAFT_CLIENT",
  "DIRECTIVE_ISSUER",
  "CONNECTOR_SERVE",
  "KEY_HOLDER",
  "SPACE_WRITE",
  "SPACE_TAKE",
  "VOTE",
  "MODEL_SERVE",
  "KEY_ROTATE",
  "CONNECTOR_INVOKE",
  "CONTENT_FETCH",
  "SPACE_READ"
];
var JAVA_WHITESPACE2 = /[\t\n\v\f\r\x1c-\x20\u1680\u2000-\u2006\u2008-\u200a\u2028\u2029\u205f\u3000]/;
function validSpace(space) {
  return typeof space === "string" && space.length > 0 && space.length <= MAX_SPACE && !JAVA_WHITESPACE2.test(space) && !/[/,*]/.test(space);
}
function validKind(kind) {
  return typeof kind === "string" && kind.length > 0 && kind.length <= MAX_KIND && !JAVA_WHITESPACE2.test(kind) && !kind.includes(",");
}
function validTag(tag) {
  return typeof tag === "string" && tag.length > 0 && tag.length <= MAX_TAG && !JAVA_WHITESPACE2.test(tag) && !tag.includes(",");
}
function validScope(scope) {
  return typeof scope === "string" && scope.length > 0 && scope.length <= MAX_SCOPE && !JAVA_WHITESPACE2.test(scope);
}
function keyOrder(a, b) {
  const x = utf8(a), y = utf8(b);
  return x.length - y.length || compare(x, y);
}
function bytewise(a, b) {
  return compare(utf8(a), utf8(b));
}
function canonicalAndDistinct(items) {
  for (let i = 1; i < items.length; i++) {
    if (keyOrder(items[i - 1], items[i]) >= 0) {
      return false;
    }
  }
  return true;
}
function tagsProblem(tags, field) {
  if (tags.length === 0) {
    return `${field} is absent rather than empty`;
  }
  if (tags.length > MAX_STAMP) {
    return `${field} holds at most ${MAX_STAMP} tags`;
  }
  for (const tag of tags) {
    if (!validTag(tag)) {
      return `${field} holds tag keys of 1 to ${MAX_TAG} characters with no white space or ',': ${tag}`;
    }
  }
  return null;
}
var PermissionSyntaxError = class extends Error {
  text;
  position;
  expected;
  constructor(text, position, expected) {
    super(`permission '${text}' at ${position}: expected ${expected}`);
    this.text = text;
    this.position = position;
    this.expected = expected;
    this.name = "PermissionSyntaxError";
  }
};
var Permission = class _Permission {
  verb;
  space;
  kind;
  whose;
  stamp;
  op;
  scope;
  constructor(verb, space, kind, whose, stamp, op, scope) {
    this.verb = verb;
    this.space = space;
    this.kind = kind;
    this.whose = whose;
    this.stamp = stamp;
    this.op = op;
    this.scope = scope;
  }
  /** A data permission; the stamp is put in canonical order. Throws RangeError for what Java's constructor refuses. */
  static of(verb, space, kind, whose, stamp = null) {
    const sorted = stamp === null ? null : [...stamp].sort(keyOrder);
    const p = new _Permission(verb, space, kind, whose, sorted, null, null);
    const problem = permissionProblem(p);
    if (problem !== null) {
      throw new RangeError(problem);
    }
    return p;
  }
  /** An operation permission. */
  static operation(op, scope = null) {
    const p = new _Permission(OP, null, null, null, null, op, scope);
    const problem = permissionProblem(p);
    if (problem !== null) {
      throw new RangeError(problem);
    }
    return p;
  }
  /** Whether this is an `op` permission. */
  get isOperation() {
    return this.verb === OP;
  }
  /** The canonical text: the grammar's form with `own` or `any` always named. */
  text() {
    if (this.isOperation) {
      return this.scope === null ? `${OP} ${this.op}` : `${OP} ${this.op} ${this.scope}`;
    }
    let out = `${this.verb} ${this.space}`;
    if (this.kind !== null) {
      out += `/${this.kind}`;
    }
    out += ` ${this.whose}`;
    if (this.stamp !== null) {
      out += ` ${STAMP} ${this.stamp.join(",")}`;
    }
    return out;
  }
  toString() {
    return this.text();
  }
  /** The canonical CBOR form, in wire order, absent fields omitted. */
  toDict() {
    const out = { v: 1, verb: this.verb };
    if (this.space !== null)
      out["space"] = this.space;
    if (this.kind !== null)
      out["kind"] = this.kind;
    if (this.whose !== null)
      out["whose"] = this.whose;
    if (this.stamp !== null)
      out["stamp"] = [...this.stamp];
    if (this.op !== null)
      out["op"] = this.op;
    if (this.scope !== null)
      out["scope"] = this.scope;
    return out;
  }
  /** The permission a conformed {@link PERMISSION} map holds. */
  static fromDict(d) {
    const str2 = (key) => d[key] === void 0 || d[key] === null ? null : String(d[key]);
    const stamp = Array.isArray(d["stamp"]) ? d["stamp"].map(String) : null;
    return new _Permission(String(d["verb"]), str2("space"), str2("kind"), str2("whose"), stamp, str2("op"), str2("scope"));
  }
  equals(other) {
    return this.text() === other.text();
  }
  /**
   * Reads a permission text: tokens separated by spaces or tabs; `read` and `take` default to `any`, `write` to `own`.
   * Throws {@link PermissionSyntaxError} at the position of the first token the grammar refuses.
   */
  static parse(text) {
    if (text.length > MAX_TEXT) {
      throw new PermissionSyntaxError(text, MAX_TEXT, `at most ${MAX_TEXT} characters`);
    }
    const tokens = tokensOf(text);
    let at = 0;
    if (tokens.length === 0) {
      throw new PermissionSyntaxError(text, text.length, "read, write, take or op");
    }
    const verb = tokens[at++];
    if (verb.value === OP) {
      const name = next(tokens, at++, text, "an operation name");
      if (!OPERATIONS.includes(name.value)) {
        throw new PermissionSyntaxError(text, name.position, "an operation name");
      }
      let scope = null;
      if (at < tokens.length) {
        const s = tokens[at++];
        if (!validScope(s.value)) {
          throw new PermissionSyntaxError(text, s.position, `a scope of 1 to ${MAX_SCOPE} characters`);
        }
        scope = s.value;
      }
      if (at < tokens.length) {
        throw new PermissionSyntaxError(text, tokens[at].position, "the end of the permission");
      }
      return _Permission.operation(name.value, scope);
    }
    if (verb.value !== READ && verb.value !== WRITE && verb.value !== TAKE) {
      throw new PermissionSyntaxError(text, verb.position, "read, write, take or op");
    }
    const target = next(tokens, at++, text, "a space name or *");
    const slash = target.value.indexOf("/");
    const space = slash < 0 ? target.value : target.value.substring(0, slash);
    if (space !== EVERY_SPACE && !validSpace(space)) {
      throw new PermissionSyntaxError(text, target.position, "a space name or *");
    }
    let kind = null;
    if (slash >= 0) {
      kind = target.value.substring(slash + 1);
      if (!validKind(kind)) {
        throw new PermissionSyntaxError(text, target.position + slash + 1, `a kind of 1 to ${MAX_KIND} characters`);
      }
    }
    let whose = verb.value === WRITE ? OWN : ANY;
    if (at < tokens.length && (tokens[at].value === OWN || tokens[at].value === ANY)) {
      const w = tokens[at++];
      if (verb.value === WRITE && w.value === ANY) {
        throw new PermissionSyntaxError(text, w.position, "own (a write is always own)");
      }
      whose = w.value;
    }
    let stamp = null;
    if (at < tokens.length && tokens[at].value === STAMP) {
      const keyword = tokens[at++];
      if (verb.value !== WRITE) {
        throw new PermissionSyntaxError(text, keyword.position, "the end of the permission (only a write stamps)");
      }
      const tags = next(tokens, at++, text, "one or more tag keys separated by ','");
      stamp = [];
      const seen = /* @__PURE__ */ new Set();
      let offset = 0;
      for (const tag of tags.value.split(",")) {
        const fresh = !seen.has(tag);
        seen.add(tag);
        if (!validTag(tag) || !fresh || seen.size > MAX_STAMP) {
          throw new PermissionSyntaxError(text, tags.position + offset, `a distinct tag key of 1 to ${MAX_TAG} characters (at most ${MAX_STAMP})`);
        }
        stamp.push(tag);
        offset += tag.length + 1;
      }
    }
    if (at < tokens.length) {
      const extra = tokens[at];
      const expected = stamp !== null ? "the end of the permission" : verb.value === WRITE ? "own, stamp or the end of the permission" : "own, any or the end of the permission";
      throw new PermissionSyntaxError(text, extra.position, expected);
    }
    return _Permission.of(verb.value, space, kind, whose, stamp);
  }
};
function tokensOf(text) {
  const out = [];
  let i = 0;
  while (i < text.length) {
    const c = text[i];
    if (c === " " || c === "	") {
      i++;
      continue;
    }
    const start = i;
    while (i < text.length && text[i] !== " " && text[i] !== "	") {
      i++;
    }
    out.push({ value: text.substring(start, i), position: start });
  }
  return out;
}
function next(tokens, at, text, expected) {
  if (at >= tokens.length) {
    throw new PermissionSyntaxError(text, text.length, expected);
  }
  return tokens[at];
}
function permissionProblem(p) {
  switch (p.verb) {
    case READ:
    case WRITE:
    case TAKE: {
      if (p.op !== null || p.scope !== null)
        return `a ${p.verb} permission names no op and no scope`;
      if (!(validSpace(p.space) || p.space === EVERY_SPACE)) {
        return `permission.space is * or 1 to ${MAX_SPACE} characters with no white space, '/' or ',': ${p.space}`;
      }
      if (p.kind !== null && !validKind(p.kind))
        return `permission.kind is 1 to ${MAX_KIND} characters: ${p.kind}`;
      if (p.whose !== OWN && p.whose !== ANY)
        return `permission.whose is own or any: ${p.whose}`;
      if (p.verb === WRITE && p.whose !== OWN)
        return "a write is always own";
      if (p.stamp !== null) {
        if (p.verb !== WRITE)
          return "only a write stamps attested tags";
        const problem = tagsProblem(p.stamp, "permission.stamp");
        if (problem !== null)
          return problem;
        if (!canonicalAndDistinct(p.stamp))
          return "permission.stamp is distinct and in canonical order";
      }
      return null;
    }
    case OP:
      if (p.space !== null || p.kind !== null || p.whose !== null || p.stamp !== null) {
        return "an op permission names no space, kind, whose or stamp";
      }
      if (p.op === null || !OPERATIONS.includes(p.op))
        return `permission.op is an operation: ${p.op}`;
      if (p.scope !== null && !validScope(p.scope))
        return `permission.scope is 1 to ${MAX_SCOPE} characters: ${p.scope}`;
      return null;
    default:
      return `permission.verb is read, write, take or op: ${p.verb}`;
  }
}
var PEER_ID = /^z[1-9A-HJ-NP-Za-km-z]{20,64}$/;
var LOCAL_NAME = /^[^ \t\n\x0b\f\r/:]{1,128}$/;
var SHA256_HEX = /^[0-9a-f]{64}$/;
function peerSubject(peer) {
  return PEER_PREFIX + peer;
}
function agentSubject(agent) {
  return AGENT_PREFIX + agent;
}
function delegationSubject(hash) {
  if (hash.length !== 32) {
    throw new RangeError("a delegation hash is 32 bytes");
  }
  return DELEGATION_PREFIX + toHex(hash);
}
function isPeerSubject(subject) {
  return typeof subject === "string" && subject.startsWith(PEER_PREFIX) && PEER_ID.test(subject.substring(PEER_PREFIX.length));
}
function isAgentSubject(subject) {
  if (typeof subject !== "string" || !subject.startsWith(AGENT_PREFIX)) {
    return false;
  }
  const agent = subject.substring(AGENT_PREFIX.length);
  const slash = agent.indexOf("/");
  return slash > 0 && PEER_ID.test(agent.substring(0, slash)) && LOCAL_NAME.test(agent.substring(slash + 1));
}
function isDelegationSubject(subject) {
  return typeof subject === "string" && subject.startsWith(DELEGATION_PREFIX) && SHA256_HEX.test(subject.substring(DELEGATION_PREFIX.length));
}
function isSubject(subject) {
  return isPeerSubject(subject) || isAgentSubject(subject) || isDelegationSubject(subject);
}
function namesSigner(subject, peer) {
  return subject === peerSubject(peer) || subject.startsWith(`${AGENT_PREFIX}${peer}/`);
}
function peerOf(agent) {
  const slash = agent.indexOf("/");
  return slash < 0 ? agent : agent.substring(0, slash);
}
function localOf(agent) {
  const slash = agent.indexOf("/");
  return slash < 0 ? "" : agent.substring(slash + 1);
}
var STRING = "String";
var STRINGS = { listOf: "String" };
function checkPermission(value) {
  if (value["v"] !== 1) {
    return false;
  }
  return permissionProblem(Permission.fromDict(value)) === null;
}
var PERMISSION = {
  record: "Permission",
  fields: [
    ["v", "int"],
    ["verb", STRING, "nonNull"],
    ["space", STRING, "omitNull"],
    ["kind", STRING, "omitNull"],
    ["whose", STRING, "omitNull"],
    ["stamp", STRINGS, "omitNull"],
    ["op", STRING, "omitNull"],
    ["scope", STRING, "omitNull"]
  ],
  check: checkPermission
};
var MAX_OFFICERS = 4;
var MAX_ROLES = 32;
var MAX_PERMISSIONS = 64;
var MAX_SPACES = 128;
var MAX_SAY = 200;
var MAX_DELEGATION_KEYS = 8;
var MAX_BOOK_BYTES = 32 * 1024;
var MAX_GRANT_ROLES = 8;
var KEY_HEX = /^[0-9a-f]{64}$/;
var CUSTOM_ROLE = {
  record: "RoleBook.CustomRole",
  fields: [["say", STRING, "nonNull"], ["grants", { listOf: PERMISSION }, "nonNull"]],
  check: (value) => {
    const say = value["say"];
    const grants = value["grants"].map(Permission.fromDict);
    if (say.length > MAX_SAY || grants.length > MAX_PERMISSIONS) {
      return false;
    }
    const seen = /* @__PURE__ */ new Set();
    for (const p of grants) {
      if (seen.has(p.text()) || p.space === SPACE) {
        return false;
      }
      seen.add(p.text());
    }
    return true;
  }
};
var SPACE_RULE = {
  record: "RoleBook.SpaceRule",
  fields: [["posture", STRING, "nonNull"], ["attested", STRINGS, "omitNull"]],
  check: (value) => {
    if (!isPosture(value["posture"])) {
      return false;
    }
    const attested = value["attested"];
    return attested === void 0 || tagsProblem(attested, "space.attested") === null && canonicalAndDistinct(attested);
  }
};
function keyChecks(value) {
  const key = value["issuerKey"];
  const sig = value["sig"];
  return key.length === 32 && deriveId(key) === value["issuer"] && (sig === void 0 || sig instanceof Uint8Array && sig.length === 64);
}
function bigOf(value) {
  return typeof value === "bigint" ? value : BigInt(value);
}
function checkBook(value) {
  if (value["v"] !== 1 || bigOf(value["version"]) < 1n || !isPosture(value["default"])) {
    return false;
  }
  const officers = value["officers"];
  if (officers.length > MAX_OFFICERS || !canonicalAndDistinct(officers) || !officers.every((o) => isPeerSubject(o) || isAgentSubject(o))) {
    return false;
  }
  const roles = value["roles"];
  const roleNames = Object.keys(roles);
  if (roleNames.length > MAX_ROLES || roleNames.some((name) => !validRoleName(name) || isBuiltInRole(name))) {
    return false;
  }
  const spaces = value["spaces"];
  const spaceNames = Object.keys(spaces);
  if (spaceNames.length > MAX_SPACES || spaceNames.some((name) => !validSpace(name) || name === SPACE)) {
    return false;
  }
  const keys = value["delegationKeys"];
  if (keys !== void 0 && (keys.length === 0 || keys.length > MAX_DELEGATION_KEYS || !canonicalAndDistinct(keys) || !keys.every((k) => KEY_HEX.test(k)))) {
    return false;
  }
  return keyChecks(value);
}
var ROLE_BOOK = {
  record: "RoleBook",
  fields: [
    ["v", "int"],
    ["group", "id", "nonNull"],
    ["version", "long"],
    ["issuedAt", "stamp", "nonNull"],
    ["default", STRING, "nonNull"],
    ["officers", STRINGS, "nonNull"],
    ["roles", { mapOf: CUSTOM_ROLE }, "nonNull"],
    ["spaces", { mapOf: SPACE_RULE }, "nonNull"],
    ["delegationKeys", STRINGS, "omitNull"],
    ["issuer", "id", "nonNull"],
    ["issuerKey", "bytes", "nonNull"],
    ["sig", "bytes", "omitNull"]
  ],
  check: checkBook
};
function instantNanos(text) {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d{1,9}))?Z$/.exec(text);
  if (match === null) {
    throw new RangeError(`not an instant: ${text}`);
  }
  const [, y, mo, d, h, mi, s, fraction] = match;
  const date = /* @__PURE__ */ new Date(0);
  date.setUTCFullYear(Number(y), Number(mo) - 1, Number(d));
  date.setUTCHours(Number(h), Number(mi), Number(s), 0);
  return BigInt(date.getTime()) * NANOS_PER_MILLI + BigInt((fraction ?? "").padEnd(9, "0") || "0");
}
function checkGrant(value) {
  if (value["v"] !== 1 || !isSubject(value["subject"])) {
    return false;
  }
  const roles = value["roles"];
  if (roles.length > MAX_GRANT_ROLES || !canonicalAndDistinct(roles) || !roles.every(validRoleName)) {
    return false;
  }
  if (roles.includes(OFFICER) && isDelegationSubject(value["subject"])) {
    return false;
  }
  if (bigOf(value["book"]) < 0n || bigOf(value["version"]) < 1n) {
    return false;
  }
  const notBefore = instantNanos(value["notBefore"]);
  const notAfter = instantNanos(value["notAfter"]);
  if (notAfter <= notBefore || notAfter > notBefore + MAX_GRANT_LIFETIME_NANOS) {
    return false;
  }
  return keyChecks(value);
}
var ROLE_GRANT = {
  record: "RoleGrant",
  fields: [
    ["v", "int"],
    ["group", "id", "nonNull"],
    ["subject", STRING, "nonNull"],
    ["roles", STRINGS, "nonNull"],
    ["book", "long"],
    ["version", "long"],
    ["issuedAt", "stamp", "nonNull"],
    ["notBefore", "Instant", "nonNull"],
    ["notAfter", "Instant", "nonNull"],
    ["issuer", "id", "nonNull"],
    ["issuerKey", "bytes", "nonNull"],
    ["sig", "bytes", "omitNull"]
  ],
  check: checkGrant
};
var RoleBook = class {
  dict;
  bytes;
  group;
  version;
  issuedAt;
  defaultPosture;
  officers;
  roles;
  spaces;
  delegationKeys;
  issuer;
  issuerKey;
  sig;
  constructor(dict, bytes) {
    this.dict = dict;
    this.bytes = bytes;
    this.group = dict["group"];
    this.version = bigOf(dict["version"]);
    this.issuedAt = dict["issuedAt"];
    this.defaultPosture = dict["default"];
    this.officers = dict["officers"];
    const roles = /* @__PURE__ */ new Map();
    for (const [name, role] of Object.entries(dict["roles"])) {
      const r = role;
      roles.set(name, { say: r["say"], grants: r["grants"].map(Permission.fromDict) });
    }
    this.roles = roles;
    const spaces = /* @__PURE__ */ new Map();
    for (const [name, rule] of Object.entries(dict["spaces"])) {
      const r = rule;
      spaces.set(name, { posture: r["posture"], attested: r["attested"] ?? null });
    }
    this.spaces = spaces;
    this.delegationKeys = dict["delegationKeys"] ?? null;
    this.issuer = dict["issuer"];
    this.issuerKey = dict["issuerKey"];
    this.sig = dict["sig"] ?? null;
  }
  /** The posture of a space under this book: its own, else the book's default. */
  postureOf(space) {
    return this.spaces.get(space)?.posture ?? this.defaultPosture;
  }
  /** The attested tags of a space under this book; empty when it lists none. */
  attestedOf(space) {
    return this.spaces.get(space)?.attested ?? [];
  }
  /** Whether the book trusts a key to sign delegations (D25): the raw key as lower-case hex. */
  trustsDelegationKey(keyHex) {
    return this.delegationKeys !== null && keyHex !== null && this.delegationKeys.includes(keyHex);
  }
  /** Whether the book lists the subject among its officers. */
  lists(subject) {
    return this.officers.includes(subject);
  }
  /** Whether the book carries a signature that verifies under its issuer key. */
  verifies() {
    return verifiesRecord(this.dict);
  }
  /** The identity of this book among others: its encoding. */
  key() {
    return toHex(this.bytes);
  }
};
var RoleGrant = class {
  dict;
  bytes;
  group;
  subject;
  roles;
  book;
  version;
  issuedAt;
  notBefore;
  notAfter;
  notBeforeNanos;
  notAfterNanos;
  issuer;
  issuerKey;
  sig;
  constructor(dict, bytes) {
    this.dict = dict;
    this.bytes = bytes;
    this.group = dict["group"];
    this.subject = dict["subject"];
    this.roles = dict["roles"];
    this.book = bigOf(dict["book"]);
    this.version = bigOf(dict["version"]);
    this.issuedAt = dict["issuedAt"];
    this.notBefore = dict["notBefore"];
    this.notAfter = dict["notAfter"];
    this.notBeforeNanos = instantNanos(this.notBefore);
    this.notAfterNanos = instantNanos(this.notAfter);
    this.issuer = dict["issuer"];
    this.issuerKey = dict["issuerKey"];
    this.sig = dict["sig"] ?? null;
  }
  /** Whether this grant revokes: it names no role. */
  get revokes() {
    return this.roles.length === 0;
  }
  names(role) {
    return this.roles.includes(role);
  }
  /**
   * Whether the grant counts at an instant of the judge's clock: from `notBefore` less MAX_DRIFT until `notAfter`
   * exactly, with no allowance after it (it fails closed).
   */
  liveAt(nowMillis) {
    const now = BigInt(Math.trunc(nowMillis)) * NANOS_PER_MILLI;
    return !(now < this.notBeforeNanos - MAX_DRIFT_NANOS) && now < this.notAfterNanos;
  }
  /** Whether `nowMillis` is at or past `notAfter`. */
  expiredAt(nowMillis) {
    return BigInt(Math.trunc(nowMillis)) * NANOS_PER_MILLI >= this.notAfterNanos;
  }
  verifies() {
    return verifiesRecord(this.dict);
  }
  key() {
    return toHex(this.bytes);
  }
};
function signingBytes(dict) {
  const unsigned = {};
  for (const [key, value] of Object.entries(dict)) {
    if (key !== "sig") {
      unsigned[key] = value;
    }
  }
  const label = utf8(SIGNING_LABEL);
  const body = dumps(unsigned);
  const out = new Uint8Array(label.length + body.length);
  out.set(label, 0);
  out.set(body, label.length);
  return out;
}
function verifiesRecord(dict) {
  const sig = dict["sig"];
  return sig instanceof Uint8Array && Identity.verify(dict["issuerKey"], signingBytes(dict), sig);
}
function readBook(bytes) {
  if (bytes.length > MAX_BOOK_BYTES) {
    throw new UndecodableError(`a role book encodes to at most ${MAX_BOOK_BYTES} bytes: ${bytes.length}`);
  }
  return new RoleBook(decodeRecord(bytes, ROLE_BOOK), bytes);
}
function readGrant(bytes) {
  return new RoleGrant(decodeRecord(bytes, ROLE_GRANT), bytes);
}
function compareBooks(a, b) {
  return compareNewest(a.version, a.issuedAt, a.issuer, a.sig, b.version, b.issuedAt, b.issuer, b.sig);
}
function compareGrants(a, b) {
  return compareNewest(a.version, a.issuedAt, a.issuer, a.sig, b.version, b.issuedAt, b.issuer, b.sig);
}
function compareNewest(va, ia, pa, sa, vb, ib, pb, sb) {
  if (va !== vb) {
    return va < vb ? -1 : 1;
  }
  return compareHlc(ia, ib) || bytewise(pa, pb) || compare(sa ?? new Uint8Array(0), sb ?? new Uint8Array(0));
}
function signBook(fields, signer) {
  const roles = {};
  for (const [name, role] of Object.entries(fields.roles ?? {})) {
    roles[name] = {
      say: role.say ?? "",
      grants: role.grants.map((p) => (typeof p === "string" ? Permission.parse(p) : p).toDict())
    };
  }
  const spaces = {};
  for (const [name, rule] of Object.entries(fields.spaces ?? {})) {
    const out = { posture: rule.posture };
    if (rule.attested !== void 0 && rule.attested.length > 0) {
      out["attested"] = [...rule.attested].sort(keyOrder);
    }
    spaces[name] = out;
  }
  const dict = {
    v: 1,
    group: fields.group,
    version: fields.version,
    issuedAt: fields.issuedAt,
    default: fields.defaultPosture,
    officers: [...fields.officers ?? []].sort(keyOrder),
    roles: canonicalMap(roles),
    spaces: canonicalMap(spaces)
  };
  if (fields.delegationKeys !== void 0 && fields.delegationKeys !== null && fields.delegationKeys.length > 0) {
    dict["delegationKeys"] = [...fields.delegationKeys].sort(keyOrder);
  }
  dict["issuer"] = signer.peerId;
  dict["issuerKey"] = signer.publicRaw;
  dict["sig"] = signer.sign(signingBytes(dict));
  return readBook(dumps(dict));
}
function signGrant(fields, signer) {
  const dict = {
    v: 1,
    group: fields.group,
    subject: fields.subject,
    roles: [...fields.roles].sort(keyOrder),
    book: fields.book,
    version: fields.version,
    issuedAt: fields.issuedAt,
    notBefore: fields.notBefore,
    notAfter: fields.notAfter,
    issuer: signer.peerId,
    issuerKey: signer.publicRaw
  };
  dict["sig"] = signer.sign(signingBytes(dict));
  return readGrant(dumps(dict));
}
function grantRefusal(grant, signer) {
  switch (signer) {
    case "none":
      return "standing: the signer has no standing";
    case "founder":
    case "officer":
      return null;
    case "steward":
      if (grant.names(OFFICER))
        return "officer: only the founder or an officer grants officer";
      if (namesSigner(grant.subject, grant.issuer))
        return "self: a steward never grants to itself";
      return null;
  }
}
var RANK = { founder: 3, officer: 2, steward: 1, none: 0 };
function mayGrant(signer, role) {
  if (signer === "founder" || signer === "officer")
    return true;
  return signer === "steward" && role !== OFFICER;
}
function replaceRefusal(olderSigner, olderRoles, newerSigner, newerRoles) {
  if (RANK[newerSigner] < RANK[olderSigner]) {
    return `outranked: a grant a ${olderSigner} signed is replaced only by a signer that stands as high`;
  }
  for (const role of [...olderRoles, ...newerRoles]) {
    if (!mayGrant(newerSigner, role))
      return `outranked: a ${newerSigner} may not grant ${role}, which the grants name`;
  }
  return null;
}
function bookRefusal(book, signer, superseded) {
  return bookRefusalWith(book, signer, superseded === null ? null : superseded.officers, superseded === null ? [] : superseded.delegationKeys ?? []);
}
function bookRefusalWith(book, signer, supersededOfficers, supersededKeys = book.delegationKeys ?? []) {
  switch (signer) {
    case "none":
      return "standing: the signer has no standing";
    case "founder":
    case "officer":
      return null;
    case "steward": {
      for (const role of book.roles.values()) {
        for (const p of role.grants) {
          if (sensitive(p, book)) {
            return `sensitive: a steward signs no book with the sensitive permission ${p.text()}`;
          }
        }
      }
      const before = [...supersededOfficers ?? []].sort(keyOrder);
      if (before.length !== book.officers.length || before.some((o, i) => o !== book.officers[i])) {
        return "officers: a steward keeps the officers of the book it supersedes";
      }
      const keys = [...supersededKeys].sort(keyOrder);
      const mine = book.delegationKeys ?? [];
      if (keys.length !== mine.length || keys.some((k, i) => k !== mine[i])) {
        return "delegation keys: a steward keeps the delegation keys of the book it supersedes";
      }
      return null;
    }
  }
}
function sensitive(p, book) {
  if (p.isOperation || p.stamp !== null) {
    return true;
  }
  if (p.verb !== WRITE) {
    return false;
  }
  if (p.space === EVERY_SPACE) {
    return book.defaultPosture === "closed" || [...book.spaces.values()].some((rule) => rule.posture === "closed");
  }
  return book.postureOf(p.space) === "closed";
}
function hint(grants) {
  if (grants.length === 0 || grants.length > MAX_HINT_GRANTS) {
    throw new RangeError(`the roles hint carries 1 to ${MAX_HINT_GRANTS} grants: ${grants.length}`);
  }
  if (grants.some((g) => g.sig === null)) {
    throw new RangeError("the roles hint carries signed grants only");
  }
  const bytes = dumps(grants.map((g) => g.dict));
  if (bytes.length > MAX_HINT_BYTES) {
    throw new RangeError(`the roles hint holds at most ${MAX_HINT_BYTES} bytes: ${bytes.length}`);
  }
  return toBase64Url(bytes);
}
var B64URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
function fromBase64UrlStrict(text) {
  if (text.length % 4 === 1) {
    throw new RangeError("the roles hint is not base64url");
  }
  const out = new Uint8Array(Math.floor(text.length * 3 / 4));
  let bits = 0, value = 0, index = 0;
  for (const ch of text) {
    const digit = B64URL.indexOf(ch);
    if (digit < 0) {
      throw new RangeError("the roles hint is not base64url");
    }
    value = (value << 6 | digit) & 16777215;
    bits += 6;
    if (bits >= 8) {
      bits -= 8;
      out[index++] = value >> bits & 255;
    }
  }
  return out;
}
function readHint(value) {
  if (value.includes("=")) {
    throw new RangeError("the roles hint is unpadded base64url");
  }
  const bytes = fromBase64UrlStrict(value);
  if (bytes.length > MAX_HINT_BYTES) {
    throw new RangeError(`the roles hint holds at most ${MAX_HINT_BYTES} bytes: ${bytes.length}`);
  }
  const items = decodeRecord(bytes, { listOf: ROLE_GRANT });
  if (items.length === 0 || items.length > MAX_HINT_GRANTS) {
    throw new RangeError(`the roles hint carries 1 to ${MAX_HINT_GRANTS} grants: ${items.length}`);
  }
  const grants = items.map((item) => new RoleGrant(item, dumps(item)));
  if (grants.some((g) => g.sig === null)) {
    throw new RangeError("the roles hint carries signed grants only");
  }
  return grants;
}
function fitHint(grants) {
  const carried = grants.slice(0, MAX_HINT_GRANTS);
  while (carried.length > 0) {
    try {
      hint(carried);
      return carried;
    } catch {
      carried.pop();
    }
  }
  return carried;
}
function parseGrants(text, where = "the configured grant") {
  let grants;
  try {
    grants = readHint(text.trim());
  } catch (e) {
    throw new RangeError(`${where} is not a roles hint (base64url canonical CBOR of 1 to ${MAX_HINT_GRANTS} signed role grants): ${e instanceof Error ? e.message : String(e)}`);
  }
  for (const grant of grants) {
    if (!grant.verifies()) {
      throw new RangeError(`${where} holds a role grant whose signature does not verify: ${grant.subject}`);
    }
  }
  return grants;
}
function provenDelegation(credential, candidate, group, groupIssuer) {
  if (typeof credential !== "string" || !credential.trim().startsWith(DELEGATED_PREFIX)) {
    return null;
  }
  const parsed = parseDelegatedCredential(credential.trim());
  if (parsed === null) {
    return null;
  }
  const d = parsed.delegation;
  if (d.founderKey.length !== 32 || d.inviteKey.length !== 32 || d.group !== group) {
    return null;
  }
  if (!Identity.verify(d.founderKey, delegationView(d.inviteKey, d.group, d.notAfterMillis, d.label), d.signature)) {
    return null;
  }
  if (!Identity.verify(d.inviteKey, credentialView(candidate, group), parsed.signature)) {
    return null;
  }
  const hash = delegationHash(credential.trim());
  if (hash === null) {
    return null;
  }
  return { hash, notAfterMillis: d.notAfterMillis, signerKey: d.founderKey, founder: deriveId(d.founderKey) === groupIssuer };
}
function provesAt(p, nowMillis, book) {
  return nowMillis < p.notAfterMillis && (p.signerKeyHex === null || book !== null && book.trustsDelegationKey(p.signerKeyHex));
}
var Refusals = class {
  counts = /* @__PURE__ */ new Map();
  officerWrites = /* @__PURE__ */ new Map();
  /** The explain text of the last refusal under each key, for an operator. */
  lastExplain = /* @__PURE__ */ new Map();
  refused(space, verb, reason, explain) {
    const key = `${space} ${verb} ${reason}`;
    this.counts.set(key, (this.counts.get(key) ?? 0) + 1);
    this.lastExplain.set(key, explain);
  }
  officerWrote(subject, nowMillis) {
    const held = this.officerWrites.get(subject);
    this.officerWrites.set(subject, { count: (held?.count ?? 0) + 1, lastMillis: nowMillis });
  }
  /** How many refusals were counted, for one space, verb and reason, or every one. */
  count(space, verb, reason) {
    let n = 0;
    for (const [key, value] of this.counts) {
      const [s, v, r] = key.split(" ");
      if ((space === void 0 || s === space) && (verb === void 0 || v === verb) && (reason === void 0 || r === reason)) {
        n += value;
      }
    }
    return n;
  }
};
var MAX_SUBJECTS = 4096;
var MAX_PER_ISSUER = 4;
var MAX_BOOKS_PER_ISSUER = 4;
var MAX_BOOK_ISSUERS = 64;
var MAX_ROUNDS = 2 * MAX_CHAIN + 4;
var allow = (explain, officer) => ({ permitted: true, reason: null, explain, officer });
var refuse2 = (reason, explain) => ({ permitted: false, reason, explain, officer: false });
var WarrantsIndex = class {
  group;
  founder;
  signerRevoked;
  refusals = new Refusals();
  books = /* @__PURE__ */ new Map();
  grants = /* @__PURE__ */ new Map();
  delegations = /* @__PURE__ */ new Map();
  spaceHeld = /* @__PURE__ */ new Set();
  listeners = /* @__PURE__ */ new Set();
  generation = 0;
  dirty = true;
  /** Offers a bound refused (AZ-J-10). */
  boundHits = 0;
  /** Times the view was compiled. */
  compiles = 0;
  current;
  constructor(group, founder, signerRevoked = () => false) {
    this.group = group;
    this.founder = founder;
    this.signerRevoked = signerRevoked;
    this.current = {
      book: null,
      standing: /* @__PURE__ */ new Map([[founder, { standing: "founder", depth: 0 }]]),
      newest: /* @__PURE__ */ new Map(),
      lapsedNewer: /* @__PURE__ */ new Map(),
      officers: /* @__PURE__ */ new Set(),
      rolePermissions: /* @__PURE__ */ new Map(),
      liveDelegations: /* @__PURE__ */ new Map(),
      validFrom: Number.NEGATIVE_INFINITY,
      validUntil: Number.NEGATIVE_INFINITY,
      generation: 0,
      contested: false
    };
  }
  // ---- offers
  /** Offers a book: kept when it verifies and names this group. */
  offerBook(book, nowMillis) {
    if (book.group !== this.group || !book.verifies()) {
      return "invalid";
    }
    let held = this.books.get(book.issuer);
    if (held === void 0 && this.books.size >= MAX_BOOK_ISSUERS) {
      this.boundHits += 1;
      return "bound";
    }
    if (held === void 0) {
      held = [];
      this.books.set(book.issuer, held);
    }
    if (held.some((b) => b.key() === book.key())) {
      return "known";
    }
    held.push(book);
    held.sort(compareBooks);
    if (held.length > MAX_BOOKS_PER_ISSUER) {
      held.shift();
    }
    const result = held.includes(book) ? "added" : "known";
    this.dirty = true;
    this.refresh(nowMillis);
    return result;
  }
  /** Offers a grant written into the `warrants` space. */
  offerGrant(grant, nowMillis) {
    const result = this.add(grant);
    if (result === "added" || result === "known") {
      const fresh = this.markSpaceHeld(grant);
      if (fresh && result === "known") {
        this.fire();
      }
    }
    if (result === "added") {
      this.refresh(nowMillis);
    }
    return result;
  }
  markSpaceHeld(grant) {
    if (this.spaceHeld.size >= MAX_SUBJECTS * MAX_PER_ISSUER) {
      this.spaceHeld.clear();
    }
    const key = grant.key();
    if (this.spaceHeld.has(key)) {
      return false;
    }
    this.spaceHeld.add(key);
    return true;
  }
  /** Whether the replica holds the grant as an entry of the `warrants` space, where every member reads it. */
  heldInSpace(grant) {
    return this.spaceHeld.has(grant.key());
  }
  /** Offers the grants of a member's roles hint; returns how many were added. */
  offerHint(grants, nowMillis) {
    let added = 0;
    for (const grant of grants) {
      if (this.add(grant) === "added") {
        added++;
      }
    }
    if (added > 0) {
      this.refresh(nowMillis);
    }
    return added;
  }
  add(grant) {
    if (grant.group !== this.group || !grant.verifies()) {
      return "invalid";
    }
    let bySigner = this.grants.get(grant.subject);
    if (bySigner === void 0 && this.grants.size >= MAX_SUBJECTS && !this.forgetOneUnstood()) {
      this.boundHits += 1;
      return "bound";
    }
    if (bySigner === void 0) {
      bySigner = /* @__PURE__ */ new Map();
      this.grants.set(grant.subject, bySigner);
    }
    let held = bySigner.get(grant.issuer);
    if (held === void 0) {
      held = [];
      bySigner.set(grant.issuer, held);
    }
    if (held.some((g) => g.key() === grant.key())) {
      return "known";
    }
    held.push(grant);
    held.sort(compareGrants);
    if (held.length > MAX_PER_ISSUER) {
      held.shift();
    }
    if (!held.includes(grant)) {
      return "known";
    }
    this.dirty = true;
    return "added";
  }
  /** At the subject bound, forgets one subject no signer with standing named (AZ-J-10). */
  forgetOneUnstood() {
    const standing = this.current.standing;
    for (const [subject, bySigner] of this.grants) {
      if (![...bySigner.keys()].some((signer) => standing.has(signer))) {
        this.grants.delete(subject);
        return true;
      }
    }
    return false;
  }
  /** Records the delegations a peer proved, replacing what it proved before (AZ-J-09, D25). */
  proveDelegations(peer, proofs, nowMillis) {
    const nextProofs = /* @__PURE__ */ new Map();
    for (const p of proofs) {
      const held = nextProofs.get(p.subject);
      if (held === void 0 || held.signerKeyHex !== null && p.signerKeyHex === null || held.signerKeyHex === p.signerKeyHex && p.notAfterMillis > held.notAfterMillis) {
        nextProofs.set(p.subject, p);
      }
    }
    const before = this.delegations.get(peer) ?? /* @__PURE__ */ new Map();
    const same = before.size === nextProofs.size && [...nextProofs].every(([subject, p]) => {
      const b = before.get(subject);
      return b !== void 0 && b.notAfterMillis === p.notAfterMillis && b.signerKeyHex === p.signerKeyHex;
    });
    if (nextProofs.size === 0) {
      this.delegations.delete(peer);
    } else {
      this.delegations.set(peer, nextProofs);
    }
    if (same) {
      return;
    }
    this.dirty = true;
    this.refresh(nowMillis);
  }
  /** The delegation subjects a peer proved that prove now. */
  delegationsOf(peer, nowMillis) {
    return this.liveDelegations(peer, nowMillis, this.view(nowMillis).book);
  }
  liveDelegations(peer, nowMillis, book) {
    const out = /* @__PURE__ */ new Set();
    for (const [subject, p] of this.delegations.get(peer) ?? []) {
      if (provesAt(p, nowMillis, book)) {
        out.add(subject);
      }
    }
    return out;
  }
  expiredDelegationsOf(peer, nowMillis) {
    return [...this.delegations.get(peer) ?? []].filter(([, p]) => nowMillis >= p.notAfterMillis).map(([s]) => s).sort();
  }
  untrustedDelegationsOf(peer, nowMillis, book) {
    return [...this.delegations.get(peer) ?? []].filter(([, p]) => nowMillis < p.notAfterMillis && !provesAt(p, nowMillis, book)).map(([s]) => s).sort();
  }
  /** Registers a listener run whenever the view moves; returns its removal. */
  onChange(listener) {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }
  // ---- the view
  /** Recompiles the view when an offer moved it or the clock passed one of its bounds; listeners hear a move. */
  refresh(nowMillis) {
    this.view(nowMillis);
  }
  view(nowMillis) {
    const v = this.current;
    if (!this.dirty && nowMillis >= v.validFrom && nowMillis < v.validUntil) {
      return v;
    }
    const after = this.compile(nowMillis);
    this.current = after;
    this.dirty = false;
    if (moved(v, after)) {
      this.fire();
    }
    return after;
  }
  fire() {
    for (const listener of [...this.listeners]) {
      try {
        listener();
      } catch {
      }
    }
  }
  compile(now) {
    this.compiles += 1;
    let standing = /* @__PURE__ */ new Map([[this.founder, { standing: "founder", depth: 0 }]]);
    let previous = null;
    let book = null;
    let newest = /* @__PURE__ */ new Map();
    let converged = false;
    for (let round = 0; round < MAX_ROUNDS; round++) {
      book = this.selectBook(standing);
      newest = this.newestGrants(standing);
      const nextStanding = this.deriveStanding(book, newest, now);
      if (sameStanding(nextStanding, standing)) {
        converged = true;
        break;
      }
      previous = standing;
      standing = nextStanding;
    }
    let contested = false;
    if (!converged) {
      const agreed = /* @__PURE__ */ new Map();
      for (const [peer, s] of standing) {
        const p = previous?.get(peer);
        if (p !== void 0 && p.standing === s.standing && p.depth === s.depth) {
          agreed.set(peer, s);
        }
      }
      agreed.set(this.founder, { standing: "founder", depth: 0 });
      standing = agreed;
      book = this.selectBook(standing);
      newest = this.newestGrants(standing);
      contested = true;
    }
    if (newest.size > MAX_SUBJECTS && this.current.generation > 0) {
      this.boundHits += 1;
      return this.current;
    }
    const officers = /* @__PURE__ */ new Set();
    for (const [subject, g] of newest) {
      if (g.names(OFFICER) && g.liveAt(now) && book !== null && book.lists(subject)) {
        const signer = standing.get(g.issuer);
        if (signer !== void 0 && (signer.standing === "founder" || signer.standing === "officer") && signer.depth < MAX_CHAIN) {
          officers.add(subject);
        }
      }
    }
    const rolePermissions = /* @__PURE__ */ new Map();
    if (book !== null) {
      for (const [name, role] of book.roles) {
        rolePermissions.set(name, role.grants);
      }
    }
    const liveDelegations = /* @__PURE__ */ new Map();
    for (const peer of this.delegations.keys()) {
      const live = this.liveDelegations(peer, now, book);
      if (live.size > 0) {
        liveDelegations.set(peer, live);
      }
    }
    const [validFrom, validUntil] = this.bounds(now);
    this.generation += 1;
    return {
      book,
      standing,
      newest,
      lapsedNewer: this.lapsedNewer(newest, standing),
      officers,
      rolePermissions,
      liveDelegations,
      validFrom,
      validUntil,
      generation: this.generation,
      contested
    };
  }
  /** The newest book whose signer has standing, walking every such book oldest first (D23 needs the one before). */
  selectBook(standing) {
    const candidates = [];
    for (const [issuer, held] of this.books) {
      if (standing.has(issuer)) {
        candidates.push(...held);
      }
    }
    candidates.sort(compareBooks);
    let counted = null;
    for (const b of candidates) {
      if (bookRefusal(b, standing.get(b.issuer).standing, counted) === null) {
        counted = b;
      }
    }
    return counted;
  }
  /**
   * Per subject, the grant that counts: each signer's newest allowed grant, folded oldest first, each replacing the
   * counted one only when it outranks it (D46, replaceRefusal).
   */
  newestGrants(standing) {
    const out = /* @__PURE__ */ new Map();
    for (const [subject, bySigner] of this.grants) {
      const candidates = [];
      for (const [signer, list] of bySigner) {
        const s = standing.get(signer);
        if (s === void 0) {
          continue;
        }
        for (let i = list.length - 1; i >= 0; i--) {
          const g = list[i];
          if (grantRefusal(g, s.standing) === null) {
            candidates.push(g);
            break;
          }
        }
      }
      candidates.sort(compareGrants);
      let counted = null;
      for (const g of candidates) {
        if (counted === null || replaceRefusal(standing.get(counted.issuer).standing, counted.roles, standing.get(g.issuer).standing, g.roles) === null) {
          counted = g;
        }
      }
      if (counted !== null) {
        out.set(subject, counted);
      }
    }
    return out;
  }
  /** Standing from the counted book and grants: a tree rooted at the founder, at most MAX_CHAIN grants deep. */
  deriveStanding(book, newest, now) {
    const out = /* @__PURE__ */ new Map([[this.founder, { standing: "founder", depth: 0 }]]);
    for (let depth = 1; depth <= MAX_CHAIN; depth++) {
      let grew = false;
      for (const [subject, g] of newest) {
        if (!isPeerSubject(subject)) {
          continue;
        }
        const peer = subject.substring(PEER_PREFIX.length);
        if (out.has(peer) || this.signerRevoked(peer) || !g.liveAt(now)) {
          continue;
        }
        const signer = out.get(g.issuer);
        if (signer === void 0 || signer.depth !== depth - 1) {
          continue;
        }
        const signerIsOfficer = signer.standing === "founder" || signer.standing === "officer";
        if (g.names(OFFICER) && signerIsOfficer && book !== null && book.lists(subject)) {
          out.set(peer, { standing: "officer", depth });
          grew = true;
        } else if (g.names(STEWARD)) {
          out.set(peer, { standing: "steward", depth });
          grew = true;
        }
      }
      if (!grew) {
        break;
      }
    }
    return out;
  }
  /** Per subject, the newest grant from a signer without standing that is newer than the counted one (for explain). */
  lapsedNewer(newest, standing) {
    const out = /* @__PURE__ */ new Map();
    for (const [subject, bySigner] of this.grants) {
      const counted = newest.get(subject);
      for (const [signer, list] of bySigner) {
        if (standing.has(signer) || list.length === 0) {
          continue;
        }
        const g = list[list.length - 1];
        const held = out.get(subject);
        if ((counted === void 0 || compareGrants(g, counted) > 0) && (held === void 0 || compareGrants(g, held) > 0)) {
          out.set(subject, g);
        }
      }
    }
    return out;
  }
  /** The instants between which the view's liveness does not move, over every grant and proved delegation held. */
  bounds(now) {
    let from = Number.NEGATIVE_INFINITY;
    let until = Number.POSITIVE_INFINITY;
    const edge = (at) => {
      if (at > now) {
        until = Math.min(until, at);
      } else {
        from = Math.max(from, at);
      }
    };
    for (const bySigner of this.grants.values()) {
      for (const list of bySigner.values()) {
        for (const g of list) {
          edge(floorMillis(g.notBeforeNanos - MAX_DRIFT_NANOS));
          edge(floorMillis(g.notAfterNanos));
        }
      }
    }
    for (const proved of this.delegations.values()) {
      for (const p of proved.values()) {
        edge(p.notAfterMillis);
      }
    }
    return [from, until];
  }
  // ---- reading the view
  /** The counted book, or null before any. */
  book(nowMillis) {
    return this.view(nowMillis).book;
  }
  /** The version of the counted book, 0 before any. */
  bookVersion(nowMillis) {
    return this.view(nowMillis).book?.version ?? 0n;
  }
  standing(signer, nowMillis) {
    return this.view(nowMillis).standing.get(signer)?.standing ?? "none";
  }
  /** The newest counted grant for a subject, live or not. */
  grant(subject, nowMillis) {
    return this.view(nowMillis).newest.get(subject) ?? null;
  }
  /** Every subject's newest counted grant. */
  countedGrants(nowMillis) {
    return this.view(nowMillis).newest;
  }
  contested(nowMillis) {
    return this.view(nowMillis).contested;
  }
  /** The officers: the founder, then every listed subject with a live officer grant from the founder or an officer. */
  officers(nowMillis) {
    return [peerSubject(this.founder), ...[...this.view(nowMillis).officers].sort()];
  }
  /** The subjects an agent is judged under: its peer, itself, and each delegation its peer proves now. */
  subjectsOf(agent, nowMillis) {
    return this.subjectsIn(agent, nowMillis, this.view(nowMillis));
  }
  subjectsIn(agent, nowMillis, v) {
    const out = [peerSubject(peerOf(agent))];
    if (localOf(agent) !== PEER_ASKS) {
      out.push(agentSubject(agent));
    }
    out.push(...[...this.liveDelegations(peerOf(agent), nowMillis, v.book)].sort());
    return out;
  }
  isOfficer(agent, nowMillis) {
    return this.officerIn(agent, this.view(nowMillis));
  }
  officerIn(agent, v) {
    if (peerOf(agent) === this.founder) {
      return true;
    }
    return v.officers.has(peerSubject(peerOf(agent))) || localOf(agent) !== PEER_ASKS && v.officers.has(agentSubject(agent));
  }
  // ---- read secrecy (SPEC §7.5a "Read secrecy"; srad/authorization.md D29, D29a, D29g)
  /** Per-peer answers of the view they were computed under, dropped when the view moves. */
  peerAnswers = null;
  /**
   * WarrantsIndex.peerReads: whether a peer reads a space now, as a holder judges whom it serves (D29a). The founder and
   * every officer peer do (an officer listed by its peer subject or by any of its agents); in a space that is not
   * `closed` every peer does; in a `closed` space a peer does when its peer subject, a delegation it proved that proves
   * now, or the subject of any of its agents holds a live counted grant of a role with `read` on the space for every
   * kind (`read <space>` or `read *`), or with `take` on it of any kind, own or any (D29g: take implies serving). A
   * `read` limited to one kind serves no stream, since a stream carries every kind. `warrants` is read by every peer.
   * Before any book counts every space is `closed` (D27), so only the founder reads.
   */
  peerReads(peer, space, nowMillis) {
    return this.peerMay(peer, READ, space, nowMillis);
  }
  /**
   * WarrantsIndex.peerWrites: whether a peer may write into a space now by its roles (D29b), as {@link peerReads}
   * judges, with `write` of any kind, own or any. A `closed` space's writer without `read` is a drop box.
   */
  peerWrites(peer, space, nowMillis) {
    return this.peerMay(peer, WRITE, space, nowMillis);
  }
  peerMay(peer, verb, space, nowMillis) {
    const v = this.view(nowMillis);
    let cache = this.peerAnswers;
    if (cache === null || cache.view !== v) {
      cache = { view: v, answers: /* @__PURE__ */ new Map() };
      this.peerAnswers = cache;
    }
    const key = `${verb}\0${space}\0${peer}`;
    const known = cache.answers.get(key);
    if (known !== void 0) {
      return known;
    }
    const may = this.computePeerMay(v, peer, verb, space, nowMillis);
    if (cache.answers.size < PEER_ANSWERS_MAX) {
      cache.answers.set(key, may);
    }
    return may;
  }
  computePeerMay(v, peer, verb, space, nowMillis) {
    if (space === SPACE) {
      return verb === READ || peer === this.founder;
    }
    if (peer === this.founder) {
      return true;
    }
    for (const officer of v.officers) {
      if (namesSigner(officer, peer)) {
        return true;
      }
    }
    if (postureOf(v.book, space) !== "closed") {
      return true;
    }
    const subjects = [];
    for (const subject of v.newest.keys()) {
      if (namesSigner(subject, peer)) {
        subjects.push(subject);
      }
    }
    subjects.push(...v.liveDelegations.get(peer) ?? []);
    for (const subject of subjects) {
      const g = v.newest.get(subject);
      if (g === void 0 || !g.liveAt(nowMillis)) {
        continue;
      }
      for (const role of g.roles) {
        for (const p of v.rolePermissions.get(role) ?? []) {
          if (!p.isOperation && coversSpace(p, space) && grantsServing(verb, p)) {
            return true;
          }
        }
      }
    }
    return false;
  }
  /** The roles an agent holds now: its live grants' roles, `member` unless observer alone, `officer` for an officer. */
  roles(agent, nowMillis) {
    const v = this.view(nowMillis);
    const granted = this.granted(agent, v, nowMillis);
    const out = new Set(granted);
    if (this.officerIn(agent, v)) {
      out.add(OFFICER);
    } else {
      out.delete(OFFICER);
    }
    if (!observerOnly(granted)) {
      out.add(MEMBER);
    }
    return [...out].sort();
  }
  granted(agent, v, nowMillis) {
    const roles = /* @__PURE__ */ new Set();
    for (const subject of this.subjectsIn(agent, nowMillis, v)) {
      const g = v.newest.get(subject);
      if (g !== void 0 && g.liveAt(nowMillis)) {
        g.roles.forEach((r) => roles.add(r));
      }
    }
    return roles;
  }
  // ---- judging
  /**
   * WarrantsIndex.judge: one act of one agent on one entry. An officer may do anything; a reserved kind needs a
   * permission naming it; an attested tag needs `stamp` for it; otherwise the space's posture gives a member what
   * SPEC §7.5a says and the agent's roles add their permissions. Before any book counts every space is closed (D27).
   */
  judge(agent, verb, space, kind, own, tags, nowMillis) {
    const v = this.view(nowMillis);
    const whose = own ? OWN : ANY;
    if (this.officerIn(agent, v)) {
      return allow("officer: every right", true);
    }
    const granted = [...this.granted(agent, v, nowMillis)].sort();
    const member = !observerOnly(new Set(granted));
    const book = v.book;
    const posture = postureOf(book, space);
    const isReserved = reserved(kind);
    const attested = book === null ? [] : book.attestedOf(space);
    const claimed = [];
    if (verb === WRITE && attested.length > 0) {
      for (const key of Object.keys(tags)) {
        if (attested.includes(key)) {
          claimed.push(key);
        }
      }
      claimed.sort();
    }
    const byPosture = !isReserved && (member ? memberMay(posture, verb, whose) : verb === READ && posture !== "closed");
    let covering = null;
    let spaceNamed = false;
    let ownOnly = false;
    search: for (const role of granted) {
      const perms = v.rolePermissions.get(role);
      if (perms === void 0) {
        continue;
      }
      for (const p of perms) {
        if (p.isOperation || p.verb !== verb || !coversSpace(p, space)) {
          continue;
        }
        spaceNamed = true;
        if (!coversKind(p, kind)) {
          continue;
        }
        if (p.whose !== ANY && !own) {
          ownOnly = true;
          continue;
        }
        covering = p;
        break search;
      }
    }
    const acts = byPosture || covering !== null;
    const stamps = claimed.length === 0 || this.stampsAll(v, granted, space, kind, claimed);
    const neededWhose = verb === WRITE ? OWN : whose;
    const neededKind = shortKind(kind);
    let needed;
    try {
      needed = Permission.of(verb, space, neededKind, neededWhose, claimed.length === 0 ? null : claimed).text();
    } catch {
      needed = `${verb} ${space}${neededKind === null ? "" : `/${neededKind}`} ${neededWhose}` + (claimed.length === 0 ? "" : ` ${STAMP} ${[...claimed].sort(keyOrder).join(",")}`);
    }
    if (acts && stamps) {
      return allow(covering !== null ? `allowed by ${covering.text()} (roles ${granted.join(",")})` : `allowed by posture ${posture}${member ? "" : " (observer)"}`, false);
    }
    const reason = acts ? "stamp" : this.refusalReason(agent, v, nowMillis, isReserved, spaceNamed, ownOnly, granted);
    const explain = `${needed} needs ${this.holders(v, verb, space, kind, own, claimed)}; posture ${posture}${member ? "" : ", observer only"}; roles ${granted.length === 0 ? "none" : granted.join(",")}; book ${book === null ? "none" : `v${book.version}`}${this.reasonDetail(reason, agent, v, nowMillis)}`;
    return refuse2(reason, explain);
  }
  stampsAll(v, granted, space, kind, claimed) {
    const covered = /* @__PURE__ */ new Set();
    for (const role of granted) {
      for (const p of v.rolePermissions.get(role) ?? []) {
        if (p.verb === WRITE && p.stamp !== null && coversSpace(p, space) && coversKind(p, kind)) {
          p.stamp.forEach((t) => covered.add(t));
        }
      }
    }
    return claimed.every((t) => covered.has(t));
  }
  refusalReason(agent, v, now, isReserved, spaceNamed, ownOnly, granted) {
    const subjects = this.subjectsIn(agent, now, v);
    if (subjects.some((s) => v.lapsedNewer.has(s))) {
      return "standing";
    }
    for (const subject of subjects) {
      const g = v.newest.get(subject);
      if (g !== void 0 && !g.revokes && g.expiredAt(now)) {
        return "expired";
      }
    }
    for (const subject of this.expiredDelegationsOf(peerOf(agent), now)) {
      const g = v.newest.get(subject);
      if (g !== void 0 && !g.revokes) {
        return "expired";
      }
    }
    for (const subject of this.untrustedDelegationsOf(peerOf(agent), now, v.book)) {
      const g = v.newest.get(subject);
      if (g !== void 0 && !g.revokes) {
        return "standing";
      }
    }
    if (v.book === null) {
      return "no-book";
    }
    const version = v.book.version;
    if (subjects.some((s) => (v.newest.get(s)?.book ?? 0n) > version)) {
      return "late-book";
    }
    if (ownOnly) {
      return "others";
    }
    if (spaceNamed || isReserved) {
      return "kind";
    }
    if (granted.length === 0) {
      return "no-grant";
    }
    return "posture";
  }
  reasonDetail(reason, agent, v, now) {
    switch (reason) {
      case "standing": {
        for (const subject of this.subjectsIn(agent, now, v)) {
          const lapsed = v.lapsedNewer.get(subject);
          if (lapsed !== void 0) {
            return `; the newest grant for ${subject} (v${lapsed.version}) is from ${lapsed.issuer}, which has no standing`;
          }
        }
        const untrusted = this.untrustedDelegationsOf(peerOf(agent), now, v.book);
        return untrusted.length === 0 ? "" : `; the delegation that proves ${untrusted.join(",")} was signed by a key the book does not trust (delegationKeys)`;
      }
      case "expired":
        return this.expiredDelegationsOf(peerOf(agent), now).some((d) => v.newest.has(d)) ? "; the delegation that proves the granted subject has expired" : "; the newest grant has passed notAfter";
      case "late-book":
        return "; a grant names a newer book than this replica holds";
      case "no-book":
        return "; this replica holds no counted role book yet, so every space is closed until it arrives (D27)";
      default:
        return "";
    }
  }
  /** Who holds a permission covering the act: the book's custom roles that do, and officer. */
  holders(v, verb, space, kind, own, claimed) {
    const names = /* @__PURE__ */ new Set();
    for (const [name, perms] of v.rolePermissions) {
      for (const p of perms) {
        if (!p.isOperation && p.verb === verb && coversSpace(p, space) && coversKind(p, kind) && (own || p.whose === ANY) && (claimed.length === 0 || p.stamp !== null && claimed.every((t) => p.stamp.includes(t)))) {
          names.add(name);
        }
      }
    }
    names.add(OFFICER);
    return `role ${[...names].sort().join(" or ")}`;
  }
  /**
   * WarrantsIndex.judgeOperation: null when the book names no `op` permission for the operation (the group's other
   * authorizer answers); else whether the agent's roles hold one for the scope.
   */
  judgeOperation(agent, operation, scope, nowMillis) {
    const v = this.view(nowMillis);
    let named = false;
    for (const perms of v.rolePermissions.values()) {
      if (perms.some((p) => p.isOperation && p.op === operation)) {
        named = true;
      }
    }
    if (!named) {
      return null;
    }
    if (this.officerIn(agent, v)) {
      return true;
    }
    for (const role of this.granted(agent, v, nowMillis)) {
      for (const p of v.rolePermissions.get(role) ?? []) {
        if (p.isOperation && p.op === operation && (p.scope === null || p.scope === scope)) {
          return true;
        }
      }
    }
    return false;
  }
  /**
   * WarrantsIndex.judgeRecord: a book or grant written into `warrants` must verify, name this group, be signed by the
   * writer's own peer, and come from a signer whose standing allows it. A forgery strikes; late evidence does not.
   */
  judgeRecord(value, writer, nowMillis) {
    if (value instanceof RoleBook) {
      if (value.group !== this.group || !value.verifies() || value.issuer !== peerOf(writer)) {
        return { counts: false, reason: "forged", strikes: true, explain: "a role book that does not verify, names another group or was written by a peer other than its signer" };
      }
      const v = this.view(nowMillis);
      const s = v.standing.get(value.issuer)?.standing ?? "none";
      const refusal = bookRefusal(value, s, v.book);
      return refusal !== null ? { counts: false, reason: reasonOf(refusal), strikes: false, explain: refusal } : { counts: true, reason: null, strikes: false, explain: `book v${value.version} from a ${s}` };
    }
    if (value instanceof RoleGrant) {
      if (value.group !== this.group || !value.verifies() || value.issuer !== peerOf(writer)) {
        return { counts: false, reason: "forged", strikes: true, explain: "a role grant that does not verify, names another group or was written by a peer other than its signer" };
      }
      const v = this.view(nowMillis);
      const s = v.standing.get(value.issuer)?.standing ?? "none";
      let refusal = grantRefusal(value, s);
      const counted = v.newest.get(value.subject);
      if (refusal === null && counted !== void 0 && compareGrants(value, counted) > 0) {
        refusal = replaceRefusal(v.standing.get(counted.issuer)?.standing ?? "none", counted.roles, s, value.roles);
      }
      return refusal !== null ? { counts: false, reason: reasonOf(refusal), strikes: false, explain: refusal } : { counts: true, reason: null, strikes: false, explain: `grant v${value.version} for ${value.subject} from a ${s}` };
    }
    return {
      counts: false,
      reason: "forged",
      strikes: true,
      explain: "an entry of a reserved warrants kind that does not decode"
    };
  }
  /** A stable digest of the view (the book, the standing and the counted grants), to compare replicas in tests. */
  digest(nowMillis) {
    const v = this.view(nowMillis);
    const out = [`book=${v.book === null ? "none" : `${v.book.version}/${v.book.issuer}/${toHex(v.book.sig ?? new Uint8Array())}`}`];
    for (const [p, s] of [...v.standing].sort(([a], [b]) => a < b ? -1 : 1)) {
      out.push(`s:${p}=${s.standing}@${s.depth}`);
    }
    for (const [subject, g] of [...v.newest].sort(([a], [b]) => a < b ? -1 : 1)) {
      out.push(`g:${subject}=${g.version}/${g.issuer}/${g.roles.join(",")}`);
    }
    out.push(`officers=${[...v.officers].sort().join(",")}`);
    return out.join(";");
  }
};
function floorMillis(nanos) {
  const q = nanos / NANOS_PER_MILLI;
  return Number(nanos < 0n && q * NANOS_PER_MILLI !== nanos ? q - 1n : q);
}
function sameStanding(a, b) {
  if (a.size !== b.size) {
    return false;
  }
  for (const [peer, s] of a) {
    const t = b.get(peer);
    if (t === void 0 || t.standing !== s.standing || t.depth !== s.depth) {
      return false;
    }
  }
  return true;
}
function sameKeys(a, b, same) {
  if (a.size !== b.size) {
    return false;
  }
  for (const [k, x] of a) {
    const y = b.get(k);
    if (y === void 0 || !same(x, y)) {
      return false;
    }
  }
  return true;
}
function sameSet(a, b) {
  return a.size === b.size && [...a].every((x) => b.has(x));
}
function moved(a, b) {
  return a.book !== b.book || !sameStanding(a.standing, b.standing) || !sameKeys(a.newest, b.newest, (x, y) => x.key() === y.key()) || !sameSet(a.officers, b.officers) || !sameKeys(a.liveDelegations, b.liveDelegations, sameSet);
}
var PEER_ANSWERS_MAX = 65536;
function grantsServing(verb, p) {
  if (verb === READ) {
    return p.verb === READ && p.kind === null || p.verb === TAKE;
  }
  return p.verb === verb;
}
function observerOnly(granted) {
  const rest = new Set(granted);
  rest.delete(MEMBER);
  return rest.size === 1 && rest.has(OBSERVER);
}
function postureOf(book, space) {
  return book === null ? "closed" : book.postureOf(space);
}
function coversSpace(p, space) {
  return p.space === EVERY_SPACE ? space !== SPACE : p.space === space;
}
function coversKind(p, kind) {
  if (p.kind === null) {
    return !reserved(kind);
  }
  return kindCovers(p.kind, kind);
}
function kindCovers(kind, schemaName) {
  if (schemaName === null || !schemaName.endsWith(kind)) {
    return false;
  }
  const at = schemaName.length - kind.length;
  return at === 0 || ".$/".includes(schemaName.charAt(at - 1));
}
function reserved(kind) {
  return kind !== null && (kind === BOOK_TYPE || kind === GRANT_TYPE || kind === CREDENTIAL_TYPE);
}
function shortKind(kind) {
  if (kind === null) {
    return null;
  }
  const cut = Math.max(kind.lastIndexOf("."), kind.lastIndexOf("$"), kind.lastIndexOf("/"));
  const tail = kind.substring(cut + 1);
  if (validKind(tail)) {
    return tail;
  }
  return validKind(kind) ? kind : null;
}
function reasonOf(refusal) {
  const colon = refusal.indexOf(":");
  return colon < 0 ? refusal : refusal.substring(0, colon);
}
function servingPushes(serving) {
  return serving === "FULL" || serving === "DELIVER";
}
function servingAnswers(serving) {
  return serving === "FULL" || serving === "DELIVER";
}
var WITHHELD_KINDS = [
  "digest",
  "want",
  "pull",
  "fetch",
  "audit",
  "displaced",
  "graft",
  "probe",
  "relay",
  "payload"
];
function spaceOfStream(streamId) {
  if (streamId.startsWith("space:")) {
    return streamId.substring("space:".length);
  }
  if (streamId.startsWith("pdt:")) {
    const end = streamId.indexOf(":", "pdt:".length);
    return end < 0 ? null : streamId.substring("pdt:".length, end);
  }
  return null;
}
function decodeWarrantsValue(kind, payload) {
  if (payload === null) {
    return null;
  }
  try {
    return kind === BOOK_TYPE ? readBook(payload) : kind === GRANT_TYPE ? readGrant(payload) : null;
  } catch {
    return null;
  }
}
var Warrants = class {
  host;
  founder;
  index;
  sourced;
  credentialHints;
  /** The `aspace:roles` value this peer carries now, or null when it carries none. */
  publishedHint = null;
  ownProved = null;
  lastBookWrite = null;
  hintListeners = /* @__PURE__ */ new Set();
  constructor(host, founder, options = {}) {
    this.host = host;
    this.founder = founder;
    this.index = new WarrantsIndex(host.group, founder, (peer) => host.peerRevoked(peer));
    const grants = [];
    for (const g of options.grants ?? []) {
      for (const grant of typeof g === "string" ? parseGrants(g, "the configured grant") : [g]) {
        if (grant.group === host.group && grant.verifies() && !grants.some((h) => h.key() === grant.key())) {
          grants.push(grant);
        }
      }
    }
    grants.sort((a, b) => compareGrants(b, a));
    this.sourced = fitHint(grants);
    const keys = [JOIN_HINT];
    for (const key of options.credentialHints ?? []) {
      if (key.trim().length > 0 && !keys.includes(key.trim())) {
        keys.push(key.trim());
      }
    }
    this.credentialHints = keys;
    this.index.offerHint(this.sourced, host.now());
    this.index.onChange(() => this.republish());
    this.republish();
  }
  /** Hears the hint value change (the peer re-advertises). */
  onHintChange(listener) {
    this.hintListeners.add(listener);
    return () => {
      this.hintListeners.delete(listener);
    };
  }
  /** GroupWarrants.onHints: a member's roles hint and the delegations its credential hints prove. */
  onHints(peer, hints) {
    const now = this.host.now();
    const roles = hints[ROLES_HINT];
    if (typeof roles === "string") {
      try {
        this.index.offerHint(readHint(roles), now);
      } catch {
      }
    }
    this.index.proveDelegations(peer, this.delegationsOf(peer, this.credentialHints.map((k) => hints[k])), now);
  }
  /** GroupWarrants.ownCredentials: the delegations this peer's own credential hints prove, for its own judgements. */
  proveOwn(hints) {
    const values = this.credentialHints.map((k) => typeof hints[k] === "string" ? hints[k] : "");
    const key = values.join("\n");
    if (key === this.ownProved) {
      return;
    }
    this.ownProved = key;
    this.index.proveDelegations(this.host.identity.peerId, this.delegationsOf(this.host.identity.peerId, values), this.host.now());
    this.republish();
  }
  delegationsOf(peer, credentials) {
    const out = [];
    for (const credential of credentials) {
      const proof = provenDelegation(credential, peer, this.host.group, this.founder);
      if (proof === null || this.host.delegationRevoked(proof.hash)) {
        continue;
      }
      out.push({
        subject: delegationSubject(proof.hash),
        notAfterMillis: proof.notAfterMillis,
        signerKeyHex: proof.founder ? null : toHex(proof.signerKey)
      });
    }
    return out;
  }
  /**
   * GroupWarrants.republish: the grants only this peer holds (its own subjects' grants not read in `warrants`, and the
   * sourced ones not superseded), peer subjects first, then delegations, newest first, fitted to the hint's bounds.
   */
  republish() {
    const now = this.host.now();
    const self = this.host.identity.peerId;
    const mine = this.index.subjectsOf(`${self}/${PEER_ASKS}`, now);
    const agentPrefix = `${AGENT_PREFIX}${self}/`;
    const grants = [];
    for (const [subject, g] of this.index.countedGrants(now)) {
      if ((mine.includes(subject) || subject.startsWith(agentPrefix)) && !this.index.heldInSpace(g)) {
        grants.push(g);
      }
    }
    for (const g of this.sourced) {
      const counted = this.index.grant(g.subject, now);
      if (!grants.some((h) => h.key() === g.key()) && !this.index.heldInSpace(g) && (counted === null || compareGrants(g, counted) >= 0)) {
        grants.push(g);
      }
    }
    const rank = (g) => g.subject.startsWith(PEER_PREFIX) ? 0 : g.subject.startsWith(DELEGATION_PREFIX) ? 1 : 2;
    grants.sort((a, b) => rank(a) - rank(b) || compareGrants(b, a));
    const carried = fitHint(grants);
    const value = carried.length === 0 ? null : hint(carried);
    if (value !== this.publishedHint) {
      this.publishedHint = value;
      for (const listener of [...this.hintListeners]) {
        listener(value);
      }
    }
  }
  // ---- the Warrants view
  /** The roles an agent holds now (this peer, judged as a peer, when none is named). */
  roles(agent = `${this.host.identity.peerId}/${PEER_ASKS}`) {
    return this.index.roles(agent, this.host.now());
  }
  /** Whether an agent may act: `verb` read, write or take, on its own entry or another's. */
  permits(agent, verb, space, kind = null, own = true) {
    return this.index.judge(agent, verb, space, kind, own, {}, this.host.now()).permitted;
  }
  /** Why an act is allowed or refused. */
  explain(agent, verb, space, kind = null, own = true) {
    return this.index.judge(agent, verb, space, kind, own, {}, this.host.now()).explain;
  }
  officers() {
    return this.index.officers(this.host.now());
  }
  book() {
    return this.index.book(this.host.now());
  }
  onChange(listener) {
    return this.index.onChange(listener);
  }
  /**
   * WarrantsAuthorizer for the space questions and the book's `op` permissions: SPACE_WRITE, SPACE_TAKE and
   * SPACE_READ judged from the index, KEY_HOLDER for a space the book names as `read` on it, any operation the book
   * names in an `op` permission from the roles; null when the book does not answer (the group's other rules do).
   */
  permitsOperation(agent, operation, scope = "") {
    const now = this.host.now();
    if (this.index.isOfficer(agent, now)) {
      return true;
    }
    if (operation === "SPACE_WRITE" || operation === "SPACE_TAKE" || operation === "SPACE_READ") {
      if (scope.length === 0) {
        return null;
      }
      const verb = operation === "SPACE_WRITE" ? WRITE : operation === "SPACE_TAKE" ? TAKE : READ;
      return this.index.judge(agent, verb, scope, null, false, {}, now).permitted || verb !== READ && this.index.judge(agent, verb, scope, null, true, {}, now).permitted;
    }
    if (operation === "KEY_HOLDER" && scope.length > 0 && (this.index.book(now)?.spaces.has(scope) ?? false)) {
      return this.index.judge(agent, READ, scope, null, false, {}, now).permitted;
    }
    return this.index.judgeOperation(agent, operation, scope, now);
  }
  // ---- admission, per space
  /** The posture of a space now; closed before any book counts (D27); `warrants` reads as guarded. */
  posture(space) {
    return space === SPACE ? "guarded" : postureOf(this.index.book(this.host.now()), space);
  }
  /** WarrantsAdmission.admitsRead: whether the agent may read the space now (SPACE_READ). */
  admitsRead(agent, space, nowMillis = this.host.now()) {
    return space === SPACE || this.index.judge(agent, READ, space, null, false, {}, nowMillis).permitted;
  }
  // ---- read secrecy (SPEC §7.5a "Read secrecy", §5.3 "Gated streams"; srad/authorization.md D29)
  /**
   * WarrantsAdmission.serving: how this replica serves a space to a member, judged by this replica's own counted book
   * for both peers ({@link WarrantsIndex.peerReads}, {@link WarrantsIndex.peerWrites}). Only a `closed` space is ever
   * withheld; `warrants`, `guarded` and `open` spaces are served to every member, as before. Both read, `FULL`; this
   * peer reads and the member writes without reading, `COLLECT` (the member is a drop box); this peer writes without
   * reading and the member reads, `DELIVER` (this replica is the drop box); anything else `NONE`, both ways.
   */
  serving(self, peer, space, nowMillis = this.host.now()) {
    if (space === SPACE || postureOf(this.index.book(nowMillis), space) !== "closed") {
      return "FULL";
    }
    const selfReads = this.index.peerReads(self, space, nowMillis);
    const peerReads = this.index.peerReads(peer, space, nowMillis);
    if (selfReads && peerReads) {
      return "FULL";
    }
    if (selfReads && this.index.peerWrites(peer, space, nowMillis)) {
      return "COLLECT";
    }
    if (peerReads && this.index.peerWrites(self, space, nowMillis)) {
      return "DELIVER";
    }
    return "NONE";
  }
  /**
   * GroupWarrants.servingTo, the bus's stream gate (D29c): how a stream this peer holds no replica of is served to a
   * member. A space's stream (`space:<name>`) and a ref's push stream (`pdt:<space>:<ref>`) go to the space's readers;
   * every other stream, and every space that is not `closed`, to everyone.
   */
  streamServing(streamId, peer, nowMillis = this.host.now()) {
    const space = spaceOfStream(streamId);
    return space === null || this.index.peerReads(peer, space, nowMillis) ? "FULL" : "NONE";
  }
  /**
   * WarrantsAdmission.readsAll (D29h): an agent reads every entry of the space when the space is not `closed`, when it
   * is an officer, or when a role of its subjects holds `read <space>` (or `read *`) without a kind. Before the book
   * every space is `closed` (D27), so only the founder's agents read.
   */
  readsAll(agent, space, nowMillis = this.host.now()) {
    if (space === SPACE || postureOf(this.index.book(nowMillis), space) !== "closed") {
      return true;
    }
    return this.index.judge(agent, READ, space, null, false, {}, nowMillis).permitted;
  }
  /**
   * WarrantsAdmission.readsAny (D29h): an agent may read some entry when it reads all of them, or when a role of its
   * subjects holds `read` or `take` on the space for some kind (D29g per agent). A refusal is counted (verb `read`).
   * The peer does not ask when the agent issued an entry it holds (D44: the agent then reads its own entries).
   */
  readsAny(agent, space, nowMillis = this.host.now()) {
    if (this.readsAll(agent, space, nowMillis) || this.anyKind(agent, READ, space, nowMillis) || this.anyKind(agent, TAKE, space, nowMillis)) {
      return true;
    }
    const decision = this.index.judge(agent, READ, space, null, false, {}, nowMillis);
    this.index.refusals.refused(space, READ, decision.reason ?? "posture", decision.explain);
    return false;
  }
  /**
   * WarrantsAdmission.admitsRead per entry (D29h): the agent may read the entry when a permission of its roles covers
   * reading its kind, or taking it (its own, or any). D44: an agent always reads the entries it issued itself, whatever
   * its read rights, as its replica holds them; it learns nothing more of what became of them (D29i).
   */
  admitsReadEntry(agent, space, facts, nowMillis = this.host.now()) {
    const own = facts !== null && facts.owner !== null && facts.owner === agent;
    if (own || this.readsAll(agent, space, nowMillis)) {
      return true;
    }
    const kind = facts === null ? null : facts.kind;
    return this.index.judge(agent, READ, space, kind, false, {}, nowMillis).permitted || this.index.judge(agent, TAKE, space, kind, own, {}, nowMillis).permitted;
  }
  /** WarrantsAdmission.explainRead: why the agent may not read the space, in words it can act on. */
  explainRead(agent, space, nowMillis = this.host.now()) {
    return this.index.judge(agent, READ, space, null, false, {}, nowMillis).explain;
  }
  /** WarrantsAdmission.dropBox (D29b): this peer may write the `closed` space and may not read it. */
  dropBox(self, space, nowMillis = this.host.now()) {
    return space !== SPACE && postureOf(this.index.book(nowMillis), space) === "closed" && !this.index.peerReads(self, space, nowMillis) && this.index.peerWrites(self, space, nowMillis);
  }
  /**
   * WarrantsAdmission.refusesAttach (AZ-E-04): with a counted book, a peer that may neither read nor write a `closed`
   * space attaches no replica of it; the refusal is counted `no-read`. Before the book counts (D27) the attach proceeds
   * and holders serve it nothing until their books say this peer reads. Null when the attach may proceed.
   */
  refusesAttach(self, space, nowMillis = this.host.now()) {
    const book = this.index.book(nowMillis);
    if (space === SPACE || book === null || postureOf(book, space) !== "closed" || this.index.peerReads(self, space, nowMillis) || this.index.peerWrites(self, space, nowMillis)) {
      return null;
    }
    this.index.refusals.refused(space, READ, "no-read", `attach ${space} needs read ${space}: the space is closed (SPEC \xA77.5a, AZ-E-04)`);
    return `cannot attach the closed space '${space}': peer ${self} holds no read on it (SPEC \xA77.5a, AZ-E-04); a steward or an officer may grant read ${space}, or write ${space} to use it as a drop box`;
  }
  /** WarrantsAdmission.admits: the coarse question, whether the agent may perform the scope on some entry of the space. */
  admits(agent, scope, space, nowMillis = this.host.now()) {
    if (this.index.isOfficer(agent, nowMillis)) {
      return true;
    }
    if (space === SPACE) {
      return scope === "WRITE";
    }
    const verb = scope === "TAKE" ? TAKE : WRITE;
    return this.index.judge(agent, verb, space, null, true, {}, nowMillis).permitted || this.index.judge(agent, verb, space, null, false, {}, nowMillis).permitted || this.anyKind(agent, verb, space, nowMillis);
  }
  anyKind(agent, verb, space, nowMillis) {
    const book = this.index.book(nowMillis);
    if (book === null) {
      return false;
    }
    for (const role of this.index.roles(agent, nowMillis)) {
      for (const p of book.roles.get(role)?.grants ?? []) {
        if (!p.isOperation && p.verb === verb && coversSpace(p, space)) {
          return true;
        }
      }
    }
    return false;
  }
  /**
   * WarrantsAdmission.admitsEntry: one act on one entry. In `warrants` a book or grant counts when its signer is the
   * writer's peer and has the standing its rules need (it is then offered to the index); any other kind and every
   * take need officer. Elsewhere the index judges by posture, roles, kind, own or any, and attested tags. A refusal is
   * counted.
   */
  admitsEntry(agent, scope, space, facts, nowMillis = this.host.now()) {
    if (facts === null) {
      return this.admits(agent, scope, space, nowMillis);
    }
    const verb = scope === "TAKE" ? TAKE : WRITE;
    if (space === SPACE) {
      return this.admitsWarrants(agent, scope, verb, facts, nowMillis);
    }
    const own = scope === "WRITE" || facts.owner !== null && facts.owner === agent;
    const decision = this.index.judge(agent, verb, space, facts.kind, own, facts.tags, nowMillis);
    if (!decision.permitted) {
      this.index.refusals.refused(space, verb, decision.reason, decision.explain);
      return false;
    }
    if (decision.officer && scope === "WRITE") {
      this.index.refusals.officerWrote(this.officerSubject(agent, nowMillis), nowMillis);
    }
    return true;
  }
  admitsWarrants(agent, scope, verb, facts, nowMillis) {
    const recordKind = facts.kind === BOOK_TYPE || facts.kind === GRANT_TYPE;
    if (scope === "WRITE" && recordKind) {
      const value = facts.value();
      const verdict = this.index.judgeRecord(value, agent, nowMillis);
      if (!verdict.counts) {
        this.index.refusals.refused(SPACE, verb, verdict.reason, verdict.explain);
        return false;
      }
      if (value instanceof RoleBook) {
        this.index.offerBook(value, nowMillis);
      } else if (value instanceof RoleGrant) {
        this.index.offerGrant(value, nowMillis);
      }
      if (this.index.isOfficer(agent, nowMillis)) {
        this.index.refusals.officerWrote(this.officerSubject(agent, nowMillis), nowMillis);
      }
      return true;
    }
    if (this.index.isOfficer(agent, nowMillis)) {
      if (scope === "WRITE") {
        this.index.refusals.officerWrote(this.officerSubject(agent, nowMillis), nowMillis);
      }
      return true;
    }
    this.index.refusals.refused(SPACE, verb, "posture", `${verb} ${SPACE} needs officer: only books and grants from signers with standing are written there`);
    return false;
  }
  /** WarrantsAdmission.strikesOnRefusal: only a forged book or grant in `warrants`, which can never count. */
  strikesOnRefusal(agent, space, facts, nowMillis = this.host.now()) {
    if (space !== SPACE || facts === null || facts.kind !== BOOK_TYPE && facts.kind !== GRANT_TYPE) {
      return false;
    }
    return this.index.judgeRecord(facts.value(), agent, nowMillis).strikes;
  }
  /** WarrantsAdmission.explain. */
  explainEntry(agent, scope, space, facts, nowMillis = this.host.now()) {
    const verb = scope === "TAKE" ? TAKE : WRITE;
    if (space === SPACE) {
      if (facts !== null && scope === "WRITE") {
        return this.index.judgeRecord(facts.value(), agent, nowMillis).explain;
      }
      return `${verb} ${SPACE} needs officer`;
    }
    if (facts === null) {
      const any = this.index.judge(agent, verb, space, null, false, {}, nowMillis);
      const own2 = this.index.judge(agent, verb, space, null, true, {}, nowMillis);
      return (own2.permitted ? any : own2).explain;
    }
    const own = scope === "WRITE" || facts.owner !== null && facts.owner === agent;
    return this.index.judge(agent, verb, space, facts.kind, own, facts.tags, nowMillis).explain;
  }
  officerSubject(agent, nowMillis) {
    const subject = agentSubject(agent);
    return peerOf(agent) !== this.founder && localOf(agent) !== PEER_ASKS && this.index.officers(nowMillis).includes(subject) ? subject : peerSubject(peerOf(agent));
  }
  // ---- writing (founder, officers and stewards)
  stamp(now) {
    return `${Math.trunc(now)}:0:${this.host.identity.peerId}`;
  }
  /** GroupWarrants.writeBook: signs the next book version and writes it into `warrants` under a 365-day lease. */
  writeBook(fields) {
    const now = this.host.now();
    const book = signBook({
      ...fields,
      group: this.host.group,
      version: this.index.bookVersion(now) + 1n,
      issuedAt: this.stamp(now)
    }, this.host.identity);
    this.host.writeWarrantsEntry(BOOK_TYPE, book.dict, BOOK_LEASE_MILLIS);
    this.lastBookWrite = now;
    return book;
  }
  /** GroupWarrants.signGrant: the next grant version for a subject, signed, not written. */
  signGrant(subject, roles, lifetimeMillis = DEFAULT_GRANT_LIFETIME_MILLIS, now = this.host.now()) {
    const version = (this.index.grant(subject, now)?.version ?? 0n) + 1n;
    const at = Math.trunc(now);
    return signGrant({
      group: this.host.group,
      subject,
      roles,
      book: this.index.bookVersion(now),
      version,
      issuedAt: this.stamp(now),
      notBefore: instantIso(at),
      notAfter: instantIso(at + lifetimeMillis)
    }, this.host.identity);
  }
  /** GroupWarrants.grant: signs and writes a grant, under a lease that ends at its `notAfter`. */
  grant(subject, roles, lifetimeMillis = DEFAULT_GRANT_LIFETIME_MILLIS) {
    const now = this.host.now();
    const grant = this.signGrant(subject, roles, lifetimeMillis, now);
    this.host.writeWarrantsEntry(GRANT_TYPE, grant.dict, Math.max(1, Math.trunc(lifetimeMillis)));
    return grant;
  }
  /** A newer, empty grant: revokes every role the subject held. */
  revoke(subject) {
    return this.grant(subject, []);
  }
  /**
   * GroupWarrants.renewDue: re-signs each live grant this peer signed that is a day old, with the same lifetime (D8),
   * and re-writes a book it wrote at two thirds of its lease. Returns how many entries it wrote. A host calls it on
   * its own schedule (Java checks hourly).
   */
  renewDue(now = this.host.now()) {
    const self = this.host.identity.peerId;
    if (this.index.standing(self, now) === "none") {
      return 0;
    }
    let written = 0;
    for (const [subject, g] of this.index.countedGrants(now)) {
      if (g.issuer !== self || g.revokes || !g.liveAt(now) || BigInt(Math.trunc(now)) * NANOS_PER_MILLI < g.notBeforeNanos + BigInt(RENEW_EVERY_MILLIS) * NANOS_PER_MILLI) {
        continue;
      }
      const lifetime = Number((g.notAfterNanos - g.notBeforeNanos) / NANOS_PER_MILLI);
      try {
        const renewed = this.signGrant(subject, g.roles, lifetime, now);
        this.host.writeWarrantsEntry(GRANT_TYPE, renewed.dict, Math.max(1, lifetime));
        written++;
      } catch {
      }
    }
    const book = this.index.book(now);
    if (book !== null && book.issuer === self) {
      const last = this.lastBookWrite ?? Number(parseHlc(book.issuedAt)?.physical ?? 0n);
      if (now >= last + BOOK_LEASE_MILLIS * 2 / 3) {
        this.host.writeWarrantsEntry(BOOK_TYPE, book.dict, BOOK_LEASE_MILLIS);
        this.lastBookWrite = now;
        written++;
      }
    }
    return written;
  }
};

// ../../agentspaces-typescript/build/src/transport.js
var defaults = /* @__PURE__ */ new Map();
var DIALER_PACKAGES = {
  tcp: "@agentspaces/client/node or @agentspaces/node",
  tls: "@agentspaces/client/node or @agentspaces/node",
  ws: "@agentspaces/client",
  wss: "@agentspaces/client",
  http: "@agentspaces/client",
  https: "@agentspaces/client",
  webrtc: "@agentspaces/webrtc"
};
function registerDefaultDialer(dialer) {
  defaults.set(dialer.scheme.toLowerCase(), dialer);
}
function defaultDialers() {
  return [...defaults.values()];
}
var ChannelEvents = class {
  receiver = null;
  early = [];
  closeListeners = [];
  closedReason = null;
  progressListener = null;
  /** Reads that brought part of a frame and no whole one (see {@link FrameChannel.onProgress}). */
  partialReads = 0;
  onProgress(listener) {
    this.progressListener = listener;
  }
  /** Bytes of a frame still arriving were read: tells the progress listener, if any. */
  progress() {
    if (this.closedReason !== null) {
      return;
    }
    this.partialReads += 1;
    try {
      this.progressListener?.();
    } catch {
    }
  }
  get closed() {
    return this.closedReason !== null;
  }
  onFrame(receiver) {
    this.receiver = receiver;
    const early = this.early;
    this.early = [];
    for (const frame of early) {
      receiver(frame);
    }
  }
  deliver(frame) {
    if (this.closedReason !== null) {
      return;
    }
    if (this.receiver === null) {
      this.early.push(frame);
    } else {
      this.receiver(frame);
    }
  }
  onClose(listener) {
    if (this.closedReason !== null) {
      listener(this.closedReason);
    } else {
      this.closeListeners.push(listener);
    }
  }
  /** Marks the channel ended and fires each listener once; later calls do nothing. */
  close(reason) {
    if (this.closedReason !== null) {
      return;
    }
    this.closedReason = reason;
    this.early = [];
    for (const listener of this.closeListeners.splice(0)) {
      try {
        listener(reason);
      } catch {
      }
    }
  }
};

// ../../agentspaces-typescript/build/src/transport/http.js
var MEDIA_TYPE2 = "application/vnd.agentspaces.frames";
var MAX_BATCH_FRAMES = 64;
var UPLOAD_BYTES = 1024 * 1024;
var MAX_BODY = 9 * 1024 * 1024;
function encodeBatch(frames) {
  if (frames.length > MAX_BATCH_FRAMES) {
    throw new Error(`more than ${MAX_BATCH_FRAMES} frames in one body`);
  }
  let total = 0;
  for (const frame of frames) {
    if (frame.length === 0 || frame.length > MAX_FRAME_BYTES) {
      throw new Error(`frame of ${frame.length} bytes: a frame is 1 to ${MAX_FRAME_BYTES} bytes`);
    }
    total += 4 + frame.length;
  }
  if (total > MAX_BODY) {
    throw new Error(`body of ${total} bytes exceeds ${MAX_BODY}`);
  }
  return concat(...frames.flatMap((f) => [int32be(f.length), f]));
}
function decodeBatch(body) {
  if (body.length > MAX_BODY) {
    throw new Error(`body exceeds ${MAX_BODY} bytes`);
  }
  const frames = [];
  let offset = 0;
  while (offset < body.length) {
    if (body.length - offset < 4) {
      throw new Error("truncated length prefix");
    }
    const length2 = readInt32be(body, offset);
    offset += 4;
    if (length2 <= 0 || length2 > MAX_FRAME_BYTES || length2 > body.length - offset) {
      throw new Error(`bad frame length ${length2}`);
    }
    frames.push(body.slice(offset, offset + length2));
    offset += length2;
    if (frames.length > MAX_BATCH_FRAMES) {
      throw new Error(`more than ${MAX_BATCH_FRAMES} frames in one body`);
    }
  }
  return frames;
}
async function readBody(response, progress) {
  const reader = response.body?.getReader();
  if (reader === void 0) {
    return new Uint8Array(await response.arrayBuffer());
  }
  const parts = [];
  let total = 0;
  for (; ; ) {
    const { done, value } = await reader.read();
    if (done) {
      break;
    }
    total += value.length;
    if (total > MAX_BODY) {
      await reader.cancel().catch(() => void 0);
      throw new Error(`body exceeds ${MAX_BODY} bytes`);
    }
    parts.push(value);
    progress();
  }
  const body = new Uint8Array(total);
  let offset = 0;
  for (const part of parts) {
    body.set(part, offset);
    offset += part.length;
  }
  return body;
}
var HttpChannel = class {
  scheme;
  session;
  events = new ChannelEvents();
  outbound = [];
  wake = null;
  stopping = false;
  longPoll;
  idle;
  doFetch;
  constructor(scheme, session, options) {
    this.scheme = scheme;
    this.session = session;
    this.longPoll = options.longPollMillis ?? 25e3;
    this.idle = options.idleTimeoutMillis ?? 6e4;
    const doFetch = options.fetch ?? globalThis.fetch;
    this.doFetch = (input, init) => doFetch(input, init);
    void this.uploadLoop();
    void this.downloadLoop();
  }
  get remote() {
    return this.session;
  }
  attestedPeer() {
    return null;
  }
  send(frame) {
    if (this.events.closed || frame.length === 0 || frame.length > MAX_FRAME_BYTES) {
      return;
    }
    this.outbound.push(frame);
    this.wake?.();
  }
  onFrame(receiver) {
    this.events.onFrame(receiver);
  }
  onClose(listener) {
    this.events.onClose(listener);
  }
  onProgress(listener) {
    this.events.onProgress(listener);
  }
  close() {
    if (this.events.closed) {
      return;
    }
    this.stopping = true;
    this.wake?.();
    this.events.close("closed by this end");
    this.doFetch(this.session, { method: "DELETE" }).catch(() => void 0);
  }
  end(reason) {
    this.stopping = true;
    this.wake?.();
    this.events.close(reason);
  }
  async request(url, init, timeoutMillis) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMillis);
    try {
      return await this.doFetch(url, { ...init, signal: controller.signal });
    } finally {
      clearTimeout(timer);
    }
  }
  async uploadLoop() {
    let seq = 0;
    let lastSuccess = Date.now();
    while (!this.stopping) {
      if (this.outbound.length === 0) {
        await new Promise((resolve) => {
          this.wake = resolve;
          setTimeout(resolve, 1e3);
        });
        this.wake = null;
        continue;
      }
      const batch = [];
      let bytes = 0;
      while (this.outbound.length > 0 && batch.length < MAX_BATCH_FRAMES && (batch.length === 0 || bytes + this.outbound[0].length <= UPLOAD_BYTES)) {
        const frame = this.outbound.shift();
        batch.push(frame);
        bytes += frame.length;
      }
      seq++;
      const body = encodeBatch(batch);
      while (!this.stopping) {
        try {
          const response = await this.request(`${this.session}/up`, {
            method: "POST",
            body: new Uint8Array(body).buffer,
            headers: { "content-type": MEDIA_TYPE2, "aspace-seq": String(seq) }
          }, 3e4);
          if (response.status === 204) {
            lastSuccess = Date.now();
            break;
          }
          this.end(`upload answered ${response.status}`);
          return;
        } catch {
          if (Date.now() - lastSuccess > this.idle) {
            this.end("upload idle timeout");
            return;
          }
          await new Promise((r) => setTimeout(r, 500));
        }
      }
    }
  }
  async downloadLoop() {
    let ack = 0;
    let lastSuccess = Date.now();
    while (!this.stopping) {
      try {
        const response = await this.request(`${this.session}/down`, {
          method: "GET",
          headers: { "aspace-ack": String(ack) }
        }, this.longPoll + 15e3);
        lastSuccess = Date.now();
        if (response.status === 204) {
          continue;
        }
        if (response.status !== 200) {
          this.end(`download answered ${response.status}`);
          return;
        }
        const seq = Number(response.headers.get("aspace-seq") ?? -1);
        const frames = decodeBatch(await readBody(response, () => this.events.progress()));
        if (seq === ack + 1) {
          for (const frame of frames) {
            this.events.deliver(frame);
          }
          ack = seq;
        }
      } catch {
        if (this.stopping) {
          return;
        }
        if (Date.now() - lastSuccess > this.idle) {
          this.end("download idle timeout");
          return;
        }
        await new Promise((r) => setTimeout(r, 500));
      }
    }
  }
};
var HttpDialer = class {
  scheme;
  options;
  constructor(scheme, options = {}) {
    this.scheme = scheme;
    this.options = options;
  }
  async dial(seed) {
    const base = `${this.scheme}://${seedAddress({ ...seed, path: seed.path ?? "/aspace/h" })}`;
    const doFetch = this.options.fetch ?? globalThis.fetch;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 1e4);
    let response;
    try {
      response = await doFetch(`${base}/open`, { method: "POST", signal: controller.signal });
    } finally {
      clearTimeout(timer);
    }
    const location = response.headers.get("location");
    if (response.status !== 201 || location === null) {
      throw new Error(`${base}/open answered ${response.status}`);
    }
    return new HttpChannel(this.scheme, new URL(location, `${base}/open`).toString(), this.options);
  }
};

// ../../agentspaces-typescript/build/src/transport/ws.js
var SUBPROTOCOL = "aspace.1";
var DIAL_TIMEOUT_MILLIS = 1e4;
var WsChannel = class {
  scheme;
  socket;
  remote;
  events = new ChannelEvents();
  constructor(scheme, socket, remote) {
    this.scheme = scheme;
    this.socket = socket;
    this.remote = remote;
    socket.onmessage = (event) => {
      const data = event.data;
      if (data instanceof ArrayBuffer) {
        this.deliver(new Uint8Array(data));
      } else if (ArrayBuffer.isView(data)) {
        this.deliver(new Uint8Array(data.buffer, data.byteOffset, data.byteLength).slice());
      } else if (typeof Blob !== "undefined" && data instanceof Blob) {
        data.arrayBuffer().then((buffer) => this.deliver(new Uint8Array(buffer)));
      } else {
        this.closeWith(1003, "text messages are not frames");
      }
    };
    socket.onclose = (event) => this.events.close(`closed (${event.code ?? "?"})`);
    socket.onerror = () => {
    };
  }
  deliver(frame) {
    if (frame.length > MAX_FRAME_BYTES) {
      this.closeWith(1009, "frame too large");
      return;
    }
    this.events.deliver(new Uint8Array(frame));
  }
  attestedPeer() {
    return null;
  }
  send(frame) {
    if (this.events.closed || frame.length === 0 || frame.length > MAX_FRAME_BYTES) {
      return;
    }
    try {
      this.socket.send(frame);
    } catch {
    }
  }
  onFrame(receiver) {
    this.events.onFrame(receiver);
  }
  onClose(listener) {
    this.events.onClose(listener);
  }
  close() {
    this.closeWith(1e3, "");
  }
  closeWith(code, reason) {
    try {
      this.socket.close(code, reason);
    } catch {
    }
    this.events.close(`closed by this end (${code})`);
  }
};
var WsDialer = class {
  scheme;
  factory;
  constructor(scheme, factory2 = (url, protocols) => new globalThis.WebSocket(url, protocols)) {
    this.scheme = scheme;
    this.factory = factory2;
    if (typeof globalThis.WebSocket !== "function" && factory2 === void 0) {
      throw new Error("this runtime has no WebSocket; the ws and wss dialers need one");
    }
  }
  dial(seed) {
    const url = `${this.scheme}://${seedAddress({ ...seed, path: seed.path ?? "/aspace" })}`;
    return new Promise((resolve, reject2) => {
      let socket;
      try {
        socket = this.factory(url, [SUBPROTOCOL]);
      } catch (e) {
        reject2(e instanceof Error ? e : new Error(String(e)));
        return;
      }
      socket.binaryType = "arraybuffer";
      let settled = false;
      const timer = setTimeout(() => {
        if (!settled) {
          settled = true;
          socket.close(1e3, "dial timeout");
          reject2(new Error(`WebSocket dial to ${url} timed out`));
        }
      }, DIAL_TIMEOUT_MILLIS);
      socket.onopen = () => {
        if (settled) {
          return;
        }
        settled = true;
        clearTimeout(timer);
        if (socket.protocol !== SUBPROTOCOL) {
          socket.close(1002, "subprotocol");
          reject2(new Error(`${url} did not select ${SUBPROTOCOL}`));
          return;
        }
        resolve(new WsChannel(this.scheme, socket, url));
      };
      socket.onerror = () => {
        if (!settled) {
          settled = true;
          clearTimeout(timer);
          reject2(new Error(`cannot open a WebSocket to ${url}`));
        }
      };
      socket.onclose = (event) => {
        if (!settled) {
          settled = true;
          clearTimeout(timer);
          reject2(new Error(`WebSocket to ${url} closed before opening (${event.code ?? "?"})`));
        }
      };
    });
  }
};

// ../../agentspaces-typescript/build/src/transport/defaults.js
if (typeof globalThis.WebSocket === "function") {
  registerDefaultDialer(new WsDialer("ws"));
  registerDefaultDialer(new WsDialer("wss"));
}
if (typeof fetch === "function") {
  registerDefaultDialer(new HttpDialer("http"));
  registerDefaultDialer(new HttpDialer("https"));
}

// ../../agentspaces-typescript/build/src/time.js
function monotonicMillis() {
  const perf = globalThis.performance;
  return perf !== void 0 ? perf.now() : Date.now();
}
function monotonicOf(timers) {
  return typeof timers.now === "function" ? () => timers.now() : monotonicMillis;
}
var WALL_STEP_MILLIS = 1e3;
var WallStepDetector = class {
  wall;
  mono;
  offset;
  constructor(wall, mono) {
    this.wall = wall;
    this.mono = mono;
    this.offset = wall() - mono();
  }
  /** The step since the last look, in milliseconds (positive forward), or 0 when the clocks moved together. */
  look() {
    const offset = this.wall() - this.mono();
    const step = offset - this.offset;
    this.offset = offset;
    return Math.abs(step) > WALL_STEP_MILLIS ? step : 0;
  }
};
var DueLoop = class {
  timers;
  options;
  backstopMillis;
  retryMillis;
  tasks = /* @__PURE__ */ new Map();
  mono;
  steps;
  handle = null;
  armedFor = null;
  running = false;
  stopped = false;
  wakeQueued = false;
  stats = {
    runs: 0,
    wakes: 0,
    failures: 0,
    lastLateMillis: 0,
    missedWakes: 0,
    reinitialised: 0,
    wallSteps: 0,
    lateWakes: 0
  };
  constructor(timers, options = {}) {
    this.timers = timers;
    this.options = options;
    this.mono = monotonicOf(timers);
    this.backstopMillis = options.backstopMillis ?? 6e4;
    this.retryMillis = options.retryMillis ?? 1e3;
    this.steps = new WallStepDetector(options.wall ?? Date.now, this.mono);
  }
  /** The loop's monotonic clock. */
  now() {
    return this.mono();
  }
  /** Adds (or replaces) a task, due at `firstDue` (now by default; null waits for a wake). */
  add(name, run, firstDue = this.mono()) {
    this.tasks.set(name, { name, run, due: firstDue, runs: 0, failures: 0, lastRunAt: null });
    this.arm();
    return this;
  }
  remove(name) {
    this.tasks.delete(name);
    this.arm();
  }
  has(name) {
    return this.tasks.has(name);
  }
  /** Asks a task (every task with no name) to run at once, on the next turn of the runtime's timers. */
  wake(name) {
    if (this.stopped) {
      return;
    }
    if (this.paused) {
      const now2 = this.mono();
      for (const task of this.tasks.values()) {
        if (name === void 0 || task.name === name) {
          task.due = task.due === null ? now2 : Math.min(task.due, now2);
        }
      }
      return;
    }
    const now = this.mono();
    for (const task of this.tasks.values()) {
      if (name === void 0 || task.name === name) {
        task.due = task.due === null ? now : Math.min(task.due, now);
      }
    }
    if (!this.wakeQueued && !this.running) {
      this.wakeQueued = true;
      this.clear();
      this.armedFor = now;
      this.handle = this.timers.setTimeout(() => this.onTimer(), 0);
    }
  }
  /** Moves a task's deadline (earlier or later); null waits for a wake. */
  reschedule(name, due) {
    const task = this.tasks.get(name);
    if (task !== void 0) {
      task.due = due;
      this.arm();
    }
  }
  /** The task's current deadline on the monotonic clock, or null. */
  dueOf(name) {
    return this.tasks.get(name)?.due ?? null;
  }
  /** Runs every task now, whatever its deadline (a hand-driven tick; safe by DW-1). */
  runAll() {
    const now = this.mono();
    for (const task of this.tasks.values()) {
      task.due = now;
    }
    this.runDue();
  }
  /** Stops the loop for good: its timer is cleared and nothing runs again. */
  stop() {
    this.stopped = true;
    this.clear();
  }
  get isStopped() {
    return this.stopped;
  }
  paused = false;
  /** Holds the loop's timer, keeping its tasks and their deadlines (a peer that closes and may dial again). */
  pause() {
    this.paused = true;
    this.clear();
    this.wakeQueued = false;
  }
  /** Re-arms a paused loop at its earliest deadline; every deadline already past runs at once. */
  resume() {
    if (!this.paused || this.stopped) {
      return;
    }
    this.paused = false;
    this.steps.look();
    this.arm();
  }
  get isPaused() {
    return this.paused;
  }
  /** The loop's own report (the watchdog's view), judged now. */
  health(graceMillis = 2 * WATCHDOG_PERIOD_MILLIS) {
    const now = this.mono();
    const overdue = [...this.tasks.values()].filter((t) => t.due !== null && now - t.due > graceMillis).map((t) => t.name);
    return { running: !this.stopped && !this.paused, ...this.stats, overdue, nextDue: this.nextDue() };
  }
  /**
   * The watchdog's check (§3.9): a loop whose earliest deadline passed more than `graceMillis` ago without a run lost
   * its timer or stopped running; it is re-armed at once, its tasks kept. Returns whether it had to.
   */
  check(graceMillis = 2 * WATCHDOG_PERIOD_MILLIS) {
    if (this.stopped || this.paused || this.running) {
      return false;
    }
    const now = this.mono();
    if (this.noticeWallStep(now)) {
      this.clear();
      this.wakeQueued = false;
      this.armedFor = now;
      this.handle = this.timers.setTimeout(() => this.onTimer(), 0);
      return false;
    }
    const next2 = this.nextDue();
    if (next2 === null || now - next2 <= graceMillis) {
      return false;
    }
    this.stats.reinitialised += 1;
    this.options.log?.(`${this.options.name ?? "loop"}: no run ${Math.round(now - next2)} ms past its deadline; re-armed`);
    this.clear();
    this.wakeQueued = false;
    this.armedFor = now;
    this.handle = this.timers.setTimeout(() => this.onTimer(), 0);
    return true;
  }
  nextDue() {
    let next2 = null;
    for (const task of this.tasks.values()) {
      if (task.due !== null) {
        next2 = next2 === null ? task.due : Math.min(next2, task.due);
      }
    }
    return next2;
  }
  clear() {
    if (this.handle !== null) {
      this.timers.clearTimeout(this.handle);
      this.handle = null;
    }
    this.armedFor = null;
  }
  /** Arms the one timer at the earliest deadline, never later than the backstop. */
  arm() {
    if (this.stopped || this.paused || this.running || this.wakeQueued) {
      return;
    }
    const now = this.mono();
    const next2 = this.nextDue();
    const at = Math.min(next2 ?? Number.POSITIVE_INFINITY, now + this.backstopMillis);
    if (this.armedFor !== null && this.armedFor === at) {
      return;
    }
    this.clear();
    this.armedFor = at;
    const handle = this.timers.setTimeout(() => this.onTimer(), Math.max(0, at - now));
    unrefIfPossible(handle);
    this.handle = handle;
  }
  onTimer() {
    this.handle = null;
    this.wakeQueued = false;
    if (this.stopped || this.paused) {
      return;
    }
    const now = this.mono();
    this.stats.wakes += 1;
    if (this.armedFor !== null) {
      this.stats.lastLateMillis = Math.max(0, now - this.armedFor);
    }
    const backstop = this.armedFor !== null && (this.nextDue() ?? Number.POSITIVE_INFINITY) > this.armedFor;
    const late = this.armedFor === null ? 0 : now - this.armedFor;
    this.armedFor = null;
    if (this.noticeWallStep(now)) {
    } else if (late > LATE_WAKE_MILLIS && this.reportLateWake(late)) {
    } else if (backstop) {
      for (const task of this.tasks.values()) {
        if (task.due !== null && task.due < now - this.backstopMillis) {
          this.stats.missedWakes += 1;
        }
      }
    }
    this.runDue();
  }
  /** The monotonic instant the last late wake reported was seen: a later sight of a gap that began before it is the same. */
  lateSeenAt = Number.NEGATIVE_INFINITY;
  /**
   * Reports a late wake once (owner decision 3 of 2026-11-23): a gap that began before the last one reported ended is
   * the same freeze seen again (the watchdog's tick and the loop's own timer both come back late from it). Returns
   * whether it was reported.
   */
  reportLateWake(lateMillis) {
    const now = this.mono();
    if (now - lateMillis < this.lateSeenAt) {
      return false;
    }
    this.lateSeenAt = now;
    this.stats.lateWakes += 1;
    try {
      this.options.onLateWake?.(lateMillis);
    } catch (e) {
      this.options.log?.(`${this.options.name ?? "loop"}: late-wake hook failed: ${String(e)}`);
    }
    return true;
  }
  /**
   * The watchdog's tick came back `lateMillis` past its period: reports it (unless the loop's own timer already did),
   * asks every task again (their deadlines passed in the gap) and re-arms at once. A wall step seen on the same look
   * was already answered.
   */
  lateWake(lateMillis) {
    if (this.stopped || this.paused) {
      return;
    }
    this.reportLateWake(lateMillis);
    if (this.running) {
      return;
    }
    const now = this.mono();
    for (const task of this.tasks.values()) {
      task.due = task.due === null ? null : Math.min(task.due, now);
    }
    this.clear();
    this.wakeQueued = false;
    this.armedFor = now;
    this.handle = this.timers.setTimeout(() => this.onTimer(), 0);
  }
  /** Looks for a wall step; on one, reports it and makes every task due now (§3.6). Returns whether it saw one. */
  noticeWallStep(now) {
    const step = this.steps.look();
    if (step === 0) {
      return false;
    }
    this.stats.wallSteps += 1;
    try {
      this.options.onWallStep?.(step);
    } catch (e) {
      this.options.log?.(`${this.options.name ?? "loop"}: wall-step hook failed: ${String(e)}`);
    }
    for (const task of this.tasks.values()) {
      task.due = now;
    }
    return true;
  }
  runDue() {
    if (this.running) {
      return;
    }
    this.running = true;
    try {
      for (let pass = 0; pass < 4; pass++) {
        const now = this.mono();
        const due = [...this.tasks.values()].filter((t) => t.due !== null && t.due <= now);
        if (due.length === 0) {
          break;
        }
        for (const task of due) {
          if (this.tasks.get(task.name) !== task || this.stopped) {
            continue;
          }
          task.due = null;
          task.runs += 1;
          task.lastRunAt = now;
          this.stats.runs += 1;
          let next2;
          try {
            next2 = task.run(now);
          } catch (e) {
            task.failures += 1;
            this.stats.failures += 1;
            this.options.log?.(`${this.options.name ?? "loop"}: task ${task.name} failed: ${e instanceof Error ? e.message : String(e)}`);
            next2 = now + this.retryMillis;
          }
          if (task.due === null || next2 !== null && next2 < task.due) {
            task.due = next2;
          }
        }
      }
    } finally {
      this.running = false;
      this.wakeQueued = false;
      if (!this.stopped) {
        this.arm();
      }
    }
  }
};
function unrefIfPossible(handle) {
  const maybe = handle;
  if (maybe !== null && typeof maybe === "object" && typeof maybe.unref === "function") {
    maybe.unref();
  }
}
var WATCHDOG_PERIOD_MILLIS = 2e3;
var LATE_WAKE_MILLIS = 3e4;
var Watchdog = class {
  timers;
  periodMillis;
  loops = /* @__PURE__ */ new Set();
  ticker = null;
  mono;
  lastCheckAt = null;
  checks = 0;
  reinitialised = 0;
  /** Ticks that came back more than {@link LATE_WAKE_MILLIS} past their period. */
  lateWakes = 0;
  constructor(timers, periodMillis = WATCHDOG_PERIOD_MILLIS) {
    this.timers = timers;
    this.periodMillis = periodMillis;
    this.mono = monotonicOf(timers);
  }
  /** Watches a loop; the watchdog's tick starts with the first loop and stops with the last. */
  watch(loop) {
    this.loops.add(loop);
    if (this.ticker === null) {
      this.ticker = this.timers.every(this.periodMillis, () => this.checkAll());
    }
    return () => this.unwatch(loop);
  }
  unwatch(loop) {
    this.loops.delete(loop);
    if (this.loops.size === 0 && this.ticker !== null) {
      this.ticker.stop();
      this.ticker = null;
      this.lastCheckAt = null;
    }
  }
  /**
   * Checks at once when this watchdog's own tick is overdue by a late wake (a frozen process whose timers have not
   * run yet), so a caller about to judge by elapsed time (members by their age) sees the wake first. Returns whether it
   * checked.
   */
  catchUp() {
    if (this.lastCheckAt === null || this.mono() - this.lastCheckAt - this.periodMillis <= LATE_WAKE_MILLIS) {
      return false;
    }
    this.checkAll();
    return true;
  }
  /** One check of every watched loop; returns how many it re-armed. */
  checkAll() {
    this.checks += 1;
    const now = this.mono();
    const late = this.lastCheckAt === null ? 0 : now - this.lastCheckAt - this.periodMillis;
    this.lastCheckAt = now;
    if (late > LATE_WAKE_MILLIS) {
      this.lateWakes += 1;
    }
    let rearmed = 0;
    for (const loop of [...this.loops]) {
      if (loop.isStopped) {
        this.loops.delete(loop);
        continue;
      }
      if (loop.isPaused) {
        continue;
      }
      if (late > LATE_WAKE_MILLIS) {
        loop.lateWake(late);
      }
      if (loop.check(2 * this.periodMillis)) {
        rearmed += 1;
      }
    }
    this.reinitialised += rearmed;
    if (this.loops.size === 0 && this.ticker !== null) {
      this.ticker.stop();
      this.ticker = null;
      this.lastCheckAt = null;
    }
    return rearmed;
  }
  get watched() {
    return this.loops.size;
  }
};

// ../../agentspaces-typescript/build/src/platform.js
var systemTimers = {
  setTimeout: (fn, millis) => globalThis.setTimeout(fn, millis),
  clearTimeout: (handle) => globalThis.clearTimeout(handle),
  now: monotonicMillis,
  every(periodMillis, fn) {
    let next2 = monotonicMillis() + periodMillis;
    let handle = null;
    let stopped = false;
    const state = {
      lastDriftMillis: 0,
      lateRuns: 0,
      stop() {
        stopped = true;
        if (handle !== null) {
          globalThis.clearTimeout(handle);
        }
      }
    };
    const schedule = () => {
      handle = globalThis.setTimeout(run, Math.max(0, next2 - monotonicMillis()));
      unrefIfPossible2(handle);
    };
    const run = () => {
      if (stopped) {
        return;
      }
      const now = monotonicMillis();
      state.lastDriftMillis = Math.max(0, now - next2);
      state.lateRuns = state.lastDriftMillis > periodMillis ? state.lateRuns + 1 : 0;
      next2 = Math.max(next2 + periodMillis, now + 1);
      try {
        fn();
      } finally {
        if (!stopped) {
          schedule();
        }
      }
    };
    schedule();
    return state;
  }
};
function unrefIfPossible2(handle) {
  const maybe = handle;
  if (typeof maybe?.unref === "function") {
    maybe.unref();
  }
}

// ../../agentspaces-typescript/build/src/redial.js
var REDIAL_TABLE_MILLIS = Object.freeze([5e3, 1e4, 2e4, 3e4]);
var REDIAL_SPREAD = 0.1;
var RedialTable = class {
  random;
  /** The index of the next wait in the table. */
  position = 0;
  /** `random` gives a value in [0, 1), as `Math.random` does; a test passes a fixed one. */
  constructor(random = Math.random) {
    this.random = random;
  }
  /**
   * The next wait, and the position moves on (wrapping after the last). `firstMillis` scales the table so that its
   * first wait is that long: 5 000 (the default) gives the table itself, and a host or test configured with a shorter
   * reconnect interval keeps the table's shape at its own scale.
   */
  next(firstMillis = REDIAL_TABLE_MILLIS[0]) {
    const wait = REDIAL_TABLE_MILLIS[this.position] * (firstMillis / REDIAL_TABLE_MILLIS[0]);
    this.position = (this.position + 1) % REDIAL_TABLE_MILLIS.length;
    return wait * (1 + REDIAL_SPREAD * (2 * this.random() - 1));
  }
  /** Back to the first wait: a link that held at least 5 s ended, or the host woke from sleep. */
  reset() {
    this.position = 0;
  }
};

// ../../agentspaces-typescript/build/src/trie.js
var LEAF_MAX = 32;
var PATH_MAX = 64;
var NODES_BYTES = 384;
var FINGERPRINT_BYTES = 16;
var EMPTY = new Uint8Array(0);
var LF = 10;
function hasControl(text) {
  for (let i = 0; i < text.length; i++) {
    const code = text.charCodeAt(i);
    if (code < 32 || code === 127) {
      return true;
    }
  }
  return false;
}
function keyOf(id) {
  return cryptoPort().sha256(utf8(id));
}
function nibbleAt(key, i) {
  const b = key[i >> 1];
  return (i & 1) === 0 ? b >> 4 : b & 15;
}
function keyStartsWith(key, path) {
  for (let i = 0; i < path.length; i++) {
    if (nibbleAt(key, i) !== path[i]) {
      return false;
    }
  }
  return true;
}
function fingerprintOf(preimage) {
  return cryptoPort().sha256(preimage).slice(0, FINGERPRINT_BYTES);
}
function entryIdOf(line) {
  if (line.length < 4 || line.charAt(1) !== ":" || line.charAt(0) !== "e" && line.charAt(0) !== "c") {
    return null;
  }
  const eq2 = line.lastIndexOf("=");
  return eq2 <= 2 ? null : line.substring(2, eq2);
}
function slotLines(id, holding2) {
  if (hasControl(id)) {
    return [];
  }
  const out = /* @__PURE__ */ new Set();
  if (!(holding2.lapsed && holding2.state !== null)) {
    const hash = holding2.state ?? holding2.dropped ?? null;
    if (hash !== null) {
      out.add(`e:${id}=${hash}`);
    }
    if (holding2.claim !== null) {
      out.add(`c:${id}=${holding2.claim}`);
    }
  }
  for (const ack of holding2.acks) {
    out.add(ack);
  }
  return [...out].filter((line) => !hasControl(line));
}
function sortedLineBytes(lines) {
  const seen = /* @__PURE__ */ new Set();
  const out = [];
  for (const line of lines) {
    if (!seen.has(line)) {
      seen.add(line);
      out.push(utf8(line));
    }
  }
  return out.sort(compare);
}
function joinLines(lines) {
  if (lines.length === 0) {
    return EMPTY;
  }
  let size = lines.length - 1;
  for (const line of lines) {
    size += line.length;
  }
  const out = new Uint8Array(size);
  let at = 0;
  for (let i = 0; i < lines.length; i++) {
    if (i > 0) {
      out[at++] = LF;
    }
    out.set(lines[i], at);
    at += lines[i].length;
  }
  return out;
}
var EMPTY_NODE = { count: 0, inner: false, preimage: EMPTY, fingerprint: null, bytes: 0 };
var TrieNode = class {
  count = 0;
  /** The bytes of the lines under the node, as {@link AuditNode.bytes}. */
  bytes = 0;
  slots = /* @__PURE__ */ new Map();
  children = null;
  /** The cached preimage and fingerprint, cleared on every change under this node. */
  preimage = null;
  fingerprint = null;
  invalidate() {
    this.preimage = null;
    this.fingerprint = null;
  }
};
var HashTrie = class {
  root = new TrieNode();
  hash = null;
  /** Every slot by id, so a lookup or a replacement costs no walk. */
  byId = /* @__PURE__ */ new Map();
  /** The number of slots, the count of the root. */
  get size() {
    return this.root.count;
  }
  /** The ids of every slot, in no particular order. */
  ids() {
    return this.byId.keys();
  }
  /** The lines of a slot, sorted by UTF-8 bytes, or undefined when the trie holds none for the id. */
  get(id) {
    return this.byId.get(id)?.lines;
  }
  /**
   * Sets the audited lines of an entry id; no lines removes its slot. A caller filters what is audited (a lapsed
   * state, a control character) before it calls this; an id with a control character is refused here too, so no
   * caller can make a leaf preimage name two sets.
   */
  put(id, lines) {
    const kept = hasControl(id) ? [] : [...new Set([...lines].filter((line) => line.length > 0 && !hasControl(line)))];
    if (kept.length === 0) {
      this.remove(id);
      return;
    }
    const encoded = kept.map((line) => ({ line, bytes: utf8(line) })).sort((a, b) => compare(a.bytes, b.bytes));
    const sorted = encoded.map(({ line }) => line);
    const before = this.byId.get(id);
    if (before !== void 0 && before.lines.length === sorted.length && before.lines.every((line, i) => line === sorted[i])) {
      return;
    }
    const bytes = encoded.reduce((sum, { bytes: b }) => sum + b.length + 1, 0);
    const slot = { id, key: before?.key ?? keyOf(id), lines: sorted, bytes };
    this.byId.set(id, slot);
    this.hash = null;
    this.insert(this.root, slot, 0, bytes - (before?.bytes ?? 0));
  }
  /**
   * Whether this trie holds a line under a path: the slot of the id the line names begins with the path and lists
   * the line. It reads one slot, so an asker compares a partner's lines in proportion to the answer, never to its own
   * set under the path (adversarial review of 2026-11-15: a member of a million entries spent 2.7 s per round
   * gathering and sorting its whole set to compare one small partner's root of lines).
   */
  holdsLine(id, line, path) {
    const slot = this.byId.get(id);
    return slot !== void 0 && keyStartsWith(slot.key, path) && slot.lines.includes(line);
  }
  /** Removes an entry id's slot; nothing when there is none. */
  remove(id) {
    const slot = this.byId.get(id);
    if (slot === void 0) {
      return;
    }
    this.byId.delete(id);
    this.hash = null;
    this.removeFrom(this.root, slot, 0);
  }
  /** Returns whether the slot was new under this node; `delta` is the change in its lines' bytes. */
  insert(node, slot, depth, delta) {
    node.invalidate();
    node.bytes += delta;
    if (node.slots !== null) {
      const existed2 = node.slots.has(slot.id);
      node.slots.set(slot.id, slot);
      if (!existed2) {
        node.count += 1;
        if (node.count > LEAF_MAX && depth < PATH_MAX) {
          this.split(node, depth);
        }
      }
      return existed2;
    }
    const c = nibbleAt(slot.key, depth);
    let child = node.children[c];
    if (child === void 0) {
      child = new TrieNode();
      node.children[c] = child;
    }
    const existed = this.insert(child, slot, depth + 1, delta);
    if (!existed) {
      node.count += 1;
    }
    return existed;
  }
  /** Splits a leaf past T on its next nibble, and any child that is still past T, so the shape stays canonical. */
  split(node, depth) {
    const children = new Array(16).fill(void 0);
    for (const slot of node.slots.values()) {
      const c = nibbleAt(slot.key, depth);
      let child = children[c];
      if (child === void 0) {
        child = new TrieNode();
        children[c] = child;
      }
      child.slots.set(slot.id, slot);
      child.count += 1;
      child.bytes += slot.bytes;
    }
    node.slots = null;
    node.children = children;
    node.invalidate();
    for (const child of children) {
      if (child !== void 0 && child.count > LEAF_MAX && depth + 1 < PATH_MAX) {
        this.split(child, depth + 1);
      }
    }
  }
  removeFrom(node, slot, depth) {
    if (node.slots !== null) {
      if (!node.slots.delete(slot.id)) {
        return false;
      }
      node.count -= 1;
      node.bytes -= slot.bytes;
      node.invalidate();
      return true;
    }
    const c = nibbleAt(slot.key, depth);
    const child = node.children[c];
    if (child === void 0 || !this.removeFrom(child, slot, depth + 1)) {
      return false;
    }
    if (child.count === 0) {
      node.children[c] = void 0;
    }
    node.count -= 1;
    node.bytes -= slot.bytes;
    node.invalidate();
    if (node.count <= LEAF_MAX) {
      const slots = /* @__PURE__ */ new Map();
      collect(node, slots);
      node.children = null;
      node.slots = slots;
    }
    return true;
  }
  /**
   * The node at a path (one nibble per byte, at most 64), as an audit reads it: empty, a leaf with its lines, or an
   * inner node with its 384-byte preimage.
   */
  node(path) {
    let node = this.root;
    let depth = 0;
    while (depth < path.length && node.slots === null) {
      const child = node.children[path[depth]];
      if (child === void 0) {
        return EMPTY_NODE;
      }
      node = child;
      depth += 1;
    }
    if (depth < path.length) {
      const under = [];
      for (const slot of node.slots.values()) {
        if (keyStartsWith(slot.key, path)) {
          under.push(slot);
        }
      }
      if (under.length === 0) {
        return EMPTY_NODE;
      }
      const preimage = joinLines(sortedLineBytes(under.flatMap((slot) => slot.lines)));
      return {
        count: under.length,
        inner: false,
        preimage,
        fingerprint: fingerprintOf(preimage),
        bytes: under.reduce((sum, slot) => sum + slot.bytes, 0)
      };
    }
    if (node.count === 0) {
      return EMPTY_NODE;
    }
    return {
      count: node.count,
      inner: node.slots === null,
      preimage: preimageOf(node),
      fingerprint: fingerprintOfNode(node),
      bytes: node.bytes
    };
  }
  /**
   * Every line under a path, sorted and joined as a leaf's preimage, whatever the node's kind there; null when the
   * lines pass `maxBytes`, so a partner never gathers and sorts lines it cannot send.
   */
  lines(path, maxBytes = Number.POSITIVE_INFINITY) {
    let node = this.root;
    let depth = 0;
    while (depth < path.length && node.slots === null) {
      const child = node.children[path[depth]];
      if (child === void 0) {
        return EMPTY;
      }
      node = child;
      depth += 1;
    }
    const lines = [];
    let size = 0;
    const visit = (at) => {
      if (at.slots !== null) {
        for (const slot of at.slots.values()) {
          if (depth < path.length && !keyStartsWith(slot.key, path)) {
            continue;
          }
          for (const line of slot.lines) {
            lines.push(line);
            size += line.length + 1;
            if (size > maxBytes + 1) {
              return false;
            }
          }
        }
        return true;
      }
      for (const child of at.children) {
        if (child !== void 0 && !visit(child)) {
          return false;
        }
      }
      return true;
    };
    if (!visit(node)) {
      return null;
    }
    const joined = joinLines(sortedLineBytes(lines));
    return joined.length > maxBytes ? null : joined;
  }
  /** The stream hash: the whole SHA-256 of the root's preimage; of zero bytes for an empty space. */
  streamHash() {
    if (this.hash === null) {
      this.hash = cryptoPort().sha256(this.root.count === 0 ? EMPTY : preimageOf(this.root));
    }
    return this.hash;
  }
};
function collect(node, into) {
  if (node.slots !== null) {
    for (const [id, slot] of node.slots) {
      into.set(id, slot);
    }
    return;
  }
  for (const child of node.children) {
    if (child !== void 0) {
      collect(child, into);
    }
  }
}
function preimageOf(node) {
  if (node.preimage !== null) {
    return node.preimage;
  }
  let preimage;
  if (node.slots !== null) {
    preimage = joinLines(sortedLineBytes([...node.slots.values()].flatMap((slot) => slot.lines)));
  } else {
    preimage = new Uint8Array(NODES_BYTES);
    const view = new DataView(preimage.buffer);
    node.children.forEach((child, c) => {
      if (child !== void 0 && child.count > 0) {
        preimage.set(fingerprintOfNode(child), c * 24);
        view.setBigUint64(c * 24 + 16, BigInt(child.count));
      }
    });
  }
  node.preimage = preimage;
  return preimage;
}
function fingerprintOfNode(node) {
  if (node.fingerprint === null) {
    node.fingerprint = fingerprintOf(preimageOf(node));
  }
  return node.fingerprint;
}
function childCount(nodes, c) {
  const count = new DataView(nodes.buffer, nodes.byteOffset, nodes.byteLength).getBigUint64(c * 24 + 16);
  return count > BigInt(Number.MAX_SAFE_INTEGER) ? -1 : Number(count);
}
function childFingerprint(nodes, c) {
  return nodes.subarray(c * 24, c * 24 + FINGERPRINT_BYTES);
}

// ../../agentspaces-typescript/build/src/audited.js
var ExpiryHeap = class {
  items = [];
  push(at, id) {
    const items = this.items;
    items.push([at, id]);
    let i = items.length - 1;
    while (i > 0) {
      const parent = i - 1 >> 1;
      if (items[parent][0] <= at) {
        break;
      }
      [items[i], items[parent]] = [items[parent], items[i]];
      i = parent;
    }
  }
  peek() {
    return this.items[0];
  }
  pop() {
    const items = this.items;
    const top = items[0];
    const last = items.pop();
    if (items.length > 0 && last !== void 0) {
      items[0] = last;
      let i = 0;
      for (; ; ) {
        const l = 2 * i + 1;
        const r = l + 1;
        let least = i;
        if (l < items.length && items[l][0] < items[least][0]) {
          least = l;
        }
        if (r < items.length && items[r][0] < items[least][0]) {
          least = r;
        }
        if (least === i) {
          break;
        }
        [items[i], items[least]] = [items[least], items[i]];
        i = least;
      }
    }
    return top;
  }
  get size() {
    return this.items.length;
  }
  clear() {
    this.items.length = 0;
  }
};
var AuditedSets = class {
  view;
  tries = /* @__PURE__ */ new Map();
  /** The space whose trie holds each id's slot. */
  placed = /* @__PURE__ */ new Map();
  dirty = /* @__PURE__ */ new Set();
  /** Each present, unlapsed entry in a trie, by id, to the expiry it was filed under. */
  liveUntil = /* @__PURE__ */ new Map();
  lapses = new ExpiryHeap();
  constructor(view) {
    this.view = view;
  }
  /** A state, a claim or an acknowledged line of the id changed; read again before the next audit. */
  touched(id) {
    if (this.tries.size > 0) {
      this.dirty.add(id);
    }
  }
  /** Whether a space has a trie yet. */
  has(spaceId) {
    return this.tries.has(spaceId);
  }
  /** The current trie of a space, built on its first read. */
  trieFor(spaceId) {
    let trie = this.tries.get(spaceId);
    if (trie === void 0) {
      trie = new HashTrie();
      this.tries.set(spaceId, trie);
      for (const id of this.view.idsOf(spaceId)) {
        this.dirty.add(id);
      }
    }
    this.sync();
    return trie;
  }
  /** Applies every change named since the last read, and every lapse whose time has come. */
  sync() {
    const now = this.view.now();
    for (let top = this.lapses.peek(); top !== void 0 && top[0] <= now; top = this.lapses.peek()) {
      this.lapses.pop();
      if (this.liveUntil.get(top[1]) === top[0]) {
        this.dirty.add(top[1]);
      }
    }
    if (this.dirty.size === 0) {
      return;
    }
    const ids = [...this.dirty];
    this.dirty.clear();
    for (const id of ids) {
      this.update(id, now);
    }
    if (this.lapses.size > 4 * Math.max(16, this.liveUntil.size)) {
      this.lapses.clear();
      for (const [id, at] of this.liveUntil) {
        this.lapses.push(at, id);
      }
    }
  }
  update(id, now) {
    const holding2 = this.view.holding(id, now);
    const before = this.placed.get(id);
    if (before !== void 0 && before !== holding2.spaceId) {
      this.tries.get(before)?.remove(id);
      this.placed.delete(id);
    }
    this.liveUntil.delete(id);
    const trie = holding2.spaceId === null ? void 0 : this.tries.get(holding2.spaceId);
    if (trie === void 0) {
      return;
    }
    if (holding2.liveUntil !== null) {
      this.liveUntil.set(id, holding2.liveUntil);
      this.lapses.push(holding2.liveUntil, id);
    }
    const lines = slotLines(id, holding2);
    trie.put(id, lines);
    if (trie.get(id) !== void 0) {
      this.placed.set(id, holding2.spaceId);
    } else {
      this.placed.delete(id);
    }
  }
};
var TrackedMap = class extends Map {
  onChange = null;
  /** Installs the listener; set after construction, since Map's constructor may call set before fields exist. */
  track(onChange) {
    this.onChange = onChange;
    return this;
  }
  set(key, value) {
    const before = this.onChange === null ? void 0 : super.get(key);
    super.set(key, value);
    this.onChange?.(key, before, value);
    return this;
  }
  delete(key) {
    if (!super.has(key)) {
      return false;
    }
    const before = super.get(key);
    super.delete(key);
    this.onChange?.(key, before, void 0);
    return true;
  }
  clear() {
    const held = [...super.entries()];
    super.clear();
    for (const [key, before] of held) {
      this.onChange?.(key, before, void 0);
    }
  }
};

// ../../agentspaces-typescript/build/src/audit.js
var SESSIONS_DEFAULT = 4;
var SESSIONS_FLOOR = 1;
var SESSIONS_CEILING = 4;
var EXCHANGES_MAX = 64;
var IDLE_MILLIS = 3e4;
var BUDGET_DEFAULT = 1 << 20;
var BUDGET_FLOOR = 4 << 10;
var BUDGET_CEILING = 4 << 20;
var FETCH_WINDOW = 4;
var FETCH_WAIT_FLOOR_MILLIS = 5e3;
var RETRY_BASE_MILLIS = 1e3;
var RETRY_CEILING_MILLIS = 3e4;
var PARKED_MILLIS = 6e5;
var WANTED_MAX = 1 << 17;
var FETCH_IDS_FLOOR = 64;
var LATE_COPY_MILLIS = 2 * IDLE_MILLIS;
var PARTNERS_MAX = 64;
var ROOTS_OWED_MAX = 2;
var LOGGED_MAX = 1024;
var Batch = class {
  partner;
  stream;
  ids;
  sentAt;
  late = false;
  idSet = null;
  constructor(partner, stream, ids, sentAt) {
    this.partner = partner;
    this.stream = stream;
    this.ids = ids;
    this.sentAt = sentAt;
  }
  names(id) {
    if (this.idSet === null) {
      this.idSet = new Set(this.ids);
    }
    return this.idSet.has(id);
  }
};
var Descent = class {
  expected = /* @__PURE__ */ new Map();
  pending = [];
  inFlight = /* @__PURE__ */ new Map();
  lastMillis = 0;
  /** Answer bodies accepted, the root's included; the partner closes its session at the same bound. */
  exchanges = 0;
};
var Wanted = class {
  /** The member it is ready for or in flight at; null while it waits to be asked again. */
  at = null;
  /** The body it is in flight in; null while it is ready or waits. */
  in = null;
  /** The members that left it out since an audit last named it. */
  asked = /* @__PURE__ */ new Set();
  attempts = 0;
  dueAt = 0;
  /** When every member in view left it out; zero while it is not parked. */
  parkedAt = 0;
};
var pathKey = (path) => Array.from(path, (n) => n.toString(16)).join("");
var textOf = (bytes) => new TextDecoder().decode(bytes);
function countOf(node) {
  const count = node.count;
  if (typeof count === "bigint") {
    return count > BigInt(Number.MAX_SAFE_INTEGER) ? Number.POSITIVE_INFINITY : Number(count);
  }
  return count ?? 0;
}
function encodedSize(node) {
  return dumps(conform(node, TREE_NODE)).length;
}
function answerFor(trie, path, askerCount, cap) {
  const mine = trie.node(path);
  if (mine.count === 0) {
    return { path, lines: "" };
  }
  if (!mine.inner) {
    return { path, lines: textOf(mine.preimage) };
  }
  if (askerCount <= LEAF_MAX && mine.count * 4 <= cap && mine.bytes - 1 <= cap - 32) {
    const lines = trie.lines(path, cap - 32);
    return lines === null ? { path, nodes: mine.preimage } : { path, lines: textOf(lines) };
  }
  return { path, nodes: mine.preimage };
}
function childrenThatDiffer(trie, path, nodes) {
  const out = [];
  for (let c = 0; c < 16; c++) {
    const count = childCount(nodes, c);
    if (count === 0) {
      continue;
    }
    const child = new Uint8Array(path.length + 1);
    child.set(path);
    child[path.length] = c;
    const theirs = childFingerprint(nodes, c).slice();
    const own = trie.node(child);
    if (own.count === count && own.fingerprint !== null && equals(own.fingerprint, theirs)) {
      continue;
    }
    out.push({
      path: child,
      expected: { fingerprint: theirs, count: count < 0 ? Number.POSITIVE_INFINITY : count },
      ownCount: own.count
    });
  }
  return out;
}
function missingIds(trie, path, lines) {
  if (lines.length === 0) {
    return [];
  }
  const ids = /* @__PURE__ */ new Set();
  for (const line of lines.split("\n")) {
    const id = entryIdOf(line);
    if (id !== null && !ids.has(id) && !trie.holdsLine(id, line, path)) {
      ids.add(id);
    }
  }
  return [...ids];
}
function countsSumTo(nodes, expected) {
  let sum = 0;
  for (let c = 0; c < 16; c++) {
    const count = childCount(nodes, c);
    if (count < 0) {
      return false;
    }
    sum += count;
  }
  return sum === expected;
}
var Lru = class extends Map {
  max;
  constructor(max) {
    super();
    this.max = max;
  }
  touch(key, make) {
    let value = super.get(key);
    if (value !== void 0) {
      super.delete(key);
    } else {
      value = make();
    }
    super.set(key, value);
    while (this.size > this.max) {
      this.delete(this.keys().next().value);
    }
    return value;
  }
  set(key, value) {
    super.delete(key);
    super.set(key, value);
    while (this.size > this.max) {
      this.delete(this.keys().next().value);
    }
    return this;
  }
};
var TrieAudit = class {
  host;
  sessionsMaxValue = SESSIONS_DEFAULT;
  budgetValue = BUDGET_DEFAULT;
  fetchWindowValue = FETCH_WINDOW;
  refusalCounts = /* @__PURE__ */ new Map();
  logged = /* @__PURE__ */ new Set();
  counters = {
    roundsAudited: 0,
    sessionsOpened: 0,
    rootsAnswered: 0,
    requestsAnswered: 0,
    nodesAnswered: 0,
    answerBytesSent: 0,
    requestsSent: 0,
    answersReceived: 0,
    answerBytesReceived: 0,
    idsFetched: 0,
    fetchesAnswered: 0,
    fetchContinued: 0,
    fetchRequeued: 0,
    fetchTimedOut: 0,
    fetchParked: 0,
    fetchQueueFull: 0,
    fingerprintsChecked: 0
  };
  sessions = new Lru(PARTNERS_MAX);
  cooling = new Lru(PARTNERS_MAX);
  rotation = new Lru(PARTNERS_MAX);
  descents = new Lru(PARTNERS_MAX);
  opened = new Lru(PARTNERS_MAX);
  // The fetch queue. Not bounded by eviction, since an id whose partner were evicted would never be asked again: it
  // holds only members this member fetched from, and a member that leaves the view gives its ids back.
  wanted = /* @__PURE__ */ new Map();
  ready = /* @__PURE__ */ new Map();
  inFlight = /* @__PURE__ */ new Map();
  late = /* @__PURE__ */ new Map();
  answerMillis = new Lru(PARTNERS_MAX);
  answerYield = new Lru(PARTNERS_MAX);
  constructor(host) {
    this.host = host;
  }
  // ---- configuration (RE-F-03: each pace has a floor, a ceiling and a setter)
  get sessionsMax() {
    return this.sessionsMaxValue;
  }
  set sessionsMax(max) {
    if (!Number.isInteger(max) || max < SESSIONS_FLOOR || max > SESSIONS_CEILING) {
      throw new RangeError(`audit sessions must be from ${SESSIONS_FLOOR} to ${SESSIONS_CEILING}, not ${max}`);
    }
    this.sessionsMaxValue = max;
  }
  get budget() {
    return this.budgetValue;
  }
  set budget(bytes) {
    if (!Number.isInteger(bytes) || bytes < BUDGET_FLOOR || bytes > BUDGET_CEILING) {
      throw new RangeError(`the audit budget must be from ${BUDGET_FLOOR} to ${BUDGET_CEILING} bytes, not ${bytes}`);
    }
    this.budgetValue = bytes;
  }
  get fetchWindow() {
    return this.fetchWindowValue;
  }
  set fetchWindow(bodies) {
    if (!Number.isInteger(bodies) || bodies < 1 || bodies > 16) {
      throw new RangeError(`the fetch window must be from 1 to 16 bodies, not ${bodies}`);
    }
    this.fetchWindowValue = bodies;
  }
  // ---- counting
  /** Counts a refusal under its one key, and logs it once per member and reason. */
  refuse(from, stream, reason) {
    this.refusalCounts.set(reason, (this.refusalCounts.get(reason) ?? 0) + 1);
    const key = `${from ?? "?"}|${reason}`;
    if (!this.logged.has(key)) {
      this.logged.add(key);
      if (this.logged.size > LOGGED_MAX) {
        this.logged.delete(this.logged.values().next().value);
      }
      this.host.log?.(`anti-entropy ${reason} from ${from ?? "?"}${stream === null ? "" : ` on ${stream}`}; counted, logged once per member`);
    }
  }
  refusals() {
    return Object.fromEntries([...this.refusalCounts].sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0));
  }
  signals() {
    let open = 0;
    for (const byStream of this.sessions.values()) {
      open += byStream.size;
    }
    let queued = 0;
    for (const byId of this.wanted.values()) {
      queued += byId.size;
    }
    return { ...this.counters, openSessions: open, refusals: this.refusals(), fetchQueued: queued };
  }
  // ---- the asker opens a round
  /** Notes that this member opened a round with a partner, so a root answer from it is expected. */
  opening(partner) {
    const now = this.host.now();
    this.expire(now);
    const opened = this.opened.touch(partner, () => ({ at: now, openings: 0, roots: /* @__PURE__ */ new Map() }));
    opened.at = now;
    opened.openings += 1;
  }
  /**
   * Whether a root answer for a stream from a partner answers an opening this member sent, and takes it if so. A root
   * starts the stream's descent afresh with its exchange count at zero, so before this a partner that sent a root in
   * every body kept the asker descending past the 64-exchange bound for as long as the opening lived (adversarial
   * review of 2026-11-15); now an opening admits one root per stream, and a further one is unsolicited.
   */
  takeRoot(from, stream) {
    const opened = this.opened.get(from);
    if (opened === void 0) {
      return false;
    }
    const taken = Math.max(opened.roots.get(stream) ?? 0, opened.openings - ROOTS_OWED_MAX);
    if (taken >= opened.openings) {
      return false;
    }
    opened.roots.set(stream, taken + 1);
    return true;
  }
  /** Whether this member opened a round with a partner that has not idled out. */
  openedWith(partner) {
    this.expire(this.host.now());
    return this.opened.has(partner);
  }
  // ---- the partner answers an opening
  /**
   * The partner's answer to an opening's stream hashes, for the space streams this member audits with the asker: a
   * root per stream whose hash differs, unless the stream waits for a later round. Streams whose hashes are equal
   * close their session. The streams are visited from a starting point that moves each round, so when the asker's
   * sessions are at their bound no stream waits for ever.
   */
  roots(from, differs, equal) {
    const now = this.host.now();
    const tree = {};
    const waited = [];
    this.expire(now);
    const open = this.sessions.touch(from, () => /* @__PURE__ */ new Map());
    for (const stream of equal) {
      open.delete(stream);
    }
    const turn = (this.rotation.get(from) ?? 0) + 1;
    this.rotation.set(from, turn);
    const start = differs.length === 0 ? 0 : turn % differs.length;
    for (let i = 0; i < differs.length; i++) {
      const stream = differs[(start + i) % differs.length];
      const trie = this.host.trieFor(stream);
      if (trie === null || trie === void 0) {
        continue;
      }
      const root = trie.node(new Uint8Array(0));
      if (!root.inner) {
        open.delete(stream);
        tree[stream] = [{ path: new Uint8Array(0), lines: textOf(root.preimage) }];
        continue;
      }
      let session = open.get(stream);
      if (session === void 0) {
        if (this.cooling.get(from)?.delete(stream)) {
          waited.push([stream, "session-cooling"]);
          continue;
        }
        if (open.size >= this.sessionsMaxValue) {
          waited.push([stream, "session-busy"]);
          continue;
        }
        session = { lastMillis: now, exchanges: 0 };
        open.set(stream, session);
        this.counters.sessionsOpened += 1;
      }
      session.lastMillis = now;
      session.exchanges += 1;
      if (session.exchanges >= EXCHANGES_MAX) {
        this.capped(from, stream, open);
      }
      tree[stream] = [{ path: new Uint8Array(0), nodes: root.preimage }];
    }
    if (open.size === 0) {
      this.sessions.delete(from);
    }
    for (const [stream, reason] of waited) {
      this.refuse(from, stream, reason);
    }
    const streams = Object.keys(tree);
    if (streams.length > 0) {
      this.counters.roundsAudited += 1;
      this.counters.rootsAnswered += streams.length;
      for (const nodes of Object.values(tree)) {
        this.counters.answerBytesSent += preimageBytes(nodes);
      }
    }
    return tree;
  }
  capped(from, stream, open) {
    open.delete(stream);
    this.cooling.touch(from, () => /* @__PURE__ */ new Set()).add(stream);
    this.refusalCounts.set("session-capped", (this.refusalCounts.get("session-capped") ?? 0) + 1);
  }
  /** Forgets every session idle for IDLE_MILLIS and every descent and opening as long untouched. */
  expire(now) {
    for (const [from, byStream] of [...this.sessions]) {
      for (const [stream, session] of [...byStream]) {
        if (now - session.lastMillis >= IDLE_MILLIS) {
          byStream.delete(stream);
        }
      }
      if (byStream.size === 0) {
        this.sessions.delete(from);
      }
    }
    for (const [from, byStream] of [...this.descents]) {
      for (const [stream, descent] of [...byStream]) {
        if (now - descent.lastMillis >= IDLE_MILLIS) {
          byStream.delete(stream);
        }
      }
      if (byStream.size === 0) {
        this.descents.delete(from);
      }
    }
    for (const [from, opened] of [...this.opened]) {
      if (now - opened.at >= IDLE_MILLIS) {
        this.opened.delete(from);
      }
    }
  }
  // ---- a body's tree
  /**
   * Handles the `tree` of a body: request nodes as the partner, answer nodes as the asker, each stream on its own,
   * the replies sent once the whole body is read.
   *
   * @param textRound whether this member's round with the sender went out in the hashed text form, since it had not
   *                  yet read the sender's card as one on `wire.ae=2`
   * @returns the streams of a round this member opened whose root came back although it keeps no trie for them, or
   *          although it opened the round in the text form; the caller answers those by the text form, as a `want`
   */
  onTree(from, tree, budget, textRound) {
    const answers = {};
    const requests = {};
    const fetch2 = [];
    const fallback = [];
    for (const stream of Object.keys(tree).sort()) {
      const nodes = tree[stream];
      const trie = this.host.trieFor(stream);
      if (trie === void 0) {
        continue;
      }
      if (this.host.serves !== void 0 && !this.host.serves(stream, from)) {
        const root = nodes.some((n) => n.count === void 0 && n.path.length === 0);
        if (root && this.openedWith(from) && (this.host.collects?.(stream, from) ?? false)) {
          fallback.push(stream);
          continue;
        }
        this.host.withheld?.(from, stream);
        continue;
      }
      if (trie === null) {
        if (nodes.some((n) => n.count === void 0 && n.path.length === 0) && this.openedWith(from)) {
          fallback.push(stream);
        }
        continue;
      }
      const auditOpen = textRound && this.openedWith(from);
      const asked = [];
      const answered = [];
      for (const node of nodes) {
        if (textRound && !auditOpen && node.count === void 0 && node.path.length === 0) {
          if (!fallback.includes(stream)) {
            fallback.push(stream);
          }
          continue;
        }
        (node.count !== void 0 ? asked : answered).push(node);
      }
      if (asked.length > 0) {
        const reply = this.answerRequests(from, stream, trie, asked, budget);
        if (reply !== null) {
          answers[stream] = reply;
        }
      }
      if (answered.length > 0) {
        this.descend(from, stream, trie, answered, requests, fetch2);
      }
    }
    if (Object.keys(answers).length > 0) {
      this.host.sendDigest(from, { tree: answers });
    }
    if (Object.keys(requests).length > 0) {
      this.counters.requestsSent += 1;
      this.host.sendDigest(from, { tree: requests, budget: this.budgetValue });
    }
    for (const [stream, ids] of fetch2) {
      this.want(from, stream, ids);
    }
    for (const stream of fallback) {
      this.refuse(from, stream, "text-fallback");
    }
    return fallback;
  }
  /**
   * The partner's answer to request nodes within the session open for the asker and the stream, each node in the
   * order asked, up to the budget; null when no session is open, which drops and counts the requests.
   */
  answerRequests(from, stream, trie, asked, askedBudget) {
    const now = this.host.now();
    this.expire(now);
    const open = this.sessions.get(from);
    const session = open?.get(stream);
    if (session === void 0) {
      this.refuse(from, stream, "request-without-session");
      return null;
    }
    session.lastMillis = now;
    session.exchanges += 1;
    if (session.exchanges >= EXCHANGES_MAX) {
      this.capped(from, stream, open);
      if (open.size === 0) {
        this.sessions.delete(from);
      }
    }
    const cap = askedBudget === null ? BUDGET_CEILING : Math.min(askedBudget, BUDGET_CEILING);
    let used = 64 + stream.length;
    const reply = [];
    const seen = /* @__PURE__ */ new Set();
    let repeated = false;
    for (const request of asked) {
      const key = pathKey(request.path);
      if (seen.has(key)) {
        repeated = true;
        continue;
      }
      seen.add(key);
      const answer = answerFor(trie, request.path, countOf(request), cap);
      const size = encodedSize(answer);
      if (reply.length > 0 && used + size > cap) {
        break;
      }
      used += size;
      reply.push(answer);
    }
    if (repeated) {
      this.refuse(from, stream, "repeated-request");
    }
    this.counters.requestsAnswered += 1;
    this.counters.nodesAnswered += reply.length;
    this.counters.answerBytesSent += preimageBytes(reply);
    return reply;
  }
  /**
   * The asker's side of one stream's answers: check each against what its parent gave, compare it with this member's
   * own node, queue the children that differ, and collect the ids an answer of lines names that this member lacks.
   */
  descend(from, stream, trie, answered, requests, fetch2) {
    const now = this.host.now();
    const refused = [];
    const accepted = [];
    this.expire(now);
    const byStream = this.descents.touch(from, () => /* @__PURE__ */ new Map());
    let descent = byStream.get(stream);
    let exchanged = false;
    for (const answer of answered) {
      const key = pathKey(answer.path);
      const bytes = answer.nodes ?? utf8(answer.lines ?? "");
      if (answer.path.length === 0) {
        if (!this.takeRoot(from, stream)) {
          refused.push("unsolicited-answer");
          continue;
        }
        descent = new Descent();
        byStream.set(stream, descent);
        exchanged = true;
      } else {
        const expected = descent?.expected.get(key);
        if (expected === void 0 || !descent.inFlight.has(key)) {
          refused.push("unsolicited-answer");
          continue;
        }
        exchanged = true;
        descent.expected.delete(key);
        descent.inFlight.delete(key);
        if (answer.nodes !== void 0 || expected.count <= LEAF_MAX) {
          this.counters.fingerprintsChecked += 1;
          if (!equals(fingerprintOf(bytes), expected.fingerprint)) {
            refused.push("fingerprint-mismatch");
            continue;
          }
        }
        if (answer.nodes !== void 0 && !countsSumTo(answer.nodes, expected.count)) {
          refused.push("shape-mismatch");
          continue;
        }
      }
      if (answer.nodes !== void 0 && answer.path.length >= PATH_MAX) {
        refused.push("shape-mismatch");
        continue;
      }
      descent.lastMillis = now;
      this.counters.answersReceived += 1;
      this.counters.answerBytesReceived += bytes.length;
      accepted.push(answer);
    }
    if (exchanged) {
      descent.exchanges += 1;
    }
    const differs = [];
    const ids = /* @__PURE__ */ new Set();
    for (const answer of accepted) {
      if (answer.nodes !== void 0) {
        differs.push(...childrenThatDiffer(trie, answer.path, answer.nodes));
      } else {
        for (const id of missingIds(trie, answer.path, answer.lines ?? "")) {
          ids.add(id);
        }
      }
    }
    const next2 = [];
    if (exchanged && descent !== void 0 && byStream.get(stream) === descent) {
      const room = Math.max(0, EXCHANGES_MAX - descent.exchanges) * TREE_NODES_MAX;
      let dropped = false;
      for (const child of differs) {
        if (descent.pending.length >= room) {
          dropped = true;
          break;
        }
        const key = pathKey(child.path);
        descent.expected.set(key, child.expected);
        descent.pending.push({ key, path: child.path, count: child.ownCount });
      }
      for (const left of descent.inFlight.values()) {
        if (descent.expected.has(left.key)) {
          descent.pending.unshift(left);
        }
      }
      descent.inFlight.clear();
      if (descent.exchanges >= EXCHANGES_MAX) {
        if (dropped || descent.pending.length > 0) {
          refused.push("descent-capped");
        }
        descent.pending = [];
      }
      while (descent.pending.length > 0 && next2.length < TREE_NODES_MAX) {
        const ask = descent.pending.shift();
        if (descent.inFlight.has(ask.key) || !descent.expected.has(ask.key)) {
          continue;
        }
        descent.inFlight.set(ask.key, ask);
        next2.push({ path: ask.path, count: ask.count });
      }
      if (descent.pending.length === 0 && descent.inFlight.size === 0) {
        byStream.delete(stream);
      }
    }
    if (byStream.size === 0) {
      this.descents.delete(from);
    }
    for (const reason of refused) {
      this.refuse(from, stream, reason);
    }
    if (next2.length > 0) {
      requests[stream] = next2;
    }
    if (ids.size > 0) {
      fetch2.push([stream, [...ids]]);
    }
  }
  // ---- the fetch, the asker's side (annex I.6, The fetch; RE-I-01 to RE-I-03)
  /**
   * Queues the ids an audit with a partner found and sends what the window allows. An id already ready for or in
   * flight at a member stays there; one that waits to be asked again goes to this partner, whose audit has just
   * named it, and forgets which members left it out, since the audit is new evidence.
   */
  want(partner, stream, ids) {
    const now = this.host.now();
    let byId = this.wanted.get(stream);
    if (byId === void 0) {
      byId = /* @__PURE__ */ new Map();
      this.wanted.set(stream, byId);
    }
    let queue = null;
    for (const id of ids) {
      let w = byId.get(id);
      if (w === void 0) {
        if (byId.size >= WANTED_MAX && !this.evictWaiting(byId)) {
          this.counters.fetchQueueFull += 1;
          continue;
        }
        w = new Wanted();
        byId.set(id, w);
      } else if (w.at !== null) {
        continue;
      }
      w.at = partner;
      w.parkedAt = 0;
      w.asked.clear();
      if (queue === null) {
        let queues = this.ready.get(partner);
        if (queues === void 0) {
          queues = /* @__PURE__ */ new Map();
          this.ready.set(partner, queues);
        }
        queue = queues.get(stream) ?? /* @__PURE__ */ new Set();
        queues.set(stream, queue);
      }
      queue.add(id);
    }
    this.send(this.pump(partner, now));
  }
  evictWaiting(byId) {
    for (const [id, w] of byId) {
      if (w.at === null) {
        byId.delete(id);
        this.counters.fetchQueueFull += 1;
        return true;
      }
    }
    return false;
  }
  /** The fetch bodies the window lets go to a partner now, each of at most 4,096 ids of one stream. */
  pump(partner, now) {
    const queues = this.ready.get(partner);
    if (queues === void 0) {
      return [];
    }
    let flying = this.inFlight.get(partner);
    if (flying === void 0) {
      flying = [];
      this.inFlight.set(partner, flying);
    }
    const out = [];
    const yieldOf = this.answerYield.get(partner);
    const perBody = yieldOf === void 0 ? IDS_MAX : Math.max(FETCH_IDS_FLOOR, Math.min(IDS_MAX, 2 * yieldOf));
    for (const [stream, queue] of [...queues]) {
      if (flying.length >= this.fetchWindowValue) {
        break;
      }
      const byId = this.wanted.get(stream);
      while (flying.length < this.fetchWindowValue && queue.size > 0) {
        const ids = [];
        for (const id of queue) {
          if (ids.length >= perBody) {
            break;
          }
          ids.push(id);
        }
        for (const id of ids) {
          queue.delete(id);
        }
        const batch = new Batch(partner, stream, ids, now);
        for (const id of ids) {
          const w = byId?.get(id);
          if (w !== void 0) {
            w.in = batch;
          }
        }
        flying.push(batch);
        out.push(batch);
      }
      if (queue.size === 0) {
        queues.delete(stream);
      }
    }
    if (queues.size === 0) {
      this.ready.delete(partner);
    }
    if (flying.length === 0) {
      this.inFlight.delete(partner);
    }
    return out;
  }
  send(batches) {
    for (const batch of batches) {
      this.counters.idsFetched += batch.ids.length;
      this.host.sendDigest(batch.partner, { ids: { [batch.stream]: [...batch.ids] }, budget: this.budgetValue });
    }
  }
  /**
   * Whether a PULL_RESP from a partner answers a fetch this member sent: the stream of a body in flight at the partner
   * that the answer names, or one whose wait passed and whose late copy is still taken. Null for an answer that names
   * no such stream.
   */
  fetchAnswer(from, streams) {
    if (streams.size === 0) {
      return null;
    }
    this.expireFetches(this.host.now());
    for (const byPartner of [this.inFlight, this.late]) {
      for (const batch of byPartner.get(from) ?? []) {
        if (streams.has(batch.stream)) {
          return batch.stream;
        }
      }
    }
    return null;
  }
  /**
   * Takes the body an answer settles: among the bodies in flight at the partner for the stream, the one whose ids the
   * answer carried most of, the eldest on a tie; failing those, a late one the same way. Matching by content keeps an
   * answer from being booked against another body when answers come back out of order or a frame is lost.
   */
  settle(from, stream, received) {
    const batch = takeBest(this.inFlight, from, stream, received);
    if (batch !== null) {
      this.answerMillis.set(from, this.host.now() - batch.sentAt);
      return batch;
    }
    return takeBest(this.late, from, stream, received);
  }
  /**
   * What a fetch's answer brought: the ids it carried are no longer wanted, and the ids of the body it left out are
   * asked again, at once of the same partner when it counted a remainder and made progress, else after a jittered
   * backoff of the next member in view.
   */
  fetched(from, batch, received, left) {
    const now = this.host.now();
    const byId = this.wanted.get(batch.stream);
    let out = [];
    if (byId !== void 0) {
      let progress = 0;
      for (const id of received) {
        const w = byId.get(id);
        if (w === void 0) {
          continue;
        }
        const ours = batch.names(id);
        if (ours) {
          progress += 1;
        }
        if (w.at === null || w.in === batch && ours) {
          byId.delete(id);
        }
      }
      const missing = batch.ids.filter((id) => byId.get(id)?.in === batch);
      if (!batch.late && left > 0 && progress > 0) {
        this.answerYield.set(from, progress);
      }
      if (missing.length > 0) {
        if (left > 0 && progress > 0) {
          let queues = this.ready.get(from);
          if (queues === void 0) {
            queues = /* @__PURE__ */ new Map();
            this.ready.set(from, queues);
          }
          const front = new Set(missing);
          for (const id of queues.get(batch.stream) ?? []) {
            front.add(id);
          }
          const reordered = /* @__PURE__ */ new Map([[batch.stream, front]]);
          for (const [stream, queue] of queues) {
            if (stream !== batch.stream) {
              reordered.set(stream, queue);
            }
          }
          queues.clear();
          for (const [stream, queue] of reordered) {
            queues.set(stream, queue);
          }
          for (const id of missing) {
            const w = byId.get(id);
            w.in = null;
            w.at = from;
          }
          this.counters.fetchContinued += missing.length;
        } else {
          for (const id of missing) {
            this.requeue(byId.get(id), from, now);
          }
        }
      }
      if (byId.size === 0) {
        this.wanted.delete(batch.stream);
      }
    }
    if (!batch.late) {
      out = this.pump(from, now);
    }
    this.send(out);
  }
  requeue(w, leftOutBy, now) {
    w.in = null;
    w.at = null;
    w.asked.add(leftOutBy);
    w.attempts += 1;
    const base = Math.min(RETRY_CEILING_MILLIS, RETRY_BASE_MILLIS * 2 ** Math.min(w.attempts - 1, 5));
    w.dueAt = now + base / 2 + this.host.random() * base;
    this.counters.fetchRequeued += 1;
  }
  waitFor(partner) {
    const last = this.answerMillis.get(partner);
    const wait = last === void 0 ? FETCH_WAIT_FLOOR_MILLIS : 4 * last;
    return Math.max(FETCH_WAIT_FLOOR_MILLIS, Math.min(LATE_COPY_MILLIS, wait));
  }
  /** Moves every body whose wait passed to late, asking its ids again of another member; forgets old late bodies. */
  expireFetches(now) {
    for (const [partner, batches] of [...this.inFlight]) {
      const wait = this.waitFor(partner);
      for (const batch of [...batches]) {
        if (now - batch.sentAt < wait) {
          continue;
        }
        batches.splice(batches.indexOf(batch), 1);
        batch.late = true;
        this.counters.fetchTimedOut += 1;
        const lateOnes = this.late.get(partner) ?? [];
        lateOnes.push(batch);
        this.late.set(partner, lateOnes);
        const byId = this.wanted.get(batch.stream);
        for (const id of batch.ids) {
          const w = byId?.get(id);
          if (w !== void 0 && w.in === batch) {
            this.requeue(w, partner, now);
          }
        }
      }
      if (batches.length === 0) {
        this.inFlight.delete(partner);
      }
    }
    for (const [partner, batches] of [...this.late]) {
      const kept = batches.filter((batch) => now - batch.sentAt <= LATE_COPY_MILLIS);
      if (kept.length === 0) {
        this.late.delete(partner);
      } else {
        this.late.set(partner, kept);
      }
    }
  }
  /**
   * The fetch queue's turn on a round (RE-I-03): bodies whose answer did not come are asked of another member, ids
   * whose backoff passed go to the next member in view that has not left them out and that audits with this member,
   * an id every such member left out is parked until an audit names it again, and a member that left the view gives
   * back what was ready for it.
   */
  retry(view) {
    const now = this.host.now();
    this.expireFetches(now);
    const members = view.filter((member) => this.host.audits(member));
    if (members.length > 0) {
      const turn = Math.floor(this.host.random() * members.length);
      members.push(...members.splice(0, turn));
    }
    const inView = new Set(members);
    for (const [partner, queues] of [...this.ready]) {
      if (inView.has(partner)) {
        continue;
      }
      for (const [stream, queue] of queues) {
        const byId = this.wanted.get(stream);
        for (const id of queue) {
          const w = byId?.get(id);
          if (w !== void 0 && w.in === null) {
            w.at = null;
            w.dueAt = now;
          }
        }
      }
      this.ready.delete(partner);
    }
    const touched = /* @__PURE__ */ new Set();
    for (const [stream, byId] of this.wanted) {
      for (const [id, w] of [...byId]) {
        if (w.at !== null) {
          continue;
        }
        if (w.parkedAt !== 0) {
          if (now - w.parkedAt >= PARKED_MILLIS) {
            byId.delete(id);
          }
          continue;
        }
        if (w.dueAt > now) {
          continue;
        }
        const next2 = members.find((member) => !w.asked.has(member) && (this.host.serves?.(stream, member) ?? true));
        if (next2 === void 0) {
          w.parkedAt = now;
          w.asked.clear();
          this.counters.fetchParked += 1;
          continue;
        }
        w.at = next2;
        let queues = this.ready.get(next2);
        if (queues === void 0) {
          queues = /* @__PURE__ */ new Map();
          this.ready.set(next2, queues);
        }
        const queue = queues.get(stream) ?? /* @__PURE__ */ new Set();
        queues.set(stream, queue);
        queue.add(id);
        touched.add(next2);
      }
    }
    for (const [stream, byId] of [...this.wanted]) {
      if (byId.size === 0) {
        this.wanted.delete(stream);
      }
    }
    for (const member of this.ready.keys()) {
      touched.add(member);
    }
    const out = [];
    for (const member of touched) {
      out.push(...this.pump(member, now));
    }
    this.send(out);
  }
  /** Counts a fetch body this member answered. */
  fetchAnswered() {
    this.counters.fetchesAnswered += 1;
  }
  /** Forgets every per-partner state of a member that left the view; its queued ids go to others. */
  memberLeft(member) {
    this.sessions.delete(member);
    this.descents.delete(member);
    this.opened.delete(member);
    this.cooling.delete(member);
  }
};
function takeBest(byPartner, from, stream, received) {
  const batches = byPartner.get(from);
  if (batches === void 0) {
    return null;
  }
  let best = null;
  let bestShared = -1;
  for (const batch of batches) {
    if (batch.stream !== stream) {
      continue;
    }
    let shared = 0;
    for (const id of received) {
      if (batch.names(id)) {
        shared += 1;
      }
    }
    if (shared > bestShared) {
      best = batch;
      bestShared = shared;
    }
  }
  if (best !== null) {
    batches.splice(batches.indexOf(best), 1);
    if (batches.length === 0) {
      byPartner.delete(from);
    }
  }
  return best;
}
function preimageBytes(nodes) {
  let bytes = 0;
  for (const node of nodes) {
    bytes += node.nodes !== void 0 ? node.nodes.length : node.lines?.length ?? 0;
  }
  return bytes;
}

// ../../agentspaces-typescript/build/src/horizon.js
var LAPSED_GRACE_MILLIS = 5 * 6e4;
var WITHDRAWN_DRIFT_FLOOR_MILLIS = MAX_HLC_SKEW_MILLIS;
function keepMillis(kind, maxLeaseMillis, rule) {
  const twice = 2 * Math.max(0, maxLeaseMillis);
  switch (kind) {
    case "present":
      return Math.min(twice, LAPSED_GRACE_MILLIS);
    case "completed":
      return twice;
    case "withdrawn_completed":
      return Math.max(twice, WITHDRAWN_DRIFT_FLOOR_MILLIS);
    case "withdrawn":
      return Math.max(rule === "per-entry" ? LAPSED_GRACE_MILLIS : twice, WITHDRAWN_DRIFT_FLOOR_MILLIS);
  }
}
function collectionHorizon(kind, expiry, maxLeaseMillis, rule) {
  return expiry + keepMillis(kind, maxLeaseMillis, rule);
}
function collectableAt(kind, expiry, nowMillis, maxLeaseMillis, rule) {
  if (kind === "present" && expiry > nowMillis) {
    return false;
  }
  return collectionHorizon(kind, expiry, maxLeaseMillis, rule) <= nowMillis;
}
var HORIZON_ENGAGE_ROUNDS = 3;
var HORIZON_ENGAGE_ROUNDS_FLOOR = 1;
var HORIZON_ENGAGE_ROUNDS_CEILING = 64;
var HorizonMode = class {
  mode = "LEGACY";
  engagements = 0;
  settlements = 0;
  disengagements = 0;
  rounds = HORIZON_ENGAGE_ROUNDS;
  streak = 0;
  countedAt = null;
  engagedAt = 0;
  get engageRounds() {
    return this.rounds;
  }
  set engageRounds(rounds) {
    if (!Number.isInteger(rounds) || rounds < HORIZON_ENGAGE_ROUNDS_FLOOR || rounds > HORIZON_ENGAGE_ROUNDS_CEILING) {
      throw new RangeError(`horizon engage rounds must be from ${HORIZON_ENGAGE_ROUNDS_FLOOR} to ${HORIZON_ENGAGE_ROUNDS_CEILING}, not ${rounds}`);
    }
    this.rounds = rounds;
  }
  /**
   * Judges the rule this replica may apply now and moves the mode.
   *
   * @param hinted whether this member advertises the hint and every member of its view does too
   * @param roundMillis one round: the group's gossip period
   * @param maxLeaseMillis the space's longest observed lease
   */
  judge(now, hinted, roundMillis, maxLeaseMillis) {
    if (!hinted) {
      if (this.mode === "SETTLING" || this.mode === "PER_ENTRY") {
        this.disengagements += 1;
      }
      this.mode = "LEGACY";
      this.streak = 0;
      this.countedAt = null;
      return "legacy";
    }
    if (this.mode === "LEGACY" || this.mode === "WAITING") {
      const round = Math.max(1, roundMillis);
      if (this.countedAt === null || now < this.countedAt) {
        this.countedAt = now;
      } else if (now - this.countedAt >= round) {
        this.streak += 1;
        this.countedAt = now;
      }
      if (this.streak >= this.rounds) {
        this.engagedAt = now;
        this.mode = "SETTLING";
        this.engagements += 1;
      } else {
        this.mode = "WAITING";
      }
    }
    if (this.mode === "SETTLING") {
      const settle = Math.max(0, maxLeaseMillis) + LAPSED_GRACE_MILLIS;
      if (now < this.engagedAt) {
        this.engagedAt = now;
      } else if (now - this.engagedAt >= settle) {
        this.mode = "PER_ENTRY";
        this.settlements += 1;
      }
    }
    return this.mode === "PER_ENTRY" ? "per-entry" : "legacy";
  }
  /**
   * When this mode next needs a judgement to move (due work, SPEC v0.1.36 §9.5): one round on while a fully hinted
   * view counts its streak, the end of the settle wait while settling, never once engaged or while unhinted.
   */
  nextJudgement(now, hinted, roundMillis, maxLeaseMillis) {
    if (!hinted || this.mode === "PER_ENTRY") {
      return null;
    }
    if (this.mode === "SETTLING") {
      return this.engagedAt + Math.max(0, maxLeaseMillis) + LAPSED_GRACE_MILLIS;
    }
    return (this.countedAt ?? now) + Math.max(1, roundMillis);
  }
};

// ../../agentspaces-typescript/build/src/peer.js
var wireSpaceId = (group, space) => spaceIdLocal(`${group}/${space}`);
function sleep(millis) {
  return new Promise((resolve) => setTimeout(resolve, millis));
}
var JOIN_SLICE_FIRST_MS = 1e3;
var JOIN_SLICE_MAX_MS = 5e3;
var BootstrapTimeoutError = class extends Error {
  fetches;
  dialed;
  connected;
  constructor(message, fetches, dialed, connected, cause) {
    super(message, { cause });
    this.fetches = fetches;
    this.dialed = dialed;
    this.connected = connected;
    this.name = "BootstrapTimeoutError";
  }
};
function unref(timer) {
  const t = timer;
  if (typeof t?.unref === "function") {
    t.unref();
  }
}
var RECORDLESS_HINT = "wire.recordless";
var MAX_PENDING_RECORDLESS = 1024;
var SpaceAdmissionError = class extends Error {
  space;
  agent;
  constructor(message, space, agent) {
    super(message);
    this.space = space;
    this.agent = agent;
    this.name = "SpaceAdmissionError";
  }
};
var HASHES_HINT = "wire.hashes";
var AE_HINT = "wire.ae";
var AE_LEVEL = "2";
var HORIZON_HINT = "wire.horizon";
var HORIZON_LEVEL = "1";
var PROBE_HASH_STREAMS = 32;
var PROBE_QUIET_ROUNDS = 4;
var PULL_CONTINUATIONS_MAX = 64;
var COLLECTED_ACK_HOLD_MILLIS = LAPSED_GRACE_MILLIS;
var EMPTY_DIGEST_HASH = fromHex("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
var APPCARD_HINT = "wire.appcard";
var APPCARD_LEVEL = 2;
function appCardLevelOf(text) {
  if (typeof text !== "string" || !/^(?:0|[1-9][0-9]*)$/.test(text)) {
    return 1;
  }
  return text.length > 9 ? 2147483647 : Math.max(1, Number(text));
}
var AD_CACHE_MAX_ENTRIES = 8192;
var AD_CACHE_MAX_BYTES = 33554432;
var SPILL_SWEEP_MILLIS = 5e3;
var SpillRefusedError = class extends Error {
  constructor(message, options) {
    super(message, options);
    this.name = "SpillRefusedError";
  }
};
var MAX_REFUSED_STAMPS = 4096;
var MAX_REFUSED_ACK = 8192;
var LAPSED_GRACE_MILLIS2 = 5 * 6e4;
var MAX_TRACKED_LEASE_MILLIS = 24 * 60 * 6e4;
var COLLECT_PERIOD_MILLIS = 1e3;
var COLLECT_TASK = "collect";
var RESUME_STEP_MILLIS = 3e4;
var LINK_QUIET_MILLIS = 45e3;
var LINK_ANSWER_MILLIS = 2e3;
var WAKE_PROBE_MILLIS = 3e3;
var RELAYED_ANSWER_BURST = 16;
var RELAYED_ANSWER_PER_SECOND = 4;
var RELAYED_ANSWER_ASKERS = 1024;
var WAKE_KEEP_MILLIS = 9e4;
var SEED_STAGGER_MILLIS = 250;
var SEED_DIALS_IN_FLIGHT_MAX = 16;
var SEED_LINK_TASK = "seed-link";
var SELF_AD_TASK = "self-ad";
var SELF_AD_REFRESH_MILLIS = 6e4;
var RELAY_HOLD_MILLIS = 1e4;
var MAX_RELAYS = 4096;
var DISPLACED_PER_ENTRY = 4;
var REOFFER_MAX = 6;
var REOFFER_BACKOFF_MILLIS = 1e3;
var SETTLE_LINES_CAP = 1024;
var DISPLACED_PULL_MAX = 6;
var DISPLACED_PULL_TASK = "displaced-pull";
function capLines(map2) {
  while (map2.size > SETTLE_LINES_CAP) {
    map2.delete(map2.keys().next().value);
  }
}
function holderPeer(claim) {
  const holder = String(claim["holder"] ?? "");
  const slash = holder.indexOf("/");
  return slash < 0 ? holder : holder.substring(0, slash);
}
function sameClaim(a, b) {
  return equals(dumps(a), dumps(b));
}
var watchdogs = /* @__PURE__ */ new WeakMap();
function watchdogFor(timers) {
  let dog = watchdogs.get(timers);
  if (dog === void 0) {
    dog = new Watchdog(timers);
    watchdogs.set(timers, dog);
  }
  return dog;
}
var TAKE_FOLLOW_UP_MAX_MILLIS = 300;
function takeFollowUpMillis(settleMillis) {
  return Math.min(Math.max(0, settleMillis), TAKE_FOLLOW_UP_MAX_MILLIS);
}
function takeJudgedWithinMillis(settleMillis) {
  return Math.max(0, settleMillis) + takeFollowUpMillis(settleMillis);
}
function isTreeRoot(ref) {
  try {
    return parse(ref).codec === DAG_CBOR;
  } catch {
    return false;
  }
}
var Peer = class {
  identity;
  group;
  now;
  founder;
  /**
   * Moves on every change to the states, the claims and the acknowledged lines, which are all a space's text digest
   * reads, so the digest is built once per change rather than once per probe (adversarial review of 2026-11-15).
   */
  replicaVersion = 0;
  // Every change to these maps names its entry to the audited sets (annex I.6), wherever it is made.
  states = new TrackedMap().track((id, before, after) => {
    this.replicaVersion += 1;
    this.audited.touched(id);
    if (after === void 0 || !this.joinedStates.has(after)) {
      this.signedStates.delete(id);
    }
  });
  claims = new TrackedMap().track((id) => {
    this.replicaVersion += 1;
    this.audited.touched(id);
  });
  /** Recordless states for entries whose record has not arrived yet, by entry id (PD-L-02). */
  pendingStates = /* @__PURE__ */ new Map();
  /** The founding advertisement this peer joined with, when it joined by GroupID. */
  founding = null;
  channel = null;
  /**
   * The channel authentication mode (PeerNode.ChannelAuth): `session` (the default, and the
   * dev-local profile's) advertises `wire.session=1` and, on a channel the transport cannot
   * attest, establishes a session with a member that advertises the same, after which frames
   * to it carry a tag in place of a signature (SPEC §5.6, v0.1.17); `signed` signs every frame.
   */
  channelAuth = "session";
  /** The members whose advertisement carries the session hint. */
  sessionPeers = /* @__PURE__ */ new Set();
  session = null;
  /**
   * The connections a listener handed this peer (a service host), each with its own session and
   * the members heard on it; the dialed channel above stays the route for everyone else.
   */
  inbound = /* @__PURE__ */ new Map();
  /** The endpoints this peer's advertisement names (a host's listeners); empty is the dial-only posture. */
  endpoints = [];
  /** How many hops a rumor this peer originates may travel (GossipBus defaultHops). */
  rumorHops = 6;
  /** Rumors forwarded to other links (a host relays what one connection brings to the others). */
  rumorsForwarded = 0;
  /** DIGESTs answered with a PULL_RESP, and PING_REQs relayed. */
  pullsAnswered = 0;
  pingsRelayed = 0;
  /** How many rumor keys stay remembered for duplicate suppression: a cache size, not a cap on anything. */
  rumorMemory = 65536;
  rumorsSeen = /* @__PURE__ */ new Set();
  /**
   * PING_REQ relays in flight: the relay nonce to who asked, their nonce, the target vouched for, and when the relay's
   * PING went out on the monotonic clock. Bounded by time ({@link RELAY_HOLD_MILLIS}) and size ({@link MAX_RELAYS}):
   * under the targeted relay (SPEC v0.1.36 §5.2) a member named in `relay.via` receives about one PING_REQ per prober
   * per quiet cycle for each dial-only peer it holds, and a target that never answers must not grow the table.
   */
  relays = /* @__PURE__ */ new Map();
  /** PING_REQs dropped because this peer holds no route to the target (no link, no dialed channel). */
  pingReqsUnroutable = 0;
  /** Relays forgotten unanswered past their hold, or evicted by the size bound. */
  relaysExpired = 0;
  /** Frames sent under a session key rather than a signature. */
  sessionFramesSent = 0;
  /** Session hellos ignored as older than the hello age window (never a strike). */
  framesStale = 0;
  /**
   * States and claims this replica refused because a stamp they carry (a record's `issued`, a
   * state's `leaseStamp` or `signedAt`, a claim's `stamp`) decodes with a logical counter above
   * wire.LOGICAL_LIMIT (HLC logical counter, 2026-11-08, Rust team report). Rumors, anti-entropy,
   * snapshots and committed claims all fold through the same check. This peer keeps no strikes, so
   * the count records each refusal: after the signatures verify, since an unverified carrier names
   * no signer, and once per distinct offer, keyed on signed content alone, since a re-offer is no
   * new refusal. The name is Java's ReplicatedSpace counter (HLC round four, 2026-11-08, D5).
   */
  stampsLogicalRefused = 0;
  /**
   * States and gossiped claims this replica refused as hostile because a stamp they carry lies more
   * than wire.FAR_FUTURE_HOSTILE_MILLIS past its wall + MAX_HLC_SKEW_MILLIS +
   * FAR_FUTURE_MARGIN_MILLIS, counted as stampsLogicalRefused is (HLC round four, 2026-11-08, D4).
   */
  stampsFarFutureRefused = 0;
  /**
   * Distinct states and gossiped claims this replica deferred because a stamp lies past that
   * margin by at most wire.FAR_FUTURE_HOSTILE_MILLIS: neither merged, acknowledged, nor taken for
   * misbehaviour, each merges when anti-entropy offers it after this replica's wall catches up (HLC
   * round four, 2026-11-08, D4). The names are Java's ReplicatedSpace counters.
   */
  stampsFarFutureDeferred = 0;
  /** The distinct deferred states and claims counted above, the eldest forgotten past the cap. */
  deferredStamps = /* @__PURE__ */ new Set();
  /**
   * Space deltas, by rumor or by anti-entropy, and snapshot entries this replica dropped because
   * they did not decode: bytes that are no delta, or a delta holding a stamp that is no canonical
   * CBOR text (HLC round four, 2026-11-08, D3). Such a carrier names no verified signer. The name
   * is Java's ReplicatedSpace counter.
   */
  deltasUndecodable = 0;
  /** The distinct refused states and claims counted above, the eldest forgotten past the cap. */
  refusedStamps = /* @__PURE__ */ new Set();
  /**
   * The digest lines (`e:<entry>=<state hash>`) of verified states this replica refused for their
   * stamps, by line with the state's SpaceId, the eldest forgotten past the cap. Each digest names
   * them as `a:<line>`, as Java's acknowledges them, so partners stop re-offering them (HLC round
   * four, 2026-11-08, D5).
   */
  refusedAck = new TrackedMap().track((line, before, after) => {
    this.replicaVersion += 1;
    this.ackChanged(line, before, after);
  });
  /** The dialers this peer dials with, by scheme; the registered defaults at construction. */
  dialers = /* @__PURE__ */ new Map();
  pendingFounding = null;
  /**
   * @param group the GroupID this peer belongs to (a literal-founding id, or
   *              the self-certifying id {@link joinByGroupId} will verify)
   */
  /**
   * @param now epoch milliseconds; a test pins it to verify time-bound material
   *            (agent certificates) against a fixed instant, as Java's TestClock does
   */
  /**
   * The group's revocations (SPEC §5.6, v0.1.13), verified founder-rooted
   * (when the founder is known, from `founder` or the verified founding
   * document) or, for an agent and its keys, by the agent's own peer.
   */
  revocations;
  constructor(identity, group, now = Date.now, founder = null) {
    this.identity = identity;
    this.group = group;
    this.now = now;
    this.founder = founder;
    this.revocations = new Registry(() => this.founderId(), () => this.group);
    for (const dialer of defaultDialers()) {
      this.dialers.set(dialer.scheme.toLowerCase(), dialer);
    }
  }
  /** The timers this peer schedules on (JS-P-10); a test installs a fake before using the peer. */
  timers = systemTimers;
  repeating = [];
  /** This peer's monotonic clock, for local periods (SPEC v0.1.36 §9.5): its timers' `now()`, else the runtime's. */
  monotonic() {
    return monotonicOf(this.timers)();
  }
  dueLoop = null;
  unwatchLoop = null;
  /**
   * This peer's due work (srad/agentspaces-event-loop.md §3.2, parity for this client): one sequential loop on this
   * peer's timers that runs each task when its deadline falls due or when a fold wakes it, in place of fixed-rate
   * tickers. Made on first use, on the timers installed then (a test installs {@link VirtualTime} first), watched by
   * the {@link watchdog}, and stopped by {@link close}. Hosts add their own tasks to it.
   */
  get loop() {
    if (this.dueLoop === null) {
      const loop = new DueLoop(this.timers, {
        wall: () => this.now(),
        name: `peer ${this.identity.peerId.slice(0, 12)}`,
        log: (line) => this.onLoopLog?.(line),
        onWallStep: (step) => this.onWallStep(step),
        onLateWake: (late) => this.onLateWake(late)
      });
      this.dueLoop = loop;
      this.unwatchLoop = (this.watchdog ?? watchdogFor(this.timers)).watch(loop);
    }
    return this.dueLoop;
  }
  /** Re-arms the loop {@link close} paused (a peer that dials again keeps its tasks), or makes it. */
  openLoop() {
    const loop = this.loop;
    if (loop.isPaused) {
      loop.resume();
      this.unwatchLoop = (this.watchdog ?? watchdogFor(this.timers)).watch(loop);
    }
  }
  /** The watchdog this peer's loop registers with; the per-timers shared one when null (one per process for real time). */
  watchdog = null;
  /** Where the loop reports a failed task or a re-arm; nowhere by default. */
  onLoopLog = null;
  /** Wall steps longer than {@link RESUME_STEP_MILLIS} forward this peer answered with a resume (SPEC §9.5). */
  resumes = 0;
  /**
   * A wall step the loop saw (an NTP step, or a suspend that the monotonic clock did not count). Every deadline the
   * loop holds is asked again by the loop itself. A forward step longer than the member TTL other members judge this
   * peer by is a resume (SPEC §9.5, EL-C-14): this peer re-introduces itself on every link at once and pulls the view,
   * so it rejoins without waiting for a probe cycle, and PINGs its seed under the dead-seed rule ({@link resume}).
   */
  onWallStep(stepMillis) {
    this.onWallStepListeners.forEach((listener) => listener(stepMillis));
    if (stepMillis > RESUME_STEP_MILLIS) {
      this.resume();
    }
  }
  /**
   * The watchdog's tick came back `lateMillis` past its period with no wall step: a runtime whose monotonic clock
   * counts a suspend (some browsers' `performance.now()`), or a process frozen that long. The members have judged this
   * peer silent just the same, so it is a resume too.
   */
  onLateWake(lateMillis) {
    this.onLateWakeListeners.forEach((listener) => listener(lateMillis));
    if (lateMillis >= RESUME_STEP_MILLIS) {
      this.lateWakeResumes += 1;
      this.resume();
    }
  }
  /** Resumes started by a late watchdog tick rather than a wall step. */
  lateWakeResumes = 0;
  /**
   * Re-introduces this peer after a suspend (SPEC §9.5, EL-C-14) and checks its seed (owner decision 3 of 2026-11-23).
   * With the link up, the seed is PINGed and the dead-seed rule applies: no frame within the ping timeout
   * ({@link LINK_ANSWER_MILLIS}) closes the link and fails over at once. With no link, the seeds are dialled at once.
   * Either way the redial table starts again from its first wait.
   */
  resume() {
    if (this.running) {
      this.resumes += 1;
      this.redialTable.reset();
      if (this.channel !== null) {
        if (this.seedAskedAt === null) {
          this.wakePings += 1;
          this.askSeed(this.monotonic());
          this.seedVerdictFor = null;
        }
        this.wakeAsked = this.seedAskedAt;
        this.loop.reschedule(SEED_LINK_TASK, this.seedAskedAt + LINK_ANSWER_MILLIS);
      } else if (this.reconnectTimer !== null) {
        this.resumeRedials += 1;
        this.timers.clearTimeout(this.reconnectTimer);
        this.reconnectTimer = null;
        this.reconnect();
      }
      if (this.channel !== null || this.inbound.size > 0) {
        this.introduce();
        this.pullView();
      }
      this.probeLapsedMembers();
    }
  }
  /** Members a wake PINGed before judging them, and those that answered (monotonic instant of the answer). */
  wakeSuspects = /* @__PURE__ */ new Set();
  wakeAnswered = /* @__PURE__ */ new Map();
  /** When the wake's probes are judged (monotonic), or null with none out. */
  wakeJudgeAt = null;
  /** Members a wake PINGed because their advertisement lapsed while this peer did not run, and those that answered. */
  wakeMemberProbes = 0;
  wakeProbesAnswered = 0;
  /** Drops {@link expireMembers} held back for a wake's probe, or for a member that answered one. */
  wakeDropsDeferred = 0;
  /**
   * Owner decision 3 of 2026-11-23: before judging members by elapsed time after a wake, re-probe them. Each member
   * heard on no link of this peer's whose advertisement lapsed is PINGed (through the seed when it is not on a link
   * of this peer's own), and {@link expireMembers} holds its drop for {@link WAKE_PROBE_MILLIS}: a member whose age
   * is past its TTL only because this peer was frozen or asleep gets a probe, not a drop.
   */
  probeLapsedMembers() {
    const now = this.now();
    const linked = new Set(this.linkedMembers());
    let probed = false;
    for (const [peer, ad] of this.members) {
      if (linked.has(peer) || peer === this.identity.peerId || !this.adLapsed(ad, now)) {
        continue;
      }
      this.wakeSuspects.add(peer);
      this.wakeMemberProbes += 1;
      probed = true;
      this.sendAddressed("PING", pingBody(Math.floor(Math.random() * Number.MAX_SAFE_INTEGER)), peer);
    }
    if (probed) {
      this.wakeJudgeAt = this.monotonic() + WAKE_PROBE_MILLIS;
    }
  }
  /** Whether an advertisement's lease has passed at `now` (wall); an unreadable or issue-less one never lapses here. */
  adLapsed(ad, now) {
    if (ad["issued"] === void 0) {
      return false;
    }
    try {
      return parseInstantMillis(ad["issued"]) + parseDurationMillis(ad["ttl"]) <= now;
    } catch {
      return false;
    }
  }
  /** A member a wake probed was heard: it is kept for {@link WAKE_KEEP_MILLIS} while its fresh advertisement comes. */
  heardSuspect(peer) {
    if (this.wakeSuspects.delete(peer)) {
      this.wakeProbesAnswered += 1;
      this.wakeAnswered.set(peer, this.monotonic());
    }
  }
  /**
   * Whether {@link expireMembers} holds a lapsed member's drop after a wake: its probe still waits, or it answered one
   * within {@link WAKE_KEEP_MILLIS}. Ends the wake's window once it has passed.
   */
  wakeHolds(peer, mono) {
    if (this.wakeJudgeAt !== null && mono >= this.wakeJudgeAt) {
      this.wakeSuspects.clear();
      this.wakeJudgeAt = null;
    }
    if (this.wakeSuspects.has(peer)) {
      return true;
    }
    const answered = this.wakeAnswered.get(peer);
    if (answered !== void 0 && mono - answered < WAKE_KEEP_MILLIS) {
      return true;
    }
    this.wakeAnswered.delete(peer);
    return false;
  }
  /** Reconnect pauses a resume cut short to dial at once. */
  resumeRedials = 0;
  /** PINGs to the seed a resume sent with the link up (the dead-seed rule then judges the link). */
  wakePings = 0;
  /** The ask a resume made; its verdict fails over at once, however young the link (see {@link failoverClosed}). */
  wakeAsked = null;
  /** The dialed channel the dead-seed verdict after a wake closed: its close fails over at once, no quick drop. */
  failoverClosed = null;
  /** The seed whose link last ended while this peer ran; every round dials it last (owner decision 2 of 2026-11-23). */
  lostSeedUrl = null;
  /** Seed dials started, and channels that opened after another seed had won and were closed. */
  seedDials = 0;
  lateSeedChannels = 0;
  /** The pause before the next round of reconnect dials, on this peer's timers. */
  reconnectTimer = null;
  onWallStepListeners = [];
  /** Hears every wall step this peer's loop sees (a host re-dials its seed on a resume). */
  onWallStepped(listener) {
    this.onWallStepListeners.push(listener);
    return () => {
      const i = this.onWallStepListeners.indexOf(listener);
      if (i >= 0) {
        this.onWallStepListeners.splice(i, 1);
      }
    };
  }
  onLateWakeListeners = [];
  /**
   * Hears every late wake this peer's loop sees: a watchdog tick that came back long past its period with no wall step,
   * a suspend the monotonic clock counted (the other half of a wake, beside {@link onWallStepped}).
   */
  onLateWoke(listener) {
    this.onLateWakeListeners.push(listener);
    return () => {
      const i = this.onLateWakeListeners.indexOf(listener);
      if (i >= 0) {
        this.onLateWakeListeners.splice(i, 1);
      }
    };
  }
  /** Runs `fn` every `periodMillis` on this peer's timers until {@link close}; never holds a Node process open. */
  every(periodMillis, fn) {
    const handle = this.timers.every(periodMillis, fn);
    this.repeating.push(handle);
    return handle;
  }
  /** Adds (or replaces) the dialer for its scheme. */
  registerDialer(dialer) {
    this.dialers.set(dialer.scheme.toLowerCase(), dialer);
    return this;
  }
  /** The schemes this peer can dial. */
  dialableSchemes() {
    return [...this.dialers.keys()];
  }
  /** The channel the peer's link is on, if any. */
  currentChannel() {
    return this.channel;
  }
  // ROBUSTNESS.md: late, replayed and unknown frames are the normal case; count, never fail.
  frames = new FrameFilter();
  ignoredKinds = /* @__PURE__ */ new Map();
  /** Frames accepted bare under the dialed channel's attestation (SPEC §5.6), after this peer's CHANNEL_HELLO. */
  attestedFrames = 0;
  /** The dialed channel a CHANNEL_HELLO went out on, so one announcement serves one connection. */
  helloSentOn = null;
  malformedFrames = 0;
  // A lost socket is reconnected to the seeds, dialled in list order 250 ms apart with the first to open winning and
  // the lost seed last, a wait from the redial table after every round in which none opened, and the peer
  // re-introduced and re-pulled, until a close() by the owner, which is final (swarm retries; owner decisions 1 and 2
  // of 2026-11-23).
  reconnects = 0;
  /**
   * The first wait of the redial table (5 s): the table's waits are 1, 2, 4 and 6 times it, then wrap. It is also the
   * quick-drop window: a link that ends sooner after its dial counts as a failed round.
   */
  reconnectIntervalMs = 5e3;
  /** This peer's position in the redial table (owner decision 1 of 2026-11-23); a test installs one with a fixed spread. */
  redialTable = new RedialTable();
  /**
   * Whether a lost link re-dials the seeds on its own. A host whose own durable timer owns every dial, as the
   * workers cell's alarm does, turns it off and dials again with `connectAny` (swarm retries, ROBUSTNESS.md §10.3 E5).
   */
  redial = true;
  /** The seeds this peer dials, in order; `seeds[seedIndex]` is the one in use or tried last. */
  seeds = [];
  seedIndex = 0;
  /**
   * Resolve a seed hostname to every address and dial each (DB-X-03); off, the runtime's
   * resolver picks one address per dial.
   */
  resolveSeeds = true;
  /**
   * The free-form resource hints this peer's self-advertisement carries (SPEC §5.2); a join
   * credential rides under `aspace:join`. Set before `connect`, or call `introduce()` again.
   */
  resourceHints = {};
  /**
   * SPEC v0.1.23 §5.4 (srad/large-networks-bulk-data.md): the seed's PeerID, learned from the
   * first frame it addresses to this peer on the dialed channel. A dial-only peer reaches the
   * seed directly and every other member through it (a `RELAY_FRAME` the seed forwards), and
   * declares the seed as its relay in the `relay.via` hint so members reach it the same way back.
   */
  seedPeer = null;
  /** The seed (its URL) {@link seedPeer} was learned on, and the seed the dialed channel is on now. */
  seedPeerOn = null;
  dialedSeed = null;
  /** Times a failover to another seed withdrew a `relay.via` that named the old one. */
  relayViaCleared = 0;
  /** Declares `peer`, the member on the other end of the dialed channel, as this peer's relay (SPEC §5.4). */
  adoptSeedPeer(peer) {
    this.seedPeer = peer;
    this.seedPeerOn = this.dialedSeed;
    this.resourceHints["relay.via"] = peer;
  }
  /** The longest path a relayed frame of this peer's names (LB-R-03). */
  maxPathHops = 4;
  /** Frames this peer sent through its seed. */
  relayedFrames = 0;
  /** The last unreachable signals relays sent back (`aspace:cap/relay-signal`). */
  relaySignals = [];
  /** Block-stored payloads (SPEC §7.1, `z` references): put here or fetched, by id. */
  blocks = /* @__PURE__ */ new Map();
  blockAsked = /* @__PURE__ */ new Map();
  /** The content swarm attached to this peer (`capabilities/content`): resolves `b` references and takes payloads above its bound. */
  content = null;
  /**
   * Where a stub card's parts document goes and comes from (SPEC §6.1a.5, v0.1.32): a content swarm installs its
   * `ContentSpillStore` when it attaches; null, and this peer never spills and fails to resolve a stub.
   */
  spillStore = null;
  /** The largest parts document {@link resolve} fetches (16 MiB by default). */
  spillMaxFetchBytes = CARD_SPILL_MAX_FETCH_BYTES;
  /** AppCards issued without a gated field because a member is below the AppCard level (SPEC §6.1a.2). */
  appCardsDowngraded = 0;
  /** Cards issued as stubs (SPEC §6.1a.5). */
  cardsSpilled = 0;
  /** Cards above the spill threshold issued inline: a closed gate, no spill store, a refused document, or nothing to move. */
  cardsOversizeInline = 0;
  /** Resolutions that failed a check of the parts document. */
  spillsRefused = 0;
  /** Resolutions refused because the stub's `size` passed {@link spillMaxFetchBytes}. */
  spillsOverLimit = 0;
  /** Where this peer's warnings go: the soft warning of a card near the spill threshold (FR-13), and a refused spill. */
  onWarning = (message) => console.warn(message);
  level = APPCARD_LEVEL;
  /** The cards this peer issues under the AppCard level, by id, so a change of the members' level reissues them. */
  issuedCards = /* @__PURE__ */ new Map();
  /** The size each card id last warned at, so a refresh at the same size stays quiet. */
  warnedSizes = /* @__PURE__ */ new Map();
  /** Each parts-document root this peer named, to the moment the last card that named it expires. */
  spillHolds = /* @__PURE__ */ new Map();
  spillSweep = null;
  /**
   * The AppCard level this peer advertises (`wire.appcard`), 1 or 2; 1 advertises no hint, so a test builds a mixed
   * fleet. Advertise a change with {@link introduce}.
   */
  get appCardLevel() {
    return this.level;
  }
  set appCardLevel(level) {
    if (level !== 1 && level !== APPCARD_LEVEL) {
      throw new RangeError(`this build reads AppCard levels 1 to ${APPCARD_LEVEL}: ${level}`);
    }
    this.level = level;
    this.appCardLevelChanged();
  }
  /** The persistent data structures attached to this peer (`pdt`): refs, values, and the tree exchange (PD-C-05). */
  pdt = null;
  running = false;
  pulledSpaces = /* @__PURE__ */ new Set();
  /**
   * The spaces this peer joined: pulled, written to, or opened as a Space. HLC round five,
   * 2026-11-08: this peer relays a rumor of any other space without decoding or folding it, as
   * Java's GossipBus relays a stream it holds no handler for.
   */
  joinedSpaces = /* @__PURE__ */ new Set();
  /** The longest lease observed per space id, capped at MAX_TRACKED_LEASE_MILLIS, for the collection horizon (SPEC §7.3, HLC round five, 2026-11-08). */
  longestLease = /* @__PURE__ */ new Map();
  /** Whether the tombstone collection runs as due work on this peer's loop (from the first state or claim stored). */
  collector = false;
  pulledAds = false;
  /**
   * The pulls that went out on no link (a host pulls its spaces before it dials its seed): asked again once a link is
   * up, so the first round after joining reaches the group (SPEC §5.3) rather than waiting for the next anti-entropy
   * round. A space here is in {@link pulledSpaces} too.
   */
  unsentPulls = /* @__PURE__ */ new Set();
  unsentAdsPull = false;
  founderId() {
    if (this.founder !== null) {
      return this.founder;
    }
    const ad = this.founding?.["advertisement"];
    return typeof ad?.["issuer"] === "string" ? ad["issuer"] : null;
  }
  // ------------------------------------------------------------------ the warrants (SPEC §7.5a, srad/authorization.md)
  /**
   * The warrants of this peer's group when it is warranted ({@link enableWarrants}); null in a legacy group, which
   * judges nothing by them, carries no `wire.authz=1`, and whose wire is untouched.
   */
  warrants = null;
  /** The digest lines of states and claims the warrants refused on evidence that may be late (AZ-J-07). */
  admissionAcks = /* @__PURE__ */ new Set();
  /** Times the refusals above were forgotten because the warrants moved, so anti-entropy offers them again. */
  admissionReconsidered = 0;
  /**
   * Claims on entries this replica does not hold yet (srad/authorization.md D50), as Java's pendingClaims: a take is
   * judged by the entry's real writer, which only its record names, so it waits here, acknowledged like other late
   * evidence, and is judged when the record arrives ({@link applyPendingClaims}). By entry, at most
   * DISPLACED_PER_ENTRY claims each and MAX_REFUSED_ACK entries, eldest first.
   */
  pendingClaims = /* @__PURE__ */ new Map();
  /** Claims that arrived before their entry and waited for its record (D50). */
  claimsHeldPending = 0;
  /** Waiting claims judged once their entry's record arrived (D50). */
  claimsJudgedLate = 0;
  /** How many entries have claims waiting for their record now (D50). */
  claimsPending() {
    return this.pendingClaims.size;
  }
  /** Whether {@link selfAd} is building, so a hint change it causes does not advertise from inside it. */
  buildingSelfAd = false;
  /** SpaceIds of the space names this peer resolved, so a judgement names its space without hashing each time. */
  spaceIdNames = /* @__PURE__ */ new Map();
  /**
   * Makes this peer judge its group by the warrants (SPEC §7.5a; srad/authorization.md AZ-G-07), as Java's
   * `GroupWarrants` does for a group configured `authz.mode: warrants`: it attaches the reserved space `warrants`,
   * reads the books and grants held there and the members' `aspace:roles` hints, proves the `delegation:` subjects
   * members' delegated credentials name under `aspace:join` (and `credentialHints`), carries its own grants (the
   * `grants` a launcher handed it) in its hint, refuses locally a write, take or completion the book refuses, and as a
   * replica judges every inbound record, claim, completion and renewal per entry, closed until the book arrives (D27).
   * Call it before connecting, so the first self-advertisement carries the hint. The founder, which roots every right,
   * is the verified founding's issuer (join by GroupID) unless `founder` names it.
   */
  enableWarrants(options = {}) {
    if (this.warrants !== null) {
      return this.warrants;
    }
    const founder = options.founder ?? this.founderId();
    if (founder === null) {
      throw new Error("a warranted group roots every right at its founder: join by GroupID (a signed founding) or name the founder");
    }
    const bound = new Warrants({
      identity: this.identity,
      group: this.group,
      now: () => this.now(),
      peerRevoked: (peer) => this.revocations.peerRevoked(peer),
      delegationRevoked: (hash) => this.revocations.credentials.has(`JOIN_CREDENTIAL:${toHex(hash)}`),
      writeWarrantsEntry: (type, value, leaseMillis) => this.writeEntry(SPACE, type, value, "warrants", leaseMillis)
    }, founder, options);
    this.warrants = bound;
    this.joinSpace(SPACE);
    const now = this.now();
    for (const dto of this.states.values()) {
      const record = dto["record"];
      if (record === void 0 || this.spaceNameOfId(record["spaceId"]) !== SPACE || !present(dto)) {
        continue;
      }
      const value = decodeWarrantsValue(record["type"], this.payloadOf(dto));
      if (value instanceof RoleBook) {
        bound.index.offerBook(value, now);
      } else if (value instanceof RoleGrant) {
        bound.index.offerGrant(value, now);
      }
    }
    for (const [issuer, ad] of this.members) {
      const hints = ad["resourceHints"];
      if (hints !== null && typeof hints === "object" && !Array.isArray(hints)) {
        bound.onHints(issuer, hints);
      }
    }
    bound.proveOwn(this.resourceHints);
    bound.index.onChange(() => this.reconsiderRefused());
    bound.index.onChange(() => this.servingMoved());
    for (const dto of this.states.values()) {
      const space = this.spaceNameOfId(dto["record"]?.["spaceId"]);
      if (space !== null) {
        this.bindPayload(dto["record"]["payloadRef"], `space:${space}`);
      }
    }
    bound.onHintChange(() => {
      if (!this.buildingSelfAd && this.connected()) {
        this.introduce();
      }
    });
    return bound;
  }
  /** The name of a space of this group from its SpaceId: `warrants`, a space this peer joined, or one the book names. */
  spaceNameOfId(spaceId) {
    if (typeof spaceId !== "string") {
      return null;
    }
    const known = this.spaceIdNames.get(spaceId);
    if (known !== void 0) {
      return known;
    }
    const candidates = [SPACE, ...this.joinedSpaces, ...this.warrants?.book()?.spaces.keys() ?? []];
    for (const name of candidates) {
      const id = wireSpaceId(this.group, name);
      if (!this.spaceIdNames.has(id)) {
        this.spaceIdNames.set(id, name);
      }
      if (id === spaceId) {
        return name;
      }
    }
    return null;
  }
  /** What this replica knows of one held entry for a judgement (SpaceAdmission.EntryFacts). */
  factsOf(dto) {
    const record = dto?.["record"];
    if (dto === void 0 || record === void 0) {
      return { kind: null, owner: null, tags: {}, value: () => null };
    }
    const tags = record["tags"];
    return {
      kind: typeof record["type"] === "string" ? record["type"] : null,
      owner: typeof record["issuer"] === "string" ? record["issuer"] : null,
      tags: tags !== null && typeof tags === "object" && !Array.isArray(tags) ? tags : {},
      value: () => decodeWarrantsValue(record["type"], this.payloadOf(dto))
    };
  }
  /**
   * SPEC §7.5 under the warrants, as Java's ReplicatedSpace.admitsState: the actor of the transition an inbound state
   * carries must be admitted. A new entry needs its issuer admitted to write; a completion of a held entry needs the
   * claim holder admitted to take that entry; a renewal (a newer lease stamp) needs the issuer admitted to write
   * again; a state already known and a withdrawal pass. A refusal that may be late evidence is acknowledged in the
   * digest until the warrants move; a forged book or grant is dropped unacknowledged (Java strikes its writer).
   */
  admitsWarranted(dto, record) {
    const bound = this.warrants;
    const entryId = String(record["entryId"]);
    let actor = String(record["issuer"]);
    let scope = "WRITE";
    let judged = dto;
    const local = this.states.get(entryId);
    if (local !== void 0) {
      if (dto["completed"] && !local["completed"]) {
        const claim = this.claims.get(entryId)?.["claim"];
        if (claim === void 0) {
          return false;
        }
        actor = String(claim["holder"]);
        scope = "TAKE";
        judged = local;
      } else if (dto["completed"] || compareHlc(dto["leaseStamp"], local["leaseStamp"]) <= 0) {
        return true;
      }
    }
    const now = this.now();
    const space = this.spaceNameOfId(record["spaceId"]);
    if (space === null) {
      bound.index.refusals.refused("?", scope === "TAKE" ? TAKE : WRITE, "unknown-space", `the space ${String(record["spaceId"])} is not one this replica joined`);
      return false;
    }
    const facts = this.factsOf(judged);
    if (bound.admitsEntry(actor, scope, space, facts, now)) {
      return true;
    }
    if (!bound.strikesOnRefusal(actor, space, facts, now)) {
      this.acknowledgeAdmission(`e:${entryId}=${stateHash(dto)}`, () => this.acknowledge(dto, record));
    }
    return false;
  }
  /** Acknowledges a refusal of the warrants in the digest (`acknowledge` names it) and keeps it for reconsideration. */
  acknowledgeAdmission(line, acknowledge) {
    acknowledge();
    if (!this.refusedAck.has(line)) {
      return;
    }
    if (this.admissionAcks.size >= 2 * MAX_REFUSED_ACK) {
      for (const held of [...this.admissionAcks]) {
        if (!this.refusedAck.has(held)) {
          this.admissionAcks.delete(held);
        }
      }
    }
    this.admissionAcks.add(line);
  }
  /**
   * ReplicatedSpace.reconsiderRefused (AZ-J-07): the warrants moved (a book or grant counts, a grant became live or
   * lapsed, a delegation was proved or expired), so every refusal they acknowledged is forgotten, anti-entropy offers
   * those states and claims again, and each is judged on the new evidence.
   */
  reconsiderRefused() {
    if (this.admissionAcks.size === 0) {
      return;
    }
    for (const line of this.admissionAcks) {
      this.refusedAck.delete(line);
    }
    this.admissionAcks.clear();
    this.admissionReconsidered += 1;
  }
  /** Keeps a claim on an entry this replica does not hold yet, to be judged when its record arrives (D50). */
  holdPendingClaim(entryId, signed, committed) {
    let waiting = this.pendingClaims.get(entryId);
    if (waiting === void 0) {
      if (this.pendingClaims.size >= MAX_REFUSED_ACK) {
        const eldest = this.pendingClaims.keys().next().value;
        if (eldest !== void 0) {
          this.pendingClaims.delete(eldest);
        }
      }
      waiting = [];
      this.pendingClaims.set(entryId, waiting);
    }
    const hash = claimHash(signed["claim"]);
    if (waiting.some((held) => claimHash(held.signed["claim"]) === hash)) {
      return;
    }
    if (waiting.length >= DISPLACED_PER_ENTRY) {
      waiting.shift();
    }
    waiting.push({ signed, committed });
    this.claimsHeldPending += 1;
  }
  /**
   * Judges the claims that waited for an entry's record, now that a state carrying the record verified (D50), as
   * Java's applyPendingClaims: each one's acknowledgement is dropped and the claim folded, admitted or refused by the
   * entry's real writer. Runs before the arriving state is authenticated, since a completion authenticates against
   * its holder's claim.
   */
  applyPendingClaims(entryId, arriving) {
    const waiting = this.pendingClaims.get(entryId);
    if (waiting === void 0) {
      return;
    }
    this.pendingClaims.delete(entryId);
    for (const { signed } of waiting) {
      const line = `c:${entryId}=${claimHash(signed["claim"])}`;
      this.admissionAcks.delete(line);
      this.refusedAck.delete(line);
      this.ackForgetAt.delete(line);
    }
    for (const { signed, committed } of waiting) {
      this.claimsJudgedLate += 1;
      this.foldClaim(entryId, signed, committed, arriving);
    }
  }
  /** Refuses a local act the warrants refuse, naming why (ReplicatedSpace.requireEntryAdmitted). */
  requireEntryAdmitted(actor, operation, scope, space, facts) {
    const bound = this.warrants;
    if (bound === null) {
      return;
    }
    const now = this.now();
    if (!bound.admitsEntry(actor, scope, space, facts, now)) {
      throw new SpaceAdmissionError(`agent ${actor} is not admitted to ${operation} on space '${space}': ` + bound.explainEntry(actor, scope, space, facts, now), space, actor);
    }
  }
  // ------------------------------------------------- read secrecy (SPEC §7.5a "Read secrecy", §5.3 "Gated streams")
  /*
   * srad/authorization.md D29 as Java's GossipBus, ReplicatedSpace and PeerNode build it: a holder serves a `closed`
   * space only to a peer that reads it. Every path where this peer serves a space's state to another member asks
   * {@link servingTo}; every local read judges the agent doing it. A legacy group (no warrants) asks nothing, and every
   * space that is not `closed` is served `FULL` to everyone, so neither changes a byte on the wire.
   */
  withheldCounts = /* @__PURE__ */ new Map();
  withheldStreams = /* @__PURE__ */ new Map();
  withheldLogged = /* @__PURE__ */ new Set();
  /** Pushes (rumors) this peer left out because the stream is not served to the member (GossipBus.pushesSkipped). */
  pushesSkipped = 0;
  unroutableCounts = /* @__PURE__ */ new Map();
  unroutableListeners = /* @__PURE__ */ new Set();
  /** Answers this replica gave a reader as a drop box, each carrying only its own entries (ReplicatedSpace.dropBoxAnswers). */
  dropBoxAnswers = 0;
  /** Own entries a reader acknowledged in a drop box, with the state hash each was acknowledged at (D29b). */
  dropAcked = /* @__PURE__ */ new Map();
  /**
   * D29i: per entry, the join of the states its writer signed (every state that is not completed), the state the writer
   * itself holds; kept only in a warranted group, forgotten at collection.
   */
  writerStates = /* @__PURE__ */ new Map();
  /** The streams whose entries reference each payload (a block CID or a content root), for {@link servesPayload}. */
  payloadStreams = /* @__PURE__ */ new Map();
  /** The members served (FULL or COLLECT) per space at the last change of the warrants, for the targeted rounds. */
  servedAtEvidence = /* @__PURE__ */ new Map();
  servingCheckQueued = false;
  /** Where a withheld request is logged, once per member, kind and stream. */
  onSecrecyLog = null;
  /** Whether any stream may be served other than `FULL` here (GossipBus.gated): only in a warranted group. */
  gated() {
    return this.warrants !== null;
  }
  /**
   * GossipBus.servingTo: how a stream is served to a member now. A space this peer holds (joined) answers by the
   * warrants' serving of the pair; a stream it holds no replica of (a closed space it only relays, a ref's push stream)
   * by the stream gate, to the space's readers alone (D29c); every other stream, and everything in a legacy group, is
   * `FULL`. A member this peer cannot name (an unidentified link) is served only what is not `closed`.
   */
  servingTo(streamId, peer) {
    const bound = this.warrants;
    if (bound === null) {
      return "FULL";
    }
    const space = spaceOfStream(streamId);
    if (space === null) {
      return "FULL";
    }
    const now = this.now();
    if (peer === null) {
      return space === SPACE || bound.posture(space) !== "closed" ? "FULL" : "NONE";
    }
    if (streamId.startsWith("space:") && this.joinedSpaces.has(space)) {
      return bound.serving(this.identity.peerId, peer, space, now);
    }
    return bound.streamServing(streamId, peer, now);
  }
  /** Whether this peer pushes a stream's items (rumors) to a member (D29). */
  pushesTo(streamId, peer) {
    return servingPushes(this.servingTo(streamId, peer));
  }
  /** Whether a stream is served `FULL` to a member: always outside a warranted group. */
  fullTo(streamId, peer) {
    return this.warrants === null || this.servingTo(streamId, peer) === "FULL";
  }
  /**
   * GossipBus.withhold: counts what a member asked of a stream that was not served to it (D29, AZ-E-04). An honest
   * member never asks, so each count is a stale view or a member trying a way in. Logged once per member, kind and stream.
   */
  withhold(kind, from, streamId) {
    this.withheldCounts.set(kind, (this.withheldCounts.get(kind) ?? 0) + 1);
    this.withheldStreams.set(streamId, (this.withheldStreams.get(streamId) ?? 0) + 1);
    const key = `${from ?? "?"}|${kind}|${streamId}`;
    if (!this.withheldLogged.has(key)) {
      this.withheldLogged.add(key);
      if (this.withheldLogged.size > 1024) {
        this.withheldLogged.delete(this.withheldLogged.values().next().value);
      }
      this.onSecrecyLog?.(`withheld ${kind} of ${streamId} from ${from ?? "?"}: the stream is not served to it (SPEC \xA77.5a, D29); counted, logged once per member`);
    }
  }
  /** GossipBus.withheld: what this peer withheld from members, by kind (every kind of {@link warrants.WITHHELD_KINDS}). */
  withheld() {
    const out = {};
    for (const kind of WITHHELD_KINDS) {
      out[kind] = this.withheldCounts.get(kind) ?? 0;
    }
    return out;
  }
  /** GossipBus.withheldByStream, a snapshot. */
  withheldByStream() {
    return Object.fromEntries([...this.withheldStreams].sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0));
  }
  /** GossipBus.unroutableByStream: frames of gated streams no carrier with `read` could take to a reader (D29c). */
  unroutableByStream() {
    return Object.fromEntries([...this.unroutableCounts].sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0));
  }
  /** GossipBus.onUnroutable: hears each frame of a gated stream no relay with `read` could carry to a reader (D29c). */
  onUnroutable(listener) {
    this.unroutableListeners.add(listener);
    return () => {
      this.unroutableListeners.delete(listener);
    };
  }
  /** GossipBus.unroutable: a reader with no reader link, counted and told, for the platform to raise as a finding. */
  unroutable(streamId, target) {
    this.unroutableCounts.set(streamId, (this.unroutableCounts.get(streamId) ?? 0) + 1);
    this.withhold("relay", target, streamId);
    for (const listener of [...this.unroutableListeners]) {
      try {
        listener(streamId, target);
      } catch {
      }
    }
  }
  /** GossipBus.mayRelay: whether a relay may carry a frame of these streams, each served `FULL` to it (D29c). */
  mayRelay(relay, streams) {
    for (const stream of streams) {
      if (this.servingTo(stream, relay) !== "FULL") {
        return false;
      }
    }
    return true;
  }
  /**
   * PeerNode.streamsOf: the streams a frame names (a rumor's stream, the streams of a digest or a pull answer, the
   * hashes of a probe's answer), read back from the body this peer made; asked only in a warranted group.
   */
  streamsOfFrame(kind, body) {
    const out = /* @__PURE__ */ new Set();
    if (kind !== "RUMOR" && kind !== "DIGEST" && kind !== "PULL_RESP" && kind !== "PING" && kind !== "ACK") {
      return out;
    }
    let decoded;
    try {
      decoded = decodeBody({ kind, body });
    } catch {
      return out;
    }
    if (decoded === null) {
      return out;
    }
    const keysOf2 = (value) => {
      if (value !== null && typeof value === "object" && !Array.isArray(value) && !(value instanceof Uint8Array)) {
        for (const key of Object.keys(value)) {
          out.add(key);
        }
      }
    };
    if (kind === "RUMOR") {
      if (typeof decoded["streamId"] === "string") {
        out.add(decoded["streamId"]);
      }
    } else if (kind === "DIGEST") {
      keysOf2(decoded["digests"]);
      keysOf2(decoded["hashes"]);
      keysOf2(decoded["tree"]);
      keysOf2(decoded["ids"]);
      if (Array.isArray(decoded["want"])) {
        for (const stream of decoded["want"]) {
          out.add(String(stream));
        }
      }
    } else if (kind === "PULL_RESP") {
      keysOf2(decoded["deltas"]);
      keysOf2(decoded["remainder"]);
    } else {
      keysOf2(decoded["hashes"]);
    }
    return out;
  }
  /**
   * PeerNode.sendViaRelay's gate (D29c): whether a frame bound for `to` may cross `carrier`, a member that relays it
   * (the seed of a dial-only peer, or the link a frame for a stranger goes out on). Every stream the frame names must be
   * served `FULL` to the carrier; when one is not, the frame is not sent and, for each stream the target is served, the
   * reader with no reader link is counted unroutable. Always true outside a warranted group.
   */
  carrierAllows(kind, body, carrier, to) {
    if (this.warrants === null || carrier === to) {
      return true;
    }
    const streams = this.streamsOfFrame(kind, body);
    if (streams.size === 0 || this.mayRelay(carrier, streams)) {
      return true;
    }
    for (const stream of streams) {
      if (this.servingTo(stream, to) !== "NONE") {
        this.unroutable(stream, to);
      }
    }
    return false;
  }
  /** The member at the other end of a link (null: the dialed channel), or null when this peer cannot name it. */
  peerOfLink(link) {
    const channel = link === null ? this.channel : link.channel;
    const session = link === null ? this.session : link.session;
    const attested = channel?.attestedPeer() ?? null;
    if (attested !== null) {
      return attested;
    }
    if (session !== null && session.established() !== null) {
      return session.remote;
    }
    if (link === null) {
      return this.seedPeer ?? (this.dialPeers.size === 1 ? this.dialPeers.values().next().value : null);
    }
    return link.peers.size === 1 ? link.peers.values().next().value : null;
  }
  /** Whether a frame to `to` crosses another member on its way: a relayed path, or the dialed channel to a stranger. */
  crossesRelay(to, heardRelayed) {
    if (heardRelayed || this.relayFor(to) !== null) {
      return true;
    }
    if (this.linkFor(to) !== null || this.channel === null) {
      return false;
    }
    return this.peerOfLink(null) !== to;
  }
  /**
   * GossipBus.bindPayload: an entry of a stream references a payload held outside it (a block CID or a content root),
   * so the payload is served as the stream is (D29d). Only in a warranted group.
   */
  bindPayload(ref, streamId) {
    if (typeof ref !== "string" || ref.length === 0 || this.warrants === null) {
      return;
    }
    let streams = this.payloadStreams.get(ref);
    if (streams === void 0) {
      streams = /* @__PURE__ */ new Set();
      this.payloadStreams.set(ref, streams);
    }
    streams.add(streamId);
  }
  unbindPayload(ref, streamId) {
    if (typeof ref !== "string") {
      return;
    }
    const streams = this.payloadStreams.get(ref);
    if (streams !== void 0) {
      streams.delete(streamId);
      if (streams.size === 0) {
        this.payloadStreams.delete(ref);
      }
    }
  }
  /**
   * GossipBus.servesPayload (D29d): a payload no stream references here is served as before; one that streams reference
   * is served when one of them answers the member, so a block or blob a `closed` space references goes only to its
   * readers (and to the writer whose own entry it is). A refusal is counted as `payload`.
   */
  servesPayload(requester, ref) {
    const streams = this.payloadStreams.get(ref);
    if (streams === void 0 || streams.size === 0) {
      return true;
    }
    for (const stream of streams) {
      if (servingAnswers(this.servingTo(stream, requester))) {
        return true;
      }
    }
    this.withhold("payload", requester, streams.values().next().value);
    return false;
  }
  /** ReplicatedSpace.dropBox (D29b): this peer may write the `closed` space and may not read it. */
  dropBox(space) {
    return this.warrants !== null && this.warrants.dropBox(this.identity.peerId, space, this.now());
  }
  /** Whether an entry's record was written by an agent of `peer`. */
  writtenBy(dto, peer) {
    const issuer = dto["record"]?.["issuer"];
    return typeof issuer === "string" && peerOf(issuer) === peer;
  }
  /**
   * ReplicatedSpace.acknowledgementsFor (D29b, D29i): what a reader offers a drop box's writer in place of its digest,
   * an `e:<id>=<hash>` line for each entry the writer's peer wrote that this replica holds, sorted, and nothing else.
   * The hash is that of the state the writer itself wrote, never this replica's current state, so a later take or
   * completion here changes nothing the writer sees.
   */
  acknowledgementsFor(space, peer) {
    const lines = [];
    for (const [entryId, dto] of this.statesOf(space)) {
      if (this.writtenBy(dto, peer)) {
        const written = this.writerStates.get(entryId);
        if (written !== void 0) {
          lines.push(`e:${entryId}=${stateHash(written)}`);
        }
      }
    }
    lines.sort();
    return utf8(lines.map((line) => `${line}
`).join(""));
  }
  /**
   * ReplicatedSpace.dropBoxDigest (D29b): an `e:` line for each entry this peer wrote that no reader acknowledged at its
   * current state, and nothing else; empty, hence equal to the empty digest a reader opens with, once every own entry
   * has arrived.
   */
  dropBoxDigest(space) {
    const self = this.identity.peerId;
    const lines = [];
    for (const [entryId, dto] of this.statesOf(space)) {
      const hash = this.stateHashOf(dto);
      if (this.writtenBy(dto, self) && this.dropAcked.get(entryId) !== hash) {
        lines.push(`e:${entryId}=${hash}`);
      }
    }
    lines.sort();
    return utf8(lines.map((line) => `${line}
`).join(""));
  }
  /**
   * ReplicatedSpace.dropBoxDelta (D29b): the own entries a drop box answers a reader's acknowledgements with, each own
   * entry the reader did not name and no reader acknowledged at its current state, and each it named at another hash.
   * Every own entry the reader named counts as acknowledged at its current state from then on. Nothing but this peer's
   * own entries ever goes.
   */
  dropBoxOffers(space, remoteDigest) {
    const named = /* @__PURE__ */ new Map();
    for (const line of parseDigestLines(remoteDigest)) {
      const eq2 = line.indexOf("=");
      if (line.startsWith("e:") && eq2 > 2) {
        named.set(line.substring(2, eq2), line.substring(eq2 + 1));
      }
    }
    const self = this.identity.peerId;
    const offers = [];
    let moved3 = false;
    for (const [entryId, dto] of this.statesOf(space)) {
      if (!this.writtenBy(dto, self)) {
        continue;
      }
      const hash = this.stateHashOf(dto);
      const theirs = named.get(entryId);
      if (theirs === void 0) {
        if (this.dropAcked.get(entryId) !== hash) {
          offers.push({ id: entryId, dto });
        }
        continue;
      }
      if (theirs !== hash) {
        offers.push({ id: entryId, dto });
      }
      if (this.dropAcked.get(entryId) !== hash) {
        this.dropAcked.set(entryId, hash);
        moved3 = true;
      }
    }
    for (const entryId of [...this.dropAcked.keys()]) {
      if (!this.states.has(entryId)) {
        this.dropAcked.delete(entryId);
      }
    }
    if (moved3) {
      this.replicaVersion += 1;
    }
    if (offers.length > 0) {
      this.dropBoxAnswers += 1;
    }
    return offers;
  }
  /**
   * ReplicatedSpace.servingMoved: the warrants moved, so the digests are taken again (a drop box's lines and a member's
   * serving may have changed), and each member now served (as a reader, or as a drop box this replica collects from)
   * that was not at the last change gets a targeted round, so a grant that arrives starts the flow within one round.
   * Run after the change settles (a microtask), never inside the fold that moved the view.
   */
  servingMoved() {
    this.replicaVersion += 1;
    if (this.servingCheckQueued) {
      return;
    }
    this.servingCheckQueued = true;
    queueMicrotask(() => {
      this.servingCheckQueued = false;
      this.replicaVersion += 1;
      const members = this.linkedMembers();
      const newly = /* @__PURE__ */ new Set();
      for (const space of this.pulledSpaces) {
        if (space === SPACE) {
          continue;
        }
        const stream = `space:${space}`;
        const now = /* @__PURE__ */ new Set();
        for (const member of members) {
          const s = this.servingTo(stream, member);
          if (s === "FULL" || s === "COLLECT") {
            now.add(member);
          }
        }
        const before = this.servedAtEvidence.get(space) ?? /* @__PURE__ */ new Set();
        for (const member of now) {
          if (!before.has(member)) {
            newly.add(member);
          }
        }
        this.servedAtEvidence.set(space, now);
      }
      for (const member of newly) {
        try {
          this.digestTo(member);
        } catch {
        }
      }
    });
  }
  /**
   * ReplicatedSpace.readable (D29h): the judgement of one agent's local read of a space. Null when the agent reads every
   * entry, which is every space but a `closed` one of a warranted group; else the test of each entry. An agent that may
   * read no entry of the space and holds no entry of its own there is refused at once, naming what it needs, and the
   * refusal is counted (verb `read`). D44: an agent always reads the entries it issued itself, so one that holds an
   * entry of its own reads those, as this replica holds them.
   */
  readableBy(agent, space, operation = "read") {
    const bound = this.warrants;
    if (bound === null) {
      return null;
    }
    const now = this.now();
    if (bound.readsAll(agent, space, now)) {
      return null;
    }
    if (!this.issuedAny(agent, space, now) && !bound.readsAny(agent, space, now)) {
      throw new SpaceAdmissionError(`agent ${agent} is not admitted to ${operation} on space '${space}': ` + bound.explainRead(agent, space, now), space, agent);
    }
    return (dto) => bound.admitsReadEntry(agent, space, this.factsOf(dto), now);
  }
  /** D44: whether this replica holds a live entry of the space the agent issued itself. */
  issuedAny(agent, space, now) {
    for (const dto of this.states.values()) {
      const record = dto["record"];
      if (record !== void 0 && record["issuer"] === agent && present(dto) && leaseExpiryOf(dto) > now && this.spaceNameOfId(record["spaceId"]) === space) {
        return true;
      }
    }
    return false;
  }
  /** D29h for one event or candidate: whether an agent may read an entry of a space; never throws, counts nothing. */
  readsEntry(agent, space, dto) {
    const bound = this.warrants;
    if (bound === null) {
      return true;
    }
    const now = this.now();
    return bound.readsAll(agent, space, now) || bound.admitsReadEntry(agent, space, this.factsOf(dto), now);
  }
  /** Dials the seed (`tcp` unless `scheme` says otherwise, `tls` for instance) and introduces this peer to the group. */
  async connect(host, port, scheme) {
    await this.connectAny([scheme === void 0 ? { host, port } : { host, port, scheme }]);
  }
  /**
   * Dials the seeds in list order, one start every 250 ms, with the first
   * to answer winning (owner decision 2 of 2026-11-23, RFC 8305), then introduces this peer to the group
   * (DB-X-02). A lost socket later fails over to another seed inside the
   * reconnect window (ROBUSTNESS.md §6a). Rejects when no seed answers,
   * with the last dial's error.
   */
  /**
   * Takes a connection a listener accepted (JS-R-04): frames on it are handled like those on
   * the dialed channel, with a session of its own; a member heard on it is reachable until the
   * connection ends. The host introduces itself on the new link so the other end learns this
   * peer, and the rumor it brings travels on to the other links.
   */
  acceptChannel(channel) {
    const link = { channel, session: null, peers: /* @__PURE__ */ new Set() };
    this.inbound.set(channel, link);
    this.running = true;
    this.openLoop();
    channel.onFrame((frame) => this.onFrame(frame, link));
    channel.onClose(() => this.onInboundClosed(link));
    this.sendOn(link, "RUMOR", this.selfAdRumor(), null);
    return link;
  }
  onInboundClosed(link) {
    if (this.inbound.get(link.channel) !== link) {
      return;
    }
    this.inbound.delete(link.channel);
    for (const peer of link.peers) {
      if (!this.linkedElsewhere(peer, link)) {
        this.reachable.delete(peer);
      }
    }
  }
  /** Whether a member is heard on some link other than `except` (null: other than the dialed channel). */
  linkedElsewhere(peer, except) {
    if (except !== null && this.dialPeers.has(peer)) {
      return true;
    }
    for (const other of this.inbound.values()) {
      if (other !== except && other.peers.has(peer)) {
        return true;
      }
    }
    return false;
  }
  /** The members heard on the dialed channel. */
  dialPeers = /* @__PURE__ */ new Set();
  /** The link a member was heard on, or null for the dialed channel (the route for everyone else). */
  linkFor(peer) {
    if (this.dialPeers.has(peer) && this.channel !== null) {
      return null;
    }
    for (const link of this.inbound.values()) {
      if (link.peers.has(peer)) {
        return link;
      }
    }
    return null;
  }
  /** The members this peer has a connection to, in no particular order. */
  linkedMembers() {
    const out = new Set(this.dialPeers);
    for (const link of this.inbound.values()) {
      for (const peer of link.peers) {
        out.add(peer);
      }
    }
    out.delete(this.identity.peerId);
    return [...out];
  }
  async connectAny(seeds) {
    await this.dialAny(seeds);
    this.linkUp(false);
  }
  /** Whether a frame sent now goes anywhere: the dialed channel or an accepted link. */
  hasLink() {
    return this.channel !== null || this.inbound.size > 0;
  }
  /**
   * A link is up: introduces this peer, pulls the revocations, and pulls again. After the first connect (`everything`
   * false) that is each pull that went out on no link, so a space pulled before the dial is reconciled at once (SPEC
   * §5.3: the first anti-entropy round runs immediately after joining). After a reconnect it is every space and the
   * ads pulled before, since the group moved on while the link was down (ROBUSTNESS.md §3.6).
   */
  linkUp(everything) {
    const spaces = [...everything ? this.pulledSpaces : this.unsentPulls];
    const ads = everything ? this.pulledAds : this.unsentAdsPull;
    this.unsentPulls.clear();
    this.unsentAdsPull = false;
    this.introduce();
    this.pullRevocations();
    if (ads) {
      this.pullAds();
    }
    for (const space of spaces) {
      this.pullSpace(space);
    }
  }
  /** The seed the link is on (or was tried last), if any. */
  currentSeed() {
    return this.seeds[this.seedIndex] ?? null;
  }
  async dialAny(seeds) {
    const dialable = seeds.filter((s) => this.dialers.has(schemeOf(s)));
    if (dialable.length === 0 && seeds.length > 0) {
      const schemes = [...new Set(seeds.map(schemeOf))];
      throw new Error(`no dialer for the seeds' schemes (${schemes.join(", ")}); this peer dials ${this.dialableSchemes().join(", ") || "nothing"}; add ` + schemes.map((s) => DIALER_PACKAGES[s] ?? `a ${s} dialer`).join(" or "));
    }
    const expanded = await this.expandSeeds(dialable);
    if (expanded.length === 0) {
      throw new Error("no seed to dial");
    }
    this.seeds = expanded;
    this.seedIndex = 0;
    this.running = true;
    this.openLoop();
    try {
      await this.dialSeeds();
    } catch (lastError) {
      this.running = false;
      throw new Error(`no seed answered (${this.seeds.map((s) => schemeOf(s) === "tcp" && s.scheme === void 0 ? `${s.host}:${s.port}` : seedUrl(s)).join(", ")}): ` + (lastError instanceof Error ? lastError.message : String(lastError)));
    }
  }
  /**
   * Dials the seeds in list order, one start every {@link SEED_STAGGER_MILLIS} (owner decision 2 of 2026-11-23, RFC 8305
   * Happy Eyeballs): a dial that fails starts the next at once, the first channel to open becomes the link, the seeds
   * not yet started are never dialled, and a channel that opens after the winner is closed with nothing sent on it. At
   * most {@link SEED_DIALS_IN_FLIGHT_MAX} dials are in flight at once; with every slot taken, a failure starts the next. So
   * a dead or blackholed first seed costs 250 ms, not its connect timeout, and with every seed up the first listed
   * wins. The seed whose link last ended ({@link lostSeedUrl}) is dialled last, so a seed that accepts dials and then
   * goes silent or drops them is not picked again ahead of a live one. Rejects with the last error when no seed opens.
   */
  dialSeeds() {
    const seeds = this.seeds;
    const lost = seeds.findIndex((s) => seedUrl(s) === this.lostSeedUrl);
    const order = seeds.map((_, i) => i).filter((i) => i !== lost);
    if (lost >= 0) {
      order.push(lost);
    }
    return new Promise((resolve, reject2) => {
      if (order.length === 0) {
        reject2(new Error("no seed to dial"));
        return;
      }
      let next2 = 0;
      let inFlight = 0;
      let settled = false;
      let lastError = new Error("the peer was closed while dialing");
      let stagger = null;
      const stopStagger = () => {
        if (stagger !== null) {
          this.timers.clearTimeout(stagger);
          stagger = null;
        }
      };
      const giveUpIfDone = () => {
        if (!settled && inFlight === 0 && (next2 >= order.length || !this.running)) {
          settled = true;
          stopStagger();
          reject2(lastError);
        }
      };
      const start = () => {
        stopStagger();
        if (settled || next2 >= order.length || !this.running) {
          giveUpIfDone();
          return;
        }
        if (inFlight >= SEED_DIALS_IN_FLIGHT_MAX) {
          return;
        }
        const i = order[next2++];
        inFlight += 1;
        if (next2 < order.length) {
          stagger = this.timers.setTimeout(() => {
            stagger = null;
            start();
          }, SEED_STAGGER_MILLIS);
          unref(stagger);
        }
        this.seedDials += 1;
        this.openSeed(seeds[i]).then((channel) => {
          inFlight -= 1;
          if (settled) {
            this.lateSeedChannels += 1;
            channel.close();
            return;
          }
          settled = true;
          stopStagger();
          if (this.running) {
            this.seedIndex = i;
            this.adopt(channel, seeds[i]);
          } else {
            channel.close();
          }
          resolve();
        }, (e) => {
          inFlight -= 1;
          lastError = e;
          if (!settled) {
            start();
          }
        });
      };
      start();
    });
  }
  /** DB-X-03: each dialer may expand a seed (a hostname into one seed per address, for tcp). */
  async expandSeeds(seeds) {
    const out = [];
    for (const seed of seeds) {
      const dialer = this.dialers.get(schemeOf(seed));
      if (dialer?.expand === void 0) {
        out.push(seed);
        continue;
      }
      try {
        out.push(...await dialer.expand(seed, this.resolveSeeds));
      } catch {
        out.push(seed);
      }
    }
    return out;
  }
  /**
   * DB-X-02: fetches a beacon document (signature verified, the pinned
   * signer honoured), selects the group (`groupId`, else `name`, else the
   * document's only group), verifies its founding advertisement with the
   * four checks `joinByGroupId` applies and, when `groupId` is given, that
   * it is exactly that group, then dials the document's seeds of every scheme
   * this peer dials, in the JS-P-07 priority order one start every 250 ms,
   * with the first to answer winning (owner decision 2 of 2026-11-23,
   * RFC 8305). Returns the group selected.
   *
   * `timeoutMs` (3 000 by default) bounds one fetch of the document and
   * `joinTimeoutMs` (10 000) bounds the whole call. A first attempt that
   * succeeds fetches once and dials once. Otherwise the call keeps asking
   * inside the budget, in slices of 1 s, 2 s, 4 s, then 5 s each, the shape
   * of the Java join by id (ISSUE-BootstrapRobustness FR-4): at the start of
   * each slice it fetches the document again when the previous fetch left the
   * beacon unavailable ({@link beacon.BeaconUnavailableError}) or the document
   * named no seed this peer dials, and dials again, once per slice, every seed
   * that refused. A beacon or a seed that starts a few seconds after this peer
   * is reached on a later slice. A refusal (the scheme policy, a document or a
   * founding that does not verify, a founding for another id, a group the
   * document does not carry) rejects at once, as before. When the budget runs
   * out the call rejects with {@link BootstrapTimeoutError}, whose message
   * carries the number of fetches, the seeds dialed, how many connected, and
   * the last error.
   */
  async bootstrap(url, options = {}) {
    const joinTimeoutMs = options.joinTimeoutMs ?? 1e4;
    const attemptMs = options.timeoutMs ?? 3e3;
    const deadline = monotonicMillis() + joinTimeoutMs;
    let fetches = 0;
    const dialed = /* @__PURE__ */ new Set();
    let lastError = null;
    let group = null;
    let seeds = [];
    let slice = JOIN_SLICE_FIRST_MS;
    for (; ; ) {
      const started = monotonicMillis();
      if (seeds.length === 0) {
        fetches += 1;
        try {
          const document = await fetchBeaconDocument(url, { ...options, timeoutMs: Math.min(attemptMs, Math.max(deadline - started, 1)) });
          const selected = groupFromDocument(document, { groupId: options.groupId, name: options.name });
          const wanted = bareGroupId(options.groupId) ?? bareGroupId(selected.id);
          const founding = this.verifyFounding(selected, wanted);
          this.group = founding.group;
          this.founding = founding.signed;
          group = selected;
          seeds = this.seedsOfGroup(selected);
          if (seeds.length === 0) {
            lastError = new Error(`the beacon document lists no ${this.dialableSchemes().join(" or ")} seed for ${selected.name}`);
          }
        } catch (e) {
          if (!(e instanceof BeaconUnavailableError)) {
            throw e;
          }
          lastError = e;
        }
      }
      if (seeds.length > 0 && monotonicMillis() < deadline) {
        try {
          await this.dialAny(seeds);
          this.introduce();
          this.pullRevocations();
          return group;
        } catch (e) {
          lastError = e;
        } finally {
          for (const seed of this.seeds) {
            dialed.add(seedUrl(seed));
          }
        }
      }
      const now = monotonicMillis();
      const wait = Math.min(slice - (now - started), deadline - now);
      if (wait > 0) {
        await sleep(wait);
      }
      if (wait >= deadline - now || monotonicMillis() >= deadline) {
        const last = lastError instanceof Error ? lastError.message : String(lastError);
        throw new BootstrapTimeoutError(`no join through ${url} within ${joinTimeoutMs} ms: ${fetches} fetch(es), 0 of ${dialed.size} seed(s) connected; last error: ${last}`, fetches, dialed.size, 0, lastError);
      }
      slice = Math.min(slice * 2, JOIN_SLICE_MAX_MS);
    }
  }
  /**
   * DB-X-07: joins a group for friends with an invite key. Parses the key,
   * fetches the beacon document under its code, takes the delegation from
   * the key or the document's `invite`, derives the credential for this
   * peer under the invite signing key and carries it in the self-ad's
   * `aspace:join` hint, verifies the founding against the delegation's
   * group, and dials the seeds. The returned content key is the group's
   * (epoch 0); the beacon never sees it.
   */
  async joinInvite(keyText, options = {}) {
    const key = InviteKey.parse(keyText);
    const scheme = options.allowPlain ? "http" : "https";
    const document = await fetchBeaconDocument(key.documentUrl(scheme), options);
    const claimed = key.delegation === null ? null : delegationGroup(key.delegation);
    const group = groupFromDocument(document, { groupId: claimed });
    const delegation = key.delegation ?? group.invite ?? null;
    if (delegation === null) {
      throw new Error("the invite key carries no delegation and the beacon document has none");
    }
    const groupId = delegationGroup(delegation);
    const founding = this.verifyFounding(group, groupId);
    const issuer = founding.signed["advertisement"]["issuer"];
    if (typeof issuer !== "string" || issuer !== describeDelegation(delegation)?.founder) {
      throw new Error("the delegation was not signed by the group's founder");
    }
    this.resourceHints[JOIN_HINT] = issueDelegated(delegation, key.secret.inviteSeed(), this.identity.peerId);
    this.group = groupId;
    this.founding = founding.signed;
    const seeds = this.seedsOfGroup(group);
    if (seeds.length === 0) {
      throw new Error(`the beacon lists no ${this.dialableSchemes().join(" or ")} seed under ${key.code}`);
    }
    await this.connectAny(seeds);
    return {
      groupId,
      contentKey: key.secret.contentKey(),
      delegation,
      key,
      pinnedKey: key.withDelegation(delegation).compact()
    };
  }
  /**
   * A beacon group's seeds this peer can dial; a `tcp` seed keeps the bare
   * `{host, port}` form the earlier clients used.
   */
  seedsOfGroup(group) {
    return seedsFor(group, this.dialableSchemes()).map((s) => {
      if (s.scheme === "tcp") {
        const { scheme: _scheme, ...rest } = s;
        return rest;
      }
      return s;
    });
  }
  /**
   * The founding a document carries, verified as `joinByGroupId` verifies a
   * GROUP_AD (the four checks of GroupFounding.verify) and, when `wanted`
   * is given, required to be exactly that group.
   */
  verifyFounding(group, wanted) {
    if (!group.founding) {
      throw new Error(`the beacon document carries no founding for ${group.name}`);
    }
    let bytes;
    try {
      bytes = fromBase64(group.founding);
    } catch {
      throw new Error(`the founding of ${group.name} is not base64`);
    }
    const signed = readRecord(bytes, SIGNED_GROUP_ADVERTISEMENT);
    if (signed === null) {
      throw new Error(`the founding of ${group.name} is no SignedGroupAdvertisement in the wire encoding`);
    }
    const verified = verifySignedGroupAd(signed);
    if (verified === null) {
      throw new Error(`the founding of ${group.name} does not verify`);
    }
    const id = bareGroupId(group.id);
    if (id !== null && id !== verified) {
      throw new Error(`the document says ${group.name} is ${id} but its founding is ${verified}`);
    }
    if (wanted !== null && verified !== wanted) {
      throw new Error(`the founding of ${group.name} is ${verified}, not ${wanted}`);
    }
    return { group: verified, signed };
  }
  /** Whether the seed connection is up (a reconnect may be in progress while it is not). */
  connected() {
    return this.running && this.channel !== null;
  }
  /**
   * After a lost socket: dials the seeds again, then introduces this peer again and pulls what it
   * had pulled before, so a network hiccup costs a few seconds rather than the membership
   * (ROBUSTNESS.md §3.6). Each round dials the seeds in list order 250 ms apart, the lost seed last, and
   * the waits between rounds follow the redial table, 5, 10, 20, 30 s and then 5 s again, each with a
   * spread of +/-10%, so the clients of a seed that restarts do not all dial it at once (owner decisions 1
   * and 2 of 2026-11-23). The dials go
   * on until the owner closes the peer (swarm retries, ROBUSTNESS.md §10.3 E5).
   */
  reconnecting = false;
  reconnect() {
    if (!this.running || this.seeds.length === 0) {
      this.reconnecting = false;
      return;
    }
    this.reconnecting = true;
    this.dialSeeds().then(() => {
      if (!this.running) {
        this.reconnecting = false;
        return;
      }
      if (this.channel === null) {
        this.pauseThenReconnect(this.redialTable.next(this.reconnectIntervalMs));
        return;
      }
      this.reconnecting = false;
      this.reconnects += 1;
      this.linkUp(true);
    }).catch(() => {
      if (!this.running) {
        this.reconnecting = false;
        return;
      }
      this.pauseThenReconnect(this.redialTable.next(this.reconnectIntervalMs));
    });
  }
  /**
   * Waits `pause` on this peer's timers (a virtual clock in a test), then dials the seeds again. A resume cuts the
   * wait short ({@link onWallStep}).
   */
  pauseThenReconnect(pause) {
    const timer = this.timers.setTimeout(() => {
      if (this.reconnectTimer === timer) {
        this.reconnectTimer = null;
        this.reconnect();
      }
    }, pause);
    this.reconnectTimer = timer;
    unref(timer);
  }
  /** When the current link was dialed (the quick-drop window is judged from it). */
  linkSince = 0;
  onChannelClosed(channel) {
    if (this.channel !== channel) {
      return;
    }
    this.channel = null;
    this.lostSeedUrl = this.dialedSeed;
    this.session = null;
    this.dialPeers.clear();
    for (const peer of [...this.reachable]) {
      if (!this.linkedElsewhere(peer, null)) {
        this.reachable.delete(peer);
      }
    }
    if (this.running && this.redial && this.seeds.length > 0 && !this.reconnecting) {
      const quick = channel !== this.failoverClosed && this.monotonic() - this.linkSince < this.reconnectIntervalMs;
      this.failoverClosed = null;
      if (quick) {
        this.reconnecting = true;
        this.pauseThenReconnect(this.redialTable.next(this.reconnectIntervalMs));
      } else {
        this.redialTable.reset();
        this.reconnect();
      }
    }
  }
  /**
   * Joins a self-certifying group knowing only its GroupID and a seed (SPEC
   * §5.1, §10.1 `join: "aspace://<groupID>"`): dials the seed, sends an
   * unaddressed GROUP_AD_WANT naming the group, waits for the first GROUP_AD
   * whose body verifies as the founding document of exactly that GroupID
   * (the four checks of GroupFounding.verify), and only then introduces this
   * peer. Answers that fail verification are ignored, so a hostile seed can
   * delay the join but never substitute a policy. Rejects with a timeout
   * error when no verified document arrives in time.
   *
   * `groupId` is the bare id or the join URI `aspace://<id>[/<space>]`, read
   * as Java's `GroupId.ofUri` reads it. `scheme` names the seed's transport
   * (`tcp` by default, `tls`, `ws`, or any scheme a registered dialer serves).
   * The want goes out again while the join waits, in slices of 1 s, 2 s, 4 s,
   * then 5 s, as Java's join does (ISSUE-BootstrapRobustness FR-4), so a seed
   * that missed the first want or had not yet founded the group still answers.
   */
  async joinByGroupId(host, port, groupId, timeoutMillis = 1e4, scheme = "tcp") {
    const id = bareGroupId(groupId);
    if (id === null) {
      throw new Error(`no GroupId in '${groupId}'`);
    }
    this.group = id;
    await this.dialAny([scheme.toLowerCase() === "tcp" ? { host, port } : { host, port, scheme }]);
    const founding = this.awaitFounding(id, timeoutMillis);
    const want = () => this.sendEnvelope(groupAdWantEnvelope(id, this.identity.peerId, hlcNow(this.identity.peerId, this.now())));
    want();
    let resend = null;
    let slice = 1e3;
    const again = () => {
      resend = this.timers.setTimeout(() => {
        want();
        slice = Math.min(slice * 2, 5e3);
        again();
      }, slice);
    };
    again();
    try {
      this.founding = await founding;
    } catch (e) {
      this.close();
      throw e;
    } finally {
      this.timers.clearTimeout(resend);
    }
    this.introduce();
    this.pullRevocations();
    return this.founding;
  }
  /**
   * The waiting half of {@link joinByGroupId}, exposed so the verification
   * path can be driven without a socket: resolves with the first verified
   * founding advertisement {@link offerGroupAd} receives for `groupId`.
   */
  awaitFounding(groupId, timeoutMillis) {
    if (this.pendingFounding !== null) {
      return Promise.reject(new Error(`a join of ${this.pendingFounding.group} is already in progress`));
    }
    return new Promise((resolve, reject2) => {
      const timer = setTimeout(() => {
        this.pendingFounding = null;
        reject2(new Error(`timed out after ${timeoutMillis} ms waiting for a verified GROUP_AD for ${groupId}`));
      }, timeoutMillis);
      this.pendingFounding = {
        group: groupId,
        resolve: (signed) => {
          clearTimeout(timer);
          this.pendingFounding = null;
          resolve(signed);
        }
      };
    });
  }
  /**
   * Offers a decoded GROUP_AD envelope to the join in progress. Returns true
   * only when the body verified as the founding document of exactly the
   * wanted group and resolved the join; every other answer is ignored. The
   * reader calls this for GROUP_AD frames; tests call it directly.
   */
  offerGroupAd(env) {
    const pending2 = this.pendingFounding;
    if (pending2 === null || env["kind"] !== "GROUP_AD" || env["group"] !== pending2.group) {
      return false;
    }
    const signed = readRecord(env["body"], SIGNED_GROUP_ADVERTISEMENT);
    if (signed === null || verifySignedGroupAd(signed) !== pending2.group) {
      return false;
    }
    pending2.resolve(signed);
    return true;
  }
  close() {
    this.running = false;
    if (this.reconnectTimer !== null) {
      this.timers.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
      this.reconnecting = false;
    }
    for (const handle of this.repeating.splice(0)) {
      handle.stop();
    }
    this.dueLoop?.pause();
    this.unwatchLoop?.();
    this.unwatchLoop = null;
    const channel = this.channel;
    this.channel = null;
    channel?.close();
    for (const link of [...this.inbound.values()]) {
      this.inbound.delete(link.channel);
      link.channel.close();
    }
  }
  /** Publishes this peer's leased self-advertisement (spec §5.2) on every link. */
  introduce() {
    this.send("RUMOR", this.selfAdRumor());
    this.maybeAnnounceChannel();
  }
  /**
   * On a dialed channel the transport attested (`tls`), announces once that this peer accepts
   * channel-attested frames there (CHANNEL_HELLO, SPEC §5.6; PeerNode.maybeAnnounceChannel), so
   * a Java node in ATTESTED or SESSION mode stops signing every frame toward it. The announcement
   * travels signed, and this peer keeps signing what it sends. Nothing is announced in `signed` mode.
   */
  maybeAnnounceChannel() {
    const channel = this.channel;
    const attested = channel?.attestedPeer() ?? null;
    if (channel === null || attested === null || this.channelAuth === "signed" || this.helloSentOn === channel) {
      return;
    }
    this.helloSentOn = channel;
    const env = envelope(this.group, "CHANNEL_HELLO", this.identity.peerId, hlcNow(this.identity.peerId, this.now()), channelHelloBody(true, attested), attested);
    channel.send(encodeFrame(env, this.identity));
  }
  /** The millisecond the last self-advertisement rumor was named for. */
  lastSelfAdItemMillis = Number.NEGATIVE_INFINITY;
  /** This peer's advertisement as of now: its endpoints, hints, and lease (whole seconds, as always stamped). */
  selfAd() {
    const now = this.now();
    const hints = { ...this.resourceHints, [RECORDLESS_HINT]: "1" };
    if (this.warrants !== null) {
      hints[AUTHZ_HINT] = AUTHZ_HINT_VALUE;
      this.buildingSelfAd = true;
      try {
        this.warrants.proveOwn(this.resourceHints);
      } finally {
        this.buildingSelfAd = false;
      }
      const roles = this.warrants.publishedHint;
      if (roles !== null) {
        hints[ROLES_HINT] = roles;
      } else {
        delete hints[ROLES_HINT];
      }
    }
    if (this.channelAuth === "session") {
      hints[SESSION_HINT] = "1";
    }
    if (this.level > 1) {
      hints[APPCARD_HINT] = String(this.level);
    }
    if (this.auditOn) {
      hints[HASHES_HINT] = "1";
      hints[AE_HINT] = AE_LEVEL;
    }
    if (this.horizonOn) {
      hints[HORIZON_HINT] = HORIZON_LEVEL;
    }
    const ad = peerAdvertisement(this.group, this.identity, instantIso(now - now % 1e3), "PT10M", hints);
    ad["endpoints"] = this.endpoints.map((e) => ({ ...e }));
    return ad;
  }
  /** The `peers` rumor carrying this peer's signed advertisement. */
  selfAdRumor() {
    const payload = signedPeerAd(this.selfAd(), this.identity);
    const at = Math.max(Math.trunc(this.now()), this.lastSelfAdItemMillis + 1);
    this.lastSelfAdItemMillis = at;
    const itemId = `peer:${this.identity.peerId}:${at}`;
    return rumorBody("peers", itemId, this.rumorHops, payload);
  }
  /**
   * Writes one signed entry into a replicated space; returns its id. With
   * `agent` (v0.1.13) the entry is the agent's own: agent-signed record and
   * state, stored AGENT_ATTESTED everywhere.
   */
  writeEntry(space, typeName, value, agentName = "typescript", leaseMillis = 6e5, agent = null, tags = {}) {
    if (agent !== null && this.revocations.refuses(agent.agentId, agent.publicRaw, null)) {
      throw new Error(`${agent.agentId} is revoked in this group`);
    }
    let payload = dumps(value);
    if (this.warrants !== null) {
      const actor = agent !== null ? agent.agentId : this.identity.agent(agentName);
      const written = payload;
      this.requireEntryAdmitted(actor, "write", "WRITE", space, {
        kind: typeName,
        owner: actor,
        tags,
        value: () => decodeWarrantsValue(typeName, written)
      });
    }
    let payloadRef = null;
    if (this.content !== null && this.content.escalateAbove > 0 && payload.length > this.content.escalateAbove) {
      payloadRef = this.content.publishOpaque(payload, leaseMillis);
      payload = null;
    } else if (payload.length > INLINE_PAYLOAD_LIMIT) {
      payloadRef = this.putBlock(payload);
      payload = null;
    }
    this.joinSpace(space);
    const { entryId, body } = entryDelta(space, this.group, typeName, payload, this.identity, agentName, leaseMillis, agent, this.now(), tags, payloadRef);
    this.foldDelta(decodeRecord(loads(body)["payload"], SPACE_DELTA));
    this.send("RUMOR", body);
    return entryId;
  }
  /**
   * Publishes an advertisement this peer issued (an AgentCard, an AssetCard)
   * on the `ads` stream as DiscoveryService.publish does: the stored form,
   * under the advertisement's id and issue time. An AppCard or an AgentCard is
   * issued under the AppCard level and the card spill (SPEC §6.1a.2, §6.1a.5,
   * v0.1.32; AppCard origin and formats, 2026-11-09): pass the full card, and
   * the peer strips the gated fields while a member it knows is below level 2,
   * sends a card above 65,536 bytes as a stub behind an open gate, and reissues
   * the card at once when the members' level changes.
   */
  publishAd(adType, ad) {
    if (adType === "AppCard" || adType === "AgentCard") {
      if (ad["spill"] !== void 0) {
        throw new Error("publish the full card: the peer decides whether it travels as a stub");
      }
      conform(ad, adType === "AppCard" ? APP_CARD : AGENT_CARD);
      const id = String(ad["id"]);
      this.pruneIssuedCards();
      const previous = this.issuedCards.get(id);
      this.issuedCards.set(id, {
        adType,
        full: ad,
        issued: previous?.issued ?? Number.NEGATIVE_INFINITY,
        open: previous?.open ?? null
      });
      this.issueCard(id);
      return;
    }
    this.sendAd(adType, ad);
  }
  /**
   * Stops reissuing a card published with {@link publishAd} (AppCardPublisher.withdraw; AppCard origin and formats,
   * 2026-11-09, adversary pass): the last card signed lapses at its ttl, and a parts document it named is released
   * once that card expires.
   */
  withdrawAd(id) {
    this.issuedCards.delete(id);
    this.warnedSizes.delete(id);
  }
  /** Signs an advertisement, holds it in this peer's own cache, and sends it on the `ads` stream. */
  sendAd(adType, ad) {
    const stored = storedAd(adType, ad, this.identity);
    this.acceptAd(stored);
    const itemId = `${String(ad["id"])}:${parseInstantMillis(ad["issued"])}`;
    this.send("RUMOR", rumorBody("ads", itemId, 6, dumps(stored)));
  }
  /** Layer 4 (SPEC §6, §8): the members heard from (peer id to its advertisement, `{}` when only heard). */
  members = new TrackedMap().track(() => {
    this.hinted.at = Number.NaN;
    this.wakeCollector();
    for (const listener of this.membersListeners) {
      listener();
    }
  });
  membersListeners = [];
  /** Hears every change of the member view (a member admitted, updated, or gone). */
  onMembersChanged(listener) {
    this.membersListeners.push(listener);
    return () => {
      const i = this.membersListeners.indexOf(listener);
      if (i >= 0) {
        this.membersListeners.splice(i, 1);
      }
    };
  }
  /** The earliest wall instant a member's advertisement lapses ({@link expireMembers}'s next due), or null. */
  nextMemberExpiry() {
    let next2 = null;
    const linked = new Set(this.linkedMembers());
    for (const [peer, ad] of this.members) {
      if (linked.has(peer) || ad["issued"] === void 0) {
        continue;
      }
      try {
        let at = parseInstantMillis(ad["issued"]) + parseDurationMillis(ad["ttl"]);
        const held = this.wakeHeldUntil(peer);
        if (held !== null && held > at) {
          at = held;
        }
        next2 = next2 === null ? at : Math.min(next2, at);
      } catch {
      }
    }
    return next2;
  }
  /** The wall instant a wake's hold on a member's drop ends ({@link wakeHolds}), or null with none. */
  wakeHeldUntil(peer) {
    const mono = this.monotonic();
    let until = null;
    if (this.wakeSuspects.has(peer) && this.wakeJudgeAt !== null) {
      until = this.wakeJudgeAt;
    }
    const answered = this.wakeAnswered.get(peer);
    if (answered !== void 0) {
      until = Math.max(until ?? 0, answered + WAKE_KEEP_MILLIS);
    }
    return until === null ? null : this.now() + Math.max(0, until - mono);
  }
  /** The signed `peers` payloads held per member, served on the `view` stream (SPEC §5.2, v0.1.17). */
  heldPeerAds = /* @__PURE__ */ new Map();
  /**
   * The members a frame of ours can reach: those that signed a frame that
   * arrived on our connection. A dial-only peer has one socket, so a member
   * learned only from the peers stream (another dial-only peer behind the
   * same seed) is not among them; the seed drops, not relays, a frame to it.
   */
  reachable = /* @__PURE__ */ new Set();
  /**
   * The advertisements the `ads` stream carried, by id, bounded by {@link adCacheMaxEntries} and by
   * {@link adCacheMaxBytes} of encoded advertisements (SPEC §6.3, v0.1.32).
   */
  ads = /* @__PURE__ */ new Map();
  /** The most advertisements the cache holds (8,192 by default). */
  adCacheMaxEntries = AD_CACHE_MAX_ENTRIES;
  /** The most bytes of advertisement encodings the cache holds (32 MiB by default). */
  adCacheMaxBytes = AD_CACHE_MAX_BYTES;
  /** Advertisements the cache refused under its entry bound or its byte budget. */
  adsRefusedCacheFull = 0;
  cachedBytes = 0;
  /** The sum of the cached advertisements' encodings, expired ones included until a refusal evicts them. */
  get adCacheBytes() {
    return this.cachedBytes;
  }
  /** Capability frame handlers by capability type: `(fromPeerId, payload)`. */
  pipeHandlers = /* @__PURE__ */ new Map();
  /**
   * Handlers of gossip streams by stream id (PDT 2 phase 7, P2-P-02): a push follower takes the bundles of a ref's
   * stream `pdt:<space>:<name>`, and the handler's answer says whether this peer forwards the rumour, so a follower
   * forwards only what it took. A stream without a handler is relayed unread (rule 16).
   */
  streamHandlers = /* @__PURE__ */ new Map();
  /** Anti-entropy pull of the `ads` stream (SPEC §6.2): the cards and capability advertisements the group holds. */
  pullAds() {
    this.pulledAds = true;
    if (!this.hasLink()) {
      this.unsentAdsPull = true;
    }
    this.send("DIGEST", digestBody({ ads: new Uint8Array() }), null, "dial");
  }
  /**
   * Admits a StoredAd as AdCache.accept does: an advertisement type Java registers, the advertisement
   * read strictly as that type (HLC round six, 2026-11-08, F3), the signature over its bytes under
   * the carried key, the issuer derived from that key, and the TTL not yet passed. Returns the
   * cached entry, or null.
   */
  acceptAd(stored) {
    const s = conformed(stored, STORED_AD);
    const schema2 = s === null ? void 0 : AD_TYPES.get(String(s["adType"]));
    if (s === null || schema2 === void 0) {
      return null;
    }
    const adBytes = s["adBytes"];
    const key = s["publicKey"];
    if (key.length !== 32 || !Identity.verify(key, adBytes, s["signature"])) {
      return null;
    }
    const ad = readRecord(adBytes, schema2);
    if (ad === null || ad["issuer"] !== deriveId(key)) {
      return null;
    }
    let expires;
    try {
      expires = parseInstantMillis(ad["issued"]) + parseDurationMillis(ad["ttl"]);
    } catch {
      return null;
    }
    if (expires <= this.now()) {
      return null;
    }
    const entry2 = { type: String(s["adType"]), ad, stored: s, issuer: String(ad["issuer"]), expires };
    const id = String(ad["id"]);
    const previous = this.ads.get(id);
    if (previous !== void 0 && parseInstantMillis(previous.ad["issued"]) > parseInstantMillis(ad["issued"])) {
      return previous;
    }
    if (!this.fitsCache(id, adBytes.length)) {
      this.evictExpiredAds();
      if (!this.fitsCache(id, adBytes.length)) {
        this.adsRefusedCacheFull += 1;
        return null;
      }
    }
    this.cachedBytes += adBytes.length - (this.ads.get(id)?.stored["adBytes"] ?? new Uint8Array()).length;
    this.ads.set(id, entry2);
    return entry2;
  }
  /** Whether an advertisement of `length` bytes fits both bounds, given what the cache holds for its id. */
  fitsCache(id, length2) {
    const held = this.ads.get(id);
    if (held === void 0) {
      return this.ads.size < this.adCacheMaxEntries && this.cachedBytes + length2 <= this.adCacheMaxBytes;
    }
    return this.cachedBytes - held.stored["adBytes"].length + length2 <= this.adCacheMaxBytes;
  }
  /** Drops the cached advertisements whose TTL has passed. */
  evictExpiredAds() {
    const now = this.now();
    for (const [id, entry2] of this.ads) {
      if (entry2.expires <= now) {
        this.ads.delete(id);
        this.cachedBytes -= entry2.stored["adBytes"].length;
      }
    }
  }
  /**
   * Whether this peer and every member it knows read the AppCard level (SPEC §6.1a.2, FR-6): the gate under which
   * it writes a card's origin, formats, an `idp` host, and a spill reference. A member heard before its
   * advertisement arrives counts as level 1.
   */
  appCardGateOpen() {
    if (this.level < APPCARD_LEVEL) {
      return false;
    }
    for (const ad of this.members.values()) {
      if (appCardLevelOf(ad["resourceHints"]?.[APPCARD_HINT]) < APPCARD_LEVEL) {
        return false;
      }
    }
    return true;
  }
  /**
   * The full card of a stub (SPEC §6.1a.5, FR-15): a card without `spill` as it is, and otherwise the stub with its
   * parts document's values in place, read strictly as the card's record. A `size` above {@link spillMaxFetchBytes}
   * fails before any fetch (`spillsOverLimit`); a document of the wrong length, one that does not read as the kind's
   * parts record, or one whose non-empty fields are not exactly `spill.parts` fails (`spillsRefused`, a
   * {@link SpillRefusedError}). A document nobody serves in time fails uncounted. Nothing is struck, and a cached
   * stub stays cached.
   */
  async resolve(card) {
    const spill = card["spill"];
    if (spill === void 0) {
      return card;
    }
    const kind = spillKindOf(card);
    const id = String(card["id"]);
    const size = Number(spill["size"]);
    if (size > this.spillMaxFetchBytes) {
      this.spillsOverLimit += 1;
      throw new Error(`the parts document of ${id} is ${size} bytes, above the fetch bound of ${this.spillMaxFetchBytes}`);
    }
    const store = this.spillStore;
    if (store === null) {
      throw new Error(`no content swarm serves this group, so the stub ${id} stays a stub`);
    }
    let document;
    try {
      document = await store.get(String(spill["root"]), size);
    } catch (e) {
      if (e instanceof SpillRefusedError) {
        this.spillsRefused += 1;
      }
      throw e;
    }
    try {
      if (document.length !== size) {
        throw new SpillRefusedError(`the parts document of ${id} is ${document.length} bytes; the stub states ${size}`);
      }
      const parts = decodeRecord(document, kind === "AppCard" ? APP_CARD_PARTS : AGENT_CARD_PARTS);
      return conform(cardComplete(card, parts), kind === "AppCard" ? APP_CARD : AGENT_CARD);
    } catch (e) {
      this.spillsRefused += 1;
      throw e instanceof SpillRefusedError ? e : new SpillRefusedError(`the parts document of ${id} does not complete its stub`, { cause: e });
    }
  }
  /**
   * Issues one kept card (FR-7, FR-12, FR-13): under a strictly newer `issued` than the last one signed, without the
   * gated fields when the gate is closed, and as a stub when it passes the spill threshold behind an open gate with
   * a spill store that takes its parts document; otherwise inline in full.
   */
  issueCard(id) {
    const kept = this.issuedCards.get(id);
    const open = this.appCardGateOpen();
    kept.open = open;
    const issued = Math.max(parseInstantMillis(kept.full["issued"]), kept.issued + 1);
    kept.issued = issued;
    const current = { ...kept.full, issued: instantIso(issued) };
    const card = kept.adType === "AppCard" ? appCardForView(current, open) : current;
    if (Object.keys(card).length !== Object.keys(current).length) {
      this.appCardsDowngraded += 1;
    }
    const schema2 = kept.adType === "AppCard" ? APP_CARD : AGENT_CARD;
    const size = dumps(conform(card, schema2)).length;
    const parts = size > CARD_SPILL_THRESHOLD_BYTES ? cardSpillParts(card) : [];
    const store = this.spillStore;
    const spills = parts.length > 0 && open && store !== null;
    this.warnCard(kept.adType, card, size, spills);
    let signed = card;
    if (size > CARD_SPILL_THRESHOLD_BYTES) {
      signed = spills ? this.spill(kept.adType, card, parts, store) : card;
      if (signed === card) {
        this.cardsOversizeInline += 1;
      }
    }
    this.sendAd(kept.adType, signed);
  }
  /** The stub of a full card once its parts document is on the swarm, or the card itself when the swarm refuses it. */
  spill(adType, card, parts, store) {
    const partsSchema = adType === "AppCard" ? APP_CARD_PARTS : AGENT_CARD_PARTS;
    const document = dumps(conform(cardParts(card), partsSchema));
    let root;
    try {
      root = store.put(String(card["id"]), document);
    } catch (e) {
      this.onWarning(`the content swarm refused the parts document of ${String(card["id"])}; the card travels inline: ${String(e)}`);
      return card;
    }
    this.holdSpill(root, parseInstantMillis(card["issued"]) + parseDurationMillis(card["ttl"]));
    this.cardsSpilled += 1;
    return cardStub(card, { root, size: document.length, parts });
  }
  /** FR-13: one warning per card id and encoded size past 57,344 bytes, naming the card and saying what happens. */
  warnCard(adType, card, size, spills) {
    const id = String(card["id"]);
    if (size <= CARD_SPILL_WARN_BYTES || this.warnedSizes.get(id) === size) {
      return;
    }
    this.warnedSizes.set(id, size);
    const kind = adType === "AppCard" ? `AppCard (kind ${String(card["kind"])})` : adType;
    const fate = size <= CARD_SPILL_THRESHOLD_BYTES ? "it travels inline until it passes the threshold" : spills ? "it spills its large parts to the content swarm" : "it travels inline, since a member is below the AppCard level, no content swarm serves the group, or no field of its spill set holds anything";
    this.onWarning(`${kind} ${id} encodes to ${size} bytes, past the ${CARD_SPILL_WARN_BYTES}-byte warning and ${size <= CARD_SPILL_THRESHOLD_BYTES ? "within" : "past"} the ${CARD_SPILL_THRESHOLD_BYTES}-byte spill threshold; ${fate}`);
  }
  /** Keeps a parts document served until the last card that names it expires. */
  holdSpill(root, until) {
    this.spillHolds.set(root, Math.max(this.spillHolds.get(root) ?? 0, until));
    this.spillSweep ??= this.every(SPILL_SWEEP_MILLIS, () => this.sweepSpills());
  }
  /** Releases every parts document whose last naming card has expired. */
  sweepSpills() {
    const now = this.now();
    for (const [root, until] of [...this.spillHolds]) {
      if (now >= until) {
        this.spillHolds.delete(root);
        this.spillStore?.release(root);
      }
    }
    if (this.spillHolds.size === 0) {
      this.spillSweep?.stop();
      this.spillSweep = null;
    }
  }
  /** Forgets the kept cards whose last issue has expired: this peer issues them no more. */
  pruneIssuedCards() {
    const now = this.now();
    for (const [id, kept] of [...this.issuedCards]) {
      if (kept.issued + parseDurationMillis(kept.full["ttl"]) <= now) {
        this.issuedCards.delete(id);
        this.warnedSizes.delete(id);
      }
    }
  }
  /**
   * A member's AppCard level may have changed (its advertisement arrived or changed, it left, or this peer's own
   * level changed): every kept card last issued under the other gate whose form depends on the gate goes out again at
   * once. A card issued while a member heard only by its frames held the gate closed thus follows when that member's
   * advertisement arrives, whatever the gate of the cards issued since.
   */
  appCardLevelChanged() {
    if (this.issuedCards.size === 0) {
      return;
    }
    const open = this.appCardGateOpen();
    this.pruneIssuedCards();
    for (const [id, kept] of this.issuedCards) {
      if (kept.open === open) {
        continue;
      }
      const schema2 = kept.adType === "AppCard" ? APP_CARD : AGENT_CARD;
      const gated = kept.adType === "AppCard" && Object.keys(appCardForView(kept.full, false)).length !== Object.keys(kept.full).length;
      if (gated || dumps(conform(kept.full, schema2)).length > CARD_SPILL_THRESHOLD_BYTES) {
        this.issueCard(id);
      } else {
        kept.open = open;
      }
    }
  }
  /** The live AgentCards the ads stream carried. */
  cards() {
    const now = this.now();
    return [...this.ads.values()].filter((e) => e.type === "AgentCard" && e.expires > now).map((e) => e.ad);
  }
  /**
   * One capability frame to a member (CapabilityPipes.send): a PIPE_DATA envelope addressed to
   * it. A dial-only peer's seed carries it when `to` is any other member (SPEC §5.4); `via` (the
   * relays the member declared) extends the path past the seed.
   */
  sendPipe(to, capability, payload, via = null) {
    this.sendAddressed("PIPE_DATA", dumps({ capability, payload }), to, via);
  }
  /**
   * The relay an addressed frame to `to` goes through, or null for a direct send: for a peer
   * that only dialed (no accepted links), the seed for everyone but the seed itself.
   */
  relayFor(to) {
    if (this.channel === null || this.inbound.size > 0 || this.seedPeer === null || to === this.seedPeer) {
      return null;
    }
    return this.seedPeer;
  }
  /**
   * Sends an addressed frame directly or, when the seed must carry it, wrapped in a
   * `RELAY_FRAME` to the seed (the one-hop form), extended to a path `[seed, via...]` when
   * `via` names other relays (v0.1.23).
   */
  sendAddressed(kind, body, to, via = null) {
    const relay = this.relayFor(to);
    if (relay === null) {
      this.send(kind, body, to);
      return;
    }
    if (this.warrants !== null) {
      for (const hop of [relay, ...(via ?? []).filter((v) => v !== relay && v !== to)]) {
        if (!this.carrierAllows(kind, body, hop, to)) {
          return;
        }
      }
    }
    const inner = encodeFrame(envelope(this.group, kind, this.identity.peerId, hlcNow(this.identity.peerId, this.now()), body, to), this.identity);
    const path = [relay, ...(via ?? []).filter((v) => v !== relay && v !== to)].slice(0, Math.max(1, this.maxPathHops));
    this.relayedFrames += 1;
    this.send("RELAY_FRAME", path.length > 1 ? relayFrameBody(to, inner, path, 0) : relayFrameBody(to, inner), relay);
    this.noteRelayed(to);
  }
  /**
   * The payload bytes of an entry's record: inline, or resolved from a block (`z`) or a content
   * root (`b`) held here. A reference not yet held starts its transfer and returns null; reads
   * never block on the network (SPEC §7.2). A null payload with no reference is the CBOR null.
   */
  payloadOf(dto) {
    const record = dto["record"] ?? {};
    const payload = record["payload"];
    if (payload instanceof Uint8Array) {
      return payload;
    }
    const ref = record["payloadRef"];
    if (typeof ref !== "string" || ref.length === 0) {
      return new Uint8Array([246]);
    }
    if (ref.startsWith("b")) {
      if (isTreeRoot(ref)) {
        return this.pdt === null ? null : this.pdt.payload(ref);
      }
      if (this.content === null) {
        return null;
      }
      const data = this.content.local(ref);
      if (data === null) {
        this.content.ensure(ref);
      }
      return data;
    }
    const block = this.blocks.get(ref);
    if (block === void 0) {
      this.wantBlock(ref, dto);
    }
    return block ?? null;
  }
  /** Asks the entry's issuing peer (and the seed) for a block, at most once a second. */
  wantBlock(cid, dto = null) {
    const now = this.monotonic();
    if (now - (this.blockAsked.get(cid) ?? Number.NEGATIVE_INFINITY) < 1e3) {
      return;
    }
    this.blockAsked.set(cid, now);
    const targets = [];
    const key = dto?.["issuerPublicKey"];
    if (key instanceof Uint8Array) {
      targets.push(deriveId(key));
    }
    if (this.seedPeer !== null && !targets.includes(this.seedPeer)) {
      targets.push(this.seedPeer);
    }
    for (const target of targets) {
      if (target !== this.identity.peerId) {
        this.sendAddressed("BLOCK_WANT", blockWantBody(cid), target);
      }
    }
  }
  /** Stores a block here and returns its id; served to any member that asks. */
  putBlock(data) {
    const cid = contentId(data);
    this.blocks.set(cid, data);
    return cid;
  }
  /** The members whose advertisement declares the RELAY role (SPEC §5.4). */
  relayMembers() {
    const out = [];
    for (const [id, ad] of this.members) {
      const roles = ad["roles"];
      if (Array.isArray(roles) && roles.some((r) => String(r) === "RELAY") && id !== this.identity.peerId) {
        out.push(id);
      }
    }
    return out;
  }
  /**
   * A capability frame to a member (SRAD srad/agentspaces-js.md JS-W-03): sent directly when the
   * target is reachable, otherwise inside a `RELAY_FRAME` through a reachable RELAY-role member.
   * The inner frame is this peer's fully signed `PIPE_DATA` to the target, so the relay forwards
   * it verbatim and the target verifies the origin. Returns whether a route was found.
   */
  sendPipeOrRelay(to, capability, payload) {
    if (this.reachable.has(to) || this.relayFor(to) !== null) {
      this.sendPipe(to, capability, payload);
      return true;
    }
    const relay = this.relayMembers().find((m) => this.reachable.has(m));
    if (relay === void 0) {
      return false;
    }
    const inner = encodeFrame(envelope(this.group, "PIPE_DATA", this.identity.peerId, hlcNow(this.identity.peerId, this.now()), dumps({ capability, payload }), to), this.identity);
    this.send("RELAY_FRAME", relayFrameBody(to, inner), relay);
    this.noteRelayed(to);
    return true;
  }
  /**
   * The relay offload's observation (SRAD srad/agentspaces-js.md JS-W-11, PeerNode.noteRelayed):
   * per member, the clock stamps of the frames relayed between this peer and it in the last
   * minute, sent through a relay or unwrapped from a `RELAY_FRAME` addressed here. The core only
   * counts and tells; a binding that can open a direct connection (`@agentspaces/webrtc`)
   * subscribes and decides, with its own threshold and backoff. Bounded as a cache, not a cap.
   */
  relayedWith = /* @__PURE__ */ new Map();
  relayedListeners = [];
  /** How many members' relay windows stay remembered; the least recently relayed-with is dropped past it. */
  relayedMemory = 4096;
  /** Registers an observer told, on every frame relayed to or from a member, how many were in the sliding minute. */
  onRelayed(listener) {
    this.relayedListeners.push(listener);
    return this;
  }
  /** The frames relayed between this peer and a member in the last minute, as the offload counts them. */
  relayedWithInLastMinute(member) {
    const times = this.relayedWith.get(member);
    return times === void 0 ? 0 : pruneMinute(times, this.now());
  }
  noteRelayed(member) {
    const now = this.now();
    let times = this.relayedWith.get(member);
    if (times === void 0) {
      times = [];
    } else {
      this.relayedWith.delete(member);
    }
    this.relayedWith.set(member, times);
    pruneMinute(times, now);
    times.push(now);
    while (this.relayedWith.size > this.relayedMemory) {
      const eldest = this.relayedWith.keys().next().value;
      if (eldest === void 0) {
        break;
      }
      this.relayedWith.delete(eldest);
    }
    const count = times.length;
    for (const listener of this.relayedListeners) {
      try {
        listener(member, count);
      } catch {
      }
    }
  }
  /**
   * A `peers` stream item (PeerNode.SignedPeerAd): kept under its issuer when it and its
   * PeerAdvertisement read strictly (HLC round six, 2026-11-08, F3) and its signature verifies.
   */
  acceptPeerAd(payload) {
    try {
      const signed = readRecord(payload, SIGNED_PEER_AD);
      if (signed === null) {
        return;
      }
      const adBytes = signed["adBytes"];
      const key = signed["publicKey"];
      if (key.length !== 32 || !Identity.verify(key, adBytes, signed["signature"])) {
        return;
      }
      const ad = readRecord(adBytes, PEER_ADVERTISEMENT);
      if (ad !== null && ad["issuer"] === deriveId(key) && ad["issuer"] !== this.identity.peerId) {
        const issuer = String(ad["issuer"]);
        const previous = this.members.get(issuer);
        if (previous !== void 0 && previous["issued"] !== void 0 && parseInstantMillis(previous["issued"]) > parseInstantMillis(ad["issued"])) {
          return;
        }
        this.members.set(issuer, ad);
        this.heldPeerAds.set(issuer, payload);
        this.appCardLevelChanged();
        const hints = ad["resourceHints"] ?? {};
        if (this.channelAuth === "session" && hints[SESSION_HINT] === "1") {
          this.sessionPeers.add(String(ad["issuer"]));
        } else {
          this.sessionPeers.delete(String(ad["issuer"]));
        }
        this.noteReplicationHints(issuer, hints);
        this.warrants?.onHints(issuer, hints);
      }
    } catch {
    }
  }
  /**
   * Called after a state folds, for spaces and watches: the merged state, and the state this replica held
   * before, when it held one (core cancel events, 2026-11-09: a space raises EXPIRED for a withdrawal of an
   * entry that was present).
   */
  onState = null;
  /** Takes waiting for the next fold (JS-V-02): woken by a state or a claim, or by their own deadline. */
  foldWaiters = /* @__PURE__ */ new Set();
  /** When the last anti-entropy pull of each space went out, so a waiting take pulls at most once per settle window. */
  lastPullMillis = /* @__PURE__ */ new Map();
  /** Resolves on the next fold (a state or a claim) or after `maxMillis`, whichever comes first. */
  awaitFold(maxMillis) {
    return this.foldOrTimeout(maxMillis);
  }
  /**
   * Resolves after exactly `millis` on this peer's timers, whatever folds meanwhile: the take's settle
   * window, which a fold must never shorten.
   */
  settle(millis) {
    return new Promise((resolve) => {
      this.timers.setTimeout(resolve, Math.max(0, millis));
    });
  }
  /** Resolves on the next fold or after `maxMillis`, whichever comes first. */
  foldOrTimeout(maxMillis) {
    return new Promise((resolve) => {
      const timer = this.timers.setTimeout(() => {
        this.foldWaiters.delete(wake);
        resolve();
      }, Math.max(0, maxMillis));
      const wake = () => {
        this.timers.clearTimeout(timer);
        this.foldWaiters.delete(wake);
        resolve();
      };
      this.foldWaiters.add(wake);
    });
  }
  wakeFoldWaiters() {
    for (const wake of [...this.foldWaiters]) {
      wake();
    }
  }
  /** Pulls a space unless it was pulled within `settleMillis` (JS-Q-PRF-01: one DIGEST per settle window). */
  pullSpacePaced(space, settleMillis) {
    const now = this.monotonic();
    if (now - (this.lastPullMillis.get(space) ?? -Infinity) >= settleMillis) {
      this.lastPullMillis.set(space, now);
      this.pullSpace(space);
    }
  }
  /** Called after a claim folds (the merged signed claim). */
  onClaim = null;
  /** Called with the entry ids a tombstone collection dropped, so spaces forget what they judged of them. */
  onCollected = null;
  /**
   * Installs a claim the ordered log committed (OrderedTakes.onCommand, SPEC §7.4 ORDERED):
   * exactly as the holder signed it, through the same verification gossip gets, and then
   * gossips it on the space's stream so members outside the log learn it. Returns whether the
   * claim is now the one held for the entry.
   */
  applyCommittedClaim(space, entryId, signed) {
    this.foldClaim(entryId, signed, true);
    const held = this.claims.get(entryId);
    if (held === void 0 || !equals(dumps(held["claim"] ?? {}), dumps(signed["claim"] ?? {}))) {
      return false;
    }
    this.send("RUMOR", rumorBody(`space:${space}`, `c:${entryId}:${this.now()}`, this.rumorHops, claimDelta(entryId, held)));
    return true;
  }
  /**
   * Joins a space by name: its rumors and anti-entropy answers fold here from now on. Pulling,
   * writing, and opening a Space join it; this peer relays a rumor of a space it has not joined
   * without decoding it (HLC round five, 2026-11-08).
   */
  joinSpace(space) {
    if (this.warrants !== null && !this.joinedSpaces.has(space)) {
      const refused = this.warrants.refusesAttach(this.identity.peerId, space, this.now());
      if (refused !== null) {
        throw new SpaceAdmissionError(refused, space, this.identity.agent(PEER_ASKS));
      }
    }
    this.joinedSpaces.add(space);
  }
  /**
   * Collects tombstones (SPEC §7.3, ReplicatedSpace's sweep): drops every entry past its collection
   * horizon, with its claim and any block or bulk payload no remaining entry names, and tells
   * `onCollected`. HLC round five, 2026-11-08: without it the replica held every entry ever written,
   * and each sweep, digest, and read grew with them. HLC round six, 2026-11-08: a collected entry's
   * bulk payload is released through the content seam (R9, Java's LB-E-04), and a claim on an entry
   * this replica collected or never held goes once its expiry passes, so the claim map stays bounded
   * (R10). Returns the collected entry ids.
   */
  collectTombstones() {
    const now = this.now();
    for (const [entryId, signed] of this.claims) {
      if (!this.states.has(entryId) && Number(signed["claim"]["expiresAtMillis"]) <= now) {
        this.claims.delete(entryId);
      }
    }
    this.forgetAcknowledgements(now);
    this.judgeHorizons(now);
    const collected = [];
    for (const [entryId, dto] of this.states) {
      if (this.collectableHere(dto, now)) {
        collected.push(entryId);
      }
    }
    if (collected.length === 0) {
      return collected;
    }
    const released = /* @__PURE__ */ new Set();
    for (const entryId of collected) {
      const record = this.states.get(entryId)["record"];
      const ref = record?.["payloadRef"];
      if (typeof ref === "string" && (this.blocks.has(ref) || this.isBulk(ref))) {
        released.add(ref);
      }
      if (this.warrants !== null) {
        const space = this.spaceNameOfId(record?.["spaceId"]);
        if (space !== null) {
          this.unbindPayload(ref, `space:${space}`);
        }
        this.writerStates.delete(entryId);
        this.dropAcked.delete(entryId);
      }
      this.states.delete(entryId);
      this.claims.delete(entryId);
      this.forgetSettleLines(entryId);
    }
    if (released.size > 0) {
      for (const dto of this.states.values()) {
        released.delete(String(dto["record"]?.["payloadRef"]));
      }
      for (const ref of released) {
        if (this.isBulk(ref)) {
          this.content.unpin(ref);
        } else {
          this.blocks.delete(ref);
          this.blockAsked.delete(ref);
        }
      }
    }
    this.onCollected?.(collected);
    return collected;
  }
  /**
   * Brings the tombstone collection forward to the wall instant `wallMillis` (SPEC v0.1.36 §9.5: the space sweep runs
   * when the earliest lapse falls due, not on a fixed 1 s ticker as before), registering it on the loop the first time.
   */
  collectBy(wallMillis) {
    if (!Number.isFinite(wallMillis)) {
      wallMillis = this.now();
    }
    const loop = this.loop;
    if (!this.collector) {
      this.collector = true;
      loop.add(COLLECT_TASK, (nowMono) => {
        this.collectTombstones();
        const next2 = this.nextCollection();
        return next2 === null ? null : nowMono + Math.max(0, next2 - this.now());
      }, null);
    }
    const at = loop.now() + Math.max(0, wallMillis - this.now());
    const current = loop.dueOf(COLLECT_TASK);
    if (current === null || at < current) {
      loop.reschedule(COLLECT_TASK, at);
    }
  }
  /** Asks the collection to judge again soon (the view or its hints changed), when it runs at all. */
  wakeCollector() {
    if (this.collector && this.dueLoop !== null && !this.dueLoop.isStopped) {
      this.collectBy(this.now() + COLLECT_PERIOD_MILLIS);
    }
  }
  /** The earliest wall instant the collection has anything to do: a horizon, a claim's lapse, a forgotten line. */
  nextCollection() {
    const now = this.now();
    let next2 = Number.POSITIVE_INFINITY;
    const due = (at) => {
      next2 = Math.min(next2, at > now ? at : now + COLLECT_PERIOD_MILLIS);
    };
    for (const [entryId, signed] of this.claims) {
      if (!this.states.has(entryId)) {
        due(claimNumber(signed["claim"]["expiresAtMillis"]));
      }
    }
    for (const at of this.ackForgetAt.values()) {
      due(at);
    }
    for (const dto of this.states.values()) {
      for (const at of this.horizonsOf(dto)) {
        due(at);
      }
    }
    for (const space of this.joinedSpaces) {
      const spaceId = wireSpaceId(this.group, space);
      const at = this.horizonModes.get(spaceId)?.nextJudgement(now, this.viewHinted(now), this.roundMillis(), this.longestLease.get(spaceId) ?? 0);
      if (at !== void 0 && at !== null) {
        due(at);
      }
    }
    return Number.isFinite(next2) ? next2 : null;
  }
  /**
   * The instants a state could become collectable, under each rule (the rule in force moves with the view; running
   * early is safe, the run judges again). A present entry never before its own lapse.
   */
  horizonsOf(dto) {
    const kind = horizonKindOf(dto);
    const expiry = leaseExpiryOf(dto);
    const maxLease = this.longestLeaseOf(dto);
    const legacy = collectionHorizon(kind, expiry, maxLease, "legacy");
    if (kind === "present") {
      return [Math.max(legacy, expiry)];
    }
    if (kind !== "withdrawn") {
      return [legacy];
    }
    const spaceId = String(dto["record"]?.["spaceId"]);
    if (this.horizonModes.get(spaceId)?.mode !== "PER_ENTRY") {
      return [legacy];
    }
    const adds = dto["adds"] ?? [];
    if (adds.length === 0) {
      return [legacy];
    }
    let vouchAt = Number.NEGATIVE_INFINITY;
    for (const dot of adds) {
      const writer = String(dot["replica"] ?? "");
      if (writer === this.identity.peerId) {
        continue;
      }
      const since = this.hintedSince.get(writer);
      vouchAt = Math.max(vouchAt, since === void 0 || !this.members.has(writer) ? Number.POSITIVE_INFINITY : since + Math.max(0, maxLease) + LAPSED_GRACE_MILLIS);
    }
    const perEntry = collectionHorizon(kind, expiry, maxLease, "per-entry");
    return [Math.min(legacy, Math.max(perEntry, vouchAt))];
  }
  /** The earliest of {@link horizonsOf}. */
  horizonOf(dto) {
    return Math.min(...this.horizonsOf(dto));
  }
  /** Whether `ref` names a payload the content seam holds: a `b` root that is no persistent tree. */
  isBulk(ref) {
    return this.content !== null && ref.startsWith("b") && !isTreeRoot(ref);
  }
  /** The longest lease observed in the space of `dto`, the horizon's measure (SPEC §7.3). */
  longestLeaseOf(dto) {
    return this.longestLease.get(String(dto["record"]?.["spaceId"])) ?? 0;
  }
  /**
   * Records the lease `dto` grants, from its lease stamp to its expiry, as the longest of its space
   * when it is (SPEC §7.3, HLC round five, 2026-11-08), capped at MAX_TRACKED_LEASE_MILLIS; a
   * non-positive lease records nothing.
   */
  observeLease(dto) {
    this.observeGrant(String(dto["record"]["spaceId"]), leaseExpiryOf(dto) - hlcPhysical(dto["leaseStamp"]));
  }
  /**
   * Records the hold a claim this replica merges grants, from its stamp to its expiry, as Java's
   * ReplicatedSpace observes every claim it merges and every take it makes (SPEC §7.3, HLC round
   * five, 2026-11-08): a space of short writes and long holds keeps its tombstones two holds.
   */
  observeClaimLease(signed) {
    const claim = signed["claim"];
    this.observeGrant(String(claim["spaceId"]), Number(claim["expiresAtMillis"]) - hlcPhysical(claim["stamp"]));
  }
  /** Raises the longest lease of `spaceId` to `grantedMillis`, capped at MAX_TRACKED_LEASE_MILLIS. */
  observeGrant(spaceId, grantedMillis) {
    const granted = Math.min(grantedMillis, MAX_TRACKED_LEASE_MILLIS);
    if (granted > (this.longestLease.get(spaceId) ?? 0)) {
      this.longestLease.set(spaceId, granted);
    }
  }
  /**
   * Anti-entropy pull (spec §5.3): offer an empty digest. The revocation
   * streams ride along: a partner answers only the streams a digest names, so
   * a late joiner learns the group's revocations here.
   */
  pullSpace(space) {
    this.joinSpace(space);
    this.pulledSpaces.add(space);
    if (!this.hasLink()) {
      this.unsentPulls.add(space);
    }
    const digests = { [`space:${space}`]: utf8(this.acknowledgedLines(space)), ...revocationDigests() };
    const seed = this.seedPeer;
    const budgeted = seed !== null && this.audits(seed);
    if (budgeted) {
      this.expectPull(seed);
      this.awaitBudgetedPull(seed);
    }
    if (this.warrants !== null) {
      this.pullGated(space, budgeted);
      return;
    }
    if (budgeted) {
      this.send("DIGEST", digestRecord({ digests, budget: this.trieAudit.budget }), null, "dial");
      return;
    }
    this.send("DIGEST", digestBody(digests), null, "dial");
  }
  /**
   * {@link pullSpace} in a warranted group (D29): each destination gets the space as it is served to it, the whole-space
   * pull toward a reader, the acknowledgements of its own entries toward a drop box this peer collects from, and nothing
   * of the space otherwise (a drop box offers its stream in nothing it opens).
   */
  pullGated(space, budgeted) {
    const stream = `space:${space}`;
    const bodyFor = (peer) => {
      const served = this.servingTo(stream, peer);
      const digests = { ...revocationDigests() };
      if (served === "FULL") {
        digests[stream] = utf8(this.acknowledgedLines(space));
      } else if (served === "COLLECT" && peer !== null) {
        digests[stream] = this.acknowledgementsFor(space, peer);
      }
      return budgeted ? digestRecord({ digests, budget: this.trieAudit.budget }) : digestBody(digests);
    };
    if (this.channel !== null) {
      this.sendOn(null, "DIGEST", bodyFor(this.peerOfLink(null)), this.session?.confirmed ? this.session.remote : null);
      return;
    }
    for (const link of this.inbound.values()) {
      this.sendOn(link, "DIGEST", bodyFor(this.peerOfLink(link)), link.session?.confirmed ? link.session.remote : null);
    }
  }
  /**
   * Anti-entropy pull of the membership view (SPEC §5.2, v0.1.17: the view is reconcilable
   * state, the `view` stream): the digest names the members this peer holds, and the partner
   * answers with the signed advertisements it lacks, so a late joiner behind a seed learns the
   * members whose introductions it never saw.
   */
  pullView() {
    this.pulledView = true;
    this.send("DIGEST", digestBody({ view: this.viewDigest() }), null, "dial");
  }
  pulledView = false;
  /** `PeerNode.ViewState.digest`: one line per member held, this peer included. */
  viewDigest() {
    const ids = [...this.heldPeerAds.keys(), this.identity.peerId].sort((a, b) => a < b ? -1 : a > b ? 1 : 0);
    return utf8(ids.map((id) => `${id}
`).join(""));
  }
  /** `PeerNode.ViewState.deltaFor`: the signed advertisements the remote digest does not name, this peer's own included. */
  viewDeltaFor(remoteDigest) {
    const remote = parseDigestLines(remoteDigest);
    const missing = [];
    for (const [id, payload] of this.heldPeerAds) {
      if (!remote.has(id)) {
        missing.push(payload);
      }
    }
    if (!remote.has(this.identity.peerId)) {
      missing.push(signedPeerAd(this.selfAd(), this.identity));
    }
    return missing.length === 0 ? new Uint8Array() : dumps(missing);
  }
  /**
   * Anti-entropy pull of the revocation streams alone (SPEC §5.6): sent once
   * on joining, so revocations issued before this peer arrived apply from its
   * first merge.
   */
  pullRevocations() {
    this.pulledView = true;
    this.send("DIGEST", digestBody({ ...revocationDigests(), view: this.viewDigest() }), null, "dial");
  }
  /** Returns decoded values of known live entries of one schema type. */
  find(typeName) {
    const results = [];
    const reader = this.warrants === null ? null : this.identity.agent(PEER_ASKS);
    for (const dto of this.states.values()) {
      const record = dto["record"];
      if (reader !== null && record !== void 0) {
        const space = this.spaceNameOfId(record["spaceId"]);
        if (space === null || !this.readsEntry(reader, space, dto)) {
          continue;
        }
      }
      if (record && record["type"] === typeName && present(dto)) {
        const read = applicationValue(this.payloadOf(dto));
        if (read !== null) {
          results.push(read.value);
        }
      }
    }
    return results;
  }
  /**
   * Takes one entry under LEASE_RACE (spec §7.4): publish a signed claim,
   * wait one settle window, and win when the lattice still says so.
   *
   * The claim must still be live when the take is judged, which in a quiet
   * space is after the whole settle window and a follow-up wait of up to
   * min(settleMillis, 300) ms, so `leaseMillis` must exceed
   * `takeJudgedWithinMillis(settleMillis)` (900 ms for the default 600 ms
   * window). A take whose lease cannot outlast that throws a RangeError
   * rather than racing for nothing until its timeout. Leave a margin above
   * the bound: a busy event loop fires the timers late.
   */
  async takeEntry(space, typeName, agentName = "ts-worker", leaseMillis = 6e4, settleMillis = 600, timeoutMillis = 15e3, agent = null, exactEntryId = null, matches = null, bid = 0) {
    const judgedWithin = takeJudgedWithinMillis(settleMillis);
    if (!(leaseMillis > judgedWithin)) {
      throw new RangeError(`a take lease of ${leaseMillis} ms cannot outlast its settle window of ${settleMillis} ms and follow-up wait of ${takeFollowUpMillis(settleMillis)} ms: the claim would lapse before the take is judged (the lease must exceed ${judgedWithin} ms)`);
    }
    const holder = agent !== null ? agent.agentId : this.identity.agent(agentName);
    if (this.revocations.refuses(holder, agent?.publicRaw ?? null, null)) {
      return null;
    }
    if (this.warrants !== null && !this.warrants.admits(holder, "TAKE", space)) {
      throw new SpaceAdmissionError(`agent ${holder} is not admitted to take on space '${space}' (${this.warrants.explainEntry(holder, "TAKE", space, null)})`, space, holder);
    }
    const deadline = this.monotonic() + timeoutMillis;
    while (this.monotonic() < deadline) {
      this.pullSpacePaced(space, settleMillis);
      await this.foldOrTimeout(Math.min(settleMillis, deadline - this.monotonic()));
      const now = this.now();
      for (const [entryId, dto] of this.states) {
        const record = dto["record"];
        if (!record || record["type"] !== typeName || !present(dto) || record["group"] !== void 0 && record["group"] !== this.group || record["spaceId"] !== wireSpaceId(this.group, space) || exactEntryId !== null && entryId !== exactEntryId) {
          continue;
        }
        if (leaseExpiryOf(dto) <= now) {
          continue;
        }
        const current = this.claims.get(entryId)?.["claim"];
        if (current && Number(current["expiresAtMillis"]) > now) {
          continue;
        }
        if (this.warrants !== null && !this.warrants.admitsEntry(holder, "TAKE", space, this.factsOf(dto))) {
          continue;
        }
        if (this.warrants !== null && !this.readsEntry(holder, space, dto)) {
          continue;
        }
        const read = applicationValue(this.payloadOf(dto));
        if (read === null) {
          continue;
        }
        const payload = read.value;
        if (matches !== null && !matches(payload ?? {}, record["tags"] ?? {})) {
          continue;
        }
        const price = typeof bid === "function" ? bid(payload ?? {}) : bid;
        const epoch = current ? Number(current["epoch"]) + 1 : 1;
        const claim = takeClaim(entryId, String(record["spaceId"]), epoch, hlcNow(holder, now), holder, price, now + leaseMillis);
        const signed = signedClaim(claim, this.identity, agent);
        this.observeClaimLease(signed);
        this.mergeHeldClaim(entryId, signed);
        this.send("RUMOR", rumorBody(`space:${space}`, `c:${entryId}:${claim["stamp"]}`, 6, claimDelta(entryId, signed)));
        await this.settle(settleMillis);
        this.pullSpacePaced(space, settleMillis);
        await this.foldOrTimeout(takeFollowUpMillis(settleMillis));
        const winner = this.claims.get(entryId)?.["claim"];
        if (winner && winner["holder"] === holder && Number(winner["epoch"]) === epoch && winner["stamp"] === claim["stamp"] && Number(winner["expiresAtMillis"]) > this.now() && present(this.states.get(entryId) ?? {}) && !this.revocations.refuses(holder, agent?.publicRaw ?? null, null)) {
          if (this.outbidCompletions.get(entryId) === epoch) {
            try {
              this.acknowledgeDisplacedCompletion(space, entryId, agent);
            } catch {
            }
            continue;
          }
          this.outbidCompletions.delete(entryId);
          this.onClaim?.(entryId, this.claims.get(entryId));
          return entryId;
        }
      }
    }
    return null;
  }
  /**
   * Completes a held entry: publish its state with completed set (monotone),
   * re-signed with our (holder) key and carrying our winning claim, so honest
   * replicas can authenticate the completion (SPEC §11a).
   */
  completeEntry(space, entryId, agent = null) {
    this.requireHeld(space, entryId, agent);
    if (this.warrants !== null) {
      const holder = agent?.agentId ?? String(this.claims.get(entryId)["claim"]["holder"]);
      this.requireEntryAdmitted(holder, "complete", "TAKE", space, this.factsOf(this.states.get(entryId)));
    }
    const heldEpoch = claimNumber(this.claims.get(entryId)["claim"]["epoch"]);
    if (this.outbidCompletions.get(entryId) === heldEpoch) {
      this.outbidCompletions.delete(entryId);
      this.displacedAcknowledged += 1;
    } else {
      this.completedHere.set(entryId, { epoch: heldEpoch, space });
      capLines(this.completedHere);
    }
    const previous = this.states.get(entryId);
    const dto = signState({ ...previous, completed: true }, this.identity, agent, this.now());
    this.states.set(entryId, dto);
    this.onState?.(dto, previous);
    const proof = this.claims.get(entryId) ?? null;
    this.send("RUMOR", rumorBody(`space:${space}`, `d:${entryId}`, 6, dumps({ state: dto, claimEntry: proof ? entryId : null, claim: proof })));
  }
  /** Checks the exact current live claim before an application emits a result. */
  requireHeld(space, entryId, agent = null) {
    const state = this.states.get(entryId), record = state?.["record"];
    const claim = this.claims.get(entryId)?.["claim"];
    const holder = agent?.agentId ?? claim?.["holder"];
    const signed = this.claims.get(entryId);
    const localPeerHolder = agent !== null || typeof holder === "string" && holder.startsWith(this.identity.peerId + "/") && signed?.["holderCertificate"] == null && signed?.["holderKey"] instanceof Uint8Array && equals(signed["holderKey"], this.identity.publicRaw);
    if (!record || record["group"] !== void 0 && record["group"] !== this.group || record["spaceId"] !== wireSpaceId(this.group, space) || !localPeerHolder || !present(state ?? {}) || !claim || claim["entryId"] !== entryId || claim["spaceId"] !== record["spaceId"] || claim["holder"] !== holder || !Number.isFinite(Number(claim["expiresAtMillis"])) || Number(claim["expiresAtMillis"]) <= this.now() || Number((state?.["leaseValue"] ?? record["lease"])?.["expiresAtMillis"]) <= this.now() || this.revocations.refuses(holder, agent?.publicRaw ?? null, null)) {
      throw new Error("Current exact live claim required");
    }
  }
  /**
   * Extends a held claim to at least `leaseMillis` from now, never shorter (SPEC §7.2 renewal, v0.1.35).
   * The renewal is the same take, so it keeps the claim's epoch, stamp and bid and moves only the expiry,
   * as Java's TakenEntry.renew does; the lattice prefers the later expiry of two otherwise equal claims.
   */
  renewClaim(space, entryId, leaseMillis, agent = null) {
    if (!Number.isFinite(leaseMillis) || leaseMillis <= 0)
      throw new Error("Positive lease required");
    this.requireHeld(space, entryId, agent);
    const previous = this.claims.get(entryId)["claim"];
    const holder = agent?.agentId ?? String(previous["holder"]);
    const now = this.now();
    const current = Number(previous["expiresAtMillis"]);
    const expiry = Math.max(current, now + leaseMillis);
    if (expiry === current) {
      return;
    }
    const claim = takeClaim(entryId, String(previous["spaceId"]), claimNumber(previous["epoch"]), String(previous["stamp"]), holder, claimNumber(previous["bid"]), expiry);
    const signed = signedClaim(claim, this.identity, agent);
    this.observeClaimLease(signed);
    this.claims.set(entryId, mergeClaims(this.claims.get(entryId), signed));
    this.send("RUMOR", rumorBody(`space:${space}`, `c:${entryId}:renew:${now}`, 6, claimDelta(entryId, signed)));
  }
  /** Snapshot contains signed public material only. Restore re-verifies every entry. */
  exportSnapshot() {
    return { group: this.group, states: [...this.states].map(([id, dto]) => this.signedStateOf(id, dto)), claims: Object.fromEntries(this.claims), revocations: this.revocations.exportSigned() };
  }
  restoreSnapshot(snapshot) {
    if (snapshot["group"] !== this.group)
      throw new Error("Snapshot group mismatch");
    this.revocations.restoreSigned(snapshot["revocations"] ?? {}, this.now());
    for (const [id, held] of Object.entries(snapshot["claims"] ?? {})) {
      const claim = conformed(held, SIGNED_CLAIM);
      if (claim === null) {
        this.deltasUndecodable += 1;
        continue;
      }
      this.foldClaim(id, claim);
    }
    let states = snapshot["states"] ?? [];
    if (this.warrants !== null) {
      const warrantsId = wireSpaceId(this.group, SPACE);
      const inWarrants = (held) => (held?.["record"] ?? {})["spaceId"] === warrantsId;
      states = [...states.filter(inWarrants), ...states.filter((held) => !inWarrants(held))];
    }
    for (const held of states) {
      const dto = conformed(held, ENTRY_STATE);
      if (dto === null) {
        this.deltasUndecodable += 1;
        continue;
      }
      if (dto["record"] !== void 0)
        this.fold(dto);
    }
  }
  /**
   * Cancels an entry this peer (or `agent`) wrote, as `EntryHandle.cancel` does in Java: a state whose
   * `removes` cover its `adds`, signed by the issuer, so every replica drops the entry. Reads, finds,
   * takes, and watches here skip it at once, and the replica keeps its tombstone until the collection
   * horizon (SPEC §7.3, HLC round five, 2026-11-08). Watches here hear EXPIRED at once, and every other
   * member's when the withdrawal folds there (core cancel events, 2026-11-09). An entry this replica holds
   * completed or withdrawn stays as it is and nothing goes out, as Java's `EntryHandle.cancel` leaves it: an
   * issuer's signature over a completed state verifies nowhere (SPEC §11a.4).
   */
  cancelEntry(space, entryId, agent = null) {
    const previous = this.states.get(entryId);
    if (previous === void 0) {
      throw new Error(`${entryId} is not held here`);
    }
    const record = previous["record"];
    const issuer = String(record["issuer"]);
    if (agent !== null && agent.agentId !== issuer) {
      throw new Error(`${entryId} was written by ${issuer}, not ${agent.agentId}`);
    }
    if (agent === null && !issuer.startsWith(this.identity.peerId + "/")) {
      throw new Error(`${entryId} was written by ${issuer}, not by this peer`);
    }
    if (!present(previous)) {
      return;
    }
    const now = this.now();
    const dto = signState({ ...previous, removes: unionDots(previous["removes"], previous["adds"]) }, this.identity, agent, now);
    this.states.set(entryId, dto);
    this.onState?.(dto, previous);
    this.send("RUMOR", rumorBody(`space:${space}`, `x:${entryId}:${now}`, 6, dumps({ state: dto, claimEntry: null, claim: null })));
  }
  /**
   * Renews this peer's write of an entry (SPEC §7.2, v0.1.35, normative): the write lease runs to at least
   * `leaseMillis` from now and never shortens, `expiry = max(current, now + leaseMillis)`, so the issuer's last lease
   * is the largest any copy carries, which the collection horizons of §7.3 rely on. Three conditions guard it, each
   * refused here with nothing sent: only the issuer renews (`agent` must be the record's issuer, and without one the
   * issuer must be one of this peer's agent names), the entry is held present (neither completed nor withdrawn), and
   * its write lease has not lapsed here. A renewal the rule leaves unchanged sends nothing. A caller that wants an entry
   * gone sooner cancels it; one that wants a shorter lease cancels and writes again.
   */
  renewEntry(space, entryId, leaseMillis = 6e5, agent = null) {
    const previous = this.states.get(entryId);
    if (previous === void 0) {
      throw new Error(`${entryId} is not held here`);
    }
    const record = previous["record"];
    const issuer = String(record["issuer"]);
    if (agent !== null && agent.agentId !== issuer) {
      throw new Error(`${entryId} was written by ${issuer}, not ${agent.agentId}`);
    }
    if (agent === null && !issuer.startsWith(this.identity.peerId + "/")) {
      throw new Error(`${entryId} was written by ${issuer}, not by this peer`);
    }
    if (!Number.isFinite(leaseMillis) || leaseMillis < 0) {
      throw new RangeError(`a renewal extends by a non-negative lease, not ${leaseMillis}`);
    }
    const now = this.now();
    if (!present(previous)) {
      throw new Error(`${entryId} is no longer present here (completed or withdrawn), so it cannot be renewed`);
    }
    const current = leaseExpiryOf(previous);
    if (current <= now) {
      throw new Error(`the write lease of ${entryId} lapsed, so it cannot be renewed`);
    }
    if (now + leaseMillis < current) {
      this.renewShortenings += 1;
    }
    const expiry = Math.max(current, now + leaseMillis);
    if (expiry === current) {
      return;
    }
    const dto = signState({
      ...previous,
      leaseStamp: hlcNow(issuer, now),
      leaseValue: { holder: issuer, expiresAtMillis: expiry, kind: "WRITE" }
    }, this.identity, agent, now);
    this.observeLease(dto);
    this.states.set(entryId, dto);
    this.send("RUMOR", rumorBody(`space:${space}`, `r:${entryId}:${now}`, 6, dumps({ state: dto, claimEntry: null, claim: null })));
  }
  // ------------------------------------------------------------------ internals
  /**
   * Opens a channel to one seed. The channel becomes this peer's link only once {@link adopt}ed: a refused dial ends
   * too, and that end must not start a second reconnect chain.
   */
  async openSeed(seed) {
    const dialer = this.dialers.get(schemeOf(seed));
    if (dialer === void 0) {
      throw new Error(`no dialer for ${schemeOf(seed)}`);
    }
    return dialer.dial(seed, { identity: this.identity });
  }
  /** Makes an opened channel to `seed` this peer's dialed link. */
  adopt(channel, seed) {
    this.channel = channel;
    this.session = null;
    this.linkSince = this.monotonic();
    this.dialedSeed = seedUrl(seed);
    const attested = channel.attestedPeer();
    if (attested !== null && attested !== this.identity.peerId) {
      this.adoptSeedPeer(attested);
    } else if (this.seedPeer !== null && this.seedPeerOn !== this.dialedSeed) {
      this.seedPeer = null;
      this.seedPeerOn = null;
      delete this.resourceHints["relay.via"];
      this.relayViaCleared += 1;
    }
    this.seedHeardAt = this.linkSince;
    this.seedAskedAt = null;
    this.seedVerdictFor = null;
    this.wakeAsked = null;
    channel.onFrame((frame) => {
      if (this.channel === channel) {
        this.seedHeard();
      }
      this.onFrame(frame, null);
    });
    channel.onProgress?.(() => {
      if (this.channel === channel) {
        this.seedProgress += 1;
        this.seedHeard();
      }
    });
    channel.onClose(() => this.onChannelClosed(channel));
    this.loop.add(SEED_LINK_TASK, (now) => this.judgeSeedLink(now), this.seedHeardAt + LINK_QUIET_MILLIS);
    this.loop.add(SELF_AD_TASK, (now) => this.reLeaseSelfAd(now), this.linkSince + SELF_AD_REFRESH_MILLIS);
  }
  /** Self-advertisements re-issued by {@link SELF_AD_TASK}. */
  selfAdRefreshes = 0;
  /** Re-issues the self-advertisement every {@link SELF_AD_REFRESH_MILLIS} while a dialed link holds. */
  reLeaseSelfAd(now) {
    if (this.channel === null || !this.running) {
      return null;
    }
    this.selfAdRefreshes += 1;
    this.introduce();
    return now + SELF_AD_REFRESH_MILLIS;
  }
  /** When a frame was last read off the dialed channel, and when this peer asked a silent one (monotonic; null: not asked). */
  seedHeardAt = 0;
  seedAskedAt = null;
  /** PINGs sent to a silent seed, and dialed links closed because the seed answered none (the dead-seed rule). */
  seedPings = 0;
  linksSilent = 0;
  /**
   * The dead-seed rule (owner decision 1 of 2026-11-23), a task on this peer's loop: a dialed channel silent for
   * {@link LINK_QUIET_MILLIS} is asked with a PING to the seed; one still silent {@link LINK_ANSWER_MILLIS} after the
   * PING is closed, and the close signal fails over to another seed. A run that comes late by more than the answer
   * window (a stalled runtime, whose frames may still wait unread) asks again rather than judge the seed by this
   * peer's own stall. Returns the next deadline; with no dialed channel it waits for the next dial.
   */
  judgeSeedLink(now) {
    const channel = this.channel;
    if (channel === null || !this.running) {
      return null;
    }
    const asked = this.seedAskedAt;
    if (asked === null) {
      const due2 = this.seedHeardAt + LINK_QUIET_MILLIS;
      if (now < due2) {
        return due2;
      }
      this.askSeed(now);
      return now + LINK_ANSWER_MILLIS;
    }
    const due = asked + LINK_ANSWER_MILLIS;
    if (now < due) {
      return due;
    }
    if (now - due > LINK_ANSWER_MILLIS) {
      this.askSeed(now);
      return now + LINK_ANSWER_MILLIS;
    }
    if (this.seedVerdictFor !== asked) {
      this.seedVerdictFor = asked;
      return now + 1;
    }
    this.seedVerdictFor = null;
    this.linksSilent += 1;
    if (asked === this.wakeAsked) {
      this.failoverClosed = channel;
    }
    this.wakeAsked = null;
    this.seedAskedAt = null;
    channel.close();
    return null;
  }
  /** Reads off the dialed link that brought part of a frame and no whole one, each counted as the seed heard. */
  seedProgress = 0;
  /** The seed wrote to the dialed link (a whole frame, or bytes of one still arriving): any ask is answered. */
  seedHeard() {
    this.seedHeardAt = this.monotonic();
    this.seedAskedAt = null;
    this.wakeAsked = null;
  }
  /** The ask whose verdict waits one turn for frames already arrived (see {@link judgeSeedLink}). */
  seedVerdictFor = null;
  /** A PING to the seed on the dialed channel (addressed once the seed is known), which every member answers at once. */
  askSeed(now) {
    this.seedAskedAt = now;
    this.seedPings += 1;
    this.sendOn(null, "PING", pingBody(Math.floor(Math.random() * Number.MAX_SAFE_INTEGER)), this.seedPeer ?? (this.session?.confirmed ? this.session.remote : null));
  }
  /**
   * Sends a frame: addressed, on the link its recipient was heard on (the dialed channel for
   * anyone else); unaddressed, on the dialed channel and, with scope `all`, on every accepted
   * link too, so a host's own rumors reach each connection. An unaddressed frame under a
   * confirmed session is addressed to the session's peer, so it can travel tagged (the Java
   * node addresses its frames too).
   */
  send(kind, body, to = null, scope = "all") {
    if (kind === "RUMOR") {
      this.rememberRumor(body);
    }
    if (to !== null) {
      const link = this.linkFor(to);
      if (link !== null || this.channel !== null) {
        if (link === null && this.warrants !== null && !this.carrierAllows(kind, body, this.peerOfLink(null), to)) {
          return;
        }
        this.sendOn(link, kind, body, to);
      } else {
        const streams = this.warrants === null ? null : this.streamsOfFrame(kind, body);
        let refused = false;
        let sent = false;
        for (const other of this.inbound.values()) {
          const carrier = streams === null ? null : this.peerOfLink(other);
          if (streams !== null && carrier !== to && !this.mayRelay(carrier, streams)) {
            refused = true;
            continue;
          }
          sent = true;
          this.sendOn(other, kind, body, to);
        }
        if (refused && !sent) {
          this.carrierAllows(kind, body, null, to);
        }
      }
      return;
    }
    const pushed = kind === "RUMOR" && this.warrants !== null ? this.rumorStream(body) : null;
    if (this.channel !== null) {
      if (pushed === null || this.pushesTo(pushed, this.peerOfLink(null))) {
        this.sendOn(null, kind, body, this.session?.confirmed ? this.session.remote : null);
      } else {
        this.pushesSkipped += 1;
      }
    }
    if (scope === "all" || this.channel === null) {
      for (const link of this.inbound.values()) {
        if (pushed !== null && !this.pushesTo(pushed, this.peerOfLink(link))) {
          this.pushesSkipped += 1;
          continue;
        }
        this.sendOn(link, kind, body, link.session?.confirmed ? link.session.remote : null);
      }
    }
  }
  /** The stream of a rumor body this peer made, or null when it does not read. */
  rumorStream(body) {
    try {
      const stream = loads(body)["streamId"];
      return typeof stream === "string" ? stream : null;
    } catch {
      return null;
    }
  }
  /** One frame on one link (null: the dialed channel), under that link's session when it has one. */
  sendOn(link, kind, body, to) {
    this.sendEnvelopeOn(link, envelope(this.group, kind, this.identity.peerId, hlcNow(this.identity.peerId, this.now()), body, to));
  }
  sendEnvelope(env) {
    this.sendEnvelopeOn(null, env);
  }
  sendEnvelopeOn(link, env) {
    const session = link === null ? this.session : link.session;
    const channel = link === null ? this.channel : link.channel;
    const key = session?.keyFor(env["to"], String(env["kind"])) ?? null;
    if (key !== null) {
      this.sessionFramesSent += 1;
    }
    const frame = session !== null ? session.encode(env, (e) => encodeFrame(e, this.identity)) : encodeFrame(env, this.identity);
    channel?.send(frame);
  }
  /**
   * Opens this peer's half of a session (PeerNode.maybeSessionHello): once per connection, in
   * session mode, toward a member whose advertisement carries the hint, on a channel the
   * transport could not attest. The hello travels fully signed.
   */
  maybeSessionHello(peer, link) {
    const channel = link === null ? this.channel : link.channel;
    if (this.channelAuth !== "session" || channel === null || !this.sessionPeers.has(peer) || peer === this.identity.peerId || channel.attestedPeer() !== null) {
      return;
    }
    const session = this.sessionOf(link);
    if (session.mayOpen(this.now())) {
      this.sendSessionHello(session, peer, null, link);
    }
  }
  /** The session slot of a link (the dialed channel's for null), created on first use. */
  sessionOf(link) {
    if (link === null) {
      this.session ??= new Session(this.identity.peerId);
      return this.session;
    }
    link.session ??= new Session(this.identity.peerId);
    return link.session;
  }
  /** Sends this peer's half (opening when `echo` is null, answering otherwise), fully signed. */
  sendSessionHello(session, peer, echo, link) {
    session.sent(this.now(), echo !== null);
    const env = envelope(this.group, "SESSION_HELLO", this.identity.peerId, hlcNow(this.identity.peerId, this.now()), session.hello(peer, echo), peer);
    (link === null ? this.channel : link.channel)?.send(encodeFrame(env, this.identity));
  }
  /**
   * Handles a SESSION_HELLO (PeerNode.onSessionHello): the decoder admits it only fully signed;
   * it counts only when it names this peer; a hello older than the age window is ignored and
   * counted; an opening hello is answered with this peer's half echoing the opener's nonce.
   */
  onSessionHello(env, link) {
    const channel = link === null ? this.channel : link.channel;
    if (this.channelAuth !== "session" || channel === null || channel.attestedPeer() !== null) {
      return;
    }
    const hello = parseSessionHello(env["body"] ?? new Uint8Array());
    if (hello === null || hello.remote !== this.identity.peerId) {
      return;
    }
    let physical;
    try {
      physical = hlcPhysical(env["stamp"]);
    } catch {
      return;
    }
    if (this.now() - physical > SESSION_HELLO_MAX_AGE_MILLIS) {
      this.framesStale += 1;
      return;
    }
    const session = this.sessionOf(link);
    const verdict = session.accept(String(env["from"]), hello);
    if (verdict === "answer") {
      this.sendSessionHello(session, String(env["from"]), hello.nonce, link);
    }
  }
  /** One whole frame from a link (the channel did the framing, ASF-014/016); null is the dialed channel. */
  onFrame(frame, link = null) {
    const channel = link === null ? this.channel : link.channel;
    const session = link === null ? this.session : link.session;
    const decoded = decodeFrameDetailed(frame, {
      attestedPeer: channel?.attestedPeer() ?? null,
      session: session?.established() ?? null
    });
    const env = decoded?.env ?? null;
    if (env === null) {
      this.malformedFrames += 1;
    } else if (decoded.auth === "SESSION" && session !== null) {
      session.confirmed = true;
    } else if (decoded.auth === "ATTESTED") {
      this.attestedFrames += 1;
    }
    if (this.accepts(env)) {
      try {
        this.handle(env, link, false, decoded.body);
      } catch {
      }
    }
  }
  /**
   * The reader filter: a verified envelope for our group that is either
   * unaddressed (the bootstrap exception) or addressed to us. An addressed
   * frame is honored only by its intended recipient (ASF-010); a frame for a
   * group we never joined is dropped (SPEC section 9).
   */
  accepts(env) {
    return env !== null && env["group"] === this.group && (env["to"] == null || env["to"] === this.identity.peerId);
  }
  /**
   * A verified frame for this peer; `decoded` is its body read strictly as its kind's record, and a
   * body that does not read makes the frame undecodable (HLC round six, 2026-11-08, F3).
   */
  handle(env, link = null, relayedFrame = false, decoded = decodeBody(env)) {
    if (decoded === null) {
      this.malformedFrames += 1;
      return;
    }
    if (!this.frames.admit(env, this.now())) {
      return;
    }
    let reintroduce = false;
    hlcObserve(this.identity.peerId, env["stamp"], this.now());
    const kind = env["kind"];
    const sender = env["from"];
    let heardRelayed = relayedFrame;
    let carrier = null;
    if (typeof sender === "string" && sender !== this.identity.peerId) {
      if (!this.members.has(sender)) {
        this.members.set(sender, {});
      }
      if (this.wakeSuspects.size > 0) {
        this.heardSuspect(sender);
      }
      const channel = link === null ? this.channel : link.channel;
      const session = link === null ? this.session : link.session;
      const linkPeer = channel?.attestedPeer() ?? (session?.established() !== null && session?.established() !== void 0 ? session.remote : null);
      const relayed = relayedFrame || linkPeer !== null && linkPeer !== void 0 && linkPeer !== sender;
      heardRelayed = relayed;
      carrier = linkPeer ?? null;
      if (!relayed) {
        this.reachable.add(sender);
        (link === null ? this.dialPeers : link.peers).add(sender);
        if (link === null && this.channel !== null && env["to"] === this.identity.peerId && this.seedPeer !== sender) {
          this.adoptSeedPeer(sender);
          reintroduce = true;
        }
      }
      if (kind !== "RUMOR" && kind !== "SESSION_HELLO" && kind !== "CHANNEL_HELLO" && !relayed) {
        this.maybeSessionHello(sender, link);
      }
    }
    if (kind === "SESSION_HELLO") {
      this.onSessionHello(env, link);
    } else if (kind === "RELAY_FRAME") {
      this.onRelayFrame(decoded, link);
    } else if (kind === "DIGEST") {
      this.onDigest(String(sender), decoded, heardRelayed, link);
    } else if (kind === "PING_REQ") {
      this.onPingReq(String(sender), decoded);
    } else if (kind === "ACK") {
      this.onAck(String(sender), decoded);
    } else if (kind === "PIPE_DATA") {
      if (decoded["capability"] === RELAY_SIGNAL_CAPABILITY) {
        const signal = readRecord(decoded["payload"], RELAY_SIGNAL);
        if (signal !== null) {
          this.relaySignals.push(signal);
          this.relaySignals.splice(0, Math.max(0, this.relaySignals.length - 64));
        }
        return;
      }
      const handler = this.pipeHandlers.get(String(decoded["capability"]));
      if (handler !== void 0) {
        handler(String(sender), decoded["payload"]);
      }
    } else if (kind === "PING") {
      const answer = typeof sender === "string" ? (body) => this.answerProbe(body, sender, link, heardRelayed, carrier) : (body) => this.send("ACK", body);
      if (this.auditOn && typeof sender === "string" && (decoded["hashes"] !== void 0 || decoded["root"] !== void 0)) {
        this.onProbeHashes(sender, decoded, answer, this.warrants !== null && this.crossesRelay(sender, heardRelayed));
      } else {
        answer(ackBody(decoded["nonce"]));
      }
    } else if (kind === "GROUP_AD") {
      this.offerGroupAd(env);
    } else if (kind === "RUMOR") {
      const rumor = decoded;
      let forward = true;
      if (STREAMS.includes(String(rumor["streamId"]))) {
        this.revocations.accept(String(rumor["streamId"]), rumor["payload"], this.now());
      } else if (rumor["streamId"] === "peers") {
        this.acceptPeerAd(rumor["payload"]);
      } else if (rumor["streamId"] === "ads") {
        this.acceptAd(readRecord(rumor["payload"], STORED_AD));
      } else if (this.streamHandlers.has(String(rumor["streamId"])) && rumor["payload"] instanceof Uint8Array) {
        forward = this.streamHandlers.get(String(rumor["streamId"]))(String(sender), rumor["payload"]);
      } else if (String(rumor["streamId"] ?? "").startsWith("space:") && this.joinedSpaces.has(String(rumor["streamId"]).substring("space:".length))) {
        const delta = this.decodeDelta(rumor["payload"], SPACE_DELTA);
        if (delta === null) {
          forward = false;
        } else {
          if (isDict(delta["state"])) {
            nameRecordless(delta["state"], rumor["itemId"]);
          }
          this.foldDelta(delta);
        }
      }
      if (forward) {
        this.forwardRumor(rumor, link);
      }
    } else if (kind === "BLOCK_WANT") {
      const data = this.blocks.get(String(decoded["cid"]));
      if (data !== void 0 && (this.warrants === null || typeof sender === "string" && this.servesPayload(sender, String(decoded["cid"])))) {
        this.sendAddressed("BLOCK", blockBody(String(decoded["cid"]), data), String(sender));
      }
    } else if (kind === "BLOCK") {
      const bytes = decoded["bytes"];
      if (this.blockAsked.has(String(decoded["cid"])) && contentId(bytes) === decoded["cid"]) {
        this.blocks.set(String(decoded["cid"]), bytes);
        this.wakeFoldWaiters();
      }
    } else if (kind === "PULL_RESP") {
      const deltas = decoded["deltas"];
      const fetchStream = this.pullRespArrived(String(sender), decoded);
      const awaited = fetchStream === null && this.budgetedPullAnswered(String(sender));
      const received = /* @__PURE__ */ new Set();
      for (const [stream, deltaBytes] of Object.entries(deltas)) {
        if (STREAMS.includes(stream) && deltaBytes.length > 0) {
          for (const signed of readList(deltaBytes, SIGNED_REVOCATION) ?? []) {
            this.revocations.acceptSigned(stream, signed, this.now());
          }
          continue;
        }
        if (stream === "view" && deltaBytes.length > 0) {
          for (const payload of readList(deltaBytes, "bytes") ?? []) {
            this.acceptPeerAd(payload);
          }
          continue;
        }
        if (stream === "ads" && deltaBytes.length > 0) {
          for (const stored of readRecord(deltaBytes, AD_CACHE_DELTA)?.["ads"] ?? []) {
            this.acceptAd(stored);
          }
          continue;
        }
        if (!stream.startsWith("space:") || !this.joinedSpaces.has(stream.substring("space:".length)) || deltaBytes.length === 0) {
          continue;
        }
        const sync = this.decodeDelta(deltaBytes, SYNC_DELTA);
        if (sync === null) {
          continue;
        }
        const claims = sync["claims"] ?? {};
        for (const [entryId, signed] of Object.entries(claims)) {
          this.foldClaim(entryId, signed);
        }
        for (const dto of sync["states"] ?? []) {
          this.fold(dto);
        }
        if (stream === fetchStream) {
          for (const entryId of Object.keys(claims)) {
            received.add(entryId);
          }
          for (const dto of sync["states"] ?? []) {
            const id = dto["record"]?.["entryId"] ?? dto["entryId"];
            if (typeof id === "string") {
              received.add(id);
            }
          }
        }
      }
      this.pullRespSettled(String(sender), decoded, fetchStream, received, awaited);
    } else {
      this.ignoredKinds.set(String(kind), (this.ignoredKinds.get(String(kind)) ?? 0) + 1);
    }
    if (reintroduce) {
      this.introduce();
    }
  }
  // ------------------------------------------------- the serving half (JS-R-04)
  /** The key a rumor is remembered under: its stream and the hash of its payload, as GossipBus keys it. */
  rumorKey(stream, payload) {
    const hash = cryptoPort().sha256(payload);
    return `${stream}\0${[...hash.subarray(0, 16)].map((b) => b.toString(16).padStart(2, "0")).join("")}`;
  }
  /** Remembers a rumor this peer sends, so its echo is not forwarded; the memory is a bounded ring. */
  rememberRumor(body) {
    let rumor;
    try {
      rumor = loads(body);
    } catch {
      return false;
    }
    const payload = rumor["payload"];
    if (!(payload instanceof Uint8Array)) {
      return false;
    }
    return this.remember(this.rumorKey(String(rumor["streamId"] ?? ""), payload));
  }
  /** Adds a key to the rumor memory; false when it was there already. */
  remember(key) {
    if (this.rumorsSeen.has(key)) {
      return false;
    }
    this.rumorsSeen.add(key);
    if (this.rumorsSeen.size > this.rumorMemory) {
      this.rumorsSeen.delete(this.rumorsSeen.values().next().value);
    }
    return true;
  }
  /**
   * Forwards a rumor that arrived on one link to every other link, one hop fewer, the first
   * time it is seen (GossipBus.onRumor with the hop budget clamped to this peer's own, ASF-012).
   * A dial-only peer has one link and forwards nothing.
   */
  forwardRumor(rumor, from) {
    const payload = rumor["payload"];
    if (!(payload instanceof Uint8Array)) {
      return;
    }
    const first = this.remember(this.rumorKey(String(rumor["streamId"] ?? ""), payload));
    const hops = Math.min(this.rumorHops, Number(rumor["hopsRemaining"] ?? 0));
    if (!first || hops <= 1 || this.inbound.size === 0 || this.inbound.size === 1 && from !== null && this.channel === null) {
      return;
    }
    const stream = String(rumor["streamId"]);
    const body = rumorBody(stream, String(rumor["itemId"] ?? ""), hops - 1, payload);
    const gated = this.warrants !== null;
    if (from !== null && this.channel !== null) {
      if (!gated || this.pushesTo(stream, this.peerOfLink(null))) {
        this.sendOn(null, "RUMOR", body, this.session?.confirmed ? this.session.remote : null);
      } else {
        this.pushesSkipped += 1;
      }
    }
    for (const link of this.inbound.values()) {
      if (link !== from) {
        if (gated && !this.pushesTo(stream, this.peerOfLink(link))) {
          this.pushesSkipped += 1;
          continue;
        }
        this.sendOn(link, "RUMOR", body, link.session?.confirmed ? link.session.remote : null);
      }
    }
    this.rumorsForwarded += 1;
  }
  /** The streams this peer serves: the spaces it pulled or wrote, the ads, and the revocations. */
  /**
   * Whether this peer answers a digest of the stream. A space is served once joined (pulled, written, or opened), not
   * only once pulled (owner decision 2 of 2026-11-23): a dial-only peer that wrote to a space it never pulled answers
   * its seed's DIGEST with its own states, so a rumor of its own lost on its only link is repaired by the seed's round.
   * Only the rounds this peer opens ({@link fullDigests}, {@link heldStreams}) stay on the pulled spaces.
   */
  servesStream(stream) {
    return stream === "ads" || stream === "view" || STREAMS.includes(stream) || stream.startsWith("space:") && this.joinedSpaces.has(stream.substring("space:".length));
  }
  /** The entry states of one space (by its SpaceId), as held. */
  statesOf(space) {
    const spaceId = spaceIdLocal(`${this.group}/${space}`);
    const out = /* @__PURE__ */ new Map();
    for (const [entryId, dto] of this.states) {
      if (dto["record"]?.["spaceId"] === spaceId) {
        out.set(entryId, dto);
      }
    }
    return out;
  }
  /**
   * `ReplicatedSpace.digest` for one space: `e:`/`c:` lines in key order. It reads only the states, the claims and
   * the acknowledged lines, so it is kept until one of them changes: a probe whose hash differs compares the text
   * kind too, and building it afresh cost each such probe about 21 ms at 20,000 entries, linear in the space, which
   * any member could ask every second (adversarial review of 2026-11-15).
   */
  spaceDigest(space) {
    return this.textOfSpace(space).bytes;
  }
  /** A space's text digest and, once asked, its SHA-256, as of the replica's current version. */
  textOfSpace(space) {
    const held = this.spaceTexts.get(space);
    if (held !== void 0 && held.version === this.replicaVersion) {
      return held;
    }
    if (this.dropBox(space)) {
      const text2 = { version: this.replicaVersion, bytes: this.dropBoxDigest(space), hash: null };
      this.spaceTexts.set(space, text2);
      return text2;
    }
    const summary = /* @__PURE__ */ new Map();
    const states = this.statesOf(space);
    for (const [entryId, dto] of states) {
      summary.set(`e:${entryId}`, this.stateHashOf(dto));
    }
    for (const [entryId, signed] of this.claims) {
      if (states.has(entryId)) {
        summary.set(`c:${entryId}`, claimHash(signed["claim"] ?? {}));
      }
    }
    const text = {
      version: this.replicaVersion,
      bytes: utf8(digestLines(summary) + this.acknowledgedLines(space)),
      hash: null
    };
    this.spaceTexts.set(space, text);
    return text;
  }
  /** Each space's text digest as last built, with the version it was built at. */
  spaceTexts = /* @__PURE__ */ new Map();
  /** `ReplicatedSpace.deltaFor`: the states and claims the remote digest does not name, as a SyncDelta. */
  spaceDeltaFor(space, remoteDigest, only = null) {
    if (only === null && this.dropBox(space)) {
      const offers = this.dropBoxOffers(space, remoteDigest);
      return offers.length === 0 ? new Uint8Array() : dumps({ states: offers.map((o) => this.signedStateOf(o.id, o.dto)), claims: canonicalMap({}) });
    }
    const remote = parseDigestLines(remoteDigest);
    const states = [];
    const claims = {};
    const held = this.statesOf(space);
    if (only !== null) {
      for (const entryId of [...held.keys()]) {
        if (!only.has(entryId)) {
          held.delete(entryId);
        }
      }
    }
    for (const [entryId, dto] of held) {
      const key = `e:${entryId}=${stateHash(dto)}`;
      if (!remote.has(key) && !remote.has(`a:${key}`)) {
        states.push(this.signedStateOf(entryId, dto));
      }
    }
    const claimsOf = only ?? this.claims;
    for (const [entryId, signed] of claimsOf) {
      if (!held.has(entryId)) {
        continue;
      }
      const key = `c:${entryId}=${claimHash(signed["claim"] ?? {})}`;
      if (!remote.has(key) && !remote.has(`a:${key}`)) {
        claims[entryId] = signed;
      }
    }
    if (states.length === 0 && Object.keys(claims).length === 0) {
      return new Uint8Array();
    }
    return dumps({ states, claims: canonicalMap(claims) });
  }
  /** `AdCache.digest`: the live advertisements by id and issue instant. */
  adsDigest() {
    const keys = /* @__PURE__ */ new Map();
    const now = this.now();
    for (const [id, entry2] of this.ads) {
      if (entry2.expires > now) {
        keys.set(id, String(parseInstantMillis(entry2.ad["issued"])));
      }
    }
    return adDigest(keys);
  }
  /** `AdCache.deltaFor`: the stored advertisements the remote digest does not name. */
  adsDeltaFor(remoteDigest) {
    const remote = parseAdDigestKeys(remoteDigest);
    const now = this.now();
    const missing = [];
    for (const [id, entry2] of this.ads) {
      if (entry2.expires > now && !remote.has(`${id}=${parseInstantMillis(entry2.ad["issued"])}`)) {
        missing.push(entry2.stored);
      }
    }
    return missing.length === 0 ? new Uint8Array() : dumps({ ads: missing });
  }
  /**
   * `RevocationRegistry.deltaFor` and `CredentialRevocationRegistry.deltaFor`: the signed
   * revocations of a stream the remote digest does not name, keyed `r:<revoked peer>` and
   * `c:<kind>:<canonical target>` with the SHA-256 of the signed bytes, as Java lines them.
   */
  revocationDeltaFor(stream, remoteDigest) {
    const remote = parseDigestLines(remoteDigest);
    const held = this.revocations.exportSigned()[stream] ?? [];
    const missing = [];
    for (const signed of held) {
      const adBytes = signed["adBytes"];
      if (!(adBytes instanceof Uint8Array)) {
        continue;
      }
      let key;
      try {
        const ad = loads(adBytes);
        key = stream === PEER_STREAM ? `r:${String(ad["revoked"])}` : `c:${String(ad["target"]["kind"])}:${canonicalTarget(ad["target"])}`;
      } catch {
        continue;
      }
      if (!remote.has(revocationLine(key, adBytes))) {
        missing.push(signed);
      }
    }
    return missing.length === 0 ? new Uint8Array() : dumps(missing);
  }
  /** The full digests of every stream this peer serves, the opening of an anti-entropy round. */
  fullDigests() {
    const digests = { ads: this.adsDigest(), view: this.viewDigest() };
    for (const space of this.pulledSpaces) {
      digests[`space:${space}`] = this.spaceDigest(space);
    }
    for (const stream of STREAMS) {
      digests[stream] = new Uint8Array();
    }
    return digests;
  }
  /**
   * GossipBus.fullDigests toward one member (D29): {@link fullDigests} with each space as it is served to the member,
   * its digest when `FULL`, the acknowledgements of the member's own entries when this peer collects from it (a drop
   * box), and left out otherwise. The same object as {@link fullDigests} outside a warranted group.
   */
  fullDigestsFor(to) {
    if (this.warrants === null) {
      return this.fullDigests();
    }
    const digests = { ads: this.adsDigest(), view: this.viewDigest() };
    for (const space of this.pulledSpaces) {
      const text = this.spaceTextToward(space, to);
      if (text !== null) {
        digests[`space:${space}`] = text;
      }
    }
    for (const stream of STREAMS) {
      digests[stream] = new Uint8Array();
    }
    return digests;
  }
  /** A space's text digest toward one member (D29): its digest, the member's acknowledgements, or null (left out). */
  spaceTextToward(space, to) {
    const served = this.servingTo(`space:${space}`, to);
    if (served === "FULL") {
      return this.spaceDigest(space);
    }
    return served === "COLLECT" ? this.acknowledgementsFor(space, to) : null;
  }
  /** GossipBus.countWithheld: each stream a member asked for that the answer left out because it is not served (D29). */
  countWithheld(kind, from, asked, sent) {
    if (this.warrants === null) {
      return;
    }
    for (const stream of asked) {
      if (sent[stream] === void 0 && this.servesStream(stream)) {
        this.withhold(kind, from, stream);
      }
    }
  }
  /**
   * One anti-entropy round (GossipBus.antiEntropy): this peer's full digests to one member it
   * has a connection to, chosen at random, which answers with what this peer lacks. A host's
   * tick calls it; a dial-only peer pulls on demand instead.
   */
  antiEntropyRound() {
    this.warrants?.index.refresh(this.now());
    const partners = this.linkedMembers();
    if (partners.length === 0) {
      return null;
    }
    const partner = partners[Math.floor(Math.random() * partners.length)];
    this.expectedPulls.clear();
    this.digestTo(partner);
    if (this.auditOn) {
      this.trieAudit.retry(this.linkedMembers());
    }
    return partner;
  }
  /**
   * One anti-entropy round with a named member (GossipBus.antiEntropyWith): this peer's digests, in the form the
   * member's card names and as each stream is served to it, which it answers with what this peer lacks.
   */
  antiEntropyWith(member) {
    this.warrants?.index.refresh(this.now());
    this.digestTo(member);
  }
  /**
   * Answers a DIGEST (GossipBus.onDigest): for each stream the asker names and this peer serves,
   * the delta its digest shows it lacks, in one PULL_RESP; nothing when nothing is missing. A
   * hashed opening (`hashes`) or a `want` list belongs to the hashed round this peer never
   * advertises, and is ignored.
   */
  onDigest(from, digest, relayed = false, link = null) {
    if (this.dialsOnly() && !this.fromOwnSeed(from, relayed, link)) {
      this.answerDisplacedPull(from, digest);
      return;
    }
    if (this.onDigestFields(from, digest)) {
      return;
    }
    this.answerTextPull(from, digest);
  }
  /** Whether this peer only dials: it names no endpoint of its own and holds no accepted link (SPEC §9.4's row). */
  dialsOnly() {
    return this.endpoints.length === 0 && this.inbound.size === 0;
  }
  /**
   * Whether a frame is its own seed's: read directly off the dialed link (not relayed, not a forwarded copy) from the
   * seed's PeerID, or, before the seed's first addressed frame names it, from the link's other end.
   */
  fromOwnSeed(from, relayed, link) {
    return link === null && !relayed && (this.seedPeer === null || from === this.seedPeer);
  }
  /** DIGESTs a dial-only peer left unanswered: relayed or from a member other than its seed, naming nothing it holds displaced. */
  digestsIgnored = 0;
  /** Relayed or non-seed DIGESTs a dial-only peer answered with its displaced entries alone (owner decision 1). */
  displacedDigestAnswers = 0;
  /** Such DIGESTs left unanswered because the asker's answer bucket was empty. */
  relayedAnswersPaced = 0;
  /** The relayed answers' buckets, per asker: tokens left, and when each was last refilled (monotonic). */
  answerBuckets = /* @__PURE__ */ new Map();
  /**
   * Owner decision 1 of 2026-11-23 (SPEC §9.4's dial-only DIGEST row, §14's open question settled): a dial-only peer
   * answers a DIGEST that reached it relayed, or from any member but its seed, only for the spaces where it holds a
   * claim made here that a better claim displaced, with or without its completion ({@link displacedHeld}, as the
   * core), and sends only those entries: the displaced claim, and the entry's state (its completion, if any), each only
   * where the asker's digest lacks it. So a winner's targeted round (§7.4) reaches the
   * holder its claim displaced, while no member can draw the rest of this peer's state through the seed (upload
   * amplification). The fields read are the core's: `hashes` (an opening, answered with `want` for the spaces holding
   * a displaced claim whose text form differs), `digests` (the text pull), and `want` for a round this peer opened;
   * every other field (an audit's `tree`, `ids`) and every stream but a space's is left out. Each asker's answers take its own bucket, {@link RELAYED_ANSWER_BURST}
   * refilled at {@link RELAYED_ANSWER_PER_SECOND} on the monotonic clock (as in every client), so one member flooding
   * relayed DIGESTs cannot starve another winner's round; the seed's own round stays outside them. The answer goes back through the seed ({@link sendAddressed}).
   */
  answerDisplacedPull(from, digest) {
    let answered = false;
    const asked = digest["want"];
    if (Array.isArray(asked) && asked.length > 0 && this.expectedPulls.has(from)) {
      this.pacing.wantsReceived += 1;
      const digests2 = this.textDigestsFor(from, asked);
      this.countWithheld("want", from, asked, digests2);
      if (Object.keys(digests2).length > 0) {
        this.sendAddressed("DIGEST", this.textPull(from, digests2), from);
        answered = true;
      }
    }
    const want = [];
    const hashes = digest["hashes"];
    if (hashes !== null && typeof hashes === "object" && !Array.isArray(hashes)) {
      for (const stream of Object.keys(hashes).sort()) {
        const hash = hashes[stream];
        if (!(hash instanceof Uint8Array) || !stream.startsWith("space:") || !this.servesStream(stream)) {
          continue;
        }
        if (!this.fullTo(stream, from)) {
          this.withhold("displaced", from, stream);
          continue;
        }
        if (this.displacedAnswerable(stream.substring("space:".length)).size > 0 && !equals(this.streamHashOf(stream, false), hash)) {
          want.push(stream);
        }
      }
    }
    const digests = digest["digests"];
    const deltas = {};
    if (digests !== null && typeof digests === "object" && !Array.isArray(digests)) {
      for (const [stream, remote] of Object.entries(digests)) {
        if (!(remote instanceof Uint8Array) || !stream.startsWith("space:") || !this.servesStream(stream)) {
          continue;
        }
        if (!this.fullTo(stream, from)) {
          this.withhold("displaced", from, stream);
          continue;
        }
        const space = stream.substring("space:".length);
        const only = this.displacedAnswerable(space);
        if (only.size === 0) {
          continue;
        }
        const delta = this.spaceDeltaFor(space, remote, only);
        if (delta.length > 0) {
          deltas[stream] = delta;
        }
      }
    }
    if (want.length === 0 && Object.keys(deltas).length === 0) {
      if (!answered) {
        this.digestsIgnored += 1;
      }
      return;
    }
    if (!this.takeAnswerToken(from)) {
      this.relayedAnswersPaced += 1;
      return;
    }
    if (want.length > 0) {
      this.pacing.wantsSent += 1;
      this.displacedDigestAnswers += 1;
      this.sendAddressed("DIGEST", digestRecord({ want }), from);
    }
    if (Object.keys(deltas).length > 0) {
      this.pullsAnswered += 1;
      this.displacedDigestAnswers += 1;
      this.sendAddressed("PULL_RESP", dumps({ deltas: canonicalMap(deltas) }), from);
    }
  }
  /** Takes one token of `asker`'s answer bucket, refilled on the monotonic clock; false when it is empty. */
  takeAnswerToken(asker) {
    const mono = this.monotonic();
    const held = this.answerBuckets.get(asker);
    this.answerBuckets.delete(asker);
    const tokens = held === void 0 ? RELAYED_ANSWER_BURST : Math.min(RELAYED_ANSWER_BURST, held.tokens + (mono - held.at) * RELAYED_ANSWER_PER_SECOND / 1e3);
    const spent = tokens >= 1;
    this.answerBuckets.set(asker, { tokens: spent ? tokens - 1 : tokens, at: mono });
    while (this.answerBuckets.size > RELAYED_ANSWER_ASKERS) {
      this.answerBuckets.delete(this.answerBuckets.keys().next().value);
    }
    return spent;
  }
  /**
   * The entries of one space for which this peer holds a claim made here that a better claim displaced, with or
   * without a completion under it ({@link displacedHeld}, then each claim still offered again), each with that claim,
   * as the core's displacedFor; a line whose claim lapsed, whose stamp is half the drift ceiling old, or whose entry is
   * gone is dropped here. Read from this peer's own lattice alone, never from the asker's digest, so an asker cannot
   * widen it.
   */
  displacedAnswerable(space) {
    const out = /* @__PURE__ */ new Map();
    const now = this.now();
    const spaceId = wireSpaceId(this.group, space);
    for (const [entryId, signed] of [...this.displacedHeld]) {
      const claim = signed["claim"];
      if (claimNumber(claim["expiresAtMillis"]) <= now || now - hlcPhysical(claim["stamp"]) > MAX_HLC_SKEW_MILLIS / 2 || !this.states.has(entryId)) {
        this.displacedHeld.delete(entryId);
      } else if (claim["spaceId"] === spaceId) {
        out.set(entryId, signed);
      }
    }
    for (const [entryId, line] of this.displacedOwn) {
      if (line.space === space && !out.has(entryId) && this.states.has(entryId)) {
        out.set(entryId, line.signed);
      }
    }
    return out;
  }
  /** The text pull of a body without a budget or ids, answered exactly as a 0.6.0 member answers it. */
  answerTextPull(from, digest) {
    const digests = digest["digests"];
    if (digests === null || typeof digests !== "object" || Array.isArray(digests)) {
      return;
    }
    const deltas = {};
    for (const [stream, remote] of Object.entries(digests)) {
      if (!(remote instanceof Uint8Array) || !this.servesStream(stream)) {
        continue;
      }
      if (this.warrants !== null && !servingAnswers(this.servingTo(stream, from))) {
        this.withhold("pull", from, stream);
        continue;
      }
      const delta = stream === "ads" ? this.adsDeltaFor(remote) : stream === "view" ? this.viewDeltaFor(remote) : STREAMS.includes(stream) ? this.revocationDeltaFor(stream, remote) : this.spaceDeltaFor(stream.substring("space:".length), remote);
      if (delta.length > 0) {
        deltas[stream] = delta;
      }
    }
    if (Object.keys(deltas).length > 0) {
      this.pullsAnswered += 1;
      this.sendAddressed("PULL_RESP", dumps({ deltas: canonicalMap(deltas) }), from);
    }
  }
  /** Relayed frames unwrapped for this peer, and forwarded on toward a linked target. */
  relayedIn = 0;
  relayedForwarded = 0;
  /** Path frames refused as malformed and frames no hop could deliver (SPEC v0.1.23 §5.4). */
  relayedDroppedBadPath = 0;
  relayedDroppedUnreachable = 0;
  /**
   * A `RELAY_FRAME` (SPEC §5.4; PeerNode.onRelayFrame): addressed to this peer, the inner frame is
   * decoded fully signed (never a nested relay) and handled as its origin's, marked relayed so the
   * origin is heard but not reachable; addressed to a member on one of this peer's links, it is
   * forwarded verbatim there, which is what a service host that advertises the RELAY role does
   * for the browsers behind it. Anyone else's is dropped.
   */
  onRelayFrame(body, link) {
    const target = body["target"];
    const frame = body["frame"];
    if (target === this.identity.peerId) {
      const decoded = decodeFrameDetailed(frame, {});
      const inner = decoded?.env ?? null;
      if (inner === null || inner["kind"] === "RELAY_FRAME" || !this.accepts(inner)) {
        return;
      }
      this.relayedIn += 1;
      if (typeof inner["from"] === "string") {
        this.noteRelayed(inner["from"]);
      }
      try {
        this.handle(inner, link, true, decoded.body);
      } catch {
      }
      return;
    }
    const path = Array.isArray(body["path"]) ? body["path"].map(String) : null;
    const hop = typeof body["hop"] === "number" ? body["hop"] : -1;
    if (path !== null && (hop < 0 || hop >= path.length || path[hop] !== this.identity.peerId || path.length > this.maxPathHops || path.includes(target))) {
      this.relayedDroppedBadPath += 1;
      return;
    }
    const route = this.linkFor(target);
    if (route !== null || this.dialPeers.has(target)) {
      this.relayedForwarded += 1;
      this.sendOn(route, "RELAY_FRAME", path === null ? dumps({ target, frame }) : relayFrameBody(target, frame, path, hop), target);
      return;
    }
    if (path !== null && hop + 1 < path.length) {
      const next2 = path[hop + 1];
      const link2 = this.linkFor(next2);
      if (link2 !== null || this.dialPeers.has(next2)) {
        this.relayedForwarded += 1;
        this.sendOn(link2, "RELAY_FRAME", relayFrameBody(target, frame, path, hop + 1), next2);
        return;
      }
      const origin = decodeFrame(frame)?.["from"];
      if (typeof origin === "string") {
        this.sendAddressed("PIPE_DATA", relaySignalBody(target, next2), origin);
      }
    }
    this.relayedDroppedUnreachable += 1;
  }
  /**
   * Relays a probe (PeerNode PING_REQ, SWIM indirect ping): pings the target under a nonce of
   * this peer's own and, when the target itself answers, vouches for it to the asker with an
   * ACK carrying the asker's nonce and `onBehalf` (ASF-011).
   */
  onPingReq(from, request) {
    const target = request["target"];
    if (typeof target !== "string" || target === this.identity.peerId) {
      return;
    }
    if (this.linkFor(target) === null && this.channel === null) {
      this.pingReqsUnroutable += 1;
      return;
    }
    const now = this.monotonic();
    this.forgetRelays(now);
    const nonce = BigInt.asIntN(64, BigInt(Math.floor(Math.random() * 2 ** 32)) << 32n | BigInt(Math.floor(Math.random() * 2 ** 32)));
    this.relays.set(String(nonce), {
      origin: from,
      originNonce: request["nonce"] ?? 0,
      target,
      at: now
    });
    this.pingsRelayed += 1;
    if (this.linkFor(target) !== null) {
      this.send("PING", pingBody(nonce), target);
    } else {
      this.sendAddressed("PING", pingBody(nonce), target);
    }
  }
  /** Forgets relays past their hold, and the eldest beyond the size bound. */
  forgetRelays(now) {
    for (const [nonce, relay] of this.relays) {
      if (now - relay.at <= RELAY_HOLD_MILLIS && this.relays.size < MAX_RELAYS) {
        break;
      }
      this.relays.delete(nonce);
      this.relaysExpired += 1;
    }
  }
  /**
   * Answers a probe to its prober (SPEC v0.1.36 §5.2): addressed, on the link it was heard on; a PING heard through
   * another member (inside a `RELAY_FRAME`, or forwarded on a link whose other end is not its signer) goes back the
   * same way, wrapped in a `RELAY_FRAME` to the member that carried it, so the prober's own nonce reaches the prober.
   */
  answerProbe(body, to, link, relayed, carrier) {
    if (!relayed) {
      this.send("ACK", body, to);
      return;
    }
    const inner = encodeFrame(envelope(this.group, "ACK", this.identity.peerId, hlcNow(this.identity.peerId, this.now()), body, to), this.identity);
    this.relayedFrames += 1;
    this.probesAnsweredRelayed += 1;
    this.sendOn(link, "RELAY_FRAME", relayFrameBody(to, inner), carrier ?? (link === null ? this.seedPeer : null));
    this.noteRelayed(to);
  }
  /** PINGs heard through another member and answered back through it. */
  probesAnsweredRelayed = 0;
  /** PING_REQ relays awaiting the target's ACK (bounded; for tests and operators). */
  get relaysInFlight() {
    return this.relays.size;
  }
  onAck(from, ack) {
    const relay = this.relays.get(String(ack["nonce"] ?? ""));
    if (relay !== void 0 && from === relay.target) {
      this.relays.delete(String(ack["nonce"]));
      this.send("ACK", dumps({ nonce: relay.originNonce, onBehalf: relay.target }), relay.origin);
    }
  }
  /**
   * Forgets members whose advertisement lease has lapsed and who are heard on no link (a host
   * has no SWIM prober; a member that left or died ages out with its advertisement).
   */
  expireMembers() {
    if (this.dueLoop !== null) {
      (this.watchdog ?? watchdogFor(this.timers)).catchUp();
    }
    const now = this.now();
    const mono = this.monotonic();
    const gone = [];
    const linked = new Set(this.linkedMembers());
    for (const [peer, ad] of this.members) {
      if (linked.has(peer) || !this.adLapsed(ad, now)) {
        continue;
      }
      if (this.wakeHolds(peer, mono)) {
        this.wakeDropsDeferred += 1;
        continue;
      }
      gone.push(peer);
    }
    for (const peer of gone) {
      this.members.delete(peer);
      this.wakeAnswered.delete(peer);
      this.heldPeerAds.delete(peer);
      this.reachable.delete(peer);
      this.sessionPeers.delete(peer);
      this.forgetReplicationHints(peer);
    }
    if (gone.length > 0) {
      this.appCardLevelChanged();
    }
    return gone;
  }
  foldDelta(delta) {
    if (delta["claimEntry"] && typeof delta["claim"] === "object" && delta["claim"] !== null) {
      this.foldClaim(String(delta["claimEntry"]), delta["claim"]);
    }
    if (delta["state"] !== null && typeof delta["state"] === "object") {
      this.fold(delta["state"]);
      this.staleOffered(delta["state"]);
    }
    this.offerDisplaced();
  }
  fold(dto) {
    if (dto["leaseStamp"] === null || dto["leaseStamp"] === void 0 || dto["leaseValue"] === null || dto["leaseValue"] === void 0) {
      return;
    }
    if (dto["record"] === null || dto["record"] === void 0) {
      this.foldRecordless(dto);
      return;
    }
    const record = dto["record"];
    const entryId = record["entryId"];
    if (typeof entryId !== "string" || !dotsBoundToIssuer(dto, record)) {
      return;
    }
    if (this.pendingClaims.has(entryId) && !this.states.has(entryId) && this.recordVerifies(dto, record)) {
      this.applyPendingClaims(entryId, dto);
    }
    if (!this.verifyState(dto, record)) {
      if (dto["completed"] && this.rememberUnproven(entryId, dto)) {
        this.judgeDisplaced(entryId);
      }
      return;
    }
    if (this.auditOn && hasControl(entryId)) {
      return;
    }
    const stamps = [record["issued"], dto["leaseStamp"], dto["signedAt"]].filter((stamp) => stamp !== null && stamp !== void 0);
    if (stamps.some((stamp) => decodeHlc(stamp) === null)) {
      return;
    }
    const pending2 = this.pendingStates.get(entryId);
    if (this.refusedForRevocation(dto, record)) {
      this.pendingStates.delete(entryId);
      return;
    }
    if (stamps.some((stamp) => parseHlc(stamp) === null)) {
      this.refuseState(dto, record, false);
      return;
    }
    const ahead = this.farFuture(record["issued"], dto["leaseStamp"], dto["signedAt"]);
    if (ahead === "hostile") {
      this.refuseState(dto, record, true);
      return;
    }
    if (ahead === "deferred") {
      this.countOnce(this.deferredStamps, stateOfferKey(dto, record), () => this.stampsFarFutureDeferred++);
      return;
    }
    if (this.warrants !== null && !this.admitsWarranted(dto, record)) {
      return;
    }
    this.observeLease(dto);
    if (this.collectableHere(dto, this.now())) {
      this.acknowledgeCollected(dto, record);
      return;
    }
    this.pendingStates.delete(entryId);
    const previous = this.states.get(entryId);
    if (this.warrants !== null) {
      if (!dto["completed"]) {
        const written = this.writerStates.get(entryId);
        this.writerStates.set(entryId, written === void 0 ? dto : joinStates(written, dto));
      }
      if (previous === void 0) {
        const space = this.spaceNameOfId(record["spaceId"]);
        if (space !== null) {
          this.bindPayload(record["payloadRef"], `space:${space}`);
        }
      }
    }
    this.storeJoined(entryId, previous, dto);
    this.collectBy(this.horizonOf(this.states.get(entryId)));
    this.onState?.(this.states.get(entryId), previous);
    this.wakeFoldWaiters();
    if (pending2 !== void 0) {
      this.foldRecordless(pending2);
    }
  }
  /**
   * A renew, cancel, or complete without its record (srad/agentspaces-pdt.md §3.9, PD-L-01, PD-L-02,
   * PD-L-04): the state is merged over the record this replica holds, through every check a full
   * state passes, or kept pending with no event until anti-entropy ships the whole DTO. The entry
   * id comes from the DTO's `entryId` or from the rumor item that carried it.
   */
  foldRecordless(dto) {
    const entryId = dto["entryId"];
    if (typeof entryId !== "string" || entryId.length === 0) {
      return;
    }
    const previous = this.states.get(entryId);
    if (previous === void 0) {
      if (this.pendingStates.size >= MAX_PENDING_RECORDLESS && !this.pendingStates.has(entryId)) {
        const oldest = this.pendingStates.keys().next().value;
        if (oldest !== void 0) {
          this.pendingStates.delete(oldest);
        }
      }
      this.pendingStates.set(entryId, dto);
      return;
    }
    const full = { ...dto, record: previous["record"] };
    for (const carried of ["issuerPublicKey", "agentCertificate"]) {
      if ((full[carried] === null || full[carried] === void 0) && previous[carried] !== void 0 && previous[carried] !== null) {
        full[carried] = previous[carried];
      }
    }
    delete full["entryId"];
    this.fold(full);
  }
  /**
   * Authenticates a received state DTO: the record signature (the writer's
   * identity) and the state signature (the transition). The party authorized
   * for the transition is the take-claim holder for a completion and the
   * issuer otherwise. Mirrors ReplicatedSpace.verifyState (SPEC §11a.4): an
   * agent-signed state must name that party, carry a certificate the party's
   * peer key verifies at `signedAt`, and verify under its agent key; and an
   * agent-attested party's transitions must be agent-signed (A6, v0.1.13).
   */
  /** Whether a state's record verifies under its issuer key (the first half of {@link verifyState}). */
  recordVerifies(dto, record) {
    const issuerKey = dto["issuerPublicKey"];
    return issuerKey instanceof Uint8Array && issuerKey.length === 32 && verifyRecord(record, issuerKey, dto["agentCertificate"]);
  }
  verifyState(dto, record, proof = null) {
    const issuerKey = dto["issuerPublicKey"];
    if (!(issuerKey instanceof Uint8Array) || issuerKey.length !== 32) {
      return false;
    }
    if (!verifyRecord(record, issuerKey, dto["agentCertificate"])) {
      return false;
    }
    const stateSig = dto["stateSig"];
    if (!(stateSig instanceof Uint8Array)) {
      return false;
    }
    let signerKey;
    let party;
    let partyAttested;
    if (dto["completed"]) {
      const signed = proof ?? this.claims.get(String(record["entryId"]));
      if (!signed) {
        return false;
      }
      const claim = signed["claim"];
      if (claim["entryId"] !== record["entryId"] || claim["spaceId"] !== record["spaceId"] || !verifyClaimProof(signed)) {
        return false;
      }
      signerKey = signed["holderKey"];
      party = claim["holder"];
      partyAttested = signed["holderCertificate"] != null;
    } else {
      signerKey = issuerKey;
      party = record["issuer"];
      partyAttested = dto["agentCertificate"] != null;
    }
    if (!(signerKey instanceof Uint8Array) || signerKey.length !== 32) {
      return false;
    }
    const signer = dto["signer"] ?? null;
    const view = dumps(stateViewOf(dto, record));
    if (signer !== null) {
      const certificate = dto["stateCertificate"];
      const signedMillis = decodedPhysical(dto["signedAt"]);
      if (signedMillis === null) {
        return false;
      }
      return signer === party && typeof certificate === "object" && certificate !== null && verifyAgentCertificateCovering(certificate, signerKey, String(party), signedMillis) && Identity.verify(certificate["agentPublicKey"], view, stateSig);
    }
    if (partyAttested) {
      return false;
    }
    return Identity.verify(signerKey, view, stateSig);
  }
  /**
   * SPEC §5.6's freeze rule at merge, for every incoming state: the actor of
   * the transition (the claim holder for a completion, the issuer otherwise)
   * must not be revoked; an agent is judged at the state's `signedAt` with
   * the keys it signed with. A peer-signed state (no `signedAt`) is judged at
   * its `leaseStamp`, the stamp of the last write or renewal (the record's
   * issue stamp for an unrenewed write), so a renewal after the effective
   * instant is refused while the original history still folds. A refused state's digest line is
   * acknowledged, as Java's ReplicatedSpace acknowledges it, so partners stop re-offering it (HLC
   * round five, 2026-11-08, E12). The times are those of stamps that decode, a counter above the
   * limit included, since this judgement comes before the stamp checks (E6).
   */
  refusedForRevocation(dto, record) {
    const signedAt = dto["signedAt"] != null ? decodedPhysical(dto["signedAt"]) : null;
    let refused;
    if (dto["completed"]) {
      const signed = this.claims.get(String(record["entryId"]));
      const claim = signed?.["claim"] ?? {};
      const certificate = signed?.["holderCertificate"] ?? {};
      refused = claim["holder"] != null && this.revocations.refuses(claim["holder"], certificate["agentPublicKey"], signedAt);
    } else {
      const certificate = dto["agentCertificate"] ?? {};
      const stateCertificate = dto["stateCertificate"] ?? {};
      refused = this.revocations.refuses(record["issuer"], certificate["agentPublicKey"], signedAt ?? decodedPhysical(dto["leaseStamp"])) || dto["signer"] != null && this.revocations.refuses(record["issuer"], stateCertificate["agentPublicKey"], signedAt);
    }
    if (refused) {
      this.acknowledge(dto, record);
    }
    return refused;
  }
  /**
   * Whether a claim's stamp is one the replica refuses: a stamp item that does not decode (E1, D3)
   * or one wire.parseHlc refuses. The replica counts a refusal in stampsLogicalRefused, once per
   * distinct claim on the entry (HLC canonical stamps, 2026-11-08), only when the stamp decodes, the
   * claim's proof verifies, and its holder is not revoked: signatures, then revocation, then the
   * stamp (HLC round five, 2026-11-08, E6). A stamp that does not decode names no verified signer
   * and counts where its carrier was decoded: as a space delta, or as the ordered-log host's dropped
   * command (HLC round four, 2026-11-08, D3). The ordered-log host asks this of every committed
   * claim before it installs or announces one.
   */
  refusesClaimStamp(entryId, signed) {
    const claim = signed["claim"] ?? {};
    if (decodeHlc(claim["stamp"]) === null) {
      return true;
    }
    if (parseHlc(claim["stamp"]) !== null) {
      return false;
    }
    if (verifyClaimProof(signed) && !this.holderRevoked(signed)) {
      this.countRefusal(claimOfferKey(entryId, claim), false);
    }
    return true;
  }
  /**
   * SPEC §5.6 v0.1.13 (review M-1): a revoked holder takes nothing, whatever the claim's stamp,
   * since a renewal keeps it.
   */
  holderRevoked(signed) {
    const claim = signed["claim"] ?? {};
    const certificate = signed["holderCertificate"] ?? {};
    return this.revocations.refuses(claim["holder"], certificate["agentPublicKey"], null);
  }
  /**
   * Refuses a verified state for its stamps: counts it once per distinct state, keyed on its entry
   * id, issue stamp and signed state view alone, so no unsigned field a relay changes makes a second
   * refusal, and acknowledges its digest line so partners stop re-offering it (HLC round four,
   * 2026-11-08, D5).
   */
  refuseState(dto, record, farFuture) {
    this.countRefusal(stateOfferKey(dto, record), farFuture);
    this.acknowledge(dto, record);
  }
  /** Names a verified, refused state's digest line as acknowledged. */
  acknowledge(dto, record) {
    const line = `e:${String(record["entryId"])}=${stateHash(dto)}`;
    this.acknowledgeLine(line, String(record["spaceId"]));
    this.forgetRefusedAfter(line, collectionHorizon(horizonKindOf(dto), leaseExpiryOf(dto), this.longestLeaseOf(dto), "legacy"));
  }
  /**
   * Names a digest line of the space `spaceId` as refused and acknowledged, the newest past
   * MAX_REFUSED_ACK, as Java's access-ordered refusedAck keeps them.
   */
  acknowledgeLine(line, spaceId) {
    this.refusedAck.delete(line);
    this.refusedAck.set(line, spaceId);
    this.collectBy(this.now() + COLLECTED_ACK_HOLD_MILLIS);
    if ((this.ackCounts.get(spaceId) ?? 0) > MAX_REFUSED_ACK) {
      for (const [held, id] of this.refusedAck) {
        if (id === spaceId) {
          this.refusedAck.delete(held);
          break;
        }
      }
    }
  }
  /** Counts a verified refusal once per distinct offer `key`, as far-future or as a logical refusal. */
  countRefusal(key, farFuture) {
    this.countOnce(this.refusedStamps, key, farFuture ? () => this.stampsFarFutureRefused++ : () => this.stampsLogicalRefused++);
  }
  /**
   * Runs `count` the first time `seen` meets `key`. A key met again becomes the most recent, and
   * `seen` forgets its least recently met key past the cap (HLC round five, 2026-11-08, E14).
   */
  countOnce(seen, key, count) {
    if (seen.delete(key)) {
      seen.add(key);
      return;
    }
    seen.add(key);
    if (seen.size > MAX_REFUSED_STAMPS) {
      seen.delete(seen.values().next().value);
    }
    count();
  }
  /**
   * Where the latest of `stamps` lies against this replica's wall (HLC round four, 2026-11-08, D4):
   * `inside` up to wall + MAX_HLC_SKEW_MILLIS + FAR_FUTURE_MARGIN_MILLIS, `deferred` up to
   * FAR_FUTURE_HOSTILE_MILLIS past that, and `hostile` beyond. The stamps are acceptable ones.
   */
  farFuture(...stamps) {
    const ceiling = BigInt(Math.trunc(this.now()) + MAX_HLC_SKEW_MILLIS + FAR_FUTURE_MARGIN_MILLIS);
    let lead = 0n;
    for (const stamp of stamps) {
      const parsed = parseHlc(stamp);
      if (parsed !== null && parsed.physical - ceiling > lead) {
        lead = parsed.physical - ceiling;
      }
    }
    return lead === 0n ? "inside" : lead <= BigInt(FAR_FUTURE_HOSTILE_MILLIS) ? "deferred" : "hostile";
  }
  /** The `a:` lines of one space's digest: its refused states, acknowledged in Java's order. */
  acknowledgedLines(space) {
    const spaceId = spaceIdLocal(`${this.group}/${space}`);
    const lines = [...this.refusedAck].filter(([, id]) => id === spaceId).map(([line]) => line);
    return lines.sort((a, b) => a < b ? -1 : a > b ? 1 : 0).map((line) => `a:${line}
`).join("");
  }
  /**
   * The space delta in `bytes` read strictly as `schema`, or null once it is counted in
   * deltasUndecodable (HLC round six, 2026-11-08, F1 and F3): bytes that are no document in the wire
   * encoding, a record with a field the schema does not name, absent, out of order or of the wrong
   * kind, or any form other than the one its value encodes to. Such a delta names no verified signer.
   */
  decodeDelta(bytes, schema2) {
    const delta = readRecord(bytes, schema2);
    if (delta === null) {
      this.deltasUndecodable += 1;
    }
    return delta;
  }
  /**
   * Whether a gossiped claim breaks Java's time bounds on a claim (HLC round six, 2026-11-08, R6): its
   * stamp lies more than MAX_CLAIM_PREDATES_ISSUE_MILLIS before the held entry's issue stamp, or it
   * contests `current`, another holder's claim, with a stamp before now - MAX_HLC_SKEW_MILLIS -
   * CLAIM_SETTLE_WINDOW_MILLIS. The claim's stamp parses, as foldClaim refused it otherwise.
   */
  claimOutOfTime(entryId, claim, current, arriving = null) {
    const physical = parseHlc(claim["stamp"]).physical;
    const issued = parseHlc((this.states.get(entryId) ?? arriving ?? void 0)?.["record"]?.["issued"]);
    if (issued !== null && physical < issued.physical - BigInt(MAX_CLAIM_PREDATES_ISSUE_MILLIS)) {
      return true;
    }
    return current !== void 0 && current["holder"] !== claim["holder"] && physical < BigInt(Math.trunc(this.now()) - MAX_HLC_SKEW_MILLIS - CLAIM_SETTLE_WINDOW_MILLIS);
  }
  /**
   * Folds one received claim. `arriving` is the verified state whose record is arriving now, for a claim that waited
   * for it (D50): the take is judged against that record when this replica holds none yet.
   */
  foldClaim(entryId, signed, committed = false, arriving = null) {
    const claim = canonicalClaim(signed["claim"]);
    if (claim === null || claim["entryId"] !== entryId) {
      return;
    }
    if (this.auditOn && hasControl(entryId)) {
      return;
    }
    const epoch = claimNumber(claim["epoch"]);
    const expires = claimNumber(claim["expiresAtMillis"]);
    if (!verifyClaimProof(signed)) {
      return;
    }
    if (this.holderRevoked(signed)) {
      const line = `c:${entryId}=${claimHash(claim)}`;
      this.acknowledgeLine(line, String(claim["spaceId"]));
      this.forgetRefusedAfter(line, expires + LAPSED_GRACE_MILLIS);
      return;
    }
    if (this.warrants !== null) {
      const space = this.spaceNameOfId(claim["spaceId"]);
      const holder = String(claim["holder"]);
      const held = this.states.get(entryId);
      const judged = held?.["record"] != null ? held : arriving;
      if (space !== null && judged === null) {
        this.holdPendingClaim(entryId, signed, committed);
        const line = `c:${entryId}=${claimHash(claim)}`;
        this.acknowledgeAdmission(line, () => {
          this.acknowledgeLine(line, String(claim["spaceId"]));
          this.forgetRefusedAfter(line, expires + LAPSED_GRACE_MILLIS);
        });
        return;
      }
      if (space === null || !this.warrants.admitsEntry(holder, "TAKE", space, this.factsOf(judged ?? void 0))) {
        if (space !== null) {
          const line = `c:${entryId}=${claimHash(claim)}`;
          this.acknowledgeAdmission(line, () => {
            this.acknowledgeLine(line, String(claim["spaceId"]));
            this.forgetRefusedAfter(line, expires + LAPSED_GRACE_MILLIS);
          });
        }
        return;
      }
    }
    if (this.refusesClaimStamp(entryId, signed)) {
      return;
    }
    const ahead = committed ? "inside" : this.farFuture(claim["stamp"]);
    if (ahead === "hostile") {
      this.countRefusal(claimOfferKey(entryId, claim), true);
      return;
    }
    const current = this.claims.get(entryId)?.["claim"];
    const observed = current ? claimNumber(current["epoch"]) : 0;
    if (epoch > observed + MAX_CLAIM_EPOCH_JUMP || expires > this.now() + MAX_CLAIM_HOLD_MILLIS) {
      return;
    }
    if (!committed && this.claimOutOfTime(entryId, claim, current, arriving)) {
      return;
    }
    if (ahead === "deferred") {
      this.countOnce(this.deferredStamps, claimOfferKey(entryId, claim), () => this.stampsFarFutureDeferred++);
      return;
    }
    this.observeClaimLease(signed);
    if (committed) {
      this.logDecidedEpochs.set(entryId, Math.max(this.logDecidedEpochs.get(entryId) ?? 0, epoch));
      capLines(this.logDecidedEpochs);
    }
    this.mergeHeldClaim(entryId, signed);
    this.collectBy(claimNumber(signed["claim"] && signed["claim"]["expiresAtMillis"]));
    this.onClaim?.(entryId, this.claims.get(entryId));
    this.wakeFoldWaiters();
    this.judgeDisplaced(entryId);
    this.offerDisplaced();
  }
  // ------------------------------------------------- the settle guarantee's second rule, paired (SPEC §7.4, v0.1.36)
  // As Java's ReplicatedSpace (the store race of 2026-11-22): the winner remembers, per entry and bounded, the claims
  // its own claim displaced and the completions it dropped for want of their claim, and judges each pair when its
  // second half arrives, from any frame; a displaced holder that completed offers its claim again with a doubling
  // backoff. No frame, field or vector changes.
  /** The entries whose displaced holder's authentic completion this peer's take acknowledges, by the held epoch. */
  outbidCompletions = /* @__PURE__ */ new Map();
  /** The entries an agent of this peer completed with its own work, by epoch and space name. */
  completedHere = /* @__PURE__ */ new Map();
  /** Verified claims this peer's held claim displaced, at most DISPLACED_PER_ENTRY per entry. */
  displacedClaims = /* @__PURE__ */ new Map();
  /** Completions dropped while this peer's claim held the entry, at most DISPLACED_PER_ENTRY per entry. */
  unprovenCompletions = /* @__PURE__ */ new Map();
  /**
   * The claims made here that a better claim of another peer displaced, the first one lost per entry, with or without
   * a completion under it (Java's displacedHere), kept while the claim lives (until it lapses, its stamp is half the
   * drift ceiling old, or the entry is gone), after any re-offers are spent too: a winner's targeted rounds may start
   * late, and this peer is the only source of its completion (owner decision 1 of 2026-11-23, as the core). The
   * entries a relayed or non-seed DIGEST is answered with on a dial-only peer.
   */
  displacedHeld = /* @__PURE__ */ new Map();
  /** This peer's completions whose claim a better claim displaced, offered again (the losing side of rule two). */
  displacedOwn = /* @__PURE__ */ new Map();
  /** The highest epoch the ordered log decided per entry: there the log alone names the holder. */
  logDecidedEpochs = /* @__PURE__ */ new Map();
  /** Completions counted twice: this peer did the work and a displaced holder's authentic completion arrived after. */
  duplicateCompletions = 0;
  /** Displaced holders' completions this peer's takes acknowledged instead of doing the work again. */
  displacedAcknowledged = 0;
  /** Offers of this peer's displaced claims, made again. */
  displacedReoffers = 0;
  /**
   * Whether this peer's take of the entry is to acknowledge a displaced holder's authentic completion rather than do
   * the work again (rule two of SPEC §7.4): its take comes back empty, or its complete writes no result.
   */
  knowsDisplacedCompletion(entryId) {
    const held = this.claims.get(entryId)?.["claim"];
    return held !== void 0 && this.outbidCompletions.get(entryId) === claimNumber(held["epoch"]);
  }
  /** Merges a claim into the lattice and notes which claim the merge displaced. */
  mergeHeldClaim(entryId, signed) {
    const held = this.claims.get(entryId);
    const kept = mergeClaims(held, signed);
    if (kept !== held) {
      this.claims.set(entryId, kept);
    }
    if (held !== void 0) {
      this.noteDisplaced(entryId, kept, kept === held ? signed : held);
    }
    return kept;
  }
  noteDisplaced(entryId, kept, lost) {
    const keptClaim = kept["claim"], lostClaim = lost["claim"];
    if (kept === lost || keptClaim["holder"] === lostClaim["holder"]) {
      return;
    }
    const self = this.identity.peerId;
    if (holderPeer(keptClaim) === self) {
      const lines = this.displacedClaims.get(entryId) ?? [];
      if (!lines.some((c) => sameClaim(c["claim"], lostClaim))) {
        lines.push(lost);
        lines.splice(0, Math.max(0, lines.length - DISPLACED_PER_ENTRY));
      }
      this.displacedClaims.set(entryId, lines);
      capLines(this.displacedClaims);
      const displacedPeer = holderPeer(lostClaim);
      if (displacedPeer !== self) {
        this.fileDisplacedPull(entryId, displacedPeer);
      }
    } else if (holderPeer(lostClaim) === self) {
      if (!this.displacedHeld.has(entryId)) {
        this.displacedHeld.set(entryId, lost);
        capLines(this.displacedHeld);
      }
      const done = this.completedHere.get(entryId);
      if (done !== void 0 && done.epoch === claimNumber(lostClaim["epoch"])) {
        if (!this.displacedOwn.has(entryId)) {
          this.displacedOwn.set(entryId, { signed: lost, space: done.space, offers: 0, next: this.monotonic() });
          capLines(this.displacedOwn);
        }
      }
    }
  }
  /** Keeps a completion dropped while this peer's claim holds the entry; returns whether a displaced claim is known. */
  rememberUnproven(entryId, dto) {
    const held = this.claims.get(entryId)?.["claim"];
    if (held === void 0 || holderPeer(held) !== this.identity.peerId || !(dto["stateSig"] instanceof Uint8Array) || dto["signer"] != null && dto["signer"] === held["holder"]) {
      return false;
    }
    const lines = this.unprovenCompletions.get(entryId) ?? [];
    if (!lines.some((d) => equals(d["stateSig"], dto["stateSig"]))) {
      lines.push(dto);
      lines.splice(0, Math.max(0, lines.length - DISPLACED_PER_ENTRY));
    }
    this.unprovenCompletions.set(entryId, lines);
    capLines(this.unprovenCompletions);
    return this.displacedClaims.has(entryId);
  }
  /** Judges each completion dropped here for an entry against each claim this peer's claim displaced for it. */
  judgeDisplaced(entryId) {
    const claims = this.displacedClaims.get(entryId);
    const states = this.unprovenCompletions.get(entryId);
    if (claims === void 0 || states === void 0) {
      return;
    }
    for (const dto of [...states]) {
      for (const claim of [...claims]) {
        const holder = claim["claim"]["holder"];
        if (dto["signer"] == null || dto["signer"] === holder) {
          this.noteOutbidCompletion(entryId, claim, dto);
        }
      }
    }
  }
  /**
   * Judges a completion this replica dropped because this peer's held claim displaces the claim it was made under
   * (rule two of SPEC §7.4). While the entry is present here, a live displaced holder's authentic completion makes
   * this peer's take acknowledge it instead of doing the work again; when this peer already completed it with its
   * own work, both did the work, and it is counted once as a duplicate. A revoked holder's completion is no evidence,
   * nor is one at an epoch the ordered log decided.
   */
  noteOutbidCompletion(entryId, proof, received) {
    if (!received["completed"]) {
      return;
    }
    const displaced = proof["claim"];
    const held = this.claims.get(entryId)?.["claim"];
    const state = this.states.get(entryId);
    if (displaced["entryId"] !== entryId || held === void 0 || state === void 0 || holderPeer(held) !== this.identity.peerId || held["holder"] === displaced["holder"] || claimNumber(displaced["epoch"]) > claimNumber(held["epoch"]) || mergeClaims(this.claims.get(entryId), proof) !== this.claims.get(entryId)) {
      return;
    }
    const decided = this.logDecidedEpochs.get(entryId);
    if (decided !== void 0 && claimNumber(displaced["epoch"]) <= decided) {
      return;
    }
    const now = this.now();
    const heldEpoch = claimNumber(held["epoch"]);
    let duplicate;
    if (present(state)) {
      if (claimNumber(held["expiresAtMillis"]) <= now || claimNumber(displaced["expiresAtMillis"]) <= now || this.outbidCompletions.get(entryId) === heldEpoch) {
        return;
      }
      duplicate = false;
    } else if (state["completed"] && this.completedHere.get(entryId)?.epoch === heldEpoch) {
      duplicate = true;
    } else {
      return;
    }
    const record = received["record"] ?? state["record"];
    if (record === void 0 || record === null || record["spaceId"] !== state["record"]["spaceId"] || this.holderRevoked(proof) || !this.verifyState(received["record"] == null ? { ...received, record } : received, record, proof)) {
      return;
    }
    if (duplicate) {
      this.completedHere.delete(entryId);
      this.duplicateCompletions += 1;
    } else {
      this.outbidCompletions.set(entryId, heldEpoch);
      capLines(this.outbidCompletions);
    }
  }
  /** A state showing the entry present while one of this peer's completions of it waits to be offered: due again. */
  staleOffered(dto) {
    if (this.displacedOwn.size === 0 || dto["completed"] || !present(dto)) {
      return;
    }
    const entryId = dto["record"]?.["entryId"] ?? dto["entryId"];
    const line = typeof entryId === "string" ? this.displacedOwn.get(entryId) : void 0;
    if (line !== void 0 && this.monotonic() >= line.next) {
      this.reofferDue = true;
    }
  }
  reofferDue = false;
  /**
   * Offers again each displaced claim of this peer's that is due, as the claim delta it first travelled in, and moves
   * its next offer back (at once, then no sooner than 1 s, 2 s, 4 s ... after the previous one, at most six offers,
   * while the claim is live and younger than half the drift ceiling); drops a line that is spent.
   */
  offerDisplaced() {
    if (this.displacedOwn.size === 0) {
      return;
    }
    const mono = this.monotonic();
    const now = this.now();
    for (const [entryId, line] of [...this.displacedOwn]) {
      const claim = line.signed["claim"];
      const decided = this.logDecidedEpochs.get(entryId);
      if (line.offers >= REOFFER_MAX || claimNumber(claim["expiresAtMillis"]) <= now || now - hlcPhysical(claim["stamp"]) > MAX_HLC_SKEW_MILLIS / 2 || !this.states.has(entryId) || decided !== void 0 && claimNumber(claim["epoch"]) <= decided) {
        this.displacedOwn.delete(entryId);
        continue;
      }
      if (line.offers === 0 || this.reofferDue && mono >= line.next) {
        line.next = mono + REOFFER_BACKOFF_MILLIS * 2 ** line.offers;
        line.offers += 1;
        this.displacedReoffers += 1;
        this.send("RUMOR", rumorBody(`space:${line.space}`, `c:${entryId}:${String(claim["stamp"])}`, 6, claimDelta(entryId, line.signed)));
      }
    }
    this.reofferDue = false;
  }
  // ------------------------------------------------- targeted rounds toward displaced holders (owner decision 4)
  // As Java's ReplicatedSpace.displacedPulls (srad/agentspaces-event-loop.md §10.29, phase 6, owner decision 4 of
  // 2026-11-23): a displaced holder's completion may have one source only, the holder itself, since a replica holding
  // the better claim drops it (SPEC §11a.4), and anti-entropy repairs only a round's opener. So while this peer's take
  // of the entry is open, it opens rounds with each holder its claim displaced rather than wait for a random partner
  // pick (or, on a dial-only peer, for a pull through its seed, which drops the completion): at once, then after 1, 2,
  // 4, 8 and 16 s on the monotonic clock, at most DISPLACED_PULL_MAX rounds, ending when it learns the completion,
  // completes the entry itself, or no longer holds the claim. No wire change: a round is the usual DIGEST, sent through
  // the seed in a RELAY_FRAME when the holder is not on a link of this peer's own.
  /** Per entry this peer's claim won: the holders it displaced and the targeted rounds so far. Bounded. */
  displacedPulls = /* @__PURE__ */ new Map();
  /** Targeted anti-entropy rounds opened toward holders this peer's claim displaced (Java displacedPullRounds). */
  displacedPullRounds = 0;
  /** Files a displaced holder for the targeted rounds and brings the task forward to its next round. */
  fileDisplacedPull(entryId, holder) {
    const now = this.monotonic();
    let pull = this.displacedPulls.get(entryId);
    if (pull === void 0) {
      pull = { holders: /* @__PURE__ */ new Set(), rounds: 0, next: now };
      this.displacedPulls.set(entryId, pull);
      capLines(this.displacedPulls);
    }
    if (!pull.holders.has(holder)) {
      pull.holders.add(holder);
      if (pull.rounds > 0) {
        pull.next = Math.min(pull.next, now);
      }
    }
    const loop = this.loop;
    if (!loop.has(DISPLACED_PULL_TASK)) {
      loop.add(DISPLACED_PULL_TASK, (nowMono) => this.pullDisplacedHolders(nowMono), null);
    }
    const due = loop.dueOf(DISPLACED_PULL_TASK);
    if (due === null || pull.next < due) {
      loop.reschedule(DISPLACED_PULL_TASK, pull.next);
    }
  }
  /**
   * Opens the targeted rounds that are due and drops the lines whose take is no longer open here: this peer no longer
   * holds the claim, it has lapsed, the entry is no longer present, the displaced completion is already known, or the
   * rounds are spent. Returns the next round's deadline on the monotonic clock, or null for none.
   */
  pullDisplacedHolders(nowMono) {
    const self = this.identity.peerId;
    const wall = this.now();
    const partners = /* @__PURE__ */ new Map();
    let next2 = Number.POSITIVE_INFINITY;
    for (const [entryId, pull] of [...this.displacedPulls]) {
      const held = this.claims.get(entryId)?.["claim"];
      const state = this.states.get(entryId);
      const open = held !== void 0 && holderPeer(held) === self && state !== void 0 && present(state) && claimNumber(held["expiresAtMillis"]) > wall && this.outbidCompletions.get(entryId) !== claimNumber(held["epoch"]);
      if (!open || pull.rounds >= DISPLACED_PULL_MAX) {
        this.displacedPulls.delete(entryId);
        continue;
      }
      if (nowMono >= pull.next) {
        for (const holder of pull.holders) {
          let asked = partners.get(holder);
          if (asked === void 0) {
            asked = /* @__PURE__ */ new Set();
            partners.set(holder, asked);
          }
          asked.add(entryId);
        }
        pull.next = nowMono + REOFFER_BACKOFF_MILLIS * 2 ** pull.rounds;
        pull.rounds += 1;
      }
      next2 = Math.min(next2, pull.next);
    }
    for (const [holder, entryIds] of partners) {
      this.displacedPullRounds += 1;
      try {
        this.targetedRound(holder, entryIds);
      } catch {
      }
    }
    return Number.isFinite(next2) ? next2 : null;
  }
  /**
   * One anti-entropy round with a named member (Java GossipBus.antiEntropyWith): a text DIGEST of the asked entries' spaces,
   * the form every member answers (a 0.6.0 one, and one under `wire.ae=2` answers it as a 0.6.0 member would), with a
   * PULL_RESP of what this peer lacks. It names the space whether this peer pulls it or only joined it, as a dial-only
   * peer does. Directly on a link of this peer's own; through the seed, which drops a frame addressed to anyone else,
   * in a RELAY_FRAME, and the holder's PULL_RESP comes back the same way.
   */
  targetedRound(holder, entryIds) {
    const digests = {};
    for (const entryId of entryIds) {
      const space = this.spaceNameOf(entryId);
      if (space !== null) {
        const text = this.warrants === null ? this.spaceDigest(space) : this.spaceTextToward(space, holder);
        if (text !== null) {
          digests[`space:${space}`] = text;
        }
      } else {
        Object.assign(digests, this.fullDigestsFor(holder));
      }
    }
    if (this.warrants !== null && Object.keys(digests).length === 0) {
      return;
    }
    this.sendAddressed("DIGEST", digestBody(digests), holder);
  }
  /** The name of the joined space an entry belongs to, or null when no joined space holds it. */
  spaceNameOf(entryId) {
    const spaceId = this.states.get(entryId)?.["record"]?.["spaceId"];
    for (const space of this.joinedSpaces) {
      if (wireSpaceId(this.group, space) === spaceId) {
        return space;
      }
    }
    return null;
  }
  /** Forgets the settle lines of collected entries. */
  forgetSettleLines(entryId) {
    this.outbidCompletions.delete(entryId);
    this.completedHere.delete(entryId);
    this.displacedClaims.delete(entryId);
    this.unprovenCompletions.delete(entryId);
    this.displacedOwn.delete(entryId);
    this.displacedHeld.delete(entryId);
    this.displacedPulls.delete(entryId);
    this.logDecidedEpochs.delete(entryId);
  }
  /**
   * Completes an entry this peer's claim holds, with no result, when the holder that claim displaced already completed
   * it (rule two of SPEC §7.4): every replica converges on one completion and the displaced holder's result stays the
   * only one. Returns whether it did; the caller then writes no result.
   */
  acknowledgeDisplacedCompletion(space, entryId, agent = null) {
    if (!this.knowsDisplacedCompletion(entryId)) {
      return false;
    }
    this.requireHeld(space, entryId, agent);
    this.completeEntry(space, entryId, agent);
    return true;
  }
  // ------------------------------------------------- replication by entry (SPEC annex I.6, §5.2, §7.2, §7.3, v0.1.35)
  // srad/replication-by-entry.md RE-L-01: the form per partner from its current card (the audit, the hashed round of
  // v0.1.17, or the full text), the audit and the fetch by id under a budget, the probe hashes split by partner kind,
  // the per-entry horizon with the view's and the writer's halves, and the acknowledgement of a collected tombstone.
  auditOn = true;
  horizonOn = true;
  /** The members whose current card carries `wire.ae=2`, `wire.hashes=1`, and `wire.horizon=1`. */
  aePeers = /* @__PURE__ */ new Set();
  hashPeers = /* @__PURE__ */ new Set();
  horizonPeers = /* @__PURE__ */ new Set();
  /** When each member's current stay with the horizon hint began, on this peer's clock (the writer's half, RE-H-04). */
  hintedSince = /* @__PURE__ */ new Map();
  /** The annex I.6 audit, both halves, and its fetch queue. */
  trieAudit = new TrieAudit({
    trieFor: (stream) => this.trieForStream(stream),
    sendDigest: (to, fields) => this.send("DIGEST", digestRecord(fields), to),
    audits: (member) => this.audits(member),
    now: () => this.now(),
    random: () => Math.random(),
    log: (message) => this.onReplicationLog?.(message),
    // D29: the audit answers, descends and fetches a stream only with members it is served to
    serves: (stream, member) => this.fullTo(stream, member),
    collects: (stream, member) => this.warrants !== null && this.servingTo(stream, member) === "COLLECT",
    withheld: (member, stream) => this.withhold("audit", member, stream)
  });
  audited = new AuditedSets({
    holding: (id, now) => this.holdingOf(id, now),
    idsOf: (spaceId) => this.idsOfSpace(spaceId),
    now: () => this.now()
  });
  /** The acknowledged lines by entry id, and how many each space holds (R7's bound is per space). */
  ackIndex = /* @__PURE__ */ new Map();
  ackCounts = /* @__PURE__ */ new Map();
  /** When each acknowledged line is forgotten: a collected tombstone's after its hold, a refusal's past its horizon. */
  ackForgetAt = /* @__PURE__ */ new Map();
  horizonModes = /* @__PURE__ */ new Map();
  stateHashes = /* @__PURE__ */ new WeakMap();
  /** The partners whose answer to a round this peer opened is awaited, so only they draw a `want`'s text. */
  expectedPulls = /* @__PURE__ */ new Set();
  /**
   * The partners a budgeted text pull went to whose answer has not come, and when it went: only such an answer's
   * remainder continues the pull. Kept apart from `expectedPulls`, which each round clears, so a pull's chain is not
   * cut by a round that starts while its answer is on the way.
   */
  budgetedPulls = /* @__PURE__ */ new Map();
  continuations = /* @__PURE__ */ new Map();
  lastForm = /* @__PURE__ */ new Map();
  probePulls = /* @__PURE__ */ new Map();
  hinted = { at: Number.NaN, value: false };
  /** Since when this peer has opened no round, as first seen by a probe: its rounds have backed off past four. */
  quietSince = null;
  /**
   * One round of the group, the unit of the horizon's hysteresis and of the probe's pacing: the founding's gossip
   * period when this peer knows it, else one second, Java's default.
   */
  gossipPeriodMillis = 1e3;
  /** How many times a round toward a member took another form than the round before it (RE-Q-REL-09). */
  formChanges = 0;
  /** Renewals that would have shortened a lease before v0.1.35 (RE-H-01); the rule kept the longer lease. */
  renewShortenings = 0;
  /** Re-offers of collected tombstones this replica acknowledged at its door (RE-H-03). */
  collectedReoffersAcknowledged = 0;
  /** What anti-entropy cost, counters that only grow (RE-F-03). */
  pacing = {
    hashedOpeningsSent: 0,
    hashedOpeningsReceived: 0,
    wantsSent: 0,
    wantsReceived: 0,
    digestTextBytesSent: 0,
    pullRespSent: 0,
    budgetedAnswers: 0,
    remainderSent: 0,
    remainderReceived: 0,
    pullContinued: 0,
    probeRounds: 0,
    remainderUnsolicited: 0
  };
  /** Where the audit logs a refusal, once per member and reason. */
  onReplicationLog = null;
  /**
   * Whether this peer advertises `wire.hashes=1` and `wire.ae=2` and audits toward members that do (on by default).
   * Off, it is a 0.6.0 member: it opens every round with the full text, ignores a hashed opening, and drops a body
   * carrying a field of annex I.6. Advertise a change with {@link introduce}.
   */
  get audit() {
    return this.auditOn;
  }
  set audit(on) {
    this.auditOn = on;
  }
  /** The budget this peer puts on its requests, in bytes (annex I.6; 4 KiB to 4 MiB, 1 MiB by default). */
  get auditBudget() {
    return this.trieAudit.budget;
  }
  set auditBudget(bytes) {
    this.trieAudit.budget = bytes;
  }
  /** The audit sessions this peer keeps open per asker (1 to 4). */
  get auditSessions() {
    return this.trieAudit.sessionsMax;
  }
  set auditSessions(sessions) {
    this.trieAudit.sessionsMax = sessions;
  }
  /**
   * `per-entry` (the default) advertises `wire.horizon=1` and lets a withdrawal be collected by its own lease once
   * every member in view advertises it too; `legacy` keeps two maximum leases. Any other value is refused, so a
   * misspelt setting never passes for the default. Advertise a change with {@link introduce}.
   */
  get horizon() {
    return this.horizonOn ? "per-entry" : "legacy";
  }
  set horizon(mode) {
    if (mode !== "per-entry" && mode !== "legacy") {
      throw new RangeError(`the horizon is "per-entry" or "legacy", not ${JSON.stringify(mode)}`);
    }
    this.horizonOn = mode === "per-entry";
  }
  /** Applies a host's replication settings; advertise a change of the hints with {@link introduce}. */
  configureReplication(options) {
    if (options.audit !== void 0) {
      if (typeof options.audit !== "boolean") {
        throw new TypeError(`audit is true or false, not ${JSON.stringify(options.audit)}`);
      }
      this.audit = options.audit;
    }
    if (options.auditBudget !== void 0) {
      this.auditBudget = options.auditBudget;
    }
    if (options.auditSessions !== void 0) {
      this.auditSessions = options.auditSessions;
    }
    if (options.horizon !== void 0) {
      this.horizon = options.horizon;
    }
  }
  /** Whether this peer audits with a member: both carry `wire.ae=2` (the member by its current card). */
  audits(member) {
    return this.auditOn && this.aePeers.has(member);
  }
  /** The form a round toward a member takes now, read from its current card; it changes only when the card does. */
  formToward(member) {
    if (!this.auditOn) {
      return "text";
    }
    return this.aePeers.has(member) ? "ae" : this.hashPeers.has(member) ? "hashes" : "text";
  }
  /** The form of the last round this peer opened with a member, or undefined before the first. */
  lastFormToward(member) {
    return this.lastForm.get(member);
  }
  /** The per-entry horizon's mode in one space (RE-H-04), as last judged. */
  horizonModeOf(space) {
    return this.horizonModes.get(wireSpaceId(this.group, space))?.mode ?? "LEGACY";
  }
  /** The figures of replication by entry, for a status page (RE-F-03, RE-Q-MNT-02). */
  replicationStatus() {
    const forms = { ae: 0, hashes: 0, text: 0 };
    for (const member of this.members.keys()) {
      forms[this.formToward(member)] += 1;
    }
    const modes = {};
    for (const [spaceId, mode] of this.horizonModes) {
      modes[spaceId] = {
        mode: mode.mode,
        engagements: mode.engagements,
        settlements: mode.settlements,
        disengagements: mode.disengagements
      };
    }
    return {
      forms,
      formChanges: this.formChanges,
      audit: this.trieAudit.signals(),
      pacing: { ...this.pacing },
      horizon: modes,
      renewShortenings: this.renewShortenings,
      collectedReoffersAcknowledged: this.collectedReoffersAcknowledged,
      acknowledged: this.refusedAck.size
    };
  }
  /** The trie of a space (by name) as the audit reads it; built on its first read. */
  spaceTrie(space) {
    return this.audited.trieFor(wireSpaceId(this.group, space));
  }
  // ---- the hints of the members' cards
  noteReplicationHints(issuer, hints) {
    this.hinted.at = Number.NaN;
    this.wakeCollector();
    const toggle = (set, on) => {
      if (on) {
        set.add(issuer);
      } else {
        set.delete(issuer);
      }
    };
    toggle(this.hashPeers, hints[HASHES_HINT] === "1");
    toggle(this.aePeers, hints[AE_HINT] === AE_LEVEL);
    const horizonHinted = hints[HORIZON_HINT] === HORIZON_LEVEL;
    toggle(this.horizonPeers, horizonHinted);
    if (!horizonHinted) {
      this.hintedSince.delete(issuer);
    } else if (!this.hintedSince.has(issuer)) {
      this.hintedSince.set(issuer, this.now());
    }
  }
  forgetReplicationHints(peer) {
    this.aePeers.delete(peer);
    this.hashPeers.delete(peer);
    this.horizonPeers.delete(peer);
    this.hintedSince.delete(peer);
    this.lastForm.delete(peer);
    this.probePulls.delete(peer);
    this.continuations.delete(peer);
    this.expectedPulls.delete(peer);
    this.budgetedPulls.delete(peer);
    this.trieAudit.memberLeft(peer);
  }
  // ---- the streams and their hashes
  heldStreams() {
    return ["ads", "view", ...STREAMS, ...[...this.pulledSpaces].map((space) => `space:${space}`)];
  }
  trieForStream(stream) {
    if (!this.servesStream(stream)) {
      return void 0;
    }
    if (!this.auditOn || !stream.startsWith("space:")) {
      return null;
    }
    return this.audited.trieFor(wireSpaceId(this.group, stream.substring("space:".length)));
  }
  /** `RevocationRegistry.digest` and `CredentialRevocationRegistry.digest`: one line per revocation, by key. */
  revocationDigest(stream) {
    const lines = [];
    for (const signed of this.revocations.exportSigned()[stream] ?? []) {
      const adBytes = signed["adBytes"];
      if (!(adBytes instanceof Uint8Array)) {
        continue;
      }
      try {
        const ad = loads(adBytes);
        const key = stream === PEER_STREAM ? `r:${String(ad["revoked"])}` : `c:${String(ad["target"]["kind"])}:${canonicalTarget(ad["target"])}`;
        lines.push([key, revocationLine(key, adBytes)]);
      } catch {
      }
    }
    lines.sort(([a], [b]) => a < b ? -1 : a > b ? 1 : 0);
    return utf8(lines.map(([, line]) => `${line}
`).join(""));
  }
  /** A held stream's text digest, the form every member without `wire.ae=2` compares. */
  textDigestOf(stream) {
    if (stream === "ads") {
      return this.adsDigest();
    }
    if (stream === "view") {
      return this.viewDigest();
    }
    if (STREAMS.includes(stream)) {
      return this.revocationDigest(stream);
    }
    return this.spaceDigest(stream.substring("space:".length));
  }
  textDigests(streams) {
    const digests = {};
    for (const stream of streams) {
      if (this.servesStream(stream)) {
        digests[stream] = this.textDigestOf(stream);
      }
    }
    return digests;
  }
  /**
   * GossipBus.fullDigests over named streams toward one member (D29): each space as it is served to the member (its
   * digest, the member's acknowledgements, or left out); {@link textDigests} outside a warranted group.
   */
  textDigestsFor(to, streams) {
    if (this.warrants === null) {
      return this.textDigests(streams);
    }
    const digests = {};
    for (const stream of streams) {
      if (!this.servesStream(stream)) {
        continue;
      }
      if (stream.startsWith("space:")) {
        const text = this.spaceTextToward(stream.substring("space:".length), to);
        if (text !== null) {
          digests[stream] = text;
        }
      } else {
        digests[stream] = this.textDigestOf(stream);
      }
    }
    return digests;
  }
  /** A stream's hash toward a partner of one kind: its trie's stream hash toward `wire.ae=2`, else its text's. */
  streamHashOf(stream, trie) {
    if (trie) {
      const audited = this.trieForStream(stream);
      if (audited) {
        return audited.streamHash();
      }
    }
    if (stream.startsWith("space:")) {
      const text = this.textOfSpace(stream.substring("space:".length));
      text.hash ??= cryptoPort().sha256(text.bytes);
      return text.hash;
    }
    return cryptoPort().sha256(this.textDigestOf(stream));
  }
  /**
   * Whether a hash a member sent names this peer's own set of a stream, compared first in the kind expected from it
   * and then in the other, since the sender chose the kind by its view of this peer's card and the two views differ
   * until the cards spread. Equal hashes of either kind mean equal sets (annex I.6), so this is never a false match.
   */
  sameStream(stream, trie, theirs) {
    if (equals(this.streamHashOf(stream, trie), theirs)) {
      return true;
    }
    if (trie) {
      return equals(this.streamHashOf(stream, false), theirs);
    }
    const audited = this.auditOn ? this.trieForStream(stream) : null;
    return audited !== null && audited !== void 0 && equals(audited.streamHash(), theirs);
  }
  // ---- the round
  expectPull(partner) {
    this.expectedPulls.delete(partner);
    this.expectedPulls.add(partner);
    while (this.expectedPulls.size > 64) {
      this.expectedPulls.delete(this.expectedPulls.values().next().value);
    }
  }
  /**
   * Opens a round with a member in the form its current card names (RE-T-03): the full text toward a member with
   * neither hint, as every round went before; a hash per stream toward `wire.hashes=1`; and toward `wire.ae=2` the
   * trie's stream hash for each space and the text's for every other stream (annex I.6).
   */
  digestTo(partner) {
    this.quietSince = this.now();
    this.continuations.delete(partner);
    const form = this.formToward(partner);
    const before = this.lastForm.get(partner);
    if (before !== void 0 && before !== form) {
      this.formChanges += 1;
    }
    this.lastForm.set(partner, form);
    if (form === "text") {
      this.send("DIGEST", digestBody(this.fullDigestsFor(partner)), partner);
      return;
    }
    this.expectPull(partner);
    const hashes = {};
    for (const stream of this.heldStreams()) {
      const served = this.warrants === null ? "FULL" : this.servingTo(stream, partner);
      if (served === "FULL") {
        hashes[stream] = this.streamHashOf(stream, form === "ae");
      } else if (served === "COLLECT") {
        hashes[stream] = EMPTY_DIGEST_HASH;
      }
    }
    if (form === "ae") {
      this.trieAudit.opening(partner);
    }
    this.pacing.hashedOpeningsSent += 1;
    this.send("DIGEST", digestRecord({ hashes }), partner);
  }
  /** A body asking for full text digests: under this peer's budget toward `wire.ae=2`, as since v0.1.17 otherwise. */
  textPull(to, digests) {
    for (const digest of Object.values(digests)) {
      this.pacing.digestTextBytesSent += digest.length;
    }
    if (!this.audits(to)) {
      return digestBody(digests);
    }
    this.awaitBudgetedPull(to);
    return digestRecord({ digests, budget: this.trieAudit.budget });
  }
  /** Notes a budgeted text pull sent to a partner, whose answer's remainder may continue it. */
  awaitBudgetedPull(partner) {
    this.budgetedPulls.delete(partner);
    this.budgetedPulls.set(partner, this.now());
    while (this.budgetedPulls.size > 64) {
      this.budgetedPulls.delete(this.budgetedPulls.keys().next().value);
    }
  }
  /**
   * Whether a PULL_RESP from a partner answers a budgeted text pull this peer sent it, within the time a late copy is
   * taken, and forgets the pull: an answer continues the pull it answers, once.
   */
  budgetedPullAnswered(from) {
    const at = this.budgetedPulls.get(from);
    if (at === void 0) {
      return false;
    }
    this.budgetedPulls.delete(from);
    return this.now() - at <= LATE_COPY_MILLIS;
  }
  /**
   * The fields of a DIGEST beside a plain text pull, each handled on its own (annex I.6): `hashes` opens a round,
   * `want` asks this peer, which opened the round, for full text, `tree` carries an audit, and a budgeted text pull or
   * `ids` draw one bounded PULL_RESP. Returns true when the body is fully handled, false when its text digests are
   * answered as a 0.6.0 member answers them. A body carrying a field of annex I.6 reaches a peer with the audit off
   * only from a sender that read a stale card; it is dropped and counted, as a member without the hint drops it.
   */
  onDigestFields(from, digest) {
    const carriesAudit = ["tree", "ids", "budget", "sketch"].some((field) => digest[field] !== void 0);
    if (carriesAudit && !this.auditOn) {
      this.trieAudit.refuse(from, null, "lacks-hint");
      return true;
    }
    if (!this.auditOn) {
      return false;
    }
    const textRound = !this.audits(from) && this.expectedPulls.has(from);
    if (digest["hashes"] !== void 0) {
      this.onOpening(from, digest["hashes"]);
    }
    const want = digest["want"];
    if (want !== void 0 && want.length > 0 && this.expectedPulls.has(from)) {
      this.pacing.wantsReceived += 1;
      const digests = this.textDigestsFor(from, want);
      this.countWithheld("want", from, want, digests);
      if (Object.keys(digests).length > 0) {
        this.send("DIGEST", this.textPull(from, digests), from);
      }
    }
    const tree = digest["tree"];
    if (tree !== void 0 && Object.keys(tree).length > 0) {
      const budget = digest["budget"] === void 0 ? null : Number(digest["budget"]);
      const fallback = this.trieAudit.onTree(from, tree, budget, textRound);
      if (fallback.length > 0) {
        const digests = this.textDigestsFor(from, fallback);
        if (Object.keys(digests).length > 0) {
          this.expectPull(from);
          this.send("DIGEST", this.textPull(from, digests), from);
        }
      }
    }
    if (digest["digests"] === null && digest["ids"] === void 0) {
      return true;
    }
    if (digest["budget"] === void 0 && digest["ids"] === void 0) {
      return false;
    }
    this.answerPull(from, digest);
    return true;
  }
  /**
   * The opening of a hashed round, as the partner: the streams both hold whose hashes differ. A space this peer audits
   * with the asker is compared by its trie and answered with its root, a session permitting; any other stream by its
   * text digest and named in `want`. Both go in one body; nothing goes when nothing differs.
   */
  onOpening(from, theirs) {
    this.pacing.hashedOpeningsReceived += 1;
    const trie = this.audits(from);
    const want = [];
    const differs = [];
    const equal = [];
    for (const stream of Object.keys(theirs).sort()) {
      const hash = theirs[stream];
      if (!(hash instanceof Uint8Array) || !this.servesStream(stream)) {
        continue;
      }
      const served = this.warrants === null ? "FULL" : this.servingTo(stream, from);
      if (served === "DELIVER") {
        if (!equals(this.streamHashOf(stream, false), hash)) {
          want.push(stream);
        }
        continue;
      }
      if (served !== "FULL") {
        this.withhold("digest", from, stream);
        continue;
      }
      const audited = trie && stream.startsWith("space:");
      if (!this.sameStream(stream, audited, hash)) {
        (audited ? differs : want).push(stream);
      } else if (audited) {
        equal.push(stream);
      }
    }
    const roots = differs.length === 0 && equal.length === 0 ? {} : this.trieAudit.roots(from, differs, equal);
    const rooted = Object.keys(roots).length > 0;
    if (want.length === 0 && !rooted) {
      return;
    }
    if (want.length > 0) {
      this.pacing.wantsSent += 1;
    }
    this.sendAddressed("DIGEST", digestRecord({
      want: want.length > 0 ? want : null,
      tree: rooted ? roots : null
    }), from);
  }
  /**
   * The PULL_RESP a body's text digests and `ids` draw, in one answer (annex I.6). Without a budget every delta goes
   * whole; with one the answer is cut to the smaller of the asker's budget and this peer's cap, the streams in the
   * order a Java member registers them (the revocations before the spaces whose records they judge), each space's
   * states in the annex's order, the first item always carried, and `remainder` counting per stream what was held and
   * left out. A budgeted fetch is always answered, even with nothing held, so the asker learns at once to ask another.
   */
  answerPull(from, digest) {
    const asked = digest["budget"] === void 0 ? null : Number(digest["budget"]);
    const cap = asked === null ? Number.POSITIVE_INFINITY : Math.min(asked, BUDGET_CEILING);
    const texts = digest["digests"] ?? {};
    const ids = digest["ids"] ?? {};
    const deltas = {};
    const remainder = asked === null ? null : {};
    let used = 32;
    let withheldHere = 0;
    const named = /* @__PURE__ */ new Set([...Object.keys(texts), ...Object.keys(ids)]);
    const order = [...STREAMS, "view", "ads"].filter((stream) => named.has(stream));
    order.push(...[...named].filter((stream) => !order.includes(stream)).sort());
    for (const stream of order) {
      const text = texts[stream];
      const wanted = ids[stream];
      const space = stream.startsWith("space:") ? stream.substring("space:".length) : null;
      if (this.warrants !== null && this.servesStream(stream) && !servingAnswers(this.servingTo(stream, from))) {
        this.withhold(text !== void 0 ? "pull" : "fetch", from, stream);
        withheldHere += 1;
        continue;
      }
      const fetch2 = wanted !== void 0 && wanted.length > 0 && space !== null && this.servesStream(stream);
      if (!this.servesStream(stream) || text === void 0 && !fetch2) {
        if (remainder !== null && wanted !== void 0) {
          remainder[stream] = 0;
        }
        continue;
      }
      const overhead = 2 * (utf8(stream).length + 9) + 9;
      let delta;
      let left = 0;
      if (space === null) {
        delta = stream === "ads" ? this.adsDeltaFor(text) : stream === "view" ? this.viewDeltaFor(text) : this.revocationDeltaFor(stream, text);
      } else {
        const answer = this.boundedSpaceDelta(space, text ?? null, text === void 0 ? wanted : null, cap - used - overhead, Object.keys(deltas).length === 0);
        delta = answer.delta;
        left = answer.left;
      }
      if (remainder !== null) {
        remainder[stream] = left;
        this.pacing.remainderSent += left;
      }
      if (delta.length > 0) {
        deltas[stream] = delta;
        used += delta.length + overhead;
      }
      if (text === void 0) {
        this.trieAudit.fetchAnswered();
      }
    }
    if (Object.keys(deltas).length === 0 && !(Object.keys(ids).length > 0 && asked !== null)) {
      return;
    }
    if (Object.keys(deltas).length === 0 && remainder !== null && Object.keys(remainder).length === 0 && withheldHere > 0) {
      return;
    }
    this.pullsAnswered += 1;
    this.pacing.pullRespSent += 1;
    if (asked !== null) {
      this.pacing.budgetedAnswers += 1;
    }
    this.sendAddressed("PULL_RESP", pullRespBody(deltas, remainder), from);
  }
  /**
   * One space's answer under a budget (annex I.6, *The fetch* and *The budget*; RE-I-06): for a text digest, every
   * state and claim it does not name; for ids, the state and claim of each named entry held. A state and its claim are
   * one item; present states go before tombstones, and claims alone last, so a budget that splits a replacement sends
   * the new revision first; within each group newest first by lease stamp, ties by id. The first item always goes.
   */
  boundedSpaceDelta(space, text, ids, budget, first) {
    const spaceId = wireSpaceId(this.group, space);
    const remote = text === null ? null : parseDigestLines(text);
    const offers = [];
    if (text !== null && this.dropBox(space)) {
      for (const { id, dto } of this.dropBoxOffers(space, text)) {
        offers.push({
          id,
          state: this.signedStateOf(id, dto),
          claim: null,
          rank: present(dto) ? 0 : 1,
          stamp: dto["leaseStamp"]
        });
      }
      return this.cutOffers(offers, budget, first);
    }
    const consider = (id) => {
      const dto = this.states.get(id);
      const state = dto !== void 0 && dto["record"]?.["spaceId"] === spaceId ? dto : void 0;
      const held = this.claims.get(id);
      const claim = held !== void 0 && held["claim"]["spaceId"] === spaceId ? held : void 0;
      let sendState = state;
      let sendClaim = claim;
      if (remote !== null) {
        const stateLine = state === void 0 ? null : `e:${id}=${this.stateHashOf(state)}`;
        if (stateLine !== null && (remote.has(stateLine) || remote.has(`a:${stateLine}`))) {
          sendState = void 0;
        }
        const claimLine = claim === void 0 ? null : `c:${id}=${claimHash(claim["claim"])}`;
        if (claimLine !== null && (remote.has(claimLine) || remote.has(`a:${claimLine}`))) {
          sendClaim = void 0;
        }
      }
      if (sendState === void 0 && sendClaim === void 0) {
        return;
      }
      offers.push({
        id,
        state: sendState === void 0 ? null : this.signedStateOf(id, sendState),
        claim: sendClaim ?? null,
        rank: sendState === void 0 ? 2 : present(sendState) ? 0 : 1,
        stamp: sendState !== void 0 ? sendState["leaseStamp"] : sendClaim["claim"]["stamp"]
      });
    };
    if (ids !== null) {
      for (const id of ids) {
        consider(id);
      }
    } else {
      for (const id of this.idsOfSpace(spaceId)) {
        consider(id);
      }
    }
    return this.cutOffers(offers, budget, first);
  }
  /** The annex's order and the budget's cut of a space's offers (ReplicatedSpace.bounded): the first item always goes. */
  cutOffers(offers, budget, first) {
    offers.sort((a, b) => a.rank - b.rank || compareHlc(b.stamp, a.stamp) || compare(utf8(a.id), utf8(b.id)));
    const states = [];
    const claims = {};
    let used = 32;
    let taken = 0;
    for (const offer of offers) {
      let size = offer.state === null ? 0 : dumps(offer.state).length;
      if (offer.claim !== null) {
        size += dumps(offer.claim).length + utf8(offer.id).length + 9;
      }
      if (used + size > budget && !(first && taken === 0)) {
        break;
      }
      used += size;
      taken += 1;
      if (offer.state !== null) {
        states.push(offer.state);
      }
      if (offer.claim !== null) {
        claims[offer.id] = offer.claim;
      }
    }
    const left = offers.length - taken;
    if (taken === 0) {
      return { delta: new Uint8Array(), left };
    }
    return { delta: dumps({ states, claims: canonicalMap(claims) }), left };
  }
  /** The stream of a fetch a PULL_RESP answers, if any; the partner's round is answered either way. */
  pullRespArrived(from, resp) {
    const named = /* @__PURE__ */ new Set([...Object.keys(resp["deltas"] ?? {}), ...Object.keys(resp["remainder"] ?? {})]);
    const fetchStream = this.auditOn ? this.trieAudit.fetchAnswer(from, named) : null;
    this.expectedPulls.delete(from);
    for (const left of Object.values(resp["remainder"] ?? {})) {
      this.pacing.remainderReceived += Number(left);
    }
    return fetchStream;
  }
  /**
   * After a PULL_RESP folded: a fetch's answer settles the body it answers, by what it carried, and asks again for
   * what it left out; a budgeted text pull that came back with a remainder continues at once.
   */
  pullRespSettled(from, resp, fetchStream, received, awaited) {
    if (fetchStream !== null) {
      const batch = this.trieAudit.settle(from, fetchStream, received);
      if (batch !== null) {
        const left = (resp["remainder"] ?? {})[fetchStream];
        this.trieAudit.fetched(from, batch, received, left === void 0 ? 0 : Number(left));
      }
    } else if (resp["remainder"] !== void 0) {
      if (!awaited) {
        this.pacing.remainderUnsolicited += 1;
        return;
      }
      this.continuePull(from, resp["remainder"]);
    }
  }
  /**
   * A budgeted text pull came back with a remainder: continue it now rather than a round later (RE-Q-PRF-03), with
   * this peer's own text digest under the same budget, which now names what the answer brought; a space this peer
   * audits with the partner continues by an audit instead, whose fetch is bounded per body. At most
   * {@link PULL_CONTINUATIONS_MAX} per partner per round; the next round carries on.
   */
  continuePull(from, remainder) {
    const text = [];
    let reopen = false;
    for (const [stream, left] of Object.entries(remainder)) {
      if (!this.servesStream(stream) || Number(left) <= 0) {
        continue;
      }
      const served = this.warrants === null ? "FULL" : this.servingTo(stream, from);
      if (served !== "FULL" && served !== "COLLECT") {
        continue;
      }
      if (served === "FULL" && this.audits(from) && stream.startsWith("space:")) {
        reopen = true;
      } else {
        text.push(stream);
      }
    }
    if (text.length === 0 && !reopen) {
      return;
    }
    const sofar = (this.continuations.get(from) ?? 0) + 1;
    this.continuations.set(from, sofar);
    if (sofar > PULL_CONTINUATIONS_MAX) {
      return;
    }
    this.pacing.pullContinued += 1;
    if (text.length > 0) {
      this.expectPull(from);
      this.send("DIGEST", this.textPull(from, this.textDigestsFor(from, text)), from);
    }
    if (reopen) {
      this.digestTo(from);
      this.continuations.set(from, sofar);
    }
  }
  // ---- probes (SPEC §5.2)
  /** The hashes a probe's answer carries toward a member of one kind: one per stream, or their root past the bound. */
  probeDigests(trie, to = null) {
    const streams = this.servedStreams(to);
    if (streams.length > PROBE_HASH_STREAMS) {
      return { root: this.rootDigest(trie, to), hashes: null };
    }
    const hashes = {};
    for (const stream of streams) {
      hashes[stream] = this.streamHashOf(stream, trie);
    }
    return { root: null, hashes };
  }
  /**
   * GossipBus.servedStates: the held streams served `FULL` to a member (D29), so a closed space's hash goes only to its
   * readers and the two sides of a pair compare the same set; every held stream toward null or outside the warrants.
   */
  servedStreams(to) {
    const held = this.heldStreams();
    return to === null || this.warrants === null ? held : held.filter((stream) => this.fullTo(stream, to));
  }
  /** SHA-256 over each stream id in Java's String order, a zero byte, its hash, and a zero byte (annex I.6). */
  rootDigest(trie, to = null) {
    const parts = [];
    for (const stream of this.servedStreams(to).sort()) {
      parts.push(utf8(stream), new Uint8Array(1), this.streamHashOf(stream, trie), new Uint8Array(1));
    }
    let size = 0;
    for (const part of parts) {
      size += part.length;
    }
    const all = new Uint8Array(size);
    let at = 0;
    for (const part of parts) {
      all.set(part, at);
      at += part.length;
    }
    return cryptoPort().sha256(all);
  }
  /**
   * A probe that carried hashes or a root (SPEC §5.2): answered with hashes of the kind the pinger reads, and when they
   * differ from this peer's on a stream both hold, a targeted round with the pinger, at most once per round per member,
   * so a persistent difference costs one round per period and no more. An absent value is no information.
   */
  onProbeHashes(from, ping, answer = (body) => this.send("ACK", body, from), bare = false) {
    const trie = this.audits(from);
    const hashes = ping["hashes"];
    const toward = this.warrants === null ? null : from;
    let mismatch = false;
    if (hashes !== void 0) {
      for (const [stream, hash] of Object.entries(hashes)) {
        if (!(hash instanceof Uint8Array) || !this.servesStream(stream)) {
          continue;
        }
        if (toward !== null && !this.fullTo(stream, from)) {
          this.withhold("probe", from, stream);
          continue;
        }
        if (!mismatch && !this.sameStream(stream, trie, hash)) {
          mismatch = true;
          if (toward === null) {
            break;
          }
        }
      }
    } else if (ping["root"] instanceof Uint8Array) {
      const root = ping["root"];
      mismatch = !equals(this.rootDigest(trie, toward), root) && !equals(this.rootDigest(!trie, toward), root);
    }
    if (bare) {
      answer(ackBody(ping["nonce"]));
    } else {
      const probe = this.probeDigests(trie, toward);
      answer(probeBody("ACK", ping["nonce"], probe.root, probe.hashes));
    }
    const now = this.now();
    if (this.quietSince === null) {
      this.quietSince = now;
    }
    if (!mismatch || now - this.quietSince < PROBE_QUIET_ROUNDS * this.roundMillis()) {
      return;
    }
    const last = this.probePulls.get(from);
    if (last !== void 0 && now - last < this.roundMillis()) {
      return;
    }
    this.probePulls.set(from, now);
    this.pacing.probeRounds += 1;
    this.digestTo(from);
  }
  // ---- the audited sets
  stateHashOf(dto) {
    let hash = this.stateHashes.get(dto);
    if (hash === void 0) {
      hash = stateHash(dto);
      this.stateHashes.set(dto, hash);
    }
    return hash;
  }
  /** What one entry id holds now: its state and claim lines unless its lease lapsed, and its acknowledged lines. */
  holdingOf(id, now) {
    const state = this.states.get(id);
    const signed = this.claims.get(id);
    const claim = signed?.["claim"];
    const acks = this.ackIndex.get(id);
    let spaceId = null;
    const recordSpace = state?.["record"]?.["spaceId"];
    if (typeof recordSpace === "string") {
      spaceId = recordSpace;
    } else if (typeof claim?.["spaceId"] === "string") {
      spaceId = claim["spaceId"];
    } else if (acks !== void 0 && acks.size > 0) {
      spaceId = this.refusedAck.get(acks.values().next().value) ?? null;
    }
    const live = state !== void 0 && present(state);
    const expiry = state === void 0 ? 0 : leaseExpiryOf(state);
    const lapsed = live && expiry <= now;
    return {
      spaceId,
      state: state === void 0 ? null : this.stateHashOf(state),
      claim: claim === void 0 ? null : claimHash(claim),
      lapsed,
      acks: acks ?? [],
      liveUntil: live && !lapsed ? expiry : null
    };
  }
  /** Every id with a state, a claim or an acknowledged line in a space. */
  idsOfSpace(spaceId) {
    const ids = /* @__PURE__ */ new Set();
    for (const [id, dto] of this.states) {
      if (dto["record"]?.["spaceId"] === spaceId) {
        ids.add(id);
      }
    }
    for (const [id, signed] of this.claims) {
      if (signed["claim"]?.["spaceId"] === spaceId) {
        ids.add(id);
      }
    }
    for (const [line, lineSpace] of this.refusedAck) {
      const id = entryIdOf(line);
      if (lineSpace === spaceId && id !== null) {
        ids.add(id);
      }
    }
    return ids;
  }
  // ---- acknowledgements (annex I.6, *The audited set*; SPEC §7.3, RE-H-03)
  ackChanged(line, before, after) {
    const id = entryIdOf(line);
    if (before !== void 0) {
      this.ackCounts.set(before, (this.ackCounts.get(before) ?? 1) - 1);
      if (id !== null) {
        const lines = this.ackIndex.get(id);
        lines?.delete(line);
        if (lines?.size === 0) {
          this.ackIndex.delete(id);
        }
      }
    }
    if (after !== void 0) {
      this.ackCounts.set(after, (this.ackCounts.get(after) ?? 0) + 1);
      if (id !== null) {
        let lines = this.ackIndex.get(id);
        if (lines === void 0) {
          lines = /* @__PURE__ */ new Set();
          this.ackIndex.set(id, lines);
        }
        lines.add(line);
      }
    } else {
      this.ackForgetAt.delete(line);
    }
    if (id !== null) {
      this.audited.touched(id);
    }
  }
  /**
   * Acknowledges a re-offered state the door refused as past its collection horizon, when this replica holds no state
   * of the entry: without it a member that keeps tombstones longer offers the state every round until it collects it
   * too. The line shares R7's bound and is forgotten five minutes after the last refusal, so it cannot keep this
   * replica's digest apart once the offerer collects; a member still holding the state earns it again. Only a state
   * whose signatures verified reaches here.
   */
  acknowledgeCollected(dto, record) {
    const entryId = String(record["entryId"]);
    if (this.states.has(entryId)) {
      return;
    }
    const line = `e:${entryId}=${this.stateHashOf(dto)}`;
    const added = !this.refusedAck.has(line);
    this.acknowledgeLine(line, String(record["spaceId"]));
    this.ackForgetAt.set(line, this.now() + COLLECTED_ACK_HOLD_MILLIS);
    this.collectBy(this.ackForgetAt.get(line));
    if (added) {
      this.collectedReoffersAcknowledged += 1;
    }
  }
  /** Schedules an acknowledgement to be forgotten at `at`, and never sooner than the hold from now. */
  forgetRefusedAfter(line, at) {
    if (this.refusedAck.has(line)) {
      this.ackForgetAt.set(line, Math.max(at, this.now() + COLLECTED_ACK_HOLD_MILLIS));
      this.collectBy(this.ackForgetAt.get(line));
    }
  }
  forgetAcknowledgements(now) {
    for (const [line, at] of [...this.ackForgetAt]) {
      if (at <= now) {
        this.refusedAck.delete(line);
      }
    }
  }
  // ---- the per-entry horizon (SPEC §7.3, RE-H-04)
  /** One round of the group: the verified founding's gossip period when this peer joined by one, else the setting. */
  roundMillis() {
    const period = this.founding?.["advertisement"]?.["gossip"]?.["period"];
    if (typeof period === "string") {
      try {
        return Math.max(1, parseDurationMillis(period));
      } catch {
      }
    }
    return this.gossipPeriodMillis;
  }
  /** Whether this peer advertises the horizon hint and every member of its view does too. */
  viewHinted(now) {
    if (this.hinted.at === now) {
      return this.hinted.value;
    }
    let value = this.horizonOn;
    if (value) {
      for (const member of this.members.keys()) {
        if (!this.horizonPeers.has(member)) {
          value = false;
          break;
        }
      }
    }
    this.hinted = { at: now, value };
    return value;
  }
  /** The rule the view allows in a space now, moving its mode (the view's half). */
  horizonRule(spaceId, now, maxLeaseMillis) {
    let mode = this.horizonModes.get(spaceId);
    if (mode === void 0) {
      mode = new HorizonMode();
      this.horizonModes.set(spaceId, mode);
    }
    return mode.judge(now, this.viewHinted(now), this.roundMillis(), maxLeaseMillis);
  }
  /** Judges the mode of every space this peer joined, once per sweep, so the hysteresis counts rounds as they pass. */
  judgeHorizons(now) {
    for (const space of this.joinedSpaces) {
      const spaceId = wireSpaceId(this.group, space);
      this.horizonRule(spaceId, now, this.longestLease.get(spaceId) ?? 0);
    }
  }
  /**
   * The writer's half: this replica vouches for a withdrawal only when every node that wrote it (each add dot's
   * replica) is this one, or a member of the view whose current card carries the hint and whose stay has lasted one
   * maximum lease plus the grace, so whatever it renewed out of sight before has lapsed and passed its lapse horizon.
   */
  vouchesFor(dto, now, maxLeaseMillis) {
    const adds = dto["adds"] ?? [];
    if (adds.length === 0) {
      return false;
    }
    const settle = Math.max(0, maxLeaseMillis) + LAPSED_GRACE_MILLIS;
    for (const dot of adds) {
      const writer = String(dot["replica"] ?? "");
      if (writer === this.identity.peerId) {
        continue;
      }
      const since = this.hintedSince.get(writer);
      if (since === void 0 || !this.members.has(writer) || since + settle > now) {
        return false;
      }
    }
    return true;
  }
  /**
   * Whether this replica collects a state now: by its kind's horizon under the rule the view allows, except that a
   * withdrawal this replica cannot vouch for keeps the later of the legacy horizon and the per-entry one, so a writer
   * leaving the view never brings a horizon closer. The sweep and the door both read this.
   */
  collectableHere(dto, now) {
    const kind = horizonKindOf(dto);
    const expiry = leaseExpiryOf(dto);
    const maxLease = this.longestLeaseOf(dto);
    if (kind !== "withdrawn") {
      return collectableAt(kind, expiry, now, maxLease, "legacy");
    }
    const spaceId = String(dto["record"]?.["spaceId"]);
    const mode = this.horizonRule(spaceId, now, maxLease);
    const rule = mode === "per-entry" && !this.vouchesFor(dto, now, maxLease) ? "legacy" : mode;
    const byRule = collectableAt(kind, expiry, now, maxLease, rule);
    if (mode === "per-entry" && rule === "legacy") {
      return byRule && collectableAt(kind, expiry, now, maxLease, "per-entry");
    }
    return byRule;
  }
  // ---- the signed copy of a joined state
  /** States this replica joined from two signed inputs, neither of which equals the join. */
  joinedStates = /* @__PURE__ */ new WeakSet();
  /** For such a join, the most advanced signed input, which anti-entropy forwards verbatim as Java's signedStates. */
  signedStates = /* @__PURE__ */ new Map();
  /**
   * Stores the join of a held state and an incoming one (ASF-017). A join equal to one input is stored as that input,
   * whose signature covers it; one equal to neither (a renewal and a completion that crossed) is stored for this
   * replica's judgements and digest, and the most advanced signed input is kept beside it to be forwarded, since the
   * join's own fields carry no signature anyone made. Before this, the join kept the held state's signature over the
   * incoming state's removes, and every member it was forwarded to refused it.
   */
  storeJoined(entryId, previous, dto) {
    if (previous === void 0) {
      this.states.set(entryId, dto);
      return;
    }
    const merged = joinStates(previous, dto);
    if (sameStateContent(merged, dto)) {
      this.states.set(entryId, dto);
      return;
    }
    if (sameStateContent(merged, previous)) {
      return;
    }
    const held = this.signedStateOf(entryId, previous);
    this.joinedStates.add(merged);
    this.states.set(entryId, merged);
    this.signedStates.set(entryId, advancesState(dto, held) ? dto : held);
  }
  /** The signed state to forward for an entry: the held state itself, or a join's most advanced signed input. */
  signedStateOf(entryId, dto) {
    return this.joinedStates.has(dto) ? this.signedStates.get(entryId) ?? dto : dto;
  }
};
function revocationDigests() {
  return Object.fromEntries(STREAMS.map((stream) => [stream, new Uint8Array()]));
}
function applicationValue(raw) {
  return raw === null ? null : readDocument(raw);
}
function isDict(value) {
  return typeof value === "object" && value !== null && !Array.isArray(value) && !(value instanceof Uint8Array) && !(value instanceof CborDouble);
}
function stateViewOf(dto, record) {
  const signer = dto["signer"] ?? null;
  const signedAt = dto["signedAt"] ?? null;
  return stateSignView(String(record["spaceId"]), String(record["entryId"]), dto["adds"] ?? [], dto["removes"] ?? [], leaseStampOf(dto), dto["leaseValue"], Boolean(dto["completed"]), signer === null ? null : String(signer), signedAt === null ? null : String(signedAt));
}
function stateOfferKey(dto, record) {
  return `state:${String(record["entryId"])}=${String(record["issued"])}/${toHex(cryptoPort().sha256(dumps(stateViewOf(dto, record))))}`;
}
function claimOfferKey(entryId, claim) {
  return `claim:${toHex(cryptoPort().sha256(dumps(canonicalClaim(claim) ?? claim)))}@${entryId}`;
}
function nameRecordless(state, itemId) {
  if (state["record"] !== null && state["record"] !== void 0 || state["entryId"] || typeof itemId !== "string") {
    return;
  }
  const parts = itemId.split(":");
  if (parts.length >= 2 && ["r", "d", "x", "c"].includes(parts[0]) && parts[1].length > 0) {
    state["entryId"] = parts[1];
  }
}
function leaseExpiryOf(dto) {
  const lease = dto["leaseValue"] ?? dto["record"]?.["lease"];
  return Number(lease?.["expiresAtMillis"] ?? 0);
}
function present(dto) {
  if (dto["completed"]) {
    return false;
  }
  const adds = dto["adds"] ?? [];
  const removes = dto["removes"] ?? [];
  if (removes.length === 0) {
    return adds.length > 0;
  }
  const removed = new Set(removes.map(dotKey));
  return adds.some((dot) => !removed.has(dotKey(dot)));
}
function horizonKindOf(dto) {
  if (dto["completed"]) {
    const adds = dto["adds"] ?? [];
    const removed = new Set((dto["removes"] ?? []).map(dotKey));
    return adds.every((dot) => removed.has(dotKey(dot))) ? "withdrawn_completed" : "completed";
  }
  return present(dto) ? "present" : "withdrawn";
}
function dotsBoundToIssuer(dto, record) {
  const issuer = String(record["issuer"]);
  const peer = issuer.substring(0, issuer.indexOf("/"));
  const dots = [...dto["adds"] ?? [], ...dto["removes"] ?? []];
  return dots.every((dot) => dot["replica"] === peer);
}
function dotKey(dot) {
  const d = dot ?? {};
  return `${String(d["replica"] ?? "")}\0${Number(d["counter"] ?? 0)}`;
}
function joinStates(previous, incoming) {
  const merged = { ...previous };
  merged["adds"] = unionDots(previous["adds"], incoming["adds"]);
  merged["removes"] = unionDots(previous["removes"], incoming["removes"]);
  if (compareHlc(incoming["leaseStamp"], previous["leaseStamp"]) > 0) {
    merged["leaseStamp"] = incoming["leaseStamp"];
    merged["leaseValue"] = incoming["leaseValue"];
  }
  merged["completed"] = Boolean(previous["completed"]) || Boolean(incoming["completed"]);
  return merged;
}
function sameStateContent(a, b) {
  const dots = (x) => Array.isArray(x) ? x.map(dotKey).sort().join("|") : "";
  return dots(a["adds"]) === dots(b["adds"]) && dots(a["removes"]) === dots(b["removes"]) && String(a["leaseStamp"]) === String(b["leaseStamp"]) && Boolean(a["completed"]) === Boolean(b["completed"]);
}
function advancesState(a, b) {
  if (Boolean(a["completed"]) !== Boolean(b["completed"])) {
    return Boolean(a["completed"]);
  }
  const removes = (x) => (x["removes"] ?? []).length;
  if (removes(a) !== removes(b)) {
    return removes(a) > removes(b);
  }
  const stamp = compareHlc(a["leaseStamp"], b["leaseStamp"]);
  if (stamp !== 0) {
    return stamp > 0;
  }
  return (a["adds"] ?? []).length >= (b["adds"] ?? []).length;
}
function unionDots(a, b) {
  const seen = /* @__PURE__ */ new Map();
  for (const dot of [...Array.isArray(a) ? a : [], ...Array.isArray(b) ? b : []]) {
    if (dot !== null && typeof dot === "object") {
      const d = dot;
      seen.set(dotKey(d), d);
    }
  }
  return [...seen.entries()].sort(([ka], [kb]) => ka < kb ? -1 : ka > kb ? 1 : 0).map(([, dot]) => dot);
}
function pruneMinute(times, now) {
  let drop = 0;
  while (drop < times.length && now - times[drop] >= 6e4) {
    drop += 1;
  }
  if (drop > 0) {
    times.splice(0, drop);
  }
  return times.length;
}

// ../../agentspaces-typescript/build/src/space.js
var UNITS = { ns: 1e-6, us: 1e-3, ms: 1, s: 1e3, m: 6e4, h: 36e5, d: 864e5 };
function durationMillis(value) {
  if (typeof value === "number") {
    return value;
  }
  const text = value.trim();
  if (text.toUpperCase().startsWith("PT")) {
    let total = 0;
    for (const [, amount, unit] of text.toUpperCase().matchAll(/([0-9.]+)([HMS])/g)) {
      total += Number(amount) * { H: 36e5, M: 6e4, S: 1e3 }[unit];
    }
    return Math.floor(total);
  }
  const m = /^([0-9]+)\s*([a-z]+)$/.exec(text);
  if (!m || !(m[2] in UNITS)) {
    throw new Error(`not a duration: ${value}`);
  }
  return Math.floor(Number(m[1]) * UNITS[m[2]]);
}
function entry(schema2) {
  return (value, _context) => {
    value.schema = schema2;
    return value;
  };
}
function schemaOf(type) {
  if (typeof type === "string") {
    return type;
  }
  if (!type.schema) {
    throw new TypeError(`${type.name} is not an @entry class and names no schema`);
  }
  return type.schema;
}
function toPayload(value) {
  return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, wireValue(v)]));
}
function wireValue(v) {
  if (typeof v === "number" && !Number.isInteger(v)) {
    return new CborDouble(v);
  }
  if (Array.isArray(v)) {
    return v.map(wireValue);
  }
  if (v !== null && typeof v === "object" && !(v instanceof Uint8Array) && !(v instanceof CborDouble)) {
    return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, wireValue(x)]));
  }
  return v;
}
function plain(value) {
  if (value instanceof CborDouble) {
    return value.value;
  }
  if (Array.isArray(value)) {
    return value.map(plain);
  }
  if (value !== null && typeof value === "object" && !(value instanceof Uint8Array)) {
    return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, plain(v)]));
  }
  return value;
}
function fromPayload(type, payload) {
  const fields = plain(payload);
  if (typeof type === "string") {
    return fields;
  }
  const instance = Object.create(type.prototype);
  return Object.assign(instance, fields);
}
var eq = (expected) => (v) => v === expected;
var oneOf = (...alternatives) => (v) => alternatives.includes(v);
var matcher = (spec) => typeof spec === "function" ? spec : eq(spec);
var ANY_TYPE = "*";
var Template = class {
  type;
  schema;
  where;
  tags;
  /**
   * @param filters clauses of the portable grammar (`"priority>=3"`, `"region in eu,us"`),
   *                judged as Java and Python judge them (JS-V-03)
   */
  constructor(type, where = {}, tags = {}, filters = []) {
    this.type = type;
    this.schema = schemaOf(type);
    this.where = [
      ...Object.entries(where).map(([k, v]) => [k, matcher(v)]),
      ...filters.map(parseFilter)
    ];
    this.tags = Object.entries(tags).map(([k, v]) => [k, matcher(v)]);
  }
  /** Whether an entry of wire type `type` is in this template's scope. */
  accepts(type) {
    return this.schema === ANY_TYPE || type === this.schema;
  }
  matches(payload, tags = {}) {
    const fields = plain(payload ?? {});
    return this.where.every(([field, test]) => test(fields[field])) && this.matchesTags(tags);
  }
  matchesTags(tags) {
    return this.tags.every(([key, test]) => test(tags?.[key]));
  }
  decode(payload) {
    return fromPayload(this.type, payload);
  }
};
var FILTER_OPS = ["!=", "<=", ">=", "=", "<", ">", " in "];
var NUMBER = /^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?$/;
function filterForm(value) {
  if (value instanceof CborDouble) {
    return filterForm(value.value);
  }
  if (typeof value === "number" || typeof value === "bigint") {
    return String(value);
  }
  return String(value);
}
function filterCompare(form, literal) {
  const f = form.trim();
  const l = literal.trim();
  if (NUMBER.test(f) && NUMBER.test(l)) {
    const a = Number(f);
    const b = Number(l);
    return a < b ? -1 : a > b ? 1 : 0;
  }
  return form < literal ? -1 : form > literal ? 1 : 0;
}
function parseFilter(clause) {
  const text = clause.trim();
  let best = -1;
  let bestOp = "";
  for (const op2 of FILTER_OPS) {
    const at = text.indexOf(op2);
    if (at >= 0 && (best < 0 || at < best || at === best && op2.length > bestOp.length)) {
      best = at;
      bestOp = op2;
    }
  }
  if (best <= 0) {
    throw new Error(`malformed field filter '${clause}'; use "field=value", "field!=value", "field<value", "field<=value", "field>value", "field>=value", or "field in a,b,c"`);
  }
  const field = text.substring(0, best).trim();
  const literal = text.substring(best + bestOp.length).trim();
  const op = bestOp.trim();
  if (op === "in") {
    const elements = literal.split(",").map((e) => e.trim());
    return [field, (value) => value !== null && value !== void 0 && elements.some((e) => filterCompare(filterForm(value), e) === 0)];
  }
  return [field, (value) => {
    if (value === null || value === void 0) {
      return op === "!=";
    }
    const c = filterCompare(filterForm(value), literal);
    switch (op) {
      case "=":
        return c === 0;
      case "!=":
        return c !== 0;
      case "<":
        return c < 0;
      case "<=":
        return c <= 0;
      case ">":
        return c > 0;
      default:
        return c >= 0;
    }
  }];
}
var WRITTEN = "WRITTEN";
var TAKEN = "TAKEN";
var COMPLETED = "COMPLETED";
var EXPIRED = "EXPIRED";
var REAPPEARED = "REAPPEARED";
var Taken = class {
  space;
  entryId;
  value;
  leaseMillis;
  constructor(space, entryId, value, leaseMillis) {
    this.space = space;
    this.entryId = entryId;
    this.value = value;
    this.leaseMillis = leaseMillis;
  }
  /**
   * Completes the take, writing `result` first (into the take space, or
   * `resultSpace`) so a caller correlating on it sees it with the completion.
   * Throws, writing nothing, when the take no longer holds the entry: its lease
   * lapsed, a better claim that reached this replica after the settle window
   * displaced it, or the entry completed meanwhile (SPEC §7.4, the settle
   * guarantee). The completion checked this before, but only after the result
   * was written, so a displaced take left a second result.
   */
  complete(result = null, lease = "1h", tags = {}, resultSpace = null) {
    this.space.peer.requireHeld(this.space.name, this.entryId, this.space.agent);
    if (this.space.peer.acknowledgeDisplacedCompletion(this.space.name, this.entryId, this.space.agent)) {
      throw new Error(`the take of ${this.entryId} acknowledged a displaced holder's completion; no result written`);
    }
    let resultId = null;
    if (result !== null) {
      resultId = (resultSpace ?? this.space).write(result, lease, tags);
    }
    this.space.peer.completeEntry(this.space.name, this.entryId, this.space.agent);
    return resultId;
  }
  /**
   * Extends the take lease to at least `lease` from now (the take's own lease again when none is given), as Java's
   * `TakenEntry.renew`: it never shortens the hold, so the new expiry is the later of the current one and now plus
   * `lease` (SPEC §7.2, v0.1.35), and a renewal that would change nothing sends nothing. Throws when the take no
   * longer holds the entry. Before v0.1.35 this renewed the entry's write lease, which only its issuer may renew.
   */
  renew(lease = null) {
    if (this.released) {
      throw new Error(`the take of ${this.entryId} was released; it holds nothing to renew`);
    }
    const millis = lease === null ? this.leaseMillis : durationMillis(lease);
    this.space.peer.renewClaim(this.space.name, this.entryId, millis, this.space.agent);
  }
  /**
   * Gives the entry back: this take renews it no more and lets its take lease lapse, after which the entry reappears
   * for other takers, as Java's taker does. No shorter lease can travel, since a renewal never shortens and the claim
   * lattice keeps the later of two equal claims' expiries, so the release is the lapse. A caller that wanted it back
   * sooner takes with a shorter lease.
   */
  release() {
    this.released = true;
  }
  released = false;
};
var currentTake = contextStore();
var Subscription = class extends Emitter {
  space;
  key;
  expiry = null;
  leaseMillis = null;
  closed = false;
  constructor(space, key) {
    super();
    this.space = space;
    this.key = key;
  }
  /** Whether the subscription is still delivering. */
  get open() {
    return !this.closed;
  }
  /**
   * Extends the lease to at least `lease` from now (the same length again when none is given), never shorter (SPEC
   * §7.2, v0.1.35, as a write lease): the subscription lapses at the later of its current expiry and now plus `lease`.
   * A lapsed subscription stays closed.
   */
  renew(lease = null) {
    if (this.closed) {
      return;
    }
    const millis = lease === null ? this.leaseMillis : durationMillis(lease);
    if (millis === null) {
      return;
    }
    this.leaseMillis = millis;
    const now = this.space.peer.now();
    const until = Math.max(this.expiresAt ?? Number.NEGATIVE_INFINITY, now + millis);
    if (this.expiry !== null && until === this.expiresAt) {
      return;
    }
    this.expiresAt = until;
    const timers = this.space.peer.timers;
    if (this.expiry !== null) {
      timers.clearTimeout(this.expiry);
    }
    this.expiry = timers.setTimeout(() => {
      this.expiry = null;
      this.close("lapsed");
    }, until - now);
  }
  /** When the subscription lapses, on the peer's clock; null for a watch without a lease. */
  expiresAt = null;
  close(reason = "closed") {
    if (this.closed) {
      return;
    }
    this.closed = true;
    if (this.expiry !== null) {
      this.space.peer.timers.clearTimeout(this.expiry);
      this.expiry = null;
    }
    this.space.unwatch(this.key);
    this.emit("close", reason);
  }
  /** The events as an async iterator: `for await (const e of space.events(t))`. */
  async *[Symbol.asyncIterator]() {
    const queue = [];
    let wake = null;
    let closed = false;
    this.on("event", (e) => {
      queue.push(e);
      wake?.();
    });
    this.on("close", () => {
      closed = true;
      wake?.();
    });
    while (!closed || queue.length > 0) {
      if (queue.length === 0) {
        await new Promise((resolve) => {
          wake = resolve;
        });
        wake = null;
        continue;
      }
      yield queue.shift();
    }
  }
};
var Space = class {
  peer;
  name;
  agent;
  agentName;
  /** The AUCTION price of an entry; `0` under LEASE_RACE. */
  bidFunction = null;
  watchers = /* @__PURE__ */ new Map();
  nextKey = 0;
  spaceId;
  constructor(peer, name, agent = null, agentName = "typescript") {
    this.peer = peer;
    this.name = name;
    this.agent = agent;
    this.agentName = agentName;
    this.spaceId = spaceIdLocal(`${peer.group}/${name}`);
    peer.joinSpace(name);
    install(peer).push(this);
  }
  mine(dto) {
    return dto["record"]?.["spaceId"] === this.spaceId;
  }
  /** The agent this space acts and reads as: its own agent identity, else the peer's agent of `agentName`. */
  get reader() {
    return this.agent !== null ? this.agent.agentId : this.peer.identity.agent(this.agentName);
  }
  // ---------------------------------------------------------------- verbs
  write(value, lease = "10m", tags = {}) {
    const schema2 = schemaOf(value.constructor);
    return this.peer.writeEntry(this.name, schema2, toPayload(value), this.agentName, durationMillis(lease), this.agent, tags);
  }
  /** Every live entry matching the template, with its metadata. */
  entries(template, limit = 100, includeTaken = true) {
    const readable = this.peer.readableBy(this.reader, this.name);
    const now = this.peer.now();
    const found = [];
    for (const [entryId, dto] of this.peer.states) {
      const record = dto["record"] ?? {};
      if (!template.accepts(record["type"]) || !this.mine(dto) || !present(dto)) {
        continue;
      }
      if (readable !== null && !readable(dto)) {
        continue;
      }
      const expires = leaseExpiryOf(dto);
      if (expires <= now) {
        continue;
      }
      const raw = this.peer.payloadOf(dto);
      const read = raw === null ? null : readDocument(raw);
      if (read === null) {
        continue;
      }
      const payload = read.value;
      const tags = record["tags"] ?? {};
      if (!template.matches(payload, tags)) {
        continue;
      }
      const claim = this.peer.claims.get(entryId)?.["claim"];
      const taken = claim !== void 0 && Number(claim["expiresAtMillis"] ?? 0) > now;
      if (taken && !includeTaken) {
        continue;
      }
      found.push({
        entryId,
        value: template.decode(payload),
        tags: { ...tags },
        issuer: String(record["issuer"]),
        type: String(record["type"]),
        expiresAtMillis: expires,
        completed: false,
        taken
      });
      if (found.length >= limit) {
        break;
      }
    }
    return found;
  }
  readAll(template, limit = 100) {
    return this.entries(template, limit).map((e) => e.value);
  }
  /** The first match, waiting up to `timeout` (pulling the space) for one. */
  async read(template, timeout = null) {
    const deadline = this.peer.monotonic() + (timeout === null ? 0 : durationMillis(timeout));
    let pulledAt = Number.NEGATIVE_INFINITY;
    for (; ; ) {
      const found = this.entries(template, 1);
      if (found.length > 0) {
        return found[0].value;
      }
      const now = this.peer.monotonic();
      if (now >= deadline) {
        return null;
      }
      if (now - pulledAt >= 600) {
        pulledAt = now;
        this.peer.pullSpace(this.name);
      }
      await this.peer.awaitFold(Math.min(600, deadline - now));
    }
  }
  /**
   * An exclusive take of one matching entry under the space's strategy; the bid function prices it under AUCTION.
   * The take waits a 600 ms settle window and then up to 300 ms for a last pull to fold before it judges its claim,
   * so its lease must be longer than 900 ms (a shorter one throws a RangeError); leave a margin for late timers.
   */
  async take(template, lease = "1m", timeout = "15s") {
    const millis = durationMillis(lease);
    const entryId = await this.peer.takeEntry(this.name, template.schema, this.agentName, millis, 600, durationMillis(timeout), this.agent, null, (payload2, tags) => template.matches(payload2, tags), this.bidFunction ?? 0);
    if (entryId === null) {
      return null;
    }
    const payload = loads(this.peer.payloadOf(this.peer.states.get(entryId)) ?? new Uint8Array([246]));
    return new Taken(this, entryId, template.decode(payload), millis);
  }
  /**
   * Delivers WRITTEN, TAKEN, and COMPLETED events for matching entries as
   * they fold, once per entry and kind, as `"event"` on the subscription.
   */
  watch(template, listener) {
    const key = this.nextKey++;
    const subscription = new Subscription(this, key);
    if (listener) {
      subscription.on("event", listener);
    }
    this.watchers.set(key, {
      template,
      judged: /* @__PURE__ */ new Map(),
      emit: (e) => subscription.emit("event", e)
    });
    this.peer.loop.wake(SPACE_SWEEP_TASK);
    return subscription;
  }
  /** The matching events as an async iterator, until the subscription is closed. */
  events(template) {
    return this.watch(template);
  }
  /**
   * The leased push subscription of the Java space (JS-V-01): events reach
   * `listener` as they fold, and the subscription lapses after `lease` unless
   * renewed. A watch that outlives its owner never leaks: the lease ends it.
   */
  notify(template, listener, lease = "1h") {
    const subscription = this.watch(template, listener);
    subscription.renew(lease);
    return subscription;
  }
  unwatch(key) {
    this.watchers.delete(key);
  }
  // ---------------------------------------------------------------- events
  /**
   * Delivers one event of an entry to every watcher that has not judged it yet. The marks come
   * first: when every watcher has judged the event, the space neither reads nor decodes the payload
   * (HLC round five, 2026-11-08: a live console page spent 95% of its main thread decoding lapsed
   * entries it had already reported).
   */
  deliver(dto, kind, mark = kind) {
    const record = dto["record"] ?? {};
    const entryId = String(record["entryId"]);
    const judging = [];
    for (const watcher of this.watchers.values()) {
      if (watcher.template.accepts(record["type"]) && !watcher.judged.get(entryId)?.has(mark)) {
        judging.push(watcher);
      }
    }
    if (judging.length === 0) {
      return true;
    }
    if (!this.peer.readsEntry(this.reader, this.name, dto)) {
      for (const { judged } of judging) {
        judged.set(entryId, (judged.get(entryId) ?? /* @__PURE__ */ new Set()).add(mark));
      }
      return true;
    }
    const raw = this.peer.payloadOf(dto);
    if (raw === null) {
      return false;
    }
    const read = readDocument(raw);
    if (read === null) {
      for (const { judged } of judging) {
        judged.set(entryId, (judged.get(entryId) ?? /* @__PURE__ */ new Set()).add(mark));
      }
      return true;
    }
    const payload = read.value;
    const tags = record["tags"] ?? {};
    for (const { template, judged, emit } of judging) {
      const marks = judged.get(entryId) ?? /* @__PURE__ */ new Set();
      judged.set(entryId, marks.add(mark));
      if (!template.matches(payload, tags)) {
        continue;
      }
      emit({ kind, entry: {
        entryId,
        value: template.decode(payload),
        tags: { ...tags },
        issuer: String(record["issuer"]),
        type: String(record["type"]),
        expiresAtMillis: leaseExpiryOf(dto),
        completed: kind === COMPLETED,
        taken: kind === TAKEN
      } });
    }
    return true;
  }
  /**
   * WRITTEN or COMPLETED for a state that folds present or completed. A withdrawn state announces nothing
   * (HLC round five, 2026-11-08) unless it withdraws an entry this replica held present: a cancel then raises
   * EXPIRED, the kind a lapse raises, as Java's ReplicatedSpace and LocalSpace raise it, once per watcher with
   * the sweep's EXPIRED (core cancel events, 2026-11-09).
   */
  onStateFolded(dto, previous) {
    if (!this.mine(dto)) {
      return;
    }
    if (dto["completed"] || present(dto)) {
      this.deliver(dto, dto["completed"] ? COMPLETED : WRITTEN);
      if (present(dto) && this.watchers.size > 0) {
        sweepBy(this.peer, leaseExpiryOf(dto));
      }
    } else if (previous !== void 0 && present(previous)) {
      this.deliver(dto, EXPIRED);
    }
  }
  /**
   * TAKEN once per claim epoch while the claim is in force, as Java's ReplicatedSpace fires it (HLC
   * round six, 2026-11-08, R9): a later take of an entry whose earlier take lapsed is heard again, and
   * a claim already expired announces nothing.
   */
  onClaimFolded(entryId) {
    const dto = this.peer.states.get(entryId);
    const claim = this.peer.claims.get(entryId)?.["claim"];
    if (dto === void 0 || claim === void 0 || !this.mine(dto) || !present(dto) || Number(claim["expiresAtMillis"]) <= this.peer.now()) {
      return;
    }
    this.deliver(dto, TAKEN, `${TAKEN}:${String(claim["epoch"])}`);
    if (this.watchers.size > 0) {
      sweepBy(this.peer, Number(claim["expiresAtMillis"]));
    }
  }
  /** Forgets what every watcher judged of entries the replica collected (SPEC §7.3, HLC round five, 2026-11-08). */
  onCollected(entryIds) {
    for (const { judged } of this.watchers.values()) {
      for (const entryId of entryIds) {
        judged.delete(entryId);
      }
    }
  }
  /**
   * EXPIRED once per present entry whose lease (renewed or not) lapsed; REAPPEARED once per lapsed
   * claim epoch. A lapse every watcher already judged costs a lookup and no decode (HLC round five,
   * 2026-11-08).
   */
  sweep() {
    if (this.watchers.size === 0) {
      return null;
    }
    const now = this.peer.now();
    let next2 = null;
    const due = (at) => {
      next2 = next2 === null ? at : Math.min(next2, at);
    };
    for (const [entryId, dto] of this.peer.states) {
      if (!this.mine(dto) || !present(dto)) {
        continue;
      }
      const expiry = leaseExpiryOf(dto);
      if (expiry <= now) {
        if (!this.deliver(dto, EXPIRED)) {
          due(now + SWEEP_RETRY_MILLIS);
        }
        continue;
      }
      due(expiry);
      const claim = this.peer.claims.get(entryId)?.["claim"];
      if (claim !== void 0) {
        const lapse = Number(claim["expiresAtMillis"] ?? 0);
        if (lapse <= now) {
          if (!this.deliver(dto, REAPPEARED, `${REAPPEARED}:${String(claim["epoch"])}`)) {
            due(now + SWEEP_RETRY_MILLIS);
          }
        } else {
          due(lapse);
        }
      }
    }
    return next2;
  }
};
var SWEEP_RETRY_MILLIS = 1e3;
var SPACE_SWEEP_TASK = "space-sweep";
function sweepBy(peer, wallMillis) {
  if (!Number.isFinite(wallMillis)) {
    return;
  }
  const loop = peer.loop;
  const at = loop.now() + Math.max(0, wallMillis - peer.now());
  const current = loop.dueOf(SPACE_SWEEP_TASK);
  if (current === null || at < current) {
    loop.reschedule(SPACE_SWEEP_TASK, at);
  }
}
function install(peer) {
  const holder = peer;
  if (holder.agentspacesSpaces === void 0) {
    const spaces = [];
    holder.agentspacesSpaces = spaces;
    const previousState = peer.onState;
    const previousClaim = peer.onClaim;
    const previousCollected = peer.onCollected;
    peer.onState = (dto, previous) => {
      previousState?.(dto, previous);
      for (const s of [...spaces]) {
        s.onStateFolded(dto, previous);
      }
    };
    peer.onClaim = (entryId, signed) => {
      previousClaim?.(entryId, signed);
      for (const s of [...spaces]) {
        s.onClaimFolded(entryId);
      }
    };
    peer.onCollected = (entryIds) => {
      previousCollected?.(entryIds);
      for (const s of [...spaces]) {
        s.onCollected(entryIds);
      }
    };
    peer.loop.add(SPACE_SWEEP_TASK, (nowMono) => {
      let next2 = null;
      for (const s of [...spaces]) {
        try {
          const at = s.sweep();
          if (at !== null) {
            next2 = next2 === null ? at : Math.min(next2, at);
          }
        } catch {
          next2 = Math.min(next2 ?? Number.POSITIVE_INFINITY, peer.now() + SWEEP_RETRY_MILLIS);
        }
      }
      return next2 === null ? null : nowMono + Math.max(0, next2 - peer.now());
    }, null);
  }
  return holder.agentspacesSpaces;
}

// ../../agentspaces-typescript/build/src/capabilities/aggregate.js
var TYPE = "aspace:cap/aggregate";
var ROUND_PERIOD_MILLIS = 1e3;
var QUIET_MILLIS = 3e4;
var RETENTION_MILLIS = 60 * 6e4;
var Settle = class _Settle {
  ticks;
  tolerance;
  spanMillis;
  static FIRST = new _Settle(0, 0);
  constructor(ticks, tolerance, spanMillis = null) {
    this.ticks = ticks;
    this.tolerance = tolerance;
    this.spanMillis = spanMillis;
    if (ticks < 0 || tolerance < 0 || spanMillis !== null && !(spanMillis >= 0)) {
      throw new Error("ticks, span and tolerance are not negative");
    }
  }
  /**
   * A span (`"40s"`, `"PT40S"`) settles after that long without a move; a number is the count form, read as that many
   * rounds of one second (Java's `settleTicks`).
   */
  static after(spanOrTicks, tolerance) {
    if (typeof spanOrTicks === "string") {
      return _Settle.span(durationMillis(spanOrTicks), tolerance);
    }
    return new _Settle(spanOrTicks, tolerance);
  }
  /** The span form in milliseconds. */
  static span(millis, tolerance) {
    return new _Settle(Math.ceil(Math.max(0, millis) / ROUND_PERIOD_MILLIS), tolerance, Math.max(0, millis));
  }
  stable(previous, current) {
    if (previous === null) {
      return false;
    }
    const scale = Math.max(Math.abs(previous), Math.abs(current), 1e-12);
    return Math.abs(current - previous) <= this.tolerance * scale;
  }
};
var Aggregate = class {
  pipes;
  selfToken;
  exchanged = false;
  epochs = /* @__PURE__ */ new Map();
  rosters = /* @__PURE__ */ new Map();
  extrema = /* @__PURE__ */ new Map();
  declared = /* @__PURE__ */ new Map();
  ticks = /* @__PURE__ */ new Map();
  watches = [];
  timer = null;
  /** When each epoch's estimate last moved or a share reached it, on the monotonic clock (quiet and retention). */
  activeAt = /* @__PURE__ */ new Map();
  lastEstimate = /* @__PURE__ */ new Map();
  /** Epochs forgotten after the retention, and rounds in which a quiet epoch shared nothing. */
  evicted = 0;
  quietRounds = 0;
  /** Frames heard per epoch: the evidence a settle rule needs. */
  received = /* @__PURE__ */ new Map();
  constructor(pipes, advertise = true) {
    this.pipes = pipes;
    this.selfToken = rosterToken(pipes.peer.identity.peerId);
    pipes.onCapability(TYPE, (from, payload) => this.onFrame(from, payload));
    if (advertise) {
      this.advertise();
    }
  }
  /** This node's CapabilityAdvertisement for the aggregate, in Java field order. */
  describe() {
    const peer = this.pipes.peer;
    const now = peer.now();
    return {
      id: `aspace://${peer.group}/cap/aggregate/${peer.identity.peerId}`,
      issuer: peer.identity.peerId,
      group: peer.group,
      issued: instantIso(now - now % 1e3),
      ttl: "PT15M",
      capabilityType: TYPE,
      version: "0.1",
      binding: "pipe",
      parameters: canonicalMap({ modes: "sum,avg,count,min,max" }),
      costHints: {}
    };
  }
  /** Publishes the advertisement on the ads stream, so other members' participant rules admit this node. */
  advertise() {
    this.pipes.peer.publishAd("CapabilityAdvertisement", this.describe());
  }
  /**
   * The reachable members that advertise the aggregate. A share pushed to a
   * member without one is mass lost (the receiver never mixes it back), so a
   * share goes only to a member whose advertisement is live.
   */
  participants() {
    const peer = this.pipes.peer;
    const now = peer.now();
    const advertised = new Set([...peer.ads.values()].filter((e) => e.type === "CapabilityAdvertisement" && e.expires > now && e.ad["capabilityType"] === TYPE).map((e) => e.issuer));
    return this.pipes.members().filter((m) => advertised.has(m));
  }
  /** Joins an epoch with this node's value under `mode`. */
  start(epochId, value, mode = "avg") {
    this.declared.set(epochId, mode);
    this.touch(epochId);
    if (mode === "avg" || mode === "sum") {
      const e = this.epoch(epochId);
      e.value += value;
      e.weight += 1;
    }
    if (mode === "sum" || mode === "count") {
      this.roster(epochId).add(this.selfToken);
    }
    if (mode === "min" || mode === "max") {
      this.mergeExtremum(epochId, mode === "max", value);
    }
  }
  /** The epochs this node joined or heard about. */
  knownEpochIds() {
    return this.knownEpochs();
  }
  /** The monotonic clock of the peer's timers. */
  mono() {
    const peer = this.pipes.peer;
    return typeof peer.monotonic === "function" ? peer.monotonic() : monotonicMillis();
  }
  /** Notes activity on an epoch (a start, a share heard, a move of its estimate). */
  touch(epochId) {
    this.activeAt.set(epochId, this.mono());
  }
  /** Whether an epoch is quiet: its estimate has not moved, and nothing reached it, for QUIET_MILLIS. */
  isQuiet(epochId) {
    return this.mono() - (this.activeAt.get(epochId) ?? this.mono()) >= QUIET_MILLIS;
  }
  /** Moves each epoch's activity on a move of its estimate, and forgets the epochs past their retention. */
  ageEpochs() {
    const now = this.mono();
    for (const epochId of this.knownEpochs()) {
      const estimate = this.estimate(epochId);
      const before = this.lastEstimate.get(epochId) ?? null;
      if (!this.activeAt.has(epochId) || estimate !== null && (before === null || moved2(before, estimate))) {
        this.activeAt.set(epochId, now);
      }
      this.lastEstimate.set(epochId, estimate);
      if (now - this.activeAt.get(epochId) >= RETENTION_MILLIS) {
        this.forget(epochId);
      }
    }
  }
  forget(epochId) {
    this.epochs.delete(epochId);
    this.rosters.delete(epochId);
    this.extrema.delete(epochId);
    this.declared.delete(epochId);
    this.ticks.delete(epochId);
    this.received.delete(epochId);
    this.activeAt.delete(epochId);
    this.lastEstimate.delete(epochId);
    for (const watch of this.watches) {
      watch.tracks.delete(epochId);
    }
    this.evicted += 1;
  }
  /** One protocol round: halve each push-sum mass and push the other half to one sampled member. */
  tick() {
    this.ageEpochs();
    const participants = this.participants();
    if (participants.length === 0) {
      this.exchanged = true;
      this.evaluateWatches(this.pipes.members().length === 0);
      return;
    }
    const targets = [participants[Math.floor(Math.random() * participants.length)]];
    const frames = [];
    const quiet = new Set([...this.knownEpochs()].filter((id) => this.isQuiet(id)));
    this.quietRounds += quiet.size;
    for (const [epochId, e] of this.epochs) {
      if (quiet.has(epochId)) {
        continue;
      }
      e.value /= 2;
      e.weight /= 2;
      frames.push(aggregateShareFrame(epochId, e.value, e.weight));
    }
    for (const [epochId, ex] of this.extrema) {
      if (!Number.isNaN(ex.value) && !quiet.has(epochId)) {
        frames.push(aggregateExtremumFrame(epochId, ex.max, ex.value));
      }
    }
    for (const [epochId, members] of this.rosters) {
      if (!quiet.has(epochId)) {
        frames.push(aggregateRosterFrame(epochId, [...members].sort((a, b) => a < b ? -1 : a > b ? 1 : 0)));
      }
    }
    for (const to of targets) {
      for (const frame of frames) {
        this.pipes.send(to, TYPE, dumps(frame));
      }
    }
    this.exchanged = true;
    this.evaluateWatches(false);
  }
  /**
   * Runs a round every `intervalMillis` (one second by default, Java's `ROUND_PERIOD`; it was 300 ms, which settled a
   * count-form rule more than three times sooner than Java's) on the peer's timers, until `close()`.
   */
  run(intervalMillis = ROUND_PERIOD_MILLIS) {
    if (this.timer === null) {
      this.timer = this.pipes.peer.every(intervalMillis, () => this.tick());
    }
  }
  close() {
    if (this.timer !== null) {
      this.timer.stop();
      this.timer = null;
    }
  }
  /** The current estimate under the declared mode (AVG for epochs only heard about), or null before any exchange. */
  estimate(epochId) {
    const mode = this.declared.get(epochId) ?? "avg";
    if (mode === "avg") {
      return this.mean(epochId);
    }
    if (mode === "sum") {
      const mean = this.mean(epochId);
      const n = this.rosters.get(epochId)?.size ?? 0;
      return mean === null || n === 0 ? null : mean * n;
    }
    if (mode === "count") {
      const n = this.rosters.get(epochId)?.size ?? 0;
      return n === 0 ? null : n;
    }
    const ex = this.extrema.get(epochId);
    return ex === void 0 || Number.isNaN(ex.value) ? null : ex.value;
  }
  /** Resolves when the epoch's estimate settles under the rule, on the protocol tick; null at the timeout. */
  awaitSettled(epochId, settle = Settle.FIRST, timeoutMillis = 3e4) {
    return new Promise((resolve) => {
      const timers = this.pipes.peer.timers;
      const close = this.onEstimate((e) => e === epochId, settle, (estimate) => {
        timers.clearTimeout(timer);
        close();
        resolve(estimate.value);
      });
      const timer = timers.setTimeout(() => {
        close();
        resolve(null);
      }, timeoutMillis);
    });
  }
  /** Calls `listener` once per matching epoch when its estimate has settled, evaluated on the tick. Returns a closer. */
  onEstimate(epochs, settle, listener) {
    const watch = { epochs, settle, listener, tracks: /* @__PURE__ */ new Map() };
    this.watches.push(watch);
    return () => {
      const i = this.watches.indexOf(watch);
      if (i >= 0) {
        this.watches.splice(i, 1);
      }
    };
  }
  knownEpochs() {
    return /* @__PURE__ */ new Set([...this.epochs.keys(), ...this.rosters.keys(), ...this.extrema.keys(), ...this.declared.keys()]);
  }
  /**
   * A tick counts toward a settle rule only when this node heard a frame for
   * the epoch since the track last judged it: halving keeps the local ratio,
   * so a node nobody pushes to is stable by construction and says nothing
   * about the fleet. A node with nobody to exchange with judges every tick.
   */
  evaluateWatches(alone) {
    for (const epochId of this.knownEpochs()) {
      const ticks = (this.ticks.get(epochId) ?? 0) + 1;
      this.ticks.set(epochId, ticks);
      const now = this.estimate(epochId);
      const receipts = this.received.get(epochId) ?? 0;
      for (const watch of [...this.watches]) {
        if (!watch.epochs(epochId)) {
          continue;
        }
        let track = watch.tracks.get(epochId);
        if (track === void 0) {
          track = { last: null, stable: 0, fired: false, seen: 0, movedAt: this.mono() };
          watch.tracks.set(epochId, track);
        }
        if (track.fired || now === null) {
          continue;
        }
        const span = watch.settle.spanMillis;
        if (receipts <= track.seen && !alone) {
          if (span === null || track.last === null || receipts === 0 || this.mono() - track.movedAt < span || !watch.settle.stable(track.last, now)) {
            continue;
          }
          track.stable = Math.max(track.stable, 1);
        } else {
          track.seen = receipts;
          const stable = watch.settle.stable(track.last, now);
          track.stable = stable ? track.stable + 1 : 0;
          if (!stable) {
            track.movedAt = this.mono();
          }
          track.last = now;
        }
        if (span !== null ? track.last !== null && this.mono() - track.movedAt >= span && track.stable >= 1 : track.stable >= watch.settle.ticks) {
          track.fired = true;
          const estimate = { epochId, mode: this.declared.get(epochId) ?? "avg", value: now, ticks };
          queueMicrotask(() => watch.listener(estimate));
        }
      }
    }
  }
  epoch(epochId) {
    let e = this.epochs.get(epochId);
    if (e === void 0) {
      e = { value: 0, weight: 0 };
      this.epochs.set(epochId, e);
    }
    return e;
  }
  roster(epochId) {
    let r = this.rosters.get(epochId);
    if (r === void 0) {
      r = /* @__PURE__ */ new Set();
      this.rosters.set(epochId, r);
    }
    return r;
  }
  mean(epochId) {
    const e = this.epochs.get(epochId);
    return e === void 0 || e.weight === 0 || !this.exchanged ? null : e.value / e.weight;
  }
  mergeExtremum(epochId, max, value) {
    const ex = this.extrema.get(epochId);
    if (ex === void 0) {
      this.extrema.set(epochId, { max, value });
    } else if (Number.isNaN(ex.value) || (ex.max ? value > ex.value : value < ex.value)) {
      ex.value = value;
    }
  }
  onFrame(_from, payload) {
    const frame = readRecord(payload, AGGREGATE_FRAME);
    if (frame === null) {
      return;
    }
    this.exchanged = true;
    const share = frame["share"];
    const extremum = frame["extremum"];
    const roster = frame["roster"];
    const heard = [share, extremum, frame["histogram"], roster].find((part) => part && typeof part["epochId"] === "string");
    if (heard) {
      const id = String(heard["epochId"]);
      this.received.set(id, (this.received.get(id) ?? 0) + 1);
      if (share !== null && share !== void 0) {
        this.touch(id);
      }
    }
    if (share && typeof share["epochId"] === "string") {
      const value = share["value"].value;
      const weight = share["weight"].value;
      if (Number.isFinite(value) && Number.isFinite(weight) && weight >= 0) {
        const e = this.epoch(share["epochId"]);
        e.value += value;
        e.weight += weight;
      }
    } else if (extremum && typeof extremum["epochId"] === "string") {
      this.mergeExtremum(extremum["epochId"], extremum["max"], extremum["value"].value);
    } else if (roster && typeof roster["epochId"] === "string" && roster["members"] !== null) {
      const members = this.roster(roster["epochId"]);
      for (const m of roster["members"]) {
        members.add(BigInt(m));
      }
    }
  }
};
function moved2(previous, current) {
  const scale = Math.max(Math.abs(previous), Math.abs(current), 1e-9);
  return Math.abs(current - previous) > 1e-9 * scale;
}

// ../../agentspaces-typescript/build/src/capabilities/index.js
var capabilities_exports = {};
__export(capabilities_exports, {
  ACTION_TAG: () => ACTION_TAG,
  Aggregate: () => Aggregate,
  CALLER_PEER_TAG: () => CALLER_PEER_TAG,
  CONTENT_TYPE: () => TYPE3,
  Content: () => Content,
  ContentSpillStore: () => ContentSpillStore,
  DEFAULT_PIECE_SIZE: () => DEFAULT_PIECE_SIZE,
  EMBABEL_ACTION: () => EMBABEL_ACTION,
  Fetch: () => Fetch,
  HASH_BYTES: () => HASH_BYTES,
  HOLDING_TYPE: () => HOLDING_TYPE,
  HashingEmbedder: () => HashingEmbedder,
  INLINE_TABLE_PIECES: () => INLINE_TABLE_PIECES,
  MANIFEST_TYPE: () => MANIFEST_TYPE,
  MemoryStore: () => MemoryStore,
  ORDERED_LOG_TYPE: () => ORDERED_LOG_TYPE,
  OrderedLog: () => OrderedLog,
  Pipes: () => Pipes,
  REPLY_TAG: () => REPLY_TAG,
  Refused: () => Refused,
  RemoteRefused: () => RemoteRefused,
  Semantic: () => Semantic,
  Settle: () => Settle,
  TAKE: () => TAKE2,
  actions: () => actions,
  addressTags: () => addressTags,
  base32Lower: () => base32Lower,
  cancel: () => cancel,
  claimCommand: () => claimCommand,
  clientSubmitFrame: () => clientSubmitFrame,
  contentRoot: () => contentRoot,
  cosine: () => cosine,
  decodeHave: () => decodeHave,
  encodeHave: () => encodeHave,
  hashPieces: () => hashPieces,
  haveMessage: () => haveMessage,
  holding: () => holding,
  invoke: () => invoke,
  isRoot: () => isRoot,
  javaHash: () => javaHash,
  manifest: () => manifest,
  manifestReply: () => manifestReply,
  manifestViolation: () => manifestViolation,
  manifestWant: () => manifestWant,
  piece: () => piece,
  pieceLength: () => pieceLength,
  pieceWant: () => pieceWant,
  piecesOf: () => piecesOf,
  reject: () => reject,
  sharedFields: () => sharedFields,
  textOf: () => textOf2,
  verifies: () => verifies
});

// ../../agentspaces-typescript/build/src/capabilities/pipes.js
var Pipes = class {
  peer;
  constructor(peer) {
    this.peer = peer;
  }
  onCapability(capabilityType, handler) {
    this.peer.pipeHandlers.set(capabilityType, handler);
  }
  /**
   * One frame to a member; `via` names the relays the member declared (its holding's `via` or
   * its `relay.via` hint), extending the path a dial-only peer's seed carries it along (SPEC §5.4).
   */
  send(to, capabilityType, payload, via = null) {
    this.peer.sendPipe(to, capabilityType, payload, via);
  }
  /**
   * The members a frame can reach (those that signed a frame on our
   * connection), this peer excluded. A member known only from the peers
   * stream is left out: a dial-only peer cannot address it directly.
   */
  members() {
    return [...this.peer.reachable].filter((m) => m !== this.peer.identity.peerId);
  }
  /** `n` members at random (PeerSampler.randomMembers). */
  randomMembers(n) {
    const ids = this.members();
    for (let i = ids.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [ids[i], ids[j]] = [ids[j], ids[i]];
    }
    return ids.slice(0, n);
  }
};

// ../../agentspaces-typescript/build/src/capabilities/semantic.js
var TYPE2 = "aspace:cap/semantic-discovery";
var MIN_SCORE = 0.2;
var TOKENS = /[^\p{L}\p{N}#/.-]+/u;
function javaHash(text) {
  let h = 0;
  for (let i = 0; i < text.length; i++) {
    h = Math.imul(31, h) + text.charCodeAt(i) | 0;
  }
  return h;
}
var HashingEmbedder = class {
  dimensions;
  identity = "hashing";
  constructor(dimensions = 256) {
    this.dimensions = dimensions;
    if (dimensions <= 0) {
      throw new Error("dimensions must be positive");
    }
  }
  embed(text) {
    const vector = new Array(this.dimensions).fill(0);
    if (text === null) {
      return vector;
    }
    for (const token of text.toLowerCase().split(TOKENS)) {
      if (token === "") {
        continue;
      }
      const h = javaHash(token);
      const bucket = (h % this.dimensions + this.dimensions) % this.dimensions;
      vector[bucket] += (h >>> 31 & 1) === 0 ? 1 : -1;
    }
    const norm = Math.sqrt(vector.reduce((acc, v) => acc + v * v, 0));
    return norm > 0 ? vector.map((v) => v / norm) : vector;
  }
};
function cosine(a, b) {
  if (a.length !== b.length) {
    return 0;
  }
  let dot = 0;
  let na = 0;
  let nb = 0;
  for (let i = 0; i < a.length; i++) {
    dot += a[i] * b[i];
    na += a[i] * a[i];
    nb += b[i] * b[i];
  }
  return na === 0 || nb === 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
}
var str = (v) => v === void 0 || v === null ? "" : String(v);
var join = (v) => Array.isArray(v) ? v.map(String).join(" ") : "";
function textOf2(adType, ad) {
  if (adType === "AgentCard") {
    let text = `${str(ad["description"])} ${join(ad["goals"])} ${join(ad["consumes"])} ${join(ad["produces"])}`;
    for (const action of ad["actions"] ?? []) {
      text += ` ${str(action["name"])} ${str(action["description"])}`;
    }
    return text;
  }
  if (adType === "AssetCard") {
    return `${str(ad["description"])} ${str(ad["asset"])} ${str(ad["uri"])} ${str(ad["shape"])}`;
  }
  if (adType === "ModelCard") {
    return `${str(ad["name"])} ${str(ad["version"])} ${join(ad["tasks"])} ${str(ad["modality"])} ${str(ad["engine"])} ${str(ad["licence"])}`;
  }
  if (adType === "AppCard") {
    let text = `${str(ad["name"])} ${str(ad["kind"])} ${str(ad["shape"])} ${str(ad["owner"])} ${str(ad["url"])}`;
    const origin = ad["origin"];
    if (origin !== void 0) {
      text += ` ${str(origin["system"])} ${str(origin["ref"])}`;
    }
    if (ad["formats"] !== void 0) {
      text += ` ${join(ad["formats"])}`;
    }
    return text;
  }
  if (adType === "CapabilityAdvertisement") {
    return `${str(ad["capabilityType"])} ${str(ad["binding"])} ${JSON.stringify(ad["parameters"] ?? {})}`;
  }
  if (adType === "SpaceAdvertisement") {
    return `${str(ad["spaceName"])} ${join(ad["schemaHints"])}`;
  }
  return str(ad["id"]);
}
var Semantic = class {
  pipes;
  embedder;
  nonce = 0;
  pending = /* @__PURE__ */ new Map();
  constructor(pipes, embedder = new HashingEmbedder()) {
    this.pipes = pipes;
    this.embedder = embedder;
    pipes.onCapability(TYPE2, (from, payload) => this.onFrame(from, payload));
  }
  /** Local-first ranking of the cached advertisements by cosine score. */
  query(text, limit = 10) {
    if (limit <= 0) {
      throw new Error("limit must be positive");
    }
    const q = this.embedder.embed(text);
    const now = this.pipes.peer.now();
    const matches = [];
    for (const entry2 of this.pipes.peer.ads.values()) {
      if (entry2.expires <= now) {
        continue;
      }
      const score = cosine(q, this.embedder.embed(textOf2(entry2.type, entry2.ad)));
      if (score >= MIN_SCORE) {
        matches.push({ adType: entry2.type, ad: entry2.ad, score });
      }
    }
    return matches.sort((a, b) => b.score - a.score).slice(0, limit);
  }
  /** Asks up to three members for their best matches (SemQuery), folds the hits into the cache, then ranks locally. */
  async remoteQuery(text, limit = 10, timeoutMillis = 2e3) {
    const targets = this.pipes.randomMembers(3);
    if (targets.length > 0) {
      const nonce = ++this.nonce;
      await new Promise((resolve) => {
        const timer = setTimeout(() => {
          this.pending.delete(nonce);
          resolve();
        }, timeoutMillis);
        this.pending.set(nonce, () => {
          clearTimeout(timer);
          this.pending.delete(nonce);
          resolve();
        });
        const frame = dumps({ nonce, text, limit });
        for (const target of targets) {
          this.pipes.send(target, TYPE2, frame);
        }
      });
    }
    return this.query(text, limit);
  }
  onFrame(from, payload) {
    const query = readRecord(payload, SEM_QUERY);
    if (query !== null && typeof query["text"] === "string") {
      this.answer(from, query);
      return;
    }
    const response = readRecord(payload, SEM_RESPONSE);
    if (response !== null && response["hits"] !== null) {
      for (const hit of response["hits"]) {
        if (hit["adType"]) {
          this.pipes.peer.acceptAd(hit);
        }
      }
      this.pending.get(Number(response["nonce"]))?.();
    }
  }
  answer(from, query) {
    const q = this.embedder.embed(String(query["text"]));
    const now = this.pipes.peer.now();
    const scored = [];
    for (const entry2 of this.pipes.peer.ads.values()) {
      if (entry2.expires <= now) {
        continue;
      }
      const score = cosine(q, this.embedder.embed(textOf2(entry2.type, entry2.ad)));
      if (score >= MIN_SCORE) {
        scored.push({ score, stored: entry2.stored });
      }
    }
    scored.sort((a, b) => b.score - a.score);
    const limit = Math.max(1, Math.min(query["limit"], 16));
    const hits = scored.slice(0, limit).map(({ stored }) => ({
      adType: stored["adType"],
      adBytes: stored["adBytes"],
      publicKey: stored["publicKey"],
      signature: stored["signature"]
    }));
    this.pipes.send(from, TYPE2, dumps({ nonce: query["nonce"], hits }));
  }
};

// ../../agentspaces-typescript/build/src/capabilities/remote.js
var __esDecorate = function(ctor, descriptorIn, decorators, contextIn, initializers, extraInitializers) {
  function accept(f) {
    if (f !== void 0 && typeof f !== "function") throw new TypeError("Function expected");
    return f;
  }
  var kind = contextIn.kind, key = kind === "getter" ? "get" : kind === "setter" ? "set" : "value";
  var target = !descriptorIn && ctor ? contextIn["static"] ? ctor : ctor.prototype : null;
  var descriptor = descriptorIn || (target ? Object.getOwnPropertyDescriptor(target, contextIn.name) : {});
  var _, done = false;
  for (var i = decorators.length - 1; i >= 0; i--) {
    var context = {};
    for (var p in contextIn) context[p] = p === "access" ? {} : contextIn[p];
    for (var p in contextIn.access) context.access[p] = contextIn.access[p];
    context.addInitializer = function(f) {
      if (done) throw new TypeError("Cannot add initializers after decoration has completed");
      extraInitializers.push(accept(f || null));
    };
    var result = (0, decorators[i])(kind === "accessor" ? { get: descriptor.get, set: descriptor.set } : descriptor[key], context);
    if (kind === "accessor") {
      if (result === void 0) continue;
      if (result === null || typeof result !== "object") throw new TypeError("Object expected");
      if (_ = accept(result.get)) descriptor.get = _;
      if (_ = accept(result.set)) descriptor.set = _;
      if (_ = accept(result.init)) initializers.unshift(_);
    } else if (_ = accept(result)) {
      if (kind === "field") initializers.unshift(_);
      else descriptor[key] = _;
    }
  }
  if (target) Object.defineProperty(target, contextIn.name, descriptor);
  done = true;
};
var __runInitializers = function(thisArg, initializers, value) {
  var useValue = arguments.length > 2;
  for (var i = 0; i < initializers.length; i++) {
    value = useValue ? initializers[i].call(thisArg, value) : initializers[i].call(thisArg);
  }
  return useValue ? value : void 0;
};
var TAKE2 = "take";
var EMBABEL_ACTION = "embabel-action";
var ACTION_TAG = "aspace.action";
var REPLY_TAG = "aspace.reply";
var CALLER_PEER_TAG = "aspace.caller-peer";
function addressTags(agent, actionName) {
  return { [ACTION_TAG]: `${agent.slice(agent.lastIndexOf("/") + 1)}.${actionName.split("(")[0]}` };
}
function actions(peer) {
  const found = [];
  for (const card of peer.cards()) {
    const agent = String(card["agent"]);
    const declared = card["actions"] ?? [];
    if (declared.length > 0) {
      for (const a of declared) {
        const consumes = a["consumes"] ?? [];
        const produces = a["produces"] ?? [];
        const kind = a["kind"];
        if ((kind === TAKE2 || kind === EMBABEL_ACTION) && a["space"] && consumes.length === 1 && produces.length === 1) {
          const name = String(a["name"]);
          found.push({
            card,
            agent,
            name,
            description: String(a["description"] || card["description"] || ""),
            consumes: consumes[0],
            produces: produces[0],
            space: String(a["space"]),
            tags: kind === EMBABEL_ACTION ? addressTags(agent, name) : {}
          });
        }
      }
      continue;
    }
    const bindings = card["spaceBindings"] ?? {};
    for (const consumed of card["consumes"] ?? []) {
      const space = bindings[consumed];
      for (const produced of card["produces"] ?? []) {
        if (space) {
          found.push({
            card,
            agent,
            name: `${agent.slice(agent.lastIndexOf("/") + 1)}_${consumed}`,
            description: String(card["description"] ?? ""),
            consumes: consumed,
            produces: produced,
            space: String(space)
          });
        }
      }
    }
  }
  return found;
}
function sharedFields(input, candidate) {
  return Object.entries(input).every(([k, v]) => !(k in candidate) || candidate[k] === v);
}
var Refused = (() => {
  let _classDecorators = [entry("ai.badmonkey.agentspaces.agent.remote.Refused#v1")];
  let _classDescriptor;
  let _classExtraInitializers = [];
  let _classThis;
  var Refused2 = class {
    static {
      _classThis = this;
    }
    static {
      const _metadata = typeof Symbol === "function" && Symbol.metadata ? /* @__PURE__ */ Object.create(null) : void 0;
      __esDecorate(null, _classDescriptor = { value: _classThis }, _classDecorators, { kind: "class", name: _classThis.name, metadata: _metadata }, null, _classExtraInitializers);
      Refused2 = _classThis = _classDescriptor.value;
      if (_metadata) Object.defineProperty(_classThis, Symbol.metadata, { enumerable: true, configurable: true, writable: true, value: _metadata });
      __runInitializers(_classThis, _classExtraInitializers);
    }
    v;
    unit;
    key;
    kind;
    reason;
    constructor(v = 1, unit = "", key = "", kind = "", reason = "") {
      this.v = v;
      this.unit = unit;
      this.key = key;
      this.kind = kind;
      this.reason = reason;
    }
  };
  return Refused2 = _classThis;
})();
var RemoteRefused = class extends Error {
  refused;
  constructor(refused) {
    super(`refused (${refused.kind}): ${refused.reason}`);
    this.refused = refused;
    this.name = "RemoteRefused";
  }
};
async function invoke(peer, action, value, options = {}) {
  const agent = options.agent ?? null;
  const agentName = options.agentName ?? "typescript";
  const taskSpace = new Space(peer, action.space, agent, agentName);
  const results = new Space(peer, options.resultSpace ?? action.space, agent, agentName);
  const template = new Template(options.resultType ?? action.produces);
  const input = toPayload(value);
  const baseline = new Set(results.entries(template, 1e3).map((e) => e.entryId));
  const reply = randomUuid().replaceAll("-", "");
  const tags = { ...action.tags ?? {}, [REPLY_TAG]: reply };
  const caller = peer.identity?.peerId;
  if (caller) {
    tags[CALLER_PEER_TAG] = caller;
  }
  taskSpace.write(value, options.lease ?? "10m", tags);
  const deadline = peer.monotonic() + (options.timeoutMillis ?? 3e4);
  const refusals = new Template(Refused);
  while (peer.monotonic() < deadline) {
    for (const e of results.entries(refusals, 100)) {
      if ((e.tags ?? {})[REPLY_TAG] === reply) {
        throw new RemoteRefused(e.value);
      }
    }
    for (const e of results.entries(template, 1e3)) {
      if (baseline.has(e.entryId)) {
        continue;
      }
      const tagged2 = (e.tags ?? {})[REPLY_TAG];
      if (tagged2 !== void 0 && tagged2 !== null) {
        if (tagged2 === reply) {
          return e.value;
        }
        continue;
      }
      if (sharedFields(input, toPayload(e.value))) {
        return e.value;
      }
    }
    peer.pullSpace(results.name);
    await new Promise((resolve) => peer.timers.setTimeout(() => resolve(void 0), 100));
  }
  return null;
}

// ../../agentspaces-typescript/build/src/capabilities/ordered.js
var ORDERED_LOG_TYPE = "aspace:cap/ordered-log";
var ATTEMPT_MILLIS = 3e3;
function clientSubmitFrame(command) {
  return dumps({
    requestVote: null,
    voteReply: null,
    appendEntries: null,
    appendReply: null,
    clientSubmit: { command }
  });
}
function claimCommand(entryId, claim, peerPublicRaw, signature, holderCertificate) {
  const command = { entryId, claim, holderKey: peerPublicRaw, signature };
  if (holderCertificate !== null) {
    command["holderCertificate"] = holderCertificate;
  }
  return dumps(command);
}
var OrderedLog = class {
  pipes;
  constructor(pipes) {
    this.pipes = pipes;
  }
  get peer() {
    return this.pipes.peer;
  }
  /** The log's members as their current advertisements describe them. */
  members() {
    const now = this.peer.now();
    const out = [];
    for (const entry2 of this.peer.ads.values()) {
      if (entry2.type !== "CapabilityAdvertisement" || entry2.expires <= now || entry2.ad["capabilityType"] !== ORDERED_LOG_TYPE) {
        continue;
      }
      const parameters = entry2.ad["parameters"] ?? {};
      let leaseUntil = null;
      try {
        leaseUntil = parameters["leaseUntil"] == null ? null : parseInstantMillis(parameters["leaseUntil"]);
      } catch {
        leaseUntil = null;
      }
      out.push({
        peer: entry2.issuer,
        role: String(parameters["role"] ?? ""),
        term: Number(parameters["term"] ?? 0),
        leaseUntilMillis: leaseUntil
      });
    }
    return out;
  }
  /** The leader whose lease has not lapsed, by the highest term, or null. */
  leader() {
    const now = this.peer.now();
    const leaders = this.members().filter((m) => m.role === "leader" && (m.leaseUntilMillis === null || m.leaseUntilMillis > now)).sort((a, b) => b.term - a.term);
    return leaders.length > 0 ? leaders[0].peer : null;
  }
  /**
   * Where a submit goes: the leader when this peer can reach it, else any
   * reachable member of the log, which forwards it under its leader hint.
   */
  submitTarget() {
    const leader = this.leader();
    if (leader !== null && this.peer.reachable.has(leader)) {
      return leader;
    }
    const member = this.members().find((m) => this.peer.reachable.has(m.peer));
    return member?.peer ?? null;
  }
  /** Submits one command; returns whether a target was known. */
  submit(command) {
    const target = this.submitTarget();
    if (target === null) {
      return false;
    }
    this.pipes.send(target, ORDERED_LOG_TYPE, clientSubmitFrame(command));
    return true;
  }
  /**
   * OrderedTakes.take as a client: claims a matching live entry through the
   * log and returns its id once the log committed this peer's claim for the
   * generation it asked for, or null at the timeout. The caller completes
   * the entry as after any take. A claim already submitted is waited on for
   * its whole attempt window (3 s) even past the timeout, so a take can return
   * up to that much later than `timeoutMillis`, holding the entry the log
   * granted it rather than leaving it held by nobody.
   */
  async take(space, typeName, agentName = "ts-worker", leaseMillis = 6e4, timeoutMillis = 15e3, agent = null, matches = null) {
    const peer = this.peer;
    const holder = agent !== null ? agent.agentId : peer.identity.agent(agentName);
    const spaceId = spaceIdLocal(`${peer.group}/${space}`);
    const deadline = peer.monotonic() + timeoutMillis;
    let lastPull = Number.NEGATIVE_INFINITY;
    while (peer.monotonic() < deadline) {
      if (peer.monotonic() - lastPull >= 600) {
        lastPull = peer.monotonic();
        peer.pullAds();
        peer.pullSpace(space);
      }
      await peer.awaitFold(Math.min(600, deadline - peer.monotonic()));
      const now = peer.now();
      for (const [entryId, dto] of peer.states) {
        const record = dto["record"];
        if (!record || record["type"] !== typeName || !present(dto) || record["spaceId"] !== spaceId || leaseExpiryOf(dto) <= now) {
          continue;
        }
        const current = peer.claims.get(entryId)?.["claim"];
        if (current && Number(current["expiresAtMillis"]) > now) {
          continue;
        }
        const read = readDocument(record["payload"] ?? new Uint8Array([246]));
        if (read === null) {
          continue;
        }
        const payload = read.value;
        if (matches !== null && !matches(payload ?? {}, record["tags"] ?? {})) {
          continue;
        }
        const epoch = current ? Number(current["epoch"]) + 1 : 1;
        const claim = takeClaim(entryId, spaceId, epoch, hlcNow(holder, now), holder, 0, now + leaseMillis);
        const signed = signedClaim(claim, peer.identity, agent);
        const command = claimCommand(entryId, claim, peer.identity.publicRaw, signed["signature"], signed["holderCertificate"] ?? null);
        if (!this.submit(command)) {
          break;
        }
        const attemptDeadline = peer.monotonic() + ATTEMPT_MILLIS;
        while (peer.monotonic() < attemptDeadline) {
          await peer.awaitFold(Math.min(600, attemptDeadline - peer.monotonic()));
          const decided = peer.claims.get(entryId)?.["claim"];
          if (decided && Number(decided["epoch"]) >= epoch) {
            if (decided["holder"] === holder && Number(decided["epoch"]) === epoch && !peer.states.get(entryId)?.["completed"]) {
              return entryId;
            }
            break;
          }
          if (peer.monotonic() - lastPull >= 600) {
            lastPull = peer.monotonic();
            peer.pullSpace(space);
          }
        }
        break;
      }
    }
    return null;
  }
};

// ../../agentspaces-typescript/build/src/capabilities/content.js
var TYPE3 = "aspace:cap/content-swarm";
var MANIFEST_TYPE = "ai.badmonkey.agentspaces.agent.content.Manifest#v1";
var HOLDING_TYPE = "ai.badmonkey.agentspaces.agent.content.Holding#v1";
var VERSION = 1;
var INLINE_TABLE_PIECES = 64;
var HASH_BYTES = 32;
var MIN_PIECE_SIZE = 64 * 1024;
var MAX_PIECE_SIZE = 4 * 1024 * 1024;
var DEFAULT_PIECE_SIZE = 1024 * 1024;
var MAX_HAVE_BYTES = 8 * 1024;
var RANGE_UNIT = 64 * 1024;
var PIECE_WANT = 1;
var PIECE = 2;
var HAVE = 3;
var CANCEL = 4;
var REJECT = 5;
var MANIFEST_WANT = 6;
var MANIFEST = 7;
var REASON_NOT_HELD = 1;
var REASON_OVER_BUDGET = 2;
var REASON_POLICY = 3;
var REASON_UNKNOWN_ROOT = 4;
var SEALING_NONE = "none";
var SEALING_GROUP_KEY = "group-key";
var HASHING_PLAIN = "plain";
var HASHING_SEALED = "sealed";
var LAYOUT_PIECES = "pieces";
var LAYOUT_TREE = "tree";
var B322 = "abcdefghijklmnopqrstuvwxyz234567";
var sha2563 = (data) => cryptoPort().sha256(data);
function base32Lower(data) {
  let out = "", buffer = 0, bits = 0;
  for (const b of data) {
    buffer = buffer << 8 | b;
    bits += 8;
    while (bits >= 5) {
      out += B322[buffer >>> bits - 5 & 31];
      bits -= 5;
    }
    buffer &= 65535;
  }
  if (bits > 0) {
    out += B322[buffer << 5 - bits & 31];
  }
  return out;
}
function contentRoot(table) {
  if (table.length % HASH_BYTES !== 0) {
    throw new Error("table is not a multiple of 32 bytes");
  }
  const digest = sha2563(table);
  const cid = new Uint8Array(4 + digest.length);
  cid.set([1, 85, 18, 32], 0);
  cid.set(digest, 4);
  return "b" + base32Lower(cid);
}
function isRoot(ref) {
  return typeof ref === "string" && ref.length > 1 && ref.startsWith("b");
}
function hashPieces(data, pieceSize = DEFAULT_PIECE_SIZE) {
  const n = piecesOf(data.length, pieceSize);
  const table = new Uint8Array(n * HASH_BYTES);
  for (let i = 0; i < n; i++) {
    table.set(sha2563(data.subarray(i * pieceSize, Math.min(data.length, (i + 1) * pieceSize))), i * HASH_BYTES);
  }
  return table;
}
function piecesOf(size, pieceSize) {
  return size === 0 ? 0 : Math.ceil(size / pieceSize);
}
function pieceLength(size, pieceSize, index) {
  return Math.min(pieceSize, size - index * pieceSize);
}
function verifies(table, index, piece2) {
  const start = index * HASH_BYTES;
  if (index < 0 || start + HASH_BYTES > table.length) {
    return false;
  }
  const digest = sha2563(piece2);
  for (let i = 0; i < HASH_BYTES; i++) {
    if (digest[i] !== table[start + i]) {
      return false;
    }
  }
  return true;
}
function manifest(root, size, pieceSize, table, origin, createdMillis, options = {}) {
  const attrs = options.attrs ?? null;
  return {
    v: VERSION,
    root,
    size,
    pieceSize,
    pieces: piecesOf(size, pieceSize),
    table,
    tableRef: options.tableRef ?? null,
    tableRefs: null,
    name: options.name ?? null,
    mediaType: options.mediaType ?? null,
    sealing: options.sealing ?? SEALING_NONE,
    keyEpoch: options.keyEpoch ?? null,
    hashing: options.hashing ?? HASHING_PLAIN,
    origin,
    created: createdMillis,
    attrs: attrs === null || Object.keys(attrs).length === 0 ? null : canonicalMap(attrs)
  };
}
function manifestViolation(m) {
  if (m["v"] !== VERSION) {
    return `unsupported manifest version ${String(m["v"])}`;
  }
  const ps = Number(m["pieceSize"]);
  if (!(ps >= MIN_PIECE_SIZE && ps <= MAX_PIECE_SIZE) || (ps & ps - 1) !== 0) {
    return "pieceSize is not a power of two in [64 KiB, 4 MiB]";
  }
  const size = Number(m["size"]);
  if (!(size >= 0) || Number(m["pieces"]) !== piecesOf(size, ps)) {
    return "pieces does not match ceil(size / pieceSize)";
  }
  const layout = m["layout"], tree = layout === LAYOUT_TREE;
  const table = m["table"], ref = m["tableRef"];
  if (table != null && ref != null) {
    return tree ? "at most one of table and tableRef may be present" : "exactly one of table and tableRef must be present";
  }
  if (table == null && ref == null && !tree) {
    return "exactly one of table and tableRef must be present";
  }
  if (table != null) {
    if (!(table instanceof Uint8Array)) {
      return "table is not bytes";
    }
    if (Number(m["pieces"]) > INLINE_TABLE_PIECES) {
      return "inline table above the inline bound";
    }
    if (table.length !== Number(m["pieces"]) * HASH_BYTES) {
      return "table length does not match pieces";
    }
    if (!tree && contentRoot(table) !== m["root"]) {
      return "table does not hash to the root";
    }
  }
  if (m["sealing"] !== SEALING_NONE && m["sealing"] !== SEALING_GROUP_KEY) {
    return "unknown sealing";
  }
  if (m["hashing"] !== HASHING_PLAIN && m["hashing"] !== HASHING_SEALED) {
    return "unknown hashing";
  }
  if (layout != null && layout !== LAYOUT_PIECES && layout !== LAYOUT_TREE) {
    return `unknown layout ${String(layout)}`;
  }
  if (tree && !(isCid(m["root"]) && parse(m["root"]).codec === DAG_CBOR)) {
    return "a tree manifest's root is a dag-cbor CID";
  }
  if (!isRoot(m["root"])) {
    return "root is not a content root";
  }
  return null;
}
function manifestTags(m) {
  const tags = { ...m["attrs"] ?? {} };
  tags["root"] = m["root"];
  if (typeof m["name"] === "string" && m["name"].length > 0) {
    tags["name"] = m["name"];
  } else {
    delete tags["name"];
  }
  return tags;
}
function encodeHave(have, pieces) {
  const out = [];
  let i = 0, value = false;
  while (i < pieces) {
    let run = 0;
    while (i < pieces && have.has(i) === value) {
      run += 1;
      i += 1;
    }
    while (run > 127) {
      out.push(run & 127 | 128);
      run = Math.floor(run / 128);
    }
    out.push(run);
    value = !value;
  }
  return new Uint8Array(out);
}
function decodeHave(data, pieces) {
  const have = /* @__PURE__ */ new Set();
  if (data == null) {
    for (let i2 = 0; i2 < pieces; i2++) {
      have.add(i2);
    }
    return have;
  }
  let pos = 0, i = 0, value = false;
  while (pos < data.length && i < pieces) {
    let run = 0, shift = 0;
    while (pos < data.length) {
      const b = data[pos++];
      run += (b & 127) * 2 ** shift;
      shift += 7;
      if ((b & 128) === 0) {
        break;
      }
    }
    const end = Math.min(pieces, i + run);
    if (value) {
      for (let k = i; k < end; k++) {
        have.add(k);
      }
    }
    i = end;
    value = !value;
  }
  return have;
}
function holding(root, holder, have, pieces, via = null) {
  const complete2 = pieces > 0 && have.size >= pieces;
  let encoded = complete2 ? null : encodeHave(have, pieces);
  if (encoded !== null && encoded.length > MAX_HAVE_BYTES) {
    encoded = null;
  }
  return {
    v: VERSION,
    root,
    holder,
    complete: complete2,
    have: encoded,
    count: have.size,
    via: via !== null && via.length > 0 ? [...via] : null,
    cost: null
  };
}
function holdingTags(h) {
  return { root: h["root"], holder: h["holder"] };
}
var pieceWant = (root, index, offset, length2, req) => ({ t: PIECE_WANT, root, index, offset, length: length2, req });
var piece = (root, index, offset, bytes, req) => ({ t: PIECE, root, index, offset, bytes, req });
var haveMessage = (root, have, complete2) => ({ t: HAVE, root, have, complete: complete2 });
var cancel = (root, index, req) => ({ t: CANCEL, root, index, req });
var reject = (root, index, reason) => ({ t: REJECT, root, index, reason });
var manifestWant = (root) => ({ t: MANIFEST_WANT, root });
var manifestReply = (root, record) => ({ t: MANIFEST, root, record });
var MemoryStore = class {
  kind = "memory";
  held = /* @__PURE__ */ new Map();
  pinned = /* @__PURE__ */ new Set();
  roots() {
    return new Set(this.held.keys());
  }
  manifest(root) {
    return this.held.get(root)?.manifest ?? null;
  }
  open(m) {
    const root = String(m["root"]);
    if (!this.held.has(root)) {
      this.held.set(root, { manifest: m, pieces: /* @__PURE__ */ new Map() });
    }
  }
  have(root) {
    return new Set(this.held.get(root)?.pieces.keys() ?? []);
  }
  read(root, index, offset, length2) {
    const data = this.held.get(root)?.pieces.get(index);
    if (data === void 0 || offset < 0 || offset > data.length) {
      return null;
    }
    return data.subarray(offset, Math.min(data.length, offset + length2));
  }
  write(root, index, data) {
    const h = this.held.get(root);
    if (h === void 0) {
      throw new Error(`root ${root} is not open in this store`);
    }
    if (!h.pieces.has(index)) {
      h.pieces.set(index, new Uint8Array(data));
    }
  }
  readAll(root) {
    const h = this.held.get(root);
    const n = h === void 0 ? 0 : Number(h.manifest["pieces"]);
    if (h === void 0 || h.pieces.size < n) {
      throw new Error(`root ${root} is incomplete here`);
    }
    const out = new Uint8Array(Number(h.manifest["size"]));
    let at = 0;
    for (let i = 0; i < n; i++) {
      const p = h.pieces.get(i);
      out.set(p, at);
      at += p.length;
    }
    return out;
  }
  pin(root) {
    this.pinned.add(root);
  }
  unpin(root) {
    this.pinned.delete(root);
  }
  flush() {
  }
  forget(root) {
    this.held.delete(root);
  }
};
var Source = class {
  peer;
  have;
  via;
  window = 2;
  inFlight = 0;
  rangeLength = RANGE_UNIT;
  srttMillis = -1;
  successes = 0;
  timeouts = 0;
  droppedUntil = 0;
  bytesVerified = 0;
  assignment = null;
  retry = [];
  constructor(peer, have, via) {
    this.peer = peer;
    this.have = have;
    this.via = via;
  }
};
var Fetch = class _Fetch {
  content;
  root;
  static MIN_TIMEOUT_MILLIS = 1e4;
  static MAX_WINDOW = 32;
  static TIMEOUTS_BEFORE_DROP = 3;
  static DROP_MILLIS = 6e4;
  manifest = null;
  table = null;
  verified = /* @__PURE__ */ new Set();
  sources = /* @__PURE__ */ new Map();
  outstanding = /* @__PURE__ */ new Map();
  assigned = /* @__PURE__ */ new Map();
  trace = [];
  done = false;
  failure = null;
  bytesReceived = 0;
  started = Date.now();
  holdingsReadAt = 0;
  manifestAskedAt = 0;
  /** The artifact length the fetch expects, when its caller knows it: a manifest of another length fails it at once. */
  expectedSize = null;
  scheduling = false;
  reschedule = false;
  waiters = [];
  constructor(content, root) {
    this.content = content;
    this.root = root;
  }
  get complete() {
    return this.done && this.failure === null;
  }
  /** Resolves with whether the fetch completed, within `timeoutMillis`. */
  await(timeoutMillis) {
    if (this.done) {
      return Promise.resolve(this.complete);
    }
    return new Promise((resolve) => {
      const timer = setTimeout(() => resolve(this.complete), timeoutMillis);
      this.waiters.push(() => {
        clearTimeout(timer);
        resolve(this.complete);
      });
    });
  }
  progress() {
    const pieces = this.manifest === null ? 0 : Number(this.manifest["pieces"]);
    const bytesBySource = {};
    let active = 0;
    for (const s of this.sources.values()) {
      bytesBySource[s.peer] = s.bytesVerified;
      if (s.inFlight > 0) {
        active += 1;
      }
    }
    return {
      piecesVerified: this.verified.size,
      pieces,
      bytesReceived: this.bytesReceived,
      bytesBySource,
      sourcesActive: active,
      fraction: pieces === 0 ? 0 : this.verified.size / pieces
    };
  }
  readBytes() {
    if (!this.complete) {
      throw new Error(`fetch of ${this.root} is not complete`);
    }
    return this.content.store.readAll(this.root);
  }
  cancel() {
    if (!this.done) {
      this.failure = "cancelled";
      this.finish();
    }
  }
  note(line) {
    this.trace.push(line);
    if (this.trace.length > 256) {
      this.trace.splice(0, this.trace.length - 256);
    }
  }
  fail(reason) {
    this.failure = reason;
    this.note(reason);
    this.finish();
  }
  start(m, table) {
    if (this.manifest !== null) {
      return;
    }
    this.manifest = m;
    this.table = table;
    this.content.store.open(m);
    const pieces = Number(m["pieces"]);
    for (const i of this.content.store.have(this.root)) {
      if (i < pieces) {
        this.verified.add(i);
      }
    }
    for (const i of this.verified) {
      this.bytesReceived += pieceLength(Number(m["size"]), Number(m["pieceSize"]), i);
    }
    this.note(`start: ${pieces} pieces of ${String(m["pieceSize"])} bytes, ${this.verified.size} already verified`);
    if (this.verified.size >= pieces) {
      this.finish();
      return;
    }
    this.refreshSources();
    this.schedule();
  }
  tick() {
    if (this.done || this.manifest === null) {
      return;
    }
    const now = Date.now();
    this.timeOut(now);
    if (now - this.holdingsReadAt >= 5e3) {
      this.refreshSources();
    }
    this.schedule();
  }
  refreshSources() {
    this.holdingsReadAt = Date.now();
    const pieces = Number(this.manifest["pieces"]);
    const seen = /* @__PURE__ */ new Set();
    for (const h of this.content.holdings(this.root)) {
      const peer = String(h["holder"]);
      if (peer === this.content.selfId || seen.has(peer)) {
        continue;
      }
      seen.add(peer);
      const have = h["complete"] ? decodeHave(null, pieces) : decodeHave(h["have"], pieces);
      const via = Array.isArray(h["via"]) ? h["via"].filter((v) => typeof v === "string") : [];
      const existing = this.sources.get(peer);
      if (existing !== void 0) {
        existing.have = have;
        existing.via = via.length > 0 ? via : null;
      } else if (this.sources.size < this.content.maxSessions) {
        this.sources.set(peer, new Source(peer, have, via.length > 0 ? via : null));
        this.note(`source ${peer.slice(0, 10)} (${h["complete"] ? "complete" : `${String(h["count"])} pieces`})`);
      }
    }
  }
  timeOut(now) {
    for (const [req, o] of [...this.outstanding]) {
      const limit = Math.max(_Fetch.MIN_TIMEOUT_MILLIS, o.source.srttMillis > 0 ? 8 * o.source.srttMillis : 0);
      if (now - o.sent <= limit) {
        continue;
      }
      const s = o.source;
      this.outstanding.delete(req);
      s.inFlight = Math.max(0, s.inFlight - 1);
      s.window = Math.max(1, Math.floor(s.window / 2));
      s.rangeLength = Math.max(RANGE_UNIT, Math.floor(s.rangeLength / 2));
      s.timeouts += 1;
      s.retry.unshift([o.index, o.offset, o.length]);
      if (s.timeouts >= _Fetch.TIMEOUTS_BEFORE_DROP) {
        s.droppedUntil = now + _Fetch.DROP_MILLIS;
        s.timeouts = 0;
        this.release(s);
        this.note(`source ${s.peer.slice(0, 10)} timed out ${_Fetch.TIMEOUTS_BEFORE_DROP} times; dropped for 60 s`);
      }
    }
  }
  release(s) {
    const a = s.assignment;
    if (a === null) {
      return;
    }
    s.assignment = null;
    s.retry = [];
    const holders = this.assigned.get(a.index);
    if (holders !== void 0) {
      const rest = holders.filter((x) => x !== s);
      if (rest.length === 0) {
        this.assigned.delete(a.index);
      } else {
        this.assigned.set(a.index, rest);
      }
    }
  }
  schedule() {
    if (this.scheduling) {
      this.reschedule = true;
      return;
    }
    this.scheduling = true;
    try {
      do {
        this.reschedule = false;
        this.scheduleOnce();
      } while (this.reschedule && !this.done);
    } finally {
      this.scheduling = false;
    }
  }
  scheduleOnce() {
    if (this.done || this.manifest === null) {
      return;
    }
    const now = Date.now();
    const pieces = Number(this.manifest["pieces"]);
    const availability = new Array(pieces).fill(0);
    for (const s of this.sources.values()) {
      for (const i of s.have) {
        if (i < pieces) {
          availability[i] += 1;
        }
      }
    }
    let endgame = true;
    for (let i = 0; i < pieces; i++) {
      if (!this.verified.has(i) && !this.assigned.has(i)) {
        endgame = false;
        break;
      }
    }
    const order = [...this.sources.values()].sort((a, b) => this.content.hopsTo(a.peer) - this.content.hopsTo(b.peer) || b.bytesVerified - a.bytesVerified);
    for (const s of order) {
      if (s.droppedUntil > now) {
        continue;
      }
      let granted = 0;
      while (s.inFlight < s.window && granted < s.window) {
        const range = this.nextRange(s, availability, endgame);
        if (range === null) {
          break;
        }
        const [index, offset, length2] = range;
        const req = this.content.nextReq();
        this.outstanding.set(req, { source: s, index, offset, length: length2, sent: now });
        s.inFlight += 1;
        granted += 1;
        this.content.send(s.peer, pieceWant(this.root, index, offset, length2, req), s.via);
        if (this.reschedule) {
          break;
        }
      }
    }
  }
  nextRange(s, availability, endgame) {
    if (s.retry.length > 0) {
      const [index, offset2, length3] = s.retry.shift();
      if (!this.verified.has(index) && s.assignment !== null && s.assignment.index === index) {
        return [index, offset2, length3];
      }
    }
    let a = s.assignment;
    if (a !== null && (this.verified.has(a.index) || a.units.size >= a.unitCount)) {
      this.release(s);
      a = null;
    }
    if (a === null) {
      const index = this.pick(s, availability, endgame);
      if (index < 0) {
        return null;
      }
      const m = this.manifest;
      const length3 = pieceLength(Number(m["size"]), Number(m["pieceSize"]), index);
      a = {
        index,
        length: length3,
        buffer: new Uint8Array(length3),
        units: /* @__PURE__ */ new Set(),
        unitCount: Math.ceil(length3 / RANGE_UNIT),
        next: 0
      };
      s.assignment = a;
      this.assigned.set(index, [...this.assigned.get(index) ?? [], s]);
    }
    if (a.next >= a.length) {
      return null;
    }
    const offset = a.next;
    const length2 = Math.min(s.rangeLength, a.length - offset);
    a.next += length2;
    return [a.index, offset, length2];
  }
  pick(s, availability, endgame) {
    const pieces = Number(this.manifest["pieces"]);
    let best = -1, bestCount = 1 << 30, ties = 0;
    const cold = this.verified.size === 0 && this.assigned.size === 0;
    for (let i = 0; i < pieces; i++) {
      if (this.verified.has(i) || !s.have.has(i)) {
        continue;
      }
      const holders = this.assigned.get(i);
      if (holders !== void 0 && (!endgame || holders.includes(s))) {
        continue;
      }
      const count = cold ? 0 : availability[i];
      if (count < bestCount) {
        best = i;
        bestCount = count;
        ties = 1;
      } else if (count === bestCount) {
        ties += 1;
        if (Math.floor(this.content.random() * ties) === 0) {
          best = i;
        }
      }
    }
    return best;
  }
  onPiece(sender, msg) {
    if (this.done || this.manifest === null) {
      return;
    }
    const o = this.outstanding.get(Number(msg["req"] ?? -1));
    if (o === void 0) {
      return;
    }
    this.outstanding.delete(Number(msg["req"]));
    const s = o.source;
    if (s.peer !== sender || o.index !== msg["index"] || o.offset !== msg["offset"]) {
      return;
    }
    s.inFlight = Math.max(0, s.inFlight - 1);
    const rtt = Date.now() - o.sent;
    s.srttMillis = s.srttMillis < 0 ? rtt : (s.srttMillis * 7 + rtt) / 8;
    s.timeouts = 0;
    const data = msg["bytes"] instanceof Uint8Array ? msg["bytes"] : new Uint8Array();
    const a = s.assignment;
    if (a === null || a.index !== o.index || this.verified.has(o.index)) {
      this.schedule();
      return;
    }
    if (data.length !== o.length || o.offset + o.length > a.length) {
      s.retry.unshift([o.index, o.offset, o.length]);
      this.schedule();
      return;
    }
    a.buffer.set(data, o.offset);
    for (let u = Math.floor(o.offset / RANGE_UNIT); u <= Math.floor((o.offset + o.length - 1) / RANGE_UNIT); u++) {
      a.units.add(u);
    }
    s.successes += 1;
    if (s.window < _Fetch.MAX_WINDOW) {
      s.window += 1;
    }
    const pieceSize = Number(this.manifest["pieceSize"]);
    if (s.successes % 8 === 0 && s.rangeLength < pieceSize) {
      s.rangeLength = Math.min(pieceSize, s.rangeLength * 2);
    }
    if (a.units.size >= a.unitCount) {
      this.completePiece(s, a);
    }
    this.schedule();
  }
  onReject(sender, msg) {
    const s = this.sources.get(sender);
    if (s === void 0) {
      return;
    }
    for (const [req, o] of this.outstanding) {
      if (o.source === s && o.index === msg["index"]) {
        this.outstanding.delete(req);
        s.inFlight = Math.max(0, s.inFlight - 1);
        s.retry.unshift([o.index, o.offset, o.length]);
        break;
      }
    }
    if (msg["reason"] === REASON_OVER_BUDGET || msg["reason"] === REASON_POLICY) {
      s.droppedUntil = Date.now() + _Fetch.DROP_MILLIS;
      this.note(`source ${s.peer.slice(0, 10)} rejected (${String(msg["reason"])}); dropped for a while`);
    } else {
      s.have.delete(Number(msg["index"] ?? -1));
    }
    this.release(s);
    this.schedule();
  }
  completePiece(s, a) {
    const data = a.buffer;
    if (verifies(this.table, a.index, data)) {
      this.content.store.write(this.root, a.index, data);
      this.verified.add(a.index);
      this.bytesReceived += data.length;
      s.bytesVerified += data.length;
      for (const other of this.assigned.get(a.index) ?? []) {
        if (other === s) {
          continue;
        }
        for (const [req, o] of [...this.outstanding]) {
          if (o.source === other && o.index === a.index) {
            this.outstanding.delete(req);
            other.inFlight = Math.max(0, other.inFlight - 1);
            this.content.send(other.peer, cancel(this.root, a.index, req), other.via);
          }
        }
        other.assignment = null;
        other.retry = [];
      }
      this.assigned.delete(a.index);
      s.assignment = null;
      this.content.onPieceVerified(this);
      if (this.verified.size >= Number(this.manifest["pieces"])) {
        this.finish();
      }
    } else {
      this.note(`piece ${a.index} from ${s.peer.slice(0, 10)} failed its hash; struck`);
      this.content.piecesStruck += 1;
      this.release(s);
      s.droppedUntil = Number.POSITIVE_INFINITY;
    }
  }
  finish() {
    if (this.done) {
      return;
    }
    if (this.failure === null) {
      this.note(`complete: ${this.verified.size} pieces, ${this.bytesReceived} bytes in ${Date.now() - this.started} ms`);
    }
    this.outstanding.clear();
    this.done = true;
    if (this.failure === null) {
      this.content.onComplete(this);
    }
    for (const w of this.waiters.splice(0)) {
      w();
    }
  }
};
var Content = class _Content {
  pipes;
  space;
  store;
  static HOLDING_LEASE = "2m";
  static MANIFEST_LEASE = "7d";
  peer;
  selfId;
  pieceSize;
  maxSessions;
  escalateAbove;
  random;
  mayServe;
  spaceId;
  fetches = /* @__PURE__ */ new Map();
  holderState = /* @__PURE__ */ new Map();
  req = 0;
  ticking = null;
  bytesServed = 0;
  wantsRefused = 0;
  piecesStruck = 0;
  constructor(pipes, space, store = new MemoryStore(), options = {}) {
    this.pipes = pipes;
    this.space = space;
    this.store = store;
    this.peer = pipes.peer;
    this.selfId = this.peer.identity.peerId;
    this.pieceSize = options.pieceSize ?? DEFAULT_PIECE_SIZE;
    this.maxSessions = options.maxSessions ?? 16;
    this.escalateAbove = options.escalateAbove ?? 4 * 1024 * 1024;
    this.mayServe = options.mayServe ?? null;
    this.random = options.random ?? Math.random;
    this.spaceId = spaceIdLocal(`${this.peer.group}/${space.name}`);
    pipes.onCapability(TYPE3, (from, payload) => this.onFrame(from, payload));
    this.peer.content = this;
    this.peer.spillStore = new ContentSpillStore(this);
    this.start();
  }
  // ---- wiring
  /** Publishes holdings for everything the store already holds. */
  start() {
    for (const root of this.store.roots()) {
      if (this.store.have(root).size > 0) {
        this.refreshHolding(root, true);
      }
    }
  }
  run(intervalMillis = 250) {
    if (this.ticking === null) {
      this.ticking = this.peer.every(intervalMillis, () => this.tick());
    }
  }
  stop() {
    this.ticking?.stop();
    this.ticking = null;
    this.store.flush();
  }
  nextReq() {
    this.req += 1;
    return this.req;
  }
  send(to, msg, via = null) {
    this.pipes.send(to, TYPE3, dumps(msg), via);
  }
  hopsTo(peerId) {
    return this.peer.relayFor(peerId) === null ? 0 : 1;
  }
  // ---- the replica
  records(typeName, root = null) {
    const now = this.peer.now();
    const found = [];
    for (const dto of this.peer.states.values()) {
      const record = dto["record"] ?? {};
      if (record["type"] !== typeName || !present(dto) || record["spaceId"] !== this.spaceId) {
        continue;
      }
      if (leaseExpiryOf(dto) <= now) {
        continue;
      }
      if (root !== null && (record["tags"] ?? {})["root"] !== root) {
        continue;
      }
      const payload = record["payload"];
      if (!(payload instanceof Uint8Array)) {
        continue;
      }
      try {
        const value = loads(payload);
        if (typeof value === "object" && value !== null && !(value instanceof Uint8Array) && !Array.isArray(value)) {
          found.push(value);
        }
      } catch {
      }
    }
    return found;
  }
  manifestOf(root) {
    const held = this.store.manifest(root);
    if (held !== null) {
      return held;
    }
    for (const candidate of this.records(MANIFEST_TYPE, root)) {
      if (manifestViolation(candidate) === null) {
        return candidate;
      }
    }
    return null;
  }
  /** One holding per holder: the fullest one, since a holder that cannot withdraw leaves earlier ones to lapse. */
  holdings(root) {
    const best = /* @__PURE__ */ new Map();
    for (const h of this.records(HOLDING_TYPE, root)) {
      if (h["v"] !== VERSION || typeof h["holder"] !== "string") {
        continue;
      }
      const seen = best.get(h["holder"]);
      const better = seen === void 0 || Boolean(h["complete"]) && !seen["complete"] || Boolean(h["complete"]) === Boolean(seen["complete"]) && Number(h["count"] ?? 0) > Number(seen["count"] ?? 0);
      if (better) {
        best.set(h["holder"], h);
      }
    }
    return [...best.values()];
  }
  describe(root) {
    const m = this.manifestOf(root);
    if (m === null) {
      return null;
    }
    const hs = this.holdings(root);
    return {
      manifest: m,
      completeHolders: hs.filter((h) => Boolean(h["complete"])).length,
      partialHolders: hs.filter((h) => !h["complete"]).length,
      held: this.store.have(root).size
    };
  }
  listManifests(limit = 1e3) {
    return this.records(MANIFEST_TYPE).filter((m) => manifestViolation(m) === null).slice(0, limit);
  }
  // ---- publish
  /** Publishes bytes; returns the manifest. */
  publish(data, options = {}) {
    const pieceSize = options.pieceSize ?? this.pieceSize;
    const n = piecesOf(data.length, pieceSize);
    if (n > INLINE_TABLE_PIECES) {
      throw new Error("artifacts above 64 pieces need the block exchange for their table; use a larger piece size (this client keeps the table inline)");
    }
    const table = hashPieces(data, pieceSize);
    const m = manifest(contentRoot(table), data.length, pieceSize, table, this.selfId, this.peer.now(), { name: options.name ?? null, mediaType: options.mediaType ?? null, attrs: options.attrs ?? null });
    this.store.open(m);
    for (let i = 0; i < n; i++) {
      this.store.write(String(m["root"]), i, data.subarray(i * pieceSize, Math.min(data.length, (i + 1) * pieceSize)));
    }
    return this.published(m, options.lease ?? _Content.MANIFEST_LEASE, options.replicate ?? true);
  }
  /**
   * Publishes a root the store already holds in full (a backend that maps a root to an
   * object it serves in place, such as a Workers cell's R2 bucket): writes the manifest and
   * this peer's complete holding without copying a byte.
   */
  publishManifest(m, options = {}) {
    if (manifestViolation(m) !== null) {
      throw new Error(`manifest refused: ${manifestViolation(m)}`);
    }
    const root = String(m["root"]);
    this.store.open(m);
    if (this.store.have(root).size < Number(m["pieces"])) {
      throw new Error(`root ${root} is not complete in this store`);
    }
    return this.published(m, options.lease ?? _Content.MANIFEST_LEASE, options.replicate ?? true);
  }
  /** A space's escalation seam: the payload as the space produced it; returns the root. */
  publishOpaque(payload, leaseMillis) {
    let ps = this.pieceSize;
    while (piecesOf(payload.length, ps) > INLINE_TABLE_PIECES && ps < MAX_PIECE_SIZE) {
      ps *= 2;
    }
    return String(this.publish(payload, { mediaType: "application/cbor", lease: leaseMillis, pieceSize: ps })["root"]);
  }
  published(m, lease, replicate) {
    const root = String(m["root"]);
    this.store.pin(root);
    if (replicate && this.records(MANIFEST_TYPE, root).length === 0) {
      this.write(MANIFEST_TYPE, m, lease, manifestTags(m));
    }
    this.refreshHolding(root, true);
    return m;
  }
  /** The bridge: writes a manifest here for a root the store holds in full. */
  share(root, lease = _Content.MANIFEST_LEASE) {
    const m = this.store.manifest(root);
    if (m === null || this.store.have(root).size < Number(m["pieces"])) {
      throw new Error(`root ${root} is not complete in this store`);
    }
    return this.published({ ...m, origin: this.selfId, created: this.peer.now() }, lease, true);
  }
  pin(root) {
    this.store.pin(root);
  }
  unpin(root) {
    this.store.unpin(root);
  }
  // ---- fetch
  /**
   * Starts or joins the fetch of a root. With `expectedSize`, a manifest that states another length fails the fetch
   * before it asks for a piece, so a caller that knows the length never fetches more (AppCard origin and formats,
   * 2026-11-09).
   */
  fetch(root, expectedSize = null) {
    if (!isRoot(root)) {
      throw new Error(`not a content root: ${root}`);
    }
    const existing = this.fetches.get(root);
    if (existing !== void 0) {
      existing.expectedSize ??= expectedSize;
      return existing;
    }
    const f = new Fetch(this, root);
    f.expectedSize = expectedSize;
    this.fetches.set(root, f);
    this.drive(f);
    return f;
  }
  /** The complete artifact when the store holds it (the space's read seam). */
  local(root) {
    const m = this.store.manifest(root);
    if (m === null || this.store.have(root).size < Number(m["pieces"])) {
      return null;
    }
    return this.store.readAll(root);
  }
  /** Starts or continues acquiring a root (the space's read seam). */
  ensure(root) {
    this.fetch(root);
  }
  drive(f) {
    if (f.done) {
      this.fetches.delete(f.root);
      return;
    }
    if (f.manifest === null) {
      const m = this.manifestOf(f.root);
      if (m === null) {
        const now = Date.now();
        if (now - f.manifestAskedAt >= 2e3) {
          f.manifestAskedAt = now;
          for (const h of this.holdings(f.root)) {
            if (h["holder"] !== this.selfId) {
              this.send(String(h["holder"]), manifestWant(f.root));
            }
          }
        }
        return;
      }
      if (f.expectedSize !== null && Number(m["size"]) !== f.expectedSize) {
        f.fail(`the artifact is ${String(m["size"])} bytes; the fetch expects ${f.expectedSize}`);
      } else if (m["layout"] === LAYOUT_TREE) {
        f.fail("the manifest names a blob tree, which the tree exchange fetches");
      } else if (!(m["table"] instanceof Uint8Array)) {
        f.fail("the manifest's table is a block; this client keeps tables inline");
      } else if (m["sealing"] !== SEALING_NONE) {
        f.fail("sealed root; this client holds no content key");
      } else {
        f.start(m, m["table"]);
      }
      if (f.done) {
        this.fetches.delete(f.root);
      }
      return;
    }
    f.tick();
    if (f.done) {
      this.fetches.delete(f.root);
    }
  }
  tick() {
    for (const f of [...this.fetches.values()]) {
      this.drive(f);
    }
    for (const root of [...this.holderState.keys()]) {
      this.refreshHolding(root, false);
    }
  }
  // ---- holdings
  refreshHolding(root, force) {
    const m = this.store.manifest(root);
    if (m === null) {
      return;
    }
    const have = this.store.have(root);
    if (have.size === 0) {
      return;
    }
    let state = this.holderState.get(root);
    if (state === void 0) {
      state = { count: -1, writtenAt: 0, entryId: null };
      this.holderState.set(root, state);
    }
    const now = Date.now();
    const pieces = Number(m["pieces"]);
    const complete2 = have.size >= pieces;
    const changed = state.count !== have.size;
    const due = force || state.entryId === null || changed && (complete2 || now - state.writtenAt >= 1e4 || have.size - state.count >= 32);
    if (due) {
      const via = this.peer.relayFor(this.selfId) !== null && this.peer.seedPeer !== null ? [this.peer.seedPeer] : null;
      const h = holding(root, this.selfId, have, pieces, via);
      state.entryId = this.write(HOLDING_TYPE, h, _Content.HOLDING_LEASE, holdingTags(h));
      state.count = have.size;
      state.writtenAt = now;
    } else if (now - state.writtenAt >= 5e4 && state.entryId !== null) {
      try {
        this.peer.renewEntry(this.space.name, state.entryId, 12e4, null);
        state.writtenAt = now;
      } catch {
        state.entryId = null;
      }
    }
  }
  onPieceVerified(f) {
    this.refreshHolding(f.root, false);
  }
  onComplete(f) {
    this.store.pin(f.root);
    this.refreshHolding(f.root, true);
    this.store.flush();
  }
  // ---- the holder side
  onFrame(sender, payload) {
    let msg;
    try {
      msg = loads(payload);
    } catch {
      return;
    }
    if (typeof msg !== "object" || msg === null) {
      return;
    }
    const t = msg["t"];
    const root = String(msg["root"]);
    if (t === PIECE_WANT) {
      this.serve(sender, msg);
    } else if (t === PIECE) {
      const f = this.fetches.get(root);
      if (f !== void 0) {
        f.onPiece(sender, msg);
        if (f.done) {
          this.fetches.delete(root);
        }
      }
    } else if (t === REJECT) {
      this.fetches.get(root)?.onReject(sender, msg);
    } else if (t === MANIFEST_WANT) {
      if (this.peer.warrants !== null && !this.peer.servesPayload(sender, root)) {
        return;
      }
      const m = this.store.manifest(root);
      if (m !== null) {
        this.send(sender, manifestReply(root, dumps(m)));
      }
    } else if (t === MANIFEST) {
      const f = this.fetches.get(root);
      if (f === void 0 || f.manifest !== null) {
        return;
      }
      let m;
      try {
        m = loads(msg["record"] instanceof Uint8Array ? msg["record"] : new Uint8Array());
      } catch {
        return;
      }
      if (typeof m === "object" && m !== null && m["root"] === f.root && manifestViolation(m) === null) {
        this.store.open(m);
        this.drive(f);
      }
    }
  }
  serve(sender, want) {
    const root = String(want["root"]);
    const m = this.store.manifest(root);
    if (m === null) {
      this.refuse(sender, want, REASON_UNKNOWN_ROOT);
      return;
    }
    if (this.peer.warrants !== null && !this.peer.servesPayload(sender, root) || this.mayServe !== null && !this.mayServe(sender, m) || m["sealing"] !== SEALING_NONE) {
      this.refuse(sender, want, REASON_POLICY);
      return;
    }
    const length2 = Number(want["length"] ?? 0);
    if (!(length2 > 0 && length2 <= MAX_PIECE_SIZE)) {
      this.refuse(sender, want, REASON_UNKNOWN_ROOT);
      return;
    }
    const got = this.store.read(root, Number(want["index"] ?? -1), Number(want["offset"] ?? 0), length2);
    const reply = (data) => {
      if (data === null) {
        this.refuse(sender, want, REASON_NOT_HELD);
        return;
      }
      this.bytesServed += data.length;
      this.send(sender, piece(root, Number(want["index"]), Number(want["offset"]), data, Number(want["req"])));
    };
    if (got instanceof Promise) {
      got.then(reply, () => reply(null));
    } else {
      reply(got);
    }
  }
  refuse(sender, want, reason) {
    this.wantsRefused += 1;
    this.send(sender, reject(String(want["root"]), Number(want["index"] ?? -1), reason));
  }
  /** A reserved record (`<fqcn>#v1`) written in Java field order, never escalated. */
  write(typeName, value, lease, tags) {
    return this.peer.writeEntry(this.space.name, typeName, value, this.space.agentName, durationMillis(lease), this.space.agent, tags);
  }
  stats() {
    return {
      fetchesActive: this.fetches.size,
      rootsHeld: this.store.roots().size,
      bytesServed: this.bytesServed,
      wantsRefused: this.wantsRefused,
      piecesStruck: this.piecesStruck
    };
  }
};
var ContentSpillStore = class _ContentSpillStore {
  content;
  fetchTimeoutMillis;
  static MEDIA_TYPE = "application/cbor";
  /** How long a fetch of a parts document may take before it fails, unless the store is built with another deadline. */
  static FETCH_TIMEOUT_MILLIS = 3e4;
  constructor(content, fetchTimeoutMillis = _ContentSpillStore.FETCH_TIMEOUT_MILLIS) {
    this.content = content;
    this.fetchTimeoutMillis = fetchTimeoutMillis;
    if (!(fetchTimeoutMillis > 0)) {
      throw new RangeError(`the fetch timeout must be positive: ${fetchTimeoutMillis}`);
    }
  }
  put(name, document) {
    return String(this.content.publish(document, {
      pieceSize: CARD_SPILL_PIECE_SIZE,
      name,
      mediaType: _ContentSpillStore.MEDIA_TYPE
    })["root"]);
  }
  async get(root, size) {
    const known = this.content.manifestOf(root);
    if (known !== null && Number(known["size"]) !== size) {
      throw lengthRefused(root, Number(known["size"]), size);
    }
    const f = this.content.fetch(root, size);
    if (!await f.await(this.fetchTimeoutMillis)) {
      if (!f.done) {
        f.cancel();
        if (this.content.fetches.get(root) === f) {
          this.content.fetches.delete(root);
        }
        throw new Error(`the parts document ${root} was not served within ${this.fetchTimeoutMillis} ms`);
      }
      const m = this.content.manifestOf(root);
      if (m !== null && Number(m["size"]) !== size) {
        throw lengthRefused(root, Number(m["size"]), size);
      }
      throw new Error(`the fetch of ${root} failed: ${String(f.failure)}`);
    }
    const bytes = f.readBytes();
    if (bytes.length !== size) {
      throw lengthRefused(root, bytes.length, size);
    }
    return bytes;
  }
  release(root) {
    this.content.unpin(root);
  }
};
function lengthRefused(root, actual, stated) {
  return new SpillRefusedError(`the artifact ${root} is ${actual} bytes; the stub states ${stated}`);
}

// ../../agentspaces-typescript/packages/connect/build/src/entries.js
var DATA_QUERY_TYPE = "ai.badmonkey.agentspaces.connect.DataQueryEntries$DataQuery#v1";
var DATA_RESULT_TYPE = "ai.badmonkey.agentspaces.connect.DataQueryEntries$DataResult#v1";
var ASSET_CHANGE_TYPE = "ai.badmonkey.agentspaces.connect.DataQueryEntries$AssetChange#v1";
var ASSET_INVOCATION_TYPE = "ai.badmonkey.agentspaces.connect.AssetInvocations$AssetInvocation#v1";
var ASSET_INVOCATION_RESULT_TYPE = "ai.badmonkey.agentspaces.connect.AssetInvocations$AssetInvocationResult#v1";
var DATA_QUERY_CAPABILITY = "aspace:cap/data-query";
var ASSET_INVOKE_CAPABILITY = "aspace:cap/asset-invoke";
var ASSET_INVOKE_VERSION = 1;
function canonicalStrings(value) {
  const out = {};
  for (const [key, item] of Object.entries(value ?? {})) {
    out[key] = String(item);
  }
  return cbor_exports.canonicalMap(out);
}
function canonicalRows(rows) {
  return (rows ?? []).map(canonicalStrings);
}
function canonicalHash(asset, parameters) {
  let canonical = asset;
  for (const key of Object.keys(parameters).sort()) {
    canonical += `|${key}=${parameters[key]}`;
  }
  return deriveId(bytes_exports.utf8(canonical));
}
var DataQuery = class _DataQuery {
  static schema = DATA_QUERY_TYPE;
  /** The canonical hash of (asset, parameters). */
  queryHash;
  /** The asset name from the card. */
  asset;
  /** The query parameters. */
  parameters;
  /** The asking agent, for the audit trail. */
  requester;
  constructor(queryHash, asset, parameters, requester) {
    this.queryHash = queryHash;
    this.asset = asset;
    this.parameters = canonicalStrings(parameters);
    this.requester = requester;
  }
  /** The declared fields of a decoded payload; anything else is dropped. */
  static from(value) {
    return new _DataQuery(String(value["queryHash"]), String(value["asset"]), value["parameters"] ?? {}, String(value["requester"]));
  }
};
var DataResult = class _DataResult {
  static schema = DATA_RESULT_TYPE;
  /** The canonical hash the result answers. */
  queryHash;
  /** The asset name. */
  asset;
  /** Result rows; column name to value. */
  rows;
  /** An error message when the query failed; null on success. */
  error;
  /** The connector that executed against the source. */
  servedBy;
  constructor(queryHash, asset, rows, error, servedBy) {
    this.queryHash = queryHash;
    this.asset = asset;
    this.rows = canonicalRows(rows);
    this.error = error;
    this.servedBy = servedBy;
  }
  static from(value) {
    const error = value["error"];
    return new _DataResult(String(value["queryHash"]), String(value["asset"]), value["rows"] ?? [], error == null ? null : String(error), String(value["servedBy"]));
  }
};
var AssetChange = class _AssetChange {
  static schema = ASSET_CHANGE_TYPE;
  /** The asset name from its card. */
  asset;
  /** The changed record's key within the asset. */
  key;
  /** The changed record; column name to value. */
  row;
  /** The connector that materialized the change. */
  servedBy;
  constructor(asset, key, row, servedBy) {
    this.asset = asset;
    this.key = key;
    this.row = canonicalStrings(row);
    this.servedBy = servedBy;
  }
  static from(value) {
    return new _AssetChange(String(value["asset"]), String(value["key"]), value["row"] ?? {}, String(value["servedBy"]));
  }
};
var AssetInvocation = class _AssetInvocation {
  static schema = ASSET_INVOCATION_TYPE;
  /** The protocol version; receivers ignore fields they do not know (JS-F-06). */
  v;
  /** The asset name from the card. */
  asset;
  /** The operation, one of the card's `invoke-ops`. */
  operation;
  /** The operation's parameters, by declared name. */
  params;
  /** The invocation's id, constant across retries and takers. */
  invocationId;
  constructor(asset, operation, params, invocationId, v = ASSET_INVOKE_VERSION) {
    this.v = v;
    this.asset = asset;
    this.operation = operation;
    this.params = canonicalStrings(params);
    this.invocationId = invocationId;
  }
  static from(value) {
    return new _AssetInvocation(String(value["asset"]), String(value["operation"]), value["params"] ?? {}, String(value["invocationId"]), Number(value["v"] ?? ASSET_INVOKE_VERSION));
  }
};
var AssetInvocationResult = class _AssetInvocationResult {
  static schema = ASSET_INVOCATION_RESULT_TYPE;
  v;
  invocationId;
  asset;
  operation;
  /** Whether the operation ran and succeeded. */
  ok;
  /** The operation's result on success; `rule` and `detail` on an error. */
  result;
  /** The error code when `ok` is false; null otherwise. */
  error;
  constructor(invocationId, asset, operation, ok, result, error, v = ASSET_INVOKE_VERSION) {
    this.v = v;
    this.invocationId = invocationId;
    this.asset = asset;
    this.operation = operation;
    this.ok = ok;
    this.result = canonicalStrings(result);
    this.error = error;
  }
  static from(value) {
    const error = value["error"];
    return new _AssetInvocationResult(String(value["invocationId"]), String(value["asset"]), String(value["operation"]), value["ok"] === true, value["result"] ?? {}, error == null ? null : String(error), Number(value["v"] ?? ASSET_INVOKE_VERSION));
  }
  /** An error result naming the rule that refused the invocation. */
  static refused(invocation, error, rule, detail) {
    return new _AssetInvocationResult(invocation.invocationId, invocation.asset, invocation.operation, false, { rule, detail }, error);
  }
};

// ../../agentspaces-typescript/packages/connect/build/src/provider.js
function queryResult(rows) {
  return { rows, error: null };
}
function queryFailed(error) {
  return { rows: [], error };
}
function invokeResult(result) {
  return { ok: true, result, error: null };
}
function invokeFailed(error, rule, detail) {
  return { ok: false, result: { rule, detail }, error };
}
function isMaterializing(provider) {
  return typeof provider.materialize === "function";
}
function assetCard(group, issuer, issuedMillis, ttlIso, asset, uri, description, shape, freshness, costHints, access, id = null) {
  return {
    id: id ?? `aspace://${group}/asset/${asset}`,
    issuer,
    group,
    issued: instantIso(issuedMillis),
    ttl: ttlIso,
    asset,
    uri,
    description,
    shape,
    freshness,
    costHints: cbor_exports.canonicalMap(canonicalStrings(costHints)),
    access: cbor_exports.canonicalMap(canonicalStrings(access))
  };
}
function accessList(card, key) {
  const access = card["access"] ?? {};
  const value = access[key];
  return value === void 0 ? [] : String(value).split(",").map((s) => s.trim()).filter((s) => s.length > 0);
}

// ../../agentspaces-typescript/packages/connect/build/src/authorizer.js
function scopeName(operation, scope = "") {
  const name = `aspace:${operation.toLowerCase().replace(/_/g, "-")}`;
  return scope.length === 0 ? name : `${name}:${scope}`;
}
function invokeScope(asset, operation) {
  return `${asset}:${operation}`;
}

// ../../agentspaces-typescript/packages/connect/build/src/runtime.js
var ASSET_CARD_TYPE = "AssetCard";
var DEFAULT_DATA_SPACE = "data";
var INLINE_PAYLOAD_LIMIT2 = 64 * 1024;
var ConnectorRuntime = class {
  peer;
  provider;
  /** How many queries this connector executed against its source. */
  executed = 0;
  /** How many queries a live space result answered with no source execution. */
  servedFromSpace = 0;
  /** How many source changes this connector materialized into the change space. */
  materialized = 0;
  /** How many invocations ran against the provider. */
  invoked = 0;
  /** How many invocations were answered with an error result without running. */
  refused = 0;
  /** How many retried invocations were answered from the remembered result. */
  repeated = 0;
  data;
  changes;
  tasks;
  freshnessByAsset = /* @__PURE__ */ new Map();
  invokeOpsByAsset = /* @__PURE__ */ new Map();
  answered = /* @__PURE__ */ new Map();
  connectorName;
  defaultFreshness;
  queryLease;
  invokeLease;
  pollTimeout;
  errorLease;
  maxInlineResultBytes;
  invocationRetention;
  log;
  gate;
  running = false;
  loops = [];
  refresher = null;
  feed = null;
  constructor(peer, provider, options) {
    this.peer = peer;
    this.provider = provider;
    this.connectorName = options.connectorName;
    const dataSpace = options.dataSpace ?? DEFAULT_DATA_SPACE;
    this.data = new Space(peer, dataSpace, null, this.connectorName);
    this.changes = options.changeSpace === void 0 || options.changeSpace === dataSpace ? this.data : new Space(peer, options.changeSpace, null, this.connectorName);
    this.tasks = options.taskSpace === void 0 || options.taskSpace === dataSpace ? this.data : new Space(peer, options.taskSpace, null, this.connectorName);
    this.defaultFreshness = durationMillis(options.defaultFreshness ?? "1m");
    this.queryLease = durationMillis(options.queryLease ?? "1m");
    this.invokeLease = durationMillis(options.invokeLease ?? "30s");
    this.pollTimeout = durationMillis(options.pollTimeout ?? "1s");
    this.errorLease = durationMillis(options.errorLease ?? "30s");
    this.maxInlineResultBytes = options.maxInlineResultBytes ?? INLINE_PAYLOAD_LIMIT2;
    this.invocationRetention = durationMillis(options.invocationRetention ?? "24h");
    this.gate = options.authorizer ?? null;
    this.log = options.log ?? (() => void 0);
  }
  /**
   * Gives the runtime the fleet's authorizer (JS-C-02): from then on a card
   * is published only for an asset this connector's own peer is permitted
   * `CONNECTOR_SERVE` for, and an operation runs only for a requester
   * permitted `CONNECTOR_INVOKE` in `<asset>:<operation>`.
   */
  authorizer(authorizer) {
    this.gate = authorizer;
    return this;
  }
  /** The assets currently advertised. */
  assets() {
    return [...this.freshnessByAsset.keys()];
  }
  /**
   * Publishes the current AssetCards, starts serving queries and
   * invocations, starts the card refresh at half the TTL, and, for a
   * materializing provider, starts the change feed.
   */
  start() {
    if (this.running) {
      return;
    }
    this.running = true;
    for (const space of /* @__PURE__ */ new Set([this.data, this.changes, this.tasks])) {
      this.peer.pullSpace(space.name);
    }
    const cards = this.refreshCards();
    let ttl = Number.MAX_SAFE_INTEGER;
    for (const card of cards) {
      ttl = Math.min(ttl, this.parseFreshness(String(card["ttl"])));
    }
    if (ttl < Number.MAX_SAFE_INTEGER) {
      this.refresher = this.peer.every(Math.max(1, Math.floor(ttl / 2)), () => this.refreshCards());
    }
    this.loops = [this.serveQueries(), this.serveInvocations()];
    if (isMaterializing(this.provider)) {
      this.feed = this.provider.materialize((change) => this.push(change));
    }
  }
  /**
   * Re-publishes the provider's AssetCards with fresh issue times (SPEC
   * §6.1a: the lease is the liveness contract). Returns the cards published;
   * under an authorizer, an asset the connector's own peer may not serve is
   * left out and logged.
   */
  refreshCards() {
    const published = [];
    for (const card of this.provider.describeAssets(this.peer.group, this.peer.identity.peerId, this.peer.now())) {
      const asset = String(card["asset"]);
      if (this.gate !== null && !this.gate.permits(this.peer.identity.peerId, "CONNECTOR_SERVE", asset)) {
        this.log(`connector ${this.connectorName} is not permitted ${scopeName("CONNECTOR_SERVE", asset)}; not advertising it`);
        continue;
      }
      this.freshnessByAsset.set(asset, this.parseFreshness(String(card["freshness"])));
      this.invokeOpsByAsset.set(asset, new Set(accessList(card, "invoke-ops")));
      this.peer.publishAd(ASSET_CARD_TYPE, card);
      published.push(card);
    }
    return published;
  }
  /** Stops the loops, the refresh, and the change feed; resolves once the loops have returned. */
  async close() {
    this.running = false;
    this.refresher?.stop();
    this.refresher = null;
    this.feed?.close();
    this.feed = null;
    await Promise.all(this.loops);
    this.loops = [];
  }
  // ---------------------------------------------------------------- queries
  async serveQueries() {
    while (this.running) {
      const assets = this.assets();
      if (assets.length === 0) {
        await sleep2(this.pollTimeout);
        continue;
      }
      let taken;
      try {
        taken = await this.data.take(new Template(DataQuery.schema, { asset: oneOf(...assets) }), this.queryLease, this.pollTimeout);
      } catch (e) {
        if (this.running) {
          this.log(`query take failed: ${String(e)}`);
        }
        continue;
      }
      if (taken !== null) {
        await this.answer(taken);
      }
    }
  }
  async answer(taken) {
    const query = DataQuery.from(taken.value);
    const hash = canonicalHash(query.asset, query.parameters);
    if (hash !== query.queryHash) {
      this.log(`dropping query with forged hash for asset ${query.asset}`);
      this.completeQuietly(taken);
      return;
    }
    const freshness = this.freshnessByAsset.get(query.asset) ?? this.defaultFreshness;
    try {
      if (this.ownResult(this.data, DataResult.schema, "queryHash", hash) !== null) {
        this.servedFromSpace += 1;
        taken.complete();
        return;
      }
      const answered = await this.provider.query(query.asset, query.parameters);
      this.executed += 1;
      let result = new DataResult(hash, query.asset, answered.rows, answered.error, this.connectorName);
      const size = cbor_exports.dumps(toPayload(result)).length;
      if (size > this.maxInlineResultBytes && this.peer.content === null) {
        result = new DataResult(hash, query.asset, [], `result of ${size} bytes exceeds the ${this.maxInlineResultBytes}-byte inline limit (maxInlineResultBytes)`, this.connectorName);
      }
      taken.complete(result, freshness);
    } catch (e) {
      this.log(`query failed for asset ${query.asset}: ${String(e)}`);
      try {
        taken.complete(new DataResult(hash, query.asset, [], String(e instanceof Error ? e.message : e), this.connectorName), this.errorLease);
      } catch {
      }
    }
  }
  // ------------------------------------------------------------ invocations
  async serveInvocations() {
    while (this.running) {
      const assets = this.assets();
      if (assets.length === 0) {
        await sleep2(this.pollTimeout);
        continue;
      }
      let taken;
      try {
        taken = await this.tasks.take(new Template(AssetInvocation.schema, { asset: oneOf(...assets) }), this.invokeLease, this.pollTimeout);
      } catch (e) {
        if (this.running) {
          this.log(`invocation take failed: ${String(e)}`);
        }
        continue;
      }
      if (taken !== null) {
        await this.handle(taken);
      }
    }
  }
  /**
   * One invocation under the claim lattice (JS-C-03): refused with an error
   * result naming the rule when the operation is absent from the card's
   * `invoke-ops` (JS-C-07) or the requester lacks the invoke scope
   * (JS-C-02); otherwise run once, its result remembered so a retry with
   * the same id is answered without a second run; the result written, then
   * the take completed.
   */
  async handle(taken) {
    const invocation = AssetInvocation.from(taken.value);
    const id = invocation.invocationId;
    const remembered = this.answered.get(id);
    if (remembered !== void 0) {
      this.repeated += 1;
      if (this.ownResult(this.tasks, AssetInvocationResult.schema, "invocationId", id) !== null) {
        this.completeQuietly(taken);
      } else {
        this.finish(taken, remembered.result);
      }
      return;
    }
    const requester = this.requesterOf(id);
    const allowed = this.invokeOpsByAsset.get(invocation.asset) ?? /* @__PURE__ */ new Set();
    let result;
    if (!allowed.has(invocation.operation)) {
      this.refused += 1;
      result = AssetInvocationResult.refused(invocation, "unknown-operation", "invoke-ops", `operation '${invocation.operation}' is not in the invoke-ops of asset '${invocation.asset}' (${[...allowed].join(",") || "none"})`);
    } else if (this.gate !== null && (requester === null || !this.gate.permits(requester, "CONNECTOR_INVOKE", invokeScope(invocation.asset, invocation.operation)))) {
      this.refused += 1;
      result = AssetInvocationResult.refused(invocation, "refused-scope", scopeName("CONNECTOR_INVOKE", invokeScope(invocation.asset, invocation.operation)), `requester ${requester ?? "unknown"} is not permitted to invoke '${invocation.operation}' on '${invocation.asset}'`);
    } else {
      result = await this.run(invocation);
    }
    this.remember(id, result);
    this.finish(taken, result);
  }
  async run(invocation) {
    let outcome;
    try {
      if (this.provider.invoke === void 0) {
        outcome = { ok: false, error: "unknown-operation", result: {
          rule: "provider",
          detail: `the provider of '${invocation.asset}' exposes no operations`
        } };
      } else {
        this.invoked += 1;
        outcome = await this.provider.invoke(invocation.asset, invocation.operation, invocation.params, invocation.invocationId);
      }
    } catch (e) {
      this.log(`operation ${invocation.operation} on ${invocation.asset} failed: ${String(e)}`);
      outcome = { ok: false, error: "target-error", result: {
        rule: "target",
        detail: String(e instanceof Error ? e.message : e)
      } };
    }
    return new AssetInvocationResult(invocation.invocationId, invocation.asset, invocation.operation, outcome.ok, outcome.result, outcome.ok ? null : outcome.error ?? "target-error");
  }
  /** Writes the result (leased for the asset's freshness window, or the error lease) and completes the take. */
  finish(taken, result) {
    const lease = result.ok ? this.freshnessByAsset.get(result.asset) ?? this.defaultFreshness : this.errorLease;
    try {
      taken.complete(result, lease);
    } catch (e) {
      this.log(`completing invocation ${result.invocationId} failed: ${String(e)}`);
    }
  }
  /** The peer that wrote the invocation entry, read from the taken record's issuer. */
  requesterOf(invocationId) {
    const found = this.tasks.entries(new Template(AssetInvocation.schema, { invocationId: eq(invocationId) }), 1, true);
    if (found.length === 0) {
      return null;
    }
    const issuer = found[0].issuer;
    const slash = issuer.indexOf("/");
    return slash < 0 ? issuer : issuer.slice(0, slash);
  }
  remember(id, result) {
    const now = this.peer.now();
    for (const [key, entry2] of this.answered) {
      if (now - entry2.at > this.invocationRetention) {
        this.answered.delete(key);
      }
    }
    this.answered.set(id, { result, at: now });
  }
  // ---------------------------------------------------------------- changes
  /**
   * SPEC §6.1a, the materializing style: one source change becomes one typed
   * entry whose lease is the asset's freshness window, so retention is the
   * lease and a connector that stops pushing leaves nothing stale behind.
   */
  push(change) {
    if (!this.running) {
      return;
    }
    const freshness = this.freshnessByAsset.get(change.asset) ?? this.defaultFreshness;
    try {
      this.changes.write(new AssetChange(change.asset, change.key, change.row, this.connectorName), freshness);
      this.materialized += 1;
    } catch (e) {
      this.log(`materializing change ${change.key} of asset ${change.asset} failed: ${String(e)}`);
    }
  }
  // -------------------------------------------------------------- internals
  /** A live entry of `schema` with `field == value` that this connector's own peer issued, or null. */
  ownResult(space, schema2, field, value) {
    const prefix = `${this.peer.identity.peerId}/`;
    for (const entry2 of space.entries(new Template(schema2, { [field]: eq(value) }), 16, true)) {
      if (entry2.issuer.startsWith(prefix)) {
        return entry2.value;
      }
    }
    return null;
  }
  completeQuietly(taken) {
    try {
      taken.complete();
    } catch {
    }
  }
  parseFreshness(freshness) {
    try {
      const millis = parseDurationMillis(freshness);
      return Number.isFinite(millis) && millis > 0 ? millis : this.defaultFreshness;
    } catch {
      return this.defaultFreshness;
    }
  }
};
function sleep2(millis) {
  return new Promise((resolve) => setTimeout(resolve, millis));
}

// ../../agentspaces-typescript/packages/workers/build/src/tracked.js
var DialTracker = class {
  inFlight = 0;
  /** Whether any dial is still out. */
  get dialing() {
    return this.inFlight > 0;
  }
  track(delta) {
    this.inFlight = Math.max(0, this.inFlight + delta);
  }
};
var TrackedDialer = class {
  inner;
  tracker;
  ended;
  link;
  scheme;
  constructor(inner, tracker, ended, link) {
    this.inner = inner;
    this.tracker = tracker;
    this.ended = ended;
    this.link = link;
    this.scheme = inner.scheme;
  }
  expand(seed, resolve) {
    return this.inner.expand === void 0 ? Promise.resolve([seed]) : this.inner.expand(seed, resolve);
  }
  async dial(seed) {
    this.tracker.track(1);
    try {
      const channel = await this.inner.dial(seed);
      const linkedAt = Date.now();
      channel.onClose(() => {
        if (this.link() === channel) {
          this.ended(linkedAt);
        }
      });
      return channel;
    } finally {
      this.tracker.track(-1);
    }
  }
};

// ../../agentspaces-typescript/packages/workers/build/src/config.js
var DEFAULT_TICK_MILLIS = 1e3;
var DEFAULT_RECONNECT_MILLIS = 5e3;
var DEFAULT_SNAPSHOT_MILLIS = 1e4;
var DEFAULT_INTRODUCE_MILLIS = 5 * 6e4;
var DEFAULT_IDLE_MILLIS = 6e4;
var PLAINTEXT = /* @__PURE__ */ new Set(["ws", "http", "tcp"]);
function parseSeeds(text, profile) {
  const defaultScheme = profile === "dev-local" ? "ws" : "wss";
  const seeds = [];
  for (const item of text.split(/[\s,]+/).map((s) => s.trim()).filter((s) => s.length > 0)) {
    const seed = parseSeed(item, defaultScheme === "wss" ? 443 : 80, defaultScheme);
    if (profile !== "dev-local" && PLAINTEXT.has(schemeOf(seed))) {
      throw new Error(`profile ${profile} dials only attested schemes; seed ${item} is plaintext ${schemeOf(seed)}; set AGENTSPACES_PROFILE=dev-local for development`);
    }
    seeds.push(seed);
  }
  return seeds;
}
function profileOf(value) {
  return value === "dev-local" ? "dev-local" : "attested";
}
function cellConfig(env, overrides = {}) {
  const profile = overrides.profile ?? profileOf(env["AGENTSPACES_PROFILE"]);
  const group = overrides.group ?? (typeof env["AGENTSPACES_GROUP"] === "string" ? env["AGENTSPACES_GROUP"] : "");
  if (group.length === 0) {
    throw new Error("AGENTSPACES_GROUP names the group this cell joins; it is not set");
  }
  let seeds = overrides.seeds;
  if (seeds === void 0) {
    const text = typeof env["AGENTSPACES_SEEDS"] === "string" ? env["AGENTSPACES_SEEDS"] : "";
    seeds = parseSeeds(text, profile);
    if (seeds.length === 0) {
      throw new Error("AGENTSPACES_SEEDS names the seeds this cell dials; it is not set");
    }
  }
  const inviteVar = env["AGENTSPACES_INVITE"];
  const invite = overrides.invite !== void 0 ? overrides.invite : typeof inviteVar === "string" && inviteVar.trim().length > 0 ? inviteVar.trim() : null;
  const dataSpace = overrides.dataSpace ?? "data";
  return {
    group,
    seeds,
    invite,
    profile,
    name: overrides.name ?? "connector",
    dataSpace,
    taskSpace: overrides.taskSpace ?? dataSpace,
    changeSpace: overrides.changeSpace ?? dataSpace,
    tickMillis: overrides.tickMillis ?? DEFAULT_TICK_MILLIS,
    idleMillis: overrides.idleMillis ?? null,
    reconnectMillis: overrides.reconnectMillis ?? DEFAULT_RECONNECT_MILLIS,
    snapshotMillis: overrides.snapshotMillis ?? DEFAULT_SNAPSHOT_MILLIS,
    introduceMillis: overrides.introduceMillis ?? DEFAULT_INTRODUCE_MILLIS,
    housekeepingMillis: overrides.housekeepingMillis ?? DEFAULT_TICK_MILLIS,
    busyWindowMillis: overrides.busyWindowMillis ?? 5e3,
    log: overrides.log === void 0 ? (line) => console.log(line) : overrides.log,
    // Absent stays absent, so the peer keeps its own default (audit on, 1 MiB, 4 sessions, per-entry).
    ...replicationVars(env, overrides)
  };
}
function replicationVars(env, overrides) {
  const text = (name) => {
    const value = env[name];
    const read = typeof value === "boolean" || typeof value === "number" ? String(value) : value;
    return typeof read === "string" && read.trim().length > 0 ? read.trim() : null;
  };
  const whole = (name) => {
    const value = text(name);
    if (value !== null && !/^[0-9]+$/.test(value)) {
      throw new Error(`${name} is a whole number, not ${JSON.stringify(value)}`);
    }
    return value === null ? null : Number(value);
  };
  const out = {};
  const audit = text("AGENTSPACES_AUDIT")?.toLowerCase() ?? null;
  if (audit !== null && audit !== "true" && audit !== "false") {
    throw new Error(`AGENTSPACES_AUDIT is true or false, not ${JSON.stringify(text("AGENTSPACES_AUDIT"))}`);
  }
  const horizon = text("AGENTSPACES_HORIZON");
  if (horizon !== null && horizon !== "per-entry" && horizon !== "legacy") {
    throw new Error(`AGENTSPACES_HORIZON is per-entry or legacy, not ${JSON.stringify(horizon)}`);
  }
  const values = {
    audit: overrides.audit ?? (audit === null ? void 0 : audit === "true"),
    auditBudget: overrides.auditBudget ?? whole("AGENTSPACES_AUDIT_BUDGET") ?? void 0,
    auditSessions: overrides.auditSessions ?? whole("AGENTSPACES_AUDIT_SESSIONS") ?? void 0,
    horizon: overrides.horizon ?? horizon ?? void 0
  };
  for (const [key, value] of Object.entries(values)) {
    if (value !== void 0) {
      out[key] = value;
    }
  }
  return out;
}

// ../../agentspaces-typescript/packages/workers/build/src/keystore.js
var KEYS_TABLE = "aspace_keys";
var PEER_KEY = "peer.key";
var SAFE_NAME = /^[A-Za-z0-9._-]{1,64}$/;
function bytesOf(value) {
  if (value instanceof ArrayBuffer) {
    return new Uint8Array(value.slice(0));
  }
  if (ArrayBuffer.isView(value)) {
    return new Uint8Array(value.buffer.slice(value.byteOffset, value.byteOffset + value.byteLength));
  }
  return null;
}
function blobOf(value) {
  return value.buffer.slice(value.byteOffset, value.byteOffset + value.byteLength);
}
var SqliteKeyStore = class {
  sql;
  table;
  constructor(sql, table = KEYS_TABLE) {
    this.sql = sql;
    this.table = table;
    if (!SAFE_NAME.test(table)) {
      throw new Error(`key table '${table}' is not a safe table name`);
    }
    sql.exec(`CREATE TABLE IF NOT EXISTS ${table} (name TEXT PRIMARY KEY, value BLOB NOT NULL)`);
  }
  async load(name) {
    const rows = this.sql.exec(`SELECT value FROM ${this.table} WHERE name = ?`, this.check(name)).toArray();
    return rows.length === 0 ? null : bytesOf(rows[0].value);
  }
  async save(name, value) {
    this.sql.exec(`INSERT OR REPLACE INTO ${this.table} (name, value) VALUES (?, ?)`, this.check(name), blobOf(value));
  }
  async remove(name) {
    this.sql.exec(`DELETE FROM ${this.table} WHERE name = ?`, this.check(name));
  }
  /** The names stored, for inspection. */
  names() {
    return this.sql.exec(`SELECT name FROM ${this.table} ORDER BY name`).toArray().map((r) => r.name);
  }
  check(name) {
    if (!SAFE_NAME.test(name) || name === "." || name === "..") {
      throw new Error(`key name '${name}' is not a safe key name`);
    }
    return name;
  }
};
async function loadOrCreateIdentity(keys, name = PEER_KEY) {
  const stored = await keys.load(name);
  if (stored !== null) {
    try {
      return Identity.fromPkcs8(stored);
    } catch (e) {
      throw new Error(`the stored key '${name}' is not a PKCS#8 Ed25519 key: ${e instanceof Error ? e.message : String(e)}`);
    }
  }
  const identity = Identity.generate();
  await keys.save(name, identity.pkcs8());
  return identity;
}

// ../../agentspaces-typescript/packages/workers/build/src/manifest.js
var SAFE_SEGMENT = /^[A-Za-z0-9._-]{1,128}$/;
var OP_PARAM = "op";
var OBJECT_PARAM = "object";
var DEFAULT_FRESHNESS = "PT1M";
var DEFAULT_TTL = "PT2M";
function refuse3(rule, detail) {
  throw new Error(`manifest rule ${rule}: ${detail}`);
}
function checkSegment(rule, what, value) {
  if (typeof value !== "string" || !SAFE_SEGMENT.test(value)) {
    refuse3(rule, `${what} '${String(value)}' must match ${SAFE_SEGMENT}`);
  }
  return value;
}
function checkOps(asset, ops, kind) {
  const seen = /* @__PURE__ */ new Set();
  for (const op of ops ?? []) {
    checkSegment("operation-name", `${kind} operation of ${asset}`, op.name);
    if (seen.has(op.name)) {
      refuse3("operation-name", `${kind} operation '${op.name}' of ${asset} is listed twice`);
    }
    seen.add(op.name);
    checkParams(`${asset}.${op.name}`, [...op.params, ...op.optional ?? []]);
  }
}
function checkParams(where, params) {
  const seen = /* @__PURE__ */ new Set();
  for (const name of params) {
    checkSegment("parameter-name", `parameter of ${where}`, name);
    if (name === OP_PARAM || name === OBJECT_PARAM) {
      refuse3("parameter-name", `parameter '${name}' of ${where} is reserved by the protocol`);
    }
    if (seen.has(name)) {
      refuse3("parameter-name", `parameter '${name}' of ${where} is listed twice`);
    }
    seen.add(name);
  }
}
function validateManifest(manifest2) {
  checkSegment("application", "application", manifest2.application);
  if (manifest2.runtime !== void 0 && !["celld", "workerd", "cloudflare"].includes(manifest2.runtime)) {
    refuse3("runtime", `runtime '${String(manifest2.runtime)}' is not celld, workerd, or cloudflare`);
  }
  const assets = /* @__PURE__ */ new Set();
  const claim = (asset) => {
    if (assets.has(asset)) {
      refuse3("asset-name", `asset '${asset}' is listed twice`);
    }
    assets.add(asset);
  };
  for (const spec of manifest2.durableObjects ?? []) {
    checkSegment("binding", "Durable Object binding", spec.binding);
    checkSegment("class-name", "Durable Object class", spec.className);
    claim(`do/${spec.className}`);
    checkOps(`do/${spec.className}`, spec.read, "read");
    checkOps(`do/${spec.className}`, spec.invoke, "invoke");
    if (Array.isArray(spec.objects)) {
      for (const name of spec.objects) {
        checkSegment("object-name", `instance of ${spec.className}`, name);
        claim(`do/${spec.className}/${name}`);
      }
    }
  }
  for (const spec of manifest2.kv ?? []) {
    checkSegment("binding", "KV binding", spec.binding);
    claim(`kv/${spec.binding}`);
  }
  for (const spec of manifest2.d1 ?? []) {
    checkSegment("binding", "D1 binding", spec.binding);
    claim(`d1/${spec.binding}`);
    const names = /* @__PURE__ */ new Set();
    for (const query of spec.queries) {
      checkSegment("operation-name", `query of d1/${spec.binding}`, query.name);
      if (names.has(query.name)) {
        refuse3("operation-name", `query '${query.name}' of d1/${spec.binding} is listed twice`);
      }
      names.add(query.name);
      if (typeof query.sql !== "string" || query.sql.trim().length === 0) {
        refuse3("d1-sql", `query '${query.name}' of d1/${spec.binding} has no SQL`);
      }
      checkParams(`d1/${spec.binding}.${query.name}`, query.params);
    }
  }
  for (const spec of manifest2.r2 ?? []) {
    checkSegment("binding", "R2 binding", spec.binding);
    claim(`r2/${spec.binding}`);
  }
  for (const spec of manifest2.queues ?? []) {
    checkSegment("binding", "Queue binding", spec.binding);
    claim(`queue/${spec.binding}`);
    checkParams(`queue/${spec.binding}.send`, spec.params ?? []);
  }
  for (const spec of manifest2.workflows ?? []) {
    checkSegment("binding", "Workflow binding", spec.binding);
    claim(`workflow/${spec.binding}`);
    checkParams(`workflow/${spec.binding}.create`, spec.params);
  }
  const routeNames = /* @__PURE__ */ new Map();
  for (const route of manifest2.routes ?? []) {
    if (typeof route.path !== "string" || !route.path.startsWith("/")) {
      refuse3("route-path", `route path '${String(route.path)}' must start with /`);
    }
    if (route.method !== "GET" && route.method !== "POST") {
      refuse3("route-method", `route ${route.path} uses ${String(route.method)}; only GET and POST are allowed`);
    }
    const group = checkSegment("route-group", "route group", route.group ?? "default");
    const name = checkSegment("operation-name", `route ${route.path}`, routeName(route));
    const names = routeNames.get(group) ?? /* @__PURE__ */ new Set();
    if (names.has(name)) {
      refuse3("operation-name", `route operation '${name}' of route/${group} is listed twice`);
    }
    names.add(name);
    routeNames.set(group, names);
    checkParams(`route/${group}.${name}`, [...route.params ?? [], ...route.optional ?? []]);
    if (route.service !== void 0) {
      checkSegment("binding", `service of route ${route.path}`, route.service);
    }
  }
  for (const group of routeNames.keys()) {
    claim(`route/${group}`);
  }
  return manifest2;
}
function routeName(route) {
  if (route.name !== void 0) {
    return route.name;
  }
  const segments = route.path.split("/").filter((s) => s.length > 0);
  return segments[segments.length - 1] ?? "";
}
function routeMode(route) {
  return route.mode ?? (route.method === "GET" ? "read" : "invoke");
}
function opsMap(ops) {
  return new Map((ops ?? []).map((op) => [op.name, op]));
}
function assetsOf(manifest2, listed = /* @__PURE__ */ new Map()) {
  const application = manifest2.application;
  const uri = (asset) => `workers://${application}/${asset}`;
  const out = [];
  for (const spec of manifest2.durableObjects ?? []) {
    const classAsset = `do/${spec.className}`;
    const readOps = opsMap(spec.read);
    const invokeOps = opsMap(spec.invoke);
    const objects = listed.get(spec.className) ?? (Array.isArray(spec.objects) ? spec.objects : []);
    out.push({
      kind: "do",
      asset: classAsset,
      uri: uri(classAsset),
      description: spec.description,
      shape: spec.shape,
      readOps,
      invokeOps,
      access: { consistency: "single-writer", "object-param": OBJECT_PARAM },
      costHints: { objects: String(objects.length) },
      binding: spec.binding,
      object: null,
      source: spec
    });
    for (const name of objects) {
      const asset = `${classAsset}/${name}`;
      out.push({
        kind: "do",
        asset,
        uri: uri(asset),
        description: `${spec.description} (${name})`,
        shape: spec.shape,
        readOps,
        invokeOps,
        access: { consistency: "single-writer", "object-param": OBJECT_PARAM, object: name },
        costHints: {},
        binding: spec.binding,
        object: name,
        source: spec
      });
    }
  }
  for (const spec of manifest2.kv ?? []) {
    const asset = `kv/${spec.binding}`;
    const access = {};
    if ((spec.prefixes ?? []).length > 0) {
      access["prefixes"] = spec.prefixes.join(",");
    }
    out.push({
      kind: "kv",
      asset,
      uri: uri(asset),
      description: spec.description,
      shape: spec.shape,
      readOps: opsMap([
        { name: "get", params: ["key"], description: "the value under one key" },
        { name: "list", params: [], optional: ["prefix", "limit", "cursor"], description: "the keys under a prefix" }
      ]),
      invokeOps: /* @__PURE__ */ new Map(),
      access,
      costHints: {},
      binding: spec.binding,
      object: null,
      source: spec
    });
  }
  for (const spec of manifest2.d1 ?? []) {
    const asset = `d1/${spec.binding}`;
    out.push({
      kind: "d1",
      asset,
      uri: uri(asset),
      description: spec.description,
      shape: `table:${spec.queries.map((q) => q.resultShape === void 0 ? q.name : `${q.name}(${q.resultShape})`).join(";")}`,
      readOps: opsMap(spec.queries.map((q) => ({
        name: q.name,
        params: q.params,
        description: q.description ?? q.name,
        resultShape: q.resultShape
      }))),
      invokeOps: /* @__PURE__ */ new Map(),
      access: {},
      costHints: { queries: String(spec.queries.length) },
      binding: spec.binding,
      object: null,
      source: spec
    });
  }
  for (const spec of manifest2.r2 ?? []) {
    const asset = `r2/${spec.binding}`;
    const access = { result: "block" };
    if ((spec.prefixes ?? []).length > 0) {
      access["prefixes"] = spec.prefixes.join(",");
    }
    out.push({
      kind: "r2",
      asset,
      uri: uri(asset),
      description: spec.description,
      shape: "object",
      readOps: opsMap([
        { name: "head", params: ["key"], description: "one object's metadata" },
        { name: "list", params: [], optional: ["prefix", "limit", "cursor"], description: "the objects under a prefix" },
        { name: "get", params: ["key"], description: "one object with its body as a block" }
      ]),
      invokeOps: /* @__PURE__ */ new Map(),
      access,
      costHints: {},
      binding: spec.binding,
      object: null,
      source: spec
    });
  }
  for (const spec of manifest2.queues ?? []) {
    const asset = `queue/${spec.binding}`;
    out.push({
      kind: "queue",
      asset,
      uri: uri(asset),
      description: spec.description,
      shape: spec.shape,
      readOps: /* @__PURE__ */ new Map(),
      invokeOps: opsMap([{ name: "send", params: spec.params ?? [], description: "enqueue one message" }]),
      access: {},
      costHints: {},
      binding: spec.binding,
      object: null,
      source: spec
    });
  }
  for (const spec of manifest2.workflows ?? []) {
    const asset = `workflow/${spec.binding}`;
    out.push({
      kind: "workflow",
      asset,
      uri: uri(asset),
      description: spec.description,
      shape: spec.shape ?? "parameters",
      readOps: opsMap([{ name: "status", params: ["id"], description: "one instance's status" }]),
      invokeOps: opsMap([{ name: "create", params: spec.params, description: "start one instance" }]),
      access: {},
      costHints: {},
      binding: spec.binding,
      object: null,
      source: spec
    });
  }
  const groups = /* @__PURE__ */ new Map();
  for (const route of manifest2.routes ?? []) {
    const group = route.group ?? "default";
    groups.set(group, [...groups.get(group) ?? [], route]);
  }
  for (const [group, routes] of groups) {
    const asset = `route/${group}`;
    const readOps = /* @__PURE__ */ new Map();
    const invokeOps = /* @__PURE__ */ new Map();
    const idempotent = [];
    for (const route of routes) {
      const spec = {
        name: routeName(route),
        params: route.params ?? [],
        optional: route.optional,
        description: route.description
      };
      (routeMode(route) === "read" ? readOps : invokeOps).set(spec.name, spec);
      if (route.idempotent) {
        idempotent.push(spec.name);
      }
    }
    const access = {};
    if (idempotent.length > 0) {
      access["idempotent"] = idempotent.join(",");
    }
    out.push({
      kind: "route",
      asset,
      uri: uri(asset),
      description: routes.map((r) => r.description).join("; "),
      shape: routes[0].shape,
      readOps,
      invokeOps,
      access,
      costHints: {},
      binding: null,
      object: null,
      source: routes
    });
  }
  return out;
}
function cardId(application, asset) {
  return `${application}:${asset}`;
}
function cardOf(manifest2, asset, group, issuer, nowMillis) {
  const reads = [...asset.readOps.keys()];
  const invokes = [...asset.invokeOps.keys()];
  const mode = reads.length > 0 && invokes.length > 0 ? "read-only,invoke" : invokes.length > 0 ? "invoke" : "read-only";
  const access = { mode, runtime: manifest2.runtime ?? "workerd", connector: "cell", ...asset.access };
  if (reads.length > 0) {
    access["query"] = DATA_QUERY_CAPABILITY;
    access["read-ops"] = reads.join(",");
  }
  if (invokes.length > 0) {
    access["invoke"] = ASSET_INVOKE_CAPABILITY;
    access["invoke-ops"] = invokes.join(",");
  }
  return assetCard(group, issuer, nowMillis, cardTtl(manifest2), asset.asset, asset.uri, asset.description, asset.shape, manifest2.freshness ?? DEFAULT_FRESHNESS, asset.costHints, access, cardId(manifest2.application, asset.asset));
}
function cardTtl(manifest2) {
  if (manifest2.ttl !== void 0) {
    return manifest2.ttl;
  }
  if (manifest2.freshness === void 0) {
    return DEFAULT_TTL;
  }
  return durationIso(1e3 * Math.max(1, Math.round(2 * parseDurationMillis(manifest2.freshness) / 1e3)));
}

// ../../agentspaces-typescript/packages/workers/build/src/once.js
var ONCE_TABLE = "aspace_once";
var DEFAULT_ONCE_RETENTION = "24h";
var pending = /* @__PURE__ */ new WeakMap();
var prepared = /* @__PURE__ */ new WeakSet();
function sqlOf(storage) {
  const sql = "exec" in storage && typeof storage.exec === "function" ? storage : storage.sql;
  if (!prepared.has(sql)) {
    sql.exec(`CREATE TABLE IF NOT EXISTS ${ONCE_TABLE} (id TEXT PRIMARY KEY, result TEXT NOT NULL, at INTEGER NOT NULL)`);
    prepared.add(sql);
  }
  return sql;
}
async function once(storage, invocationId, fn, options = {}) {
  if (typeof invocationId !== "string" || invocationId.length === 0) {
    throw new Error("once needs a non-empty invocationId");
  }
  const sql = sqlOf(storage);
  const clock = options.clock ?? Date.now;
  const retention = durationMillis(options.retention ?? DEFAULT_ONCE_RETENTION);
  prune(sql, clock() - retention);
  const stored = recorded(sql, invocationId);
  if (stored.found) {
    return stored.result;
  }
  let inFlight = pending.get(sql);
  if (inFlight === void 0) {
    inFlight = /* @__PURE__ */ new Map();
    pending.set(sql, inFlight);
  }
  const running = inFlight.get(invocationId);
  if (running !== void 0) {
    return running;
  }
  const run = (async () => {
    try {
      const result = await Promise.resolve().then(fn);
      sql.exec(`INSERT OR REPLACE INTO ${ONCE_TABLE} (id, result, at) VALUES (?, ?, ?)`, invocationId, JSON.stringify(result === void 0 ? null : result), clock());
      return result;
    } finally {
      inFlight.delete(invocationId);
    }
  })();
  inFlight.set(invocationId, run);
  return run;
}
function recorded(storage, invocationId) {
  const sql = sqlOf(storage);
  const rows = sql.exec(`SELECT result FROM ${ONCE_TABLE} WHERE id = ?`, invocationId).toArray();
  if (rows.length === 0) {
    return { found: false, result: void 0 };
  }
  return { found: true, result: JSON.parse(String(rows[0].result)) };
}
function prune(storage, olderThanMillis) {
  sqlOf(storage).exec(`DELETE FROM ${ONCE_TABLE} WHERE at < ?`, olderThanMillis);
}

// ../../agentspaces-typescript/packages/workers/build/src/content.js
async function publishR2Object(content, store, key, options = {}) {
  const head2 = await store.bucket.head(key);
  if (head2 === null) {
    throw new Error(`no object ${key}`);
  }
  const existing = store.rootOf(key);
  if (existing !== null) {
    const m = store.manifest(existing);
    const held = store.held.get(existing);
    if (held !== void 0 && held.etag === head2.etag) {
      return m;
    }
    store.forget(existing);
  }
  const pieceSize = options.pieceSize ?? capabilities_exports.DEFAULT_PIECE_SIZE;
  const pieces = capabilities_exports.piecesOf(head2.size, pieceSize);
  if (pieces > capabilities_exports.INLINE_TABLE_PIECES) {
    throw new Error(`object ${key} of ${head2.size} bytes needs ${pieces} pieces; this client keeps the table inline (at most ${capabilities_exports.INLINE_TABLE_PIECES}): use a larger pieceSize`);
  }
  const table = new Uint8Array(pieces * capabilities_exports.HASH_BYTES);
  for (let i = 0; i < pieces; i++) {
    const length2 = capabilities_exports.pieceLength(head2.size, pieceSize, i);
    const object = await store.bucket.get(key, { range: { offset: i * pieceSize, length: length2 } });
    if (object === null) {
      throw new Error(`object ${key} vanished while hashing`);
    }
    const piece2 = new Uint8Array(await object.arrayBuffer());
    table.set(capabilities_exports.hashPieces(piece2, Math.max(piece2.length, 1)).subarray(0, capabilities_exports.HASH_BYTES), i * capabilities_exports.HASH_BYTES);
  }
  const root = capabilities_exports.contentRoot(table);
  const manifest2 = capabilities_exports.manifest(root, head2.size, pieceSize, table, content.selfId, content.peer.now(), { name: options.name === void 0 ? key : options.name, mediaType: head2.httpMetadata?.contentType ?? null });
  store.register(root, key, head2.etag, manifest2);
  content.publishManifest(manifest2, { lease: options.lease ?? capabilities_exports.Content.MANIFEST_LEASE });
  return manifest2;
}

// ../../agentspaces-typescript/packages/workers/build/src/providers.js
var INVOCATION_HEADER = "Aspace-Invocation-Id";
function isRefusal(value) {
  return value.rule !== void 0;
}
function stringOf(value) {
  if (typeof value === "string") {
    return value;
  }
  if (value === null || value === void 0) {
    return "";
  }
  if (typeof value === "number" || typeof value === "boolean" || typeof value === "bigint") {
    return String(value);
  }
  if (value instanceof Date) {
    return value.toISOString();
  }
  return JSON.stringify(value);
}
function rowOf(value) {
  if (typeof value === "object" && value !== null && !Array.isArray(value)) {
    const row = {};
    for (const [k, v] of Object.entries(value)) {
      row[k] = stringOf(v);
    }
    return row;
  }
  return { value: stringOf(value) };
}
function rowsOf(value) {
  if (value === null || value === void 0) {
    return [];
  }
  return Array.isArray(value) ? value.map(rowOf) : [rowOf(value)];
}
var WorkersAssetProvider = class {
  env;
  manifest;
  /** Queries and invocations that reached a binding. */
  executed = 0;
  /** Requests refused by a manifest rule before anything ran. */
  refused = 0;
  assets = /* @__PURE__ */ new Map();
  fetcher;
  maxInlineResultBytes;
  listLimit;
  artifacts;
  constructor(env, manifest2, options = {}) {
    this.env = env;
    this.manifest = validateManifest(manifest2);
    this.fetcher = options.fetch ?? ((input, init) => fetch(input, init));
    this.maxInlineResultBytes = options.maxInlineResultBytes ?? INLINE_PAYLOAD_LIMIT2;
    this.listLimit = options.listLimit ?? 100;
    this.artifacts = options.artifacts ?? null;
    this.assets = new Map(assetsOf(this.manifest).map((a) => [a.asset, a]));
  }
  /**
   * Resolves the instance lists given as functions and rebuilds the asset
   * table; the cell calls this before each card refresh so a newly created
   * object gains its card at the next cadence.
   */
  async refresh() {
    const listed = /* @__PURE__ */ new Map();
    for (const spec of this.manifest.durableObjects ?? []) {
      if (typeof spec.objects === "function") {
        listed.set(spec.className, [...await spec.objects()]);
      }
    }
    const assets = assetsOf(this.manifest, listed);
    this.assets = new Map(assets.map((a) => [a.asset, a]));
    return assets;
  }
  /** The assets currently published, by name. */
  assetNames() {
    return [...this.assets.keys()];
  }
  /** The asset record by name, for inspection. */
  asset(name) {
    return this.assets.get(name);
  }
  describeAssets(group, issuer, nowMillis) {
    return [...this.assets.values()].map((asset) => cardOf(this.manifest, asset, group, issuer, nowMillis));
  }
  // ---------------------------------------------------------------- reads
  async query(name, parameters) {
    const asset = this.assets.get(name);
    if (asset === void 0) {
      this.refused += 1;
      return queryFailed(`asset: no asset named '${name}'`);
    }
    const operation = parameters[OP_PARAM];
    if (operation === void 0) {
      this.refused += 1;
      return queryFailed(`read-ops: parameter '${OP_PARAM}' names the operation; the read-ops of '${name}' are ${[...asset.readOps.keys()].join(",") || "none"}`);
    }
    const judged = this.judge(asset, asset.readOps, "read-ops", operation, parameters);
    if (isRefusal(judged)) {
      this.refused += 1;
      return queryFailed(`${judged.rule}: ${judged.detail}`);
    }
    try {
      this.executed += 1;
      return queryResult(await this.read(asset, judged));
    } catch (e) {
      return queryFailed(`target: ${e instanceof Error ? e.message : String(e)}`);
    }
  }
  async read(asset, judged) {
    const op = judged.spec.name;
    switch (asset.kind) {
      case "do": {
        const stub = this.namespace(asset.binding).getByName(judged.object);
        return rowsOf(await this.call(stub, op, [judged.params]));
      }
      case "kv": {
        const kv = this.binding(asset.binding);
        const prefixes = (asset.access["prefixes"] ?? "").split(",").filter((p) => p.length > 0);
        if (op === "get") {
          const key = judged.params["key"];
          this.withinPrefixes(asset, prefixes, key);
          const value = await kv.get(key, "text");
          return value === null ? [] : [{ key, value }];
        }
        const limit = judged.params["limit"] === void 0 ? this.listLimit : Number(judged.params["limit"]);
        const wanted = judged.params["prefix"];
        const scan = wanted === void 0 ? prefixes.length === 0 ? [""] : prefixes : [wanted];
        const rows = [];
        for (const prefix of scan) {
          this.withinPrefixes(asset, prefixes, prefix);
          const page = await kv.list({
            prefix: prefix.length === 0 ? void 0 : prefix,
            limit,
            cursor: judged.params["cursor"]
          });
          for (const key of page.keys) {
            rows.push({ key: key.name, expiration: stringOf(key.expiration) });
          }
          if (!page.list_complete && page.cursor !== void 0 && rows.length > 0) {
            rows[rows.length - 1]["cursor"] = page.cursor;
          }
        }
        return rows;
      }
      case "d1": {
        const d1 = this.binding(asset.binding);
        const query = asset.source.queries.find((q) => q.name === op);
        const statement = d1.prepare(query.sql);
        const bound = query.params.length === 0 ? statement : statement.bind(...query.params.map((p) => judged.params[p]));
        return (await bound.all()).results.map(rowOf);
      }
      case "r2": {
        const r2 = this.binding(asset.binding);
        const prefixes = (asset.access["prefixes"] ?? "").split(",").filter((p) => p.length > 0);
        if (op === "head") {
          const key = judged.params["key"];
          this.withinPrefixes(asset, prefixes, key);
          const object = await r2.head(key);
          return object === null ? [] : [r2Row(object)];
        }
        if (op === "get") {
          const key = judged.params["key"];
          this.withinPrefixes(asset, prefixes, key);
          const object = await r2.get(key);
          if (object === null) {
            return [];
          }
          if (object.size > this.maxInlineResultBytes) {
            if (this.artifacts !== null && this.artifacts.store.bucket === r2) {
              const manifest2 = await publishR2Object(this.artifacts.content, this.artifacts.store, key, { pieceSize: this.artifacts.pieceSize });
              return [{ ...r2Row(object), root: String(manifest2["root"]), pieces: String(manifest2["pieces"]) }];
            }
            throw new Error(`object ${key} of ${object.size} bytes exceeds the ${this.maxInlineResultBytes}-byte inline limit (maxInlineResultBytes); use head and fetch the body out of band, or give the provider artifacts`);
          }
          return [{ ...r2Row(object), body: bytes_exports.toBase64(new Uint8Array(await object.arrayBuffer())) }];
        }
        const limit = judged.params["limit"] === void 0 ? this.listLimit : Number(judged.params["limit"]);
        const wanted = judged.params["prefix"];
        const scan = wanted === void 0 ? prefixes.length === 0 ? [""] : prefixes : [wanted];
        const rows = [];
        for (const prefix of scan) {
          this.withinPrefixes(asset, prefixes, prefix);
          const page = await r2.list({ prefix: prefix.length === 0 ? void 0 : prefix, limit, cursor: judged.params["cursor"] });
          rows.push(...page.objects.map(r2Row));
          if (page.truncated && page.cursor !== void 0 && rows.length > 0) {
            rows[rows.length - 1]["cursor"] = page.cursor;
          }
        }
        return rows;
      }
      case "workflow": {
        const workflow = this.binding(asset.binding);
        const instance = await workflow.get(judged.params["id"]);
        return [{ id: instance.id, ...rowOf(await instance.status()) }];
      }
      case "route":
        return rowsOf(await this.route(asset, op, judged.params, null));
      default:
        throw new Error(`asset kind ${String(asset.kind)} answers no reads`);
    }
  }
  // ---------------------------------------------------------- operations
  async invoke(name, operation, params, invocationId) {
    const asset = this.assets.get(name);
    if (asset === void 0) {
      this.refused += 1;
      return invokeFailed("unknown-operation", "asset", `no asset named '${name}'`);
    }
    const judged = this.judge(asset, asset.invokeOps, "invoke-ops", operation, params);
    if (isRefusal(judged)) {
      this.refused += 1;
      return invokeFailed(judged.error, judged.rule, judged.detail);
    }
    try {
      this.executed += 1;
      return invokeResult(await this.run(asset, judged, invocationId));
    } catch (e) {
      return invokeFailed("target-error", "target", e instanceof Error ? e.message : String(e));
    }
  }
  async run(asset, judged, invocationId) {
    const op = judged.spec.name;
    switch (asset.kind) {
      case "do": {
        const stub = this.namespace(asset.binding).getByName(judged.object);
        return rowOf(await this.call(stub, op, [judged.params, invocationId]));
      }
      case "queue": {
        const queue = this.binding(asset.binding);
        await queue.send({ invocationId, params: judged.params }, { contentType: "json" });
        return { sent: "true", invocationId };
      }
      case "workflow": {
        const workflow = this.binding(asset.binding);
        const instance = await workflow.create({ id: invocationId, params: judged.params });
        return { id: instance.id, ...rowOf(await instance.status()) };
      }
      case "route":
        return rowOf(await this.route(asset, op, judged.params, invocationId));
      default:
        throw new Error(`asset kind ${asset.kind} runs no operations`);
    }
  }
  // ------------------------------------------------------------ judging
  /**
   * JS-C-07: the operation must be on the card's list for the request's
   * side; a class card needs `object`, an instance card fixes it; every
   * other parameter must be a declared one and every declared one present.
   */
  judge(asset, ops, rule, operation, parameters) {
    const spec = ops.get(operation);
    if (spec === void 0) {
      return { error: "unknown-operation", rule, detail: `operation '${operation}' is not in the ${rule} of asset '${asset.asset}' (${[...ops.keys()].join(",") || "none"})` };
    }
    let object = null;
    const rest = {};
    for (const [key, value] of Object.entries(parameters)) {
      if (key === OP_PARAM) {
        continue;
      }
      if (key === OBJECT_PARAM) {
        if (asset.kind !== "do") {
          return { error: "bad-params", rule: "params", detail: `parameter '${OBJECT_PARAM}' is not declared by '${operation}' on '${asset.asset}'` };
        }
        if (asset.object !== null && value !== asset.object) {
          return { error: "bad-params", rule: "object", detail: `asset '${asset.asset}' is the instance '${asset.object}'; it does not serve '${value}'` };
        }
        object = value;
        continue;
      }
      if (!spec.params.includes(key) && !(spec.optional ?? []).includes(key)) {
        return { error: "bad-params", rule: "params", detail: `parameter '${key}' is not declared by '${operation}' on '${asset.asset}' (declared: ${[...spec.params, ...spec.optional ?? []].join(",") || "none"})` };
      }
      rest[key] = value;
    }
    for (const name of spec.params) {
      if (rest[name] === void 0) {
        return { error: "bad-params", rule: "params", detail: `parameter '${name}' of '${operation}' on '${asset.asset}' is missing` };
      }
    }
    if (asset.kind === "do") {
      object = asset.object ?? object;
      if (object === null) {
        return { error: "bad-params", rule: "object-param", detail: `asset '${asset.asset}' is a class card; name the instance in parameter '${OBJECT_PARAM}'` };
      }
    }
    return { spec, object, params: rest };
  }
  withinPrefixes(asset, prefixes, key) {
    if (prefixes.length > 0 && !prefixes.some((p) => key.startsWith(p))) {
      throw new Error(`prefixes: key '${key}' is outside the prefixes of '${asset.asset}' (${prefixes.join(",")})`);
    }
  }
  // ----------------------------------------------------------- bindings
  binding(name) {
    const value = this.env[name];
    if (value === void 0 || value === null) {
      throw new Error(`binding '${name}' is not in the environment`);
    }
    return value;
  }
  namespace(name) {
    const namespace = this.binding(name);
    if (typeof namespace.getByName !== "function") {
      throw new Error(`binding '${name}' is not a Durable Object namespace`);
    }
    return namespace;
  }
  /** One RPC on a stub: the method must exist (the manifest named it; the class may still lack it). */
  async call(stub, method, args) {
    if (typeof stub[method] !== "function") {
      throw new Error(`the object has no method '${method}'`);
    }
    return await stub[method](...args);
  }
  /** GET with the parameters as the query string, POST with them as a JSON body; the invocation id as a header. */
  async route(asset, name, params, invocationId) {
    const route = asset.source.find((r) => routeName(r) === name && (invocationId === null ? routeMode(r) === "read" : routeMode(r) === "invoke"));
    let url;
    let through;
    if (route.service !== void 0) {
      const service = this.binding(route.service);
      url = new URL(route.path, "https://service");
      through = (input, init) => service.fetch(input, init);
    } else {
      if (route.base === void 0) {
        throw new Error(`route-base: route ${route.path} names neither a service binding nor a base URL`);
      }
      url = new URL(route.path, route.base);
      through = this.fetcher;
    }
    const headers = { accept: "application/json" };
    if (invocationId !== null) {
      headers[INVOCATION_HEADER] = invocationId;
    }
    let response;
    if (route.method === "GET") {
      for (const [k, v] of Object.entries(params)) {
        url.searchParams.set(k, v);
      }
      response = await through(url, { method: "GET", headers });
    } else {
      headers["content-type"] = "application/json";
      response = await through(url, { method: "POST", headers, body: JSON.stringify(params) });
    }
    if (!response.ok) {
      throw new Error(`route ${route.method} ${route.path} answered ${response.status}`);
    }
    const text = await response.text();
    try {
      return text.length === 0 ? null : JSON.parse(text);
    } catch {
      return text;
    }
  }
};
function r2Row(object) {
  return {
    key: object.key,
    size: String(object.size),
    etag: object.etag,
    uploaded: stringOf(object.uploaded),
    contentType: object.httpMetadata?.contentType ?? ""
  };
}

// ../../agentspaces-typescript/packages/workers/build/src/cell.js
var STATE_TABLE = "aspace_state";
var SNAPSHOT_CHUNK_BYTES = 1024 * 1024;
var RESIDENCY_HINT = "js.residency";
function whereTemplate(schema2, where) {
  const conditions = {};
  for (const [field, value] of Object.entries(where)) {
    conditions[field] = eq(value);
  }
  return new Template(schema2, conditions);
}
var CellHost = class extends DurableObject {
  config;
  keys;
  /** The core peer; constructed in `boot`, before any request or alarm runs. */
  peer;
  /** Resolves once the identity and the snapshot are back; every entry point awaits it. */
  ready;
  ticks = 0;
  alarms = 0;
  dials = 0;
  /**
   * The cell's position in the redial table (owner decision 1 of 2026-11-23): each alarm while down waits the next
   * wait. A link that outlived the reconnect cadence resets it, and so does a wake.
   */
  redialTable = new RedialTable();
  /** The seed dials in flight: the core's staggered dials overlap, and the alarm never starts a second join. */
  dialTracker = new DialTracker();
  paused = false;
  started = false;
  lastBusyAt = 0;
  lastSnapshotAt = 0;
  lastIntroduceAt = 0;
  housekeeping = null;
  spaces = /* @__PURE__ */ new Map();
  pulled = /* @__PURE__ */ new Set();
  takes = /* @__PURE__ */ new Map();
  constructor(ctx, env) {
    super(ctx, env);
    this.config = this.configure(env);
    const sql = this.sql;
    sql.exec(`CREATE TABLE IF NOT EXISTS ${STATE_TABLE} (k TEXT PRIMARY KEY, v BLOB NOT NULL)`);
    this.keys = new SqliteKeyStore(sql);
    this.ready = ctx.blockConcurrencyWhile(() => this.boot());
  }
  /** The configuration; the default reads the `vars` and names the cell after the object. */
  configure(env) {
    return cellConfig(env, { name: this.ctx.id.name ?? "connector" });
  }
  /** The object's SQLite storage. */
  get sql() {
    return this.ctx.storage.sql;
  }
  // ----------------------------------------------------------------- boot
  /** Identity from SQLite (minted on first construction), the peer with its hints, the snapshot restored. */
  async boot() {
    const identity = await loadOrCreateIdentity(this.keys);
    this.peer = new Peer(identity, this.config.group);
    this.peer.configureReplication(this.config);
    this.peer.resourceHints[RESIDENCY_HINT] = "cell";
    if (this.config.invite !== null) {
      this.peer.resourceHints[social_exports.JOIN_HINT] = this.joinCredential(this.config.invite, identity.peerId);
    }
    this.peer.redial = false;
    for (const scheme of ["ws", "wss"]) {
      const inner = this.peer.dialers.get(scheme) ?? new WsDialer(scheme, (url, protocols) => new globalThis.WebSocket(url, protocols));
      this.peer.registerDialer(new TrackedDialer(inner, this.dialTracker, (linkedAt) => {
        void this.linkEnded(linkedAt);
      }, () => this.peer.currentChannel()));
    }
    this.restore();
    await this.onBoot();
  }
  /**
   * The join credential of JS-R-05's `AGENTSPACES_INVITE`: an invite key
   * carrying a delegation is turned into this peer's delegated credential;
   * anything else is carried as given (a credential issued elsewhere).
   */
  joinCredential(invite, peerId) {
    try {
      const key = social_exports.InviteKey.parse(invite);
      if (key.delegation !== null) {
        return social_exports.issueDelegated(key.delegation, key.secret.inviteSeed(), peerId);
      }
    } catch {
    }
    return invite;
  }
  /** A hook after the identity and snapshot are back, before any connection. */
  onBoot() {
    return void 0;
  }
  /** Called when the cell pauses (`/pause`): stop what renews leases. */
  onSuspended() {
    return void 0;
  }
  /** Whether the next alarm should come at the busy cadence; the default is the busy window after `markBusy`. */
  busy() {
    return this.peer.now() - this.lastBusyAt < this.config.busyWindowMillis;
  }
  /** Marks the cell busy: the alarm runs at `tickMillis` for the busy window. */
  markBusy() {
    this.lastBusyAt = this.peer.now();
  }
  /** The idle alarm cadence; a connector overrides it with the card refresh interval. */
  idleMillis() {
    return this.config.idleMillis ?? DEFAULT_IDLE_MILLIS;
  }
  log(line) {
    this.config.log?.(`cell ${this.config.name}: ${line}`);
  }
  // ---------------------------------------------------------- entry points
  /**
   * Activation and health: `/wake` connects (if not yet) and arms the
   * alarm, `/status` reports, `/pause` closes the connection and stops
   * renewing anything until the next `/wake`.
   */
  async fetch(request) {
    await this.ready;
    const path = new URL(request.url).pathname;
    try {
      if (path === "/wake") {
        await this.wake();
      } else if (path === "/pause") {
        await this.suspend();
      } else if (path !== "/status" && path !== "/") {
        return new Response(JSON.stringify({ error: `no route ${path}; the cell answers /wake, /status, /pause` }), { status: 404, headers: { "content-type": "application/json" } });
      }
      return new Response(JSON.stringify(this.status()), { headers: { "content-type": "application/json" } });
    } catch (e) {
      return new Response(JSON.stringify({ error: e instanceof Error ? e.message : String(e) }), { status: 500, headers: { "content-type": "application/json" } });
    }
  }
  /** The durable tick: reconnect while down, the subclass's duties, the snapshot, the next alarm. */
  async alarm() {
    await this.ready;
    this.alarms += 1;
    if (this.paused) {
      return;
    }
    try {
      await this.tick();
    } catch (e) {
      this.log(`alarm failed: ${e instanceof Error ? e.message : String(e)}`);
    }
    await this.scheduleAlarm();
  }
  /**
   * The dialed link ended: the alarm dials again at once, or after the redial table's next wait when it ended within
   * the reconnect cadence of its dial, so a seed that drops each link at once gets no dial loop (swarm retries, ROBUSTNESS.md §10.6).
   */
  async linkEnded(linkedAt) {
    if (this.paused) {
      return;
    }
    const quick = Date.now() - linkedAt < this.config.reconnectMillis;
    if (!quick) {
      this.redialTable.reset();
    }
    const wait = quick ? Math.round(this.redialTable.next(this.config.reconnectMillis)) : 0;
    this.log(`link lost; re-dialing on the next alarm${quick ? `, in ${wait} ms` : ""}`);
    try {
      await this.scheduleAlarm(wait);
    } catch (e) {
      this.log(`alarm not armed: ${e instanceof Error ? e.message : String(e)}`);
    }
  }
  /** A socket handed to the hibernation API closed: reconnect on the next alarm, soon. */
  async webSocketClose(_ws, code) {
    await this.ready;
    this.log(`socket closed (${code}); reconnecting on the next alarm`);
    await this.scheduleAlarm(this.redialTable.next(this.config.reconnectMillis));
  }
  /** Connects if needed and arms the alarm; idempotent. */
  async wake() {
    await this.ready;
    this.paused = false;
    this.redialTable.reset();
    await this.ensureConnected();
    await this.scheduleAlarm();
    return this.status();
  }
  /** The pause rule (JS-R-03): the channel closes, nothing renews; the identity resumes on `wake`. */
  async suspend() {
    await this.ready;
    this.paused = true;
    await this.onSuspended();
    this.housekeeping?.stop();
    this.housekeeping = null;
    this.takes.clear();
    this.persist();
    this.peer.close();
    await this.ctx.storage.deleteAlarm();
    this.log("paused");
  }
  status() {
    const seed = this.peer.currentSeed();
    return {
      peerId: this.peer.identity.peerId,
      group: this.peer.group,
      name: this.config.name,
      residency: "cell",
      connected: this.peer.connected(),
      paused: this.paused,
      seed: seed === null ? null : `${seed.scheme ?? "tcp"}://${seed.host}:${seed.port}${seed.path ?? ""}`,
      ticks: this.ticks,
      alarms: this.alarms,
      dials: this.dials,
      reconnects: this.peer.reconnects,
      members: this.peer.linkedMembers().length,
      entries: this.peer.states.size,
      assets: this.assets()
    };
  }
  /** The assets this cell publishes, for the status; a connector overrides it. */
  assets() {
    return [];
  }
  // ----------------------------------------------------------------- tick
  async tick() {
    this.ticks += 1;
    if (!this.peer.connected()) {
      await this.ensureConnected();
    }
    if (this.peer.connected()) {
      const now = this.peer.now();
      if (now - this.lastIntroduceAt >= this.config.introduceMillis) {
        this.peer.introduce();
        this.lastIntroduceAt = now;
      }
      await this.onTick();
    }
    if (this.peer.now() - this.lastSnapshotAt >= this.config.snapshotMillis) {
      this.persist();
    }
  }
  /** The subclass's alarm duties while connected (a connector refreshes its cards). */
  onTick() {
    return void 0;
  }
  /** Arms the alarm: the redial table's next wait while down, the busy cadence while busy, the idle one otherwise. */
  async scheduleAlarm(delayMillis = null) {
    if (this.paused) {
      return;
    }
    const delay = delayMillis ?? (!this.peer.connected() ? this.redialTable.next(this.config.reconnectMillis) : this.busy() ? this.config.tickMillis : this.idleMillis());
    await this.ctx.storage.setAlarm(Date.now() + Math.max(1, delay));
  }
  /** Dials the seeds unless connected or a dial is in flight; true when connected afterwards. */
  async ensureConnected() {
    if (this.peer.connected()) {
      return true;
    }
    if (this.dialTracker.dialing) {
      return false;
    }
    try {
      await this.peer.connectAny(this.config.seeds);
      this.dials += 1;
      this.lastIntroduceAt = this.peer.now();
      this.log(`connected to ${this.status().seed} as ${this.peer.identity.peerId}`);
      await this.afterConnect();
      return true;
    } catch (e) {
      this.log(`dial failed: ${e instanceof Error ? e.message : String(e)}`);
      return false;
    }
  }
  async afterConnect() {
    this.peer.pullAds();
    for (const space of this.pulled) {
      this.peer.pullSpace(space);
    }
    if (this.housekeeping === null) {
      let n = 0;
      this.housekeeping = this.peer.every(this.config.housekeepingMillis, () => {
        n += 1;
        this.peer.expireMembers();
        if (n % 10 === 0 && this.peer.connected()) {
          this.peer.antiEntropyRound();
        }
      });
    }
    const first = !this.started;
    this.started = true;
    await this.onConnected(first);
  }
  // ------------------------------------------------------------- snapshot
  /** Writes the peer's state snapshot (signed public material only) to SQLite in chunks. */
  persist() {
    const bytes = cbor_exports.dumps(this.peer.exportSnapshot());
    const sql = this.sql;
    sql.exec(`DELETE FROM ${STATE_TABLE} WHERE k LIKE 'state:%'`);
    let n = 0;
    for (let offset = 0; offset < bytes.length; offset += SNAPSHOT_CHUNK_BYTES) {
      sql.exec(`INSERT INTO ${STATE_TABLE} (k, v) VALUES (?, ?)`, `state:${String(n).padStart(6, "0")}`, blobOf(bytes.subarray(offset, Math.min(bytes.length, offset + SNAPSHOT_CHUNK_BYTES))));
      n += 1;
    }
    this.lastSnapshotAt = this.peer.now();
  }
  /** Restores the snapshot the last persist wrote; every entry is re-verified by the core. */
  restore() {
    const rows = this.sql.exec(`SELECT v FROM ${STATE_TABLE} WHERE k LIKE 'state:%' ORDER BY k`).toArray();
    if (rows.length === 0) {
      return;
    }
    const parts = rows.map((r) => bytesOf(r.v) ?? new Uint8Array());
    const total = parts.reduce((sum, p) => sum + p.length, 0);
    const all = new Uint8Array(total);
    let offset = 0;
    for (const part of parts) {
      all.set(part, offset);
      offset += part.length;
    }
    try {
      this.peer.restoreSnapshot(cbor_exports.loads(all));
    } catch (e) {
      this.log(`snapshot not restored: ${e instanceof Error ? e.message : String(e)}`);
    }
  }
  // --------------------------------------------------------------- spaces
  /** A space handle in this cell's name, pulled on every connection. */
  space(name) {
    let space = this.spaces.get(name);
    if (space === void 0) {
      space = new Space(this.peer, name, null, this.config.name);
      this.spaces.set(name, space);
    }
    this.pull(name);
    return space;
  }
  /** Registers a space to pull now and after every reconnect. */
  pull(name) {
    if (!this.pulled.has(name)) {
      this.pulled.add(name);
      if (this.peer.connected()) {
        this.peer.pullSpace(name);
      }
    }
  }
  /** `once` over this cell's own storage (JS-C-04). */
  once(invocationId, fn, options = {}) {
    return once(this.sql, invocationId, fn, options);
  }
  // --------------------------------------------------------- RPC verbs
  async cellStatus() {
    await this.ready;
    return this.status();
  }
  /** Writes one entry of `schema` with `payload`; returns its id (`fleet().space().write`). */
  async cellWrite(space, schema2, payload, leaseMillis, tags = {}) {
    await this.wake();
    this.markBusy();
    return this.peer.writeEntry(space, schema2, payload, this.config.name, leaseMillis, null, tags);
  }
  /** The live entries of `schema` matching `where` (`fleet().space().entries`). */
  async cellEntries(space, schema2, where = {}, limit = 100, includeTaken = true) {
    await this.wake();
    return this.space(space).entries(whereTemplate(schema2, where), limit, includeTaken).map((e) => ({
      entryId: e.entryId,
      value: e.value,
      issuer: e.issuer,
      expiresAtMillis: e.expiresAtMillis,
      tags: e.tags,
      taken: e.taken
    }));
  }
  /** Takes one matching entry under a lease; the take is held here until `cellComplete` or its lease lapses. */
  async cellTake(space, schema2, where, leaseMillis, timeoutMillis) {
    await this.wake();
    this.markBusy();
    const taken = await this.space(space).take(whereTemplate(schema2, where), leaseMillis, timeoutMillis);
    if (taken === null) {
      return null;
    }
    this.takes.set(taken.entryId, taken);
    return { entryId: taken.entryId, value: taken.value };
  }
  /** Completes a take this object holds, writing `result` first when given; null when the take is not held. */
  async cellComplete(space, entryId, resultSchema = null, result = null, resultLeaseMillis = 36e5) {
    await this.wake();
    const taken = this.takes.get(entryId);
    if (taken === void 0) {
      return { held: false, resultId: null };
    }
    this.takes.delete(entryId);
    let resultId = null;
    if (resultSchema !== null && result !== null) {
      resultId = this.peer.writeEntry(space, resultSchema, result, this.config.name, resultLeaseMillis, null, {});
    }
    this.peer.completeEntry(space, entryId, null);
    return { held: true, resultId };
  }
  /** Renews a take this object holds. */
  async cellRenew(space, entryId, leaseMillis) {
    await this.wake();
    const taken = this.takes.get(entryId);
    if (taken === void 0) {
      return false;
    }
    taken.renew(leaseMillis);
    return true;
  }
};
var AgentSpacesConnectorCell = class extends CellHost {
  provider = null;
  runtime = null;
  lastServed = { executed: 0, invoked: 0, refused: 0 };
  /** Options for the provider (a `fetch` for routes, the inline limit, the list page size). */
  providerOptions(_env) {
    return {};
  }
  /** Options for the runtime beyond the spaces and the name: an authorizer, leases, the retention. */
  connectorOptions(_env) {
    return {};
  }
  assets() {
    return this.runtime?.assets() ?? [];
  }
  idleMillis() {
    if (this.config.idleMillis !== null) {
      return this.config.idleMillis;
    }
    const manifest2 = this.provider?.manifest;
    if (manifest2 === void 0) {
      return DEFAULT_IDLE_MILLIS;
    }
    return Math.max(1, Math.floor(parseDurationMillis(cardTtl(manifest2)) / 2));
  }
  busy() {
    const runtime = this.runtime;
    if (runtime !== null) {
      const moved3 = runtime.executed !== this.lastServed.executed || runtime.invoked !== this.lastServed.invoked || runtime.refused !== this.lastServed.refused;
      if (moved3) {
        this.lastServed = { executed: runtime.executed, invoked: runtime.invoked, refused: runtime.refused };
        this.markBusy();
      }
    }
    return super.busy();
  }
  async onConnected(_first) {
    if (this.provider === null) {
      this.provider = new WorkersAssetProvider(this.env, this.manifest(this.env), this.providerOptions(this.env));
    }
    await this.provider.refresh();
    if (this.runtime === null) {
      this.runtime = new ConnectorRuntime(this.peer, this.provider, {
        connectorName: this.config.name,
        dataSpace: this.config.dataSpace,
        taskSpace: this.config.taskSpace,
        changeSpace: this.config.changeSpace,
        pollTimeout: this.config.tickMillis,
        log: (line) => this.log(line),
        ...this.connectorOptions(this.env)
      });
      for (const space of /* @__PURE__ */ new Set([this.config.dataSpace, this.config.taskSpace, this.config.changeSpace])) {
        this.pull(space);
      }
      this.runtime.start();
      this.log(`publishing ${this.runtime.assets().join(", ") || "no assets"}`);
    } else {
      this.runtime.refreshCards();
    }
  }
  async onTick() {
    if (this.provider !== null && this.runtime !== null) {
      await this.provider.refresh();
      this.runtime.refreshCards();
    }
  }
  async onSuspended() {
    if (this.runtime !== null) {
      await this.runtime.close();
      this.runtime = null;
    }
  }
};

// archive/src/index.ts
var Hansard = class extends DurableObject2 {
  runs = 0;
  constructor(ctx, env) {
    super(ctx, env);
    ctx.storage.sql.exec("CREATE TABLE IF NOT EXISTS roll (seq INTEGER PRIMARY KEY AUTOINCREMENT, motionId TEXT UNIQUE NOT NULL, title TEXT NOT NULL, winner TEXT NOT NULL, tally TEXT NOT NULL, precedent TEXT NOT NULL, recordedAt TEXT NOT NULL)");
    ctx.storage.sql.exec("CREATE TABLE IF NOT EXISTS counters (name TEXT PRIMARY KEY, n INTEGER NOT NULL)");
  }
  /** The read operation: the roll in sequence order. */
  async getRoll(_params = {}) {
    return this.ctx.storage.sql.exec(
      "SELECT seq, motionId, title, winner, tally, precedent FROM roll ORDER BY seq"
    ).toArray().map((row) => ({
      seq: String(row.seq),
      motionId: row.motionId,
      title: row.title,
      winner: row.winner,
      tally: row.tally,
      precedent: row.precedent
    }));
  }
  /** The operation under a forced retry: the body runs once per invocation id. */
  async recordDecision(params, invocationId) {
    return once(this.ctx.storage, invocationId, () => this.record(params));
  }
  /** How many operation bodies ran, in memory and across this object's SQLite: the proof of exactly once. */
  async runCount() {
    const sql = this.ctx.storage.sql;
    const runs = sql.exec("SELECT n FROM counters WHERE name = 'runs'").toArray()[0];
    const recorded2 = sql.exec("SELECT COUNT(*) AS c FROM roll").toArray()[0];
    return { inMemory: this.runs, durable: Number(runs?.n ?? 0), recorded: Number(recorded2?.c ?? 0) };
  }
  record(params) {
    const sql = this.ctx.storage.sql;
    sql.exec(
      "INSERT OR IGNORE INTO roll (motionId, title, winner, tally, precedent, recordedAt) VALUES (?, ?, ?, ?, ?, ?)",
      params.motionId,
      params.title,
      params.winner,
      params.tally,
      params.precedent ?? "",
      (/* @__PURE__ */ new Date()).toISOString()
    );
    sql.exec("INSERT INTO counters (name, n) VALUES ('runs', 1) ON CONFLICT(name) DO UPDATE SET n = n + 1");
    this.runs += 1;
    const row = sql.exec("SELECT seq FROM roll WHERE motionId = ?", params.motionId).toArray()[0];
    return { seq: String(row.seq), motionId: params.motionId, winner: params.winner };
  }
};
var Fleet2 = class extends AgentSpacesConnectorCell {
  manifest(_env) {
    return {
      application: "archive",
      runtime: "workerd",
      freshness: "PT30S",
      durableObjects: [{
        binding: "HANSARD",
        className: "Hansard",
        shape: "aspace:HansardRoll",
        description: "The roll of the committee's decisions",
        read: [{
          name: "getRoll",
          params: [],
          description: "the roll in sequence order",
          resultShape: "seq,motionId,title,winner,tally,precedent"
        }],
        invoke: [{
          name: "recordDecision",
          params: ["motionId", "title", "winner", "tally", "precedent"],
          description: "record a decision in the roll, once per invocation"
        }],
        objects: ["hansard"]
      }],
      kv: [{
        binding: "PRECEDENTS",
        description: "The committee's precedents by topic",
        shape: "aspace:Precedent",
        prefixes: ["precedent/"]
      }]
    };
  }
};
var src_default = {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === "/runs") {
      return Response.json(await env.HANSARD.getByName("hansard").runCount());
    }
    if (url.pathname === "/roll") {
      return Response.json(await env.HANSARD.getByName("hansard").getRoll());
    }
    if (url.pathname === "/precedent") {
      const key = url.searchParams.get("key") ?? "precedent/general";
      return Response.json({ key, value: await env.PRECEDENTS.get(key, "text") });
    }
    if (url.pathname === "/precedents") {
      const page = await env.PRECEDENTS.list({ prefix: url.searchParams.get("prefix") ?? "precedent/" });
      return Response.json({ keys: page.keys.map((k) => k.name), complete: page.list_complete });
    }
    return env.FLEET.getByName("connector").fetch(request);
  },
  scheduled(_event, env) {
    return env.FLEET.getByName("connector").fetch("https://cell/wake");
  }
};
export {
  Fleet2 as Fleet,
  Hansard,
  src_default as default
};
