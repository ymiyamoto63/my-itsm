package com.example.backend.shared.domain;

import java.util.List;
import java.util.stream.Collectors;

public record CsvTable(List<String> header, List<List<String>> rows) {

    public static final String BYTE_ORDER_MARK = String.valueOf((char) 0xFEFF);
    private static final String LINE_END = "\r\n";

    public CsvTable {
        header = List.copyOf(header);
        rows = rows.stream().map(List::copyOf).toList();
        for (List<String> row : rows) {
            if (row.size() != header.size()) {
                throw new IllegalArgumentException("every row has " + header.size() + " cells");
            }
        }
    }

    public String render() {
        StringBuilder csv = new StringBuilder(BYTE_ORDER_MARK).append(line(header));
        rows.forEach(row -> csv.append(line(row)));
        return csv.toString();
    }

    private static String line(List<String> cells) {
        return cells.stream().map(CsvTable::cell).collect(Collectors.joining(",")) + LINE_END;
    }

    private static String cell(String value) {
        String safe = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
