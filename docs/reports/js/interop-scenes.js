/* =====================================================================
   Scenes for the interop-desk post. Needs bm-anim.js. Mounted by agent-kit.js.
     interop-peers  the interop desk's agents as peers around the shared spaces: one support case
                    goes from cubicle to cubicle through the space, never by a direct call.
   Adapted from the new company site's "Agents as peers" scene (web/site-drafts/agent-scenes2.js,
   ak2-peers): the same ring, spaces, badges and travelling tokens, with this example's peers.
   Facts: agentspaces-example-apps/interop-desk (README.md, InteropDeskTest).
   ===================================================================== */
(function () {
  'use strict';
  if (!window.BMA) return;
  const { register } = BMA;
  const INK = '#292832', MUTED = '#64616c', MINT = '#82dbb5', MINT2 = '#adf2dc', PURPLE = '#80738f',
    CARD = '#fcfbf7', NIGHT = '#282833', LAV = '#d8d0e6';
  const FW = { spring: '#d7eac1', embabel: '#f7d9c4', lc4j: '#f2e9b8', micronaut: '#d6e6f2', jvmlang: '#cfeee4', plain: '#eae5f1', idle: '#ffffff' };

  /* ---------------------------------------------------------------- helpers (as in agent-scenes2.js) */
  const R = (k, x, y, w, h, o = {}, p) => k.el('rect', { x, y, width: w, height: h, rx: o.rx, fill: o.fill || CARD, stroke: o.stroke === undefined ? INK : o.stroke,
    'stroke-width': o.sw || 1.8, 'stroke-dasharray': o.dash, opacity: o.opacity }, p);
  const L = (k, d, o = {}, p) => k.el('path', { d, fill: 'none', stroke: o.stroke || INK, 'stroke-width': o.sw || 2, 'stroke-dasharray': o.dash, 'stroke-linecap': 'round',
    'stroke-linejoin': 'round', opacity: o.opacity }, p);
  const glowR = (k, x, y, w, h, p, rx) => k.el('rect', { x: x - 6, y: y - 6, width: w + 12, height: h + 12, rx: rx == null ? 3 : rx + 6, fill: 'none', stroke: MINT, 'stroke-width': 7, opacity: 0 }, p);
  function sbox(k, x, y, w, h, o = {}) {
    const g = k.g({}, o.parent);
    const glow = glowR(k, x, y, w, h, g, o.rx);
    if (!o.dash) R(k, x + 4, y + 5, w, h, { fill: INK, stroke: 'none', rx: o.rx }, g);
    const face = R(k, x, y, w, h, { fill: o.fill || CARD, sw: 2, rx: o.rx, dash: o.dash }, g);
    return { g, glow, face };
  }
  function door(k, x, y, w, h, title, subs) {
    const g = k.g({});
    const glow = glowR(k, x, y, w, h, g);
    R(k, x + 5, y + 6, w, h, { fill: MINT, stroke: 'none' }, g);
    R(k, x, y, w, h, { fill: NIGHT, sw: 2 }, g);
    k.text(x + 14, y + 30, title, { font: 'display', size: 20, weight: 700, fill: MINT2, parent: g });
    subs.forEach((s, i) => k.text(x + 14, y + 52 + i * 17, s, { font: 'mono', size: 12, fill: '#d6d1e0', parent: g }));
    return { g, glow };
  }
  function tok(k, label, o = {}) {
    const g = k.g({ opacity: 0 });
    const size = o.size || 14, h = o.h || 28, width = s => o.w || s.length * size * .62 + 22;
    const w = width(label);
    const shadow = R(k, -w / 2 + 3, -h / 2 + 4, w, h, { fill: INK, stroke: 'none', rx: h / 2 }, g);
    const face = R(k, -w / 2, -h / 2, w, h, { fill: o.fill || MINT, sw: 1.8, rx: h / 2 }, g);
    const tx = k.text(0, size * .36, label, { anchor: 'middle', font: 'mono', size, fill: INK, parent: g });
    // a new label resizes the pill to fit it
    const label_ = s => {
      if (tx.textContent === s) return;
      tx.textContent = s;
      const nw = width(s);
      k.set(face, 'width', nw); k.set(face, 'x', -nw / 2); k.set(shadow, 'width', nw); k.set(shadow, 'x', -nw / 2 + 3);
    };
    return { g, face, tx, label: label_, at(p, on) { k.move(g, p[0], p[1]); k.op(g, on == null ? 1 : on); }, hide() { k.op(g, 0); } };
  }
  function qpt(a, b, f, bend) {
    const mx = (a[0] + b[0]) / 2, my = (a[1] + b[1]) / 2, dx = b[0] - a[0], dy = b[1] - a[1], len = Math.hypot(dx, dy) || 1;
    const cx = mx - dy / len * (bend || 0), cy = my + dx / len * (bend || 0), u = 1 - f;
    return [u * u * a[0] + 2 * u * f * cx + f * f * b[0], u * u * a[1] + 2 * u * f * cy + f * f * b[1]];
  }
  // one token over legs [[t0, t1, from, to, bend, label?], ...]; hidden outside them
  function legs(k, T, t, list) {
    for (const [a, b, A, B, bend, label] of list) if (t >= a && t <= b) {
      if (label) T.label(label);
      T.at(qpt(A, B, k.seg(t, a, b), bend)); return true;
    }
    T.hide(); return false;
  }
  const rise = (k, g, f, dy) => { k.op(g, f); k.move(g, 0, (dy == null ? 12 : dy) * (1 - f)); };

  /* ================================================================ the interop desk as peers */
  register({
    id: 'interop-peers', kicker: 'INTEROP DESK  /  AGENTS AS PEERS', title: 'Every agent is a peer around the shared spaces',
    lede: 'Six frameworks in two JVMs, a customer, and four languages that could join, all around one replicated space.',
    w: 1600, h: 860, loop: 24, still: 22.4, bg: 'cream',
    beats: [
      { t: 0, text: 'Twelve peers, one group: the interop desk in two JVMs, a customer, and four languages that could join.' },
      { t: 2.8, text: 'The customer writes an Ask into the space; the Spring AI Agent desk takes it.' },
      { t: 5.0, text: 'The desk writes Classify. Embabel takes it, asks the model, and puts the Topic back.' },
      { t: 9.0, text: 'The desk answers through Spring AI: turns 1 and 2 land in the conversation.' },
      { t: 10.8, text: 'Consult goes to LangChain4j, which reads the 2 turns, asks the model and adds turns 3 and 4.' },
      { t: 15.6, text: 'Draft crosses to the Clojure guardrail in JVM 2, which reads all 4 turns and returns a Verdict.' },
      { t: 19.1, text: 'The desk writes the Answer; the customer takes it.' },
      { t: 20.8, text: 'Groovy counts the words, Micronaut serves the history. Nobody called anybody: they met in the space.' }
    ],
    build(k) {
      const CX = 800, CY = 400, PW = 228, PH = 80;
      // [framework, role, tag, colour, idle]
      const P = [
        ['The customer', 'a plain Java peer', 'no framework', FW.plain],
        ['Spring AI Agent', 'the desk', 'JVM 1', FW.spring],
        ['Spring AI', 'publishes the model card', 'JVM 1', FW.spring],
        ['Embabel', 'the classifier', 'JVM 1', FW.embabel],
        ['LangChain4j', 'the specialist', 'JVM 1', FW.lc4j],
        ['Python', 'a cubicle free', 'could join', FW.idle, true],
        ['Ruby', 'a cubicle free', 'could join', FW.idle, true],
        ['TypeScript', 'a cubicle free', 'could join', FW.idle, true],
        ['Micronaut', 'the history', 'JVM 2', FW.micronaut],
        ['Clojure', 'the guardrail', 'JVM 2', FW.jvmlang],
        ['Groovy', 'the topic cloud', 'JVM 2', FW.jvmlang],
        ['Rust', 'a cubicle free', 'could join', FW.idle, true]
      ];
      const pos = P.map((_, i) => { const a = (-90 + 30 * i) * Math.PI / 180; return [CX + 610 * Math.cos(a), CY + 318 * Math.sin(a)]; });
      const spokes = pos.map((p, i) => L(k, `M${p[0]} ${p[1]}L${CX} ${CY}`, { stroke: '#b9acd0', sw: 2, dash: P[i][4] ? '2 9' : '6 7', opacity: 0 }));
      // corner badges
      const D = {
        jvm2: door(k, 24, 22, 248, 76, 'JVM 2 · Micronaut', ['with Groovy and Clojure']),
        jvm1: door(k, 1328, 22, 248, 76, 'JVM 1 · Spring Boot', ['Spring AI · Embabel · LC4j']),
        log: door(k, 24, 702, 248, 76, 'One conversation', ['session case-A-100 · 4 turns']),
        join: door(k, 1328, 702, 248, 76, 'Anyone can join', ['same wire, same spaces'])
      };
      // the space
      const sp = k.g({ opacity: 0 });
      R(k, 591, 291, 430, 230, { fill: INK, stroke: 'none', rx: 22 }, sp);
      const spGlow = glowR(k, 585, 285, 430, 230, sp, 22);
      R(k, 585, 285, 430, 230, { fill: 'url(#bma-gp-lav)', sw: 2.5, rx: 22 }, sp);
      k.text(800, 326, 'Shared spaces', { anchor: 'middle', font: 'display', size: 27, weight: 700, parent: sp });
      k.text(800, 351, 'a replica on every peer · leased · signed', { anchor: 'middle', font: 'mono', size: 13, fill: MUTED, parent: sp });
      const SLOT = [[650, 418], [750, 418], [850, 418], [950, 418]];
      ['desk', 'calls', 'model', 'log'].forEach((n, i) => {
        R(k, SLOT[i][0] - 45, SLOT[i][1] - 17, 90, 34, { fill: 'none', stroke: '#b9acd0', sw: 1.5, dash: '5 5', rx: 17 }, sp);
        k.text(SLOT[i][0], SLOT[i][1] + 36, n, { anchor: 'middle', font: 'mono', size: 12, fill: PURPLE, parent: sp });
      });
      k.text(800, 492, 'write · read · take · notify', { anchor: 'middle', font: 'mono', size: 13, fill: PURPLE, parent: sp });
      // what each slot holds, over time: [from, to, label, fill]
      const HOLD = [
        [[3.6, 4.3, 'Ask', FW.plain], [19.7, 20.0, 'Answer', FW.spring]],
        [[5.6, 5.9, 'Classify', FW.spring], [8.1, 8.4, 'Topic', FW.embabel], [11.4, 11.7, 'Consult', FW.spring], [14.8, 15.0, 'Advice', FW.lc4j],
          [16.2, 16.4, 'Draft', FW.spring], [18.3, 18.5, 'Verdict', FW.jvmlang]],
        [[6.9, 7.1, 'request', LAV], [9.4, 9.6, 'request', LAV], [13.1, 13.3, 'request', LAV]],
        [[10.6, 14.2, '2 turns', LAV], [14.2, 24, '4 turns', LAV]]
      ];
      const held = SLOT.map(s => { const T = tok(k, '4 turns', { w: 86, h: 32, size: 13 }); T.at(s, 0); return T; });
      // peers
      const peers = P.map((p, i) => {
        const x = pos[i][0] - PW / 2, y = pos[i][1] - PH / 2;
        const b = sbox(k, x, y, PW, PH, { fill: p[4] ? '#ffffff' : CARD, dash: p[4] ? '6 5' : null });
        k.text(x + 12, y + 25, p[0], { size: 15, weight: 700, fill: p[4] ? MUTED : INK, parent: b.g });
        k.text(x + 12, y + 45, p[1], { font: 'mono', size: 12, fill: MUTED, parent: b.g });
        const tw = p[2].length * 7 + 16;
        R(k, x + 12, y + 54, tw, 18, { fill: p[3], sw: 1.3, dash: p[4] ? '3 3' : null }, b.g);
        k.text(x + 12 + tw / 2, y + 67, p[2], { anchor: 'middle', font: 'mono', size: 10.5, parent: b.g });
        return b;
      });
      // travellers
      const T = n => tok(k, n);
      const tCust = T('Ask'), tDesk = T('take'), tEmb = T('take'), tLc = T('take'), tClj = T('take'), tModel = T('chat'),
        tRead = T('read'), tGroovy = T('count words'), tMn = T('history');
      const pc = i => pos[i];
      return t => {
        k.op(sp, k.seg(t, 0, .8));
        spokes.forEach((s, i) => k.op(s, (P[i][4] ? .45 : .8) * k.seg(t, .4 + i * .12, 1 + i * .12)));
        peers.forEach((b, i) => rise(k, b.g, (P[i][4] ? .6 : 1) * k.seg(t, .2 + i * .15, .7 + i * .15), 10));
        Object.values(D).forEach((d, i) => k.op(d.g, k.seg(t, 1.6 + i * .2, 2.2 + i * .2)));
        // the customer
        legs(k, tCust, t, [[2.8, 3.6, pc(0), SLOT[0], 30, 'Ask'], [19.9, 20.6, SLOT[0], pc(0), -30, 'take Answer']]);
        // the desk: takes the Ask, writes and takes every call, answers
        legs(k, tDesk, t, [[4.3, 5.0, SLOT[0], pc(1), 30, 'take Ask'], [5.0, 5.6, pc(1), SLOT[1], -30, 'Classify'],
          [8.4, 9.0, SLOT[1], pc(1), 30, 'take Topic'], [10.0, 10.6, pc(1), SLOT[3], -30, 'turns 1–2'],
          [10.8, 11.4, pc(1), SLOT[1], -30, 'Consult'], [15.0, 15.5, SLOT[1], pc(1), 30, 'take Advice'],
          [15.6, 16.2, pc(1), SLOT[1], -30, 'Draft'], [18.5, 19.0, SLOT[1], pc(1), 30, 'take Verdict'],
          [19.1, 19.7, pc(1), SLOT[0], -30, 'Answer']]);
        // Embabel, LangChain4j and the Clojure guardrail take their calls and put the results back
        legs(k, tEmb, t, [[5.9, 6.5, SLOT[1], pc(3), -30, 'take'], [7.5, 8.1, pc(3), SLOT[1], 30, 'Topic']]);
        legs(k, tLc, t, [[11.7, 12.2, SLOT[1], pc(4), -30, 'take'], [13.6, 14.2, pc(4), SLOT[3], 30, 'turns 3–4'],
          [14.2, 14.8, pc(4), SLOT[1], -30, 'Advice']]);
        legs(k, tClj, t, [[16.4, 17.0, SLOT[1], pc(9), 30, 'take'], [17.7, 18.3, pc(9), SLOT[1], -30, 'Verdict']]);
        // reads of the conversation
        legs(k, tRead, t, [[12.2, 12.8, SLOT[3], pc(4), 30, 'read 2 turns'], [17.0, 17.6, SLOT[3], pc(9), -30, 'read 4 turns']]);
        // model requests go through the space to the Spring AI model server and back
        legs(k, tModel, t, [[6.5, 6.9, pc(3), SLOT[2], 30, 'chat'], [7.1, 7.5, SLOT[2], pc(3), 30, 'answer'],
          [9.0, 9.4, pc(1), SLOT[2], 30, 'chat'], [9.6, 10.0, SLOT[2], pc(1), -30, 'answer'],
          [12.8, 13.1, pc(4), SLOT[2], 30, 'chat'], [13.3, 13.6, SLOT[2], pc(4), 30, 'answer']]);
        // the readers at the end
        legs(k, tGroovy, t, [[20.8, 21.6, SLOT[3], pc(10), 30, 'count words']]);
        legs(k, tMn, t, [[21.1, 21.9, SLOT[3], pc(8), -30, 'history']]);
        // what the slots hold now
        HOLD.forEach((list, s) => {
          const h = list.find(([a, b]) => t >= a && t < b);
          if (h) { held[s].label(h[2]); k.set(held[s].face, 'fill', h[3]); held[s].at(SLOT[s], 1); }
          else held[s].hide();
        });
        // the model server lights up while it answers; the peers light up while they work
        const hot = [[0, 2.7, 3.7], [0, 19.8, 20.8], [1, 4.2, 5.7], [1, 8.3, 11.5], [1, 14.9, 16.3], [1, 18.4, 19.8],
          [2, 6.8, 7.2], [2, 9.3, 9.7], [2, 13.0, 13.4], [3, 5.8, 8.2], [4, 11.6, 14.9], [9, 16.3, 18.4], [10, 20.7, 22], [8, 21, 22.2]];
        peers.forEach((b, i) => k.op(b.glow, Math.max(0, ...hot.filter(h => h[0] === i).map(h => k.win(t, h[1], h[2])))));
        k.op(spGlow, Math.max(k.win(t, 3.5, 4.4), k.win(t, 10.5, 11), k.win(t, 14.1, 14.6), k.win(t, 19.6, 20.1)));
        k.op(D.log.glow, Math.max(k.win(t, 10.4, 11), k.win(t, 14, 14.6), k.win(t, 20.8, 22)));
        k.op(D.jvm2.glow, Math.max(k.win(t, 16.3, 18.4), k.win(t, 20.8, 22)));
        k.op(D.jvm1.glow, k.win(t, 4.2, 15.6) * .5);
        k.op(D.join.glow, k.win(t, .8, 2.6));
      };
    }
  });
})();
