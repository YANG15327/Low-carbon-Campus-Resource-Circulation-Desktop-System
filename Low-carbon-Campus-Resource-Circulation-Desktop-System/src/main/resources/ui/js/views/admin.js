import { $, escapeHtml } from "../core/dom.js";
import { categoryName, state } from "../core/state.js";

/** 管理员后台：用户表、物品表与分类维护。 */
export function renderAdmin(users, items) {
  $("#adminUserCount").textContent = `${users.length} 位用户`;
  $("#adminUsers").innerHTML = `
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

  $("#adminItems").innerHTML = items.length ? `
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

  $("#adminCategories").innerHTML = state.categories.map(category => `
    <div class="admin-row">
      <div><strong>${escapeHtml(category.name)}</strong><span>${escapeHtml(category.description || "暂无描述")}</span></div>
      <button class="table-action danger" data-action="delete-category" data-id="${category.id}">删除</button>
    </div>`).join("");
}
