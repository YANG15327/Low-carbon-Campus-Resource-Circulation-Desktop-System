/** DOM 查询与通用 UI 小工具。 */
export const $ = selector => document.querySelector(selector);
export const $$ = selector => [...document.querySelectorAll(selector)];

/** 转义用户输入，避免插入 HTML 时产生 XSS。 */
export function escapeHtml(value) {
  const div = document.createElement("div");
  div.textContent = value == null ? "" : value;
  return div.innerHTML;
}

let toastTimer;
export function showToast(message) {
  const toast = $("#toast");
  if (!toast) return;
  toast.textContent = message;
  toast.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove("show"), 2200);
}

/** 星级展示：实心星 + 空心星。 */
export function stars(rating) {
  return "★".repeat(rating) + "☆".repeat(Math.max(0, 5 - rating));
}
