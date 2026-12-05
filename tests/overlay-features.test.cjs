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
assert.ok(!html.includes('正在匹配歌词'), 'loading placeholder "正在匹配歌词…" must be removed');
assert.ok(!html.includes('lowDrift'), 'low-load background animations must be removed for static rendering');
assert.ok(!html.includes('ensureFluidRenderer'), 'WebGL fluid animation loop must be removed for static rendering');
assert.ok(!html.includes('id="fluid"'), 'fluid canvas must be removed');
assert.ok(html.includes('body.background-low #low-fluid') && html.includes('body.background-medium #low-fluid') && html.includes('body.background-high #low-fluid'), 'low/medium/high must all render static #low-fluid');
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

// 6. Test "纯音乐" payload rejection and cache filtering
const cacheSlice = html.slice(
  html.indexOf('    function cachedLyrics('),
  html.indexOf('    function lyricsCandidateSignature(')
);
const storage = new Map();
const cacheCtx = {
  LYRICS_CACHE_SCHEMA: 4,
  localStorage: {
    getItem: (k) => (storage.has(k) ? storage.get(k) : null),
    setItem: (k, v) => storage.set(k, v),
  },
};
vm.createContext(cacheCtx);
vm.runInContext(cacheSlice, cacheCtx);

assert.equal(cacheCtx.isUsableLyricPayload('[00:00]纯音乐，请欣赏'), false);
assert.equal(cacheCtx.isUsableLyricPayload('[00:00]純音樂，請欣賞'), false);
assert.equal(cacheCtx.isUsableLyricPayload('[00:01]普通歌词内容'), true);

const cacheKey = 'song\u0000artist';
storage.set(
  'lobsta-lyrics:' + cacheCtx.hash(cacheKey),
  JSON.stringify({
    schema: 4,
    savedAt: Date.now(),
    lyrics: '[00:00]纯音乐，请欣赏',
    alternatives: [{ source: 'QQ音乐', lyrics: '[00:00]本曲为纯音乐' }],
  })
);
assert.equal(cacheCtx.cachedLyrics(cacheKey), null, 'stale instrumental cache must be ignored');

// 7. Test no-lyrics fallback infinite marquee timing (spaces separator + 1s pause at start)
const loopSlice = html.slice(
  html.indexOf('    const FALLBACK_LOOP_SPACES ='),
  html.indexOf('    function setCompactTiming(')
);
let recordedAnim = null;
const makeFakeEl = (tag) => ({
  tag,
  className: '',
  textContent: '',
  attrs: {},
  setAttribute(k, v) { this.attrs[k] = v; },
  getBoundingClientRect() {
    if (this.className === 'loop-primary') return { left: 0, width: 320 };
    if (this.className === 'loop-spacer') return { left: 320, width: 48 };
    if (this.className === 'loop-copy') return { left: 368, width: 320 };
    return { left: 0, width: 0 };
  },
});
const loopContent = {
  dataset: {},
  style: {},
  textContent: 'Very Long Track Name - Very Long Artist Name',
  scrollWidth: 320,
  children: [],
  getBoundingClientRect() { return { width: this.scrollWidth }; },
  replaceChildren(...nodes) { this.children = nodes; },
  animate(keyframes, options) {
    recordedAnim = { keyframes, options, cancel() {} };
    return recordedAnim;
  },
};
const loopClasses = new Set();
const loopViewport = {
  clientWidth: 180,
  offsetHeight: 36,
  dataset: {},
  classList: {
    add: (c) => loopClasses.add(c),
    remove: (c) => loopClasses.delete(c),
  },
  querySelector: () => loopContent,
};
const loopCtx = {
  WeakMap,
  lyricFontScale: 1,
  document: { createElement: makeFakeEl },
  ui: { lyrics: { querySelector: () => null } },
  requestAnimationFrame: () => 1,
  cancelAnimationFrame: () => {},
};
vm.createContext(loopCtx);
vm.runInContext(loopSlice, loopCtx);

const timing = loopCtx.buildFallbackLoopTiming(368, 1);
assert.equal(timing.pauseMs, 1000);
assert.equal(timing.pauseOffset, 1000 / timing.totalMs);
assert.equal(timing.shiftPx, -368);

loopCtx.applyFallbackLoopMarquee(loopViewport, '.empty-scroll-text');
assert.ok(loopClasses.has('marquee-loop'), 'overflowing fallback must activate marquee-loop');
const fallbackSpaces = vm.runInContext('FALLBACK_LOOP_SPACES', loopCtx);
assert.equal(loopContent.children[1].textContent, fallbackSpaces);
assert.ok(fallbackSpaces.length >= 4, 'separator must use multiple spaces');
assert.equal(recordedAnim.options.iterations, Infinity);
assert.equal(recordedAnim.keyframes[0].transform, 'translate3d(0,0,0)');
assert.equal(recordedAnim.keyframes[1].transform, 'translate3d(0,0,0)');
assert.equal(Math.round(recordedAnim.keyframes[1].offset * recordedAnim.options.duration), 1000);
assert.equal(recordedAnim.keyframes[2].transform, 'translate3d(-368px,0,0)');

recordedAnim = null;
loopViewport.clientWidth = 400;
loopContent.scrollWidth = 320;
loopCtx.applyFallbackLoopMarquee(loopViewport, '.empty-scroll-text');
assert.ok(!loopClasses.has('marquee-loop'), 'non-overflowing fallback must not loop');
assert.equal(recordedAnim, null, 'non-overflowing fallback must not start animation');

// 8. Test real candidateQuality + preferredCandidateIndex priority (QQ音乐 > 网易云音乐 > LRCLIB)
const prioritySlice = html.slice(
  html.indexOf('    function sourcePriority(source)'),
  html.indexOf('    let manualSourceKey=')
);
const priorityCtx = {
  parseLrc: (raw) => (raw ? [{ t: 1000, text: 'line' }] : []),
  plainLyrics: (raw) => (raw ? [{ t: 0, text: 'line', plain: true }] : []),
  completeWordLyrics: () => [],
  attachTranslations: (lines) => lines,
  translationMode: 'bilingual',
  defaultLyricSource: 'auto',
  playback: {
    candidates: [
      { source: 'LRCLIB', lyrics: '[00:01]a', matchScore: 100 },
      { source: '网易云音乐', lyrics: '[00:01]a', matchScore: 100 },
      { source: 'QQ音乐', lyrics: '[00:01]a', matchScore: 95 },
    ],
  },
};
vm.createContext(priorityCtx);
vm.runInContext(prioritySlice, priorityCtx);
assert.equal(priorityCtx.preferredCandidateIndex(), 2, 'auto mode must prioritize QQ音乐 over 网易云音乐 and LRCLIB');
priorityCtx.playback.candidates = [
  { source: 'LRCLIB', lyrics: '[00:01]a', matchScore: 100 },
  { source: '网易云音乐', lyrics: '[00:01]a', matchScore: 95 },
];
assert.equal(priorityCtx.preferredCandidateIndex(), 1, 'auto mode must prioritize 网易云音乐 over LRCLIB');
priorityCtx.defaultLyricSource = 'LRCLIB';
assert.equal(priorityCtx.preferredCandidateIndex(), 0, 'explicit default source must still override');

// 9. Test renderLyrics([], "", false) clears without showing "正在匹配歌词…" or premature fallback
const renderSlice = html.slice(
  html.indexOf('    function renderLyrics('),
  html.indexOf('    let compactLineKey =')
);
let clearedCompact = false;
const renderCtx = {
  lyricsRelayoutEpoch: 0,
  lyricsTrackingSuspended: false,
  resetManualLyricsScroll: () => {},
  cancelFallbackLoopAnimation: () => {},
  fallbackTrackDisplay: () => 'Song - Artist',
  clearCompactLyric: () => { clearedCompact = true; },
  setCompactLyric: () => { throw new Error('must not render fallback compact lyric while silently loading'); },
  updateEmptyLineMarquee: () => {},
  requestAnimationFrame: (fn) => fn(),
  playback: { lyrics: [], active: -1 },
  ui: {
    lyrics: {
      classList: { add() {}, remove() {} },
      querySelectorAll: () => [],
      innerHTML: 'old',
      style: { transform: '' },
    },
  },
};
vm.createContext(renderCtx);
vm.runInContext(renderSlice, renderCtx);
renderCtx.renderLyrics([], '', false);
assert.equal(renderCtx.ui.lyrics.innerHTML, '', 'silent loading must clear lyrics container');
assert.equal(clearedCompact, true, 'silent loading must clear compact lyric');

console.log('PASS: overlay features, no-lyrics fallback, default source, transparency scale, compact non-overflow fix, instrumental filter, fallback marquee, source priority, static background');
