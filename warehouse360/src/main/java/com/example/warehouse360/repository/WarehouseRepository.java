package com.example.warehouse360.repository;

import com.example.warehouse360.entity.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;

@Repository
public interface WarehouseRepository
        extends JpaRepository<Warehouse, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM Warehouse w WHERE w.id = :id")
    Optional<Warehouse> findByIdForUpdate(@Param("id") Long id);
    boolean existsByWarehouseCode(String warehouseCode);
    Optional<Warehouse> findByWarehouseCodeIgnoreCase(String warehouseCode);

    List<Warehouse> findByLocationIgnoreCase(String location);
}
