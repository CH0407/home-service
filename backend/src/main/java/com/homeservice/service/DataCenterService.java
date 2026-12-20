package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.dto.response.DataColumnResponse;
import com.homeservice.dto.response.DataDatasetResponse;
import com.homeservice.dto.response.DataOptionResponse;
import com.homeservice.repository.DataCenterQueryRepository;
import com.homeservice.security.AuthUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端数据查看与导出服务。
 *
 * <p>仅管理员/超级管理员可使用（由 Controller 的角色校验保证）；所有可查看数据类型、
 * 可筛选字段与可排序列均在服务端白名单内定义，普通用户无入口且后端拒绝访问。</p>
 */
@Service
@Profile("!standalone")
public class DataCenterService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;
    private static final String ORDER_STATUS_COLUMN = "status";
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter EXPORT_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final Map<String, Dataset> DATASETS = buildDatasets();

    private final DataCenterQueryRepository queryRepository;
    private final AuditLogService auditLogService;
    private final long maxExportRows;

    public DataCenterService(DataCenterQueryRepository queryRepository,
                             AuditLogService auditLogService,
                             @Value("${app.data.export-max-rows:100000}") long maxExportRows) {
        this.queryRepository = queryRepository;
        this.auditLogService = auditLogService;
        this.maxExportRows = maxExportRows > 0 ? maxExportRows : 100000L;
    }

    // ------------------------------------------------------------------
    // 元信息与数据查看
    // ------------------------------------------------------------------

    public List<DataDatasetResponse> listDatasets() {
        return DATASETS.values().stream()
                .map(dataset -> new DataDatasetResponse(
                        dataset.code(),
                        dataset.name(),
                        dataset.description(),
                        dataset.searchHint(),
                        dataset.timeLabel(),
                        maxExportRows,
                        dataset.defaultSortBy(),
                        dataset.defaultSortOrder(),
                        dataset.columns().stream().map(ColumnDef::toResponse).toList(),
                        dataset.statusOptions().stream()
                                .map(option -> new DataOptionResponse(option.value(), option.label()))
                                .toList()))
                .toList();
    }

    public PageResult<Map<String, Object>> queryRows(String datasetCode, String keyword, String status,
                                                      LocalDate startDate, LocalDate endDate,
                                                      Integer page, Integer pageSize,
                                                      String sortBy, String sortOrder) {
        Dataset dataset = resolveDataset(datasetCode);
        int pageNo = page == null ? 1 : page;
        int size = pageSize == null ? DEFAULT_PAGE_SIZE : pageSize;
        if (pageNo < 1 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BizException(10001, "分页参数不合法：page 需大于等于 1，pageSize 需在 1-50 之间");
        }

        FilterSql filter = buildFilter(dataset, keyword, status, startDate, endDate);
        ColumnDef sortColumn = resolveSortColumn(dataset, sortBy);
        String direction = resolveSortDirection(sortOrder, dataset.defaultSortOrder());
        String orderBy = buildOrderBy(sortColumn, direction);
        String selectClause = selectClause(dataset.columns());
        List<String> keys = dataset.columns().stream().map(ColumnDef::key).toList();

        long total = queryRepository.count(dataset.table(), filter.whereClause(), filter.params());
        if (total == 0) {
            return new PageResult<>(List.of(), 0, pageNo, size);
        }
        long offset = (long) (pageNo - 1) * size;
        List<Map<String, Object>> rawRows = queryRepository.queryPage(
                dataset.table(), selectClause, filter.whereClause(), orderBy, filter.params(),
                keys, size, offset);
        List<Map<String, Object>> records = rawRows.stream()
                .map(raw -> formatRow(raw, dataset.columns()))
                .toList();
        return new PageResult<>(records, total, pageNo, size);
    }

    // ------------------------------------------------------------------
    // 导出：准备（校验数量、计算文件名、写失败审计）与流式写出
    // ------------------------------------------------------------------

    public ExportPlan prepareExport(String datasetCode, String format, String columns,
                                    String keyword, String status, LocalDate startDate, LocalDate endDate,
                                    String sortBy, String sortOrder, AuthUser operator) {
        Dataset dataset = resolveDataset(datasetCode);
        ExportFormat exportFormat = resolveFormat(format);
        String filterSummary = buildFilterSummary(keyword, status, startDate, endDate);
        try {
            List<ColumnDef> selectedColumns = resolveExportColumns(dataset, columns);
            FilterSql filter = buildFilter(dataset, keyword, status, startDate, endDate);
            ColumnDef sortColumn = resolveSortColumn(dataset, sortBy);
            String direction = resolveSortDirection(sortOrder, dataset.defaultSortOrder());
            String orderBy = buildOrderBy(sortColumn, direction);
            long count = queryRepository.count(dataset.table(), filter.whereClause(), filter.params());
            if (count > maxExportRows) {
                throw new BizException(180001,
                        "筛选结果共 " + count + " 条，超过单次导出上限 " + maxExportRows + " 条，请缩小筛选范围后重试");
            }

            String timestamp = LocalDateTime.now().format(EXPORT_TIMESTAMP);
            String extension = exportFormat.extension();
            String fileName = dataset.name() + "_" + timestamp + "." + extension;
            String asciiFileName = dataset.code().toLowerCase(Locale.ROOT) + "_" + timestamp + "." + extension;
            String contentType = exportFormat == ExportFormat.CSV
                    ? "text/csv;charset=UTF-8"
                    : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            List<DataExportWriter.ExportColumn> exportColumns = selectedColumns.stream()
                    .map(ColumnDef::toExport)
                    .toList();
            return new ExportPlan(dataset.code(), dataset.name(), exportFormat, fileName, asciiFileName,
                    contentType, count, filter.whereClause(), orderBy, filter.params(), exportColumns,
                    operator, filterSummary);
        } catch (BizException ex) {
            auditLogService.recordExport(operator, dataset.code(), dataset.name(), 0,
                    exportFormat.apiValue(), filterSummary, "FAILURE", ex.getMessage());
            throw ex;
        }
    }

    public void writeExport(ExportPlan plan, OutputStream outputStream) {
        Dataset dataset = resolveDataset(plan.datasetCode());
        Map<String, ColumnDef> columnIndex = dataset.columns().stream()
                .collect(Collectors.toMap(ColumnDef::key, column -> column));
        List<ColumnDef> columnDefs = plan.columns().stream()
                .map(column -> columnIndex.get(column.key()))
                .toList();
        String selectClause = selectClause(columnDefs);
        List<String> keys = columnDefs.stream().map(ColumnDef::key).toList();
        int limit = (int) Math.min(maxExportRows, Integer.MAX_VALUE);
        DataExportWriter writer = new DataExportWriter();

        try {
            DataExportWriter.RowProducer producer = consumer -> queryRepository.stream(
                    dataset.table(), selectClause, plan.whereClause(), plan.orderByClause(),
                    plan.params(), keys, limit,
                    rawRow -> consumer.accept(formatRow(rawRow, columnDefs)));
            if (plan.format() == ExportFormat.CSV) {
                writer.writeCsv(outputStream, plan.columns(), producer);
            } else {
                writer.writeXlsx(outputStream, plan.datasetName(), plan.columns(), producer);
            }
            auditLogService.recordExport(plan.operator(), plan.datasetCode(), plan.datasetName(),
                    plan.rowCount(), plan.format().apiValue(), plan.filterSummary(), "SUCCESS", "导出成功");
        } catch (IOException ex) {
            auditLogService.recordExport(plan.operator(), plan.datasetCode(), plan.datasetName(),
                    plan.rowCount(), plan.format().apiValue(), plan.filterSummary(), "FAILURE", "导出失败");
            throw new UncheckedIOException("导出文件生成失败", ex);
        } catch (RuntimeException ex) {
            auditLogService.recordExport(plan.operator(), plan.datasetCode(), plan.datasetName(),
                    plan.rowCount(), plan.format().apiValue(), plan.filterSummary(), "FAILURE", "导出失败");
            throw ex;
        }
    }

    // ------------------------------------------------------------------
    // 查询条件与格式化
    // ------------------------------------------------------------------

    private FilterSql buildFilter(Dataset dataset, String keyword, String status,
                                  LocalDate startDate, LocalDate endDate) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (keyword != null && !keyword.isBlank()) {
            if (dataset.keywordColumns().isEmpty()) {
                throw new BizException(10001, "当前数据类型不支持关键词筛选");
            }
            String lowered = keyword.trim().toLowerCase(Locale.ROOT);
            where.append(" AND (");
            for (int i = 0; i < dataset.keywordColumns().size(); i++) {
                if (i > 0) {
                    where.append(" OR ");
                }
                where.append("LOCATE(?, LOWER(").append(dataset.keywordColumns().get(i)).append(")) > 0");
                params.add(lowered);
            }
            where.append(")");
        }

        if (status != null && !status.isBlank()) {
            if (dataset.statusColumn() == null) {
                throw new BizException(10001, "当前数据类型不支持状态筛选");
            }
            where.append(" AND ").append(dataset.statusColumn()).append(" = ?");
            params.add(status.trim());
        }

        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BizException(10001, "开始日期不能晚于结束日期");
        }
        if (startDate != null) {
            where.append(" AND ").append(dataset.timeColumn()).append(" >= ?");
            params.add(Timestamp.valueOf(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            where.append(" AND ").append(dataset.timeColumn()).append(" < ?");
            params.add(Timestamp.valueOf(endDate.plusDays(1).atStartOfDay()));
        }
        return new FilterSql(where.toString(), params);
    }

    private String buildFilterSummary(String keyword, String status, LocalDate startDate, LocalDate endDate) {
        List<String> parts = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            parts.add("关键词=" + (value.length() > 80 ? value.substring(0, 80) + "..." : value));
        }
        if (status != null && !status.isBlank()) {
            parts.add("状态=" + status.trim());
        }
        if (startDate != null || endDate != null) {
            parts.add("时间=" + (startDate == null ? "不限" : startDate) + "~" + (endDate == null ? "不限" : endDate));
        }
        return parts.isEmpty() ? "无" : String.join("；", parts);
    }

    private List<ColumnDef> resolveExportColumns(Dataset dataset, String columns) {
        if (columns == null || columns.isBlank()) {
            return dataset.columns();
        }
        Set<String> requested = new LinkedHashSet<>();
        for (String item : columns.split(",")) {
            String key = item.trim();
            if (!key.isEmpty()) {
                requested.add(key);
            }
        }
        if (requested.isEmpty()) {
            return dataset.columns();
        }
        List<ColumnDef> selected = new ArrayList<>();
        for (String key : requested) {
            ColumnDef column = dataset.findColumn(key);
            if (column == null) {
                throw new BizException(10001, "导出列不存在：" + key);
            }
            selected.add(column);
        }
        return selected;
    }

    private ColumnDef resolveSortColumn(Dataset dataset, String sortBy) {
        String key = sortBy == null || sortBy.isBlank() ? dataset.defaultSortBy() : sortBy.trim();
        ColumnDef column = dataset.findColumn(key);
        if (column == null || !column.sortable()) {
            throw new BizException(10001, "不支持的排序字段");
        }
        return column;
    }

    private String resolveSortDirection(String sortOrder, String defaultDirection) {
        String value = sortOrder == null || sortOrder.isBlank() ? defaultDirection : sortOrder.trim();
        if ("asc".equalsIgnoreCase(value)) {
            return "ASC";
        }
        if ("desc".equalsIgnoreCase(value)) {
            return "DESC";
        }
        throw new BizException(10001, "排序方向仅支持 asc 或 desc");
    }

    private String buildOrderBy(ColumnDef sortColumn, String direction) {
        StringBuilder sql = new StringBuilder(" ORDER BY ").append(sortColumn.expression()).append(' ').append(direction);
        if (!"id".equals(sortColumn.key())) {
            sql.append(", id ").append(direction);
        }
        return sql.toString();
    }

    private String selectClause(List<ColumnDef> columns) {
        return columns.stream()
                .map(column -> column.expression() + " AS `" + column.key() + "`")
                .collect(Collectors.joining(", "));
    }

    private Map<String, Object> formatRow(Map<String, Object> rawRow, List<ColumnDef> columns) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (ColumnDef column : columns) {
            row.put(column.key(), formatValue(rawRow.get(column.key()), column));
        }
        return row;
    }

    private Object formatValue(Object raw, ColumnDef column) {
        if (raw == null) {
            return "";
        }
        if (!column.labels().isEmpty()) {
            String rawKey = raw instanceof Boolean bool ? (bool ? "1" : "0") : String.valueOf(raw);
            return column.labels().getOrDefault(rawKey, rawKey);
        }
        if (raw instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATETIME_FORMATTER);
        }
        if (raw instanceof LocalDateTime dateTime) {
            return dateTime.format(DATETIME_FORMATTER);
        }
        if (raw instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate().toString();
        }
        if (raw instanceof LocalDate date) {
            return date.toString();
        }
        if (raw instanceof Boolean bool) {
            return bool ? "是" : "否";
        }
        if (raw instanceof BigDecimal) {
            return raw;
        }
        return raw;
    }

    private Dataset resolveDataset(String datasetCode) {
        if (datasetCode == null || datasetCode.isBlank()) {
            throw new BizException(10001, "数据类型不能为空");
        }
        Dataset dataset = DATASETS.get(datasetCode.trim().toUpperCase(Locale.ROOT));
        if (dataset == null) {
            throw new BizException(10001, "不支持的数据类型");
        }
        return dataset;
    }

    private ExportFormat resolveFormat(String format) {
        if (format == null || format.isBlank()) {
            throw new BizException(10001, "请选择导出格式：xlsx 或 csv");
        }
        String value = format.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "xlsx", "excel" -> ExportFormat.XLSX;
            case "csv" -> ExportFormat.CSV;
            default -> throw new BizException(10001, "仅支持导出 Excel(xlsx) 或 CSV 格式");
        };
    }

    // ------------------------------------------------------------------
    // 数据集白名单定义
    // ------------------------------------------------------------------

    private static Map<String, Dataset> buildDatasets() {
        Map<String, String> orderStatus = labels(
                "PENDING_CONFIRM", "待确认", "CONFIRMED", "已确认", "IN_SERVICE", "服务中",
                "COMPLETION_PENDING", "待确认完成", "COMPLETED", "已完成",
                "CANCELLED", "已取消", "REJECTED", "已拒绝");
        Map<String, String> userRole = labels(
                "USER", "客户", "STAFF", "服务人员", "ADMIN", "管理员", "SUPER_ADMIN", "超级管理员");
        Map<String, String> userStatus = labels("ACTIVE", "正常", "RESTRICTED", "受限", "BLOCKED", "已封禁");
        Map<String, String> gender = labels("MALE", "男", "FEMALE", "女", "UNKNOWN", "未知");
        Map<String, String> staffStatus = labels(
                "PENDING_REVIEW", "待审核", "REJECTED", "已驳回", "IDLE", "空闲", "BOOKED", "已预订", "SERVED", "已成交");
        Map<String, String> itemStatus = labels(
                "DRAFT", "草稿", "PENDING_REVIEW", "待审核", "REJECTED", "已驳回", "ON_SALE", "上架", "OFF_SHELF", "下架");
        Map<String, String> pricingType = labels(
                "FIXED", "固定套餐", "HOURLY", "按小时", "AREA", "按面积", "PIECE", "按件", "QUOTE", "询价项目");
        Map<String, String> paymentChannel = labels("WECHAT", "微信支付", "ALIPAY", "支付宝", "MOCK", "模拟支付");
        Map<String, String> paymentStatus = labels(
                "PENDING", "待支付", "SUCCESS", "支付成功", "FAILED", "支付失败", "CLOSED", "已关闭");
        Map<String, String> refundStatus = labels("PROCESSING", "处理中", "SUCCESS", "退款成功", "FAILED", "退款失败");
        Map<String, String> complaintStatus = labels(
                "PENDING", "待处理", "PROCESSING", "处理中", "RESOLVED", "已解决", "CLOSED", "已关闭");
        Map<String, String> complaintType = labels(
                "SERVICE_QUALITY", "服务质量", "SERVICE_ATTITUDE", "服务态度", "LATE_ARRIVAL", "迟到爽约",
                "PRICE_DISPUTE", "费用争议", "OTHER", "其他问题");
        Map<String, String> compensationType = labels("NONE", "不补偿", "RED_PACKET", "现金红包", "COUPON", "优惠券");
        Map<String, String> incomeStatus = labels("PENDING", "待打款", "SETTLED", "已登记打款");
        Map<String, String> appointmentStatus = labels(
                "PENDING_CONFIRM", "待确认", "CONFIRMED", "已确认", "COMPLETED", "已完成",
                "CANCELLED", "已取消", "CONVERTED", "已转订单");
        Map<String, String> auditResult = labels("SUCCESS", "成功", "FAILURE", "失败");
        Map<String, String> yesNo = labels("0", "否", "1", "是");

        Map<String, Dataset> datasets = new LinkedHashMap<>();

        datasets.put("ORDERS", dataset(
                "ORDERS", "订单数据", "上门服务订单主表，可按订单号/联系人/项目/地址搜索",
                "service_order", "created_at", "下单时间", "status", options(orderStatus),
                List.of("order_no", "contact_name", "contact_phone", "item_name_snapshot", "address_text"),
                "订单号 / 联系人 / 电话 / 项目 / 地址", "createdAt", "DESC",
                List.of(
                        col("id", "订单ID", "id", "number", null),
                        col("orderNo", "订单号", "order_no", "text", null),
                        col("itemNameSnapshot", "服务项目", "item_name_snapshot", "text", null),
                        col("contactName", "联系人", "contact_name", "text", null),
                        col("contactPhone", "联系电话", "contact_phone", "text", null),
                        col("addressText", "上门地址", "address_text", "text", null),
                        col("quantity", "数量", "quantity", "number", null),
                        col("totalAmountYuan", "订单金额（元）", "ROUND(total_amount_fen / 100, 2)", "money", null),
                        col("status", "订单状态", ORDER_STATUS_COLUMN, "text", orderStatus),
                        col("staffId", "服务人员ID", "staff_id", "number", null),
                        col("serviceStartAt", "上门时间", "service_start_at", "datetime", null),
                        col("createdAt", "下单时间", "created_at", "datetime", null))));

        datasets.put("USERS", dataset(
                "USERS", "用户数据", "平台注册账号（不包含密码等敏感字段）",
                "sys_user", "created_at", "注册时间", "status", options(userStatus),
                List.of("username", "nickname", "phone"),
                "用户名 / 昵称 / 手机号", "createdAt", "DESC",
                List.of(
                        col("id", "用户ID", "id", "number", null),
                        col("username", "用户名", "username", "text", null),
                        col("nickname", "昵称", "nickname", "text", null),
                        col("phone", "手机号", "phone", "text", null),
                        col("role", "角色", "role", "text", userRole),
                        col("status", "账号状态", "status", "text", userStatus),
                        col("lastLoginAt", "最近登录时间", "last_login_at", "datetime", null),
                        col("createdAt", "注册时间", "created_at", "datetime", null))));

        datasets.put("STAFF", dataset(
                "STAFF", "服务人员数据", "服务人员档案与接单状态",
                "staff", "created_at", "入驻时间", "status", options(staffStatus),
                List.of("name", "phone", "service_type"),
                "姓名 / 电话 / 服务类型", "createdAt", "DESC",
                List.of(
                        col("id", "人员ID", "id", "number", null),
                        col("userId", "关联账号ID", "user_id", "number", null),
                        col("name", "姓名", "name", "text", null),
                        col("gender", "性别", "gender", "text", gender),
                        col("phone", "联系电话", "phone", "text", null),
                        col("serviceType", "服务类型", "service_type", "text", null),
                        col("yearsOfExperience", "从业年限", "years_of_experience", "number", null),
                        col("rating", "评分", "rating", "number", null),
                        col("servedCount", "服务次数", "served_count", "number", null),
                        col("status", "人员状态", "status", "text", staffStatus),
                        col("blockedFlag", "是否拉黑", "blocked_flag", "boolean", yesNo),
                        col("hireDate", "入驻日期", "hire_date", "date", null),
                        col("createdAt", "创建时间", "created_at", "datetime", null))));

        datasets.put("SERVICE_ITEMS", dataset(
                "SERVICE_ITEMS", "服务项目数据", "平台服务项目、价格与上下架状态",
                "service_item", "created_at", "创建时间", "status", options(itemStatus),
                List.of("name", "summary"),
                "项目名称 / 卖点", "createdAt", "DESC",
                List.of(
                        col("id", "项目ID", "id", "number", null),
                        col("categoryId", "分类ID", "category_id", "number", null),
                        col("name", "项目名称", "name", "text", null),
                        col("summary", "项目卖点", "summary", "text", null),
                        col("priceYuan", "单价（元）", "ROUND(price_fen / 100, 2)", "money", null),
                        col("unit", "计价单位", "unit", "text", null),
                        col("pricingType", "计价类型", "pricing_type", "text", pricingType),
                        col("durationMinutes", "标准时长（分钟）", "duration_minutes", "number", null),
                        col("status", "项目状态", "status", "text", itemStatus),
                        col("salesCount", "成交量", "sales_count", "number", null),
                        col("createdAt", "创建时间", "created_at", "datetime", null))));

        datasets.put("PAYMENTS", dataset(
                "PAYMENTS", "支付单数据", "订单支付流水与渠道状态",
                "order_payment", "created_at", "创建时间", "status", options(paymentStatus),
                List.of("payment_no", "external_trade_no"),
                "支付单号 / 渠道交易号", "createdAt", "DESC",
                List.of(
                        col("id", "支付单ID", "id", "number", null),
                        col("paymentNo", "支付单号", "payment_no", "text", null),
                        col("orderId", "订单ID", "order_id", "number", null),
                        col("userId", "付款人ID", "user_id", "number", null),
                        col("channel", "支付渠道", "channel", "text", paymentChannel),
                        col("amountYuan", "支付金额（元）", "ROUND(amount_fen / 100, 2)", "money", null),
                        col("status", "支付状态", "status", "text", paymentStatus),
                        col("paidAt", "支付时间", "paid_at", "datetime", null),
                        col("createdAt", "创建时间", "created_at", "datetime", null))));

        datasets.put("REFUNDS", dataset(
                "REFUNDS", "退款单数据", "订单退款申请与处理结果",
                "order_refund", "created_at", "发起时间", "status", options(refundStatus),
                List.of("refund_no", "reason"),
                "退款单号 / 退款原因", "createdAt", "DESC",
                List.of(
                        col("id", "退款单ID", "id", "number", null),
                        col("refundNo", "退款单号", "refund_no", "text", null),
                        col("orderId", "订单ID", "order_id", "number", null),
                        col("paymentId", "支付单ID", "payment_id", "number", null),
                        col("amountYuan", "退款金额（元）", "ROUND(amount_fen / 100, 2)", "money", null),
                        col("reason", "退款原因", "reason", "text", null),
                        col("status", "退款状态", "status", "text", refundStatus),
                        col("createdAt", "发起时间", "created_at", "datetime", null),
                        col("finishedAt", "完成时间", "finished_at", "datetime", null))));

        datasets.put("COMPLAINTS", dataset(
                "COMPLAINTS", "投诉工单数据", "客户投诉内容、处理状态与补偿信息",
                "complaints", "created_at", "创建时间", "status", options(complaintStatus),
                List.of("description", "solution"),
                "投诉内容 / 解决方案", "createdAt", "DESC",
                List.of(
                        col("id", "工单ID", "id", "number", null),
                        col("orderId", "订单ID", "order_id", "number", null),
                        col("userId", "投诉人ID", "user_id", "number", null),
                        col("staffId", "服务人员ID", "staff_id", "number", null),
                        col("type", "投诉类型", "type", "text", complaintType),
                        col("description", "投诉内容", "description", "text", null),
                        col("status", "处理状态", "status", "text", complaintStatus),
                        col("solution", "解决方案", "solution", "text", null),
                        col("compensationType", "补偿方式", "compensation_type", "text", compensationType),
                        col("compensationYuan", "补偿金额（元）",
                                "ROUND(compensation_amount_fen / 100, 2)", "money", null),
                        col("createdAt", "创建时间", "created_at", "datetime", null),
                        col("handledAt", "处理时间", "handled_at", "datetime", null))));

        datasets.put("EVALUATIONS", dataset(
                "EVALUATIONS", "评价数据", "订单服务评价与评分",
                "evaluation", "created_at", "评价时间", null, List.of(),
                List.of("content"),
                "评价内容", "createdAt", "DESC",
                List.of(
                        col("id", "评价ID", "id", "number", null),
                        col("orderId", "订单ID", "order_id", "number", null),
                        col("userId", "评价人ID", "user_id", "number", null),
                        col("staffId", "服务人员ID", "staff_id", "number", null),
                        col("rating", "评分", "rating", "number", null),
                        col("content", "评价内容", "content", "text", null),
                        col("isAnonymous", "是否匿名", "is_anonymous", "boolean", yesNo),
                        col("createdAt", "评价时间", "created_at", "datetime", null))));

        datasets.put("INCOMES", dataset(
                "INCOMES", "结算明细数据", "服务人员收入与平台抽成结算记录",
                "staff_income_records", "created_at", "生成时间", "status", options(incomeStatus),
                List.of("order_no"),
                "订单号", "createdAt", "DESC",
                List.of(
                        col("id", "记录ID", "id", "number", null),
                        col("staffId", "服务人员ID", "staff_id", "number", null),
                        col("orderId", "订单ID", "order_id", "number", null),
                        col("orderNo", "订单号", "order_no", "text", null),
                        col("grossAmountYuan", "订单金额（元）",
                                "ROUND(gross_amount_fen / 100, 2)", "money", null),
                        col("commissionRate", "抽成比例", "commission_rate", "number", null),
                        col("commissionYuan", "平台抽成（元）",
                                "ROUND(commission_fen / 100, 2)", "money", null),
                        col("netAmountYuan", "人员净收入（元）",
                                "ROUND(net_amount_fen / 100, 2)", "money", null),
                        col("settleDate", "结算日期", "settle_date", "date", null),
                        col("status", "结算状态", "status", "text", incomeStatus),
                        col("settledAt", "打款时间", "settled_at", "datetime", null),
                        col("createdAt", "生成时间", "created_at", "datetime", null))));

        datasets.put("APPOINTMENTS", dataset(
                "APPOINTMENTS", "预约登记数据", "客户预约登记单与转订单状态",
                "appointment", "created_at", "创建时间", "status", options(appointmentStatus),
                List.of("item_name_snapshot", "customer_name", "customer_phone", "address"),
                "项目 / 联系人 / 电话 / 地址", "createdAt", "DESC",
                List.of(
                        col("id", "预约ID", "id", "number", null),
                        col("userId", "预约人ID", "user_id", "number", null),
                        col("orderId", "关联订单ID", "order_id", "number", null),
                        col("itemNameSnapshot", "预约项目", "item_name_snapshot", "text", null),
                        col("serviceDate", "上门日期", "service_date", "date", null),
                        col("timeSlot", "上门时段", "time_slot", "text", null),
                        col("customerName", "联系人", "customer_name", "text", null),
                        col("customerPhone", "联系电话", "customer_phone", "text", null),
                        col("address", "上门地址", "address", "text", null),
                        col("status", "预约状态", "status", "text", appointmentStatus),
                        col("createdAt", "创建时间", "created_at", "datetime", null))));

        datasets.put("AUDIT_LOGS", dataset(
                "AUDIT_LOGS", "审计日志数据", "平台审核与关键操作审计记录（只读）",
                "audit_log", "created_at", "操作时间", "result", options(auditResult),
                List.of("operator_username", "module", "action", "target_type", "note"),
                "操作人 / 模块 / 动作 / 备注", "createdAt", "DESC",
                List.of(
                        col("id", "日志ID", "id", "number", null),
                        col("operatorUsername", "操作人", "operator_username", "text", null),
                        col("module", "模块", "module", "text", null),
                        col("action", "动作", "action", "text", null),
                        col("targetType", "对象类型", "target_type", "text", null),
                        col("targetId", "对象ID", "target_id", "number", null),
                        col("result", "结果", "result", "text", auditResult),
                        col("note", "备注", "note", "text", null),
                        col("createdAt", "操作时间", "created_at", "datetime", null))));

        return Collections.unmodifiableMap(datasets);
    }

    private static Dataset dataset(String code, String name, String description, String table,
                                   String timeColumn, String timeLabel, String statusColumn,
                                   List<Option> statusOptions, List<String> keywordColumns,
                                   String searchHint, String defaultSortBy, String defaultSortOrder,
                                   List<ColumnDef> columns) {
        return new Dataset(code, name, description, table, timeColumn, timeLabel, statusColumn,
                statusOptions, keywordColumns, searchHint, defaultSortBy, defaultSortOrder, columns);
    }

    private static ColumnDef col(String key, String label, String expression, String type,
                                 Map<String, String> valueLabels) {
        return new ColumnDef(key, label, expression, type, true, valueLabels == null ? Map.of() : valueLabels);
    }

    private static Map<String, String> labels(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static List<Option> options(Map<String, String> labels) {
        return labels.entrySet().stream()
                .map(entry -> new Option(entry.getKey(), entry.getValue()))
                .toList();
    }

    // ------------------------------------------------------------------
    // 内部类型
    // ------------------------------------------------------------------

    public enum ExportFormat {
        CSV("csv"),
        XLSX("xlsx");

        private final String apiValue;

        ExportFormat(String apiValue) {
            this.apiValue = apiValue;
        }

        public String apiValue() {
            return apiValue;
        }

        public String extension() {
            return apiValue;
        }
    }

    public record ExportPlan(
            String datasetCode,
            String datasetName,
            ExportFormat format,
            String fileName,
            String asciiFileName,
            String contentType,
            long rowCount,
            String whereClause,
            String orderByClause,
            List<Object> params,
            List<DataExportWriter.ExportColumn> columns,
            AuthUser operator,
            String filterSummary) {
    }

    private record ColumnDef(String key, String label, String expression, String type,
                             boolean sortable, Map<String, String> labels) {

        DataColumnResponse toResponse() {
            return new DataColumnResponse(key, label, type, sortable);
        }

        DataExportWriter.ExportColumn toExport() {
            return new DataExportWriter.ExportColumn(key, label, type);
        }
    }

    private record Option(String value, String label) {
    }

    private record FilterSql(String whereClause, List<Object> params) {
    }

    private record Dataset(String code, String name, String description, String table,
                           String timeColumn, String timeLabel, String statusColumn,
                           List<Option> statusOptions, List<String> keywordColumns,
                           String searchHint, String defaultSortBy, String defaultSortOrder,
                           List<ColumnDef> columns) {

        ColumnDef findColumn(String key) {
            if (key == null) {
                return null;
            }
            return columns.stream()
                    .filter(column -> column.key().equals(key))
                    .findFirst()
                    .orElse(null);
        }
    }
}
