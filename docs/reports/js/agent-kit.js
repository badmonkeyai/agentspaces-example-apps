/* =====================================================================
   agent-kit.html page script. Mounts every <figure class="scene" data-scene="ID"> on the page with
   BMA.mount(el, ID, {mode:'slide'}) the first time it scrolls near the view, then pauses it while it is
   off screen. Figure options (all optional):
     data-caption="off"   no caption strip; the viewBox is cropped to drop it (hero use)
     data-alt="..."       extra text alternative, shown first in the "Text version" list
   Under each figure it adds a small bar: Pause / Play and a "Text version" disclosure listing the beats.
   An unknown scene id logs a console warning and leaves the figure with its text alternative only.
   Cards: any element with data-cards='[...]' (JSON array of bm-cards card objects) gets BMCARDS.html cards.
   ===================================================================== */
(function () {
  'use strict';
  if (!window.BMA) { console.warn('agent-kit: bm-anim.js not loaded'); return; }
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;

  function bar(fig, sc, st) {
    const b = document.createElement('div'); b.className = 'agk-ctl';
    if (st) {
      const pp = document.createElement('button'); pp.type = 'button'; pp.textContent = st.playing ? 'Pause' : 'Play';
      pp.setAttribute('aria-label', (st.playing ? 'Pause' : 'Play') + ' animation: ' + (sc.title || sc.id));
      pp.onclick = () => {
        st.playing = !st.playing; st.t0 = performance.now() - st.t * 1000;
        pp.textContent = st.playing ? 'Pause' : 'Play';
        pp.setAttribute('aria-label', (st.playing ? 'Pause' : 'Play') + ' animation: ' + (sc.title || sc.id));
      };
      b.appendChild(pp);
    }
    const d = document.createElement('details'); const s = document.createElement('summary'); s.textContent = 'Text version'; d.appendChild(s);
    const ol = document.createElement('ol');
    if (fig.dataset.alt) { const li = document.createElement('li'); li.textContent = fig.dataset.alt; ol.appendChild(li); }
    if (sc) sc.beats.forEach(x => { const li = document.createElement('li'); li.textContent = x.text; ol.appendChild(li); });
    d.appendChild(ol); b.appendChild(d);
    fig.appendChild(b);
  }

  function mount(fig) {
    if (fig.dataset.mounted) return; fig.dataset.mounted = '1';
    const id = fig.dataset.scene, sc = BMA.SCENES[id];
    if (!sc) { console.warn('agent-kit: no scene registered for "' + id + '"'); fig.classList.add('agk-missing'); bar(fig, null, null); return; }
    const capOff = fig.dataset.caption === 'off';
    let st;
    try { st = BMA.mount(fig, id, { mode: 'slide', caption: capOff ? false : undefined }); }
    catch (e) { console.warn('agent-kit: scene "' + id + '" failed to mount: ' + e.message); fig.classList.add('agk-missing'); bar(fig, sc, null); return; }
    if (capOff) fig.querySelector('svg').setAttribute('viewBox', '0 0 ' + sc.w + ' ' + (sc.h - (sc.capH || 58) - 4));
    if (fig.dataset.static != null) {           // a static diagram: one frame, no controls
      st.playing = false; st.render(parseFloat(fig.dataset.static) || (sc.still != null ? sc.still : sc.loop * .7));
      fig.classList.add('agk-static'); return;
    }
    if ('IntersectionObserver' in window) new IntersectionObserver(es => es.forEach(e => { st.visible = e.isIntersecting; })).observe(fig);
    bar(fig, sc, reduce ? null : st);
  }

  const figs = [...document.querySelectorAll('figure.scene[data-scene]')];
  if ('IntersectionObserver' in window) {
    const io = new IntersectionObserver(es => es.forEach(e => { if (e.isIntersecting) { io.unobserve(e.target); mount(e.target); } }), { rootMargin: '300px 0px' });
    figs.forEach(f => io.observe(f));
  } else figs.forEach(mount);

  if (window.BMCARDS) document.querySelectorAll('[data-cards]').forEach(el => {
    try { el.innerHTML = JSON.parse(el.dataset.cards).map(c => BMCARDS.html(c, { nodesc: true })).join(''); }
    catch (e) { console.warn('agent-kit: bad data-cards JSON: ' + e.message); }
  });
})();
