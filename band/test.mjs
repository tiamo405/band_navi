// node band/test.mjs: the band puts a picture together from its parts, also after a lost one, and shows
// numbers and arrow only with the picture they were made for.
import assert from 'node:assert'
import { randomBytes } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { collector, decode } from './src/common/picture.js'

for (const size of [0, 1, 2, 3, 4, 3000, 4097]) {
  const bytes = randomBytes(size)
  assert.deepEqual(Buffer.from(decode(bytes.toString('base64'))), bytes)
}
const parts = (n, bytes, length) => {
  const text = bytes.toString('base64'), c = Math.ceil(text.length / length)
  return Array.from({ length: c }, (_, i) => ({ n, i, c, p: text.slice(i * length, (i + 1) * length) }))
}
const first = randomBytes(9000), second = randomBytes(5000), put = collector()
const old = parts(1, first, 3000), now = parts(2, second, 3000)
assert.equal(put(old[0]), null)
let got = null
for (const m of now) {
  assert.equal(got, null)
  got = put(m)
}
assert.deepEqual(Buffer.from(got), second)

// The page itself, without the band around it.
const source = readFileSync(new URL('./src/pages/index/index.ux', import.meta.url), 'utf8')
const script = source.match(/<script>([^]*)<\/script>/)[1].replace(/^import .*$/gm, '').replace('export default', 'return')
const written = [], deleted = [], buzzed = []
globalThis.runGC = () => {}
const none = { setKeepScreenOn() {}, terminate() {} }
const files = { list() {}, delete: f => deleted.push(f.uri), writeArrayBuffer: f => written.push(f) }
const page = new Function('app', 'brightness', 'file', 'interconnect', 'vibrator', 'collector', script)(
  none, none, files, { instance: () => ({ send() {} }) }, { vibrate: v => buzzed.push(v.mode) }, collector)
Object.assign(page, page.private)
page.onInit()
const send = m => page.got(JSON.stringify(m))
const picture = n => parts(n, first, 3000).forEach(m => send({ t: 'img', ...m }))
const nav = (n, more) => send({ t: 'nav', n, b: 0, g: 0, d: '300 m', v: '47', x: 106, y: 292, a: 0, c: 0, ...more })
const seen = () => [page.distance, page.huge, page.speed, page.rider, page.alone]

picture(1)
nav(1, { b: 1 })
assert.deepEqual(seen(), ['', '', '', '', false], 'the picture is not there yet')
assert.deepEqual(buzzed, ['long'], 'the buzz does not wait')
written.shift().success()
assert.deepEqual(seen(), ['300 m', '', '47', '/common/r0.png', false])
assert.deepEqual([page.x, page.y], [82, 268])
nav(1, { d: '290 m', y: 250, a: 15, c: 1 })
assert.deepEqual([page.distance, page.y, page.rider, page.camera], ['290 m', 226, '/common/r15.png', true])
picture(2)
assert.equal(page.distance, '290 m', 'the old ones stay while the next picture comes')
nav(2, { g: 1, d: '100 m', v: '', x: -1, y: -1 })
assert.equal(page.distance, '290 m')
written.shift().success()
assert.deepEqual(seen(), ['', '100 m', '', '', true])
picture(3)
written.shift().success()
assert.deepEqual(seen(), ['', '', '', '', false], 'no big number over the map')
nav(3)
assert.deepEqual(seen(), ['300 m', '', '47', '/common/r0.png', false])
page.shown()
assert.equal(deleted.length, 2)
console.log('ALL PASSED')
