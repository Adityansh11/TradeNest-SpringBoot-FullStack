if (TN.session()) location.href = 'index.html';

document.getElementById('loginForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const btn = document.getElementById('loginBtn');
  const msg = document.getElementById('message');
  msg.textContent = '';
  btn.disabled = true;
  btn.textContent = 'Logging in...';
  try {
    const auth = await TN.api('/api/auth/login', {
      method: 'POST', auth: false,
      body: { username: document.getElementById('username').value, password: document.getElementById('password').value }
    });
    TN.save(auth);
    location.href = 'index.html';
  } catch (err) {
    msg.textContent = err.message;
    btn.disabled = false;
    btn.textContent = 'Log in';
  }
});
