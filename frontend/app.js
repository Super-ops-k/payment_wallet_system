const USER_API = "/api/users";
const WALLET_API = "/api/wallets";

const state = {
  user: JSON.parse(localStorage.getItem("pulse-user") || "null"),
  page: 0,
  lastPage: true,
};

const $ = (id) => document.getElementById(id);

function toast(message, isError = false) {
  const el = $("toast");
  el.textContent = message;
  el.classList.toggle("error", isError);
  el.hidden = false;
  setTimeout(() => { el.hidden = true; }, 3200);
}

async function api(url, options = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  const text = await res.text();
  let data = text;
  try { data = text ? JSON.parse(text) : null; } catch { /* keep text */ }
  if (!res.ok) {
    const msg = typeof data === "string" ? data : data?.message || data?.error || res.statusText;
    throw new Error(msg);
  }
  return data;
}

function showApp(show) {
  $("auth-view").hidden = show;
  $("app-view").hidden = !show;
}

function renderUser() {
  const user = state.user;
  $("user-name").textContent = user.fullName || user.username;
  $("user-meta").textContent = `${user.username} · ID ${user.id}`;
  $("user-initials").textContent = (user.fullName || user.username).slice(0, 1).toUpperCase();
}

function formatMoney(value) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" }).format(Number(value || 0));
}

async function loadWallet() {
  try {
    const wallet = await api(`${WALLET_API}/${state.user.id}`);
    $("balance").textContent = formatMoney(wallet.balance);
    $("wallet-meta").textContent = `${wallet.currency || "INR"} · Wallet #${wallet.id}`;
  } catch (err) {
    $("wallet-meta").textContent = "Wallet is still being created. Refresh in a moment.";
  }
}

async function loadHistory() {
  const data = await api(`${WALLET_API}/history/${state.user.id}?page=${state.page}&size=6`);
  const rows = data.content || [];
  state.lastPage = data.last;
  $("page-label").textContent = `Page ${state.page + 1}`;
  $("prev-page").disabled = state.page === 0;
  $("next-page").disabled = Boolean(data.last);
  const body = $("history-body");
  if (!rows.length) {
    body.innerHTML = `<tr><td colspan="5" class="empty">No activity yet.</td></tr>`;
    return;
  }
  body.innerHTML = rows.map((tx) => {
    const counterpart = tx.type === "ADD_MONEY"
      ? "Top-up"
      : (tx.senderId === state.user.id ? `To ${tx.receiverId}` : `From ${tx.senderId}`);
    return `<tr>
      <td>${tx.type || "—"}</td>
      <td>${formatMoney(tx.amount)}</td>
      <td>${counterpart}</td>
      <td><span class="badge">${tx.status || "SUCCESS"}</span></td>
      <td>${tx.timestamp ? new Date(tx.timestamp).toLocaleString() : "—"}</td>
    </tr>`;
  }).join("");
}

async function refresh() {
  await loadWallet();
  await loadHistory();
}

document.querySelectorAll(".tab").forEach((tab) => {
  tab.addEventListener("click", () => {
    document.querySelectorAll(".tab").forEach((t) => t.classList.remove("active"));
    tab.classList.add("active");
    const isLogin = tab.dataset.tab === "login";
    $("login-form").hidden = !isLogin;
    $("register-form").hidden = isLogin;
  });
});

$("login-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  try {
    const user = await api(`${USER_API}/login`, {
      method: "POST",
      body: JSON.stringify({
        username: form.get("username"),
        password: form.get("password"),
      }),
    });
    state.user = user;
    localStorage.setItem("pulse-user", JSON.stringify(user));
    renderUser();
    showApp(true);
    await refresh();
    toast("Welcome back.");
  } catch (err) {
    toast(err.message, true);
  }
});

$("register-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  try {
    const user = await api(`${USER_API}/register`, {
      method: "POST",
      body: JSON.stringify({
        fullName: form.get("fullName"),
        username: form.get("username"),
        email: form.get("email"),
        password: form.get("password"),
      }),
    });
    state.user = user;
    localStorage.setItem("pulse-user", JSON.stringify(user));
    renderUser();
    showApp(true);
    toast("Account created. Wallet will appear shortly.");
    setTimeout(refresh, 1200);
  } catch (err) {
    toast(err.message, true);
  }
});

$("add-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  try {
    await api(`${WALLET_API}/add-money`, {
      method: "POST",
      body: JSON.stringify({
        userId: state.user.id,
        amount: Number(form.get("amount")),
      }),
    });
    e.target.reset();
    await refresh();
    toast("Funds added.");
  } catch (err) {
    toast(err.message, true);
  }
});

$("transfer-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  try {
    const message = await api(`${WALLET_API}/transfer`, {
      method: "POST",
      body: JSON.stringify({
        senderId: state.user.id,
        receiverId: Number(form.get("receiverId")),
        amount: Number(form.get("amount")),
        idempotencyKey: crypto.randomUUID(),
      }),
    });
    e.target.reset();
    await refresh();
    toast(typeof message === "string" ? message : "Transfer complete.");
  } catch (err) {
    toast(err.message, true);
  }
});

$("logout-btn").addEventListener("click", () => {
  state.user = null;
  localStorage.removeItem("pulse-user");
  showApp(false);
});

$("refresh-btn").addEventListener("click", () => refresh().catch((err) => toast(err.message, true)));
$("prev-page").addEventListener("click", async () => {
  if (state.page > 0) {
    state.page -= 1;
    await loadHistory();
  }
});
$("next-page").addEventListener("click", async () => {
  if (!state.lastPage) {
    state.page += 1;
    await loadHistory();
  }
});

if (state.user) {
  renderUser();
  showApp(true);
  refresh().catch((err) => toast(err.message, true));
}
