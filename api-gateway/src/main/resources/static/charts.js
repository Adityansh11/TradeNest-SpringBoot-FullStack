/* Tiny dependency-free SVG charts (no CDN, works under a strict CSP). */
const Charts = (() => {
  const W = 640, H = 220, PL = 56, PR = 12, PT = 12, PB = 24;

  function scale(min, max, a, b) { const span = (max - min) || 1; return (v) => a + (v - min) / span * (b - a); }
  function niceTicks(min, max, n = 4) { const out = []; for (let i = 0; i <= n; i++) out.push(min + (max - min) * i / n); return out; }
  const compact = (v) => Math.abs(v) >= 1e7 ? (v / 1e7).toFixed(2) + 'Cr' : Math.abs(v) >= 1e5 ? (v / 1e5).toFixed(2) + 'L' : Math.abs(v) >= 1000 ? (v / 1000).toFixed(1) + 'k' : v.toFixed(v < 100 ? 2 : 0);

  function sparkline(values, up) {
    if (!values || values.length < 2) return '<span class="muted-label">--</span>';
    const min = Math.min(...values), max = Math.max(...values), w = 84, h = 26;
    const sx = scale(0, values.length - 1, 1, w - 1), sy = scale(min, max, h - 2, 2);
    const pts = values.map((v, i) => sx(i).toFixed(1) + ',' + sy(v).toFixed(1)).join(' ');
    return '<svg class="spark ' + (up ? 'up' : 'down') + '" viewBox="0 0 ' + w + ' ' + h + '" width="' + w + '" height="' + h + '"><polyline points="' + pts + '" fill="none" stroke-width="1.6"/></svg>';
  }

  /** points: [{x:number, y:number}], opts: {color, fmtX, fmtY, baseline} */
  function line(points, opts = {}) {
    if (!points || points.length < 2) return '<div class="empty">Not enough data yet. Check back in a minute.</div>';
    const ys = points.map(p => p.y);
    let min = Math.min(...ys), max = Math.max(...ys);
    if (opts.baseline != null) { min = Math.min(min, opts.baseline); max = Math.max(max, opts.baseline); }
    const pad = (max - min) * 0.1 || Math.abs(max) * 0.01 || 1; min -= pad; max += pad;
    const x0 = points[0].x, x1 = points[points.length - 1].x;
    const sx = scale(x0, x1, PL, W - PR), sy = scale(min, max, H - PB, PT);
    const path = points.map((p, i) => (i ? 'L' : 'M') + sx(p.x).toFixed(1) + ' ' + sy(p.y).toFixed(1)).join(' ');
    const area = path + ' L' + sx(x1).toFixed(1) + ' ' + (H - PB) + ' L' + sx(x0).toFixed(1) + ' ' + (H - PB) + ' Z';
    const color = opts.color || '#2563eb';
    const fmtY = opts.fmtY || compact, fmtX = opts.fmtX || ((x) => x);
    let grid = '';
    niceTicks(min, max).forEach(t => { grid += '<line class="grid" x1="' + PL + '" x2="' + (W - PR) + '" y1="' + sy(t).toFixed(1) + '" y2="' + sy(t).toFixed(1) + '"/><text class="axis" x="' + (PL - 6) + '" y="' + (sy(t) + 3).toFixed(1) + '" text-anchor="end">' + fmtY(t) + '</text>'; });
    const base = opts.baseline != null ? '<line class="baseline" x1="' + PL + '" x2="' + (W - PR) + '" y1="' + sy(opts.baseline).toFixed(1) + '" y2="' + sy(opts.baseline).toFixed(1) + '"/>' : '';
    return '<svg class="chart" viewBox="0 0 ' + W + ' ' + H + '" preserveAspectRatio="none">' + grid + base +
      '<path d="' + area + '" fill="' + color + '" opacity="0.08"/><path d="' + path + '" fill="none" stroke="' + color + '" stroke-width="2"/>' +
      '<text class="axis" x="' + PL + '" y="' + (H - 6) + '">' + fmtX(x0) + '</text><text class="axis" x="' + (W - PR) + '" y="' + (H - 6) + '" text-anchor="end">' + fmtX(x1) + '</text></svg>';
  }

  /** fan: [[p5,p25,p50,p75,p95], ...] per day. opts: {start, min, max} */
  function fan(fanRows, opts = {}) {
    if (!fanRows || fanRows.length < 2) return '';
    let min = opts.min != null ? opts.min : Math.min(...fanRows.map(r => r[0]));
    let max = opts.max != null ? opts.max : Math.max(...fanRows.map(r => r[4]));
    const pad = (max - min) * 0.08 || 1; min -= pad; max += pad;
    const n = fanRows.length - 1;
    const sx = scale(0, n, PL, W - PR), sy = scale(min, max, H - PB, PT);
    const band = (lo, hi) => {
      let top = '', bot = '';
      fanRows.forEach((r, i) => { top += (i ? 'L' : 'M') + sx(i).toFixed(1) + ' ' + sy(r[hi]).toFixed(1); });
      for (let i = n; i >= 0; i--) bot += 'L' + sx(i).toFixed(1) + ' ' + sy(fanRows[i][lo]).toFixed(1);
      return top + bot + 'Z';
    };
    const med = fanRows.map((r, i) => (i ? 'L' : 'M') + sx(i).toFixed(1) + ' ' + sy(r[2]).toFixed(1)).join(' ');
    let grid = '';
    niceTicks(min, max).forEach(t => { grid += '<line class="grid" x1="' + PL + '" x2="' + (W - PR) + '" y1="' + sy(t).toFixed(1) + '" y2="' + sy(t).toFixed(1) + '"/><text class="axis" x="' + (PL - 6) + '" y="' + (sy(t) + 3).toFixed(1) + '" text-anchor="end">' + compact(t) + '</text>'; });
    const start = opts.start != null ? '<line class="baseline" x1="' + PL + '" x2="' + (W - PR) + '" y1="' + sy(opts.start).toFixed(1) + '" y2="' + sy(opts.start).toFixed(1) + '"/>' : '';
    return '<svg class="chart" viewBox="0 0 ' + W + ' ' + H + '" preserveAspectRatio="none">' + grid + start +
      '<path d="' + band(0, 4) + '" fill="#2563eb" opacity="0.12"/><path d="' + band(1, 3) + '" fill="#2563eb" opacity="0.22"/>' +
      '<path d="' + med + '" fill="none" stroke="#1d4ed8" stroke-width="2"/>' +
      '<text class="axis" x="' + PL + '" y="' + (H - 6) + '">Today</text><text class="axis" x="' + (W - PR) + '" y="' + (H - 6) + '" text-anchor="end">Day ' + n + '</text></svg>';
  }

  return { sparkline, line, fan, compact };
})();
