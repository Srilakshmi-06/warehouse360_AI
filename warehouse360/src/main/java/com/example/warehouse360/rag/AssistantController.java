package com.example.warehouse360.rag;

import java.util.Map;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/assistant")
class AssistantController {
    private final DocumentAssistant assistant;
    private final WarehouseAgent agent;
    private final ChatStore chats;

    AssistantController(DocumentAssistant assistant, WarehouseAgent agent, ChatStore chats) {
        this.assistant = assistant;
        this.agent = agent;
        this.chats = chats;
    }

    @PostMapping("/ask")
    DocumentAssistant.Result ask(@Valid @RequestBody Question question) {
        return assistant.ask(question.question().strip());
    }

    @GetMapping("/conversations")
    List<ChatStore.Summary> list(Authentication user) {
        return chats.list(user.getName());
    }

    @PostMapping("/conversations")
    @ResponseStatus(HttpStatus.CREATED)
    ChatStore.View create(Authentication user) {
        return chats.create(user.getName());
    }

    @GetMapping("/conversations/{id}")
    ChatStore.View open(@PathVariable Long id, Authentication user) {
        return chats.open(id, user.getName());
    }

    @PatchMapping("/conversations/{id}")
    ChatStore.Summary rename(@PathVariable Long id, @Valid @RequestBody Title title, Authentication user) {
        return chats.rename(id, user.getName(), title.title().strip());
    }

    @DeleteMapping("/conversations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, Authentication user) {
        chats.delete(id, user.getName());
    }

    @PostMapping("/conversations/{id}/messages")
    ChatStore.View send(@PathVariable Long id, @Valid @RequestBody Question input, Authentication user) {
        String question = input.question().strip();
        try {
            return answerAndSave(id, question, user);
        } catch (ChatStore.StaleConversation ex) {
            return answerAndSave(id, question, user);
        }
    }

    private ChatStore.View answerAndSave(Long id, String question, Authentication user) {
        var context = chats.context(id, user.getName(), question);
        var reply = agent.answer(context.turns(), user);
        return chats.append(id, user.getName(), context.revision(), question, reply);
    }

    @PostMapping("/conversations/{id}/confirm")
    ChatStore.View confirm(@PathVariable Long id, @Valid @RequestBody Confirmation input, Authentication user) {
        return chats.confirm(id, input.token(), user);
    }

    @GetMapping("/documents/{filename}")
    ResponseEntity<FileSystemResource> document(@PathVariable String filename) {
        var path = assistant.document(filename);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(filename, java.nio.charset.StandardCharsets.UTF_8)
                                .build().toString())
                .body(new FileSystemResource(path));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> assistantError(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getReason()));
    }

    record Question(@NotBlank @Size(max = 600) String question) {}
    record Title(@NotBlank @Size(max = 160) String title) {}
    record Confirmation(@NotBlank @Size(min = 36, max = 36) String token) {}
}
