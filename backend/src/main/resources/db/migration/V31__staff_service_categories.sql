CREATE TABLE staff_service_categories (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    staff_id              BIGINT        NOT NULL,
    category_id           BIGINT        NOT NULL,
    credential_expire_at  DATE          DEFAULT NULL,
    created_at            DATETIME(6)   NOT NULL,
    updated_at            DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_staff_service_category (staff_id, category_id),
    KEY idx_staff_service_category_expire (credential_expire_at),
    CONSTRAINT fk_staff_service_staff FOREIGN KEY (staff_id) REFERENCES staff (id),
    CONSTRAINT fk_staff_service_category FOREIGN KEY (category_id) REFERENCES service_category (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='服务人员可服务分类与资质有效期';

INSERT IGNORE INTO staff_service_categories
    (staff_id, category_id, credential_expire_at, created_at, updated_at)
SELECT s.id, c.id, a.credential_expire_at, NOW(6), NOW(6)
FROM staff s
JOIN service_category c
  ON FIND_IN_SET(c.name, REPLACE(s.service_type, '，', ',')) > 0
LEFT JOIN staff_application a ON a.user_id = s.user_id AND a.status = 'APPROVED'
WHERE s.service_type IS NOT NULL;

INSERT IGNORE INTO staff_service_categories
    (staff_id, category_id, credential_expire_at, created_at, updated_at)
SELECT s.id, c.id, a.credential_expire_at, NOW(6), NOW(6)
FROM staff s
JOIN service_category c ON c.name LIKE '%保洁%'
LEFT JOIN staff_application a ON a.user_id = s.user_id AND a.status = 'APPROVED'
WHERE s.service_type LIKE '%保洁%';
