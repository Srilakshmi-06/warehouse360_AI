package com.example.warehouse360.bulk;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

interface BulkImportJobs extends JpaRepository<BulkImportJob, String> {
    Optional<BulkImportJob> findByIdAndOwner(String id, String owner);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select job from BulkImportJob job where job.id = :id and job.owner = :owner")
    Optional<BulkImportJob> lockOwned(@Param("id") String id, @Param("owner") String owner);
}
