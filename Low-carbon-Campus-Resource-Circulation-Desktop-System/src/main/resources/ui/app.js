const state = {
  user: null,
  categories: [],
  view: "browse",
  editingId: null,
  reviewFlowId: null,
  refundFlowId: null,
  flows: [],
  imageData: null,
  removeImage: false,
  existingImageUrl: null
};
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

async function api(url, options = {}) {
  const response = await fetch(url, options);
  const data = await response.json();
  if (!response.ok) throw new Error(data.error || "操作失败");
  return data;
}

function formBody(form) {
  return new URLSearchParams(new FormData(form));
}

function showToast(message) {
  const toast = document.querySelector("#toast");
  toast.textContent = message;
  toast.classList.add("show");
  setTimeout(() => toast.classList.remove("show"), 2200);
}

function switchAuth(type) {
  document.querySelectorAll(".auth-tab").forEach(tab => tab.classList.toggle("active", tab.dataset.auth === type));
  document.querySelector("#loginForm").classList.toggle("hidden", type !== "login");
  document.querySelector("#registerForm").classList.toggle("hidden", type !== "register");
  document.querySelector("#authTitle").textContent = type === "login" ? "欢迎回来" : "加入循环校园";
}

document.querySelectorAll(".auth-tab").forEach(tab => tab.addEventListener("click", () => switchAuth(tab.dataset.auth)));

document.querySelector("#loginForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    state.user = await api("/api/login", { method:"POST", body:formBody(event.currentTarget) });
    await enterWorkspace();
  } catch (error) {
    document.querySelector("#loginError").textContent = error.message;
  }
});

document.querySelector("#registerForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    state.user = await api("/api/register", { method:"POST", body:formBody(event.currentTarget) });
    await enterWorkspace();
  } catch (error) {
    document.querySelector("#registerError").textContent = error.message;
  }
});

function updateCreditBadge(score) {
  const sideCredit = document.querySelector("#sideCredit");
  const sideBar = document.querySelector("#sideCreditBar");
  const clamped = Math.max(0, Math.min(100, Number(score) || 0));
  sideCredit.textContent = clamped;
  sideBar.style.width = clamped + "%";
  sideBar.classList.toggle("low", clamped < 80);
}

async function enterWorkspace() {
  document.querySelector("#authView").classList.add("hidden");
  document.querySelector("#workspaceView").classList.remove("hidden");
  document.querySelector("#profileName").textContent = state.user.nickname;
  document.querySelector("#profileRole").textContent = state.user.role;
  document.querySelector("#adminNav").classList.toggle("hidden", state.user.roleCode !== "ADMIN");
  document.querySelector("#avatarInitial").textContent = state.user.nickname.charAt(0).toUpperCase();
  updateCreditBadge(state.user.creditScore);
  state.categories = await api("/api/categories");
  populateCategories();
  selectView("browse");
  await loadItems();
}

const VIEW_META = {
  browse: { title: "资源广场", eyebrow: "DISCOVER & SHARE", label: "件可循环物品" },
  favorites: { title: "我的收藏", eyebrow: "SAVED ITEMS", label: "件已收藏物品" },
  flows: { title: "我的交易", eyebrow: "EXCHANGE LOG", label: "条交易记录" },
  mine: { title: "我的发布", eyebrow: "MY CIRCULATION", label: "件已发布物品" },
  profile: { title: "个人中心", eyebrow: "MY ACCOUNT", label: "项个人数据" },
  stats: { title: "数据统计", eyebrow: "IMPACT REPORT", label: "项统计指标" },
  admin: { title: "管理员后台", eyebrow: "ADMIN CONSOLE", label: "项管理数据" }
};

function selectView(view) {
  state.view = view;
  document.querySelectorAll(".nav-item").forEach(item =>
    item.classList.toggle("active", item.dataset.view === view));  const meta = VIEW_META[view];
  const isItemView = ["browse", "favorites", "flows", "mine"].includes(view);
  document.querySelector("#pageTitle").textContent = meta.title;
  document.querySelector("#pageEyebrow").textContent = meta.eyebrow;
  document.querySelector("#resultLabel").textContent = meta.label;
  document.querySelector(".filter-bar").classList.toggle("hidden", view !== "browse");
  document.querySelector("#clearButton").classList.toggle("hidden", view !== "browse");
  document.querySelector("#resultsMeta").classList.toggle("hidden", !isItemView);
  document.querySelector("#itemsGrid").classList.toggle("hidden", !isItemView);
  document.querySelector("#itemsGrid").classList.toggle("flow-mode", view === "flows");
  document.querySelector("#statsPanel").classList.toggle("hidden", view !== "stats");
  document.querySelector("#profilePanel").classList.toggle("hidden", view !== "profile");
  document.querySelector("#adminPanel").classList.toggle("hidden", view !== "admin");
  document.querySelector("#publishButton").classList.toggle("hidden",
    view === "stats" || view === "admin" || view === "profile");
}

function populateCategories() {
  const filter = document.querySelector("#categoryFilter");
  const itemSelect = document.querySelector("#itemCategory");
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

async function loadItems() {
  try {
    if (state.view === "stats") {
      await loadStats();
      return;
    }
    if (state.view === "profile") {
      await loadProfile();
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
      const params = new URLSearchParams();
      const keyword = document.querySelector("#keyword").value.trim();
      const categoryId = document.querySelector("#categoryFilter").value;
      const status = document.querySelector("#statusFilter").value;
      const minPrice = document.querySelector("#minPrice").value;
      const maxPrice = document.querySelector("#maxPrice").value;
      if (keyword) params.set("keyword", keyword);
      if (categoryId) params.set("categoryId", categoryId);
      if (status) params.set("status", status);
      if (minPrice) params.set("minPrice", minPrice);
      if (maxPrice) params.set("maxPrice", maxPrice);
      items = await api("/api/items?" + params);
    }
    renderItems(items);
  } catch (error) {
    showToast(error.message);
  }
}

function categoryName(id) {
  return state.categories.find(category => category.id === id)?.name || "其他";
}

function renderItems(items) {
  document.querySelector("#resultCount").textContent = items.length;
  const grid = document.querySelector("#itemsGrid");
  if (!items.length) {
    grid.innerHTML = '<div class="empty-state"><div><div style="font-size:38px;margin-bottom:10px">◇</div><strong>暂无相关物品</strong><p>试试调整筛选条件，或成为第一个分享者。</p></div></div>';
    return;
  }
  grid.innerHTML = items.map(item => {
    const tags = item.tags.slice(0, 3).map(tag => `<span class="tag">${escapeHtml(tag)}</span>`).join("");
    const price = item.price === 0 ? '<span class="price free">免费 / 交换</span>' : `<span class="price">${item.price.toFixed(2)} <small>元</small></span>`;
    const actions = itemActions(item);
    const media = item.hasImage
      ? `<img class="item-image" src="${item.imageUrl}" alt="${escapeHtml(item.name)}" loading="lazy">`
      : '<div class="item-image placeholder">◇</div>';
    return `<article class="item-card ${state.view === "mine" ? "mine" : ""}">
      ${media}
      <div class="card-top"><span class="category-chip">${escapeHtml(categoryName(item.categoryId))}</span><span class="status-dot">${item.statusName}</span></div>
      <h3>${escapeHtml(item.name)}</h3>
      <p class="item-description">${escapeHtml(item.description || "暂无描述")}</p>
      <div class="card-bottom"><div>${price}</div><div class="tag-list">${tags}</div></div>
      ${actions}
    </article>`;
  }).join("");
}

function itemActions(item) {
  if (state.view === "mine") {
    return `<div class="card-actions"><button data-action="edit" data-id="${item.id}">编辑</button><button class="danger" data-action="remove" data-id="${item.id}">下架</button></div>`;
  }
  if (item.sellerId === state.user.id) return "";
  const favorite = `<button class="favorite ${item.favorited ? "active" : ""}" data-action="favorite" data-id="${item.id}">${item.favorited ? "★ 已收藏" : "☆ 收藏"}</button>`;
  if (state.user.restricted) {
    return `<div class="item-actions">${favorite}<span class="restricted-note">信用分低于 80，暂不能预订 / 购买</span></div>`;
  }
  const reserve = item.status === "AVAILABLE" ? `<button data-action="reserve" data-id="${item.id}">预订</button>` : "";
  const buy = (item.status === "AVAILABLE" || item.status === "RESERVED")
    ? `<button class="primary" data-action="purchase" data-id="${item.id}">购买</button>` : "";
  return `<div class="item-actions">${favorite}${reserve}${buy}</div>`;
}

function renderFlows(flows) {
  state.flows = flows;
  document.querySelector("#resultCount").textContent = flows.length;
  const grid = document.querySelector("#itemsGrid");
  if (!flows.length) {
    grid.innerHTML = '<div class="empty-state"><div><div style="font-size:38px;margin-bottom:10px">⇄</div><strong>暂无交易记录</strong><p>预订或购买物品后，可在这里跟踪流转状态。</p></div></div>';
    return;
  }
  grid.innerHTML = flows.map(flow => {
    const counterpart = flow.role === "买家" ? flow.sellerName : flow.buyerName;
    const actions = [];
    if (flow.status === "PENDING") {
      actions.push(`<button class="danger" data-action="cancel-flow" data-id="${flow.id}">取消交易</button>`);
    }
    if (flow.refundable) {
      actions.push(`<button data-action="refund-flow" data-id="${flow.id}">退货退款（剩 ${Math.max(0, flow.refundDaysLeft)} 天）</button>`);    }
    if (flow.status === "COMPLETED" && !flow.reviewed && !flow.refunded) {
      actions.push(`<button class="primary" data-action="review-flow" data-id="${flow.id}">评价对方</button>`);
    }
    const reviews = (flow.reviews || []).map(review =>
      `<div class="review-line"><strong>${escapeHtml(review.reviewerName)}</strong> <span class="stars">${"★".repeat(review.rating)}${"☆".repeat(5 - review.rating)}</span><span>${escapeHtml(review.comment || "未填写评语")}</span></div>`
    ).join("");
    const refundNote = flow.refunded
      ? `<p class="refund-note">已退货退款${flow.refundedAt ? ` · ${escapeHtml(flow.refundedAt)}` : ""}${flow.refundReason ? ` · 原因：${escapeHtml(flow.refundReason)}` : ""}</p>`
      : "";
    return `<article class="flow-card${flow.refunded ? " refunded" : ""}">
      <div class="flow-top"><span class="status-dot">${escapeHtml(flow.statusName)}</span><span class="role-chip">${escapeHtml(flow.role)}</span></div>
      <h3>${escapeHtml(flow.itemName)}</h3>
      <p class="flow-detail">${escapeHtml(flow.role === "买家" ? "卖家" : "买家")}：${escapeHtml(counterpart)}</p>
      <p class="flow-time">创建于 ${escapeHtml(flow.createdAt)}${flow.completedAt ? ` · 完成于 ${escapeHtml(flow.completedAt)}` : ""}</p>
      ${refundNote}
      ${reviews ? `<div class="flow-reviews">${reviews}</div>` : ""}
      ${actions.length ? `<div class="item-actions">${actions.join("")}</div>` : ""}
    </article>`;
  }).join("");
}

async function loadStats() {
  const stats = await api("/api/stats");
  const isPlatform = stats.scope === "platform";
  const cards = isPlatform
    ? [
        ["物品总数", stats.totalItems, "件"],
        ["在售物品", stats.availableItems, "件"],
        ["成交流转", stats.completedFlows, "次"],
        ["退货退款", stats.refundedFlows, "笔"],
        ["注册用户", stats.totalUsers, "人"],
        ["收藏关系", stats.totalFavorites, "条"],
        ["低碳减排估算", stats.carbonReductionKg.toFixed(1), "kg CO₂e"]
      ]
    : [
        ["我发布的物品", stats.publishedItems, "件"],
        ["在售中", stats.availableItems, "件"],
        ["已售出", stats.soldItems, "件"],
        ["作为卖家成交", stats.completedAsSeller, "次"],
        ["作为买家成交", stats.completedAsBuyer, "次"],
        ["我的退货", stats.refundedFlows, "笔"],
        ["我的收藏", stats.favoriteItems, "件"],
        ["我的低碳减排", stats.carbonReductionKg.toFixed(1), "kg CO₂e"]
      ];
  document.querySelector("#statCards").innerHTML = cards.map(([label, value, unit]) =>
    `<div class="stat-card"><span>${label}</span><strong>${value}</strong><small>${unit}</small></div>`
  ).join("");

  document.querySelector("#statsScopeHint").textContent = isPlatform
    ? "全平台统计（管理员可见）：包含所有用户与物品数据。"
    : "以下仅统计你自己的数据，全平台数据由管理员查看。";
  document.querySelector("#statsPanelTitle").textContent = isPlatform
    ? "全平台分类流转统计" : "我的分类流转统计";
  document.querySelector("#legendItem").textContent = isPlatform ? "物品数" : "我发布的物品数";
  document.querySelector("#legendDone").textContent = isPlatform ? "成交流转数" : "我卖出的次数";

  renderStatChart(stats.categories);
  document.querySelector("#statTable").innerHTML = `
    <table class="data-table">
      <thead><tr><th>分类</th><th>${isPlatform ? "物品总数" : "我发布的物品数"}</th><th>${isPlatform ? "成交流转数" : "我卖出的次数"}</th></tr></thead>
      <tbody>
        ${stats.categories.map(category =>
          `<tr><td>${escapeHtml(category.categoryName)}</td><td>${category.itemCount}</td><td>${category.completedFlows}</td></tr>`
        ).join("")}
      </tbody>
    </table>`;
}

function renderStatChart(categories) {
  const max = Math.max(1, ...categories.map(category =>
    Math.max(category.itemCount, category.completedFlows)));
  document.querySelector("#statChart").innerHTML = categories.map(category => {
    const itemHeight = Math.round(category.itemCount / max * 100);
    const flowHeight = Math.round(category.completedFlows / max * 100);
    return `<div class="bar-group" title="${escapeHtml(category.categoryName)}：物品 ${category.itemCount} 件，成交 ${category.completedFlows} 次">
      <div class="bar-pair">
        <div class="bar bar-item" style="height:${itemHeight}%"><span>${category.itemCount}</span></div>
        <div class="bar bar-done" style="height:${flowHeight}%"><span>${category.completedFlows}</span></div>
      </div>
      <span class="bar-label">${escapeHtml(category.categoryName)}</span>
    </div>`;
  }).join("");
}

async function loadProfile() {
  const profile = await api("/api/profile");
  const user = profile.user;
  state.user = { ...state.user, ...user };
  updateCreditBadge(user.creditScore);
  document.querySelector("#profileName").textContent = user.nickname;
  document.querySelector("#profileRole").textContent = user.role;

  const score = Math.max(0, Math.min(100, user.creditScore));
  document.querySelector("#creditScore").textContent = score;
  document.querySelector("#creditBar").style.width = score + "%";
  document.querySelector("#creditBar").classList.toggle("low", score < 80);
  document.querySelector("#creditLevel").textContent = user.creditLevel;
  document.querySelector("#creditLevel").className = "credit-level " +
    (score < 80 ? "restricted" : score >= 90 ? "excellent" : "good");
  document.querySelector("#creditName").textContent =
    score < 80 ? "信用受限" : score >= 90 ? "信用优秀" : "信用良好";
  document.querySelector("#creditHint").textContent = score < 80
    ? `信用分低于 80，当前仅限制预订 / 购买；浏览、收藏与发布物品均可正常使用。再获得 ${80 - score} 分即可恢复，完成交易或收到好评就能快速回血。`
    : `信用良好，可正常发布与交易。当前分数 ${score} / 100，满分后继续交易不再加分。`;

  const stats = [
    ["发布物品", profile.publishedItems, "件"],
    ["已售出", profile.soldItems, "件"],
    ["作为买家成交", profile.completedAsBuyer, "次"],
    ["作为卖家成交", profile.completedAsSeller, "次"],
    ["收藏物品", profile.favoriteItems, "件"],
    ["平均评分", profile.reviewCount ? profile.averageRating.toFixed(1) : "—", "分"]
  ];
  document.querySelector("#profileStats").innerHTML = stats.map(([label, value, unit]) =>
    `<div class="stat-card"><span>${label}</span><strong>${value}</strong><small>${unit}</small></div>`
  ).join("");

  const form = document.querySelector("#profileForm");
  form.elements.username.value = user.username;
  form.elements.nickname.value = user.nickname === user.username ? "" : user.nickname;
  form.elements.email.value = user.email || "";

  document.querySelector("#reviewSummary").textContent = profile.reviewCount
    ? `${profile.reviewCount} 条评价 · 平均 ${profile.averageRating.toFixed(1)} 分`
    : "暂无评价";
  document.querySelector("#profileReviews").innerHTML = profile.reviews.length
    ? profile.reviews.map(review => `<div class="review-line">
        <strong>${escapeHtml(review.reviewerName)}</strong>
        <span class="stars">${"★".repeat(review.rating)}${"☆".repeat(5 - review.rating)}</span>
        <span>${escapeHtml(review.comment || "未填写评语")}</span>
        <small>${escapeHtml(review.createdAt)}</small>
      </div>`).join("")
    : '<div class="empty-state">还没有收到评价，完成交易后即可获得评价。</div>';
}

async function loadAdmin() {
  const [users, items] = await Promise.all([
    api("/api/admin/users"),
    api("/api/admin/items")
  ]);
  state.categories = await api("/api/categories");
  populateCategories();
  document.querySelector("#adminUserCount").textContent = `${users.length} 位用户`;
  document.querySelector("#adminUsers").innerHTML = `
    <table class="data-table">
      <thead><tr><th>用户名</th><th>昵称</th><th>角色</th><th>信用分</th><th>注册时间</th></tr></thead>
      <tbody>
        ${users.map(user => `<tr>
          <td>${escapeHtml(user.username)}</td>
          <td>${escapeHtml(user.nickname)}</td>
          <td>${escapeHtml(user.role)}</td>
          <td>${user.creditScore}</td>
          <td>${escapeHtml(user.createdAt)}</td>
        </tr>`).join("")}
      </tbody>
    </table>`;

  document.querySelector("#adminItems").innerHTML = items.length ? `
    <table class="data-table">
      <thead><tr><th>物品</th><th>分类</th><th>卖家</th><th>价格</th><th>状态</th><th>操作</th></tr></thead>
      <tbody>
        ${items.map(item => `<tr>
          <td>${escapeHtml(item.name)}</td>
          <td>${escapeHtml(categoryName(item.categoryId))}</td>
          <td>${escapeHtml(item.sellerName)}</td>
          <td>${item.price.toFixed(2)} 元</td>
          <td>${escapeHtml(item.statusName)}</td>
          <td>${item.status === "REMOVED" ? "—" : `<button class="table-action danger" data-action="admin-remove" data-id="${item.id}">下架</button>`}</td>
        </tr>`).join("")}
      </tbody>
    </table>` : '<div class="empty-state">暂无物品</div>';

  document.querySelector("#adminCategories").innerHTML = state.categories.map(category => `
    <div class="admin-row">
      <div><strong>${escapeHtml(category.name)}</strong><span>${escapeHtml(category.description || "暂无描述")}</span></div>
      <button class="table-action danger" data-action="delete-category" data-id="${category.id}">删除</button>
    </div>`).join("");
}


function escapeHtml(value) {
  const div = document.createElement("div");
  div.textContent = value;
  return div.innerHTML;
}

const imageFileInput = document.querySelector("#imageFile");
const imagePreviewWrap = document.querySelector("#imagePreviewWrap");
const imagePreview = document.querySelector("#imagePreview");

function resetImageEditor(item) {
  state.imageData = null;
  state.removeImage = false;
  state.existingImageUrl = item?.hasImage ? item.imageUrl : null;
  imageFileInput.value = "";
  if (state.existingImageUrl) {
    imagePreview.src = state.existingImageUrl;
    imagePreviewWrap.classList.remove("hidden");
  } else {
    imagePreview.removeAttribute("src");
    imagePreviewWrap.classList.add("hidden");
  }
}

imageFileInput.addEventListener("change", event => {
  const file = event.target.files[0];
  if (!file) return;
  if (!["image/jpeg", "image/png", "image/gif", "image/webp"].includes(file.type)) {
    showToast("仅支持 JPG、PNG、GIF、WebP 图片");
    event.target.value = "";
    return;
  }
  if (file.size > MAX_IMAGE_BYTES) {
    showToast("图片不能超过 5 MB");
    event.target.value = "";
    return;
  }
  const reader = new FileReader();
  reader.onload = () => {
    state.imageData = reader.result;
    state.removeImage = false;
    imagePreview.src = reader.result;
    imagePreviewWrap.classList.remove("hidden");
  };
  reader.onerror = () => showToast("图片读取失败，请重试");
  reader.readAsDataURL(file);
});

document.querySelector("#removeImage").addEventListener("click", () => {
  state.imageData = null;
  state.removeImage = Boolean(state.existingImageUrl);
  imageFileInput.value = "";
  imagePreview.removeAttribute("src");
  imagePreviewWrap.classList.add("hidden");
});

document.querySelector("#searchButton").addEventListener("click", loadItems);
document.querySelector("#keyword").addEventListener("keydown", event => { if (event.key === "Enter") loadItems(); });
document.querySelector("#clearButton").addEventListener("click", () => {
  document.querySelector("#keyword").value = "";
  document.querySelector("#categoryFilter").value = "";
  document.querySelector("#statusFilter").value = "AVAILABLE";
  document.querySelector("#minPrice").value = "";
  document.querySelector("#maxPrice").value = "";
  loadItems();
});

document.querySelectorAll(".nav-item").forEach(button => button.addEventListener("click", () => {
  selectView(button.dataset.view);
  loadItems();
}));

document.querySelector("#logoutButton").addEventListener("click", async () => {
  await api("/api/logout", { method:"POST" });
  state.user = null;
  document.querySelector("#workspaceView").classList.add("hidden");
  document.querySelector("#authView").classList.remove("hidden");
  switchAuth("login");
});

const itemDialog = document.querySelector("#itemDialog");
document.querySelector("#publishButton").addEventListener("click", () => openItemDialog());
document.querySelector("#closeDialog").addEventListener("click", () => itemDialog.close());
document.querySelector("#cancelDialog").addEventListener("click", () => itemDialog.close());

async function openItemDialog(item) {
  state.editingId = item?.id || null;
  document.querySelector("#dialogTitle").textContent = item ? "编辑物品信息" : "发布闲置物品";
  const form = document.querySelector("#itemForm");
  form.reset();
  resetImageEditor(item);
  document.querySelector("#itemError").textContent = "";
  if (item) {
    form.elements.name.value = item.name;
    form.elements.categoryId.value = item.categoryId;
    form.elements.price.value = item.price;
    form.elements.tags.value = item.tags.join(", ");
    form.elements.description.value = item.description || "";
  }
  itemDialog.showModal();
}

document.querySelector("#itemForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    const form = event.currentTarget;
    const url = state.editingId ? `/api/items/${state.editingId}` : "/api/items";
    const body = formBody(form);
    if (state.imageData) body.set("image", state.imageData);
    if (state.removeImage) body.set("removeImage", "true");
    await api(url, { method: state.editingId ? "PUT" : "POST", body });
    itemDialog.close();
    showToast(state.editingId ? "物品已更新" : "物品发布成功");
    await loadItems();
  } catch (error) {
    document.querySelector("#itemError").textContent = error.message;
  }
});

const reviewDialog = document.querySelector("#reviewDialog");
document.querySelector("#closeReview").addEventListener("click", () => reviewDialog.close());
document.querySelector("#cancelReview").addEventListener("click", () => reviewDialog.close());

function openReviewDialog(flow) {
  state.reviewFlowId = flow.id;
  document.querySelector("#reviewTarget").textContent =
    flow.role === "买家" ? flow.sellerName : flow.buyerName;
  document.querySelector("#reviewForm").reset();
  document.querySelector("#reviewError").textContent = "";
  reviewDialog.showModal();
}

const refundDialog = document.querySelector("#refundDialog");
document.querySelector("#closeRefund").addEventListener("click", () => refundDialog.close());
document.querySelector("#cancelRefund").addEventListener("click", () => refundDialog.close());

function openRefundDialog(flow) {
  state.refundFlowId = flow.id;
  document.querySelector("#refundItem").textContent = flow.itemName;
  document.querySelector("#refundForm").reset();
  document.querySelector("#refundError").textContent = "";
  refundDialog.showModal();
}

document.querySelector("#refundForm").addEventListener("submit", async event => {
  event.preventDefault();
  const form = event.currentTarget;
  try {
    await api(`/api/flows/${state.refundFlowId}/refund`,
      { method: "POST", body: formBody(form) });
    refundDialog.close();
    showToast("退货退款成功，物品已重新上架");
    await loadItems();
  } catch (error) {
    document.querySelector("#refundError").textContent = error.message;
  }
});

document.querySelector("#reviewForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    await api(`/api/flows/${state.reviewFlowId}/review`, {
      method: "POST",
      body: formBody(event.currentTarget)
    });
    reviewDialog.close();
    showToast("评价已提交，对方信用分已更新");
    await refreshMe();
    await loadItems();
  } catch (error) {
    document.querySelector("#reviewError").textContent = error.message;
  }
});

document.querySelector("#categoryForm").addEventListener("submit", async event => {
  event.preventDefault();
  const form = event.currentTarget;
  try {
    await api("/api/admin/categories", { method: "POST", body: formBody(form) });
    form.reset();
    document.querySelector("#categoryError").textContent = "";
    showToast("分类已新增");
    await loadAdmin();
  } catch (error) {
    document.querySelector("#categoryError").textContent = error.message;
  }
});

document.querySelector("#profileForm").addEventListener("submit", async event => {
  event.preventDefault();
  try {
    const form = event.currentTarget;
    state.user = { ...state.user, ...await api("/api/profile",
      { method: "POST", body: formBody(form) }) };
    document.querySelector("#profileName").textContent = state.user.nickname;
    document.querySelector("#profileError").textContent = "";
    showToast("资料已更新");
    await loadProfile();
  } catch (error) {
    document.querySelector("#profileError").textContent = error.message;
  }
});

document.querySelector("#passwordForm").addEventListener("submit", async event => {
  event.preventDefault();
  const form = event.currentTarget;
  try {
    await api("/api/profile/password", { method: "POST", body: formBody(form) });
    form.reset();
    document.querySelector("#passwordError").textContent = "";
    showToast("密码已更新");
  } catch (error) {
    document.querySelector("#passwordError").textContent = error.message;
  }
});

document.querySelector("#itemsGrid").addEventListener("click", async event => {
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
        await api(`/api/items/${id}/reserve`, { method:"POST" });
        showToast("预订成功，可在“我的交易”中查看");
        await loadItems();
        break;
      case "purchase":
        if (!confirm("确定购买这件物品吗？确认后物品将标记为已售出。")) return;
        await api(`/api/items/${id}/purchase`, { method:"POST" });
        showToast("购买成功，可在“我的交易”中查看");
        await refreshMe();
        await loadItems();
        break;
      case "cancel-flow":
        if (!confirm("确定取消该待处理交易吗？取消会按爽约扣 2 分信用。")) return;
        await api(`/api/flows/${id}/cancel`, { method:"POST" });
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
      case "admin-remove":
        if (!confirm("确定下架该物品吗？其待处理交易会一并取消。")) return;
        await api(`/api/admin/items/${id}/remove`, { method:"POST" });
        showToast("物品已下架");
        await loadAdmin();
        break;
      case "delete-category":
        if (!confirm("确定删除该分类吗？")) return;
        await api(`/api/admin/categories/${id}/delete`, { method:"POST" });
        showToast("分类已删除");
        await loadAdmin();
        break;
      case "edit": {
        const items = await api("/api/items/mine");
        const item = items.find(candidate => candidate.id === id);
        if (item) openItemDialog(item);
        break;
      }
      case "remove":
        if (!confirm("确定下架这件物品吗？")) return;
        await api(`/api/items/${id}/remove`, { method:"POST" });
        showToast("物品已下架");
        await loadItems();
        break;
    }
  } catch (error) {
    showToast(error.message);
  }
});

document.querySelector("#adminPanel").addEventListener("click", async event => {
  const button = event.target.closest("[data-action]");
  if (!button) return;
  const id = Number(button.dataset.id);
  try {
    if (button.dataset.action === "admin-remove") {
      if (!confirm("确定下架该物品吗？其待处理交易会一并取消。")) return;
      await api(`/api/admin/items/${id}/remove`, { method:"POST" });
      showToast("物品已下架");
      await loadAdmin();
    } else if (button.dataset.action === "delete-category") {
      if (!confirm("确定删除该分类吗？")) return;
      await api(`/api/admin/categories/${id}/delete`, { method:"POST" });
      showToast("分类已删除");
      await loadAdmin();
    }
  } catch (error) {
    showToast(error.message);
  }
});

(async () => {
  try {
    state.user = await api("/api/me");
    if (state.user.id) await enterWorkspace();
  } catch (error) {
    console.error(error);
  }
})();
