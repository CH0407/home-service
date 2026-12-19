-- 手机号验证码：只保存 BCrypt 哈希，验证成功后失效。
CREATE TABLE phone_verification_codes (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    phone       VARCHAR(20)  NOT NULL,
    purpose     VARCHAR(20)  NOT NULL,
    code_hash   VARCHAR(100) NOT NULL,
    expires_at  DATETIME(6)  NOT NULL,
    used_at     DATETIME(6)  DEFAULT NULL,
    attempts    INT          NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_phone_code_latest (phone, purpose, created_at),
    KEY idx_phone_code_expires (expires_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='手机号一次性验证码';
