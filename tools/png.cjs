// Node 22+. RGB integers are opaque. A null pixel is transparent.
const zlib = require('node:zlib');

function word(number) {
  const bytes = Buffer.alloc(4);
  bytes.writeUInt32BE(number);
  return bytes;
}

function chunk(name, bytes) {
  const data = Buffer.concat([Buffer.from(name), bytes]);
  return Buffer.concat([word(bytes.length), data, word(zlib.crc32(data))]);
}

module.exports = function png(width, height, pixel) {
  const stride = width * 4 + 1;
  const raw = Buffer.alloc(height * stride);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const color = pixel(x, y);
      if (color == null) continue;
      if (!Number.isInteger(color) || color < 0 || color > 0xffffff) throw Error('Invalid pixel at ' + [x, y]);
      raw.writeUInt32BE(color * 256 + 255, y * stride + x * 4 + 1);
    }
  }
  return Buffer.concat([
    Buffer.from('89504e470d0a1a0a', 'hex'),
    chunk('IHDR', Buffer.concat([word(width), word(height), Buffer.from([8, 6, 0, 0, 0])])),
    chunk('IDAT', zlib.deflateSync(raw, {level: 9})), chunk('IEND', Buffer.alloc(0))
  ]);
};
