package com.homeservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "private_documents")
public class PrivateDocument extends BaseEntity {

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "storage_name", nullable = false, length = 100)
    private String storageName;

    @Column(name = "original_name", nullable = false, length = 255)
    private String originalName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;
}
