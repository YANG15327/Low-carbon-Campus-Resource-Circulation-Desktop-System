package com.campus.recycle.service;

import com.campus.recycle.dao.CategoryDao;
import com.campus.recycle.dao.ItemDao;
import com.campus.recycle.dao.ItemImageDao;
import com.campus.recycle.dao.UserDao;
import com.campus.recycle.exception.NotFoundException;
import com.campus.recycle.exception.PermissionDeniedException;
import com.campus.recycle.exception.ValidationException;
import com.campus.recycle.model.Item;
import com.campus.recycle.model.ItemImage;
import com.campus.recycle.model.ItemSearchCriteria;
import com.campus.recycle.model.ItemStatus;
import com.campus.recycle.util.TransactionTemplate;
import com.campus.recycle.util.Validator;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 闲置物品业务逻辑：发布、修改、下架、检索。
 *
 * <p>负责物品字段校验、卖家 / 分类存在性校验，以及操作权限（仅发布者本人）
 * 校验。</p>
 */
public class ItemService {

    /** 物品图片大小上限：5 MB。 */
    public static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private final ItemDao itemDao;
    private final CategoryDao categoryDao;
    private final UserDao userDao;
    private final ItemImageDao itemImageDao;

    public ItemService(ItemDao itemDao, CategoryDao categoryDao, UserDao userDao) {
        this(itemDao, categoryDao, userDao, new ItemImageDao());
    }

    public ItemService(ItemDao itemDao, CategoryDao categoryDao, UserDao userDao,
                       ItemImageDao itemImageDao) {
        this.itemDao = itemDao;
        this.categoryDao = categoryDao;
        this.userDao = userDao;
        this.itemImageDao = itemImageDao;
    }

    /** 发布闲置物品。 */
    public Item publish(int sellerId, int categoryId, String name, String description,
                        double price, List<String> tags) {
        return publish(sellerId, categoryId, name, description, price, tags, null);
    }

    /** 发布闲置物品，可同时上传一张图片。 */
    public Item publish(int sellerId, int categoryId, String name, String description,
                        double price, List<String> tags, byte[] imageData) {
        return TransactionTemplate.execute(() -> {
            validateItemFields(name, description, price);
            requireUser(sellerId);
            requireCategory(categoryId);
            String imageType = imageData == null ? null : validateImage(imageData);

            Item item = new Item(null, sellerId, categoryId, name, description, price,
                    ItemStatus.AVAILABLE, tags, null, null);
            int id = itemDao.insert(item);
            if (imageData != null) {
                itemImageDao.save(id, imageType, imageData);
            }
            return itemDao.findById(id).orElseThrow(() -> new NotFoundException("物品创建失败"));
        });
    }

    /** 修改物品（仅发布者本人，全量更新）。 */
    public Item update(int itemId, int operatorId, int categoryId, String name,
                       String description, double price, List<String> tags) {
        return update(itemId, operatorId, categoryId, name, description, price, tags, null, false);
    }

    /** 修改物品，可替换图片；{@code removeImage} 为 true 时清除已有图片。 */
    public Item update(int itemId, int operatorId, int categoryId, String name,
                       String description, double price, List<String> tags,
                       byte[] imageData, boolean removeImage) {
        Item existing = requireItem(itemId);
        requireOwner(existing, operatorId);
        return TransactionTemplate.execute(() -> {
            validateItemFields(name, description, price);
            requireCategory(categoryId);
            String imageType = imageData == null ? null : validateImage(imageData);

            Item updated = new Item(existing.getId(), existing.getSellerId(), categoryId,
                    name, description, price, existing.getStatus(), tags,
                    existing.getCreatedAt(), null);
            itemDao.update(updated);
            if (imageData != null) {
                itemImageDao.save(itemId, imageType, imageData);
            } else if (removeImage) {
                itemImageDao.deleteByItemId(itemId);
            }
            return itemDao.findById(itemId).orElseThrow();
        });
    }

    /** 上传或替换物品图片（仅发布者本人）。 */
    public void saveImage(int itemId, int operatorId, byte[] imageData) {
        Item item = requireItem(itemId);
        requireOwner(item, operatorId);
        itemImageDao.save(itemId, validateImage(imageData), imageData);
    }

    public Optional<ItemImage> findImage(int itemId) {
        return itemImageDao.findByItemId(itemId);
    }

    /** 清除物品图片（仅发布者本人）。 */
    public void removeImage(int itemId, int operatorId) {
        Item item = requireItem(itemId);
        requireOwner(item, operatorId);
        itemImageDao.deleteByItemId(itemId);
    }

    /** 下架物品（软删除：状态置为 REMOVED，仅发布者本人）。 */
    public void remove(int itemId, int operatorId) {
        Item existing = requireItem(itemId);
        requireOwner(existing, operatorId);
        itemDao.updateStatus(itemId, ItemStatus.REMOVED);
    }

    /** 按条件检索物品。 */
    public List<Item> search(ItemSearchCriteria criteria) {
        if (criteria == null) {
            return itemDao.findAll();
        }
        return itemDao.search(criteria);
    }

    public Optional<Item> findById(int itemId) {
        return itemDao.findById(itemId);
    }

    /** 批量查询物品，供流转列表等场景一次性加载。 */
    public Map<Integer, Item> findByIds(Collection<Integer> itemIds) {
        return itemDao.findByIds(itemIds);
    }

    private void validateItemFields(String name, String description, double price) {
        Validator.requireText(name, "物品名称", 50);
        if (description != null && description.length() > 500) {
            throw new ValidationException("物品描述长度不能超过 500 个字符");
        }
        Validator.requirePrice(price);
    }

    /** 校验图片大小与真实格式，返回检测出的 MIME 类型。 */
    private String validateImage(byte[] imageData) {
        if (imageData == null || imageData.length == 0) {
            throw new ValidationException("图片内容不能为空");
        }
        if (imageData.length > MAX_IMAGE_BYTES) {
            throw new ValidationException("图片不能超过 5 MB");
        }
        String contentType = detectImageType(imageData);
        if (contentType == null) {
            throw new ValidationException("仅支持 JPG、PNG、GIF、WebP 格式的图片");
        }
        return contentType;
    }

    private static String detectImageType(byte[] data) {
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G'
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return "image/png";
        }
        if (data.length >= 6
                && data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8'
                && (data[4] == '7' || data[4] == '9') && data[5] == 'a') {
            return "image/gif";
        }
        if (data.length >= 12
                && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private Item requireItem(int itemId) {
        return itemDao.findById(itemId)
                .orElseThrow(() -> new NotFoundException("物品不存在: id=" + itemId));
    }

    private void requireUser(int userId) {
        if (userDao.findById(userId).isEmpty()) {
            throw new NotFoundException("用户不存在: id=" + userId);
        }
    }

    private void requireCategory(int categoryId) {
        if (categoryDao.findById(categoryId).isEmpty()) {
            throw new NotFoundException("分类不存在: id=" + categoryId);
        }
    }

    private void requireOwner(Item item, int operatorId) {
        if (item.getSellerId() != operatorId) {
            throw new PermissionDeniedException("无权操作他人发布的物品");
        }
    }
}
