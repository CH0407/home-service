package com.homeservice.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端数据查看与导出的只读查询仓储。
 *
 * <p>数据集表名、列表达式、排序字段全部来自服务端白名单，调用方只传入过滤值、
 * 分页参数与排序方向；所有过滤值仍走 PreparedStatement 绑定，避免 SQL 注入。
 * 导出使用流式 ResultSet 逐行读取，避免一次性把大结果集加载进内存。</p>
 */
@Repository
@Profile("!standalone")
@RequiredArgsConstructor
public class DataCenterQueryRepository {

    private final JdbcTemplate jdbcTemplate;

    public long count(String table, String whereClause, List<Object> params) {
        String sql = "SELECT COUNT(*) FROM " + table + whereClause;
        Long count = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
        return count == null ? 0L : count;
    }

    public List<Map<String, Object>> queryPage(String table, String selectClause, String whereClause,
                                               String orderByClause, List<Object> params,
                                               List<String> keys, int limit, long offset) {
        String sql = "SELECT " + selectClause + " FROM " + table + whereClause + orderByClause
                + " LIMIT ? OFFSET ?";
        List<Object> allParams = new ArrayList<>(params);
        allParams.add(limit);
        allParams.add(offset);
        return jdbcTemplate.query(sql, ps -> bind(ps, allParams), (rs, rowNum) -> mapRow(rs, keys));
    }

    /** 流式读取导出数据；每行回调一次，SQL 仍带单次上限兜底。 */
    public void stream(String table, String selectClause, String whereClause, String orderByClause,
                       List<Object> params, List<String> keys, int limit, RowHandler handler) throws IOException {
        String sql = "SELECT " + selectClause + " FROM " + table + whereClause + orderByClause + " LIMIT ?";
        List<Object> allParams = new ArrayList<>(params);
        allParams.add(limit);
        try {
            jdbcTemplate.query(con -> {
                PreparedStatement ps = con.prepareStatement(
                        sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
                // MySQL Connector/J 流式读取开关：逐行返回，避免大导出占用大量堆内存
                ps.setFetchSize(Integer.MIN_VALUE);
                bind(ps, allParams);
                return ps;
            }, (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                Map<String, Object> row = mapRow(rs, keys);
                try {
                    handler.handle(row);
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            });
        } catch (UncheckedIOException ex) {
            throw ex.getCause();
        }
    }

    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private Map<String, Object> mapRow(ResultSet rs, List<String> keys) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int columnCount = meta.getColumnCount();
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < keys.size(); i++) {
            row.put(keys.get(i), i < columnCount ? rs.getObject(i + 1) : null);
        }
        return row;
    }

    @FunctionalInterface
    public interface RowHandler {
        void handle(Map<String, Object> row) throws IOException;
    }
}
