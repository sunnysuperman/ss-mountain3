package com.sunnysuperman.mountain.excel.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sunnysuperman.mountain.excel.ExcelCellType;
import com.sunnysuperman.mountain.excel.ExcelException;
import com.sunnysuperman.mountain.excel.ExcelUtils;
import com.sunnysuperman.mountain.excel.reader.ExcelColumn;
import com.sunnysuperman.mountain.excel.reader.ExcelReader;
import com.sunnysuperman.mountain.excel.reader.ExcelReaderOptions;
import com.sunnysuperman.mountain.excel.reader.Handler;
import com.sunnysuperman.mountain.excel.reader.HandlerException;
import com.sunnysuperman.mountain.lang.utils.Dates;

class ExcelMigrationTest {
    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void readsReorderedColumnsAndHonorsEarlyTermination(boolean stop)
            throws IOException, ExcelException, HandlerException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Quantity");
            header.createCell(1).setCellValue("Name");
            for (int index : new int[] { 1, 3, 4 }) {
                Row row = sheet.createRow(index);
                row.createCell(0).setCellValue(index);
                row.createCell(1).setCellValue("row-" + index);
            }
            RecordingHandler handler = new RecordingHandler();
            handler.stop = stop;
            new ExcelReader(sheet, options(handler).setStreaming(false)).read();
            assertEquals(stop ? 1 : 3, handler.rows.size());
            assertEquals(Map.of("name", "row-1", "quantity", 1), handler.rows.get(0));
            assertTrue(handler.ended);
        }
    }

    @Test
    void validatesOrderedHeadersAndSupportsARejectedStart() throws IOException, ExcelException, HandlerException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("Name");
            header.createCell(1).setCellValue("Quantity");
            RecordingHandler handler = new RecordingHandler();
            ExcelReaderOptions options = options(handler).setColumnsInOrder(true);
            new ExcelReader(sheet, options).read();
            assertTrue(handler.ended);
            header.getCell(0).setCellValue("Wrong");
            ExcelReader invalid = new ExcelReader(sheet, options);
            assertThrows(ExcelException.class, invalid::read);
            handler.started = false;
            handler.ended = false;
            handler.acceptStart = false;
            new ExcelReader(sheet, options).read();
            assertTrue(handler.started);
            assertFalse(handler.ended);
        }
    }

    @Test
    void reportsMissingHeadersAsAnExcelError() throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet();
            ExcelReader reader = new ExcelReader(sheet, options(new RecordingHandler()).setStreaming(false));
            assertThrows(ExcelException.class, reader::read);
            sheet.createRow(0).createCell(0).setCellValue("Unrelated");
            ExcelReader missingColumn = new ExcelReader(sheet, options(new RecordingHandler()).setStreaming(false));
            assertThrows(ExcelException.class, missingColumn::read);
        }
    }

    @Test
    void roundTripsTemporalAndScalarCellValues() throws IOException, ExcelException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Row row = workbook.createSheet().createRow(0);
            Instant instant = Instant.parse("2024-02-29T12:00:00Z");
            var dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss"));
            Cell date = row.createCell(0);
            date.setCellStyle(dateStyle);
            ExcelUtils.setCellValue(date, instant);
            assertEquals(instant, ExcelUtils.getDateCellValue(date));
            assertEquals(Dates.formatISO8601Date(instant), ExcelUtils.getStringCellValue(date));
            ExcelUtils.setCellValue(date, LocalDateTime.of(2024, 2, 29, 12, 0));
            assertEquals(LocalDateTime.of(2024, 2, 29, 12, 0), date.getLocalDateTimeCellValue());
            ExcelUtils.setCellValue(date, LocalDate.of(2024, 2, 29));
            assertEquals(LocalDate.of(2024, 2, 29).atStartOfDay(), date.getLocalDateTimeCellValue());
            Cell value = row.createCell(1);
            ExcelUtils.setCellValue(value, "text");
            assertEquals("text", value.getStringCellValue());
            ExcelUtils.setCellValue(value, 12);
            assertEquals(12.0, value.getNumericCellValue());
            ExcelUtils.setCellValue(value, true);
            assertTrue(value.getBooleanCellValue());
            ExcelUtils.setCellValue(value, new StringBuilder("other"));
            assertEquals("other", value.getStringCellValue());
            ExcelUtils.setCellValue(value, null);
            assertEquals("other", value.getStringCellValue());
        }
    }

    @Test
    void parsesDateTextAndRejectsMalformedOrWronglyTypedCells() throws IOException, ExcelException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Cell cell = workbook.createSheet().createRow(0).createCell(0);
            Instant instant = Instant.parse("2024-02-29T12:00:00Z");
            cell.setCellValue(instant.toString());
            assertEquals(instant, ExcelUtils.getDateCellValue(cell));
            cell.setCellValue(Long.toString(instant.toEpochMilli()));
            assertEquals(instant, ExcelUtils.getDateCellValue(cell));
            cell.setCellValue(" ");
            assertNull(ExcelUtils.getDateCellValue(cell));
            cell.setCellValue("not-a-date");
            assertThrows(ExcelException.class, () -> ExcelUtils.getDateCellValue(cell));
            cell.setCellValue(true);
            assertThrows(ExcelException.class, () -> ExcelUtils.getDateCellValue(cell));
            assertNull(ExcelUtils.getDateCellValue(null));
        }
    }

    private static ExcelReaderOptions options(Handler handler) {
        return new ExcelReaderOptions()
                .setColumns(new ExcelColumn[] { new ExcelColumn("name", "Name", ExcelCellType.STRING),
                        new ExcelColumn("quantity", "Quantity", ExcelCellType.INT) })
                .setHandler(handler);
    }

    private static final class RecordingHandler implements Handler {
        private final List<Map<String, Object>> rows = new ArrayList<>();
        private boolean stop;
        private boolean acceptStart = true;
        private boolean started;
        private boolean ended;

        @Override
        public boolean onStart(ExcelReader reader, int count) {
            started = true;
            return acceptStart;
        }

        @Override
        public boolean onData(ExcelReader reader, Map<String, Object> data, int index, List<ExcelColumn> errors) {
            rows.add(data);
            return !stop;
        }

        @Override
        public void onEnd(ExcelReader reader) {
            ended = true;
        }
    }
}
