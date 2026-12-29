requireLogin();
renderNav('transactions');

const PAGE_SIZE = 10;
let currentPage = 0;
let categories = [];
let editingId = null;

$('#tx-date').value = todayISO();
$('#pdf-month').value = currentMonth();

// ---------- loading data ----------
async function loadCategories() {
  categories = await api('/categories');
  fillCategorySelect($('#tx-category'), $('#tx-type').value);
  const filter = $('#f-category');
  const selected = filter.value;
  filter.replaceChildren(h('option', { value: '' }, 'All'),
    ...categories.map((c) => h('option', { value: c.id }, c.name)));
  filter.value = selected;
  showCategoryTable();
}

/** The category list only shows categories of the chosen type (Salary for income, Food for expense, ...). */
function fillCategorySelect(select, type, selectedId) {
  select.replaceChildren(...categories.filter((c) => c.type === type).map((c) => h('option', { value: c.id }, c.name)));
  if (selectedId) select.value = selectedId;
}

function filterQuery() {
  const params = new URLSearchParams({ page: currentPage, size: PAGE_SIZE });
  for (const [name, selector] of [['from', '#f-from'], ['to', '#f-to'], ['type', '#f-type'], ['categoryId', '#f-category']]) {
    if ($(selector).value) params.set(name, $(selector).value);
  }
  return params;
}

async function loadTransactions() {
  try {
    const page = await api('/transactions?' + filterQuery());
    const body = $('#tx-body');
    body.replaceChildren(...page.content.map(transactionRow));
    $('#tx-empty').classList.toggle('hidden', page.content.length > 0);
    $('#page-info').textContent = `Page ${page.totalPages === 0 ? 0 : page.page + 1} of ${page.totalPages} - ${page.totalElements} transaction(s)`;
    $('#prev-page').disabled = page.page <= 0;
    $('#next-page').disabled = page.page + 1 >= page.totalPages;
  } catch (error) {
    showMessage('#message', error.message);
  }
}

function transactionRow(tx) {
  return h('tr', {},
    h('td', {}, tx.date),
    h('td', {}, h('span', { class: 'badge ' + tx.type }, tx.type)),
    h('td', {}, tx.categoryName),
    h('td', { class: 'num' }, money(tx.amount)),
    h('td', { class: 'note' }, tx.note || ''),
    h('td', {}, h('div', { class: 'actions' },
      h('button', { class: 'secondary small', onclick: () => startEdit(tx) }, 'Edit'),
      h('button', { class: 'danger small', onclick: () => removeTransaction(tx) }, 'Delete'))));
}

// ---------- add / edit ----------
$('#tx-type').addEventListener('change', () => fillCategorySelect($('#tx-category'), $('#tx-type').value));

$('#tx-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  clearMessage('#message');
  const body = {
    amount: Number($('#tx-amount').value),
    type: $('#tx-type').value,
    categoryId: Number($('#tx-category').value),
    date: $('#tx-date').value,
    note: $('#tx-note').value.trim() || null,
  };
  try {
    if (editingId) {
      await api('/transactions/' + editingId, { method: 'PUT', body });
    } else {
      await api('/transactions', { method: 'POST', body });
    }
    showMessage('#message', editingId ? 'Transaction updated' : 'Transaction added', 'success');
    resetForm();
    loadTransactions();
  } catch (error) {
    showMessage('#message', error.message);
  }
});

function startEdit(tx) {
  editingId = tx.id;
  $('#form-title').textContent = 'Edit transaction';
  $('#tx-submit').textContent = 'Save';
  $('#tx-cancel').classList.remove('hidden');
  $('#tx-amount').value = tx.amount;
  $('#tx-type').value = tx.type;
  fillCategorySelect($('#tx-category'), tx.type, tx.categoryId);
  $('#tx-date').value = tx.date;
  $('#tx-note').value = tx.note || '';
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

function resetForm() {
  editingId = null;
  $('#tx-form').reset();
  $('#tx-date').value = todayISO();
  $('#form-title').textContent = 'Add transaction';
  $('#tx-submit').textContent = 'Add';
  $('#tx-cancel').classList.add('hidden');
  fillCategorySelect($('#tx-category'), $('#tx-type').value);
}
$('#tx-cancel').addEventListener('click', resetForm);

async function removeTransaction(tx) {
  if (!confirm(`Delete this ${tx.type.toLowerCase()} of ${money(tx.amount)}?`)) return;
  try {
    await api('/transactions/' + tx.id, { method: 'DELETE' });
    if (editingId === tx.id) resetForm();
    loadTransactions();
  } catch (error) {
    showMessage('#message', error.message);
  }
}

// ---------- filters and pagination ----------
$('#filter-form').addEventListener('submit', (event) => {
  event.preventDefault();
  currentPage = 0;
  loadTransactions();
});
$('#filter-reset').addEventListener('click', () => {
  $('#filter-form').reset();
  currentPage = 0;
  loadTransactions();
});
$('#prev-page').addEventListener('click', () => { currentPage--; loadTransactions(); });
$('#next-page').addEventListener('click', () => { currentPage++; loadTransactions(); });

// ---------- exports ----------
$('#csv-button').addEventListener('click', async () => {
  const params = new URLSearchParams();
  if ($('#f-from').value) params.set('from', $('#f-from').value);
  if ($('#f-to').value) params.set('to', $('#f-to').value);
  try {
    await downloadFile('/export/csv?' + params, 'transactions.csv');
  } catch (error) {
    showMessage('#message', error.message);
  }
});
$('#pdf-button').addEventListener('click', async () => {
  const month = $('#pdf-month').value || currentMonth();
  try {
    await downloadFile('/export/pdf?month=' + month, `spendwise-report-${month}.pdf`);
  } catch (error) {
    showMessage('#message', error.message);
  }
});

// ---------- category management ----------
function showCategoryTable() {
  $('#cat-body').replaceChildren(...categories.map((c) => h('tr', {},
    h('td', {}, c.name),
    h('td', {}, h('span', { class: 'badge ' + c.type }, c.type)),
    h('td', {}, h('div', { class: 'actions' },
      h('button', { class: 'secondary small', onclick: () => renameCategory(c) }, 'Rename'),
      h('button', { class: 'danger small', onclick: () => removeCategory(c) }, 'Delete'))))));
}

$('#cat-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  clearMessage('#message');
  try {
    await api('/categories', { method: 'POST', body: { name: $('#cat-name').value.trim(), type: $('#cat-type').value } });
    $('#cat-form').reset();
    await loadCategories();
  } catch (error) {
    showMessage('#message', error.message);
  }
});

async function renameCategory(category) {
  const name = prompt('New name for "' + category.name + '"', category.name);
  if (!name || !name.trim()) return;
  try {
    await api('/categories/' + category.id, { method: 'PUT', body: { name: name.trim(), type: category.type } });
    await loadCategories();
    loadTransactions();
  } catch (error) {
    showMessage('#message', error.message);
  }
}

async function removeCategory(category) {
  if (!confirm('Delete category "' + category.name + '"?')) return;
  try {
    await api('/categories/' + category.id, { method: 'DELETE' });
    await loadCategories();
  } catch (error) {
    showMessage('#message', error.message); // e.g. "Category is used by transactions or budgets"
  }
}

loadCategories().then(loadTransactions).catch((error) => showMessage('#message', error.message));
