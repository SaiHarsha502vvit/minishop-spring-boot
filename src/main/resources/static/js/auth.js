import { $, api, notice, perform, refreshCsrf } from './common.js';

const form = $('#auth-form');
const register = document.body.dataset.page === 'register';
const product = new URLSearchParams(location.search).get('product');
const productId = product && /^\d+$/.test(product) ? product : null;
if (productId) {
  const otherForm = $(register ? 'main a[href="/login.html"]' : 'main a[href="/register.html"]');
  otherForm.href += '?product=' + productId;
}
if (!register && new URLSearchParams(location.search).has('registered')) {
  notice('Your account is ready. Sign in to continue.');
}

form.addEventListener('submit', event => {
  event.preventDefault();
  perform(form.querySelector('button'), async () => {
    const values = new FormData(form);
    if (register) {
      await api('/api/auth/register', { method: 'POST', body: Object.fromEntries(values) });
      location.assign('/login.html?registered' + (productId ? '&product=' + productId : ''));
      return;
    }
    const user = await api('/api/auth/login', { method: 'POST', body: new URLSearchParams(values) });
    await refreshCsrf();
    if (user.role === 'ADMIN') {
      location.assign('/admin.html');
    } else {
      location.assign(productId ? '/product.html?id=' + productId : '/index.html');
    }
  });
});
