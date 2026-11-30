package com.campus.recycle.model;

import java.util.Arrays;

/** 物品图片（不可变值对象，二进制数据做防御性拷贝）。 */
public final class ItemImage {

    private final String contentType;
    private final byte[] data;

    public ItemImage(String contentType, byte[] data) {
        if (contentType == null || contentType.isBlank()) {
            throw new IllegalArgumentException("图片类型不能为空");
        }
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("图片内容不能为空");
        }
        this.contentType = contentType;
        this.data = Arrays.copyOf(data, data.length);
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return Arrays.copyOf(data, data.length);
    }
}
