/* TradeNest shared client: session, API calls, formatting, toasts. */
const TN = (() => {
  const KEY = 'tradenest.session';

  function session() {
    try {
      const s = JSON.parse(localStorage.getItem(KEY));
      if (s && s.token && (!s.expiresAt || Date.parse(s.expiresAt) > Date.now())) return s;
    } catch (e) { /* ignore */ }
    localStorage.removeItem(KEY);
    return null;
  }
  function save(auth) { localStorage.setItem(KEY, JSON.stringify(auth)); }
  function logout() { localStorage.removeItem(KEY); location.href = 'login.html'; }
  function requireLogin() {
    const s = session();
    if (!s) { location.href = 'login.html'; return null; }
    return s;
  }

  async function api(path, opts = {}) {
    const { method = 'GET', body, auth = true } = opts;
    const headers = { 'Accept': 'application/json' };
    const s = session();
    if (s) headers['Authorization'] = 'Bearer ' + s.token;
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    let res;
    try {
      res = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
      throw new Error('Cannot reach the server. Check your connection.');
    }
    let data = null;
    const text = await res.text();
    if (text) { try { data = JSON.parse(text); } catch (e) { data = null; } }
    if (!res.ok) {
      if (res.status === 401 && auth && s) { logout(); }
      const err = new Error((data && data.message) || ('Request failed (' + res.status + ')'));
      err.status = res.status;
      throw err;
    }
    return data;
  }

  const inr = (n) => (n < 0 ? '-' : '') + '\u20B9' + Math.abs(Number(n) || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const inr0 = (n) => (n < 0 ? '-' : '') + '\u20B9' + Math.abs(Math.round(Number(n) || 0)).toLocaleString('en-IN');
  const num = (n, d = 2) => (Number(n) || 0).toLocaleString('en-IN', { minimumFractionDigits: d, maximumFractionDigits: d });
  const pct = (n, signed = true) => { const v = Number(n) || 0; return (signed && v > 0 ? '+' : '') + v.toFixed(2) + '%'; };
  const cls = (n) => (n > 0 ? 'positive' : n < 0 ? 'negative' : '');
  const esc = (s) => String(s == null ? '' : s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  let toastTimer;
  function toast(msg, type = 'info') {
    let el = document.getElementById('tn-toast');
    if (!el) { el = document.createElement('div'); el.id = 'tn-toast'; document.body.appendChild(el); }
    el.textContent = msg;
    el.className = 'tn-toast show ' + type;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { el.className = 'tn-toast'; }, 3800);
  }

  return { session, save, logout, requireLogin, api, inr, inr0, num, pct, cls, esc, toast };
})();
