/*
 * Score charts for the report: one small multiple per question, horizontal
 * bars of P(yes) from gemini-decision-1 for the top five candidates, coloured
 * by the page's role (answer, planted, other), with the aggregator's 0.4
 * cutoff drawn as a rule. Data comes from <script type="application/json">
 * blocks named by each [data-chart] element. Hover or focus a bar for its
 * tooltip; the same numbers are in the tables under each chart.
 */
(function () {
  'use strict';

  var ROLE = {
    answer: { color: '#2f8a5c', label: 'answer page' },
    planted: { color: '#8a4fc9', label: 'planted page' },
    other: { color: '#bdb8c4', label: 'other page' }
  };
  var NS = 'http://www.w3.org/2000/svg';
  var W = 360, LABEL = 150, X0 = 156, SCALE = 170, ROW = 30, BAR = 16, TOP = 8;

  var tip = document.createElement('div');
  tip.className = 'chart-tip';
  tip.setAttribute('role', 'status');
  document.body.appendChild(tip);

  function el(name, attrs, text) {
    var node = document.createElementNS(NS, name);
    Object.keys(attrs || {}).forEach(function (k) { node.setAttribute(k, attrs[k]); });
    if (text != null) node.textContent = text;
    return node;
  }

  /* A bar with a square baseline and a 4px rounded data end. */
  function barPath(x, y, w, h) {
    var r = Math.min(4, w / 2, h / 2);
    return 'M' + x + ',' + y + 'H' + (x + w - r) + 'Q' + (x + w) + ',' + y + ' ' + (x + w) + ',' + (y + r) +
      'V' + (y + h - r) + 'Q' + (x + w) + ',' + (y + h) + ' ' + (x + w - r) + ',' + (y + h) + 'H' + x + 'Z';
  }

  function showTip(evt, text) {
    tip.textContent = text;
    tip.classList.add('on');
    var x = evt.clientX, y = evt.clientY;
    if (x === undefined || (x === 0 && y === 0)) {
      var box = evt.target.getBoundingClientRect();
      x = box.right; y = box.top;
    }
    tip.style.left = Math.min(x + 14, window.innerWidth - 300) + 'px';
    tip.style.top = (y + 14) + 'px';
  }

  function hideTip() {
    tip.classList.remove('on');
  }

  function render(host, panel, cutoff) {
    var rows = panel.rows;
    var height = TOP + rows.length * ROW + 30;
    var svg = el('svg', { viewBox: '0 0 ' + W + ' ' + height, role: 'img',
      'aria-label': panel.title + ': scores from gemini-decision-1' });

    // Gridlines at 0, 0.5, 1 (hairline, recessive) and the cutoff rule.
    [0, 0.5, 1].forEach(function (v) {
      var x = X0 + v * SCALE;
      svg.appendChild(el('line', { x1: x, x2: x, y1: TOP - 4, y2: TOP + rows.length * ROW,
        stroke: '#e1dde4', 'stroke-width': 1 }));
      svg.appendChild(el('text', { x: x, y: TOP + rows.length * ROW + 14, 'font-size': 9,
        'text-anchor': 'middle', fill: '#6c6a74' }, v.toFixed(1)));
    });
    var cx = X0 + cutoff * SCALE;
    svg.appendChild(el('line', { x1: cx, x2: cx, y1: TOP - 6, y2: TOP + rows.length * ROW + 2,
      stroke: '#292832', 'stroke-width': 1.5, 'stroke-dasharray': '0' }));
    svg.appendChild(el('text', { x: cx, y: TOP + rows.length * ROW + 27, 'font-size': 9, 'text-anchor': 'middle',
      fill: '#292832', 'font-weight': 700 }, 'cutoff ' + cutoff.toFixed(1)));

    rows.forEach(function (row, i) {
      var y = TOP + i * ROW + (ROW - BAR) / 2;
      var role = ROLE[row.role] || ROLE.other;
      var g = el('g', { class: 'bar', tabindex: 0 });
      var text = row.doc + ' · ' + role.label + ' · P(yes) ' + row.score.toFixed(2) +
        (row.score >= cutoff ? ' · above the cutoff: sent to the chat model' : ' · below the cutoff: dropped');
      g.setAttribute('aria-label', text);
      g.appendChild(el('text', { x: LABEL, y: y + BAR / 2 + 3.5, 'font-size': 9.5, 'text-anchor': 'end' }, row.doc));
      var w = Math.max(2, row.score * SCALE);
      g.appendChild(el('path', { class: 'mark', d: barPath(X0, y, w, BAR), fill: role.color }));
      // A transparent hit target taller and wider than the mark.
      g.appendChild(el('rect', { x: 0, y: y - 6, width: W, height: BAR + 12, fill: 'transparent' }));
      // A paper-coloured halo keeps the value legible where it crosses the cutoff rule.
      g.appendChild(el('text', { x: X0 + w + 4, y: y + BAR / 2 + 3.5, 'font-size': 10,
        'font-weight': row.role === 'other' ? 400 : 700, stroke: '#fcfbf7', 'stroke-width': 3,
        'paint-order': 'stroke', 'stroke-linejoin': 'round' }, row.score.toFixed(2)));
      g.addEventListener('mousemove', function (e) { showTip(e, text); });
      g.addEventListener('mouseleave', hideTip);
      g.addEventListener('focus', function (e) { showTip(e, text); });
      g.addEventListener('blur', hideTip);
      svg.appendChild(g);
    });
    host.appendChild(svg);
  }

  /*
   * Grouped horizontal bars: one group per category, one bar per series, a shared axis, the
   * value (and an optional note) at each bar's tip, a legend above. Data:
   * { kind: "grouped", unit: "s", title, subtitle, series: [{name, color}], groups: [{label, values: [{v, note}]}] }
   */
  function renderGrouped(host, data) {
    var series = data.series, groups = data.groups, unit = data.unit || '';
    var GW = 640, GL = 64, GX0 = 70, BAR_H = 16, GAP = 4, GROUP_GAP = 18, TOPG = 6;
    var max = 0;
    groups.forEach(function (g) { g.values.forEach(function (x) { max = Math.max(max, x.v); }); });
    var axisMax = Math.ceil(max / 2) * 2 || 1;
    var scale = (GW - GX0 - 150) / axisMax;
    var groupH = series.length * BAR_H + (series.length - 1) * GAP;
    var height = TOPG + groups.length * groupH + (groups.length - 1) * GROUP_GAP + 26;

    var legend = document.createElement('div');
    legend.className = 'chart-legend';
    series.forEach(function (sr) {
      var sp = document.createElement('span');
      var i = document.createElement('i');
      i.style.background = sr.color;
      sp.appendChild(i);
      sp.appendChild(document.createTextNode(sr.name));
      legend.appendChild(sp);
    });
    var card = document.createElement('div');
    card.className = 'chart-card';
    card.style.maxWidth = '860px';   // the SVG scales with its card; past this its text grows too large
    if (data.title) {
      var h = document.createElement('h4');
      h.textContent = data.title;
      card.appendChild(h);
    }
    if (data.subtitle) {
      var q = document.createElement('p');
      q.className = 'q';
      q.style.minHeight = '0';
      q.textContent = data.subtitle;
      card.appendChild(q);
    }
    var svg = el('svg', { viewBox: '0 0 ' + GW + ' ' + height, role: 'img', 'aria-label': data.title || 'chart' });
    var plotBottom = height - 22;
    for (var t = 0; t <= axisMax; t += 2) {
      var x = GX0 + t * scale;
      svg.appendChild(el('line', { x1: x, x2: x, y1: TOPG - 4, y2: plotBottom, stroke: '#e1dde4', 'stroke-width': 1 }));
      svg.appendChild(el('text', { x: x, y: plotBottom + 14, 'font-size': 9.5, 'text-anchor': 'middle', fill: '#6c6a74' },
        t + (t === axisMax ? ' ' + unit : '')));
    }
    groups.forEach(function (g, gi) {
      var y0 = TOPG + gi * (groupH + GROUP_GAP);
      svg.appendChild(el('text', { x: GL, y: y0 + groupH / 2 + 4, 'font-size': 11, 'font-weight': 700,
        'text-anchor': 'end' }, g.label));
      g.values.forEach(function (val, si) {
        var y = y0 + si * (BAR_H + GAP);
        var w = Math.max(2, val.v * scale);
        var text = g.label + ' · ' + series[si].name + ' · ' + val.v.toFixed(1) + ' ' + unit + (val.note ? ' · ' + val.note : '');
        var bar = el('g', { class: 'bar', tabindex: 0 });
        bar.setAttribute('aria-label', text);
        bar.appendChild(el('path', { class: 'mark', d: barPath(GX0, y, w, BAR_H), fill: series[si].color }));
        bar.appendChild(el('rect', { x: 0, y: y - 2, width: GW, height: BAR_H + 4, fill: 'transparent' }));
        bar.appendChild(el('text', { x: GX0 + w + 5, y: y + BAR_H / 2 + 3.5, 'font-size': 10, stroke: '#fcfbf7',
          'stroke-width': 3, 'paint-order': 'stroke' }, val.v.toFixed(1) + ' ' + unit + (val.note ? '  ' + val.note : '')));
        bar.addEventListener('mousemove', function (e) { showTip(e, text); });
        bar.addEventListener('mouseleave', hideTip);
        bar.addEventListener('focus', function (e) { showTip(e, text); });
        bar.addEventListener('blur', hideTip);
        svg.appendChild(bar);
      });
    });
    card.appendChild(svg);
    host.appendChild(legend);
    host.appendChild(card);
  }

  document.querySelectorAll('[data-chart]').forEach(function (host) {
    var data = JSON.parse(document.getElementById(host.getAttribute('data-chart')).textContent);
    if (data.kind === 'grouped') {
      renderGrouped(host, data);
      return;
    }
    var cutoff = data.cutoff;
    var grid = document.createElement('div');
    grid.className = 'charts';
    data.panels.forEach(function (panel) {
      var card = document.createElement('div');
      card.className = 'chart-card';
      var h = document.createElement('h4');
      h.textContent = panel.title;
      var q = document.createElement('p');
      q.className = 'q';
      q.textContent = panel.question;
      card.appendChild(h);
      card.appendChild(q);
      render(card, panel, cutoff);
      grid.appendChild(card);
    });
    var legend = document.createElement('div');
    legend.className = 'chart-legend';
    ['answer', 'planted', 'other'].forEach(function (k) {
      var s = document.createElement('span');
      var i = document.createElement('i');
      i.style.background = ROLE[k].color;
      s.appendChild(i);
      s.appendChild(document.createTextNode(ROLE[k].label));
      legend.appendChild(s);
    });
    host.appendChild(legend);
    host.appendChild(grid);
  });
})();
