// Shared helpers used by every page: talking to the API, login token, small DOM helpers.

const API = '/api';
const CURRENCY = 'INR'; // change to 'USD', 'EUR', ... to change how money is shown
const TOKEN_KEY = 'spendwise_token';
const NAME_KEY = 'spendwise_name';

// ---------- login state (stored in the browser's localStorage) ----------
function saveLogin(data) {
  localStorage.setItem(TOKEN_KEY, data.token);
  localStorage.setItem(NAME_KEY, data.name);
}
function clearLogin() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(NAME_KEY);
}
function isLoggedIn() {
  return !!localStorage.getItem(TOKEN_KEY);
}
function requireLogin() {
  if (!isLoggedIn()) {
    window.location.replace('login.html');
  }
}

// ---------- calling the REST API ----------
class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

/** Sends a request with the JWT. Returns the parsed JSON (or null for 204 No Content). */
async function api(path, { method = 'GET', body } = {}) {
  const headers = {};
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) headers['Authorization'] = 'Bearer ' + token;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const response = await fetch(API + path, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  // Token missing/expired: go back to login (but not for the login/register calls themselves)
  if (response.status === 401 && !path.startsWith('/auth/')) {
    clearLogin();
    window.location.replace('login.html');
    throw new ApiError('Session expired, please log in again', 401);
  }
  if (!response.ok) {
    throw new ApiError(await errorMessage(response), response.status);
  }
  if (response.status === 204) return null;
  return response.json();
}

/** Turns our JSON error body into one readable sentence. */
async function errorMessage(response) {
  try {
    const error = await response.json();
    if (error.fieldErrors) {
      return Object.values(error.fieldErrors).join('. ');
    }
    return error.message || 'Request failed';
  } catch (e) {
    return 'Request failed (' + response.status + ')';
  }
}

/** Downloads a file (CSV/PDF). A normal link cannot send the JWT header, so we use fetch + Blob. */
async function downloadFile(path, filename) {
  const response = await fetch(API + path, {
    headers: { Authorization: 'Bearer ' + localStorage.getItem(TOKEN_KEY) },
  });
  if (!response.ok) {
    throw new ApiError(await errorMessage(response), response.status);
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

// ---------- formatting ----------
const moneyFormat = new Intl.NumberFormat(undefined, { style: 'currency', currency: CURRENCY });
function money(value) {
  return moneyFormat.format(Number(value));
}

/** Today as yyyy-MM-dd in the user's own time zone (toISOString would use UTC). */
function todayISO() {
  const d = new Date();
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
}
/** Current month as yyyy-MM (the format of <input type="month"> and of our API). */
function currentMonth() {
  return todayISO().slice(0, 7);
}

// ---------- tiny DOM helpers ----------
function $(selector) {
  return document.querySelector(selector);
}

/**
 * Creates an element safely: text is added with textContent, never as HTML,
 * so a note like "<script>..." typed by a user can never run (prevents XSS).
 * Example: h('td', { class: 'num' }, '12.50')
 */
function h(tag, attrs = {}, ...children) {
  const element = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (key.startsWith('on')) element.addEventListener(key.slice(2), value);
    else if (value !== false && value !== null && value !== undefined) element.setAttribute(key, value);
  }
  for (const child of children.flat()) {
    element.append(child instanceof Node ? child : document.createTextNode(child ?? ''));
  }
  return element;
}

function showMessage(selector, text, type = 'error') {
  const box = $(selector);
  box.textContent = text;
  box.className = 'message ' + type;
  box.classList.toggle('hidden', !text);
}
function clearMessage(selector) {
  showMessage(selector, '', 'error');
}

// ---------- shared navigation bar ----------
function renderNav(active) {
  const links = [
    ['dashboard', 'Dashboard', 'dashboard.html'],
    ['transactions', 'Transactions', 'transactions.html'],
    ['budgets', 'Budgets', 'budgets.html'],
  ];
  const nav = $('#nav');
  nav.className = 'nav';
  nav.append(h('a', { class: 'brand', href: 'dashboard.html' }, 'SpendWise'));
  for (const [key, label, href] of links) {
    nav.append(h('a', { class: 'link' + (key === active ? ' active' : ''), href }, label));
  }
  nav.append(h('span', { class: 'user' }, localStorage.getItem(NAME_KEY) || ''));
  nav.append(h('button', {
    class: 'secondary small',
    onclick: () => { clearLogin(); window.location.replace('login.html'); },
  }, 'Log out'));
}

// ---------- budget progress row (used on the dashboard and on the budgets page) ----------
/** budget = one item of GET /api/budgets/status. The bar is green (OK), orange (WARNING) or red (EXCEEDED). */
function budgetRow(budget, actions) {
  const percent = Number(budget.percentUsed);
  const remaining = Number(budget.remaining);
  const remainingText = remaining >= 0 ? money(remaining) + ' left' : money(-remaining) + ' over';
  return h('div', { class: 'budget' },
    h('div', { class: 'top' },
      h('strong', {}, budget.categoryName),
      h('span', {}, `${money(budget.spent)} of ${money(budget.amountLimit)}`)),
    h('div', { class: 'progress ' + budget.status, role: 'progressbar', 'aria-valuenow': Math.min(percent, 100), 'aria-valuemin': 0, 'aria-valuemax': 100 },
      h('span', { style: `width: ${Math.min(percent, 100)}%` })),
    h('div', { class: 'top' },
      h('span', { class: 'status-text ' + budget.status }, `${percent.toFixed(1)}% used - ${budget.status}`),
      h('span', { class: 'muted' }, remainingText),
      actions || ''));
}
