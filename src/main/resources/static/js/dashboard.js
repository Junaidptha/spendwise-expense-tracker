requireLogin();
renderNav('dashboard');

const COLORS = ['#4f46e5', '#16a34a', '#f59e0b', '#dc2626', '#0ea5e9', '#a855f7', '#14b8a6', '#f97316', '#64748b'];
let pieChart = null;
let barChart = null;

$('#month').value = currentMonth();
$('#month').addEventListener('change', loadDashboard);
$('#csv-button').addEventListener('click', () => exportFile(() => {
  const month = selectedMonth();
  const lastDay = new Date(Number(month.slice(0, 4)), Number(month.slice(5, 7)), 0).getDate();
  return downloadFile(`/export/csv?from=${month}-01&to=${month}-${String(lastDay).padStart(2, '0')}`, `transactions-${month}.csv`);
}));
$('#pdf-button').addEventListener('click', () => exportFile(() => {
  const month = selectedMonth();
  return downloadFile(`/export/pdf?month=${month}`, `spendwise-report-${month}.pdf`);
}));

function selectedMonth() {
  return $('#month').value || currentMonth();
}

async function exportFile(action) {
  clearMessage('#message');
  try {
    await action();
  } catch (error) {
    showMessage('#message', error.message);
  }
}

async function loadDashboard() {
  clearMessage('#message');
  const month = selectedMonth();
  try {
    // Ask for everything at the same time (faster than one after another)
    const [summary, breakdown, trend, budgets, alerts] = await Promise.all([
      api(`/reports/summary?month=${month}`),
      api(`/reports/category-breakdown?month=${month}`),
      api('/reports/trend?months=6'),
      api(`/budgets/status?month=${month}`),
      api('/alerts?unreadOnly=true'),
    ]);
    showSummary(summary, alerts.length);
    drawPieChart(breakdown);
    drawBarChart(trend);
    showBudgets(budgets);
    showAlerts(alerts);
  } catch (error) {
    showMessage('#message', error.message);
  }
}

function showSummary(summary, unreadAlerts) {
  $('#income').textContent = money(summary.totalIncome);
  $('#expense').textContent = money(summary.totalExpense);
  const savings = $('#savings');
  savings.textContent = money(summary.savings);
  savings.className = 'value ' + (Number(summary.savings) >= 0 ? 'positive' : 'negative');
  $('#alert-count').textContent = unreadAlerts;
}

function drawPieChart(breakdown) {
  if (pieChart) pieChart.destroy(); // a canvas can only hold one chart at a time
  const isEmpty = breakdown.length === 0;
  $('#pie-empty').classList.toggle('hidden', !isEmpty);
  $('#pie-chart').parentElement.classList.toggle('hidden', isEmpty);
  if (isEmpty) return;
  pieChart = new Chart($('#pie-chart'), {
    type: 'pie',
    data: {
      labels: breakdown.map((item) => item.category),
      datasets: [{ data: breakdown.map((item) => Number(item.total)), backgroundColor: COLORS }],
    },
    options: {
      maintainAspectRatio: false,
      plugins: {
        legend: { position: 'bottom' },
        tooltip: { callbacks: { label: (ctx) => ` ${ctx.label}: ${money(ctx.parsed)} (${breakdown[ctx.dataIndex].percentage}%)` } },
      },
    },
  });
}

function drawBarChart(trend) {
  if (barChart) barChart.destroy();
  barChart = new Chart($('#bar-chart'), {
    type: 'bar',
    data: {
      labels: trend.map((point) => point.month),
      datasets: [
        { label: 'Income', data: trend.map((p) => Number(p.income)), backgroundColor: '#16a34a' },
        { label: 'Expense', data: trend.map((p) => Number(p.expense)), backgroundColor: '#dc2626' },
      ],
    },
    options: {
      maintainAspectRatio: false,
      scales: { y: { beginAtZero: true } },
      plugins: { tooltip: { callbacks: { label: (ctx) => ` ${ctx.dataset.label}: ${money(ctx.parsed.y)}` } } },
    },
  });
}

function showBudgets(budgets) {
  const list = $('#budget-list');
  list.replaceChildren();
  $('#budget-empty').classList.toggle('hidden', budgets.length > 0);
  for (const budget of budgets) {
    list.append(budgetRow(budget));
  }
}

function showAlerts(alerts) {
  const list = $('#alert-list');
  list.replaceChildren();
  $('#alert-empty').classList.toggle('hidden', alerts.length > 0);
  for (const alert of alerts) {
    list.append(h('div', { class: 'alert-item ' + alert.level },
      h('span', {}, alert.message),
      h('button', { class: 'secondary small', onclick: () => markRead(alert.id) }, 'Mark read')));
  }
}

async function markRead(id) {
  try {
    await api(`/alerts/${id}/read`, { method: 'PATCH' });
    loadDashboard();
  } catch (error) {
    showMessage('#message', error.message);
  }
}

loadDashboard();
