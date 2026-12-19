package com.homeservice.repository;

import com.homeservice.entity.PrivateDocument;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrivateDocumentRepository extends JpaRepository<PrivateDocument, Long> {
}
