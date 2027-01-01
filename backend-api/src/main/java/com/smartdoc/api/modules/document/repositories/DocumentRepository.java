package com.smartdoc.api.modules.document.repositories;

import com.smartdoc.api.modules.document.entities.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID>, JpaSpecificationExecutor<Document>{

    // Bulk updates bypass @UpdateTimestamp, so updatedAt is set by hand.
    @Modifying
    @Query("""
            update Document d
            set d.status = com.smartdoc.api.modules.document.enums.DocumentStatus.READY,
                d.chunkCount = :chunkCount,
                d.updatedAt = :now
            where d.id = :id
              and d.status = com.smartdoc.api.modules.document.enums.DocumentStatus.PROCESSING
            """)
    int markReady(UUID id, int chunkCount, LocalDateTime now);

    @Modifying
    @Query("""
            update Document d
            set d.status = com.smartdoc.api.modules.document.enums.DocumentStatus.ERROR,
                d.errorMessage = :message,
                d.updatedAt = :now
            where d.id = :id
              and d.status = com.smartdoc.api.modules.document.enums.DocumentStatus.PROCESSING
            """)
    int markError(UUID id, String message, LocalDateTime now);

    @Modifying
    @Query("""
            update Document d
            set d.status = com.smartdoc.api.modules.document.enums.DocumentStatus.PROCESSING,
                d.errorMessage = null,
                d.updatedAt = :now
            where d.id = :id
              and d.status = com.smartdoc.api.modules.document.enums.DocumentStatus.ERROR
            """)
    int markProcessing(UUID id, LocalDateTime now);

    // Native, because for JPQL Hibernate runs an extra delete on the join table first, so it would not be atomic.
    // Rows that reference the document are removed by ON DELETE CASCADE.
    @Query(value = "delete from document where id = :id and status <> 'PROCESSING' returning storage_key", nativeQuery = true)
    Optional<String> deleteIfNotProcessing(UUID id);
}
