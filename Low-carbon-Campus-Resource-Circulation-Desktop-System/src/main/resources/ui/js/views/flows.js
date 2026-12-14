import { $, escapeHtml, stars } from "../core/dom.js";
import { state } from "../core/state.js";

/** 我的交易列表：状态、角色、退货与互评信息。 */
export function renderFlows(flows) {
  state.flows = flows;
  $("#resultCount").textContent = flows.length;
  const grid = $("#itemsGrid");
  if (!flows.length) {
    grid.innerHTML = `<div class="empty-state"><div><div style="font-size:38px;margin-bottom:10px">⇄</div><strong>暂无交易记录</strong><p>预订或购买物品后，可在这里跟踪流转状态。</p></div></div>`;
    return;
  }
  grid.innerHTML = flows.map(flow => {
    const counterpart = flow.role === "买家" ? flow.sellerName : flow.buyerName;
    const actions = [];
    if (flow.status === "PENDING") {
      actions.push(`<button class="danger" data-action="cancel-flow" data-id="${flow.id}">取消交易</button>`);
    }
    if (flow.refundable) {
      actions.push(`<button data-action="refund-flow" data-id="${flow.id}">退货退款（剩 ${Math.max(0, flow.refundDaysLeft)} 天）</button>`);
    }
    if (flow.status === "COMPLETED" && !flow.reviewed && !flow.refunded) {
      actions.push(`<button class="primary" data-action="review-flow" data-id="${flow.id}">评价对方</button>`);
    }
    const reviews = (flow.reviews || []).map(review =>
      `<div class="review-line"><strong>${escapeHtml(review.reviewerName)}</strong> <span class="stars">${stars(review.rating)}</span><span>${escapeHtml(review.comment || "未填写评语")}</span></div>`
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
