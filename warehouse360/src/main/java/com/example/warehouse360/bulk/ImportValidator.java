package com.example.warehouse360.bulk;

import com.example.warehouse360.dto.ProductDTO;
import com.example.warehouse360.dto.WarehouseDTO;
import com.example.warehouse360.entity.Inventory;
import com.example.warehouse360.entity.Product;
import com.example.warehouse360.entity.Warehouse;
import com.example.warehouse360.enums.ProductCategory;
import com.example.warehouse360.enums.ProductStatus;
import com.example.warehouse360.enums.WarehouseStatus;
import com.example.warehouse360.repository.InventoryRepository;
import com.example.warehouse360.repository.ProductRepository;
import com.example.warehouse360.repository.WarehouseRepository;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
class ImportValidator {
    private final WarehouseRepository warehouses;
    private final ProductRepository products;
    private final InventoryRepository inventory;
    private final Validator validator;

    ImportValidator(WarehouseRepository warehouses, ProductRepository products, InventoryRepository inventory, Validator validator) {
        this.warehouses = warehouses;
        this.products = products;
        this.inventory = inventory;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    Validation validate(ImportKind kind, byte[] content) {
        var rows = ImportCsv.parse(content);
        if (rows.size() < 2) throw ImportCsv.error("Include the template header and at least one data row.");
        var header = rows.get(0).cells().stream().map(String::strip).toList();
        if (header.size() != kind.headers.size() || !new HashSet<>(header).equals(new HashSet<>(kind.headers))) {
            throw ImportCsv.error("Expected the CSV columns: " + String.join(", ", kind.headers) + ".");
        }
        var seen = new HashSet<String>();
        var occupancy = new HashMap<Long, Long>();
        var previews = new ArrayList<Preview>();
        var issues = new ArrayList<Issue>();
        var plans = new ArrayList<Plan>();
        int duplicates = 0;
        int invalid = 0;
        for (var row : rows.subList(1, rows.size())) {
            if (row.cells().size() != header.size()) {
                issues.add(new Issue(row.line(), "(row)", "Expected " + header.size() + " columns."));
                previews.add(new Preview(row.line(), "", "ERROR", "Incorrect column count"));
                invalid++;
                continue;
            }
            var values = new HashMap<String, String>();
            for (int i = 0; i < header.size(); i++) values.put(header.get(i), row.cells().get(i).strip());
            var fields = new Fields(values);
            String reference = reference(kind, values);
            try {
                String key = switch (kind) {
                    case WAREHOUSES -> fields.required("warehouseCode");
                    case PRODUCTS -> fields.required("sku");
                    default -> fields.required("warehouseCode") + "\u0000" + fields.required("sku");
                };
                if (seen.contains(key.toUpperCase(Locale.ROOT))) {
                    if (kind == ImportKind.ADJUSTMENTS) throw new InvalidField("sku", "Combine adjustments for this warehouse and SKU into one row.");
                    duplicates++;
                    previews.add(new Preview(row.line(), reference, "DUPLICATE", "Already listed in this CSV"));
                    continue;
                }
                Plan plan = switch (kind) {
                    case WAREHOUSES -> warehouse(row.line(), fields, reference);
                    case PRODUCTS -> product(row.line(), fields, reference);
                    case INVENTORY, ADJUSTMENTS -> inventory(kind, row.line(), fields, reference, occupancy);
                };
                seen.add(key.toUpperCase(Locale.ROOT));
                if (plan == null) {
                    duplicates++;
                    previews.add(new Preview(row.line(), reference, "DUPLICATE", "Already exists"));
                } else {
                    plans.add(plan);
                    previews.add(new Preview(row.line(), reference, "READY", plan.details()));
                }
            } catch (InvalidField ex) {
                issues.add(new Issue(row.line(), ex.column, ex.getMessage()));
                previews.add(new Preview(row.line(), reference, "ERROR", ex.getMessage()));
                invalid++;
            } catch (RowValidation ex) {
                ex.fields.forEach((column, reason) -> issues.add(new Issue(row.line(), column, reason)));
                previews.add(new Preview(row.line(), reference, "ERROR", "Correct the highlighted columns"));
                invalid++;
            }
        }
        return new Validation(rows.size() - 1, duplicates, invalid, plans, previews, issues);
    }

    private Plan warehouse(int line, Fields fields, String reference) {
        if (warehouses.existsByWarehouseCode(fields.required("warehouseCode"))) return null;
        var dto = new WarehouseDTO(fields.text("warehouseCode", 255), fields.text("name", 255), fields.text("location", 255),
                fields.text("address", 255), fields.integer("capacity", null), fields.text("contactNumber", 10),
                fields.selection("status", WarehouseStatus.class, WarehouseStatus.ACTIVE));
        validateDto(dto);
        return new Plan(line, reference, "Create warehouse " + dto.getName() + " with capacity " + dto.getCapacity(),
                dto, null, null, null, null, 0, 0, 0, 0, "");
    }

    private Plan product(int line, Fields fields, String reference) {
        if (products.existsBySkuIgnoreCase(fields.required("sku"))) return null;
        var dto = new ProductDTO(fields.text("sku", 255), fields.text("name", 255), fields.text("description", 1000),
                fields.selection("category", ProductCategory.class, null), fields.decimal("unitPrice"),
                fields.text("unitOfMeasure", 255), fields.selection("status", ProductStatus.class, ProductStatus.ACTIVE));
        validateDto(dto);
        return new Plan(line, reference, "Create product " + dto.getName() + " at INR " + dto.getUnitPrice().toPlainString(),
                null, dto, null, null, null, 0, 0, 0, 0, "");
    }

    private Plan inventory(ImportKind kind, int line, Fields fields, String reference, Map<Long, Long> occupancy) {
        var warehouse = warehouses.findByWarehouseCodeIgnoreCase(fields.required("warehouseCode"))
                .orElseThrow(() -> new InvalidField("warehouseCode", "Warehouse code was not found. Import warehouses first."));
        var product = products.findBySkuIgnoreCase(fields.required("sku"))
                .orElseThrow(() -> new InvalidField("sku", "Product SKU was not found. Import products first."));
        var current = inventory.findByWarehouseIdAndProductId(warehouse.getId(), product.getId()).orElse(null);
        if (kind == ImportKind.INVENTORY && current != null) return null;
        if (kind == ImportKind.ADJUSTMENTS && current == null) {
            throw new InvalidField("sku", "This warehouse and SKU has no inventory record. Import inventory first.");
        }
        if (kind == ImportKind.INVENTORY) {
            int opening = fields.integer("openingQuantity", 0);
            int reorder = fields.integer("reorderLevel", 10);
            if (opening < 0) throw new InvalidField("openingQuantity", "Use zero or a positive quantity.");
            if (reorder < 0) throw new InvalidField("reorderLevel", "Use zero or a positive reorder level.");
            active(warehouse, product);
            capacity(warehouse, opening, "openingQuantity", occupancy);
            return new Plan(line, reference, "Opening stock: " + opening + " | Reorder level: " + reorder,
                    null, null, warehouse.getId(), product.getId(), null, opening, reorder, 0, 0, "");
        }
        int change = fields.integer("quantityChange", null);
        String remarks = fields.text("remarks", 430);
        if (change == 0 || change == Integer.MIN_VALUE) throw new InvalidField("quantityChange", "Use a nonzero quantity between -2147483647 and 2147483647.");
        if (change > 0) active(warehouse, product);
        long resulting = (long) current.getQuantity() + change;
        if (resulting > Integer.MAX_VALUE) throw new InvalidField("quantityChange", "Resulting stock exceeds the supported quantity.");
        if (change < 0 && -(long) change > current.getAvailableQuantity()) {
            throw new InvalidField("quantityChange", "Only " + current.getAvailableQuantity() + " unreserved units can be removed.");
        }
        capacity(warehouse, change, "quantityChange", occupancy);
        return new Plan(line, reference, "On hand: " + current.getQuantity() + " → " + resulting
                + " | Change: " + (change > 0 ? "+" : "") + change + " | Reserved: " + current.getReservedQuantity(),
                null, null, warehouse.getId(), product.getId(), current.getId(), change, 0,
                current.getQuantity(), current.getReservedQuantity(), remarks);
    }

    private void capacity(Warehouse warehouse, int change, String column, Map<Long, Long> occupancy) {
        long occupied = occupancy.computeIfAbsent(warehouse.getId(), id -> inventory.getTotalStockByWarehouse(id)
                + inventory.getTotalIncomingByWarehouse(id));
        if (change >= 0 && occupied + change > warehouse.getCapacity()) {
            throw new InvalidField(column, "Warehouse capacity exceeded. Available capacity: " + (warehouse.getCapacity() - occupied) + ".");
        }
        occupancy.put(warehouse.getId(), occupied + change);
    }

    private static void active(Warehouse warehouse, Product product) {
        if (warehouse.getStatus() != WarehouseStatus.ACTIVE) throw new InvalidField("warehouseCode", "Warehouse is not active.");
        if (product.getStatus() != ProductStatus.ACTIVE) throw new InvalidField("sku", "Product is not active.");
    }

    private void validateDto(Object dto) {
        var fields = new TreeMap<String, String>();
        validator.validate(dto).forEach(error -> fields.put(error.getPropertyPath().toString(), error.getMessage()));
        if (!fields.isEmpty()) throw new RowValidation(fields);
    }

    private static String reference(ImportKind kind, Map<String, String> values) {
        return switch (kind) {
            case WAREHOUSES -> values.get("warehouseCode");
            case PRODUCTS -> values.get("sku");
            default -> values.get("warehouseCode") + " / " + values.get("sku");
        };
    }

    private record Fields(Map<String, String> values) {
        String text(String name, int max) {
            var value = values.get(name);
            if (value.length() > max) throw new InvalidField(name, "Use at most " + max + " characters.");
            return value.isBlank() ? null : value;
        }
        String required(String name) {
            var value = text(name, 255);
            if (value == null) throw new InvalidField(name, "A value is required.");
            return value;
        }
        int integer(String name, Integer fallback) {
            if (values.get(name).isBlank() && fallback != null) return fallback;
            try {
                return Integer.parseInt(required(name));
            } catch (NumberFormatException ex) {
                throw new InvalidField(name, "Enter a whole number within the supported range.");
            }
        }
        BigDecimal decimal(String name) {
            try {
                String value = required(name);
                if (!value.matches("[+-]?\\d+(\\.\\d+)?")) throw new NumberFormatException();
                return new BigDecimal(value);
            } catch (NumberFormatException ex) {
                throw new InvalidField(name, "Enter a decimal number without currency symbols or grouping separators.");
            }
        }
        <E extends Enum<E>> E selection(String name, Class<E> type, E fallback) {
            String value = text(name, 50);
            if (value == null && fallback != null) return fallback;
            if (value != null) {
                try {
                    return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) {
                    // Report the permitted options alongside the row.
                }
            }
            throw new InvalidField(name, "Choose one of " + Arrays.toString(type.getEnumConstants()) + ".");
        }
    }

    private static final class InvalidField extends RuntimeException {
        final String column;
        InvalidField(String column, String message) { super(message); this.column = column; }
    }
    private static final class RowValidation extends RuntimeException {
        final Map<String, String> fields;
        RowValidation(Map<String, String> fields) { this.fields = fields; }
    }
    record Issue(int row, String column, String reason) {}
    record Preview(int row, String reference, String status, String details) {}
    record Plan(int row, String reference, String details, WarehouseDTO warehouse, ProductDTO product,
                Long warehouseId, Long productId, Long inventoryId, int quantity, int reorder,
                int expectedOnHand, int expectedReserved, String remarks) {}
    record Validation(int total, int duplicates, int invalid, List<Plan> plans, List<Preview> previews, List<Issue> issues) {}
}
