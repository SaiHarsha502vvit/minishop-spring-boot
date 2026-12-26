import { $, api, button, element, identity, link, money, notice, perform, renderPage, updateCartCount } from './common.js';

const filters = $('#filters');
const catalog = $('#results');
const product = $('#product');

function card(item) {
  const href = '/product.html?id=' + item.id;
  const image = element('img', { src: item.imagePath, alt: '', loading: 'lazy', width: 440, height: 300 });
  return element('article', { class: 'card' },
    element('a', { href, 'aria-label': item.name }, image),
    element('div', {}, element('p', { class: 'eyebrow' }, item.category.name),
      element('h3', {}, link(item.name, href)),
      element('p', { class: 'amount' }, money(item.price)),
      element('p', { class: 'muted' }, item.stockQuantity ? 'In stock' : 'Out of stock')));
}

async function loadCatalog(page) {
  catalog.setAttribute('aria-busy', 'true');
  if (!catalog.childElementCount) catalog.textContent = 'Loading products…';
  try {
    const params = new URLSearchParams(new FormData(filters));
    if (!params.get('categoryId')) params.delete('categoryId');
    params.set('page', page);
    params.set('size', '8');
    const result = await api('/api/products?' + params);
    catalog.replaceChildren(...(result.items.length ? result.items.map(card) : ['No products match your filters.']));
    renderPage($('#pagination'), result, loadCatalog);
  } finally {
    catalog.setAttribute('aria-busy', 'false');
  }
}

async function showProduct() {
  const id = new URLSearchParams(location.search).get('id');
  if (!id || !/^\d+$/.test(id)) {
    product.removeAttribute('aria-busy');
    throw new Error('Choose a product from the catalog.');
  }
  product.textContent = 'Loading product…';
  try {
    const item = await api('/api/products/' + id);
    const user = await identity;
    const details = element('div', { class: 'stack' },
      element('p', { class: 'eyebrow' }, item.category.name),
      element('h1', {}, item.name), element('p', {}, item.description),
      element('p', { class: 'amount' }, money(item.price)),
      element('p', {}, item.stockQuantity ? item.stockQuantity + ' available' : 'Out of stock'));
    if (item.stockQuantity && user?.role === 'CUSTOMER') {
      const quantity = element('input', { type: 'number', min: 1, max: item.stockQuantity, value: 1, required: '' });
      const add = button('Add to cart', async () => {
        if (!quantity.reportValidity()) return;
        const cart = await api('/api/cart/items', { method: 'POST', body: { productId: item.id, quantity: quantity.valueAsNumber } });
        updateCartCount(cart.itemCount);
        notice(item.name + ' added to your cart.');
      }, false);
      details.append(element('div', { class: 'actions' }, element('label', { class: 'quantity' }, 'Quantity', quantity), add));
    } else if (item.stockQuantity && !user) {
      details.append(link('Sign in to add to cart', '/login.html', 'button'));
    }
    product.replaceChildren(element('img', { src: item.imagePath, alt: '', width: 440, height: 300 }), details);
  } catch (error) {
    product.replaceChildren();
    throw error;
  } finally {
    product.setAttribute('aria-busy', 'false');
  }
}

if (catalog) {
  filters.addEventListener('submit', event => {
    event.preventDefault();
    perform(filters.querySelector('button'), () => loadCatalog(0));
  });
  perform(null, async () => {
    const categories = await api('/api/categories');
    filters.elements.categoryId.append(...categories.map(category => element('option', { value: category.id }, category.name)));
    await loadCatalog(0);
  });
} else {
  perform(null, showProduct);
}
