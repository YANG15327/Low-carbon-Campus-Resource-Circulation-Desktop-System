import { $, $$ } from "../core/dom.js";

/** 登录 / 注册页签切换。 */
export function switchAuth(type) {
  $$(".auth-tab").forEach(tab => tab.classList.toggle("active", tab.dataset.auth === type));
  $("#loginForm").classList.toggle("hidden", type !== "login");
  $("#registerForm").classList.toggle("hidden", type !== "register");
  $("#authTitle").textContent = type === "login" ? "欢迎回来" : "加入循环校园";
}
