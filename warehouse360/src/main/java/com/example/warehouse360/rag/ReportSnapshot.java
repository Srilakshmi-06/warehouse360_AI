package com.example.warehouse360.rag;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

record ReportSnapshot(UUID id, String title, ReportQuery query, Instant capturedAt, String filters,
                      List<String> columns, List<List<Object>> rows, Chart chart, String note) {
    static final int PREVIEW_ROWS = 12;
    record Chart(String type, int labelColumn, List<Integer> series, String unit) {}

    Preview preview() {
        return new Preview(id, title, capturedAt, filters, columns, rows.stream().limit(PREVIEW_ROWS).toList(),
                rows.size(), chart, chart == null ? List.of() : rows.stream().limit(366).toList(), totals(), note);
    }

    record Preview(UUID id, String title, Instant capturedAt, String filters, List<String> columns,
                   List<List<Object>> rows, int rowCount, Chart chart, List<List<Object>> chartRows,
                   java.util.Map<String, java.math.BigDecimal> totals, String note) {}

    java.util.Map<String, java.math.BigDecimal> totals() {
        var totals = new java.util.LinkedHashMap<String, java.math.BigDecimal>();
        var numericColumns = switch (query.kind()) {
            case STOCK_BY_WAREHOUSE -> List.of(1, 2, 3, 4);
            case MOVEMENTS_OVER_TIME -> List.of(1, 2, 3);
            case MOVEMENT_RECORDS -> List.of(9);
            case TRANSFERS_BY_STATUS, VALUE_BY_WAREHOUSE, VALUE_BY_CATEGORY -> List.of(1);
            default -> List.<Integer>of();
        };
        for (int column : numericColumns) {
            totals.put(columns.get(column), rows.stream().map(row -> new java.math.BigDecimal(row.get(column).toString()))
                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add));
        }
        return totals;
    }

    String csv() {
        var output = new StringBuilder("\uFEFF");
        appendRow(output, columns);
        rows.forEach(row -> appendRow(output, row));
        return output.toString();
    }

    private static void appendRow(StringBuilder output, List<?> fields) {
        var line = new java.util.StringJoiner(",");
        for (Object field : fields) {
            String value = field == null ? "" : field.toString();
            if (field instanceof String && (value.matches("(?s)^[\\s\\p{Cf}]*[=+@-].*")
                    || (!value.isEmpty() && "\t\r\n".indexOf(value.charAt(0)) >= 0))) {
                value = "'" + value;
            }
            line.add("\"" + value.replace("\"", "\"\"") + "\"");
        }
        output.append(line).append("\r\n");
    }
}
