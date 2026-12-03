package com.homeservice.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * 分页参数归一：page 默认 1、pageSize 默认 20、最大 50，非法返回 10001。
 */
public final class PageSupport {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private PageSupport() {
    }

    public static Pageable of(Integer page, Integer pageSize) {
        return of(page, pageSize, Sort.unsorted());
    }

    public static Pageable of(Integer page, Integer pageSize, Sort sort) {
        int p = page == null ? 1 : page;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (p < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BizException(10001, "分页参数不合法：page 需大于等于 1，pageSize 需在 1-50 之间");
        }
        return PageRequest.of(p - 1, size, sort);
    }
}
