package com.example.warehouse360.repository;

import com.example.warehouse360.entity.Inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByWarehouseIdAndProductId(
            Long warehouseId, Long productId);

    List<Inventory> findByWarehouseId(Long warehouseId);

    List<Inventory> findByProductId(Long productId);

    boolean existsByWarehouseId(Long warehouseId);

    boolean existsByProductId(Long productId);

    @Query("""
        SELECT i FROM Inventory i
        WHERE (i.quantity - i.reservedQuantity)
                <= i.reorderLevel
    """)
    List<Inventory> findLowStockItems();

    @Query("""
        SELECT COALESCE(SUM(i.quantity), 0)
        FROM Inventory i
        WHERE i.warehouse.id = :warehouseId
    """)
    Long getTotalStockByWarehouse(
            @Param("warehouseId") Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.id = :id")
    Optional<Inventory> findByIdForUpdate(
            @Param("id") Long id);

    @Query("""
        SELECT i.warehouse.id FROM Inventory i
        WHERE i.id = :id
    """)
    Optional<Long> findWarehouseIdByInventoryId(
        @Param("id") Long id);

    @Query("""
        SELECT COALESCE(SUM(i.incomingQuantity), 0)
        FROM Inventory i
        WHERE i.warehouse.id = :warehouseId
        """)
        Long getTotalIncomingByWarehouse(
                @Param("warehouseId") Long warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT i FROM Inventory i
        WHERE i.warehouse.id = :warehouseId
        AND i.product.id = :productId
    """)
    Optional<Inventory> findForUpdate(
        @Param("warehouseId") Long warehouseId,
        @Param("productId") Long productId);
}