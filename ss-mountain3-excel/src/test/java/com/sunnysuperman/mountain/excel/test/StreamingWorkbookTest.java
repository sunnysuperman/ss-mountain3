package com.sunnysuperman.mountain.excel.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.excel.ExcelException;
import com.sunnysuperman.mountain.excel.ExcelUtils;

class StreamingWorkbookTest {
    @Test
    void streamsBeyondTheRowCacheWithSharedStringsAndDates() throws IOException, ExcelException {
        byte[] data = workbook();
        try (Workbook workbook = ExcelUtils.loadWorkbook(new ByteArrayInputStream(data), 2)) {
            int rows = 0;
            for (Row row : workbook.getSheetAt(0)) {
                assertEquals("shared-value", row.getCell(0).getStringCellValue());
                assertEquals(rows, row.getCell(1).getNumericCellValue());
                assertEquals(LocalDateTime.of(2026, 11, 2, 12, 30), row.getCell(2).getLocalDateTimeCellValue());
                assertTrue(row.getCell(3).getBooleanCellValue());
                rows++;
            }
            assertEquals(25, rows);
        }
    }

    private static byte[] workbook() throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("data");
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
            for (int index = 0; index < 25; index++) {
                Row row = sheet.createRow(index);
                row.createCell(0).setCellValue("shared-value");
                row.createCell(1).setCellValue(index);
                Cell date = row.createCell(2);
                date.setCellValue(LocalDateTime.of(2026, 11, 2, 12, 30));
                date.setCellStyle(dateStyle);
                row.createCell(3).setCellValue(true);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }
}
