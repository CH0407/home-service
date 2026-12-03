package com.homeservice.common;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * 分页返回结构 { records, total, page, pageSize }，与前端约定一致。
 */
public record PageResult<T>(List<T> records, long total, int page, int pageSize) {

    public static <E, T> PageResult<T> from(Page<E> source, Function<E, T> mapper) {
        return new PageResult<>(
                source.getContent().stream().map(mapper).toList(),
                source.getTotalElements(),
                source.getNumber() + 1,
                source.getSize());
    }
}
