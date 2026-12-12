package com.example.warehouse360.bulk;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

final class ImportCsv {
    static final int MAX_ROWS = 2_000;
    static final int MAX_BYTES = 1_048_576;
    private ImportCsv() {}

    record Row(int line, List<String> cells) {}

    static List<Row> parse(byte[] bytes) {
        if (bytes.length > MAX_BYTES) throw error("CSV exceeds 1 MB.");
        String input;
        try {
            input = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ex) {
            throw error("Save the file as UTF-8 CSV before uploading.");
        }
        if (input.startsWith("\uFEFF")) input = input.substring(1);
        var rows = new ArrayList<Row>();
        var cells = new ArrayList<String>();
        var cell = new StringBuilder();
        int line = 1;
        int start = 1;
        boolean quoted = false;
        boolean closed = false;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch == '\r' && i + 1 < input.length() && input.charAt(i + 1) == '\n') i++;
            boolean newline = ch == '\r' || ch == '\n';
            if (quoted) {
                if (ch != '"') {
                    cell.append(newline ? '\n' : ch);
                    if (newline) line++;
                } else if (i + 1 < input.length() && input.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = false;
                    closed = true;
                }
                continue;
            }
            if (ch == ',' || newline) {
                cells.add(cell.toString());
                cell.setLength(0);
                closed = false;
                if (newline) {
                    add(rows, start, cells);
                    cells.clear();
                    start = ++line;
                }
            } else if (ch == '"' && cell.length() == 0 && !closed) {
                quoted = true;
            } else {
                if (closed || ch == '"') throw error("Malformed quoting on CSV line " + line + ".");
                cell.append(ch);
            }
        }
        if (quoted) throw error("Unclosed quoted field starting on CSV line " + start + ".");
        if (cell.length() > 0 || closed || !cells.isEmpty()) {
            cells.add(cell.toString());
            add(rows, start, cells);
        }
        return rows;
    }

    private static void add(List<Row> rows, int line, List<String> cells) {
        if (cells.stream().allMatch(String::isBlank)) return;
        if (rows.size() > MAX_ROWS) throw error("CSV exceeds " + MAX_ROWS + " data rows.");
        rows.add(new Row(line, List.copyOf(cells)));
    }

    static String render(List<String> headers, List<? extends List<?>> rows) {
        var out = new StringBuilder("\uFEFF");
        append(out, headers);
        rows.forEach(row -> append(out, row));
        return out.toString();
    }

    private static void append(StringBuilder out, List<?> values) {
        var line = new StringJoiner(",");
        for (Object value : values) {
            String cell = value == null ? "" : value.toString();
            if (value instanceof String && (cell.matches("(?s)^[\\s\\p{Cf}]*[=+@-].*")
                    || (!cell.isEmpty() && "\t\r\n".indexOf(cell.charAt(0)) >= 0))) cell = "'" + cell;
            line.add("\"" + cell.replace("\"", "\"\"") + "\"");
        }
        out.append(line).append("\r\n");
    }

    static ResponseStatusException error(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
