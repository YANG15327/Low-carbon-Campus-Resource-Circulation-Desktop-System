/** 统一的接口请求封装：非 2xx 时抛出带服务端提示的错误。 */
export async function api(url, options = {}) {
  const response = await fetch(url, options);
  const text = await response.text();
  let data = {};
  if (text) {
    try {
      data = JSON.parse(text);
    } catch (error) {
      throw new Error("服务器返回格式不正确");
    }
  }
  if (!response.ok) {
    throw new Error(data.error || "操作失败");
  }
  return data;
}

/** 把表单转换为 application/x-www-form-urlencoded 请求体。 */
export function formBody(form) {
  return new URLSearchParams(new FormData(form));
}
