// Login and sign-up page.

function showForm(isLogin) {
  $("formLogin").classList.toggle("hidden", !isLogin);
  $("formRegister").classList.toggle("hidden", isLogin);
}

function goHome(user) {
  location.href = user.rol === "ADMIN" ? "/admin.html" : "/index.html";
}

async function login(event) {
  event.preventDefault();
  try {
    const user = await api("/api/auth/login", {
      method: "POST",
      body: { login: $("loginUser").value, parola: $("loginPass").value }
    });
    goHome(user);
  } catch (e) {
    $("loginPass").value = "";
    toast(e.message, "error");
  }
}

async function register(event) {
  event.preventDefault();
  try {
    await api("/api/auth/register", {
      method: "POST",
      body: {
        username: $("regUser").value,
        email: $("regEmail").value,
        telefon: $("regPhone").value,
        parola: $("regPass").value
      }
    });
    location.href = "/profil.html?nou=1";
  } catch (e) {
    toast(e.message, "error");
  }
}

$("showRegister").onclick = e => { e.preventDefault(); showForm(false); };
$("showLogin").onclick = e => { e.preventDefault(); showForm(true); };
$("formLogin").onsubmit = login;
$("formRegister").onsubmit = register;

// Already logged in: skip the form.
api("/api/auth/me").then(goHome).catch(() => {});
