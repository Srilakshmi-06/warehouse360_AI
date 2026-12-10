package com.example.warehouse360.controller;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.enums.TransferStatus;
import com.example.warehouse360.service.StockTransferService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
public class StockTransferController {

    private final StockTransferService transferService;

    public StockTransferController(
            StockTransferService transferService) {

        this.transferService = transferService;
    }

    // Create transfer request
    @PostMapping
    public ResponseEntity<StockTransferResponseDTO> createTransfer(
            @Valid @RequestBody StockTransferDTO dto) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transferService.createTransfer(dto));
    }

    // Get all transfers
    @GetMapping
    public List<StockTransferResponseDTO> getAllTransfers() {

        return transferService.getAllTransfers();
    }

    // Get transfer by ID
    @GetMapping("/{id}")
    public StockTransferResponseDTO getTransferById(
            @PathVariable Long id) {

        return transferService.getTransferById(id);
    }

    // Approve transfer
    @PutMapping("/{id}/approve")
    public StockTransferResponseDTO approveTransfer(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionDTO dto) {

        return transferService.approveTransfer(id, dto);
    }

    // Reject transfer
    @PutMapping("/{id}/reject")
    public StockTransferResponseDTO rejectTransfer(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionDTO dto) {

        return transferService.rejectTransfer(id, dto);
    }

    // Dispatch transfer
    @PutMapping("/{id}/dispatch")
    public StockTransferResponseDTO dispatchTransfer(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionDTO dto) {

        return transferService.dispatchTransfer(id, dto);
    }

    // Receive transfer
    @PutMapping("/{id}/receive")
    public StockTransferResponseDTO receiveTransfer(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionDTO dto) {

        return transferService.receiveTransfer(id, dto);
    }

    // Cancel transfer
    @PutMapping("/{id}/cancel")
    public StockTransferResponseDTO cancelTransfer(
            @PathVariable Long id,
            @Valid @RequestBody TransferActionDTO dto) {

        return transferService.cancelTransfer(id, dto);
    }

    // Filter by status
    @GetMapping("/status/{status}")
    public List<StockTransferResponseDTO> getByStatus(
            @PathVariable TransferStatus status) {

        return transferService.getByStatus(status);
    }

    // Outgoing transfers
    @GetMapping("/outgoing/{warehouseId}")
    public List<StockTransferResponseDTO> getOutgoing(
            @PathVariable Long warehouseId) {

        return transferService
                .getOutgoingTransfers(warehouseId);
    }

    // Incoming transfers
    @GetMapping("/incoming/{warehouseId}")
    public List<StockTransferResponseDTO> getIncoming(
            @PathVariable Long warehouseId) {

        return transferService
                .getIncomingTransfers(warehouseId);
    }
}