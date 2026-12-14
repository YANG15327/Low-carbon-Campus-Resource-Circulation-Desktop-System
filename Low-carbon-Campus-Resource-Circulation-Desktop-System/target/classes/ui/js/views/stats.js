import { $, escapeHtml } from "../core/dom.js";

/** 数据统计页：指标卡、分类柱状图与数据表。 */
export function renderStats(stats) {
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
  $("#statCards").innerHTML = cards.map(([label, value, unit]) =>
    `<div class="stat-card"><span>${label}</span><strong>${value}</strong><small>${unit}</small></div>`
  ).join("");

  $("#statsScopeHint").textContent = isPlatform
    ? "全平台统计（管理员可见）：包含所有用户与物品数据。"
    : "以下仅统计你自己的数据，全平台数据由管理员查看。";
  $("#statsPanelTitle").textContent = isPlatform
    ? "全平台分类流转统计" : "我的分类流转统计";
  $("#legendItem").textContent = isPlatform ? "物品数" : "我发布的物品数";
  $("#legendDone").textContent = isPlatform ? "成交流转数" : "我卖出的次数";

  renderStatChart(stats.categories);
  $("#statTable").innerHTML = `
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
  $("#statChart").innerHTML = categories.map(category => {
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
