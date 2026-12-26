import { $, api, notice, perform, refreshCsrf } from './common.js';

const form = $('#auth-form');
const register = document.body.dataset.page === 'register';
if (!register && new URLSearchParams(location.search).has('registered')) {
  notice('Your account is ready. Sign in to continue.');
}

form.addEventListener('submit', event => {
  event.preventDefault();
  perform(form.querySelector('button'), async () => {
    const values = new FormData(form);
    if (register) {
      await api('/api/auth/register', { method: 'POST', body: Object.fromEntries(values) });
      location.assign('/login.html?registered');
      return;
    }
    const user = await api('/api/auth/login', { method: 'POST', body: new URLSearchParams(values) });
    await refreshCsrf();
    location.assign(user.role === 'ADMIN' ? '/admin.html' : '/index.html');
  });
});
