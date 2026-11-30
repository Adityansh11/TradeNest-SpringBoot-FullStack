/* Portfolio Risk Analyzer tab. */
(() => {
  const $ = (id) => document.getElementById(id);
  const { inr, inr0, num, pct, cls, esc } = TN;

  const levelColor = { 'Low': '#15803d', 'Moderate': '#ca8a04', 'High': '#ea580c', 'Very high': '#dc2626' };

  function bars(rows, key, label, suffix = '%') {
    return rows.map(r => '<div class="bar-row"><span>' + esc(label(r)) + '</span><div class="bar"><i style="width:' + Math.min(100, r[key]) + '%"></i></div><b>' + r[key].toFixed(1) + suffix + '</b></div>').join('');
  }

  App.loadRisk = async function () {
    const body = $('riskBody');
    try {
      const h = $('riskHorizon').value;
      const [r, stress] = await Promise.all([TN.api('/api/me/risk?horizon=' + h + '&paths=3000'), TN.api('/api/me/risk/stress')]);
      if (!r.contributions.length) {
        body.innerHTML = '<div class="panel"><div class="empty">' + esc(r.warnings[0] || 'No positions yet.') + ' Buy a few stocks from the Dashboard, then come back.</div></div>';
        return;
      }
      const mc = r.monteCarlo;
      const score = r.riskScore, color = levelColor[r.riskLevel] || '#2563eb';
      body.innerHTML =
        '<div class="kpi-grid">' +
        '<div class="kpi gauge-kpi"><div class="gauge" id="gauge"><span>' + score + '</span></div><div><span class="kpi-label">Risk score</span><strong style="color:' + color + '">' + esc(r.riskLevel) + '</strong></div></div>' +
        kpi('Annual volatility', r.annualVolPct.toFixed(1) + '%', 'daily ' + r.dailyVolPct.toFixed(2) + '%') +
        kpi('1-day VaR (95%)', inr0(r.var95), r.var95Pct.toFixed(2) + '% of capital') +
        kpi('1-day VaR (99%)', inr0(r.var99), r.var99Pct.toFixed(2) + '% of capital') +
        kpi('Expected shortfall', inr0(r.es95), 'avg loss in worst 5% of days') +
        kpi('Portfolio beta', r.beta.toFixed(2), r.beta > 1 ? 'amplifies the market' : 'dampens the market') +
        kpi('Diversification ratio', r.diversificationRatio.toFixed(2), 'higher = more diversification benefit') +
        kpi('Effective # of bets', r.effectiveBets.toFixed(1), 'of ' + r.contributions.length + ' positions') +
        '</div>' +
        (r.warnings.length ? '<div class="panel warn"><h3>Watch-outs</h3><ul>' + r.warnings.map(w => '<li>' + esc(w) + '</li>').join('') + '</ul></div>' : '') +
        '<div class="two-col">' +
        '<div class="panel"><h3>Where your risk comes from</h3><p class="fineprint">Share of total portfolio volatility contributed by each position.</p>' +
        bars(r.contributions, 'riskSharePct', x => x.symbol + ' (' + x.weightPct.toFixed(0) + '% of capital)') + '</div>' +
        '<div class="panel"><h3>Sector exposure</h3><p class="fineprint">Share of invested capital.</p>' + bars(r.sectors, 'weightPct', x => x.sector) + '</div></div>' +
        '<div class="panel"><h3>Monte Carlo outlook (' + mc.horizonDays + ' trading days, ' + mc.paths.toLocaleString() + ' paths)</h3>' +
        '<div class="chart-box" id="mcChart"></div>' +
        '<div class="mc-stats">' + stat('Worst 5% ends below', inr0(mc.p5)) + stat('Median', inr0(mc.p50)) + stat('Best 5% ends above', inr0(mc.p95)) +
        stat('Chance of a loss', mc.probLossPct.toFixed(0) + '%') + stat('Chance of losing 10%+', mc.probLoss10Pct.toFixed(1) + '%') + '</div>' +
        '<p class="fineprint">Shaded bands show the 5-95% and 25-75% ranges; the line is the median. Simulated from the model assumptions, not a forecast.</p></div>' +
        '<div class="panel"><h3>Stress tests</h3><div class="table-container"><table><thead><tr><th>Scenario</th><th>What happens</th><th class="num">Impact</th><th class="num">% of capital</th><th>Hit hardest</th></tr></thead><tbody>' +
        stress.map(s => '<tr><td><strong>' + esc(s.name) + '</strong></td><td class="company-name">' + esc(s.description) + '</td><td class="num ' + cls(s.pnl) + '">' + inr0(s.pnl) + '</td><td class="num ' + cls(s.pnlPct) + '">' + pct(s.pnlPct) + '</td><td>' + (s.pnl < 0 ? esc(s.worstSymbol) : '--') + '</td></tr>').join('') +
        '</tbody></table></div></div>';
      $('gauge').style.setProperty('--v', score);
      $('gauge').style.setProperty('--c', color);
      $('mcChart').innerHTML = Charts.fan(mc.fan, { start: mc.startValue });
    } catch (e) { body.innerHTML = '<div class="panel"><div class="empty">' + esc(e.message) + '</div></div>'; }
  };

  function kpi(label, value, sub) { return '<div class="kpi"><span class="kpi-label">' + label + '</span><strong>' + value + '</strong><small>' + sub + '</small></div>'; }
  function stat(label, value) { return '<div class="mc-stat"><span>' + label + '</span><b>' + value + '</b></div>'; }

  $('riskRefresh').addEventListener('click', App.loadRisk);
  $('riskHorizon').addEventListener('change', App.loadRisk);
})();
