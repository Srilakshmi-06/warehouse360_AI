package com.example.warehouse360.bulk;

import java.util.List;

enum ImportKind {
    WAREHOUSES(List.of("warehouseCode", "name", "location", "address", "capacity", "contactNumber", "status"),
            List.of(List.of("WH-CHN", "Chennai Central", "Chennai", "12 Example Road", "5000", "9876543210", "ACTIVE"),
                    List.of("WH-CBE", "Coimbatore Depot", "Coimbatore", "", "3000", "", "ACTIVE"))),
    PRODUCTS(List.of("sku", "name", "description", "category", "unitPrice", "unitOfMeasure", "status"),
            List.of(List.of("DELL-001", "Dell Laptop", "Business laptop", "ELECTRONICS", "49999.00", "units", "ACTIVE"),
                    List.of("PAPER-A4", "A4 Paper", "500 sheets per pack", "STATIONERY", "250.00", "packs", "ACTIVE"))),
    INVENTORY(List.of("warehouseCode", "sku", "openingQuantity", "reorderLevel"),
            List.of(List.of("WH-CHN", "DELL-001", "25", "10"), List.of("WH-CBE", "PAPER-A4", "", "15"))),
    ADJUSTMENTS(List.of("warehouseCode", "sku", "quantityChange", "remarks"),
            List.of(List.of("WH-CHN", "DELL-001", 5, "Count correction"), List.of("WH-CBE", "PAPER-A4", -2, "Damaged units removed")));

    final List<String> headers;
    final List<List<?>> samples;
    ImportKind(List<String> headers, List<List<?>> samples) {
        this.headers = headers;
        this.samples = samples;
    }
}
