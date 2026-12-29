// Home page: send logged-in users to the dashboard, everybody else to login.
window.location.replace(isLoggedIn() ? 'dashboard.html' : 'login.html');
