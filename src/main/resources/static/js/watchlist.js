import { $, api, button, date, element, link, notice, perform, requireRole } from './common.js';

const target = $('#watchlist');

function card(watch) {
  const path = '/api/watchlist/' + watch.productId;
  const name = watch.active ? link(watch.productName, '/product.html?id=' + watch.productId) : watch.productName;
  const availability = !watch.active ? 'Unavailable' : watch.stockQuantity ? 'In stock' : 'Sold out';
  const acknowledge = watch.unread ? button('Mark as read', async () => {
    await api(path + '/read', { method: 'PATCH', body: { notifiedAt: watch.notifiedAt } });
    await load();
  }) : '';
  const remove = button('Stop watching', async () => {
    await api(path, { method: 'DELETE' });
    await load();
    notice('Stopped watching ' + watch.productName + '.');
  });
  const alert = watch.notifiedAt
    ? element('p', { class: watch.unread ? 'restock-unread' : 'muted' },
      (watch.unread ? 'New alert · ' : '') + 'Restocked ' + date(watch.notifiedAt))
    : element('p', { class: 'muted' }, 'Watching for restock');
  return element('article', { class: 'panel watch-card' },
    element('img', { class: 'thumb', src: watch.imagePath, alt: '', width: 72, height: 72 }),
    element('div', { class: 'stack' }, element('h3', {}, name),
      element('p', { class: 'muted' }, availability), alert),
    element('div', { class: 'actions' }, acknowledge, remove));
}

async function load() {
  target.setAttribute('aria-busy', 'true');
  try {
    const watches = await api('/api/watchlist');
    target.replaceChildren(...(watches.length ? watches.map(card) :
      [element('div', { class: 'panel stack' }, element('p', {}, 'You’re not watching any products yet.'),
        element('div', {}, link('Browse products', '/index.html#catalog', 'button')))]));
  } finally {
    target.setAttribute('aria-busy', 'false');
  }
}

perform(null, async () => {
  if (await requireRole('CUSTOMER')) await load();
});
