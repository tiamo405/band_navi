// A picture comes as base64 in parts; put(message) gives the bytes of the PNG once all are there.
const SIGNS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/'

export function decode(text) {
  const out = new Uint8Array(Math.floor(text.replace(/=+$/, '').length * 3 / 4))
  let bits = 0, held = 0, at = 0
  for (let i = 0; i < text.length && at < out.length; i++) {
    bits = (bits << 6 | SIGNS.indexOf(text[i])) & 0xffffff
    held += 6
    if (held >= 8) {
      held -= 8
      out[at++] = bits >> held & 255
    }
  }
  return out
}

export function collector() {
  let number = -1, parts = [], got = 0
  // m: n number of the picture, i this part, c how many parts, p the text
  return function put(m) {
    if (m.n !== number) {
      number = m.n
      parts = []
      got = 0
    }
    if (parts[m.i] === undefined) {
      parts[m.i] = m.p
      got++
    }
    if (got < m.c) {
      return null
    }
    const bytes = decode(parts.join(''))
    parts = []
    got = 0
    number = -1
    return bytes
  }
}
