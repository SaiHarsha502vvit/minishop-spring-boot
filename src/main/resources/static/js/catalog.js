import { $, api, button, element, identity, link, money, notice, perform, renderPage, updateCartCount } from './common.js';

const filters = $('#filters');
const catalog = $('#results');
const product = $('#product');
const pageSize = 12;
let catalogRequest = 0;

function availability(item) {
  const label = !item.stockQuantity ? 'Out of stock'
    : item.stockQuantity <= 4 ? 'Only ' + item.stockQuantity + ' left' : 'In stock';
  const status = !item.stockQuantity ? 'sold-out' : item.stockQuantity <= 4 ? 'low-stock' : 'in-stock';
  return element('span', { class: 'availability ' + status }, label);
}

async function addProduct(item, quantity) {
  const cart = await api('/api/cart/items', { method: 'POST', body: { productId: item.id, quantity } });
  updateCartCount(cart.itemCount);
  notice(item.name + ' added to your cart.');
}

function productUrl(item, browse) {
  const params = new URLSearchParams({ id: item.id });
  if (browse) params.set('browse', browse);
  return '/product.html?' + params;
}

function card(item, user, browse) {
  const href = productUrl(item, browse);
  const image = element('img', { src: item.imagePath, alt: '', loading: 'lazy', decoding: 'async', width: 480, height: 480 });
  const add = item.stockQuantity && user?.role === 'CUSTOMER'
    ? button('Add to cart', async () => {
      await addProduct(item, 1);
      add.textContent = 'Add another';
      add.setAttribute('aria-label', 'Add another ' + item.name + ' to cart');
    })
    : null;
  if (add) add.setAttribute('aria-label', 'Add ' + item.name + ' to cart');
  return element('article', { class: 'card product-card' },
    element('a', { href, class: 'card-media', tabindex: -1, 'aria-hidden': true }, image),
    element('div', { class: 'card-copy' },
      element('p', { class: 'card-category' }, item.category.name),
      element('h3', {}, link(item.name, href)),
      element('div', { class: 'card-meta' }, element('span', { class: 'amount' }, money(item.price)), availability(item)),
      add ?? ''));
}

function readPage(params) {
  const value = Number(params.get('page'));
  return Number.isInteger(value) && value >= 0 && value <= 1000000 ? value : 0;
}

function setFilters(params) {
  const { q, sort, inStock } = filters.elements;
  q.value = (params.get('q') ?? '').slice(0, 200);
  const order = params.get('sort');
  sort.value = ['price', '-price', 'newest'].includes(order) ? order : 'name';
  inStock.checked = params.get('inStock') === 'true';
  const categories = Array.from(filters.querySelectorAll('[name=categoryId]'));
  const category = categories.find(choice => choice.value === params.get('categoryId')) ?? categories[0];
  category.checked = true;
}

function readFilters(page) {
  const params = new URLSearchParams(new FormData(filters));
  if (!params.get('q')?.trim()) params.delete('q');
  if (!params.get('categoryId')) params.delete('categoryId');
  if (params.get('sort') === 'name') params.delete('sort');
  if (page) params.set('page', page);
  return params;
}

function setCatalogLocation(params) {
  const query = params.size ? '?' + params : '';
  if (location.search !== query) {
    history.pushState(null, '', location.pathname + query + '#catalog');
  }
}

async function loadCatalog(page, navigate = true, focus = false) {
  const request = ++catalogRequest;
  catalog.setAttribute('aria-busy', 'true');
  if (!catalog.childElementCount) catalog.textContent = 'Loading products…';
  const params = readFilters(page);
  const query = new URLSearchParams(params);
  query.set('size', pageSize);
  try {
    const [result, user] = await Promise.all([api('/api/products?' + query), identity]);
    if (request !== catalogRequest) return;
    if (page >= result.totalPages && page > 0) {
      await loadCatalog(Math.max(0, result.totalPages - 1), true, focus);
      return;
    }
    if (navigate) setCatalogLocation(params);
    const count = result.totalElements;
    $('#result-count').textContent = count === 1 ? '1 product' : count + ' products';
    if (count) {
      catalog.replaceChildren(...result.items.map(item => card(item, user, params.toString())));
    } else {
      catalog.replaceChildren(element('div', { class: 'catalog-empty' },
        element('h3', {}, 'No products found'),
        element('p', {}, 'Try another search or clear the current filters.'),
        button('Clear filters', () => {
          setFilters(new URLSearchParams());
          return loadCatalog(0);
        })));
    }
    renderPage($('#pagination'), result, nextPage => loadCatalog(nextPage, true, true));
    if (focus) $('#catalog-title').focus();
  } catch (error) {
    if (request !== catalogRequest) return;
    if (!catalog.childElementCount) {
      catalog.replaceChildren(element('p', { class: 'catalog-empty' }, 'Products could not be loaded.'));
    }
    throw error;
  } finally {
    if (request === catalogRequest) catalog.setAttribute('aria-busy', 'false');
  }
}

async function setupCatalog() {
  const categories = await api('/api/categories');
  const options = $('#category-options');
  for (const category of categories) {
    options.append(element('label', {}, element('input', {
      type: 'radio', name: 'categoryId', value: category.id
    }), element('span', {}, category.name)));
  }
  const loadFromUrl = () => {
    const params = new URLSearchParams(location.search);
    setFilters(params);
    return loadCatalog(readPage(params), false);
  };
  filters.addEventListener('submit', event => {
    event.preventDefault();
    perform(filters.querySelector('button'), () => loadCatalog(0));
  });
  filters.addEventListener('change', event => {
    if (event.target.name !== 'q') perform(null, () => loadCatalog(0));
  });
  window.addEventListener('popstate', () => perform(null, loadFromUrl));
  await loadFromUrl();
}

async function showProduct() {
  const params = new URLSearchParams(location.search);
  const id = params.get('id');
  if (!id || !/^\d+$/.test(id)) {
    product.removeAttribute('aria-busy');
    throw new Error('Choose a product from the catalog.');
  }
  const browse = new URLSearchParams(params.get('browse') ?? '');
  const categoryState = browse.size ? '?' + browse : '';
  $('#back-to-catalog').href = '/index.html' + categoryState + '#catalog';
  product.textContent = 'Loading product…';
  let item;
  let user;
  try {
    [item, user] = await Promise.all([api('/api/products/' + id), identity]);
    const category = '/index.html?categoryId=' + item.category.id + '#catalog';
    const details = element('div', { class: 'product-copy stack' },
      link(item.category.name, category, 'card-category'),
      element('h1', {}, item.name),
      element('p', { class: 'product-price amount' }, money(item.price)),
      element('div', {}, availability(item)),
      element('p', { class: 'product-description' }, item.description));
    if (item.stockQuantity && user?.role === 'CUSTOMER') {
      const quantity = element('input', { type: 'number', min: 1, max: item.stockQuantity, value: 1, required: '' });
      const add = button('Add to cart', async () => {
        if (quantity.reportValidity()) await addProduct(item, quantity.valueAsNumber);
      }, false);
      details.append(element('div', { class: 'purchase-actions' }, element('label', {}, 'Quantity', quantity), add));
    } else if (!user) {
      const text = item.stockQuantity ? 'Sign in to add to cart' : 'Sign in to get a restock alert';
      details.append(element('div', {}, link(text, '/login.html?product=' + item.id, 'button')));
    } else if (!item.stockQuantity && user.role === 'CUSTOMER') {
      const watch = element('div', { class: 'actions' });
      details.append(watch);
      loadProductWatch(item.id, watch).catch(error => {
        watch.replaceChildren(element('p', { class: 'muted' }, error.message));
      });
    }
    if (item.stockQuantity) details.append(element('p', { class: 'delivery-note' }, 'Cash on delivery'));
    product.replaceChildren(element('img', {
      src: item.imagePath, alt: item.name, width: 480, height: 480
    }), details);
  } catch (error) {
    product.replaceChildren();
    throw error;
  } finally {
    product.setAttribute('aria-busy', 'false');
  }
  try {
    const related = await api('/api/products?size=5&categoryId=' + item.category.id);
    const suggestions = related.items.filter(candidate => candidate.id !== item.id).slice(0, 4);
    if (suggestions.length) {
      $('#related-results').replaceChildren(...suggestions.map(candidate => card(candidate, user, browse.toString())));
      $('#related-products').hidden = false;
    }
  } catch {
    // Product details and purchasing remain available if recommendations fail.
  }
}

async function loadProductWatch(productId, target) {
  const url = '/api/watchlist/' + productId;
  const showWatching = () => target.replaceChildren(element('span', {}, 'Watching for restock'),
    link('View watchlist', '/watchlist.html'));
  try {
    await api(url);
    showWatching();
  } catch (error) {
    if (error.status !== 404) throw error;
    target.replaceChildren(button('Notify me when in stock', async () => {
      await api(url, { method: 'PUT' });
      showWatching();
      notice('You’ll see a restock alert in your watchlist.');
    }, false));
  }
}

perform(null, catalog ? setupCatalog : showProduct);
