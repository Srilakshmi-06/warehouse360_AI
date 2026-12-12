package com.example.warehouse360.rag;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

interface SavedReportFilters extends JpaRepository<SavedReportFilter, Long> {
    List<SavedReportFilter> findByOwnerOrderByIdDesc(String owner);
    Optional<SavedReportFilter> findByIdAndOwner(Long id, String owner);
}
