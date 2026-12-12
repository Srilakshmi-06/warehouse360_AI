package com.example.warehouse360.bulk;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/bulk-import")
class BulkImportController {
    private final BulkImportService imports;
    BulkImportController(BulkImportService imports) { this.imports = imports; }

    @GetMapping("/templates/{kind}")
    ResponseEntity<String> template(@PathVariable ImportKind kind) {
        return csv("warehouse360-" + kind.name().toLowerCase(Locale.ROOT) + "-template.csv",
                ImportCsv.render(kind.headers, kind.samples));
    }

    @PostMapping(value = "/preview/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    BulkImportService.View preview(@PathVariable ImportKind kind, @RequestParam MultipartFile file, Authentication user)
            throws IOException {
        if (file.getSize() > ImportCsv.MAX_BYTES) throw ImportCsv.error("CSV exceeds 1 MB.");
        return imports.preview(user.getName(), kind, file.getBytes());
    }

    @GetMapping("/{id}")
    BulkImportService.View get(@PathVariable String id, Authentication user) { return imports.get(user.getName(), id); }

    @PostMapping("/{id}/confirm")
    BulkImportService.View confirm(@PathVariable String id, Authentication user) { return imports.confirm(user.getName(), id); }

    @PostMapping("/{id}/advance")
    BulkImportService.View advance(@PathVariable String id, @Valid @RequestBody Advance input, Authentication user) {
        return imports.advance(user.getName(), id, input.processed());
    }

    @GetMapping("/{id}/errors.csv")
    ResponseEntity<String> errors(@PathVariable String id, Authentication user) {
        return csv("warehouse360-import-errors.csv", imports.errorCsv(user.getName(), id));
    }

    private static ResponseEntity<String> csv(String filename, String content) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store").body(content);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> error(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("message", error.getReason()));
    }

    record Advance(@NotNull @PositiveOrZero Integer processed) {}
}
