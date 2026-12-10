package com.example.warehouse360.repository;

import com.example.warehouse360.entity.StockTransfer;
import com.example.warehouse360.enums.TransferStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface StockTransferRepository
        extends JpaRepository<StockTransfer, Long> {

    List<StockTransfer> findAllByOrderByRequestedAtDesc();

    Optional<StockTransfer> findByTransferCode(
            String transferCode);

    List<StockTransfer> findByStatus(
            TransferStatus status);

    List<StockTransfer> findBySourceWarehouseId(
            Long warehouseId);

    List<StockTransfer> findByDestinationWarehouseId(
            Long warehouseId);

    List<StockTransfer> findByProductId(
            Long productId);

    boolean existsByProductId(Long productId);

    boolean existsBySourceWarehouseIdOrDestinationWarehouseId(
            Long sourceId, Long destinationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM StockTransfer t WHERE t.id = :id")
    Optional<StockTransfer> findByIdForUpdate(
            @Param("id") Long id);
}