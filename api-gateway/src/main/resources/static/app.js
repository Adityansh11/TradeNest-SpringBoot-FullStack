/* Dashboard: market, holdings, orders, insights, trade modal. Exposes the shared App object. */
const App = {
  state: { stocks: [], status: null, events: [], portfolio: null, hist: {}, last: {}, sector: '', search: '' },
  session: null
};

(() => {
  const $ = (id) => document.getElementById(id);
  const S = App.state;
  const { inr, num, pct, cls, esc } = TN;

  // ---------------- market ----------------
  App.loadMarket = async function () {
    try {
      const [stocks, status, events] = await Promise.all([
        TN.api('/api/stocks', { auth: false }), TN.api('/api/market/status', { auth: false }), TN.api('/api/market/events', { auth: false })]);
      const flashes = {};
      stocks.forEach(s => {
        const prev = S.last[s.symbol];
        if (prev != null && prev !== s.price) flashes[s.symbol] = s.price > prev ? 'flash-up' : 'flash-down';
        S.last[s.symbol] = s.price;
        const h = S.hist[s.symbol] || (S.hist[s.symbol] = []);
        h.push(s.price); if (h.length > 40) h.shift();
      });
      S.stocks = stocks; S.status = status; S.events = events;
      fillSectors();
      renderMarket(flashes);
      renderStatus();
      renderNews();
      if (App.onMarket) App.onMarket();
    } catch (e) {
      $('marketPillText').textContent = 'Market offline';
      $('marketPill').className = 'status-pill offline';
    }
  };

  function sectors() { return [...new Set(S.stocks.map(s => s.sector))].sort(); }

  function fillSectors() {
    ['sectorFilter', 'shockSector', 'adSector'].forEach(id => {
      const el = $(id); if (!el) return;
      const have = el.options.length - 1;
      const list = sectors();
      if (have === list.length) return;
      const keep = el.value;
      const first = el.options[0].outerHTML;
      el.innerHTML = first + list.map(x => '<option value="' + esc(x) + '">' + esc(x) + '</option>').join('');
      el.value = keep;
    });
  }

  function renderMarket(flashes = {}) {
    const q = S.search.toLowerCase();
    const rows = S.stocks.filter(s => (!S.sector || s.sector === S.sector) &&
      (!q || s.symbol.toLowerCase().includes(q) || (s.company || '').toLowerCase().includes(q)));
    if (!rows.length) { $('marketBody').innerHTML = '<tr><td colspan="6" class="empty">No stocks match.</td></tr>'; return; }
    $('marketBody').innerHTML = rows.map(s => {
      const h = S.hist[s.symbol] || [];
      const up = h.length < 2 || h[h.length - 1] >= h[0];
      return '<tr class="' + (flashes[s.symbol] || '') + '">' +
        '<td><button class="link-btn" data-act="detail" data-symbol="' + esc(s.symbol) + '"><strong>' + esc(s.symbol) + '</strong></button><div class="company-name">' + esc(s.company) + '</div></td>' +
        '<td>' + esc(s.sector) + '</td><td class="num">' + inr(s.price) + '</td>' +
        '<td class="num ' + cls(s.changePercent) + '">' + pct(s.changePercent) + '</td><td>' + Charts.sparkline(h, up) + '</td>' +
        '<td class="actions"><button class="buy-btn" data-act="buy" data-symbol="' + esc(s.symbol) + '">Buy</button> ' +
        '<button class="sell-btn" data-act="sell" data-symbol="' + esc(s.symbol) + '">Sell</button></td></tr>';
    }).join('');
  }

  function renderStatus() {
    const st = S.status; if (!st) return;
    const pill = $('marketPill');
    pill.className = 'status-pill regime-' + st.regime.toLowerCase();
    $('marketPillText').textContent = 'Simulated market \u00b7 ' + st.regime.charAt(0) + st.regime.slice(1).toLowerCase();
    $('kIndex').textContent = num(st.indexLevel);
    $('kIndexSub').textContent = pct(st.indexChangePct) + ' today \u00b7 ' + st.advancers + ' up / ' + st.decliners + ' down';
    $('kIndexSub').className = cls(st.indexChangePct);
  }

  function renderNews() {
    const ev = S.events;
    if (!ev.length) return;
    $('newsText').textContent = ev[0].headline + (ev[0].sector ? ' (' + ev[0].sector + ' ' + pct(ev[0].impactPct) + ')' : ' (market ' + pct(ev[0].impactPct) + ')');
    $('newsList').innerHTML = ev.slice(0, 8).map(e =>
      '<li><span class="' + cls(e.impactPct) + '">' + pct(e.impactPct) + '</span> ' + esc(e.headline) +
      '<small>' + new Date(e.ts).toLocaleTimeString() + (e.source === 'ADMIN' ? ' \u00b7 admin' : '') + '</small></li>').join('');
  }

  // ---------------- portfolio ----------------
  App.loadPortfolio = async function () {
    try {
      const p = await TN.api('/api/me/portfolio');
      S.portfolio = p;
      $('kEquity').textContent = inr(p.totalEquity);
      const ret = (p.totalEquity - 100000) / 1000;
      $('kEquitySub').textContent = pct(ret) + ' vs start';
      $('kEquitySub').className = cls(ret);
      $('kCash').textContent = inr(p.cashBalance);
      $('kInvested').textContent = inr(p.investedValue);
      $('kCurrent').textContent = inr(p.currentValue);
      $('kPnl').textContent = inr(p.unrealizedPnl);
      $('kPnl').className = cls(p.unrealizedPnl);
      $('holdingsBody').innerHTML = p.holdings.length ? p.holdings.map(h =>
        '<tr><td><strong>' + esc(h.symbol) + '</strong><div class="company-name">' + esc(h.sector) + '</div></td><td class="num">' + h.quantity +
        '</td><td class="num">' + inr(h.averagePrice) + '</td><td class="num">' + inr(h.currentPrice) + '</td><td class="num">' + inr(h.value) +
        '</td><td class="num ' + cls(h.pnl) + '">' + inr(h.pnl) + '<div class="company-name">' + pct(h.pnlPct) + '</div></td>' +
        '<td class="actions"><button class="sell-btn" data-act="sell" data-symbol="' + esc(h.symbol) + '">Sell</button></td></tr>').join('')
        : '<tr><td colspan="7" class="empty">No holdings yet. Buy a stock from the market table.</td></tr>';
      if (App.onPortfolio) App.onPortfolio();
    } catch (e) { if (e.status !== 401) $('holdingsBody').innerHTML = '<tr><td colspan="7" class="empty">' + esc(e.message) + '</td></tr>'; }
  };

  App.loadOrders = async function () {
    try {
      const orders = await TN.api('/api/me/orders?limit=20');
      $('ordersBody').innerHTML = orders.length ? orders.map(o =>
        '<tr><td>' + new Date(o.createdAt).toLocaleString([], { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }) + '</td><td><strong>' + esc(o.symbol) +
        '</strong></td><td class="' + (o.type === 'BUY' ? 'positive' : 'negative') + '">' + o.type + '</td><td class="num">' + o.quantity + '</td><td class="num">' + inr(o.price) +
        '</td><td class="num">' + inr(o.fee) + '</td><td class="num ' + cls(o.realizedPnl) + '">' + (o.realizedPnl == null ? '--' : inr(o.realizedPnl)) + '</td></tr>').join('')
        : '<tr><td colspan="7" class="empty">No orders yet.</td></tr>';
    } catch (e) { /* shown elsewhere */ }
  };

  App.loadInsights = async function () {
    try {
      const d = await TN.api('/api/me/insights');
      const alloc = (d.sectorAllocation || []).map(a =>
        '<div class="bar-row"><span>' + esc(a.sector) + '</span><div class="bar"><i style="width:' + Math.min(100, a.percentage) + '%"></i></div><b>' + a.percentage.toFixed(1) + '%</b></div>').join('');
      $('insightsBox').innerHTML =
        '<div class="insight-top"><div><span class="kpi-label">Sector diversification</span><strong class="big">' + Math.round(d.diversificationScore) + '/100</strong></div>' +
        '<div><span class="kpi-label">Cash share</span><strong class="big">' + d.cashPercentage.toFixed(1) + '%</strong></div></div>' +
        '<p class="note">' + esc(d.riskMessage) + '</p>' + (alloc || '') +
        (d.bestHolding ? '<p class="fineprint">Best: <b>' + esc(d.bestHolding.symbol) + '</b> (' + inr(d.bestHolding.pnl) + ') \u00b7 Weakest: <b>' + esc(d.worstHolding.symbol) + '</b> (' + inr(d.worstHolding.pnl) + ')</p>' : '');
    } catch (e) { $('insightsBox').innerHTML = '<div class="empty">' + esc(e.message) + '</div>'; }
  };

  // ---------------- modal / trading ----------------
  const modal = $('modal');
  function openModal(html) { $('modalBody').innerHTML = html; modal.classList.remove('hidden'); }
  function closeModal() { modal.classList.add('hidden'); $('modalBody').innerHTML = ''; App.modalSymbol = null; }
  $('modalClose').addEventListener('click', closeModal);
  modal.addEventListener('click', (e) => { if (e.target === modal) closeModal(); });
  document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeModal(); });

  function stock(symbol) { return S.stocks.find(s => s.symbol === symbol); }
  function held(symbol) { const h = S.portfolio && S.portfolio.holdings.find(x => x.symbol === symbol); return h ? h.quantity : 0; }

  function openTrade(symbol, side) {
    const s = stock(symbol); if (!s) return;
    const cash = S.portfolio ? S.portfolio.cashBalance : 0;
    openModal(
      '<h3>' + (side === 'buy' ? 'Buy ' : 'Sell ') + esc(s.symbol) + '</h3><p class="company-name">' + esc(s.company) + '</p>' +
      '<div class="trade-line"><span>Market price</span><strong id="tPrice">' + inr(s.price) + '</strong></div>' +
      '<div class="trade-line"><span>' + (side === 'buy' ? 'Cash available' : 'You own') + '</span><strong>' + (side === 'buy' ? inr(cash) : held(symbol) + ' shares') + '</strong></div>' +
      '<label class="field">Quantity<input type="number" id="tQty" min="1" max="100000" step="1" value="1"></label>' +
      '<div class="trade-line"><span>Estimated amount</span><strong id="tAmount"></strong></div>' +
      '<div class="trade-line"><span>Brokerage</span><strong id="tFee"></strong></div>' +
      '<p class="trade-error" id="tError"></p>' +
      '<button class="' + (side === 'buy' ? 'buy-btn' : 'sell-btn') + ' wide" id="tConfirm">Confirm ' + (side === 'buy' ? 'buy' : 'sell') + '</button>' +
      '<p class="fineprint">Market order at the latest simulated price. Brokerage is 0.03% capped at \u20B920.</p>');
    App.modalSymbol = symbol;
    const qty = $('tQty');
    const update = () => {
      const cur = stock(symbol); const q = Math.max(0, parseInt(qty.value, 10) || 0);
      const amt = cur.price * q; const fee = Math.min(20, amt * 0.0003);
      $('tPrice').textContent = inr(cur.price); $('tAmount').textContent = inr(amt); $('tFee').textContent = inr(fee);
    };
    qty.addEventListener('input', update); update();
    App.modalTick = update;
    $('tConfirm').addEventListener('click', async () => {
      const q = parseInt(qty.value, 10);
      if (!q || q < 1) { $('tError').textContent = 'Enter a quantity of at least 1.'; return; }
      const btn = $('tConfirm'); btn.disabled = true;
      try {
        const o = await TN.api('/api/me/' + side, { method: 'POST', body: { symbol, quantity: q } });
        closeModal();
        TN.toast((side === 'buy' ? 'Bought ' : 'Sold ') + o.quantity + ' ' + o.symbol + ' at ' + inr(o.price), 'success');
        App.refreshAll();
      } catch (e) { $('tError').textContent = e.message; btn.disabled = false; }
    });
  }

  async function openDetail(symbol) {
    const s = stock(symbol); if (!s) return;
    openModal('<h3>' + esc(s.symbol) + ' <small class="' + cls(s.changePercent) + '">' + pct(s.changePercent) + '</small></h3><p class="company-name">' + esc(s.company) + ' \u00b7 ' + esc(s.sector) + '</p>' +
      '<div id="dChart" class="chart-box"><div class="empty">Loading chart...</div></div>' +
      '<div class="trade-line"><span>Price</span><strong>' + inr(s.price) + '</strong></div>' +
      '<div class="trade-line"><span>Annual volatility (model)</span><strong>' + (s.annualVol * 100).toFixed(0) + '%</strong></div>' +
      '<div class="trade-line"><span>Beta (model)</span><strong>' + s.beta.toFixed(2) + '</strong></div>' +
      '<div class="row-actions"><button class="buy-btn" data-act="buy" data-symbol="' + esc(symbol) + '">Buy</button> <button class="sell-btn" data-act="sell" data-symbol="' + esc(symbol) + '">Sell</button></div>');
    try {
      const h = await TN.api('/api/stocks/' + encodeURIComponent(symbol) + '/history?limit=200', { auth: false });
      const box = $('dChart'); if (!box) return;
      box.innerHTML = Charts.line(h.map(t => ({ x: t.ts, y: t.price })), { fmtX: (x) => new Date(x).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }), fmtY: (v) => v.toFixed(2), color: h.length && h[h.length - 1].price >= h[0].price ? '#15803d' : '#dc2626' });
    } catch (e) { const box = $('dChart'); if (box) box.innerHTML = '<div class="empty">' + esc(e.message) + '</div>'; }
  }

  // ---------------- events ----------------
  document.addEventListener('click', (e) => {
    const b = e.target.closest('[data-act]'); if (!b) return;
    const sym = b.dataset.symbol;
    if (b.dataset.act === 'buy') openTrade(sym, 'buy');
    else if (b.dataset.act === 'sell') openTrade(sym, 'sell');
    else if (b.dataset.act === 'detail') openDetail(sym);
  });
  $('search').addEventListener('input', (e) => { S.search = e.target.value.trim(); renderMarket(); });
  $('sectorFilter').addEventListener('change', (e) => { S.sector = e.target.value; renderMarket(); });

  App.onMarket = () => { if (App.modalTick && !modal.classList.contains('hidden') && App.modalSymbol) App.modalTick(); };
  App.refreshAll = () => Promise.all([App.loadPortfolio(), App.loadOrders(), App.loadInsights(), App.refreshActive && App.refreshActive()]);
  App.stock = stock;
  App.sectors = sectors;
  App.held = held;
})();
