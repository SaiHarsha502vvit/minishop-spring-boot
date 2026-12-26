import { $, api, button, element, money, notice, perform, renderPage, requireRole } from './common.js';
import { orderCard, statusLabel } from './orders.js';

const productForm = $('#product-form');
const categoryForm = $('#category-form');
let editing;
let productPage = 0;
let orderStatus = '';
let orderRequest = 0;

const nextStatuses = { PLACED: ['CONFIRMED', 'CANCELLED'], CONFIRMED: ['SHIPPED', 'CANCELLED'], SHIPPED: ['DELIVERED'] };
const actionLabels = { CONFIRMED: 'Confirm order', SHIPPED: 'Mark shipped', DELIVERED: 'Mark delivered', CANCELLED: 'Cancel order' };

function edit(product) {
  editing = product;
  productForm.reset();
  const images = productForm.elements.imagePath;
  images.querySelector('[data-current-photo]')?.remove();
  $('#product-mode').textContent = product ? 'Edit ' + product.name : 'Add a product';
  if (!product) return;
  if (!Array.from(images.options).some(option => option.value === product.imagePath)) {
    images.append(element('option', { value: product.imagePath, 'data-current-photo': '' }, 'Current product photo'));
  }
  for (const field of ['name', 'description', 'price', 'stockQuantity', 'imagePath']) {
    productForm.elements[field].value = product[field];
  }
  productForm.elements.categoryId.value = product.category.id;
  productForm.elements.active.checked = product.active;
  productForm.elements.name.focus();
}

async function loadProducts(page) {
  const result = await api('/api/admin/products?page=' + page);
  productPage = result.page;
  $('#admin-products').replaceChildren(...(result.items.length ? result.items.map(product => {
    const editButton = button('Edit', () => edit(product));
    const deactivate = product.active ? button('Deactivate', async () => {
      await api('/api/admin/products/' + product.id + '?version=' + product.version, { method: 'DELETE' });
      if (editing?.id === product.id) edit(null);
      await loadProducts(page);
      notice(product.name + ' deactivated.');
    }) : '';
    return element('article', { class: 'panel line' },
      element('div', {}, element('h3', {}, product.name),
        element('p', {}, money(product.price) + ' · ' + product.stockQuantity + ' in stock · ' + (product.active ? 'Active' : 'Inactive'))),
      element('div', { class: 'actions' }, editButton, deactivate));
  }) : ['No products yet.']));
  renderPage($('#product-pagination'), result, loadProducts);
}

async function loadCategories() {
  const categories = await api('/api/categories');
  const select = productForm.elements.categoryId;
  const current = select.value;
  select.replaceChildren(...categories.map(category => element('option', { value: category.id }, category.name)));
  if (categories.some(category => String(category.id) === current)) select.value = current;
  const rows = categories.map(category => {
    const name = element('input', { value: category.name, maxlength: 80, required: '' });
    const save = button('Rename', async () => {
      if (!name.reportValidity()) return;
      await api('/api/admin/categories/' + category.id, { method: 'PUT', body: { name: name.value } });
      await loadCategories();
      await loadProducts(productPage);
      notice('Category renamed.');
    });
    const remove = button('Delete', async () => {
      await api('/api/admin/categories/' + category.id, { method: 'DELETE' });
      await loadCategories();
      notice('Category deleted.');
    });
    return element('div', { class: 'panel line' }, element('label', {}, 'Category name', name),
      element('div', { class: 'actions' }, save, remove));
  });
  $('#admin-categories').replaceChildren(...(rows.length ? rows : ['No categories yet.']));
}

function showStatusFilters(statuses) {
  const total = statuses.reduce((sum, status) => sum + status.count, 0);
  const filters = [{ status: '', count: total }, ...statuses];
  $('#fulfillment-statuses').replaceChildren(...filters.map(filter => {
    const label = filter.status ? statusLabel[filter.status] : 'All orders';
    const selected = filter.status === orderStatus;
    const option = button(label, async () => {
      orderStatus = filter.status;
      await loadOrders(0, true);
    });
    option.classList.add('fulfillment-filter');
    option.dataset.orderStatus = filter.status;
    option.setAttribute('aria-pressed', String(selected));
    option.replaceChildren(element('span', {}, label), element('strong', {}, String(filter.count)));
    return option;
  }));
}

async function loadOrders(page, focusFilter = false) {
  const currentRequest = ++orderRequest;
  const target = $('#admin-orders');
  const params = new URLSearchParams({ page });
  if (orderStatus) params.set('status', orderStatus);
  target.setAttribute('aria-busy', 'true');
  try {
    const [result, dashboard] = await Promise.all([
      api('/api/admin/orders?' + params), api('/api/admin/fulfillment')
    ]);
    if (currentRequest !== orderRequest) return;
    if (page > 0 && !result.items.length) {
      await loadOrders(Math.max(0, result.totalPages - 1), focusFilter);
      return;
    }
    showStatusFilters(dashboard.statuses);
    if (focusFilter) $('[data-order-status="' + orderStatus + '"]').focus();
    const queue = orderStatus in nextStatuses ? ' · Oldest first' : '';
    $('#queue-summary').textContent = result.totalElements + (result.totalElements === 1 ? ' order' : ' orders') + queue;
    target.replaceChildren(...(result.items.length ? result.items.map(order => {
      const buttons = (nextStatuses[order.status] ?? []).map(status => button(actionLabels[status], async () => {
        try {
          await api('/api/admin/orders/' + order.id + '/status', {
            method: 'PATCH', body: { status, version: order.version }
          });
        } catch (error) {
          if (error.status === 409) await loadOrders(page);
          throw error;
        }
        await Promise.all([loadOrders(page), loadProducts(productPage)]);
        notice('Order #' + order.id + ' marked ' + statusLabel[status].toLowerCase() + '.');
      }, status === 'CANCELLED'));
      return orderCard(order, buttons.length ? element('div', { class: 'actions' }, ...buttons) : null);
    }) : [element('div', { class: 'panel' }, 'No orders in this view.')]));
    renderPage($('#order-pagination'), result, loadOrders);
  } catch (error) {
    if (currentRequest === orderRequest) throw error;
  } finally {
    if (currentRequest === orderRequest) target.setAttribute('aria-busy', 'false');
  }
}

productForm.addEventListener('submit', event => {
  event.preventDefault();
  perform(productForm.querySelector('button'), async () => {
    const values = new FormData(productForm);
    const body = {
      ...Object.fromEntries(values), categoryId: Number(values.get('categoryId')),
      stockQuantity: Number(values.get('stockQuantity')), active: productForm.elements.active.checked,
      version: editing?.version
    };
    const path = '/api/admin/products' + (editing ? '/' + editing.id : '');
    const product = await api(path, { method: editing ? 'PUT' : 'POST', body });
    edit(null);
    await loadProducts(productPage);
    notice(product.name + ' saved.');
  });
});
$('#product-reset').addEventListener('click', () => edit(null));

categoryForm.addEventListener('submit', event => {
  event.preventDefault();
  perform(categoryForm.querySelector('button'), async () => {
    await api('/api/admin/categories', { method: 'POST', body: Object.fromEntries(new FormData(categoryForm)) });
    categoryForm.reset();
    await loadCategories();
    notice('Category added.');
  });
});

perform(null, async () => {
  if (!(await requireRole('ADMIN'))) return;
  $('#admin').hidden = false;
  await Promise.all([loadCategories(), loadProducts(0), loadOrders(0)]);
});
