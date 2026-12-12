package com.example.warehouse360.service;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.entity.*;
import com.example.warehouse360.enums.*;
import com.example.warehouse360.repository.*;
import com.example.warehouse360.exception.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final StockMovementService stockMovementService;

    public InventoryService(
                InventoryRepository inventoryRepository,
                WarehouseRepository warehouseRepository,
                ProductRepository productRepository,
                StockMovementService stockMovementService) {

        this.inventoryRepository = inventoryRepository;
        this.warehouseRepository = warehouseRepository;
        this.productRepository = productRepository;
        this.stockMovementService = stockMovementService;
   }

    // 1. Create inventory
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponseDTO createInventory(InventoryDTO dto) {
        return createInventory(dto, true);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponseDTO createImportedInventory(InventoryDTO dto, String remarks) {
        var created = createInventory(new InventoryDTO(dto.getWarehouseId(), dto.getProductId(), 0,
                dto.getReorderLevel()), false);
        return dto.getQuantity() == 0 ? created : stockIn(created.getId(), new StockUpdateDTO(dto.getQuantity(), remarks));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponseDTO adjustImportedInventory(Long id, int expectedOnHand, int expectedReserved,
                                                        int change, String remarks) {
        Inventory inventory = lockInventory(id);
        if (inventory.getQuantity() != expectedOnHand || inventory.getReservedQuantity() != expectedReserved) {
            throw new InvalidOperationException("Stock changed after validation. Upload a fresh adjustment preview.");
        }
        return change > 0 ? stockIn(id, new StockUpdateDTO(change, remarks))
                : stockOut(id, new StockUpdateDTO(Math.negateExact(change), remarks));
    }

    private InventoryResponseDTO createInventory(InventoryDTO dto, boolean recordInitialStock) {

        Warehouse warehouse = warehouseRepository
                .findByIdForUpdate(dto.getWarehouseId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found"));

        Product product = productRepository
                .findById(dto.getProductId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Product not found"));

        validateActive(warehouse, product);

        if (inventoryRepository
                .findByWarehouseIdAndProductId(
                        warehouse.getId(), product.getId())
                .isPresent()) {

            throw new DuplicateResourceException(
                    "Product already exists in this warehouse");
        }

        validateCapacity(warehouse, dto.getQuantity());

        Inventory inventory = new Inventory();

        inventory.setWarehouse(warehouse);
        inventory.setProduct(product);
        inventory.setQuantity(dto.getQuantity());
        inventory.setReorderLevel(dto.getReorderLevel());

        Inventory savedInventory =
                inventoryRepository.save(inventory);

        if (recordInitialStock) stockMovementService.recordMovement(
                savedInventory,
                MovementType.INITIAL_STOCK,
                savedInventory.getQuantity(),
                0,
                savedInventory.getQuantity(),
                "Initial inventory created"
        );

        return mapToResponse(savedInventory);
    }

    // 2. Get all inventory
    @Transactional(readOnly = true)
    public List<InventoryResponseDTO> getAllInventory() {

        return inventoryRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 3. Get inventory by ID
    @Transactional(readOnly = true)
    public InventoryResponseDTO getInventoryById(Long id) {

        return mapToResponse(findInventory(id));
    }

    // 4. Get inventory by warehouse
    @Transactional(readOnly = true)
    public List<InventoryResponseDTO> getByWarehouse(
            Long warehouseId) {

        return inventoryRepository
                .findByWarehouseId(warehouseId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 5. Get inventory by product
    @Transactional(readOnly = true)
    public List<InventoryResponseDTO> getByProduct(
            Long productId) {

        return inventoryRepository
                .findByProductId(productId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponseDTO updateReorderLevel(Long id, int reorderLevel) {
        Inventory inventory = lockInventory(id);
        inventory.setReorderLevel(reorderLevel);
        return mapToResponse(inventoryRepository.saveAndFlush(inventory));
    }

    // 6. Stock IN
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponseDTO stockIn(
                Long id, StockUpdateDTO dto) {

        Inventory inventory = lockInventory(id);

        validateActive(
                inventory.getWarehouse(),
                inventory.getProduct());

        validateCapacity(
                inventory.getWarehouse(),
                dto.getQuantity());

        int previousQuantity = inventory.getQuantity();

        long newQuantity = (long) previousQuantity
                + dto.getQuantity();

        if (newQuantity > Integer.MAX_VALUE) {

                throw new InvalidOperationException(
                        "Quantity exceeds supported limit");
        }

        inventory.setQuantity((int) newQuantity);

        Inventory savedInventory =
                inventoryRepository.saveAndFlush(inventory);

        stockMovementService.recordMovement(
                savedInventory,
                MovementType.STOCK_IN,
                dto.getQuantity(),
                previousQuantity,
                savedInventory.getQuantity(),
                dto.getRemarks()
        );

        return mapToResponse(savedInventory);
    }

    // 7. Stock OUT
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InventoryResponseDTO stockOut(
                        Long id, StockUpdateDTO dto) {

        Inventory inventory = lockInventory(id);

        int previousQuantity = inventory.getQuantity();

        if (inventory.getAvailableQuantity()
                < dto.getQuantity()) {

        throw new InvalidOperationException(
                "Insufficient available stock. Available: "
                        + inventory.getAvailableQuantity());
        }

        inventory.setQuantity(
                previousQuantity - dto.getQuantity());

        Inventory savedInventory =
                inventoryRepository.saveAndFlush(inventory);

        stockMovementService.recordMovement(
                savedInventory,
                MovementType.STOCK_OUT,
                dto.getQuantity(),
                previousQuantity,
                savedInventory.getQuantity(),
                dto.getRemarks()
        );

        return mapToResponse(savedInventory);
    }

    // 8. Get low-stock items
    @Transactional(readOnly = true)
    public List<InventoryResponseDTO> getLowStockItems() {

        return inventoryRepository.findLowStockItems()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 9. Calculate total inventory value
    @Transactional(readOnly = true)
    public BigDecimal getTotalInventoryValue() {

        return inventoryRepository.findAll()
                .stream()
                .map(i -> i.getProduct().getUnitPrice()
                        .multiply(BigDecimal.valueOf(
                                i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Helper: Find inventory
    private Inventory findInventory(Long id) {

        return inventoryRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Inventory not found with ID: " + id));
    }

    // Helper: Lock warehouse before inventory
    private Inventory lockInventory(Long id) {

        Long warehouseId = inventoryRepository
                .findWarehouseIdByInventoryId(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Inventory not found"));

        warehouseRepository.findByIdForUpdate(warehouseId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found"));

        return inventoryRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Inventory not found"));
    }

    // Helper: Validate capacity
    private void validateCapacity(
                Warehouse warehouse, Integer incomingQuantity) {

        long occupied = inventoryRepository
                .getTotalStockByWarehouse(warehouse.getId());

        long reservedIncoming = inventoryRepository
                .getTotalIncomingByWarehouse(warehouse.getId());

        if (occupied + reservedIncoming + incomingQuantity
                > warehouse.getCapacity()) {

                throw new InvalidOperationException(
                        "Warehouse capacity exceeded. Available capacity: "
                                + (warehouse.getCapacity()
                                - occupied - reservedIncoming));
        }
    }

    // Helper: Validate warehouse and product status
    private void validateActive(
            Warehouse warehouse, Product product) {

        if (warehouse.getStatus() != WarehouseStatus.ACTIVE) {

            throw new InvalidOperationException(
                    "Warehouse is not active");
        }

        if (product.getStatus() != ProductStatus.ACTIVE) {

            throw new InvalidOperationException(
                    "Product is not active");
        }
    }

    // Helper: Convert entity to response DTO
    private InventoryResponseDTO mapToResponse(
            Inventory inventory) {

        InventoryResponseDTO response =
                new InventoryResponseDTO();

        response.setId(inventory.getId());

        response.setWarehouseId(
                inventory.getWarehouse().getId());

        response.setWarehouseName(
                inventory.getWarehouse().getName());

        response.setProductId(
                inventory.getProduct().getId());

        response.setProductName(
                inventory.getProduct().getName());

        response.setSku(
                inventory.getProduct().getSku());

        response.setQuantity(inventory.getQuantity());

        response.setReorderLevel(
                inventory.getReorderLevel());

        response.setUnitPrice(
                inventory.getProduct().getUnitPrice());

        response.setInventoryValue(
                inventory.getProduct().getUnitPrice()
                        .multiply(BigDecimal.valueOf(
                                inventory.getQuantity())));

        response.setLowStock(
                inventory.getAvailableQuantity()
                        <= inventory.getReorderLevel());

        response.setLastUpdated(
                inventory.getLastUpdated());

        response.setReservedQuantity(
                inventory.getReservedQuantity());

        response.setAvailableQuantity(
                inventory.getAvailableQuantity());

        response.setIncomingQuantity(
                inventory.getIncomingQuantity());

        return response;
    }
}
