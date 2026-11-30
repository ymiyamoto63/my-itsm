package com.example.backend.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvTableTest {

    @Test
    void quotesEveryCellAndStartsWithAByteOrderMarkForSpreadsheets() {
        CsvTable table =
                new CsvTable(List.of("キー", "要約"), List.of(List.of("IT-1", "「A, B」と \"引用\"\n二行目"), List.of("IT-2", "")));

        assertThat(table.render())
                .isEqualTo(CsvTable.BYTE_ORDER_MARK
                        + "\"キー\",\"要約\"\r\n\"IT-1\",\"「A, B」と \"\"引用\"\"\n二行目\"\r\n\"IT-2\",\"\"\r\n");
    }

    @Test
    void startsWithTheUtf8ByteOrderMark() {
        byte[] csv = new CsvTable(List.of("a"), List.of()).render().getBytes(StandardCharsets.UTF_8);

        assertThat(csv).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
    }

    @Test
    void keepsSpreadsheetsFromRunningCellsAsFormulas() {
        CsvTable table = new CsvTable(
                List.of("a", "b", "c", "d", "e", "f", "g"),
                List.of(List.of("=1+1", "+1", "-1", "@SUM(A1)", "\tx", "\rx", "1-1")));

        assertThat(table.render()).endsWith("\"'=1+1\",\"'+1\",\"'-1\",\"'@SUM(A1)\",\"'\tx\",\"'\rx\",\"1-1\"\r\n");
    }

    @Test
    void everyRowHasACellForEachColumn() {
        assertThatThrownBy(() -> new CsvTable(List.of("a", "b"), List.of(List.of("1"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(new CsvTable(List.of("a"), List.of()).render()).isEqualTo(CsvTable.BYTE_ORDER_MARK + "\"a\"\r\n");
    }
}
