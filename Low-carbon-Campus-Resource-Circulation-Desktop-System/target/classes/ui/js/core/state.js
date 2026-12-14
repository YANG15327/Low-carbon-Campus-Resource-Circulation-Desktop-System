/** 全局视图状态与页面元数据。 */
export const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

export const state = {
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

export const VIEW_META = {
  browse: { title: "资源广场", eyebrow: "DISCOVER & SHARE", label: "件可循环物品" },
  favorites: { title: "我的收藏", eyebrow: "SAVED ITEMS", label: "件已收藏物品" },
  flows: { title: "我的交易", eyebrow: "EXCHANGE LOG", label: "条交易记录" },
  mine: { title: "我的发布", eyebrow: "MY CIRCULATION", label: "件已发布物品" },
  profile: { title: "个人中心", eyebrow: "MY ACCOUNT", label: "项个人数据" },
  stats: { title: "数据统计", eyebrow: "IMPACT REPORT", label: "项统计指标" },
  admin: { title: "管理员后台", eyebrow: "ADMIN CONSOLE", label: "项管理数据" }
};

export function categoryName(id) {
  return state.categories.find(category => category.id === id)?.name || "其他";
}
