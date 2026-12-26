#!/usr/bin/env node
/**
 * Render every Magneetar brand asset from branding/magneetar-mark.svg.
 *
 *   NODE_PATH=dashboard/node_modules node scripts/render-brand-assets.js
 *
 * One master -> all icons. Run this instead of hand-editing a PNG; the
 * outputs are checked in because the Android/iOS builds and the Next.js
 * /public folder consume them directly. See docs/BRAND.md.
 */
const fs = require('fs');
const path = require('path');
const sharp = require('sharp');

const ROOT = path.resolve(__dirname, '..');
const MASTER = path.join(ROOT, 'branding/magneetar-mark.svg');
const MONO = path.join(ROOT, 'branding/magneetar-mark-mono.svg');

const master = fs.readFileSync(MASTER, 'utf8');
const mono = fs.readFileSync(MONO, 'utf8');

// The iOS App Store and maskable PWA icons must be fully opaque squares: the
// platform applies the mask itself, and a transparent corner renders as black.
const fullBleed = master.replace(
  /<rect x="0" y="0" width="512" height="512" rx="116"/,
  '<rect x="0" y="0" width="512" height="512" rx="0"',
);

if (fullBleed === master) {
  throw new Error('tile rect not found in master SVG — render aborted');
}

const render = (svg, size, out) =>
  sharp(Buffer.from(svg), { density: 384 })
    .resize(size, size, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } })
    .png({ compressionLevel: 9 })
    .toFile(out);

const jobs = [];

// Branding source set (favicons, docs, README)
for (const size of [16, 32, 48, 64, 96, 128, 256, 512]) {
  jobs.push([master, size, `branding/icon-${size}.png`]);
}

// Web dashboard
jobs.push([master, 192, 'dashboard/public/icon-192.png']);
jobs.push([master, 512, 'dashboard/public/icon-512.png']);
jobs.push([fullBleed, 512, 'dashboard/public/icon-maskable-512.png']);
jobs.push([fullBleed, 180, 'dashboard/public/apple-icon.png']);

// Android legacy launcher icons (API 24-25) and in-app logo artwork
const mipmaps = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
for (const [density, size] of Object.entries(mipmaps)) {
  jobs.push([master, size, `android-app/app/src/main/res/mipmap-${density}/ic_launcher.png`]);
}
jobs.push([master, 512, 'android-app/app/src/main/res/drawable/magneetar_logo.png']);

// iOS application icon (the asset catalog references exactly this one file)
jobs.push([fullBleed, 1024, 'ios-app/Magneetar/Assets.xcassets/AppIcon.appiconset/AppIcon.png']);

const copy = [
  [master, 'dashboard/public/favicon.svg'],
  [master, 'dashboard/public/brand/mark.svg'],
  [mono, 'dashboard/public/brand/mark-mono.svg'],
];

(async () => {
  for (const [svg, size, rel] of jobs) {
    const out = path.join(ROOT, rel);
    fs.mkdirSync(path.dirname(out), { recursive: true });
    await render(svg, size, out);
    console.log(`rendered ${rel} (${size}px)`);
  }
  for (const [svg, rel] of copy) {
    const out = path.join(ROOT, rel);
    fs.mkdirSync(path.dirname(out), { recursive: true });
    fs.writeFileSync(out, svg);
    console.log(`copied   ${rel}`);
  }
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
