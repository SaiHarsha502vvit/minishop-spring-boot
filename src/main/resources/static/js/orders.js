import { $, api, button, date, element, money, notice, perform, renderPage, requireRole } from './common.js';

export function orderCard(order, action) {
  return element('article', { class: 'panel stack' },
    element('div', { class: 'line' }, element('h3', {}, 'Order #' + order.id),
      element('span', { class: 'amount' }, money(order.totalAmount))),
    element('p', {}, date(order.createdAt) + ' · ' + order.status),
    element('details', {}, element('summary', {}, 'Order details'),
      element('ul', { class: 'order-items' }, ...order.items.map(item =>
        element('li', {}, item.productName + ' × ' + item.quantity + ' · ' + money(item.unitPrice) + ' each'))),
      element('p', { class: 'order-address' }, order.shippingAddress),
      element('p', {}, 'Cash on delivery')),
    action ?? '');
}

export async function startOrders() {
  const target = $('#orders');
  const user = await requireRole('CUSTOMER');
  if (!user) return;
  const placed = new URLSearchParams(location.search).get('placed');
  const load = async page => {
    target.setAttribute('aria-busy', 'true');
    try {
      const result = await api('/api/orders?page=' + page);
      const cards = result.items.map(order => {
        const canCancel = ['PLACED', 'CONFIRMED'].includes(order.status);
        const cancel = canCancel ? button('Cancel order', async () => {
          await api('/api/orders/' + order.id + '/cancel', { method: 'POST' });
          await load(page);
          notice('Order #' + order.id + ' cancelled.');
        }) : null;
        return orderCard(order, cancel ? element('div', {}, cancel) : null);
      });
      target.replaceChildren(...(cards.length ? cards : ['You have no orders yet.']));
      renderPage($('#pagination'), result, load);
    } finally {
      target.setAttribute('aria-busy', 'false');
    }
  };
  await load(0);
  if (placed && /^\d+$/.test(placed)) {
    await api('/api/orders/' + placed);
    notice('Order #' + placed + ' placed. Pay when it arrives.');
  }
}

if (document.body.dataset.page === 'orders') perform(null, startOrders);
