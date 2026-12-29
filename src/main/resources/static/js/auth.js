// Used by login.html and register.html (the register page has a "name" field, the login page does not).

if (isLoggedIn()) {
  window.location.replace('dashboard.html');
}

const isRegisterPage = !!$('#name');

$('#auth-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  clearMessage('#message');
  const button = $('#submit-button');
  button.disabled = true; // prevents double clicks

  const body = { email: $('#email').value.trim(), password: $('#password').value };
  if (isRegisterPage) body.name = $('#name').value.trim();

  try {
    const data = await api(isRegisterPage ? '/auth/register' : '/auth/login', { method: 'POST', body });
    saveLogin(data);
    window.location.replace('dashboard.html');
  } catch (error) {
    showMessage('#message', error.message);
    button.disabled = false;
  }
});
