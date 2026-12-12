package com.example.warehouse360.rag;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.entity.Product;
import com.example.warehouse360.entity.Warehouse;
import com.example.warehouse360.enums.*;
import com.example.warehouse360.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class ReportService {
    static final int EXPORT_LIMIT = 10_000;
    private final InventoryService inventory;
    private final WarehouseService warehouses;
    private final ProductService products;
    private final StockMovementService movements;
    private final StockTransferService transfers;

    ReportService(InventoryService inventory, WarehouseService warehouses, ProductService products,
                  StockMovementService movements, StockTransferService transfers) {
        this.inventory = inventory;
        this.warehouses = warehouses;
        this.products = products;
        this.movements = movements;
        this.transfers = transfers;
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public ReportSnapshot generate(ReportQuery query) {
        var warehouseIndex = warehouses.getAllWarehouses().stream()
                .collect(Collectors.toMap(Warehouse::getId, Function.identity()));
        var productIndex = products.getAllProducts().stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        var ids = query.warehouseIds() == null ? List.<Long>of() : query.warehouseIds().stream().distinct().toList();
        if (!warehouseIndex.keySet().containsAll(ids)) throw new IllegalArgumentException("One or more warehouse IDs do not exist.");
        if (query.productId() != null && !productIndex.containsKey(query.productId())) {
            throw new IllegalArgumentException("Product ID does not exist.");
        }
        var filters = new Filters(query, ids, productIndex);
        var now = Instant.now();
        var dataset = switch (query.kind()) {
            case MOVEMENTS_OVER_TIME, MOVEMENT_RECORDS -> movementReport(filters);
            case TRANSFERS_BY_STATUS, TRANSFER_RECORDS -> transferReport(filters);
            default -> inventoryReport(filters, warehouseIndex);
        };
        if (dataset.rows().size() > EXPORT_LIMIT) {
            throw new IllegalArgumentException("This report exceeds 10,000 rows. Narrow the filters and try again.");
        }
        String filterLabel = (ids.isEmpty() ? "All warehouses" : ids.stream().map(id -> warehouseIndex.get(id).getName())
                .collect(Collectors.joining(", "))) + " | "
                + (query.productId() == null ? "All products" : productIndex.get(query.productId()).getName())
                + (query.category() == null ? "" : " | " + query.category())
                + (dataset.dates().isEmpty() ? "" : " | " + dataset.dates());
        return new ReportSnapshot(UUID.randomUUID(), dataset.title(), query, now, filterLabel, dataset.columns(),
                dataset.rows(), dataset.chart(), dataset.note());
    }

    private Dataset inventoryReport(Filters filters, Map<Long, Warehouse> warehouseIndex) {
        var all = inventory.getAllInventory();
        var selected = all.stream().filter(row -> filters.warehouse(row.getWarehouseId()) && filters.product(row.getProductId())).toList();
        return switch (filters.query().kind()) {
            case STOCK_BY_WAREHOUSE -> {
                var groups = selected.stream().collect(Collectors.groupingBy(InventoryResponseDTO::getWarehouseId));
                var rows = groups.entrySet().stream().sorted(Comparator.comparing(e -> warehouseIndex.get(e.getKey()).getName()))
                        .map(e -> row(warehouseIndex.get(e.getKey()).getName(), sumAvailable(e.getValue()),
                                e.getValue().stream().mapToLong(InventoryResponseDTO::getQuantity).sum(),
                                e.getValue().stream().mapToLong(InventoryResponseDTO::getReservedQuantity).sum(),
                                e.getValue().stream().mapToLong(InventoryResponseDTO::getIncomingQuantity).sum())).toList();
                yield new Dataset("Stock by warehouse", List.of("Warehouse", "Available units", "On-hand units", "Reserved units", "Incoming units"),
                        rows, bar("units", 1), "", "Warehouses without matching inventory records have no row.");
            }
            case LOW_STOCK -> new Dataset("Low-stock items",
                    List.of("Warehouse", "Product", "SKU", "Available units", "Reorder units", "Incoming units", "Shortfall units"),
                    selected.stream().filter(InventoryResponseDTO::isLowStock).map(item -> row(item.getWarehouseName(),
                            item.getProductName(), item.getSku(), item.getAvailableQuantity(), item.getReorderLevel(),
                            item.getIncomingQuantity(), shortfall(item))).toList(), null, "",
                    "Items at or below their reorder level appear here. Incoming units are shown separately.");
            case REPLENISHMENT -> replenishment(selected, all, warehouseIndex, filters.products());
            case VALUE_BY_CATEGORY -> values(selected, row -> filters.products().get(row.getProductId()).getCategory().name(), "Category");
            case VALUE_BY_WAREHOUSE -> values(selected, InventoryResponseDTO::getWarehouseName, "Warehouse");
            default -> throw new IllegalArgumentException("Unsupported report kind.");
        };
    }

    private static Dataset replenishment(List<InventoryResponseDTO> selected, List<InventoryResponseDTO> all,
                                         Map<Long, Warehouse> warehouses, Map<Long, Product> products) {
        var candidates = all.stream().filter(row -> warehouses.get(row.getWarehouseId()).getStatus() == WarehouseStatus.ACTIVE)
                .collect(Collectors.groupingBy(InventoryResponseDTO::getProductId));
        var rows = new ArrayList<List<Object>>();
        for (var item : selected) {
            long needed = shortfall(item);
            if (needed == 0) continue;
            var sources = candidates.getOrDefault(item.getProductId(), List.of()).stream()
                    .filter(source -> !source.getWarehouseId().equals(item.getWarehouseId())
                            && (long) source.getAvailableQuantity() - source.getReorderLevel() >= needed)
                    .sorted(Comparator.comparing(InventoryResponseDTO::getAvailableQuantity).reversed()).toList();
            boolean eligible = warehouses.get(item.getWarehouseId()).getStatus() == WarehouseStatus.ACTIVE
                    && products.get(item.getProductId()).getStatus() == ProductStatus.ACTIVE;
            if (!eligible || sources.isEmpty()) rows.add(replenishmentRow(item, needed, null));
            else sources.forEach(source -> rows.add(replenishmentRow(item, needed, source)));
            if (rows.size() > EXPORT_LIMIT) throw new IllegalArgumentException("Narrow the replenishment filters to fewer than 10,000 rows.");
        }
        return new Dataset("Replenishment recommendations",
                List.of("Destination", "Product", "SKU", "Available units", "Reorder units", "Incoming units",
                        "Shortfall units", "Suggested source", "Source available units", "Source reorder units", "Source warehouse ID",
                        "Destination warehouse ID", "Product ID"),
                rows, null, "", "Shortfall equals reorder level minus available units. Suggested transfers preserve the source reorder level. Review incoming stock and destination capacity before requesting.");
    }

    private static List<Object> replenishmentRow(InventoryResponseDTO item, long needed, InventoryResponseDTO source) {
        return row(item.getWarehouseName(), item.getProductName(), item.getSku(), item.getAvailableQuantity(),
                item.getReorderLevel(), item.getIncomingQuantity(), needed,
                source == null ? "No eligible source" : source.getWarehouseName(),
                source == null ? "" : source.getAvailableQuantity(), source == null ? "" : source.getReorderLevel(),
                source == null ? "" : source.getWarehouseId(), item.getWarehouseId(), item.getProductId());
    }

    private static Dataset values(List<InventoryResponseDTO> rows, Function<InventoryResponseDTO, String> group, String label) {
        var totals = new TreeMap<String, BigDecimal>();
        rows.forEach(item -> totals.merge(group.apply(item), item.getInventoryValue(), BigDecimal::add));
        return new Dataset("Inventory value by " + label.toLowerCase(Locale.ROOT), List.of(label, "Inventory value (INR)"),
                totals.entrySet().stream().map(entry -> row(entry.getKey(), entry.getValue())).toList(),
                bar("INR", 1), "", "Value uses on-hand stock and the current product unit price.");
    }

    private Dataset movementReport(Filters filters) {
        var dates = Dates.forQuery(filters.query());
        var entries = movements.getByDateRange(dates.start().atStartOfDay(),
                        dates.end().plusDays(1).atStartOfDay()).stream()
                .filter(item -> dates.contains(item.getMovementDate()))
                .filter(item -> filters.warehouse(item.getWarehouseId()) && filters.product(item.getProductId())).toList();
        if (filters.query().kind() == ReportQuery.Kind.MOVEMENT_RECORDS) {
            return new Dataset("Stock movement records", List.of("Movement ID", "Date and time", "Warehouse", "Product", "SKU",
                    "Type", "Quantity units", "Previous units", "Current units", "Net change units", "Remarks"),
                    entries.stream().map(item -> row(item.getId(), item.getMovementDate().toString(), item.getWarehouseName(),
                            item.getProductName(), item.getSku(), item.getMovementType().name(), item.getQuantity(),
                            item.getPreviousQuantity(), item.getCurrentQuantity(), delta(item), item.getRemarks())).toList(),
                    null, dates.toString(), "Only recorded movements are included. Transfer references appear in remarks when recorded.");
        }
        var days = new TreeMap<LocalDate, long[]>();
        dates.start().datesUntil(dates.end().plusDays(1)).forEach(date -> days.put(date, new long[3]));
        for (var item : entries) {
            var counts = days.get(item.getMovementDate().toLocalDate());
            long change = delta(item);
            counts[0] += Math.max(0, change);
            counts[1] += Math.max(0, -change);
            counts[2]++;
        }
        return new Dataset("Stock movements over time", List.of("Date", "Units added", "Units removed", "Movement records"),
                days.entrySet().stream().map(e -> row(e.getKey().toString(), e.getValue()[0], e.getValue()[1], e.getValue()[2])).toList(),
                new ReportSnapshot.Chart("line", 0, List.of(1, 2), "units"), dates.toString(),
                "Days with zero show no matching recorded movements. Transfers can create an outgoing and an incoming entry.");
    }

    private Dataset transferReport(Filters filters) {
        var dates = Dates.forQuery(filters.query());
        var records = transfers.getAllTransfers().stream().filter(transfer -> filters.product(transfer.getProductId())
                && (filters.warehouse(transfer.getSourceWarehouseId()) || filters.warehouse(transfer.getDestinationWarehouseId()))).toList();
        if (filters.query().kind() == ReportQuery.Kind.TRANSFER_RECORDS) {
            return new Dataset("Transfer records", List.of("Transfer ID", "Transfer code", "Source", "Destination",
                    "Product", "Quantity units", "Current status", "Requested", "Approved", "Dispatched", "Received"),
                    records.stream().filter(item -> dates.contains(item.getRequestedAt()) || dates.contains(item.getApprovedAt())
                                    || dates.contains(item.getDispatchedAt()) || dates.contains(item.getReceivedAt())
                                    || dates.contains(item.getRejectedAt()) || dates.contains(item.getCancelledAt()))
                            .map(item -> row(item.getId(), item.getTransferCode(), item.getSourceWarehouseName(),
                                    item.getDestinationWarehouseName(), item.getProductName(), item.getQuantity(),
                                    item.getStatus().name(), item.getRequestedAt(), item.getApprovedAt(), item.getDispatchedAt(),
                                    item.getReceivedAt())).toList(),
                    null, dates.toString(), "Matching transfers had at least one recorded workflow event in the selected period.");
        }
        var counts = new EnumMap<TransferStatus, Long>(TransferStatus.class);
        for (var transfer : records) {
            if (dates.contains(transfer.getRequestedAt())) {
                counts.merge(transfer.getStatus(), 1L, Long::sum);
            }
        }
        return new Dataset("Transfer counts by status", List.of("Current status", "Transfers"),
                Arrays.stream(TransferStatus.values()).map(status -> row(status.name(), counts.getOrDefault(status, 0L))).toList(),
                bar("transfers", 1), dates.toString(), "Counts are grouped by current status and filtered by request date.");
    }

    private static long delta(StockMovementResponseDTO item) { return (long) item.getCurrentQuantity() - item.getPreviousQuantity(); }
    private static long shortfall(InventoryResponseDTO item) { return Math.max(0L, (long) item.getReorderLevel() - item.getAvailableQuantity()); }
    private static long sumAvailable(List<InventoryResponseDTO> rows) { return rows.stream().mapToLong(InventoryResponseDTO::getAvailableQuantity).sum(); }
    private static List<Object> row(Object... cells) { return Arrays.asList(cells); }
    private static ReportSnapshot.Chart bar(String units, Integer... series) { return new ReportSnapshot.Chart("bar", 0, List.of(series), units); }

    private record Dataset(String title, List<String> columns, List<List<Object>> rows,
                           ReportSnapshot.Chart chart, String dates, String note) {}
    private record Filters(ReportQuery query, List<Long> warehouseIds, Map<Long, Product> products) {
        boolean warehouse(Long id) { return warehouseIds.isEmpty() || warehouseIds.contains(id); }
        boolean product(Long id) {
            return (query.productId() == null || query.productId().equals(id))
                    && (query.category() == null || products.get(id).getCategory() == query.category());
        }
    }
    private record Dates(LocalDate start, LocalDate end) {
        boolean contains(LocalDateTime date) {
            return date != null && !date.toLocalDate().isBefore(start) && !date.toLocalDate().isAfter(end);
        }

        static Dates forQuery(ReportQuery query) {
            try {
                var end = query.toDate() == null ? LocalDate.now() : LocalDate.parse(query.toDate());
                var start = query.fromDate() == null ? end.minusDays(29) : LocalDate.parse(query.fromDate());
                if (start.isAfter(end) || start.plusDays(365).isBefore(end)) {
                    throw new IllegalArgumentException("Use a valid date range of at most 366 calendar days.");
                }
                return new Dates(start, end);
            } catch (DateTimeParseException ex) {
                throw new IllegalArgumentException("Use valid dates in YYYY-MM-DD format.");
            }
        }
        @Override public String toString() { return start + " through " + end + " (server dates)"; }
    }
}
