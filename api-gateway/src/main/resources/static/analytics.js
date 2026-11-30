/* Trading Analytics tab. */
(() => {
  const $ = (id) => document.getElementById(id);
  const { inr, inr0, pct, cls, esc } = TN;

  function kpi(label, value, sub, c) { return '<div class="kpi"><span class="kpi-label">' + label + '</span><strong class="' + (c || '') + '">' + value + '</strong><small>' + (sub || '&nbsp;') + '</small></div>'; }

  App.loadAnalytics = async function () {
    const body = $('analyticsBody');
    try {
      const a = await TN.api('/api/me/analytics?days=' + $('anDays').value);
      const trade = (t) => t ? esc(t.symbol) + ' ' + inr0(t.pnl) : '--';
      body.innerHTML =
        '<div class="kpi-grid">' +
        kpi('Total P&L', inr(a.totalPnl), pct(a.totalReturnPct) + ' since start', cls(a.totalPnl)) +
        kpi('Realized P&L', inr(a.realizedPnl), 'after brokerage', cls(a.realizedPnl)) +
        kpi('Unrealized P&L', inr(a.unrealizedPnl), 'open positions', cls(a.unrealizedPnl)) +
        kpi('Win rate', a.closedTrades ? a.winRatePct.toFixed(0) + '%' : '--', a.wins + ' wins / ' + a.losses + ' losses') +
        kpi('Profit factor', a.profitFactor == null ? '--' : a.profitFactor.toFixed(2), 'gross wins / gross losses') +
        kpi('Payoff ratio', a.payoffRatio == null ? '--' : a.payoffRatio.toFixed(2), 'avg win / avg loss') +
        kpi('Expectancy', a.closedTrades ? inr(a.expectancy) : '--', 'average per closed trade', cls(a.expectancy)) +
        kpi('Max drawdown', a.maxDrawdownPct.toFixed(2) + '%', 'now ' + a.currentDrawdownPct.toFixed(2) + '% below peak') +
        kpi('Fees paid', inr(a.feesPaid), a.totalOrders + ' orders') +
        kpi('Turnover', inr0(a.turnover), a.buyOrders + ' buys / ' + a.sellOrders + ' sells') +
        kpi('Best trade', trade(a.bestTrade), '', 'positive') + kpi('Worst trade', trade(a.worstTrade), '', 'negative') + '</div>' +
        (a.insights.length ? '<div class="panel insight"><h3>Coaching notes</h3><ul>' + a.insights.map(i => '<li>' + esc(i) + '</li>').join('') + '</ul></div>' : '') +
        '<div class="panel"><h3>Equity curve</h3><div class="chart-box" id="eqChart"></div>' +
        '<p class="fineprint">Total account value (cash + holdings) sampled about once a minute while it changes. Starting capital ' + inr0(a.startingCapital) + '.</p></div>' +
        '<div class="panel"><h3>By stock</h3>' + (a.bySymbol.length ? '<div class="table-container"><table><thead><tr><th>Stock</th><th>Sector</th><th class="num">Orders</th><th class="num">Volume</th><th class="num">Realized P&L</th></tr></thead><tbody>' +
          a.bySymbol.map(s => '<tr><td><strong>' + esc(s.symbol) + '</strong></td><td>' + esc(s.sector) + '</td><td class="num">' + s.trades + '</td><td class="num">' + inr0(s.volume) + '</td><td class="num ' + cls(s.realizedPnl) + '">' + inr(s.realizedPnl) + '</td></tr>').join('') + '</tbody></table></div>' : '<div class="empty">No trades yet.</div>') + '</div>';
      const pts = a.equityCurve.map(p => ({ x: p.ts, y: p.equity }));
      $('eqChart').innerHTML = Charts.line(pts, { baseline: a.startingCapital, color: a.totalPnl >= 0 ? '#15803d' : '#dc2626',
        fmtX: (x) => new Date(x).toLocaleString([], { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }) });
    } catch (e) { body.innerHTML = '<div class="panel"><div class="empty">' + esc(e.message) + '</div></div>'; }
  };

  $('anRefresh').addEventListener('click', App.loadAnalytics);
  $('anDays').addEventListener('change', App.loadAnalytics);
})();
