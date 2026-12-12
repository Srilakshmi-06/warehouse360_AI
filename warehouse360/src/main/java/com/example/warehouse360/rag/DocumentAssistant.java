package com.example.warehouse360.rag;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class DocumentAssistant {
    private static final int CHUNK_SIZE = 800;
    private static final int CHUNK_OVERLAP = 150;
    private static final int MAX_CHUNKS = 1200;
    private static final int BATCH_SIZE = 24;
    private static final long MAX_FILE_SIZE = 15 * 1024 * 1024;
    private final GeminiClient gemini;
    private final Path directory;
    private volatile List<IndexedPassage> index;

    DocumentAssistant(GeminiClient gemini, @Value("${warehouse.rag.directory}") String directory) {
        this.gemini = gemini;
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    Result ask(String question) {
        if (!gemini.configured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The document assistant needs a Gemini API key in the backend configuration.");
        }
        var hits = search(question);
        var context = IntStream.range(0, hits.size())
                .mapToObj(i -> "[" + (i + 1) + "] " + hits.get(i).text()).toList();
        var draft = gemini.answer(question, context);
        if (draft == null || !draft.found() || draft.answer() == null || draft.answer().isBlank()
                || draft.passages() == null || draft.passages().isEmpty()
                || draft.passages().stream().anyMatch(i -> i == null || i < 1 || i > hits.size())) {
            return new Result(false, "I couldn’t find an answer in the warehouse documents.", List.of());
        }
        var sources = draft.passages().stream().map(i -> hits.get(i - 1).source()).distinct().toList();
        return new Result(true, draft.answer().strip(), sources);
    }

    List<Chunk> search(String question) {
        var passages = indexedPassages();
        double[] query = gemini.embedQuestion(question);
        return passages.stream()
                .map(passage -> new ScoredPassage(passage.chunk(), similarity(query, passage.vector())))
                .sorted(Comparator.comparingDouble(ScoredPassage::score).reversed())
                .limit(3).map(ScoredPassage::chunk).toList();
    }

    Path document(String filename) {
        Path path;
        try {
            path = directory.resolve(filename).normalize();
        } catch (java.nio.file.InvalidPathException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found.");
        }
        if (filename.contains("/") || filename.contains("\\") || !directory.equals(path.getParent())
                || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found.");
        }
        return path;
    }

    private List<IndexedPassage> indexedPassages() {
        var cached = index;
        return cached == null ? buildIndex() : cached;
    }

    private synchronized List<IndexedPassage> buildIndex() {
        if (index != null) return index;
        List<Chunk> chunks = readDocuments();
        if (chunks.isEmpty()) throw configurationError("Add a searchable PDF to the backend documents folder.");
        List<IndexedPassage> indexed = new ArrayList<>(chunks.size());
        for (int first = 0; first < chunks.size(); first += BATCH_SIZE) {
            var batch = chunks.subList(first, Math.min(first + BATCH_SIZE, chunks.size()));
            var vectors = gemini.embedDocuments(batch.stream().map(Chunk::text).toList());
            for (int i = 0; i < batch.size(); i++) indexed.add(new IndexedPassage(batch.get(i), vectors.get(i)));
        }
        index = List.copyOf(indexed);
        return index;
    }

    private List<Chunk> readDocuments() {
        if (!Files.isDirectory(directory)) return List.of();
        List<Chunk> chunks = new ArrayList<>();
        try (var files = Files.list(directory)) {
            var pdfs = files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))
                    .sorted().limit(31).toList();
            if (pdfs.size() > 30) throw configurationError("The documents folder can contain up to 30 PDFs.");
            for (Path path : pdfs) readPdf(path, chunks);
        } catch (IOException ex) {
            throw configurationError("Could not read the document folder. Check that its PDFs are readable and unencrypted.");
        }
        return chunks;
    }

    private void readPdf(Path path, List<Chunk> chunks) throws IOException {
        if (Files.size(path) > MAX_FILE_SIZE) throw configurationError("Each document must be 15 MB or smaller.");
        try (var document = Loader.loadPDF(path.toFile())) {
            if (!document.getCurrentAccessPermission().canExtractContent()) {
                throw configurationError("A PDF blocks text extraction.");
            }
            if (document.getNumberOfPages() > 200) {
                throw configurationError("Each document must have 200 pages or fewer.");
            }
            var stripper = new PDFTextStripper();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                var text = stripper.getText(document).replaceAll("\\s+", " ").strip();
                appendChunks(text, new Source(path.getFileName().toString(), page), chunks);
            }
        }
    }

    private static void appendChunks(String text, Source source, List<Chunk> chunks) {
        int[] characters = text.codePoints().toArray();
        for (int start = 0; start < characters.length; start += CHUNK_SIZE - CHUNK_OVERLAP) {
            int length = Math.min(CHUNK_SIZE, characters.length - start);
            if (chunks.size() == MAX_CHUNKS) throw configurationError("The documents exceed the 1,200 passage limit.");
            chunks.add(new Chunk(source, new String(characters, start, length)));
            if (start + length == characters.length) break;
        }
    }

    private static double similarity(double[] query, double[] document) {
        if (query.length != document.length) throw GeminiClient.unavailable();
        double score = 0;
        for (int i = 0; i < query.length; i++) score += query[i] * document[i];
        return score;
    }

    private static ResponseStatusException configurationError(String message) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    record Source(String document, int page) {}
    record Result(boolean found, String answer, List<Source> sources) {}
    record Chunk(Source source, String text) {}
    private record IndexedPassage(Chunk chunk, double[] vector) {}
    private record ScoredPassage(Chunk chunk, double score) {}
}
