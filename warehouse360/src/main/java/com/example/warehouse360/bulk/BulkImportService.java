package com.example.warehouse360.bulk;

import com.example.warehouse360.dto.InventoryDTO;
import com.example.warehouse360.exception.DuplicateResourceException;
import com.example.warehouse360.exception.InvalidOperationException;
import com.example.warehouse360.exception.ResourceNotFoundException;
import com.example.warehouse360.service.InventoryService;
import com.example.warehouse360.service.ProductService;
import com.example.warehouse360.service.WarehouseService;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
class BulkImportService {
    private static final int BATCH_SIZE = 20;
    private static final JsonMapper JSON = JsonMapper.shared();

    private final BulkImportJobs jobs;
    private final ImportValidator validator;
    private final WarehouseService warehouses;
    private final ProductService products;
    private final InventoryService inventory;
    private final EntityManager entities;
    private final TransactionTemplate rowTransaction;

    BulkImportService(BulkImportJobs jobs, ImportValidator validator, WarehouseService warehouses,
                      ProductService products, InventoryService inventory, EntityManager entities,
                      PlatformTransactionManager transactions) {
        this.jobs = jobs;
        this.validator = validator;
        this.warehouses = warehouses;
        this.products = products;
        this.inventory = inventory;
        this.entities = entities;
        rowTransaction = new TransactionTemplate(transactions);
        rowTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        rowTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    View preview(String owner, ImportKind kind, byte[] content) {
        var validation = validator.validate(kind, content);
        var job = new BulkImportJob();
        job.id = UUID.randomUUID().toString();
        job.owner = owner;
        job.kind = kind;
        job.state = BulkImportJob.State.VALIDATED;
        job.createdAt = Instant.now();
        job.expiresAt = job.createdAt.plus(Duration.ofMinutes(30));
        job.totalRows = validation.total();
        job.duplicates = validation.duplicates();
        job.invalidRows = validation.invalid();
        job.planned = validation.plans().size();
        job.previewJson = JSON.writeValueAsString(validation.previews());
        job.planJson = JSON.writeValueAsString(validation.plans());
        job.errorsJson = JSON.writeValueAsString(validation.issues());
        return view(jobs.save(job));
    }

    @Transactional(readOnly = true)
    View get(String owner, String id) { return view(owned(owner, id)); }

    @Transactional
    View confirm(String owner, String id) {
        var job = lock(owner, id);
        if (job.state != BulkImportJob.State.VALIDATED) return view(job);
        if (!Instant.now().isBefore(job.expiresAt)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This preview expired. Upload the CSV again.");
        }
        if (job.invalidRows > 0) throw ImportCsv.error("Correct all validation errors and upload a new preview.");
        job.state = job.planned == 0 ? BulkImportJob.State.COMPLETE : BulkImportJob.State.RUNNING;
        if (job.planned == 0) job.planJson = null;
        return view(job);
    }

    View advance(String owner, String id, int expected) {
        var work = rowTransaction.execute(status -> {
            var job = lock(owner, id);
            if (job.state == BulkImportJob.State.VALIDATED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Confirm the preview before applying rows.");
            }
            if (job.state == BulkImportJob.State.COMPLETE || job.processed != expected) return null;
            return new Batch(job.kind, JSON.readValue(job.planJson, ImportValidator.Plan[].class));
        });
        if (work != null) {
            for (int i = expected; i < Math.min(expected + BATCH_SIZE, work.rows().length); i++) {
                if (!applyRow(owner, id, i, work.kind(), work.rows()[i])) break;
            }
        }
        return rowTransaction.execute(status -> view(lock(owner, id)));
    }

    private boolean applyRow(String owner, String id, int index, ImportKind kind, ImportValidator.Plan row) {
        try {
            return Boolean.TRUE.equals(rowTransaction.execute(status -> {
                var job = lock(owner, id);
                if (!next(job, index)) return false;
                execute(kind, row, id);
                job.applied++;
                finish(job);
                return true;
            }));
        } catch (DuplicateResourceException ex) {
            return finishFailedRow(owner, id, index, row, kind != ImportKind.ADJUSTMENTS, ex.getMessage());
        } catch (InvalidOperationException | ResourceNotFoundException ex) {
            return finishFailedRow(owner, id, index, row, false, ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            return finishFailedRow(owner, id, index, row, false, "Database constraints rejected this row. Revalidate against current records.");
        }
    }

    private boolean finishFailedRow(String owner, String id, int index, ImportValidator.Plan row, boolean duplicate, String reason) {
        return Boolean.TRUE.equals(rowTransaction.execute(status -> {
            var job = lock(owner, id);
            if (!next(job, index)) return false;
            if (duplicate) job.skipped++;
            var errors = new ArrayList<>(issues(job));
            errors.add(new ImportValidator.Issue(row.row(), "(apply)", duplicate ? "Skipped: " + reason : reason));
            job.errorsJson = JSON.writeValueAsString(errors);
            finish(job);
            return true;
        }));
    }

    private void execute(ImportKind kind, ImportValidator.Plan row, String id) {
        var audit = "Bulk import " + id + ", CSV row " + row.row();
        switch (kind) {
            case WAREHOUSES -> warehouses.createWarehouse(row.warehouse());
            case PRODUCTS -> products.createProduct(row.product());
            case INVENTORY -> inventory.createImportedInventory(new InventoryDTO(row.warehouseId(), row.productId(),
                    row.quantity(), row.reorder()), audit);
            case ADJUSTMENTS -> inventory.adjustImportedInventory(row.inventoryId(), row.expectedOnHand(),
                    row.expectedReserved(), row.quantity(), row.remarks() == null ? audit : audit + ": " + row.remarks());
        }
    }

    @Transactional(readOnly = true)
    String errorCsv(String owner, String id) {
        return ImportCsv.render(List.of("rowNumber", "column", "reason"), issues(owned(owner, id)).stream()
                .map(issue -> List.of(issue.row(), issue.column(), issue.reason())).toList());
    }

    private static boolean next(BulkImportJob job, int index) {
        return job.state == BulkImportJob.State.RUNNING && job.processed == index;
    }

    private static void finish(BulkImportJob job) {
        job.processed++;
        if (job.processed == job.planned) {
            job.state = BulkImportJob.State.COMPLETE;
            job.planJson = null;
        }
    }

    private BulkImportJob owned(String owner, String id) {
        return jobs.findByIdAndOwner(id, owner).orElseThrow(BulkImportService::missing);
    }

    private BulkImportJob lock(String owner, String id) {
        // A batch request can retain entities from one row transaction into the next.
        entities.clear();
        return jobs.lockOwned(id, owner).orElseThrow(BulkImportService::missing);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Import not found.");
    }

    private static List<ImportValidator.Issue> issues(BulkImportJob job) {
        return List.of(JSON.readValue(job.errorsJson, ImportValidator.Issue[].class));
    }

    private static View view(BulkImportJob job) {
        return new View(job.id, job.kind, job.state, job.expiresAt, job.totalRows, job.planned, job.duplicates,
                job.invalidRows, job.processed, job.applied, job.skipped, job.processed - job.applied - job.skipped,
                List.of(JSON.readValue(job.previewJson, ImportValidator.Preview[].class)), issues(job));
    }

    private record Batch(ImportKind kind, ImportValidator.Plan[] rows) {}
    record View(String id, ImportKind kind, BulkImportJob.State state, Instant expiresAt,
                int totalRows, int ready, int duplicates, int invalidRows, int processed, int applied, int skipped,
                int failed, List<ImportValidator.Preview> rows, List<ImportValidator.Issue> errors) {}
}
