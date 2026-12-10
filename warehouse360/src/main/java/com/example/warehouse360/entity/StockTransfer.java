package com.example.warehouse360.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

import com.example.warehouse360.enums.TransferStatus;

@Entity
@Table(name = "stock_transfers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String transferCode;

    @ManyToOne(optional = false)
    @JoinColumn(name = "source_warehouse_id")
    private Warehouse sourceWarehouse;

    @ManyToOne(optional = false)
    @JoinColumn(name = "destination_warehouse_id")
    private Warehouse destinationWarehouse;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferStatus status = TransferStatus.REQUESTED;

    @Column(length = 500)
    private String reason;

    @Column(length = 500)
    private String remarks;

    private LocalDateTime requestedAt;

    private LocalDateTime approvedAt;

    private LocalDateTime dispatchedAt;

    private LocalDateTime receivedAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime rejectedAt;

    @PrePersist
    public void initializeTimestamp() {
        requestedAt = LocalDateTime.now();
    }
}