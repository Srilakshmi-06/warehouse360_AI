package com.example.warehouse360.rag;

import jakarta.persistence.*;

@Entity
@Table(name = "assistant_saved_report_filters", indexes = @Index(columnList = "owner_email,id"))
class SavedReportFilter {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(name = "owner_email", nullable = false, length = 254)
    String owner;
    @Column(nullable = false, length = 100)
    String name;
    @Column(nullable = false, length = 4096)
    String queryJson;

    protected SavedReportFilter() {}
    SavedReportFilter(String owner, String name, String queryJson) {
        this.owner = owner;
        this.name = name;
        this.queryJson = queryJson;
    }
}
