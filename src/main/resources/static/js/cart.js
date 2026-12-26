import { $, api, button, element, link, money, notice, perform, requireRole, updateCartCount } from './common.js';

const cart = $('#cart');

function cartRow(item, load) {
  const quantity = element('input', { type: 'number', value: item.quantity, min: 1, required: '' });
  const update = button('Update', async () => {
    if (!quantity.reportValidity()) return;
    const result = await api('/api/cart/items/' + item.id, { method: 'PUT', body: { quantity: quantity.valueAsNumber } });
    renderCart(result, load);
    notice('Quantity updated.');
  });
  const remove = button('Remove', async () => {
    await api('/api/cart/items/' + item.id, { method: 'DELETE' });
    await load();
    notice('Item removed.');
  });
  return element('article', { class: 'line panel' },
    element('img', { class: 'thumb', src: item.imagePath, alt: '' }),
    element('div', {},
      link(item.productName, '/product.html?id=' + item.productId),
      element('p', {}, money(item.unitPrice) + ' each'),
      item.purchasable ? '' : element('p', { class: 'muted' }, 'Requested quantity unavailable')),
    element('label', { class: 'quantity' }, 'Quantity', quantity),
    element('span', { class: 'amount' }, money(item.lineTotal)), element('div', { class: 'actions' }, update, remove));
}

function renderCart(data, load) {
  updateCartCount(data.itemCount);
  cart.setAttribute('aria-busy', 'false');
  if (!data.items.length) {
    cart.replaceChildren(element('p', {}, 'Your cart is empty.'), element('div', {}, link('Browse products', '/index.html#catalog', 'button')));
    return;
  }
  const clear = button('Clear cart', async () => {
    await api('/api/cart', { method: 'DELETE' });
    await load();
    notice('Cart cleared.');
  });
  const checkout = data.items.every(item => item.purchasable)
    ? link('Checkout', '/checkout.html', 'button')
    : element('span', { class: 'muted' }, 'Update or remove unavailable items to check out.');
  cart.replaceChildren(...data.items.map(item => cartRow(item, load)),
    element('div', { class: 'line panel' }, clear,
      element('span', { class: 'amount' }, 'Total ' + money(data.total)), checkout));
}

async function startCheckout(user) {
  const storageKey = 'minishop-checkout-' + user.id;
  const form = $('#checkout-form');
  const submit = form.querySelector('button');
  const address = form.elements.shippingAddress;
  const summary = $('#summary');
  let attempt = JSON.parse(sessionStorage.getItem(storageKey) ?? 'null');
  if (attempt) address.value = attempt.address;
  const data = await api('/api/cart');
  summary.setAttribute('aria-busy', 'false');
  for (const item of data.items) {
    summary.append(element('p', {}, item.productName + ' × ' + item.quantity + ' · ' + money(item.lineTotal)));
  }
  summary.append(element('p', { class: 'amount' }, 'Total ' + money(data.total)));
  if (!data.items.length && !attempt) {
    summary.append(element('p', {}, 'Your cart is empty.'), link('Browse products', '/index.html#catalog'));
    return;
  }
  if (attempt) summary.append(element('p', { class: 'muted' }, 'You can retry your saved checkout attempt.'));
  submit.disabled = false;
  form.addEventListener('submit', event => {
    event.preventDefault();
    perform(submit, async () => {
      const shippingAddress = address.value.trim();
      if (attempt?.address !== shippingAddress) {
        attempt = { address: shippingAddress, key: crypto.randomUUID() };
        sessionStorage.setItem(storageKey, JSON.stringify(attempt));
      }
      const order = await api('/api/orders', { method: 'POST', body: { shippingAddress, checkoutKey: attempt.key } });
      sessionStorage.removeItem(storageKey);
      location.assign('/orders.html?placed=' + order.id);
    });
  });
}

perform(null, async () => {
  const user = await requireRole('CUSTOMER');
  if (!user) return;
  if (cart) {
    const load = async () => renderCart(await api('/api/cart'), load);
    try {
      await load();
    } finally {
      cart.setAttribute('aria-busy', 'false');
    }
  } else {
    try {
      await startCheckout(user);
    } finally {
      $('#summary').setAttribute('aria-busy', 'false');
    }
  }
});
