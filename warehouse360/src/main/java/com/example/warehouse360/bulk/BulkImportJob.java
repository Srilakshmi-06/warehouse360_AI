package com.example.warehouse360.bulk;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "bulk_import_jobs", indexes = @Index(columnList = "owner_email,created_at"))
class BulkImportJob {
    @Id @Column(length = 36)
    String id;
    @Column(name = "owner_email", nullable = false, length = 254)
    String owner;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    ImportKind kind;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    State state;
    @Column(name = "created_at", nullable = false)
    Instant createdAt;
    @Column(nullable = false)
    Instant expiresAt;
    int totalRows;
    int duplicates;
    int invalidRows;
    int planned;
    int processed;
    int applied;
    int skipped;
    @Lob @Column(columnDefinition = "LONGTEXT") String previewJson;
    @Lob @Column(columnDefinition = "LONGTEXT") String planJson;
    @Lob @Column(columnDefinition = "LONGTEXT") String errorsJson;

    protected BulkImportJob() {}

    enum State { VALIDATED, RUNNING, COMPLETE }
}
