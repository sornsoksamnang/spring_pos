/* POS till: talks to this same server's API. No build step, no libraries. */
(() => {
  "use strict";

  // ---------- small helpers ----------
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const cents = (n) => Math.round(Number(n || 0) * 100);
  const moneyFmt = new Intl.NumberFormat("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  const money = (c) => moneyFmt.format(c / 100);       // from cents, e.g. 1,234.50
  const moneyOf = (n) => money(cents(n));              // from a server number
  const parseAmount = (s) => {
    const t = String(s ?? "").trim().replace(/,/g, "");
    if (t === "") return null;
    const n = Number(t);
    return Number.isFinite(n) ? n : NaN;
  };
  const isoDay = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
  const daysAgo = (n) => { const d = new Date(); d.setDate(d.getDate() - n); return isoDay(d); };
  const fmtDateTime = (s) => s ? new Date(s).toLocaleString([], { dateStyle: "medium", timeStyle: "short" }) : "";
  const fmtTime = (s) => s ? new Date(s).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }) : "";
  const fmtDay = (s) => new Date(s + "T00:00:00").toLocaleDateString([], { day: "numeric", month: "short" });
  const methodName = { CASH: "Cash", CARD: "Card", QR: "QR" };

  let toastTimer;
  function toast(msg) {
    const t = $("#toast");
    t.textContent = msg;
    t.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => t.classList.remove("show"), 2600);
  }

  function debounce(fn, ms) {
    let id;
    return (...a) => { clearTimeout(id); id = setTimeout(() => fn(...a), ms); };
  }

  // ---------- API ----------
  const session = {
    get token() { return sessionStorage.getItem("pos.token"); },
    get user() { try { return JSON.parse(sessionStorage.getItem("pos.user")); } catch { return null; } },
    save(token, user) { sessionStorage.setItem("pos.token", token); sessionStorage.setItem("pos.user", JSON.stringify(user)); },
    clear() { sessionStorage.removeItem("pos.token"); sessionStorage.removeItem("pos.user"); },
  };

  async function api(path, { method = "GET", body } = {}) {
    const headers = {};
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (session.token) headers["Authorization"] = "Bearer " + session.token;
    let res;
    try {
      res = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch {
      throw new Error("Can't reach the server. Check the connection and try again.");
    }
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { /* not JSON */ }
    if (res.status === 401 && session.token && path !== "/auth/login") {
      signOut("Your session ended. Sign in again.");
      throw new Error("Signed out");
    }
    if (!res.ok) throw new Error((data && data.message) || `Request failed (${res.status})`);
    return data;
  }
  const qs = (params) => new URLSearchParams(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== "")).toString();

  // ---------- modal ----------
  const modal = $("#modal");
  function openModal(html) {
    $("#modal-body").innerHTML = html;
    if (!modal.open) modal.showModal();
    return $("#modal-body");
  }
  function closeModal() { if (modal.open) modal.close(); }
  modal.addEventListener("click", (e) => { if (e.target === modal) closeModal(); });

  /** A form in the modal. fields: [{name, label, type, value, options, attrs}] */
  function formModal({ title, intro, fields, submitLabel, onSubmit }) {
    const body = openModal(`
      <form class="modal-inner" novalidate>
        <h2>${esc(title)}</h2>
        ${intro ? `<p class="muted" style="margin:0">${esc(intro)}</p>` : ""}
        ${fields.map((f) => `<label>${esc(f.label)}
          ${f.type === "select"
            ? `<select name="${f.name}">${f.options.map((o) => `<option value="${esc(o.value)}" ${o.value === f.value ? "selected" : ""}>${esc(o.label)}</option>`).join("")}</select>`
            : `<input name="${f.name}" type="${f.type || "text"}" value="${esc(f.value ?? "")}" ${f.attrs || ""}>`}
        </label>`).join("")}
        <p class="form-error" role="alert" hidden></p>
        <div class="modal-actions">
          <button type="button" class="btn" data-close>Cancel</button>
          <button type="submit" class="btn btn-primary">${esc(submitLabel)}</button>
        </div>
      </form>`);
    const form = $("form", body);
    $("[data-close]", form).onclick = closeModal;
    $("input, select", form)?.focus();
    form.onsubmit = async (e) => {
      e.preventDefault();
      const err = $(".form-error", form);
      const btn = $("button[type=submit]", form);
      err.hidden = true;
      btn.disabled = true;
      try {
        await onSubmit(Object.fromEntries(new FormData(form)));
        closeModal();
      } catch (ex) {
        err.textContent = ex.message;
        err.hidden = false;
      } finally {
        btn.disabled = false;
      }
    };
  }

  // ---------- receipt ----------
  function receiptHtml(r) {
    const lines = r.items.map((i) => `
      <tr><td colspan="2">${esc(i.productName)}</td></tr>
      <tr><td>&nbsp;&nbsp;${i.unit} x ${moneyOf(i.unitPrice)}</td><td class="r">${moneyOf(i.amount)}</td></tr>`).join("");
    const discount = cents(r.discountAmount) > 0
      ? `<tr><td>Discount</td><td class="r">-${moneyOf(r.discountAmount)}</td></tr>` : "";
    return `
      <div class="receipt">
        <div class="rc-head">
          <strong>Receipt #${esc(r.saleId)}</strong>
          ${esc(fmtDateTime(r.saleDate))}<br>
          ${r.cashierName ? "Served by " + esc(r.cashierName) : ""}
        </div>
        <div class="rc-rule"></div>
        <table>${lines}</table>
        <div class="rc-rule"></div>
        <table>
          <tr><td>Subtotal</td><td class="r">${moneyOf(r.subtotal)}</td></tr>
          ${discount}
          <tr class="rc-total"><td>Total</td><td class="r">$${moneyOf(r.totalAmount)}</td></tr>
          <tr><td>${esc(methodName[r.paymentMethod] || r.paymentMethod || "")}</td><td class="r">${moneyOf(r.amountPaid)}</td></tr>
          ${r.paymentMethod === "CASH" ? `<tr><td>Change</td><td class="r">${moneyOf(r.changeAmount)}</td></tr>` : ""}
        </table>
        <div class="rc-rule"></div>
        <div class="rc-foot">Thank you</div>
      </div>`;
  }

  function printReceipt(r) {
    $("#print-area").innerHTML = receiptHtml(r);
    window.print();
  }

  function showReceipt(r, { afterSale = false } = {}) {
    const body = openModal(`
      <div class="modal-inner">
        ${afterSale ? `<h2>Sale complete</h2>${r.paymentMethod === "CASH" ? `<p style="margin:0;font-size:1.25rem">Give change: <strong>$${moneyOf(r.changeAmount)}</strong></p>` : ""}` : ""}
        ${receiptHtml(r)}
        <div class="modal-actions">
          <button class="btn" data-print>Print receipt</button>
          <button class="btn btn-primary" data-close>${afterSale ? "New sale" : "Close"}</button>
        </div>
      </div>`);
    $("[data-print]", body).onclick = () => printReceipt(r);
    $("[data-close]", body).onclick = closeModal;
    $("[data-close]", body).focus();
  }

  // ---------- auth ----------
  const isAdmin = () => session.user?.role === "ADMIN";

  function showLogin(message) {
    $("#app-view").hidden = true;
    $("#login-view").hidden = false;
    const err = $("#login-form .form-error");
    err.hidden = !message;
    err.textContent = message || "";
    $("#login-form [name=username]").focus();
  }

  function signOut(message) {
    session.clear();
    closeModal();
    cart.clear();
    showLogin(message);
  }

  $("#login-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.currentTarget;
    const err = $(".form-error", form);
    const btn = $("button[type=submit]", form);
    err.hidden = true;
    btn.disabled = true;
    try {
      const data = await api("/auth/login", { method: "POST", body: Object.fromEntries(new FormData(form)) });
      session.save(data.token, data.user);
      form.reset();
      startApp();
    } catch (ex) {
      err.textContent = ex.message;
      err.hidden = false;
    } finally {
      btn.disabled = false;
    }
  });

  $("#logout-btn").onclick = () => signOut();
  $("#change-password-btn").onclick = () => formModal({
    title: "Change your password",
    fields: [
      { name: "currentPassword", label: "Current password", type: "password", attrs: 'autocomplete="current-password" required' },
      { name: "newPassword", label: "New password (8 or more characters)", type: "password", attrs: 'autocomplete="new-password" minlength="8" required' },
    ],
    submitLabel: "Change password",
    onSubmit: async (v) => {
      await api("/auth/me/password", { method: "PUT", body: v });
      toast("Password changed");
    },
  });

  // ---------- navigation ----------
  const loaders = {};
  function showView(name) {
    if (!isAdmin() && ["products", "reports", "users"].includes(name)) name = "sell";
    $$(".view").forEach((v) => { v.hidden = v.id !== "view-" + name; });
    $$(".tab").forEach((t) => { if (t.dataset.view === name) t.setAttribute("aria-current", "page"); else t.removeAttribute("aria-current"); });
    loaders[name]?.();
    if (name === "sell") $("#product-search").focus();
  }
  $$(".tab").forEach((t) => (t.onclick = () => showView(t.dataset.view)));

  function startApp() {
    const u = session.user;
    $("#login-view").hidden = true;
    $("#app-view").hidden = false;
    $("#who-name").textContent = `${u.fullName || u.username} (${u.role === "ADMIN" ? "admin" : "cashier"})`;
    $$(".admin-only").forEach((el) => (el.hidden = !isAdmin()));
    showView("sell");
  }

  // ---------- pager ----------
  function renderPager(el, pagination, onPage) {
    if (!pagination || pagination.totalPages <= 1) { el.innerHTML = ""; return; }
    el.innerHTML = `
      <button class="btn btn-small" data-p="prev" ${pagination.first ? "disabled" : ""}>Previous</button>
      <span>Page ${pagination.pageNumber} of ${pagination.totalPages}</span>
      <button class="btn btn-small" data-p="next" ${pagination.last ? "disabled" : ""}>Next</button>`;
    $("[data-p=prev]", el).onclick = () => onPage(pagination.pageNumber - 1);
    $("[data-p=next]", el).onclick = () => onPage(pagination.pageNumber + 1);
  }

  // ---------- date range ----------
  function setupRange(name, onChange) {
    const el = $(`[data-range-for="${name}"]`);
    const state = { from: daysAgo(0), to: daysAgo(0) };
    el.innerHTML = `
      <span class="seg" role="group" aria-label="Period">
        <button type="button" data-days="0" class="on">Today</button>
        <button type="button" data-days="6">7 days</button>
        <button type="button" data-days="29">30 days</button>
      </span>
      <input type="date" data-from aria-label="From" value="${state.from}">
      <span>to</span>
      <input type="date" data-to aria-label="To" value="${state.to}">`;
    const fromI = $("[data-from]", el), toI = $("[data-to]", el);
    $$("[data-days]", el).forEach((b) => (b.onclick = () => {
      $$("[data-days]", el).forEach((x) => x.classList.toggle("on", x === b));
      state.from = daysAgo(Number(b.dataset.days));
      state.to = daysAgo(0);
      fromI.value = state.from; toI.value = state.to;
      onChange(state);
    }));
    [fromI, toI].forEach((i) => (i.onchange = () => {
      if (!fromI.value || !toI.value) return;
      $$("[data-days]", el).forEach((x) => x.classList.remove("on"));
      state.from = fromI.value; state.to = toI.value;
      onChange(state);
    }));
    return state;
  }

  // =====================================================================
  // SELL
  // =====================================================================
  const cart = new Map(); // productId -> { product, units }
  const sell = { discountMode: "amount", method: "CASH", results: [], page: 1, seq: 0 };

  async function loadProducts(page = 1) {
    sell.page = page;
    const mySeq = ++sell.seq;
    const grid = $("#product-grid");
    try {
      const data = await api("/products?" + qs({
        q: $("#product-search").value.trim(),
        inStock: $("#in-stock-only").checked,
        _page: page, _limit: 24,
      }));
      if (mySeq !== sell.seq) return; // a newer search finished first
      sell.results = data.list;
      grid.innerHTML = data.list.length ? data.list.map(productTile).join("")
        : `<p class="grid-empty">No products match. Try a brand or model name, or untick "In stock only".</p>`;
      $$(".product", grid).forEach((b) => (b.onclick = () => addToCart(sell.results.find((p) => p.id === Number(b.dataset.id)))));
      renderPager($("#product-pager"), data.pagination, loadProducts);
    } catch (ex) {
      if (mySeq === sell.seq) grid.innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
    }
  }
  loaders.sell = () => loadProducts(sell.page);

  function productTile(p) {
    const noPrice = p.salePrice == null;
    const out = p.availableUnit <= 0;
    const meta = [p.brandName, p.colorName].filter(Boolean).join(", ");
    return `
      <button class="product" data-id="${p.id}" ${noPrice || out ? "disabled" : ""}>
        <span class="p-name">${esc(p.name)}</span>
        <span class="p-meta">${esc(meta)}</span>
        <span class="p-foot">
          <span class="p-price">${noPrice ? "No price" : "$" + moneyOf(p.salePrice)}</span>
          <span class="p-stock ${p.availableUnit <= 5 ? "low" : ""}">${out ? "Out of stock" : p.availableUnit + " left"}</span>
        </span>
      </button>`;
  }

  function addToCart(p) {
    if (!p || p.salePrice == null || p.availableUnit <= 0) return;
    const line = cart.get(p.id);
    if (line) {
      if (line.units >= p.availableUnit) { toast(`Only ${p.availableUnit} of ${p.name} in stock`); return; }
      line.units++;
      line.product = p;
    } else {
      cart.set(p.id, { product: p, units: 1 });
    }
    renderCart();
  }

  function changeUnits(id, delta) {
    const line = cart.get(id);
    if (!line) return;
    const next = line.units + delta;
    if (next <= 0) cart.delete(id);
    else if (next > line.product.availableUnit) { toast(`Only ${line.product.availableUnit} in stock`); return; }
    else line.units = next;
    renderCart();
  }

  /** Same arithmetic as the server, in cents. */
  function totals() {
    let subtotal = 0;
    for (const { product, units } of cart.values()) subtotal += cents(product.salePrice) * units;
    const raw = parseAmount($("#discount-input").value);
    let discount = 0, discountError = null;
    if (raw !== null) {
      if (Number.isNaN(raw) || raw < 0) discountError = "Discount must be a positive number";
      else if (sell.discountMode === "percent") {
        if (raw > 100) discountError = "Discount can't be more than 100%";
        else discount = Math.round(subtotal * raw / 100);
      } else discount = cents(raw);
      if (!discountError && discount > subtotal) discountError = "Discount can't be more than the subtotal";
    }
    const total = Math.max(subtotal - discount, 0);
    const paidRaw = parseAmount($("#cash-input").value);
    const paid = paidRaw === null || Number.isNaN(paidRaw) ? null : cents(paidRaw);
    return { subtotal, discount, total, discountError, raw, paid };
  }

  function renderCart() {
    const list = $("#cart-lines");
    list.innerHTML = [...cart.values()].map(({ product: p, units }) => `
      <li class="cart-line">
        <span class="l-name">${esc(p.name)}</span>
        <span class="l-amount">${money(cents(p.salePrice) * units)}</span>
        <span class="l-qty">
          <button class="qty-btn" data-id="${p.id}" data-d="-1" aria-label="One less ${esc(p.name)}">−</button>
          <span>${units} x ${moneyOf(p.salePrice)}</span>
          <button class="qty-btn" data-id="${p.id}" data-d="1" aria-label="One more ${esc(p.name)}">+</button>
        </span>
        <button class="btn btn-quiet btn-small l-remove" data-remove="${p.id}">Remove</button>
      </li>`).join("");
    $$(".qty-btn", list).forEach((b) => (b.onclick = () => changeUnits(Number(b.dataset.id), Number(b.dataset.d))));
    $$("[data-remove]", list).forEach((b) => (b.onclick = () => { cart.delete(Number(b.dataset.remove)); renderCart(); }));
    $("#cart-empty").hidden = cart.size > 0;
    renderTotals();
  }

  function renderTotals() {
    const t = totals();
    $("#sum-subtotal").textContent = money(t.subtotal);
    $("#sum-total").textContent = money(t.total);
    $("#charge-btn").textContent = cart.size ? `Charge $${money(t.total)}` : "Charge";

    const isCash = sell.method === "CASH";
    $("#cash-box").hidden = !isCash;
    let problem = t.discountError;
    if (!problem && isCash && cart.size) {
      if (t.paid === null) problem = "";
      else if (t.paid < t.total) problem = `Cash received is less than the total ($${money(t.total)})`;
    }
    $("#change-amount").textContent = isCash && t.paid !== null && t.paid >= t.total ? money(t.paid - t.total) : "0.00";

    // quick cash: exact, then the next round notes above the total
    const quick = [t.total];
    for (const step of [500, 1000, 2000, 5000, 10000]) {
      const up = Math.ceil(t.total / step) * step;
      if (up > t.total && !quick.includes(up)) quick.push(up);
    }
    $("#quick-cash").innerHTML = cart.size ? quick.slice(0, 5).map((c, i) =>
      `<button type="button" class="btn btn-small" data-cash="${c}">${i === 0 ? "Exact" : "$" + money(c)}</button>`).join("") : "";
    $$("[data-cash]").forEach((b) => (b.onclick = () => { $("#cash-input").value = (Number(b.dataset.cash) / 100).toFixed(2); renderTotals(); }));

    const err = $("#sell-error");
    err.textContent = problem || "";
    err.hidden = !problem;
    $("#charge-btn").disabled = !cart.size || problem !== null && problem !== undefined;
  }

  async function charge() {
    const t = totals();
    const btn = $("#charge-btn");
    if (btn.disabled) return;
    const body = {
      productSold: [...cart.values()].map(({ product, units }) => ({ productId: product.id, numberOfUnit: units })),
      paymentMethod: sell.method,
    };
    if (t.raw !== null && t.raw > 0) {
      if (sell.discountMode === "percent") body.discountPercent = t.raw;
      else body.discountAmount = t.raw;
    }
    if (sell.method === "CASH") body.amountPaid = t.paid / 100;

    btn.disabled = true;
    btn.textContent = "Charging…";
    try {
      const receipt = await api("/sales", { method: "POST", body });
      cart.clear();
      $("#discount-input").value = "";
      $("#cash-input").value = "";
      renderCart();
      loadProducts(sell.page);
      showReceipt(receipt, { afterSale: true });
    } catch (ex) {
      const err = $("#sell-error");
      err.textContent = ex.message;
      err.hidden = false;
      loadProducts(sell.page); // stock may have changed
      btn.disabled = false;
      btn.textContent = `Charge $${money(t.total)}`;
    }
  }

  $("#product-search").addEventListener("input", debounce(() => loadProducts(1), 200));
  $("#product-search").addEventListener("keydown", (e) => {
    if (e.key === "Enter") {
      e.preventDefault();
      const first = sell.results.find((p) => p.salePrice != null && p.availableUnit > 0);
      if (first) { addToCart(first); e.target.select(); }
    }
  });
  $("#in-stock-only").onchange = () => loadProducts(1);
  $("#clear-cart").onclick = () => { cart.clear(); $("#discount-input").value = ""; $("#cash-input").value = ""; renderCart(); };
  $("#discount-input").addEventListener("input", renderTotals);
  $("#cash-input").addEventListener("input", renderTotals);
  $("#cash-input").addEventListener("keydown", (e) => { if (e.key === "Enter") charge(); });
  $$("[data-discount]").forEach((b) => (b.onclick = () => {
    sell.discountMode = b.dataset.discount;
    $$("[data-discount]").forEach((x) => x.classList.toggle("on", x === b));
    renderTotals();
  }));
  $$("[data-method]").forEach((b) => (b.onclick = () => {
    sell.method = b.dataset.method;
    $$("[data-method]").forEach((x) => x.classList.toggle("on", x === b));
    renderTotals();
    if (sell.method === "CASH") $("#cash-input").focus();
  }));
  $("#charge-btn").onclick = charge;

  // "/" jumps to search from anywhere on the sell screen
  document.addEventListener("keydown", (e) => {
    if (e.key !== "/" || modal.open || $("#view-sell").hidden) return;
    if (["INPUT", "SELECT", "TEXTAREA"].includes(document.activeElement?.tagName)) return;
    e.preventDefault();
    $("#product-search").focus();
    $("#product-search").select();
  });

  // =====================================================================
  // HISTORY
  // =====================================================================
  const history = { page: 1 };
  const historyRange = setupRange("history", () => loadHistory(1));

  async function loadHistory(page = 1) {
    history.page = page;
    const rows = $("#history-rows");
    try {
      const data = await api("/sales?" + qs({ from: historyRange.from, to: historyRange.to, _page: page, _limit: 20 }));
      const multiDay = historyRange.from !== historyRange.to;
      rows.innerHTML = data.list.length ? data.list.map((s) => `
        <tr class="clickable" data-id="${s.saleId}" tabindex="0">
          <td>#${s.saleId}</td>
          <td>${esc(multiDay ? fmtDateTime(s.saleDate) : fmtTime(s.saleDate))}</td>
          <td>${esc(s.cashierName || "")}</td>
          <td class="r">${s.itemCount}</td>
          <td>${esc(methodName[s.paymentMethod] || "")}</td>
          <td class="r">${moneyOf(s.totalAmount)}</td>
        </tr>`).join("")
        : `<tr class="empty-row"><td colspan="6">No sales in this period.</td></tr>`;
      $$("tr[data-id]", rows).forEach((tr) => {
        const open = async () => {
          try { showReceipt(await api("/sales/" + tr.dataset.id)); } catch (ex) { toast(ex.message); }
        };
        tr.onclick = open;
        tr.onkeydown = (e) => { if (e.key === "Enter") open(); };
      });
      renderPager($("#history-pager"), data.pagination, loadHistory);
    } catch (ex) {
      rows.innerHTML = `<tr class="empty-row"><td colspan="6" class="form-error">${esc(ex.message)}</td></tr>`;
    }
  }
  loaders.history = () => loadHistory(history.page);

  // =====================================================================
  // PRODUCTS (admin)
  // =====================================================================
  const adminProducts = { page: 1, list: [] };

  async function loadAdminProducts(page = 1) {
    adminProducts.page = page;
    const rows = $("#admin-product-rows");
    try {
      const data = await api("/products?" + qs({ q: $("#admin-product-search").value.trim(), _page: page, _limit: 25 }));
      adminProducts.list = data.list;
      rows.innerHTML = data.list.length ? data.list.map((p) => `
        <tr>
          <td>${esc(p.name)}</td>
          <td>${esc(p.brandName || "")}</td>
          <td class="r ${p.availableUnit <= 5 ? "low" : ""}">${p.availableUnit}</td>
          <td class="r">${p.salePrice == null ? `<span class="low">Not set</span>` : moneyOf(p.salePrice)}</td>
          <td class="actions">
            <button class="btn btn-small" data-stock="${p.id}">Add stock</button>
            <button class="btn btn-small" data-price="${p.id}">Set price</button>
          </td>
        </tr>`).join("")
        : `<tr class="empty-row"><td colspan="5">No products found.</td></tr>`;
      $$("[data-stock]", rows).forEach((b) => (b.onclick = () => addStock(adminProducts.list.find((p) => p.id === Number(b.dataset.stock)))));
      $$("[data-price]", rows).forEach((b) => (b.onclick = () => setPrice(adminProducts.list.find((p) => p.id === Number(b.dataset.price)))));
      renderPager($("#admin-product-pager"), data.pagination, loadAdminProducts);
    } catch (ex) {
      rows.innerHTML = `<tr class="empty-row"><td colspan="5" class="form-error">${esc(ex.message)}</td></tr>`;
    }
  }
  loaders.products = () => loadAdminProducts(adminProducts.page);
  $("#admin-product-search").addEventListener("input", debounce(() => loadAdminProducts(1), 250));

  function addStock(p) {
    formModal({
      title: `Add stock: ${p.name}`,
      intro: `${p.availableUnit} in stock now. The cost is used to work out profit in reports.`,
      fields: [
        { name: "importUnit", label: "Units received", type: "number", attrs: 'min="1" step="1" required' },
        { name: "importPrice", label: "Cost per unit ($)", type: "number", attrs: 'min="0" step="0.01" required' },
      ],
      submitLabel: "Add stock",
      onSubmit: async (v) => {
        const units = Number(v.importUnit), cost = parseAmount(v.importPrice);
        if (!Number.isInteger(units) || units < 1) throw new Error("Units received must be a whole number of 1 or more");
        if (cost === null || Number.isNaN(cost) || cost < 0) throw new Error("Cost per unit must be 0 or more");
        await api("/products/importProducts", { method: "POST", body: { productId: p.id, importUnit: units, importPrice: cost } });
        toast(`Added ${units} to ${p.name}`);
        loadAdminProducts(adminProducts.page);
      },
    });
  }

  function setPrice(p) {
    formModal({
      title: `Set price: ${p.name}`,
      fields: [{ name: "price", label: "Sale price ($)", type: "number", value: p.salePrice ?? "", attrs: 'min="0.01" step="0.01" required' }],
      submitLabel: "Set price",
      onSubmit: async (v) => {
        const price = parseAmount(v.price);
        if (price === null || Number.isNaN(price) || price <= 0) throw new Error("Price must be more than 0");
        await api(`/products/${p.id}/setSalePrice`, { method: "POST", body: { price } });
        toast(`Price set for ${p.name}`);
        loadAdminProducts(adminProducts.page);
      },
    });
  }

  // =====================================================================
  // REPORTS (admin)
  // =====================================================================
  const reportRange = setupRange("reports", () => loadReports());

  async function loadReports() {
    const range = { from: reportRange.from, to: reportRange.to };
    try {
      const [summary, daily, top, low] = await Promise.all([
        api("/reports/summary?" + qs(range)),
        api("/reports/daily?" + qs(range)),
        api("/reports/top-products?" + qs({ ...range, limit: 10 })),
        api("/reports/low-stock?threshold=5"),
      ]);
      renderFigures(summary);
      renderDailyChart(daily);
      $("#top-rows").innerHTML = top.length ? top.map((t) => `
        <tr><td>${esc(t.productName)}</td><td class="r">${t.unitsSold}</td><td class="r">${moneyOf(t.salesAmount)}</td></tr>`).join("")
        : `<tr class="empty-row"><td colspan="3">Nothing sold in this period.</td></tr>`;
      $("#low-rows").innerHTML = low.length ? low.map((l) => `
        <tr><td>${esc(l.productName)}</td><td class="r low">${l.availableUnit}</td></tr>`).join("")
        : `<tr class="empty-row"><td colspan="2">Everything is well stocked.</td></tr>`;
    } catch (ex) {
      $("#report-figures").innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
    }
  }
  loaders.reports = loadReports;

  function renderFigures(s) {
    const byMethod = Object.entries(s.revenueByPaymentMethod || {})
      .map(([m, v]) => `${methodName[m] || m} $${moneyOf(v)}`).join(", ");
    const fig = (value, label, note = "") =>
      `<div class="figure"><div class="f-value">${value}</div><div class="f-label">${esc(label)}</div>${note}</div>`;
    $("#report-figures").innerHTML = [
      fig("$" + moneyOf(s.revenue), "Takings", byMethod ? `<div class="f-label" style="font-size:.85rem">${esc(byMethod)}</div>` : ""),
      fig(String(s.numberOfSales), "Sales"),
      fig("$" + moneyOf(s.averageSale), "Average sale"),
      fig(String(s.unitsSold), "Items sold"),
      fig("$" + moneyOf(s.discounts), "Discounts given"),
      fig("$" + moneyOf(s.grossProfit), "Estimated profit",
        s.unitsWithoutCost > 0 ? `<div class="f-note">${s.unitsWithoutCost} item(s) sold have no cost recorded, so profit is too high.</div>` : ""),
    ].join("");
  }

  /** Single-series bar chart: one hue, no legend, hover tooltip, rounded data-ends on the baseline. */
  function renderDailyChart(days) {
    const el = $("#daily-chart");
    if (!days.length) { el.innerHTML = ""; return; }
    const W = Math.max(el.clientWidth || 600, 280), H = 240;
    const m = { top: 12, right: 8, bottom: 26, left: 52 };
    const iw = W - m.left - m.right, ih = H - m.top - m.bottom;
    const values = days.map((d) => Number(d.revenue));
    const max = Math.max(...values, 0);
    const step = niceStep(max / 4 || 1);
    const top = Math.max(step * Math.ceil(max / step), step);
    const y = (v) => m.top + ih - (v / top) * ih;
    const slot = iw / days.length;
    const gap = days.length > 1 ? 2 : 0;
    const bw = Math.max(Math.min(slot - gap, 48), 1);
    const r = Math.min(4, bw / 2);
    const labelEvery = Math.ceil(days.length / Math.max(Math.floor(iw / 56), 1));

    let grid = "", axis = "", bars = "";
    for (let v = 0; v <= top + 1e-9; v += step) {
      grid += `<line x1="${m.left}" x2="${W - m.right}" y1="${y(v)}" y2="${y(v)}"/>`;
      axis += `<text x="${m.left - 8}" y="${y(v) + 4}" text-anchor="end">${v >= 1000 ? (v / 1000) + "k" : v}</text>`;
    }
    days.forEach((d, i) => {
      const cx = m.left + slot * i + slot / 2;
      const x0 = cx - bw / 2, v = values[i], yt = y(v), base = y(0);
      const h = base - yt;
      const path = h <= 0 ? "" : h < r
        ? `M${x0},${base}V${yt}H${x0 + bw}V${base}Z`
        : `M${x0},${base}V${yt + r}Q${x0},${yt} ${x0 + r},${yt}H${x0 + bw - r}Q${x0 + bw},${yt} ${x0 + bw},${yt + r}V${base}Z`;
      bars += `<g data-i="${i}"><rect class="hit" x="${m.left + slot * i}" y="${m.top}" width="${slot}" height="${ih}"/><path class="bar" d="${path}"/></g>`;
      if (i % labelEvery === 0) axis += `<text x="${cx}" y="${H - 6}" text-anchor="middle">${esc(fmtDay(d.date))}</text>`;
    });
    el.innerHTML = `
      <svg viewBox="0 0 ${W} ${H}" role="img" aria-label="Takings by day">
        <g class="grid">${grid}</g><g class="axis">${axis}</g><g>${bars}</g>
      </svg>
      <div class="chart-tip" hidden></div>
      <table class="table compact" style="position:absolute;left:-9999px" aria-label="Takings by day table">
        <tr><th>Day</th><th>Sales</th><th>Takings</th></tr>
        ${days.map((d) => `<tr><td>${esc(d.date)}</td><td>${d.numberOfSales}</td><td>${moneyOf(d.revenue)}</td></tr>`).join("")}
      </table>`;
    const tip = $(".chart-tip", el);
    $$("g[data-i]", el).forEach((g) => {
      g.onmouseenter = () => {
        const d = days[Number(g.dataset.i)];
        const hit = $(".hit", g);
        const scale = el.clientWidth / W;
        tip.innerHTML = `<strong>${esc(fmtDay(d.date))}</strong>: $${moneyOf(d.revenue)}, ${d.numberOfSales} sale${d.numberOfSales === 1 ? "" : "s"}`;
        tip.hidden = false;
        const half = tip.offsetWidth / 2;
        const cx = (Number(hit.getAttribute("x")) + Number(hit.getAttribute("width")) / 2) * scale;
        tip.style.left = Math.min(Math.max(cx, half), el.clientWidth - half) + "px"; // keep inside the panel
        tip.style.top = Math.min(y(Number(d.revenue)), y(0) - 4) * scale + "px";
        $(".bar", g).classList.add("hover");
      };
      g.onmouseleave = () => { tip.hidden = true; $(".bar", g).classList.remove("hover"); };
    });
  }

  function niceStep(raw) {
    const p = Math.pow(10, Math.floor(Math.log10(raw)));
    const n = raw / p;
    return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10) * p;
  }

  window.addEventListener("resize", debounce(() => { if (!$("#view-reports").hidden) loadReports(); }, 300));

  // =====================================================================
  // STAFF (admin)
  // =====================================================================
  let users = [];
  async function loadUsers() {
    const rows = $("#user-rows");
    try {
      users = await api("/users");
      const me = session.user?.username?.toLowerCase();
      rows.innerHTML = users.map((u) => `
        <tr>
          <td>${esc(u.fullName || "")}</td>
          <td>${esc(u.username)}</td>
          <td>${u.role === "ADMIN" ? "Admin" : "Cashier"}</td>
          <td>${u.enabled ? `<span class="badge">Active</span>` : `<span class="badge off">Disabled</span>`}</td>
          <td class="actions">
            <button class="btn btn-small" data-edit="${u.id}">Edit</button>
            <button class="btn btn-small" data-reset="${u.id}">Reset password</button>
            ${u.username.toLowerCase() === me ? "" : `<button class="btn btn-small ${u.enabled ? "btn-danger" : ""}" data-toggle="${u.id}">${u.enabled ? "Disable" : "Enable"}</button>`}
          </td>
        </tr>`).join("");
      const find = (id) => users.find((u) => u.id === Number(id));
      $$("[data-edit]", rows).forEach((b) => (b.onclick = () => editUser(find(b.dataset.edit))));
      $$("[data-reset]", rows).forEach((b) => (b.onclick = () => resetPassword(find(b.dataset.reset))));
      $$("[data-toggle]", rows).forEach((b) => (b.onclick = async () => {
        const u = find(b.dataset.toggle);
        try {
          await api(`/users/${u.id}`, { method: "PUT", body: { enabled: !u.enabled } });
          toast(`${u.username} ${u.enabled ? "disabled" : "enabled"}`);
          loadUsers();
        } catch (ex) { toast(ex.message); }
      }));
    } catch (ex) {
      rows.innerHTML = `<tr class="empty-row"><td colspan="5" class="form-error">${esc(ex.message)}</td></tr>`;
    }
  }
  loaders.users = loadUsers;

  const roleOptions = [{ value: "CASHIER", label: "Cashier" }, { value: "ADMIN", label: "Admin" }];

  $("#add-user-btn").onclick = () => formModal({
    title: "Add staff member",
    fields: [
      { name: "fullName", label: "Full name" },
      { name: "username", label: "Username", attrs: 'autocomplete="off" required' },
      { name: "password", label: "Password (8 or more characters)", type: "password", attrs: 'autocomplete="new-password" required' },
      { name: "role", label: "Role", type: "select", value: "CASHIER", options: roleOptions },
    ],
    submitLabel: "Add staff member",
    onSubmit: async (v) => {
      await api("/users", { method: "POST", body: v });
      toast(`Added ${v.username}`);
      loadUsers();
    },
  });

  function editUser(u) {
    formModal({
      title: `Edit ${u.username}`,
      fields: [
        { name: "fullName", label: "Full name", value: u.fullName || "" },
        { name: "role", label: "Role", type: "select", value: u.role, options: roleOptions },
      ],
      submitLabel: "Save changes",
      onSubmit: async (v) => {
        await api(`/users/${u.id}`, { method: "PUT", body: v });
        toast("Changes saved");
        loadUsers();
      },
    });
  }

  function resetPassword(u) {
    formModal({
      title: `Reset password for ${u.username}`,
      intro: "Tell them the new password in person. They can change it after signing in.",
      fields: [{ name: "newPassword", label: "New password (8 or more characters)", type: "password", attrs: 'autocomplete="new-password" required' }],
      submitLabel: "Reset password",
      onSubmit: async (v) => {
        await api(`/users/${u.id}/password`, { method: "PUT", body: v });
        toast("Password reset");
      },
    });
  }

  // ---------- boot ----------
  renderCart();
  if (session.token && session.user) startApp(); else showLogin();
})();
