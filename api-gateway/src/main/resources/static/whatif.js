/* What-If Simulator tab. */
(() => {
  const $ = (id) => document.getElementById(id);
  const { inr, inr0, num, pct, cls, esc } = TN;

  function legRow(symbol = '', side = 'BUY', qty = 1) {
    const opts = App.state.stocks.map(s => '<option value="' + esc(s.symbol) + '"' + (s.symbol === symbol ? ' selected' : '') + '>' + esc(s.symbol) + ' \u00b7 ' + esc(s.sector) + '</option>').join('');
    const div = document.createElement('div');
    div.className = 'leg-row';
    div.innerHTML = '<select class="leg-symbol">' + opts + '</select>' +
      '<select class="leg-side"><option value="BUY"' + (side === 'BUY' ? ' selected' : '') + '>Buy</option><option value="SELL"' + (side === 'SELL' ? ' selected' : '') + '>Sell</option></select>' +
      '<input type="number" class="leg-qty" min="1" max="100000" step="1" value="' + qty + '">' +
      '<button class="ghost-btn leg-remove" aria-label="Remove">&times;</button>';
    $('legRows').appendChild(div);
  }

  function collectLegs() {
    return [...document.querySelectorAll('.leg-row')].map(r => ({
      symbol: r.querySelector('.leg-symbol').value, side: r.querySelector('.leg-side').value,
      quantity: parseInt(r.querySelector('.leg-qty').value, 10) || 0 })).filter(l => l.quantity >= 1);
  }

  $('addLeg').addEventListener('click', () => { if (!App.state.stocks.length) return TN.toast('Market data not loaded yet.', 'error'); legRow(App.state.stocks[0].symbol); });
  $('clearLegs').addEventListener('click', () => { $('legRows').innerHTML = ''; $('whatIfResult').innerHTML = ''; });
  $('legRows').addEventListener('click', (e) => { if (e.target.closest('.leg-remove')) e.target.closest('.leg-row').remove(); });
  $('sellLargest').addEventListener('click', () => {
    const p = App.state.portfolio;
    if (!p || !p.holdings.length) return TN.toast('You have no holdings to sell.', 'error');
    const h = p.holdings[0];
    legRow(h.symbol, 'SELL', h.quantity);
  });
  $('marketShock').addEventListener('input', (e) => { $('shockLabel').textContent = (e.target.value > 0 ? '+' : '') + e.target.value + '%'; });
  document.querySelectorAll('[data-shock]').forEach(b => b.addEventListener('click', () => {
    $('marketShock').value = b.dataset.shock; $('shockLabel').textContent = (b.dataset.shock > 0 ? '+' : '') + b.dataset.shock + '%'; }));

  function delta(a, b, lowerBetter, fmt) {
    const d = b - a;
    if (Math.abs(d) < 0.005) return '<span class="muted-label">no change</span>';
    const good = lowerBetter === null ? null : (lowerBetter ? d < 0 : d > 0);
    return '<span class="' + (good === null ? '' : good ? 'positive' : 'negative') + '">' + (d > 0 ? '+' : '') + fmt(d) + '</span>';
  }

  function compareTable(b, a) {
    const m = [
      ['Invested value', b.portfolioValue, a.portfolioValue, null, inr0],
      ['Cash', b.cash, a.cash, null, inr0],
      ['Annual volatility', b.annualVolPct, a.annualVolPct, true, v => v.toFixed(2) + '%'],
      ['1-day VaR (95%)', b.var95, a.var95, true, inr0],
      ['Expected shortfall', b.es95, a.es95, true, inr0],
      ['Portfolio beta', b.beta, a.beta, null, v => v.toFixed(2)],
      ['Risk score', b.riskScore, a.riskScore, true, v => v.toFixed(0)],
      ['Sector diversification', b.sectorDiversificationScore, a.sectorDiversificationScore, false, v => v.toFixed(0)],
      ['Effective # of bets', b.effectiveBets, a.effectiveBets, false, v => v.toFixed(1)]
    ];
    if (b.monteCarlo && a.monteCarlo) {
      m.push(['Chance of a loss', b.monteCarlo.probLossPct, a.monteCarlo.probLossPct, true, v => v.toFixed(0) + '%']);
      m.push(['Median outcome', b.monteCarlo.p50, a.monteCarlo.p50, false, inr0]);
    }
    return '<div class="table-container"><table><thead><tr><th>Metric</th><th class="num">Before</th><th class="num">After</th><th class="num">Change</th></tr></thead><tbody>' +
      m.map(r => '<tr><td>' + r[0] + '</td><td class="num">' + r[4](r[1]) + '</td><td class="num"><strong>' + r[4](r[2]) + '</strong></td><td class="num">' + delta(r[1], r[2], r[3], r[4]) + '</td></tr>').join('') + '</tbody></table></div>';
  }

  async function run() {
    const trades = collectLegs();
    const market = parseInt($('marketShock').value, 10) || 0;
    const sector = $('shockSector').value;
    const sectorPct = parseFloat($('shockSectorPct').value) || 0;
    if (!trades.length && market === 0 && !sector) { TN.toast('Add a trade or a scenario first.', 'error'); return; }
    const btn = $('runWhatIf'); btn.disabled = true; btn.textContent = 'Simulating...';
    try {
      const body = { trades, marketShockPct: market, horizonDays: parseInt($('wiHorizon').value, 10) };
      if (sector) body.sectorShockPct = { [sector]: sectorPct };
      const r = await TN.api('/api/me/whatif', { method: 'POST', body });
      render(r);
    } catch (e) { $('whatIfResult').innerHTML = '<div class="panel warn">' + esc(e.message) + '</div>'; }
    btn.disabled = false; btn.textContent = 'Run simulation';
  }

  function render(r) {
    let html = '';
    if (r.issues.length) html += '<div class="panel warn"><h3>Some trades could not be applied</h3><ul>' + r.issues.map(i => '<li>' + esc(i) + '</li>').join('') + '</ul></div>';
    if (r.insights.length) html += '<div class="panel insight"><h3>What this changes</h3><ul>' + r.insights.map(i => '<li>' + esc(i) + '</li>').join('') + '</ul></div>';
    if (r.legs.length) {
      html += '<div class="panel"><h3>Trades simulated</h3><div class="table-container"><table><thead><tr><th>Trade</th><th class="num">Price</th><th class="num">Amount</th><th class="num">Fee</th><th>Result</th></tr></thead><tbody>' +
        r.legs.map(l => '<tr><td>' + l.side + ' ' + l.quantity + ' ' + esc(l.symbol) + '</td><td class="num">' + inr(l.price) + '</td><td class="num">' + inr(l.amount) + '</td><td class="num">' + inr(l.fee) + '</td><td class="' + (l.applied ? 'positive' : 'negative') + '">' + (l.applied ? 'Applied' : esc(l.note)) + '</td></tr>').join('') + '</tbody></table></div></div>';
    }
    html += '<div class="panel"><h3>Risk: before vs after</h3>' + compareTable(r.before, r.after) + '</div>';
    if (r.before.monteCarlo && r.after.monteCarlo) {
      const all = r.before.monteCarlo.fan.concat(r.after.monteCarlo.fan);
      const min = Math.min(...all.map(x => x[0])), max = Math.max(...all.map(x => x[4]));
      html += '<div class="two-col"><div class="panel"><h3>Outlook: before</h3><div class="chart-box">' + Charts.fan(r.before.monteCarlo.fan, { start: r.before.monteCarlo.startValue, min, max }) + '</div></div>' +
        '<div class="panel"><h3>Outlook: after</h3><div class="chart-box">' + Charts.fan(r.after.monteCarlo.fan, { start: r.after.monteCarlo.startValue, min, max }) + '</div></div></div>';
    }
    if (r.scenarioBefore) {
      const b = r.scenarioBefore, a = r.scenarioAfter;
      html += '<div class="panel"><h3>Your scenario</h3><div class="mc-stats">' +
        '<div class="mc-stat"><span>Impact before trades</span><b class="' + cls(b.pnl) + '">' + inr0(b.pnl) + ' (' + pct(b.pnlPct) + ')</b></div>' +
        '<div class="mc-stat"><span>Impact after trades</span><b class="' + cls(a.pnl) + '">' + inr0(a.pnl) + ' (' + pct(a.pnlPct) + ')</b></div>' +
        '<div class="mc-stat"><span>Hit hardest after</span><b>' + (a.pnl < 0 ? esc(a.worstSymbol) : '--') + '</b></div></div></div>';
    }
    html += '<div class="panel"><h3>Preset stress tests: before vs after</h3><div class="table-container"><table><thead><tr><th>Scenario</th><th class="num">Before</th><th class="num">After</th><th class="num">Difference</th></tr></thead><tbody>' +
      r.presets.map(p => '<tr><td><strong>' + esc(p.name) + '</strong></td><td class="num ' + cls(p.beforePnl) + '">' + inr0(p.beforePnl) + '</td><td class="num ' + cls(p.afterPnl) + '">' + inr0(p.afterPnl) + '</td><td class="num">' + delta(p.beforePnl, p.afterPnl, false, inr0) + '</td></tr>').join('') + '</tbody></table></div></div>';
    $('whatIfResult').innerHTML = html;
    $('whatIfResult').scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  $('runWhatIf').addEventListener('click', run);
})();
