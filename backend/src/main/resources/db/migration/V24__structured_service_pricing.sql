-- =====================================================================
-- V24 · 服务项目类型化计价
-- 说明：固定套餐、按小时、按面积、按件和询价项目使用不同价格/时长规则。
-- =====================================================================

ALTER TABLE service_item
    ADD COLUMN pricing_type VARCHAR(20) NOT NULL DEFAULT 'FIXED' AFTER unit,
    ADD COLUMN min_quantity INT NOT NULL DEFAULT 1 AFTER pricing_type,
    ADD COLUMN max_quantity INT NOT NULL DEFAULT 5 AFTER min_quantity,
    ADD COLUMN area_per_hour INT DEFAULT NULL AFTER max_quantity,
    ADD COLUMN extra_duration_minutes INT DEFAULT 0 AFTER area_per_hour,
    ADD CONSTRAINT ck_service_item_pricing_type
        CHECK (pricing_type IN ('FIXED', 'HOURLY', 'AREA', 'PIECE', 'QUOTE'));

UPDATE service_item
SET pricing_type = CASE
        WHEN unit = '小时' THEN 'HOURLY'
        WHEN unit = '平方米' THEN 'AREA'
        WHEN unit = '件' THEN 'PIECE'
        WHEN unit IN ('天', '月') THEN 'QUOTE'
        ELSE 'FIXED'
    END,
    max_quantity = CASE
        WHEN unit = '小时' THEN 12
        WHEN unit = '平方米' THEN 1000
        WHEN unit = '件' THEN 20
        WHEN unit IN ('天', '月') THEN 1
        ELSE 5
    END,
    area_per_hour = CASE WHEN unit = '平方米' THEN 50 ELSE NULL END,
    extra_duration_minutes = CASE WHEN unit = '件' THEN 30 ELSE 0 END;
