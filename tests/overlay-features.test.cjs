const fs = require('node:fs');
const vm = require('node:vm');
const assert = require('node:assert/strict');

const html = fs.readFileSync('app/src/main/assets/lyrics_overlay.html', 'utf8');

// 1. All scripts parse cleanly
for (const script of html.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g)) {
  new vm.Script(script[1]);
}

// 2. Playback transport buttons, volume & supplement chips removed; fixed source-chip/progress/lyrics-viewport preserved
assert.ok(!html.includes('id="previous-button"'), 'previous-button must be removed');
assert.ok(!html.includes('id="play-pause-button"'), 'play-pause-button must be removed');
assert.ok(!html.includes('id="next-button"'), 'next-button must be removed');
assert.ok(!html.includes('id="volume-chip"'), 'volume-chip must be removed');
assert.ok(!html.includes('id="volume-value"'), 'volume-value must be removed');
assert.ok(!html.includes('id="supplement-chip"'), 'supplement-chip must be removed');
assert.ok(!html.includes('chipsMarquee'), 'source row horizontal marquee must be removed');
assert.ok(!html.includes('--bg-mode-factor'), 'low/medium/high mode factor must not change transparency');
assert.ok(html.includes('id="source-chip"'), 'source-chip must remain');
assert.ok(html.includes('width:112px; min-width:112px; max-width:112px'), 'source-chip width must be fixed and equal');
assert.ok(html.includes('text-overflow:clip'), 'source-chip must clip cleanly when window is narrow');
assert.ok(html.includes("ui.source.textContent=data.source||'歌词源'"), 'source-chip must only show source platform name');
assert.ok(html.includes('id="progress-shell"'), 'progress-shell must remain');
assert.ok(html.includes('id="lyrics-viewport"'), 'lyrics-viewport must remain');
assert.ok(html.includes('id="solid-bg"'), 'solid-bg container must exist');

// 3. Test fallbackTrackDisplay and preferredCandidateIndex
const fallbackFn = html.slice(
  html.indexOf('    function fallbackTrackDisplay()'),
  html.indexOf('    function renderLyrics(')
);
const prefFn = html.slice(
  html.indexOf('    function preferredCandidateIndex()'),
  html.indexOf('    let manualSourceKey=')
);
const ctx = {
  playback: {
    track: '夜に駆ける',
    artist: 'YOASOBI',
    candidates: [
      { source: 'LRCLIB', lyrics: '[00:01]a', matchScore: 95 },
      { source: 'QQ音乐', lyrics: '[00:01]a', matchScore: 95 },
      { source: '网易云音乐', lyrics: '[00:01]a', matchScore: 95 },
    ],
  },
  defaultLyricSource: 'auto',
  candidateQuality: (c) => (c.source === '网易云音乐' ? 300 : 100),
};
vm.createContext(ctx);
vm.runInContext(fallbackFn + '\n' + prefFn, ctx);

assert.equal(ctx.fallbackTrackDisplay(), '夜に駆ける - YOASOBI');
ctx.playback.artist = '';
assert.equal(ctx.fallbackTrackDisplay(), '夜に駆ける');
ctx.playback.track = '';
assert.equal(ctx.fallbackTrackDisplay(), '暂无歌词');

assert.equal(ctx.preferredCandidateIndex(), 2, 'auto prefers highest quality candidate');
ctx.defaultLyricSource = 'QQ音乐';
assert.equal(ctx.preferredCandidateIndex(), 1, 'explicit default source takes priority');
ctx.defaultLyricSource = 'NonExistent';
assert.equal(ctx.preferredCandidateIndex(), 2, 'missing preferred source falls back to quality');

// 4. Test compact word-timed non-overflowing line does NOT shift left
const wordFollowSlice = html.slice(
  html.indexOf('    function updateCompactWordProgress('),
  html.indexOf('    function cachedLyrics(')
);
const fakeSpan = { offsetLeft: 0, offsetWidth: 40, dataset: {}, style: { setProperty() {} } };
const fakeContent = {
  scrollWidth: 120,
  style: { transform: 'translate3d(-6px,0,0)' },
  getBoundingClientRect: () => ({ width: 120 }),
  querySelectorAll: () => [fakeSpan],
};
const fakeViewport = {
  clientWidth: 320,
  classList: { toggle() {} },
  querySelector: () => fakeContent,
};
const wordCtx = {
  performance: { now: () => 1000 },
  compactWordFollow: { key: '', shift: -6, target: -6, position: 0, lastAt: 0, width: 0, contentWidth: 0 },
  ui: { compactLyric: { querySelector: () => fakeViewport } },
};
vm.createContext(wordCtx);
vm.runInContext(wordFollowSlice, wordCtx);
wordCtx.updateCompactWordProgress(
  { t: 1000, text: '你好', words: [{ start: 1000, duration: 500, text: '你好' }] },
  1200
);
assert.equal(wordCtx.compactWordFollow.shift, 0, 'non-overflowing line shift must reset to 0');
assert.equal(fakeContent.style.transform, 'none', 'non-overflowing line must not translate');

// 5. Test setBackgroundTransparency mapping (0% -> alpha 1.000 opaque, 100% -> alpha 0.000 transparent)
const transparencyStart = html.indexOf('      setBackgroundTransparency(percent) {');
const transparencyEnd = html.indexOf('      setSolidBackgroundColor(hex) {');
const transparencyMethod = html.slice(transparencyStart, transparencyEnd);
const styleProps = new Map();
const toggledClasses = new Map();
const bgCtx = {
  backgroundTransparency: 0,
  document: {
    documentElement: { style: { setProperty: (k, v) => styleProps.set(k, v) } },
    body: { classList: { toggle: (k, v) => toggledClasses.set(k, v) } },
  },
};
vm.createContext(bgCtx);
vm.runInContext(`this.api = {\n${transparencyMethod}\n};`, bgCtx);

bgCtx.api.setBackgroundTransparency(0);
assert.equal(styleProps.get('--bg-alpha'), '1.000', '0% transparency must be fully opaque');
assert.equal(toggledClasses.get('bg-fully-transparent'), false);

bgCtx.api.setBackgroundTransparency(30);
assert.equal(styleProps.get('--bg-alpha'), '0.700', '30% transparency must yield 0.700 alpha');
assert.equal(toggledClasses.get('bg-fully-transparent'), false);

bgCtx.api.setBackgroundTransparency(100);
assert.equal(styleProps.get('--bg-alpha'), '0.000', '100% transparency must be fully transparent');
assert.equal(toggledClasses.get('bg-fully-transparent'), true);

console.log('PASS: overlay features, no-lyrics fallback, default source, transparency scale, compact non-overflow fix');
