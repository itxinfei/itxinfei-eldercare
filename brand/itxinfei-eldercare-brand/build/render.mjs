// 心飞养老 · 品牌资产生成器：SVG -> PNG 批量导出
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';

const require = createRequire('D:/MyCode/itxinfei-eldercare/brand/.tools/');
const sharp = require('sharp');

const ROOT = path.dirname(fileURLToPath(import.meta.url)); // build/
const BRAND = path.resolve(ROOT, '..');                    // itxinfei-eldercare-brand/
const OUT = path.join(BRAND, 'out');
const uiIcons = (await import('./icons-ui.js')).default;
const appIcons = (await import('./icons-app.js')).default;
const adminIcons = (await import('./icons-admin.js')).default;

const INK = '#2B2F36';      // 深墨（默认线性色）
const GRAY = '#8A8F99';     // 次要灰
const ORANGE_DARK = '#F0530A';    // 心飞橙
const ORANGE = '#FF8A3D';   // 亮橙
const RED = '#E94739';
const GREEN = '#1DC779';
const BLUE = '#2AA9E0';
const WECHAT = '#07C160';

function svgWrap(inner, color = 'currentColor') {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="${color}" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${inner}</svg>`;
}
const write = (p, s) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, s, 'utf8'); };

// ---------- 1. 三套线性图标 SVG ----------
for (const [dir, set] of [['ui', uiIcons], ['app', appIcons], ['admin', adminIcons]]) {
  for (const [name, body] of Object.entries(set)) {
    write(path.join(OUT, 'svg', dir, `${name}.svg`), svgWrap(body));
  }
}

// ---------- 2. PNG 导出助手 ----------
async function png(svgStr, w, h, out, { color } = {}) {
  let s = svgStr;
  if (color) s = s.replaceAll('currentColor', color);
  const img = sharp(Buffer.from(s)).resize(w, h, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } });
  fs.mkdirSync(path.dirname(out), { recursive: true });
  await img.png().toFile(out);
}

// ---------- 3. App 目标资源（沿用现有文件名/尺寸，可直接覆盖） ----------
const appTargets = {
  'home.png':         ['tab-home', 46, GRAY],
  'homeHover.png':    ['tab-home', 46, ORANGE_DARK],
  'family.png':       ['tab-family', 46, GRAY],
  'familyHover.png':  ['tab-family', 46, ORANGE_DARK],
  'serve.png':        ['tab-service', 46, GRAY],
  'serveHover.png':   ['tab-service', 46, ORANGE_DARK],
  'my.png':           ['tab-my', 46, GRAY],
  'myHover.png':      ['tab-my', 46, ORANGE_DARK],
  'arrows.png':       ['chevron-left', 42, INK],
  'back@2x.png':      ['chevron-left', 42, INK],
  'clear.png':        ['clear', 28, '#B3B8BF'],
  'close.png':        ['close', 88, INK],
  'delect.png':       ['trash', 30, ORANGE_DARK],
  'button-more.png':  ['more-h', 42, INK],
  'button-close.png': ['close', 42, INK],
  'icon-tfyy.png':    ['calendar-check', 80, ORANGE_DARK],
  'icon-cgyy.png':    ['location', 82, BLUE],
  'icon-yly.png':     ['building', 82, ORANGE_DARK],
  'icon-bdjr.png':    ['user-plus', 82, ORANGE],
  'icon-wdfw.png':    ['grid', 82, ORANGE_DARK],
  'icon-wdzd.png':    ['receipt', 82, ORANGE_DARK],
  'icon-dfw.png':     ['clock', 54, ORANGE],
  'icon-dzf.png':     ['wallet', 54, ORANGE_DARK],
  'icon-dwc.png':     ['success', 54, GREEN],
  'icon-yzx.png':     ['rotate-ccw', 54, GRAY],
  'icon-xzjk@2x.png': ['folder-heart', 102, ORANGE_DARK],
  'icon-xueya@2x.png':['gauge', 102, RED],
  'icon-xy@2x.png':   ['droplet', 102, BLUE],
  'icon-tw@2x.png':   ['thermometer', 102, ORANGE],
  'icon-gx.png':      ['users', 22, INK],
  'xiala2@2x.png':    ['chevron-down', 18, INK],
  'wechat.png':       ['chat', 48, WECHAT],
  'pdf.png':          ['file', 120, RED],
  'success.png':      ['success', 130, GREEN],
  'warning.png':      ['warning', 82, '#F5A623'],
  'wuwang.png':       ['wifi-off', 322, GRAY],
  'zwnr2x.png':       ['inbox', 322, GRAY],
};
const allIcons = { ...uiIcons, ...appIcons, ...adminIcons };
for (const [file, [icon, size, color]] of Object.entries(appTargets)) {
  await png(svgWrap(allIcons[icon]), size, size, path.join(OUT, 'png', 'app', file), { color });
}
// logo / 头像 / 吉祥物（App）
const mark = fs.readFileSync(path.join(BRAND, 'logo', 'itxinfei-eldercare-logo-mark.svg'), 'utf8');
await png(mark, 174, 174, path.join(OUT, 'png', 'app', 'logo.png'));
await png(mark, 152, 152, path.join(OUT, 'png', 'app', 'pic-tp.png'));
await png(mark, 170, 170, path.join(OUT, 'png', 'app', 'noSecondMenu-menu-headPic.png'));
// 默认头像
const avatar = `<svg xmlns="http://www.w3.org/2000/svg" width="108" height="108" viewBox="0 0 108 108"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FFB067"/><stop offset="1" stop-color="#F0530A"/></linearGradient></defs><circle cx="54" cy="54" r="54" fill="url(#g)"/><circle cx="54" cy="41" r="15" fill="#FFFFFF"/><path d="M54 60c-12 0-21 8-21 19v9h42v-9c0-11-9-19-21-19Z" fill="#FFFFFF"/></svg>`;
await png(avatar, 108, 110, path.join(OUT, 'png', 'app', 'head.png'));

// ---------- 4. Admin 图标 PNG（48px，品牌橙 + 深墨两套） ----------
for (const [name, body] of Object.entries({ ...adminIcons, ...uiIcons })) {
  await png(svgWrap(body), 48, 48, path.join(OUT, 'png', 'admin', `${name}-brand.png`), { color: ORANGE_DARK });
  await png(svgWrap(body), 48, 48, path.join(OUT, 'png', 'admin', `${name}-ink.png`), { color: INK });
}

// ---------- 5. Logo PNG 套件 ----------
const logoMark = fs.readFileSync(path.join(BRAND, 'logo', 'itxinfei-eldercare-logo-mark.svg'), 'utf8');
const logoH = fs.readFileSync(path.join(BRAND, 'logo', 'itxinfei-eldercare-logo-horizontal.svg'), 'utf8');
const logoS = fs.readFileSync(path.join(BRAND, 'logo', 'itxinfei-eldercare-logo-stacked.svg'), 'utf8');
const logoW = fs.readFileSync(path.join(BRAND, 'logo', 'itxinfei-eldercare-logo-white.svg'), 'utf8');
const logoM = fs.readFileSync(path.join(BRAND, 'logo', 'itxinfei-eldercare-logo-mono.svg'), 'utf8');
const LOGO_OUT = path.join(OUT, 'png', 'logo');
fs.mkdirSync(LOGO_OUT, { recursive: true });
fs.mkdirSync(path.join(OUT, 'bg'), { recursive: true });
for (const s of [1024, 512, 384, 192, 144, 120, 96, 64, 48, 32, 16]) {
  await sharp(Buffer.from(logoMark)).resize(s, s).png().toFile(path.join(LOGO_OUT, `mark-${s}.png`));
}
await sharp(Buffer.from(logoH)).png().toFile(path.join(LOGO_OUT, 'horizontal.png'));
await sharp(Buffer.from(logoH)).resize(1600, 320).png().toFile(path.join(LOGO_OUT, 'horizontal@2x.png'));
await sharp(Buffer.from(logoS)).png().toFile(path.join(LOGO_OUT, 'stacked.png'));
await sharp(Buffer.from(logoS)).resize(1024, 1320).png().toFile(path.join(LOGO_OUT, 'stacked@2x.png'));
await sharp(Buffer.from(logoW)).png().toFile(path.join(LOGO_OUT, 'white.png'));
await sharp(Buffer.from(logoM)).png().toFile(path.join(LOGO_OUT, 'mono.png'));

// ---------- 6. 背景图 ----------
const bgLogin = fs.readFileSync(path.join(BRAND, 'bg', 'bg-login.svg'), 'utf8');
const bgLaunch = fs.readFileSync(path.join(BRAND, 'bg', 'bg-launch.svg'), 'utf8');
const bgPattern = fs.readFileSync(path.join(BRAND, 'bg', 'bg-pattern.svg'), 'utf8');
await sharp(Buffer.from(bgLogin)).jpeg({ quality: 88 }).toFile(path.join(OUT, 'bg', 'login.jpg'));
await sharp(Buffer.from(bgLogin)).png().toFile(path.join(OUT, 'bg', 'login.png'));
await sharp(Buffer.from(bgLaunch)).jpeg({ quality: 90 }).toFile(path.join(OUT, 'bg', 'launch.jpg'));
await sharp(Buffer.from(bgPattern)).png().toFile(path.join(OUT, 'bg', 'pattern.png'));

// ---------- 7. 图标墙预览页 ----------
const groups = [['UI 基础', uiIcons], ['App 专有', appIcons], ['Admin 专有', adminIcons]];
let cards = '';
for (const [title, set] of groups) {
  cards += `<h2>${title}</h2><div class="grid">`;
  for (const name of Object.keys(set)) {
    cards += `<div class="card"><img src="./svg/${title === 'UI 基础' ? 'ui' : title === 'App 专有' ? 'app' : 'admin'}/${name}.svg"><span>${name}</span></div>`;
  }
  cards += '</div>';
}
const preview = `<!doctype html><html><head><meta charset="utf-8"><style>
body{font-family:'Microsoft YaHei',sans-serif;background:#f7f8fa;margin:0;padding:32px;color:#20232a}
h1{margin:0 0 8px}h2{margin:28px 0 12px;font-size:16px;color:#6B7280}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(120px,1fr));gap:12px}
.card{background:#fff;border:1px solid #eceef1;border-radius:10px;padding:14px;text-align:center}
.card img{width:32px;height:32px;color:#20232a}
.card span{display:block;margin-top:8px;font-size:11px;color:#8A8F99;word-break:break-all}
</style></head><body><h1>心飞养老 · 图标库</h1>${cards}</body></html>`;
write(path.join(OUT, 'preview-icons.html'), preview);

console.log('done');
