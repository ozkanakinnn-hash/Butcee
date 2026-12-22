// Uygulama simgeleri: catalog/logo.svg → Android, iPhone ve mağaza PNG'leri. Çalıştır: node tools/make_icons.mjs
import { createRequire } from 'node:module'
import fs from 'node:fs'
import path from 'node:path'
const { chromium } = createRequire(import.meta.url)('playwright')
const root = path.resolve(import.meta.dirname, '..'), svg = fs.readFileSync(root + '/catalog/logo.svg', 'utf8')
const inner = svg.replace(/^<svg[^>]*>/, '').replace(/<\/svg>\s*$/, ''), art = inner.replace(/<rect width="96" height="96"[^>]*\/>/, '')
// Tek renkli simge: zarf dolu, kuşak ve düğüm kesik
const mono = `<mask id="m"><rect width="96" height="96" fill="#000"/><rect x="16" y="26" width="64" height="46" rx="5" fill="#fff"/><path d="M16 44h64" stroke="#000" stroke-width="2.500"/><path d="M16 55h64" stroke="#000" stroke-width="2.500"/><path d="M48 49q-20-17-21-1t21 1q20-17 21-1t-21 1z" fill="#000"/><path d="M46 52l-9 17 8-3 3 6 3-6 8 3-9-17z" fill="#000"/><circle cx="48" cy="50" r="4" fill="#fff"/></mask><rect width="96" height="96" fill="#fff" mask="url(#m)"/>`
const page = await (await chromium.launch()).newPage()
async function out(file, size, body, { zoom = 1, round = 0 } = {}) {
  const w = 96 / zoom, o = (96 - w) / 2; await page.setViewportSize({ width: size, height: size })
  await page.setContent(`<style>*{margin:0}body{background:transparent}svg{display:block;border-radius:${round}px}</style><svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="${o} ${o} ${w} ${w}">${body}</svg>`)
  file = path.join(root, file); fs.mkdirSync(path.dirname(file), { recursive: true }); await page.screenshot({ path: file, omitBackground: true })
}
const res = 'app/src/main/res'
for (const [n, k] of [['mdpi', 1], ['hdpi', 1.5], ['xhdpi', 2], ['xxhdpi', 3], ['xxxhdpi', 4]]) {
  await out(`${res}/drawable-${n}/ic_foreground.png`, 108 * k, art, { zoom: .8 }); await out(`${res}/drawable-${n}/ic_monochrome.png`, 108 * k, mono, { zoom: .8 })
  await out(`${res}/mipmap-${n}/ic_launcher.png`, 48 * k, inner, { round: 11 * k })
}
await out('iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon.png', 1024, inner); await out('store/play-icon-512.png', 512, inner)
await page.context().browser().close()
