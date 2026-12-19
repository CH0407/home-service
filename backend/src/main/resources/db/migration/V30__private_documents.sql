CREATE TABLE private_documents (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    owner_user_id   BIGINT       NOT NULL,
    storage_name    VARCHAR(100) NOT NULL,
    original_name   VARCHAR(255) NOT NULL,
    content_type    VARCHAR(100) NOT NULL,
    file_size       BIGINT       NOT NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_private_document_storage (storage_name),
    KEY idx_private_document_owner (owner_user_id, created_at),
    CONSTRAINT fk_private_document_owner FOREIGN KEY (owner_user_id) REFERENCES sys_user (id),
    CONSTRAINT ck_private_document_size CHECK (file_size > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='私有证件与资质材料';
