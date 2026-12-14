import { api, formBody } from "./core/api.js";
import { $, showToast } from "./core/dom.js";
import { MAX_IMAGE_BYTES, state } from "./core/state.js";

const itemDialog = $("#itemDialog");
const reviewDialog = $("#reviewDialog");
const refundDialog = $("#refundDialog");
const imageFileInput = $("#imageFile");
const imagePreviewWrap = $("#imagePreviewWrap");
const imagePreview = $("#imagePreview");

/** 打开发布 / 编辑物品弹窗。 */
export function openItemDialog(item) {
  state.editingId = item?.id || null;
  $("#dialogTitle").textContent = item ? "编辑物品信息" : "发布闲置物品";
  const form = $("#itemForm");
  form.reset();
  resetImageEditor(item);
  $("#itemError").textContent = "";
  if (item) {
    form.elements.name.value = item.name;
    form.elements.categoryId.value = item.categoryId;
    form.elements.price.value = item.price;
    form.elements.tags.value = item.tags.join(", ");
    form.elements.description.value = item.description || "";
  }
  itemDialog.showModal();
}

/** 打开评价弹窗。 */
export function openReviewDialog(flow) {
  state.reviewFlowId = flow.id;
  $("#reviewTarget").textContent = flow.role === "买家" ? flow.sellerName : flow.buyerName;
  $("#reviewForm").reset();
  $("#reviewError").textContent = "";
  reviewDialog.showModal();
}

/** 打开退货弹窗。 */
export function openRefundDialog(flow) {
  state.refundFlowId = flow.id;
  $("#refundItem").textContent = flow.itemName;
  $("#refundForm").reset();
  $("#refundError").textContent = "";
  refundDialog.showModal();
}

/**
 * 绑定物品 / 评价 / 退货三个弹窗的事件。
 *
 * @param {{refresh: Function, refreshMe: Function}} callbacks 保存成功后的刷新动作
 */
export function initDialogs({ refresh, refreshMe }) {
  $("#publishButton").addEventListener("click", () => openItemDialog());
  $("#closeDialog").addEventListener("click", () => itemDialog.close());
  $("#cancelDialog").addEventListener("click", () => itemDialog.close());
  $("#closeReview").addEventListener("click", () => reviewDialog.close());
  $("#cancelReview").addEventListener("click", () => reviewDialog.close());
  $("#closeRefund").addEventListener("click", () => refundDialog.close());
  $("#cancelRefund").addEventListener("click", () => refundDialog.close());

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

  $("#removeImage").addEventListener("click", () => {
    state.imageData = null;
    state.removeImage = Boolean(state.existingImageUrl);
    imageFileInput.value = "";
    imagePreview.removeAttribute("src");
    imagePreviewWrap.classList.add("hidden");
  });

  $("#itemForm").addEventListener("submit", async event => {
    event.preventDefault();
    try {
      const url = state.editingId ? `/api/items/${state.editingId}` : "/api/items";
      const body = formBody(event.currentTarget);
      if (state.imageData) body.set("image", state.imageData);
      if (state.removeImage) body.set("removeImage", "true");
      await api(url, { method: state.editingId ? "PUT" : "POST", body });
      itemDialog.close();
      showToast(state.editingId ? "物品已更新" : "物品发布成功");
      await refresh();
    } catch (error) {
      $("#itemError").textContent = error.message;
    }
  });

  $("#reviewForm").addEventListener("submit", async event => {
    event.preventDefault();
    try {
      await api(`/api/flows/${state.reviewFlowId}/review`, {
        method: "POST",
        body: formBody(event.currentTarget)
      });
      reviewDialog.close();
      showToast("评价已提交，对方信用分已更新");
      await refreshMe();
      await refresh();
    } catch (error) {
      $("#reviewError").textContent = error.message;
    }
  });

  $("#refundForm").addEventListener("submit", async event => {
    event.preventDefault();
    try {
      await api(`/api/flows/${state.refundFlowId}/refund`, {
        method: "POST",
        body: formBody(event.currentTarget)
      });
      refundDialog.close();
      showToast("退货退款成功，物品已重新上架");
      await refresh();
    } catch (error) {
      $("#refundError").textContent = error.message;
    }
  });
}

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
