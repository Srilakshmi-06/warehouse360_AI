package com.example.warehouse360.rag;

import com.example.warehouse360.dto.InventoryDTO;
import com.example.warehouse360.dto.TransferActionDTO;
import com.example.warehouse360.entity.Product;
import com.example.warehouse360.entity.Warehouse;
import com.example.warehouse360.enums.ProductCategory;
import com.example.warehouse360.enums.TransferStatus;
import com.example.warehouse360.repository.ProductRepository;
import com.example.warehouse360.repository.WarehouseRepository;
import com.example.warehouse360.service.InventoryService;
import com.example.warehouse360.service.StockTransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.warehouse360.rag.WarehouseAgentTest.user;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.jpa.show-sql=false")
class AssistantTransferWorkflowTest {
    @Autowired ChatStore chats;
    @Autowired ToolRegistry tools;
    @Autowired InventoryService inventory;
    @Autowired StockTransferService transfers;
    @Autowired WarehouseRepository warehouses;
    @Autowired ProductRepository products;

    @Test
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    void requestPreviewCancelConfirmAndApprovalUseRealWarehouseServices() {
        String nonce = UUID.randomUUID().toString();
        var staff = user(nonce + "@example.com", "ROLE_STAFF");
        var admin = user(staff.getName(), "ROLE_ADMIN");
        var source = warehouse("Source", nonce + "-S");
        var destination = warehouse("Destination", nonce + "-D");
        var product = new Product();
        product.setName("Dell laptop test fixture");
        product.setSku(nonce);
        product.setCategory(ProductCategory.ELECTRONICS);
        product.setUnitPrice(BigDecimal.valueOf(10));
        product.setUnitOfMeasure("units");
        products.save(product);
        var row = inventory.createInventory(new InventoryDTO(source.getId(), product.getId(), 50, 10));
        long chatId = chats.create(staff.getName()).conversation().id();
        var arguments = JsonMapper.shared().valueToTree(Map.of("sourceWarehouseId", source.getId(),
                "destinationWarehouseId", destination.getId(), "productId", product.getId(),
                "quantity", 20, "reason", "Replenishment fixture"));
        var proposal = (ToolRegistry.Proposal) tools.invoke("request_transfer", arguments, staff);

        var preview = chats.append(chatId, staff.getName(), 0, "Request 20 Dell laptops",
                new WarehouseAgent.Reply("Review", List.of(), proposal));
        assertEquals(50, inventory.getInventoryById(row.getId()).getAvailableQuantity());
        assertNull(chats.cancel(chatId, preview.pending().token(), staff).pending());
        var afterCancel = chats.context(chatId, staff.getName(), "Prepare again");
        var next = chats.append(chatId, staff.getName(), afterCancel.revision(), "Prepare again",
                new WarehouseAgent.Reply("Review", List.of(), proposal));
        var result = chats.confirm(chatId, next.pending().token(), staff);
        assertNull(result.pending());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> chats.confirm(chatId, next.pending().token(), staff)).getStatusCode().value());
        var matching = transfers.getAllTransfers().stream().filter(item -> item.getProductId().equals(product.getId())).toList();
        assertEquals(1, matching.size());
        var requested = matching.get(0);
        assertTrue(result.messages().get(result.messages().size() - 1).text().contains(requested.getTransferCode()));
        assertEquals(TransferStatus.REQUESTED, requested.getStatus());
        assertEquals(50, inventory.getInventoryById(row.getId()).getAvailableQuantity());

        var approvalArgs = JsonMapper.shared().valueToTree(Map.of("transferId", requested.getId()));
        assertThrows(IllegalArgumentException.class, () -> tools.invoke("approve_transfer", approvalArgs, staff));
        var approval = (ToolRegistry.Proposal) tools.invoke("approve_transfer", approvalArgs, admin);
        var context = chats.context(chatId, admin.getName(), "Approve transfer");
        var approvalView = chats.append(chatId, admin.getName(), context.revision(), "Approve transfer",
                new WarehouseAgent.Reply("Review", List.of(), approval));
        chats.confirm(chatId, approvalView.pending().token(), admin);
        assertEquals(TransferStatus.APPROVED, transfers.getTransferById(requested.getId()).getStatus());
        assertEquals(30, inventory.getInventoryById(row.getId()).getAvailableQuantity());
        transfers.dispatchTransfer(requested.getId(), new TransferActionDTO());
        assertEquals(30, inventory.getInventoryById(row.getId()).getQuantity());
        transfers.receiveTransfer(requested.getId(), new TransferActionDTO());
        assertEquals(20, inventory.getByWarehouse(destination.getId()).get(0).getQuantity());
    }

    private Warehouse warehouse(String name, String code) {
        var warehouse = new Warehouse();
        warehouse.setWarehouseCode(code);
        warehouse.setName(name);
        warehouse.setLocation(name);
        warehouse.setCapacity(1000);
        return warehouses.save(warehouse);
    }
}
