package com.example.warehouse360.rag;

import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/assistant")
class AssistantController {
    private final DocumentAssistant assistant;

    AssistantController(DocumentAssistant assistant) {
        this.assistant = assistant;
    }

    @PostMapping("/ask")
    DocumentAssistant.Result ask(@Valid @RequestBody Question question) {
        return assistant.ask(question.question().strip());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> assistantError(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getReason()));
    }

    record Question(@NotBlank @Size(max = 600) String question) {}
}
