import { $, escapeHtml } from "../core/dom.js";
import { categoryName, state } from "../core/state.js";

/** 资源广场 / 我的收藏 / 我的发布 共用的物品卡片渲染。 */
export function renderItems(items) {
  $("#resultCount").textContent = items.length;
  const grid = $("#itemsGrid");
  if (!items.length) {
    grid.innerHTML = `<div class="empty-state"><div><div style="font-size:38px;margin-bottom:10px">◇</div><strong>暂无相关物品</strong><p>试试调整筛选条件，或成为第一个分享者。</p></div></div>`;
    return;
  }
  grid.innerHTML = items.map(item => {
    const tags = item.tags.slice(0, 3)
      .map(tag => `<span class="tag">${escapeHtml(tag)}</span>`).join("");
    const price = item.price === 0
      ? '<span class="price free">免费 / 交换</span>'
      : `<span class="price">${item.price.toFixed(2)} <small>元</small></span>`;
    const media = item.hasImage
      ? `<img class="item-image" src="${item.imageUrl}" alt="${escapeHtml(item.name)}" loading="lazy">`
      : '<div class="item-image placeholder">◇</div>';
    return `<article class="item-card ${state.view === "mine" ? "mine" : ""}">
      ${media}
      <div class="card-top"><span class="category-chip">${escapeHtml(categoryName(item.categoryId))}</span><span class="status-dot">${item.statusName}</span></div>
      <h3>${escapeHtml(item.name)}</h3>
      <p class="item-description">${escapeHtml(item.description || "暂无描述")}</p>
      <div class="card-bottom"><div>${price}</div><div class="tag-list">${tags}</div></div>
      ${itemActions(item)}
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
  const reserve = item.status === "AVAILABLE"
    ? `<button data-action="reserve" data-id="${item.id}">预订</button>` : "";
  const buy = (item.status === "AVAILABLE" || item.status === "RESERVED")
    ? `<button class="primary" data-action="purchase" data-id="${item.id}">购买</button>` : "";
  return `<div class="item-actions">${favorite}${reserve}${buy}</div>`;
}
