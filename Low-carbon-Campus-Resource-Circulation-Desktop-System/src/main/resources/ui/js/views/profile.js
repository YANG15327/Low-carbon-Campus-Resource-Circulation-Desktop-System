import { $, escapeHtml, stars } from "../core/dom.js";

/** 侧边栏信用分徽标。 */
export function updateCreditBadge(score) {
  const sideCredit = $("#sideCredit");
  const sideBar = $("#sideCreditBar");
  const clamped = Math.max(0, Math.min(100, Number(score) || 0));
  sideCredit.textContent = clamped;
  sideBar.style.width = clamped + "%";
  sideBar.classList.toggle("low", clamped < 80);
}

/** 个人中心：信用分、统计、资料表单与收到的评价。 */
export function renderProfile(profile) {
  const user = profile.user;
  updateCreditBadge(user.creditScore);
  $("#profileName").textContent = user.nickname;
  $("#profileRole").textContent = user.role;

  const score = Math.max(0, Math.min(100, user.creditScore));
  $("#creditScore").textContent = score;
  $("#creditBar").style.width = score + "%";
  $("#creditBar").classList.toggle("low", score < 80);
  $("#creditLevel").textContent = user.creditLevel;
  $("#creditLevel").className = "credit-level " +
    (score < 80 ? "restricted" : score >= 90 ? "excellent" : "good");
  $("#creditName").textContent =
    score < 80 ? "信用受限" : score >= 90 ? "信用优秀" : "信用良好";
  $("#creditHint").textContent = score < 80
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
  $("#profileStats").innerHTML = stats.map(([label, value, unit]) =>
    `<div class="stat-card"><span>${label}</span><strong>${value}</strong><small>${unit}</small></div>`
  ).join("");

  const form = $("#profileForm");
  form.elements.username.value = user.username;
  form.elements.nickname.value = user.nickname === user.username ? "" : user.nickname;
  form.elements.email.value = user.email || "";

  $("#reviewSummary").textContent = profile.reviewCount
    ? `${profile.reviewCount} 条评价 · 平均 ${profile.averageRating.toFixed(1)} 分`
    : "暂无评价";
  $("#profileReviews").innerHTML = profile.reviews.length
    ? profile.reviews.map(review => `<div class="review-line">
        <strong>${escapeHtml(review.reviewerName)}</strong>
        <span class="stars">${stars(review.rating)}</span>
        <span>${escapeHtml(review.comment || "未填写评语")}</span>
        <small>${escapeHtml(review.createdAt)}</small>
      </div>`).join("")
    : '<div class="empty-state">还没有收到评价，完成交易后即可获得评价。</div>';
}
