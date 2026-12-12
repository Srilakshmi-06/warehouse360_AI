package com.example.warehouse360.rag;

import jakarta.validation.Validator;
import jakarta.validation.constraints.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;

import java.lang.reflect.RecordComponent;
import java.util.*;
import java.util.function.Function;

import static com.example.warehouse360.rag.ToolArguments.*;

@Component
class ToolRegistry {
    private final Map<String, Tool<?>> tools = new LinkedHashMap<>();
    private final Validator validator;

    ToolRegistry(WarehouseTools w, DocumentAssistant documents, Validator validator, ReportService reports) {
        this.validator = validator;
        read("list_warehouses", "Find warehouses by name or city and return their IDs.", Catalog.class, w::warehouses);
        read("list_products", "Find products by name or SKU and return their IDs.", Catalog.class, w::products);
        read("check_stock", "Read current available, reserved and incoming stock and reorder level for a product at a warehouse.", Stock.class, w::stock);
        read("list_warehouse_inventory", "List current inventory at a warehouse.", Warehouse.class, w::warehouseInventory);
        read("find_low_stock", "Read current low-stock items.", OptionalWarehouse.class, w::lowStock);
        read("get_inventory_value", "Read total inventory value across all warehouses.", Empty.class, w::value);
        read("list_stock_movements", "Read recent stock movements, optionally by warehouse.", OptionalWarehouse.class, w::movements);
        read("list_transfers", "Read recent transfers, optionally by status.", Transfers.class, w::transfers);
        read("compare_stock", "Compare one product's current stock across warehouses.", Product.class, w::compare);
        read("search_documents", "Retrieve passages about warehouse policies and procedures.", Search.class,
                args -> documents.search(args.query()));
        read("generate_report", "Generate a new live table, CSV snapshot and supported chart. Use MOVEMENT_RECORDS to explain recorded stock changes and REPLENISHMENT to find transfer sources.", ReportQuery.class, reports::generate);
        read("reuse_latest_report", "Show the latest report snapshot again for export when filters have not changed.", Empty.class,
                args -> ReuseReport.LATEST);
        action("stock_in", "Stock in", StockChange.class, false, w::stockPreview, w::stockIn);
        action("stock_out", "Stock out", StockChange.class, false, w::stockPreview, w::stockOut);
        action("request_transfer", "Request transfer", RequestTransfer.class, false, w::requestPreview, w::request);
        action("approve_transfer", "Approve transfer", ApproveTransfer.class, true, w::approvePreview, w::approve);
        action("update_reorder_level", "Update reorder level", Reorder.class, true, w::reorderPreview, w::reorder);
    }

    private <T> void read(String name, String description, Class<T> type, Function<T, Object> execute) {
        tools.put(name, new Tool<>(name, description, type, false, null, execute));
    }

    private <T> void action(String name, String label, Class<T> type, boolean admin,
                            Function<T, String> preview, Function<T, Object> execute) {
        tools.put(name, new Tool<>(name, "Preview " + label + " for explicit user confirmation.", type, admin, preview, execute));
    }

    List<Map<String, Object>> declarations(Authentication user) {
        return tools.values().stream().filter(tool -> WarehouseTools.permitted(user, tool.admin()))
                .map(Tool::declaration).toList();
    }

    Object invoke(String name, JsonNode args, Authentication user) {
        var tool = authorized(name, user);
        return invoke(tool, args);
    }

    Object execute(Proposal proposal, Authentication user) {
        var tool = authorized(proposal.tool(), user);
        if (tool.preview() == null) throw new IllegalArgumentException("Unknown action.");
        return execute(tool, proposal.arguments());
    }

    private Tool<?> authorized(String name, Authentication user) {
        var tool = tools.get(name);
        if (tool == null) throw new IllegalArgumentException("Unknown tool.");
        if (!WarehouseTools.permitted(user, tool.admin())) throw new IllegalArgumentException("Permission denied.");
        return tool;
    }

    private <T> Object invoke(Tool<T> tool, JsonNode args) {
        T input = parse(tool.type(), args);
        if (tool.preview() == null) return tool.execute().apply(input);
        return new Proposal(tool.name(), args, tool.preview().apply(input));
    }

    private <T> Object execute(Tool<T> tool, JsonNode args) {
        return tool.execute().apply(parse(tool.type(), args));
    }

    private <T> T parse(Class<T> type, JsonNode args) {
        JsonNode values = args.isMissingNode() ? JsonNodeFactory.instance.objectNode() : args;
        if (!values.isObject()) throw new IllegalArgumentException("Tool arguments must be an object.");
        var fields = Arrays.asList(type.getRecordComponents());
        if (fields.stream().filter(field -> values.has(field.getName())).count() != values.size()) {
            throw new IllegalArgumentException("Unknown tool argument.");
        }
        for (var field : fields) {
            var value = values.path(field.getName());
            if (value.isMissingNode()) continue;
            var javaType = field.getType();
            boolean valid = javaType == Integer.class ? value.isIntegralNumber() && value.canConvertToInt()
                    : javaType == Long.class ? value.isIntegralNumber() && value.canConvertToLong()
                    : javaType == List.class ? arrayOfIds(value) : value.isTextual();
            if (!valid) throw new IllegalArgumentException("Invalid value for " + field.getName() + ".");
        }
        T input;
        try {
            input = JsonMapper.shared().treeToValue(values, type);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Invalid tool arguments.");
        }
        var errors = validator.validate(input);
        if (!errors.isEmpty()) {
            var error = errors.iterator().next();
            throw new IllegalArgumentException(error.getPropertyPath() + " " + error.getMessage());
        }
        return input;
    }


    private static boolean arrayOfIds(JsonNode value) {
        if (!value.isArray()) return false;
        for (var item : value) {
            if (!item.isIntegralNumber() || !item.canConvertToLong()) return false;
        }
        return true;
    }

    enum ReuseReport { LATEST }
    record Proposal(String tool, JsonNode arguments, String details) {}

    private record Tool<T>(String name, String description, Class<T> type, boolean admin,
                           Function<T, String> preview, Function<T, Object> execute) {
        Map<String, Object> declaration() {
            var properties = new LinkedHashMap<String, Object>();
            var required = new ArrayList<String>();
            for (var component : type.getRecordComponents()) {
                try {
                    var field = type.getDeclaredField(component.getName());
                    var schema = new LinkedHashMap<String, Object>();
                    var javaType = field.getType();
                    boolean numeric = javaType == Integer.class || javaType == Long.class;
                    boolean array = javaType == List.class;
                    schema.put("type", array ? "array" : numeric ? "integer" : "string");
                    if (array) schema.put("items", Map.of("type", "integer", "minimum", 1));
                    schema.put("description", component.getAnnotation(Description.class).value());
                    if (javaType.isEnum()) schema.put("enum", Arrays.stream(javaType.getEnumConstants()).map(Object::toString).toList());
                    if (numeric) schema.put("maximum", javaType == Integer.class ? (long) Integer.MAX_VALUE : Long.MAX_VALUE);
                    if (field.isAnnotationPresent(Positive.class)) schema.put("minimum", 1);
                    if (field.isAnnotationPresent(PositiveOrZero.class)) schema.put("minimum", 0);
                    var size = field.getAnnotation(Size.class);
                    boolean notBlank = field.isAnnotationPresent(NotBlank.class);
                    if (size != null) {
                        schema.put(array ? "maxItems" : "maxLength", size.max());
                        schema.put(array ? "minItems" : "minLength", Math.max(size.min(), notBlank ? 1 : 0));
                    }
                    var pattern = field.getAnnotation(Pattern.class);
                    if (pattern != null) schema.put("pattern", pattern.regexp());
                    if (field.isAnnotationPresent(NotNull.class) || notBlank) required.add(field.getName());
                    properties.put(component.getName(), schema);
                } catch (NoSuchFieldException ex) {
                    throw new IllegalStateException(ex);
                }
            }
            return Map.of("name", name, "description", description, "parametersJsonSchema",
                    Map.of("type", "object", "properties", properties, "required", required,
                            "additionalProperties", false));
        }
    }
}
