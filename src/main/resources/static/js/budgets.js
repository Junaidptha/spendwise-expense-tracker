requireLogin();
renderNav('budgets');

let editingId = null;

$('#month').value = currentMonth();
$('#b-month').value = currentMonth();
$('#month').addEventListener('change', () => {
  $('#b-month').value = $('#month').value || currentMonth();
  loadBudgets();
});

async function loadCategories() {
  const categories = await api('/categories');
  // Budgets only make sense for money going out, so only EXPENSE categories are offered
  $('#b-category').replaceChildren(...categories.filter((c) => c.type === 'EXPENSE')
    .map((c) => h('option', { value: c.id }, c.name)));
}

async function loadBudgets() {
  clearMessage('#message');
  const month = $('#month').value || currentMonth();
  try {
    const [budgets, alerts] = await Promise.all([api(`/budgets/status?month=${month}`), api('/alerts')]);
    const list = $('#budget-list');
    list.replaceChildren(...budgets.map((budget) => budgetRow(budget, h('span', { class: 'actions' },
      h('button', { class: 'secondary small', onclick: () => startEdit(budget) }, 'Edit'),
      h('button', { class: 'danger small', onclick: () => removeBudget(budget) }, 'Delete')))));
    $('#budget-empty').classList.toggle('hidden', budgets.length > 0);
    showAlerts(alerts);
  } catch (error) {
    showMessage('#message', error.message);
  }
}

function showAlerts(alerts) {
  $('#alert-list').replaceChildren(...alerts.map((alert) => h('div', { class: 'alert-item ' + alert.level },
    h('span', { style: alert.read ? 'opacity: .6' : '' }, alert.message),
    alert.read ? h('span', { class: 'muted' }, 'read')
      : h('button', { class: 'secondary small', onclick: () => markRead(alert.id) }, 'Mark read'))));
  $('#alert-empty').classList.toggle('hidden', alerts.length > 0);
}

async function markRead(id) {
  try {
    await api(`/alerts/${id}/read`, { method: 'PATCH' });
    loadBudgets();
  } catch (error) {
    showMessage('#message', error.message);
  }
}

$('#budget-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  clearMessage('#message');
  const body = {
    categoryId: Number($('#b-category').value),
    month: $('#b-month').value,
    amountLimit: Number($('#b-limit').value),
  };
  try {
    if (editingId) {
      await api('/budgets/' + editingId, { method: 'PUT', body });
    } else {
      await api('/budgets', { method: 'POST', body });
    }
    showMessage('#message', editingId ? 'Budget updated' : 'Budget added', 'success');
    $('#month').value = body.month; // show the month we just changed
    resetForm();
    loadBudgets();
  } catch (error) {
    showMessage('#message', error.message);
  }
});

function startEdit(budget) {
  editingId = budget.budgetId;
  $('#form-title').textContent = 'Edit budget';
  $('#b-submit').textContent = 'Save';
  $('#b-cancel').classList.remove('hidden');
  $('#b-category').value = budget.categoryId;
  $('#b-month').value = budget.month;
  $('#b-limit').value = budget.amountLimit;
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

function resetForm() {
  editingId = null;
  $('#budget-form').reset();
  $('#b-month').value = $('#month').value || currentMonth();
  $('#form-title').textContent = 'Add budget';
  $('#b-submit').textContent = 'Add';
  $('#b-cancel').classList.add('hidden');
}
$('#b-cancel').addEventListener('click', resetForm);

async function removeBudget(budget) {
  if (!confirm(`Delete the ${budget.categoryName} budget for ${budget.month}?`)) return;
  try {
    await api('/budgets/' + budget.budgetId, { method: 'DELETE' });
    if (editingId === budget.budgetId) resetForm();
    loadBudgets();
  } catch (error) {
    showMessage('#message', error.message);
  }
}

loadCategories().then(loadBudgets).catch((error) => showMessage('#message', error.message));
