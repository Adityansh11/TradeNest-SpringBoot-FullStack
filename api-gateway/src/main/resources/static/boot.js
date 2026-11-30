/* Shell: session check, tabs, polling, admin controls, service status. */
(() => {
  const $ = (id) => document.getElementById(id);
  const session = TN.requireLogin();
  if (!session) return;
  App.session = session;

  $('welcome').textContent = session.name || session.username;
  if (session.role === 'ADMIN') $('adminTab').classList.remove('hidden');
  $('logoutBtn').addEventListener('click', TN.logout);

  const loaders = { risk: () => App.loadRisk(), analytics: () => App.loadAnalytics() };
  let active = 'dashboard';

  function show(tab) {
    if (tab === 'admin' && session.role !== 'ADMIN') tab = 'dashboard';
    if (!document.getElementById('tab-' + tab)) tab = 'dashboard';
    active = tab;
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.toggle('hidden', p.id !== 'tab-' + tab));
    document.querySelectorAll('.tab').forEach(t => t.classList.toggle('active', t.dataset.tab === tab));
    if (location.hash !== '#' + tab) history.replaceState(null, '', '#' + tab);
    if (loaders[tab]) loaders[tab]();
  }
  document.getElementById('tabs').addEventListener('click', (e) => { const t = e.target.closest('.tab'); if (t) show(t.dataset.tab); });
  App.refreshActive = () => (loaders[active] ? loaders[active]() : Promise.resolve());

  // ---- admin ----
  $('adSend').addEventListener('click', async () => {
    try {
      const ev = await TN.api('/api/admin/market/event', { method: 'POST', body: {
        sector: $('adSector').value || null, impactPct: parseFloat($('adImpact').value), headline: $('adHeadline').value || null } });
      TN.toast('Event applied: ' + ev.headline, 'success');
      App.loadMarket();
    } catch (e) { TN.toast(e.message, 'error'); }
  });
  document.querySelectorAll('[data-regime]').forEach(b => b.addEventListener('click', async () => {
    try { await TN.api('/api/admin/market/regime', { method: 'POST', body: { regime: b.dataset.regime } }); TN.toast('Regime set to ' + b.dataset.regime, 'success'); App.loadMarket(); }
    catch (e) { TN.toast(e.message, 'error'); }
  }));

  // ---- services status ----
  async function health() {
    try {
      const h = await TN.api('/gateway/health', { auth: false });
      $('svcRow').innerHTML = '<span class="muted-label">Services:</span>' + [{ service: 'api-gateway', status: 'UP', port: location.port || '80' }].concat(h.services).map(s =>
        '<span class="svc ' + (s.status === 'UP' ? 'up' : 'down') + '" title="' + TN.esc(s.service) + (s.latencyMs != null ? ' \u00b7 ' + s.latencyMs + 'ms' : '') + '"><i></i>' + TN.esc(s.service.replace('-service', '')) + ' :' + TN.esc(s.port) + '</span>').join('');
    } catch (e) { /* ignore */ }
  }

  // ---- polling (pauses while the tab is hidden) ----
  const every = (ms, fn) => setInterval(() => { if (!document.hidden) fn(); }, ms);
  every(3000, () => App.loadMarket());
  every(6000, () => App.loadPortfolio());
  every(15000, () => { App.loadInsights(); App.loadOrders(); });
  every(20000, () => { if (active === 'risk' || active === 'analytics') App.refreshActive(); });
  every(15000, health);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) { App.loadMarket(); App.loadPortfolio(); } });

  App.loadMarket().then(() => {
    App.loadPortfolio(); App.loadOrders(); App.loadInsights(); health();
    show((location.hash || '#dashboard').slice(1));
  });
})();
