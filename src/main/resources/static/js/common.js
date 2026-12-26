let token;
export class ApiError extends Error {
  constructor(status, payload) {
    const fields = Object.entries(payload?.fieldErrors ?? {}).map(([field, message]) => field + ' ' + message);
    super([payload?.message ?? 'Request failed (' + status + ').', ...fields].join(' '));
    this.status = status;
    this.code = payload?.code;
  }
}

export async function refreshCsrf() {
  token = await api('/api/auth/csrf');
}

export async function api(path, options = {}, retry = true) {
  const { method = 'GET', body, quiet = false } = options;
  const headers = { Accept: 'application/json' };
  const changesState = !['GET', 'HEAD'].includes(method);
  if (changesState) {
    if (!token) await refreshCsrf();
    headers[token.headerName] = token.token;
  }
  let payload = body;
  if (body !== undefined && !(body instanceof URLSearchParams)) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  const response = await fetch(path, { method, headers, body: payload, credentials: 'same-origin' });
  const data = response.headers.get('Content-Type')?.includes('json') ? await response.json() : null;
  if (response.ok) return data;
  if (retry && changesState && data?.code === 'CSRF_REJECTED') {
    await refreshCsrf();
    return api(path, options, false);
  }
  if (response.status === 401 && !quiet && !path.startsWith('/api/auth/')) {
    location.assign('/login.html');
  }
  throw new ApiError(response.status, data);
}

export const $ = selector => document.querySelector(selector);
const moneyFormat = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
export const money = amount => moneyFormat.format(amount);
export const date = value => new Date(value).toLocaleString();

export function element(tag, attributes = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attributes)) {
    if (key === 'class') node.className = value;
    else node.setAttribute(key, value);
  }
  node.append(...children);
  return node;
}

export function button(label, handler, secondary = true) {
  const result = element('button', { type: 'button', class: secondary ? 'secondary' : '' }, label);
  result.addEventListener('click', () => perform(result, handler));
  return result;
}

export function link(label, href, className = '') {
  return element('a', { href, class: className }, label);
}

export function notice(message, error = false) {
  const box = $('#notice');
  box.textContent = message;
  box.classList.toggle('error', error);
  box.hidden = !message;
}

export async function perform(control, action) {
  if (control?.disabled) return;
  if (control) control.disabled = true;
  notice('');
  try {
    await action();
  } catch (error) {
    notice(error.message ?? 'Request failed.', true);
  } finally {
    if (control) control.disabled = false;
  }
}

export function renderPage(target, result, load) {
  target.replaceChildren();
  if (result.totalPages <= 1) return;
  const previous = button('Previous', () => load(result.page - 1));
  const next = button('Next', () => load(result.page + 1));
  previous.disabled = result.page === 0;
  next.disabled = result.page >= result.totalPages - 1;
  target.append(element('div', { class: 'pagination' }, previous,
    element('span', {}, 'Page ' + (result.page + 1) + ' of ' + result.totalPages), next));
}

export const identity = api('/api/auth/me', { quiet: true }).catch(error => {
  if (error.status === 401) return null;
  notice(error.message, true);
  return null;
});

export function updateCartCount(count) {
  const countLink = $('#cart-link');
  if (countLink) countLink.textContent = 'Cart (' + count + ')';
}

export async function requireRole(role) {
  const user = await identity;
  if (!user) {
    location.assign('/login.html');
    return null;
  }
  if (user.role !== role) {
    notice('This page is available to ' + (role === 'ADMIN' ? 'administrators.' : 'customers.'), true);
    return null;
  }
  return user;
}

identity.then(async user => {
  if (!user) return;
  const navigation = $('#navigation');
  const children = [link('Shop', '/index.html#catalog')];
  if (user.role === 'CUSTOMER') {
    children.push(element('a', { id: 'cart-link', href: '/cart.html' }, 'Cart'),
      link('Orders', '/orders.html'), link('Watchlist', '/watchlist.html'));
  } else {
    children.push(link('Admin', '/admin.html'));
  }
  children.push(button('Sign out', async () => {
    await api('/api/auth/logout', { method: 'POST' });
    token = undefined;
    await refreshCsrf();
    location.assign('/index.html');
  }));
  navigation.replaceChildren(...children);
  if (user.role === 'CUSTOMER') {
    try {
      updateCartCount((await api('/api/cart', { quiet: true })).itemCount);
    } catch (error) {
      if (error.status !== 401) notice(error.message, true);
    }
  }
});
