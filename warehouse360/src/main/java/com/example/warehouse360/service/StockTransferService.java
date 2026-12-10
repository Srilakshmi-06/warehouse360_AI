package com.example.warehouse360.service;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.entity.*;
import com.example.warehouse360.enums.*;
import com.example.warehouse360.repository.*;
import com.example.warehouse360.exception.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class StockTransferService {

    private final StockTransferRepository transferRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementService movementService;

    public StockTransferService(
            StockTransferRepository transferRepository,
            WarehouseRepository warehouseRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            StockMovementService movementService) {

        this.transferRepository = transferRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementService = movementService;
    }

    // 1. Create transfer request
    public StockTransferResponseDTO createTransfer(
            StockTransferDTO dto) {

        if (dto.getSourceWarehouseId()
                .equals(dto.getDestinationWarehouseId())) {

            throw new InvalidOperationException(
                    "Source and destination warehouses must be different");
        }

        Warehouse source = findWarehouse(
                dto.getSourceWarehouseId());

        Warehouse destination = findWarehouse(
                dto.getDestinationWarehouseId());

        Product product = productRepository
                .findById(dto.getProductId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found"));

        validateActive(source, destination, product);

        Inventory sourceInventory = inventoryRepository
                .findByWarehouseIdAndProductId(
                        source.getId(), product.getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not available in source warehouse"));

        if (sourceInventory.getAvailableQuantity()
                < dto.getQuantity()) {

            throw new InvalidOperationException(
                    "Insufficient available stock");
        }

        StockTransfer transfer = new StockTransfer();

        transfer.setTransferCode("TRF-" + UUID.randomUUID());
        transfer.setSourceWarehouse(source);
        transfer.setDestinationWarehouse(destination);
        transfer.setProduct(product);
        transfer.setQuantity(dto.getQuantity());
        transfer.setReason(dto.getReason());
        transfer.setStatus(TransferStatus.REQUESTED);

        return mapToResponse(
                transferRepository.save(transfer));
    }

    // 2. Approve transfer and reserve stock
    public StockTransferResponseDTO approveTransfer(
            Long id, TransferActionDTO dto) {

        StockTransfer transfer = lockTransfer(id);

        validateStatus(transfer, TransferStatus.REQUESTED);

        lockWarehouses(transfer);

        validateActive(
                transfer.getSourceWarehouse(),
                transfer.getDestinationWarehouse(),
                transfer.getProduct());

        Inventory source = getSourceInventory(transfer);

        int quantity = transfer.getQuantity();

        if (source.getAvailableQuantity() < quantity) {

            throw new InvalidOperationException(
                    "Insufficient available stock for approval");
        }

        validateDestinationCapacity(
                transfer.getDestinationWarehouse(),
                quantity);

        Inventory destination =
                getOrCreateDestinationInventory(transfer);

        source.setReservedQuantity(
                source.getReservedQuantity() + quantity);

        destination.setIncomingQuantity(
                destination.getIncomingQuantity() + quantity);

        inventoryRepository.save(source);
        inventoryRepository.save(destination);

        transfer.setStatus(TransferStatus.APPROVED);
        transfer.setApprovedAt(LocalDateTime.now());
        transfer.setRemarks(dto.getRemarks());

        return mapToResponse(
                transferRepository.save(transfer));
    }

    // 3. Reject transfer
    public StockTransferResponseDTO rejectTransfer(
            Long id, TransferActionDTO dto) {

        StockTransfer transfer = lockTransfer(id);

        validateStatus(transfer, TransferStatus.REQUESTED);

        transfer.setStatus(TransferStatus.REJECTED);
        transfer.setRejectedAt(LocalDateTime.now());
        transfer.setRemarks(dto.getRemarks());

        return mapToResponse(
                transferRepository.save(transfer));
    }

    // 4. Dispatch stock
    public StockTransferResponseDTO dispatchTransfer(
            Long id, TransferActionDTO dto) {

        StockTransfer transfer = lockTransfer(id);

        validateStatus(transfer, TransferStatus.APPROVED);

        lockWarehouses(transfer);

        Inventory source = getSourceInventory(transfer);

        int quantity = transfer.getQuantity();
        int previousQuantity = source.getQuantity();

        if (source.getReservedQuantity() < quantity
                || previousQuantity < quantity) {

            throw new InvalidOperationException(
                    "Reserved stock is unavailable");
        }

        source.setQuantity(previousQuantity - quantity);

        source.setReservedQuantity(
                source.getReservedQuantity() - quantity);

        inventoryRepository.saveAndFlush(source);

        movementService.recordMovement(
                source,
                MovementType.TRANSFER_OUT,
                quantity,
                previousQuantity,
                source.getQuantity(),
                "Dispatch: " + transfer.getTransferCode()
        );

        transfer.setStatus(TransferStatus.DISPATCHED);
        transfer.setDispatchedAt(LocalDateTime.now());
        transfer.setRemarks(dto.getRemarks());

        return mapToResponse(
                transferRepository.save(transfer));
    }

    // 5. Receive stock
    public StockTransferResponseDTO receiveTransfer(
            Long id, TransferActionDTO dto) {

        StockTransfer transfer = lockTransfer(id);

        validateStatus(transfer, TransferStatus.DISPATCHED);

        lockWarehouses(transfer);

        Inventory destination =
                getOrCreateDestinationInventory(transfer);

        int quantity = transfer.getQuantity();
        int previousQuantity = destination.getQuantity();

        if (destination.getIncomingQuantity() < quantity) {

            throw new InvalidOperationException(
                    "Incoming stock reservation is unavailable");
        }

        validateDestinationCapacity(
                transfer.getDestinationWarehouse(), 0);

        destination.setQuantity(
                Math.addExact(previousQuantity, quantity));

        destination.setIncomingQuantity(
                destination.getIncomingQuantity() - quantity);

        inventoryRepository.saveAndFlush(destination);

        movementService.recordMovement(
                destination,
                MovementType.TRANSFER_IN,
                quantity,
                previousQuantity,
                destination.getQuantity(),
                "Received: " + transfer.getTransferCode()
        );

        transfer.setStatus(TransferStatus.RECEIVED);
        transfer.setReceivedAt(LocalDateTime.now());
        transfer.setRemarks(dto.getRemarks());

        return mapToResponse(
                transferRepository.save(transfer));
    }

    // 6. Cancel transfer
    public StockTransferResponseDTO cancelTransfer(
            Long id, TransferActionDTO dto) {

        StockTransfer transfer = lockTransfer(id);

        if (transfer.getStatus() != TransferStatus.REQUESTED
                && transfer.getStatus() != TransferStatus.APPROVED) {

            throw new InvalidOperationException(
                    "Only requested or approved transfers can be cancelled");
        }

        if (transfer.getStatus() == TransferStatus.APPROVED) {

            lockWarehouses(transfer);

            Inventory source = getSourceInventory(transfer);

            Inventory destination =
                    getOrCreateDestinationInventory(transfer);

            int quantity = transfer.getQuantity();

            if (source.getReservedQuantity() < quantity
                    || destination.getIncomingQuantity() < quantity) {

                throw new InvalidOperationException(
                        "Transfer reservation is inconsistent");
            }

            source.setReservedQuantity(
                    source.getReservedQuantity() - quantity);

            destination.setIncomingQuantity(
                    destination.getIncomingQuantity() - quantity);

            inventoryRepository.save(source);
            inventoryRepository.save(destination);
        }

        transfer.setStatus(TransferStatus.CANCELLED);
        transfer.setCancelledAt(LocalDateTime.now());
        transfer.setRemarks(dto.getRemarks());

        return mapToResponse(
                transferRepository.save(transfer));
    }

    // 7. Get all transfers
    @Transactional(readOnly = true)
    public List<StockTransferResponseDTO> getAllTransfers() {

        return transferRepository
                .findAllByOrderByRequestedAtDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 8. Get transfer by ID
    @Transactional(readOnly = true)
    public StockTransferResponseDTO getTransferById(Long id) {

        return mapToResponse(
                transferRepository.findById(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Transfer not found")));
    }

    // 9. Filter by status
    @Transactional(readOnly = true)
    public List<StockTransferResponseDTO> getByStatus(
            TransferStatus status) {

        return transferRepository.findByStatus(status)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 10. Outgoing transfers
    @Transactional(readOnly = true)
    public List<StockTransferResponseDTO> getOutgoingTransfers(
            Long warehouseId) {

        return transferRepository
                .findBySourceWarehouseId(warehouseId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 11. Incoming transfers
    @Transactional(readOnly = true)
    public List<StockTransferResponseDTO> getIncomingTransfers(
            Long warehouseId) {

        return transferRepository
                .findByDestinationWarehouseId(warehouseId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Helper methods

    private Warehouse findWarehouse(Long id) {

        return warehouseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found: " + id));
    }

    private StockTransfer lockTransfer(Long id) {

        return transferRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Transfer not found: " + id));
    }

    private void validateStatus(
            StockTransfer transfer,
            TransferStatus expectedStatus) {

        if (transfer.getStatus() != expectedStatus) {

            throw new InvalidOperationException(
                    "Invalid transfer status. Expected: "
                            + expectedStatus
                            + ", Current: "
                            + transfer.getStatus());
        }
    }

    private void validateActive(
            Warehouse source,
            Warehouse destination,
            Product product) {

        if (source.getStatus() != WarehouseStatus.ACTIVE
                || destination.getStatus() != WarehouseStatus.ACTIVE) {

            throw new InvalidOperationException(
                    "Both warehouses must be active");
        }

        if (product.getStatus() != ProductStatus.ACTIVE) {

            throw new InvalidOperationException(
                    "Product must be active");
        }
    }

    private void lockWarehouses(StockTransfer transfer) {

        Long sourceId = transfer.getSourceWarehouse().getId();

        Long destinationId =
                transfer.getDestinationWarehouse().getId();

        // Always lock warehouses in ascending ID order
        // to reduce the risk of deadlocks.

        Long first = Math.min(sourceId, destinationId);
        Long second = Math.max(sourceId, destinationId);

        warehouseRepository.findByIdForUpdate(first)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found"));

        warehouseRepository.findByIdForUpdate(second)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found"));
    }

    private Inventory getSourceInventory(
            StockTransfer transfer) {

        return inventoryRepository.findForUpdate(
                transfer.getSourceWarehouse().getId(),
                transfer.getProduct().getId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Source inventory not found"));
    }

    private Inventory getOrCreateDestinationInventory(
            StockTransfer transfer) {

        return inventoryRepository.findForUpdate(
                transfer.getDestinationWarehouse().getId(),
                transfer.getProduct().getId())
                .orElseGet(() -> {

                    Inventory inventory = new Inventory();

                    inventory.setWarehouse(
                            transfer.getDestinationWarehouse());

                    inventory.setProduct(
                            transfer.getProduct());

                    inventory.setQuantity(0);
                    inventory.setReservedQuantity(0);
                    inventory.setIncomingQuantity(0);
                    inventory.setReorderLevel(10);

                    return inventoryRepository.save(inventory);
                });
    }

    private void validateDestinationCapacity(
            Warehouse warehouse, int additionalQuantity) {

        long occupied = inventoryRepository
                .getTotalStockByWarehouse(warehouse.getId());

        long incoming = inventoryRepository
                .getTotalIncomingByWarehouse(warehouse.getId());

        if (occupied + incoming + additionalQuantity
                > warehouse.getCapacity()) {

            throw new InvalidOperationException(
                    "Destination warehouse capacity exceeded");
        }
    }

    private StockTransferResponseDTO mapToResponse(
            StockTransfer transfer) {

        StockTransferResponseDTO response =
                new StockTransferResponseDTO();

        response.setId(transfer.getId());
        response.setTransferCode(transfer.getTransferCode());

        response.setSourceWarehouseId(
                transfer.getSourceWarehouse().getId());

        response.setSourceWarehouseName(
                transfer.getSourceWarehouse().getName());

        response.setDestinationWarehouseId(
                transfer.getDestinationWarehouse().getId());

        response.setDestinationWarehouseName(
                transfer.getDestinationWarehouse().getName());

        response.setProductId(
                transfer.getProduct().getId());

        response.setProductName(
                transfer.getProduct().getName());

        response.setSku(
                transfer.getProduct().getSku());

        response.setQuantity(transfer.getQuantity());
        response.setStatus(transfer.getStatus());
        response.setReason(transfer.getReason());
        response.setRemarks(transfer.getRemarks());

        response.setRequestedAt(transfer.getRequestedAt());
        response.setApprovedAt(transfer.getApprovedAt());
        response.setDispatchedAt(transfer.getDispatchedAt());
        response.setReceivedAt(transfer.getReceivedAt());
        response.setCancelledAt(transfer.getCancelledAt());
        response.setRejectedAt(transfer.getRejectedAt());

        return response;
    }
}