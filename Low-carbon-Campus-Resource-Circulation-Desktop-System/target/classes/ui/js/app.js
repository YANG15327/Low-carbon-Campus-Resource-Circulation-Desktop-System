import { api, formBody } from "./core/api.js";
import { $, $$, showToast } from "./core/dom.js";
import { state, VIEW_META } from "./core/state.js";
import { switchAuth } from "./views/auth.js";
import { renderItems } from "./views/items.js";
import { renderFlows } from "./views/flows.js";
import { renderStats } from "./views/stats.js";
import { renderProfile, updateCreditBadge } from "./views/profile.js";
import { renderAdmin } from "./views/admin.js";
import {
  initDialogs,
  openItemDialog,
  openRefundDialog,
  openReviewDialog
} from "./dialogs.js";

const itemViews = ["browse", "favorites", "flows", "mine"];

/* ------------------------------ 登录 / 注册 ------------------------------ */

$$(".auth-tab").forEach(tab =>
  tab.addEventListener("click", () => switchAuth(tab.dataset.auth)));

$("#loginForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    state.user = await api("/api/login", { method: "POST", body: formBody(event.currentTarget) });
    await enterWorkspace();
  } catch (error) {
    $("#loginError").textContent = error.message;
  }
});

$("#registerForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    state.user = await api("/api/register", { method: "POST", body: formBody(event.currentTarget) });
    await enterWorkspace();
  } catch (error) {
    $("#registerError").textContent = error.message;
  }
});

async function enterWorkspace() {
  $("#authView").classList.add("hidden");
  $("#workspaceView").classList.remove("hidden");
  $("#profileName").textContent = state.user.nickname;
  $("#profileRole").textContent = state.user.role;
  $("#adminNav").classList.toggle("hidden", state.user.roleCode !== "ADMIN");
  $("#avatarInitial").textContent = state.user.nickname.charAt(0).toUpperCase();
  updateCreditBadge(state.user.creditScore);
  state.categories = await api("/api/categories");
  populateCategories();
  selectView("browse");
  await loadItems();
}

/* ------------------------------ 视图切换 ------------------------------ */

function selectView(view) {
  state.view = view;
  $$(".nav-item").forEach(item => item.classList.toggle("active", item.dataset.view === view));
  const meta = VIEW_META[view];
  const isItemView = itemViews.includes(view);
  $("#pageTitle").textContent = meta.title;
  $("#pageEyebrow").textContent = meta.eyebrow;
  $("#resultLabel").textContent = meta.label;
  $(".filter-bar").classList.toggle("hidden", view !== "browse");
  $("#clearButton").classList.toggle("hidden", view !== "browse");
  $("#resultsMeta").classList.toggle("hidden", !isItemView);
  $("#itemsGrid").classList.toggle("hidden", !isItemView);
  $("#itemsGrid").classList.toggle("flow-mode", view === "flows");
  $("#statsPanel").classList.toggle("hidden", view !== "stats");
  $("#profilePanel").classList.toggle("hidden", view !== "profile");
  $("#adminPanel").classList.toggle("hidden", view !== "admin");
  $("#publishButton").classList.toggle("hidden",
    view === "stats" || view === "admin" || view === "profile");
}

function populateCategories() {
  const filter = $("#categoryFilter");
  const itemSelect = $("#itemCategory");
  filter.innerHTML = '<option value="">全部分类</option>';
  itemSelect.innerHTML = "";
  state.categories.forEach(category => {
    filter.insertAdjacentHTML("beforeend", `<option value="${category.id}">${category.name}</option>`);
    itemSelect.insertAdjacentHTML("beforeend", `<option value="${category.id}">${category.name}</option>`);
  });
}

async function refreshMe() {
  try {
    state.user = await api("/api/me");
    updateCreditBadge(state.user.creditScore);
  } catch (error) {
    console.error(error);
  }
}

/* ------------------------------ 数据加载 ------------------------------ */

async function loadItems() {
  try {
    if (state.view === "stats") {
      renderStats(await api("/api/stats"));
      return;
    }
    if (state.view === "profile") {
      const profile = await api("/api/profile");
      state.user = { ...state.user, ...profile.user };
      renderProfile(profile);
      return;
    }
    if (state.view === "admin") {
      await loadAdmin();
      return;
    }
    if (state.view === "flows") {
      renderFlows(await api("/api/flows/mine"));
      return;
    }
    let items;
    if (state.view === "mine") {
      items = await api("/api/items/mine");
    } else if (state.view === "favorites") {
      items = await api("/api/favorites");
    } else {
      items = await api("/api/items?" + searchParams());
    }
    renderItems(items);
  } catch (error) {
    showToast(error.message);
  }
}

function searchParams() {
  const params = new URLSearchParams();
  const keyword = $("#keyword").value.trim();
  const categoryId = $("#categoryFilter").value;
  const status = $("#statusFilter").value;
  const minPrice = $("#minPrice").value;
  const maxPrice = $("#maxPrice").value;
  if (keyword) params.set("keyword", keyword);
  if (categoryId) params.set("categoryId", categoryId);
  if (status) params.set("status", status);
  if (minPrice) params.set("minPrice", minPrice);
  if (maxPrice) params.set("maxPrice", maxPrice);
  return params;
}

async function loadAdmin() {
  const [users, items, categories] = await Promise.all([
    api("/api/admin/users"),
    api("/api/admin/items"),
    api("/api/categories")
  ]);
  state.categories = categories;
  populateCategories();
  renderAdmin(users, items);
}

/* ------------------------------ 筛选与导航 ------------------------------ */

$("#searchButton").addEventListener("click", loadItems);
$("#keyword").addEventListener("keydown", event => {
  if (event.key === "Enter") loadItems();
});
$("#clearButton").addEventListener("click", () => {
  $("#keyword").value = "";
  $("#categoryFilter").value = "";
  $("#statusFilter").value = "AVAILABLE";
  $("#minPrice").value = "";
  $("#maxPrice").value = "";
  loadItems();
});

$$(".nav-item").forEach(button => button.addEventListener("click", () => {
  selectView(button.dataset.view);
  loadItems();
}));

$("#logoutButton").addEventListener("click", async () => {
  await api("/api/logout", { method: "POST" });
  state.user = null;
  $("#workspaceView").classList.add("hidden");
  $("#authView").classList.remove("hidden");
  switchAuth("login");
});

/* ------------------------------ 个人中心表单 ------------------------------ */

$("#profileForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    const updated = await api("/api/profile", {
      method: "POST", body: formBody(event.currentTarget)
    });
    state.user = { ...state.user, ...updated };
    $("#profileName").textContent = state.user.nickname;
    $("#profileError").textContent = "";
    showToast("资料已更新");
    await loadItems();
  } catch (error) {
    $("#profileError").textContent = error.message;
  }
});

$("#passwordForm").addEventListener("submit", async event => {
  event.preventDefault();
  const form = event.currentTarget;
  try {
    await api("/api/profile/password", { method: "POST", body: formBody(form) });
    form.reset();
    $("#passwordError").textContent = "";
    showToast("密码已更新");
  } catch (error) {
    $("#passwordError").textContent = error.message;
  }
});

$("#categoryForm").addEventListener("submit", async event => {
  event.preventDefault();
  const form = event.currentTarget;
  try {
    await api("/api/admin/categories", { method: "POST", body: formBody(form) });
    form.reset();
    $("#categoryError").textContent = "";
    showToast("分类已新增");
    await loadAdmin();
  } catch (error) {
    $("#categoryError").textContent = error.message;
  }
});

/* ------------------------------ 卡片操作 ------------------------------ */

document.addEventListener("click", async event => {
  const button = event.target.closest("[data-action]");
  if (!button) return;
  const id = Number(button.dataset.id);
  try {
    switch (button.dataset.action) {
      case "favorite": {
        const favorited = button.classList.contains("active");
        await api(`/api/items/${id}/favorite`, { method: favorited ? "DELETE" : "POST" });
        showToast(favorited ? "已取消收藏" : "已加入收藏");
        await loadItems();
        break;
      }
      case "reserve":
        if (!confirm("确定预订这件物品吗？卖家会看到待处理的交易记录。")) return;
        await api(`/api/items/${id}/reserve`, { method: "POST" });
        showToast("预订成功，可在“我的交易”中查看");
        await loadItems();
        break;
      case "purchase":
        if (!confirm("确定购买这件物品吗？确认后物品将标记为已售出。")) return;
        await api(`/api/items/${id}/purchase`, { method: "POST" });
        showToast("购买成功，可在“我的交易”中查看");
        await refreshMe();
        await loadItems();
        break;
      case "cancel-flow":
        if (!confirm("确定取消该待处理交易吗？取消会按爽约扣 2 分信用。")) return;
        await api(`/api/flows/${id}/cancel`, { method: "POST" });
        showToast("交易已取消");
        await refreshMe();
        await loadItems();
        break;
      case "review-flow": {
        const flow = state.flows.find(candidate => candidate.id === id);
        if (flow) openReviewDialog(flow);
        break;
      }
      case "refund-flow": {
        const flow = state.flows.find(candidate => candidate.id === id);
        if (flow) openRefundDialog(flow);
        break;
      }
      case "edit": {
        const items = await api("/api/items/mine");
        const item = items.find(candidate => candidate.id === id);
        if (item) openItemDialog(item);
        break;
      }
      case "remove":
        if (!confirm("确定下架这件物品吗？")) return;
        await api(`/api/items/${id}/remove`, { method: "POST" });
        showToast("物品已下架");
        await loadItems();
        break;
      case "admin-remove":
        if (!confirm("确定下架该物品吗？其待处理交易会一并取消。")) return;
        await api(`/api/admin/items/${id}/remove`, { method: "POST" });
        showToast("物品已下架");
        await loadAdmin();
        break;
      case "delete-category":
        if (!confirm("确定删除该分类吗？")) return;
        await api(`/api/admin/categories/${id}/delete`, { method: "POST" });
        showToast("分类已删除");
        await loadAdmin();
        break;
      default:
        break;
    }
  } catch (error) {
    showToast(error.message);
  }
});

/* ------------------------------ 启动 ------------------------------ */

initDialogs({ refresh: loadItems, refreshMe });

(async () => {
  try {
    state.user = await api("/api/me");
    if (state.user.id) await enterWorkspace();
  } catch (error) {
    console.error(error);
  }
})();
