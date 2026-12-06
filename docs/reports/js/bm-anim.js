/* =====================================================================
   Bad Monkey animation engine (site-template look). Shared by the web
   pages (cards-kit.html) and the slide pages (site-slides/).
     BMA.register(scene)          scene = { id, kicker, title, lede, w, h, loop, still, beats:[{t,text}], build(k) -> render(t) }
     BMA.mount(el, id, opts)      draws the scene into el. opts.mode: 'web' (controls + beat list) or 'slide' (bare)
   Every scene is a pure function of time, so ?t=9 freezes every scene at 9 s, ?still=1 shows each
   scene's still frame, and a capture tool can call window.__render(t) frame by frame. With
   "reduce motion" set, scenes open on their still frame. A scene pauses while it is off screen.
   Needs bm-cards.js first when a scene draws cards.
   ===================================================================== */
(function (root) {
  'use strict';
  const NS = 'http://www.w3.org/2000/svg';
  const C = {
    ink: '#22242b', ink2: '#292832', paper: '#f5f3ec', card: '#fcfbf7', muted: '#60616b', purple: '#80738f',
    lav: '#d8d0e6', lav2: '#eae5f1', mint: '#82dbb5', mint2: '#adf2dc', green: '#53765c', postit: '#f2e9b8',
    red: '#c4553f', slate: '#cfd8e3', yellow: '#efe2a6', sage: '#cfe0cf', dark: '#282833', foot: '#f3f1ea',
    papers: { lav: ['#ece7f1', '#ddd5e6'], green: ['#e8ede3', '#d6dfd1'], slate: ['#e4e7ea', '#d3d8dd'], yellow: ['#f6f1da', '#e9e0b9'], cream: ['#f5f3ec', '#e9e5da'], night: ['#22222c', '#30303d'] }
  };
  const FONT = { mono: "'DM Mono','Courier New',monospace", sans: "'DM Sans',Arial,sans-serif", display: "'Space Grotesk','DM Sans',Arial,sans-serif" };
  const SCENES = {};
  const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
  const ease = x => x < .5 ? 2 * x * x : 1 - Math.pow(-2 * x + 2, 2) / 2;
  const seg = (t, a, b) => ease(clamp((t - a) / (b - a)));
  const lin = (t, a, b) => clamp((t - a) / (b - a));
  const win = (t, a, b, f = .35) => (t < a || t > b) ? 0 : Math.min(seg(t, a, a + f), 1 - seg(t, b - f, b));
  const lerp = (a, b, k) => a + (b - a) * k;

  /* ---------- the drawing kit handed to scene.build ---------- */
  function kit(svg, W, H) {
    const cache = new WeakMap();
    const el = (tag, a, parent) => {
      const e = document.createElementNS(NS, tag);
      for (const k in a) if (a[k] != null) e.setAttribute(k, a[k]);
      (parent || svg).appendChild(e);
      return e;
    };
    const set = (e, k, v) => {
      const s = typeof v === 'number' ? String(Math.round(v * 100) / 100) : v;
      let m = cache.get(e); if (!m) { m = {}; cache.set(e, m); }
      if (m[k] !== s) { m[k] = s; e.setAttribute(k, s); }
    };
    const defs = el('defs', {});
    Object.keys(C.papers).forEach(n => {
      const p = el('pattern', { id: 'bma-gp-' + n, width: 26, height: 26, patternUnits: 'userSpaceOnUse' }, defs);
      el('rect', { width: 26, height: 26, fill: C.papers[n][0] }, p);
      el('path', { d: 'M26 0H0V26', fill: 'none', stroke: C.papers[n][1], 'stroke-width': 1 }, p);
    });
    [['bma-ah', C.ink], ['bma-ah-p', C.purple], ['bma-ah-g', C.green], ['bma-ah-r', C.red]].forEach(([id, c]) => {
      const m = el('marker', { id, viewBox: '0 0 10 10', refX: 8.5, refY: 5, markerWidth: 6, markerHeight: 6, orient: 'auto-start-reverse' }, defs);
      el('path', { d: 'M0 0L10 5L0 10z', fill: c }, m);
    });
    const k = {
      svg, W, H, C, FONT, el, set, seg, lin, win, lerp, clamp, ease,
      g: (a, parent) => el('g', a || {}, parent),
      op: (e, v) => set(e, 'opacity', v),
      move: (e, x, y, extra) => set(e, 'transform', 'translate(' + (Math.round(x * 10) / 10) + ' ' + (Math.round(y * 10) / 10) + ')' + (extra || '')),
      text(x, y, s, o = {}) {
        const t = el('text', { x, y, 'font-size': o.size || 20, fill: o.fill || C.ink, 'text-anchor': o.anchor || 'start',
          'font-family': FONT[o.font || 'sans'], 'font-weight': o.weight || 400, 'letter-spacing': o.ls || null, opacity: o.opacity }, o.parent);
        t.textContent = s;
        return t;
      },
      // several lines; s may be an array of lines or a string wrapped at o.max characters
      para(x, y, s, o = {}) {
        const L = Array.isArray(s) ? s : (root.BMCARDS ? root.BMCARDS.lines(s, o.max || 40) : [s]);
        const g = el('g', {}, o.parent);
        L.forEach((l, i) => k.text(x, y + i * (o.lh || (o.size || 20) * 1.3), l, Object.assign({}, o, { parent: g, weight: (o.firstBold && i === 0) ? 700 : o.weight })));
        return g;
      },
      // ink box with a hard offset shadow; returns { g, rect, glow }
      box(x, y, w, h, o = {}) {
        const g = el('g', {}, o.parent);
        const glow = el('rect', { x: x - 7, y: y - 7, width: w + 14, height: h + 14, rx: (o.rx || 0) + 6, fill: 'none', stroke: o.glow || C.mint, 'stroke-width': 8, opacity: 0 }, g);
        const sh = o.sh == null ? 6 : o.sh;
        if (sh) el('rect', { x: x + sh, y: y + sh + 1, width: w, height: h, rx: o.rx || 0, fill: C.ink2 }, g);
        const rect = el('rect', { x, y, width: w, height: h, rx: o.rx || 0, fill: o.fill || C.card, stroke: o.stroke || C.ink2, 'stroke-width': o.sw || 2.5, 'stroke-dasharray': o.dash || null }, g);
        return { g, rect, glow, x, y, w, h };
      },
      // a box with a dark header strip (the console / runtime look)
      panel(x, y, w, h, title, o = {}) {
        const b = k.box(x, y, w, h, o);
        const hh = o.hh || 46;
        el('rect', { x, y, width: w, height: hh, fill: o.head || C.dark, stroke: C.ink2, 'stroke-width': 2.5 }, b.g);
        k.text(x + 18, y + hh / 2 + 8, title, { font: 'mono', size: o.hsize || 21, fill: o.headInk || C.paper, ls: '.04em', weight: 500, parent: b.g });
        return b;
      },
      paperRect(x, y, w, h, color, o = {}) { return el('rect', { x, y, width: w, height: h, fill: 'url(#bma-gp-' + (color || 'lav') + ')', stroke: o.stroke || null, 'stroke-width': o.sw || null, rx: o.rx || null }, o.parent); },
      kicker(x, y, s, o = {}) {
        const g = el('g', {}, o.parent);
        el('rect', { x, y: y - 13, width: 13, height: 13, fill: C.mint, stroke: C.ink2, 'stroke-width': 1.2 }, g);
        k.text(x + 22, y, s, { font: 'mono', size: o.size || 18, fill: o.fill || C.ink, ls: '.14em', parent: g });
        return g;
      },
      postit(x, y, w, h, label, s, o = {}) {
        const g = el('g', { transform: 'rotate(' + (o.rot == null ? -2 : o.rot) + ' ' + (x + w / 2) + ' ' + (y + h / 2) + ')' }, o.parent);
        el('rect', { x: x + 4, y: y + 5, width: w, height: h, fill: 'rgba(41,40,50,.18)' }, g);
        el('rect', { x, y, width: w, height: h, fill: C.postit, stroke: '#c9bb7a', 'stroke-width': 1 }, g);
        el('rect', { x: x + w / 2 - 34, y: y - 9, width: 68, height: 18, fill: 'rgba(233,229,218,.85)', stroke: '#d6d0bf' }, g);
        k.text(x + 16, y + 30, label, { font: 'mono', size: 13, fill: '#6b6440', ls: '.14em', parent: g });
        k.para(x + 16, y + 58, s, { font: 'mono', size: o.size || 18, max: o.max || Math.floor(w / 11), parent: g });
        return g;
      },
      pill(x, y, w, h, label, o = {}) {
        const g = el('g', {}, o.parent);
        const glow = el('rect', { x: x - 6, y: y - 6, width: w + 12, height: h + 12, rx: h / 2 + 6, fill: 'none', stroke: C.mint, 'stroke-width': 7, opacity: 0 }, g);
        el('rect', { x: x + 3, y: y + 4, width: w, height: h, rx: h / 2, fill: C.ink2 }, g);
        el('rect', { x, y, width: w, height: h, rx: h / 2, fill: o.fill || C.lav2, stroke: C.ink2, 'stroke-width': 2.2 }, g);
        k.text(x + w / 2, y + h / 2 + (o.size || 20) * 0.36, label, { anchor: 'middle', size: o.size || 20, weight: 500, font: o.font, fill: o.ink || C.ink, parent: g });
        return { g, glow };
      },
      arrow(d, o = {}) {
        return el('path', { d, fill: 'none', stroke: o.stroke || C.ink, 'stroke-width': o.sw || 3, 'stroke-dasharray': o.dash || null, 'stroke-linecap': 'round', 'stroke-linejoin': 'round',
          'marker-end': o.head === false ? null : 'url(#' + (o.marker || 'bma-ah') + ')', 'marker-start': o.both ? 'url(#' + (o.marker || 'bma-ah') + ')' : null, opacity: o.opacity }, o.parent);
      },
      // a token that travels along a path: { g, at(k) }
      token(label, o = {}) {
        const g = el('g', { opacity: 0 }, o.parent);
        const w = o.w || Math.max(64, label.length * (o.size || 17) * 0.62 + 26), h = o.h || 34;
        el('rect', { x: -w / 2 + 3, y: -h / 2 + 4, width: w, height: h, rx: h / 2, fill: C.ink2 }, g);
        el('rect', { x: -w / 2, y: -h / 2, width: w, height: h, rx: h / 2, fill: o.fill || C.mint, stroke: C.ink2, 'stroke-width': 2 }, g);
        k.text(0, (o.size || 17) * 0.36, label, { anchor: 'middle', font: 'mono', size: o.size || 17, fill: o.ink || C.ink, parent: g });
        let path = null, len = 0;
        return {
          g,
          on(p) { path = p; len = p.getTotalLength(); return this; },
          at(f, opacity) {
            if (!path) return;
            const pt = path.getPointAtLength(clamp(f) * len);
            k.move(g, pt.x, pt.y);
            k.op(g, opacity == null ? 1 : opacity);
          },
          hide() { k.op(g, 0); }
        };
      },
      hidden(d) { return el('path', { d, fill: 'none', stroke: 'none' }); },
      // a small figure: monkey / robot / drone avatar, laptop or server, with a label under it
      figure(x, y, s, kind, label, o = {}) {
        const g = el('g', { transform: 'translate(' + x + ' ' + y + ')' }, o.parent);
        const halo = el('circle', { cx: 0, cy: 0, r: s * 0.62, fill: C.mint, opacity: 0 }, g);
        const holder = el('svg', { x: -s / 2, y: -s / 2, width: s, height: s, viewBox: '0 0 64 64' }, g);
        let svgs = '';
        if (kind === 'laptop' || kind === 'server' || kind === 'tower' || kind === 'db' || kind === 'map' || kind === 'chip' || kind === 'person') svgs = GLYPH[kind];
        else if (root.BMCARDS) svgs = root.BMCARDS.avatar(Object.assign({ robot: kind === 'robot', drone: kind === 'drone' }, o.av || {}));
        holder.innerHTML = svgs.replace(/^<svg[^>]*>/, '').replace(/<\/svg>$/, '');
        let t = null;
        if (label) t = k.text(0, s / 2 + (o.lsize || 18) + 4, label, { anchor: 'middle', font: 'mono', size: o.lsize || 18, parent: g });
        return { g, halo, label: t };
      }
    };
    return k;
  }

  // simple 64x64 glyphs in the house ink
  const I = C.ink2;
  const GLYPH = {
    laptop: '<svg viewBox="0 0 64 64"><rect x="12" y="14" width="40" height="28" rx="2" fill="#eae5f1" stroke="' + I + '" stroke-width="3"/><rect x="17" y="19" width="30" height="18" fill="#22242b"/><path d="M6 48h52l-5-6H11z" fill="#d8d0e6" stroke="' + I + '" stroke-width="3" stroke-linejoin="round"/><circle cx="26" cy="28" r="2" fill="#82dbb5"/><circle cx="38" cy="28" r="2" fill="#82dbb5"/></svg>',
    server: '<svg viewBox="0 0 64 64"><g stroke="' + I + '" stroke-width="3"><rect x="14" y="8" width="36" height="14" fill="#cfd8e3"/><rect x="14" y="25" width="36" height="14" fill="#cfd8e3"/><rect x="14" y="42" width="36" height="14" fill="#cfd8e3"/></g><g fill="#82dbb5" stroke="' + I + '" stroke-width="1.5"><circle cx="22" cy="15" r="2.5"/><circle cx="22" cy="32" r="2.5"/><circle cx="22" cy="49" r="2.5"/></g></svg>',
    tower: '<svg viewBox="0 0 64 64"><g fill="none" stroke="' + I + '" stroke-width="3" stroke-linecap="round"><path d="M32 26L20 58M32 26l12 32M24 46h16"/><path d="M20 14a17 17 0 0 0 0 20M44 14a17 17 0 0 1 0 20M14 8a26 26 0 0 0 0 32M50 8a26 26 0 0 1 0 32"/></g><circle cx="32" cy="24" r="5" fill="#82dbb5" stroke="' + I + '" stroke-width="3"/></svg>',
    db: '<svg viewBox="0 0 64 64"><g stroke="' + I + '" stroke-width="3"><path d="M14 16v32c0 5 8 8 18 8s18-3 18-8V16" fill="#efe2a6"/><ellipse cx="32" cy="16" rx="18" ry="7" fill="#fcfbf7"/><path d="M14 32c0 5 8 8 18 8s18-3 18-8" fill="none"/></g></svg>',
    map: '<svg viewBox="0 0 64 64"><g stroke="' + I + '" stroke-width="3" stroke-linejoin="round"><path d="M8 14l16-6 16 6 16-6v42l-16 6-16-6-16 6z" fill="#cfd8e3"/><path d="M24 8v42M40 14v42" fill="none"/></g><circle cx="46" cy="28" r="5" fill="#82dbb5" stroke="' + I + '" stroke-width="2.5"/></svg>',
    chip: '<svg viewBox="0 0 64 64"><g stroke="' + I + '" stroke-width="3"><path d="M24 10v6M32 10v6M40 10v6M24 48v6M32 48v6M40 48v6M10 24h6M10 32h6M10 40h6M48 24h6M48 32h6M48 40h6"/><rect x="16" y="16" width="32" height="32" rx="3" fill="#cfe0cf"/></g><rect x="25" y="25" width="14" height="14" fill="#22242b"/></svg>',
    person: '<svg viewBox="0 0 64 64"><g stroke="' + I + '" stroke-width="3"><circle cx="32" cy="20" r="10" fill="#eae5f1"/><path d="M12 56c2-14 12-20 20-20s18 6 20 20z" fill="#d8d0e6"/></g></svg>'
  };

  /* ---------- registry and mounting ---------- */
  function register(s) { SCENES[s.id] = s; return s; }
  const qs = new URLSearchParams(typeof location !== 'undefined' ? location.search : '');
  const reduce = typeof matchMedia !== 'undefined' && matchMedia('(prefers-reduced-motion: reduce)').matches;
  const live = [];

  function caption(k, sc) {
    const y = sc.h - (sc.capH || 58);
    const g = k.g();
    k.el('rect', { x: 0, y, width: sc.w, height: sc.capH || 58, fill: C.dark }, g);
    const prog = k.el('rect', { x: 0, y: y - 4, width: 0, height: 4, fill: C.mint }, g);
    const num = k.text(26, y + 37, '01 /', { font: 'mono', size: 19, fill: C.mint, parent: g });
    const txt = k.text(88, y + 38, '', { size: 24, weight: 500, fill: C.paper, parent: g });
    return t => {
      let bi = 0; sc.beats.forEach((b, i) => { if (t >= b.t) bi = i; });
      num.textContent = String(bi + 1).padStart(2, '0') + ' /';
      txt.textContent = sc.beats[bi].text;
      k.op(txt, bi === 0 ? 1 : seg(t, sc.beats[bi].t, sc.beats[bi].t + .35));
      k.set(prog, 'width', sc.w * t / sc.loop);
      return bi;
    };
  }

  function mount(host, id, opts = {}) {
    const sc = SCENES[id];
    if (!sc) throw new Error('no scene ' + id);
    const mode = opts.mode || 'web';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('viewBox', '0 0 ' + sc.w + ' ' + sc.h);
    svg.setAttribute('role', 'img');
    svg.setAttribute('aria-label', (sc.title || id) + '. ' + sc.beats.map((b, i) => (i + 1) + ': ' + b.text).join(' '));
    svg.setAttribute('class', 'bma-svg');
    svg.style.display = 'block'; svg.style.width = '100%'; svg.style.height = 'auto';
    host.appendChild(svg);
    const k = kit(svg, sc.w, sc.h);
    if (sc.bg !== false) k.el('rect', { width: sc.w, height: sc.h, fill: sc.bg ? (sc.bg.startsWith('#') ? sc.bg : 'url(#bma-gp-' + sc.bg + ')') : C.paper });
    const draw = sc.build(k);
    const cap = opts.caption === false ? null : caption(k, sc);
    const state = { t: 0, playing: !reduce, sc, render: null, visible: true };
    let beatButtons = [], list = null;
    state.render = t => {
      t = ((t % sc.loop) + sc.loop) % sc.loop;
      state.t = t;
      draw(t);
      const bi = cap ? cap(t) : sc.beats.reduce((a, b, i) => t >= b.t ? i : a, 0);
      beatButtons.forEach((b, i) => b.classList.toggle('on', i === bi));
      if (list) [...list.children].forEach((li, i) => li.classList.toggle('on', i === bi));
    };
    if (mode === 'web') {
      const bar = document.createElement('div'); bar.className = 'bma-bar';
      const pp = document.createElement('button'); pp.type = 'button'; pp.textContent = state.playing ? 'Pause' : 'Play';
      pp.onclick = () => { state.playing = !state.playing; pp.textContent = state.playing ? 'Pause' : 'Play'; state.t0 = performance.now() - state.t * 1000; };
      const rs = document.createElement('button'); rs.type = 'button'; rs.textContent = 'Restart';
      rs.onclick = () => { state.t0 = performance.now(); state.render(0); };
      bar.append(pp, rs);
      sc.beats.forEach((b, i) => {
        const bt = document.createElement('button'); bt.type = 'button'; bt.textContent = String(i + 1); bt.setAttribute('aria-label', 'Step ' + (i + 1) + ': ' + b.text);
        bt.onclick = () => { state.render(b.t + .01 + (sc.beats[i + 1] ? Math.min(1.2, (sc.beats[i + 1].t - b.t) * .5) : .8)); state.t0 = performance.now() - state.t * 1000; };
        bar.appendChild(bt); beatButtons.push(bt);
      });
      host.appendChild(bar);
      list = document.createElement('ol'); list.className = 'bma-beats';
      sc.beats.forEach(b => { const li = document.createElement('li'); li.textContent = b.text; list.appendChild(li); });
      host.appendChild(list);
      if ('IntersectionObserver' in root) new IntersectionObserver(es => es.forEach(e => { state.visible = e.isIntersecting; })).observe(svg);
    }
    if (qs.has('t')) { state.playing = false; state.render(parseFloat(qs.get('t'))); }
    else if (qs.has('still') || reduce) { state.playing = false; state.render(sc.still == null ? sc.loop * .7 : sc.still); }
    else state.render(0);
    state.t0 = performance.now();
    live.push(state);
    return state;
  }
  function tick(now) {
    live.forEach(s => { if (s.playing && s.visible) s.render((now - s.t0) / 1000); else if (s.playing) s.t0 = now - s.t * 1000; });
    requestAnimationFrame(tick);
  }
  if (typeof requestAnimationFrame !== 'undefined') requestAnimationFrame(tick);
  // capture hooks: drive every mounted scene from outside
  root.__render = t => live.forEach(s => { s.playing = false; s.render(t); });
  Object.defineProperty(root, '__LOOP', { get: () => live.length ? Math.max(...live.map(s => s.sc.loop)) : 0, configurable: true });

  root.BMA = { register, mount, SCENES, C, FONT, kit, seg, win, lerp, clamp, GLYPH };
})(typeof window !== 'undefined' ? window : this);
