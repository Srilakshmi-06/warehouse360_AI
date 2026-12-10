package com.example.warehouse360.rag;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class DocumentAssistantTest {
    @TempDir Path directory;

    @Test
    void retrievesCitedPdfPageAndRejectsAnInvalidCitation() throws Exception {
        try (var pdf = new PDDocument()) {
            addPage(pdf, "Inspect the packaging during receiving.");
            addPage(pdf, "Print the shipping label before dispatch.");
            pdf.save(directory.resolve("warehouse-sop.pdf").toFile());
        }

        var http = RestClient.builder().baseUrl("https://gemini.test/v1beta");
        var mock = MockRestServiceServer.bindTo(http).build();
        var gemini = new GeminiClient("test-only", "embed-model", "chat-model", http);
        var assistant = new DocumentAssistant(gemini, directory.toString());
        mock.expect(requestTo("https://gemini.test/v1beta/models/embed-model:batchEmbedContents"))
                .andExpect(header("x-goog-api-key", "test-only"))
                .andExpect(jsonPath("$.requests[0].taskType").value("RETRIEVAL_DOCUMENT"))
                .andRespond(withSuccess("""
                        {"embeddings":[{"values":[1,0]},{"values":[0,1]}]}
                        """, MediaType.APPLICATION_JSON));
        expectQuestion(mock);
        expectAnswer(mock, 1);
        expectQuestion(mock);
        expectAnswer(mock, 99);

        var answer = assistant.ask("What should I do before dispatch?");
        assertTrue(answer.found());
        assertEquals("Print the shipping label.", answer.answer());
        assertEquals(List.of(new DocumentAssistant.Source("warehouse-sop.pdf", 2)), answer.sources());

        var invalidAnswer = assistant.ask("What should I do before dispatch?");
        assertFalse(invalidAnswer.found());
        assertTrue(invalidAnswer.sources().isEmpty());
        mock.verify();
    }

    private void expectQuestion(MockRestServiceServer mock) {
        mock.expect(requestTo("https://gemini.test/v1beta/models/embed-model:embedContent"))
                .andExpect(jsonPath("$.taskType").value("RETRIEVAL_QUERY"))
                .andRespond(withSuccess("""
                        {"embedding":{"values":[0,2]}}
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectAnswer(MockRestServiceServer mock, int citation) {
        var mapper = JsonMapper.shared();
        var draft = mapper.writeValueAsString(new GeminiClient.Draft(true, "Print the shipping label.",
                List.of(citation)));
        var part = Map.of("text", draft);
        var envelope = Map.of("candidates", List.of(Map.of("content", Map.of("parts", List.of(part)))));
        mock.expect(requestTo("https://gemini.test/v1beta/models/chat-model:generateContent"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(
                        org.hamcrest.Matchers.containsString("[1] Print the shipping label before dispatch.")))
                .andRespond(withSuccess(mapper.writeValueAsString(envelope), MediaType.APPLICATION_JSON));
    }

    private void addPage(PDDocument pdf, String text) throws Exception {
        var page = new PDPage();
        pdf.addPage(page);
        try (var stream = new PDPageContentStream(pdf, page)) {
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
            stream.newLineAtOffset(50, 750);
            stream.showText(text);
            stream.endText();
        }
    }
}
