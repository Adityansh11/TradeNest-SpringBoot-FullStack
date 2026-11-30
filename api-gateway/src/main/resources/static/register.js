if (TN.session()) location.href = 'index.html';

document.getElementById('registerForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const msg = document.getElementById('message');
  const btn = document.getElementById('registerBtn');
  msg.textContent = '';
  const password = document.getElementById('password').value;
  if (password !== document.getElementById('confirm').value) { msg.textContent = 'Passwords do not match.'; return; }
  btn.disabled = true;
  btn.textContent = 'Creating...';
  try {
    const auth = await TN.api('/api/auth/register', {
      method: 'POST', auth: false,
      body: { name: document.getElementById('name').value, username: document.getElementById('username').value, password }
    });
    TN.save(auth);
    location.href = 'index.html';
  } catch (err) {
    msg.textContent = err.message;
    btn.disabled = false;
    btn.textContent = 'Create account';
  }
});
