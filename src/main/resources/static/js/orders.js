import { $, api, button, date, element, link, money, notice, perform, renderPage, requireRole, updateCartCount } from './common.js';

export const statusLabel = {
  PLACED: 'Placed', CONFIRMED: 'Confirmed', SHIPPED: 'Shipped', DELIVERED: 'Delivered', CANCELLED: 'Cancelled'
};

function timeline(order) {
  return element('div', { class: 'order-timeline' },
    element('h4', {}, 'Order timeline'),
    element('ol', {}, ...order.timeline.map(entry => element('li', {},
      element('strong', {}, statusLabel[entry.status]),
      element('span', { class: 'muted' }, (entry.actor === 'CUSTOMER' ? 'Customer' : 'Shop team') + ' · '),
      element('time', { datetime: entry.occurredAt }, date(entry.occurredAt))))),
    order.timeline.at(-1)?.status === order.status ? '' :
      element('p', { class: 'muted' }, 'Some updates happened before the timeline was available.'));
}

export function orderCard(order, action) {
  return element('article', { class: 'panel stack order-card', id: 'order-' + order.id },
    element('div', { class: 'line' }, element('h3', {}, 'Order #' + order.id),
      element('span', { class: 'amount' }, money(order.totalAmount))),
    element('div', { class: 'line' }, element('p', { class: 'muted' }, date(order.createdAt)),
      element('span', { class: 'status-tag status-' + order.status.toLowerCase() }, statusLabel[order.status])),
    element('details', {}, element('summary', {}, 'Order details'),
      element('ul', { class: 'order-items' }, ...order.items.map(item =>
        element('li', {}, item.productName + ' × ' + item.quantity + ' · ' + money(item.unitPrice) + ' each'))),
      element('p', { class: 'order-address' }, order.shippingAddress),
      element('p', {}, 'Cash on delivery'), timeline(order)),
    action ?? '');
}

function reorderActions(order, cancel) {
  const details = element('div', { class: 'reorder-result', 'aria-live': 'polite' });
  const buy = button('Buy again', async () => {
    const result = await api('/api/orders/' + order.id + '/reorder', { method: 'POST' });
    updateCartCount(result.cart.itemCount);
    const lines = result.lines.map(line => {
      const available = {
        ADDED: 'Added ' + line.addedQuantity,
        PARTIAL: 'Added ' + line.addedQuantity + ' · limited stock',
        ALREADY_IN_CART: 'Already in cart',
        UNAVAILABLE: 'Unavailable to add'
      }[line.outcome];
      const price = line.currentUnitPrice !== null && line.originalUnitPrice !== line.currentUnitPrice
        ? ' · Price changed from ' + money(line.originalUnitPrice) + ' to ' + money(line.currentUnitPrice) : '';
      return element('li', {}, element('strong', {}, line.productName), ' · ' + available + price);
    });
    details.replaceChildren(element('h4', {}, 'Buy again summary'), element('ul', {}, ...lines),
      link('View cart', '/cart.html'));
  }, false);
  return element('div', { class: 'stack' }, element('div', { class: 'actions' }, buy, cancel ?? ''), details);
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
        return orderCard(order, reorderActions(order, cancel));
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
