package com.sunnysuperman.mountain.excel.reader;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;

import com.sunnysuperman.mountain.excel.ExcelException;
import com.sunnysuperman.mountain.excel.ExcelUtils;
import com.sunnysuperman.mountain.lang.utils.IOUtil;
import com.sunnysuperman.mountain.lang.utils.Str;

public class ExcelReader {
    private File file;

    private Sheet sheet;

    private Sheet copySheet;

    private ExcelReaderOptions options;

    private int[] columnIndexes;

    private Workbook workbook;

    private Workbook copyWorkbook;

    public ExcelReader(File file, ExcelReaderOptions options) {
        super();
        this.file = file;
        this.options = options;
    }

    public ExcelReader(Sheet sheet, ExcelReaderOptions options) {
        super();
        this.sheet = sheet;
        this.options = options;
    }

    public void read() throws ExcelException, HandlerException {
        boolean ok = false;
        try {
            // 准备表格
            loadSheet();
            // 读取
            doRead();
            ok = true;
        } finally {
            if (!ok && copyWorkbook != null) {
                // 如果出错了，关闭自动生成的拷贝工作簿，否则不关闭（另有用途，如写入到文件等）
                IOUtil.close(copyWorkbook);
            }
            // 原始工作簿，需要关闭（如果是传入sheet的不关闭，交由调用方自己关闭）
            if (workbook != null && file != null) {
                IOUtil.close(workbook);
            }
        }
    }

    public ExcelReader setCopySheet(Sheet copySheet) {
        this.copySheet = copySheet;
        return this;
    }

    public File getFile() {
        return file;
    }

    public Sheet getSheet() {
        return sheet;
    }

    public Sheet getCopySheet() {
        return copySheet;
    }

    private void loadSheet() throws ExcelException {
        if (sheet != null) {
            return;
        }
        if (options.isStreaming() && options.getStreamingRowCacheSize() <= 0) {
            throw new IllegalArgumentException("streamingRowCacheSize");
        }
        workbook = ExcelUtils.loadWorkbook(file, options.isStreaming() ? options.getStreamingRowCacheSize() : 0);
        sheet = ExcelUtils.ensureSheet(workbook, 0);

        if (options.isCopy() && copySheet == null) {
            copyWorkbook = options.getCopyRowCacheSize() == 0 ? ExcelUtils.newWorkbook()
                    : ExcelUtils.newWorkbook(options.getCopyRowCacheSize());
            copySheet = ExcelUtils.ensureSheet(copyWorkbook, 0);
        }
    }

    private void doRead() throws ExcelException, HandlerException {
        boolean streaming = options.isStreaming();
        Handler handler = options.getHandler();
        int firstRow = streaming ? 0 : sheet.getFirstRowNum();
        int lastRow = streaming ? -1 : sheet.getLastRowNum();
        if (!handler.onStart(this, lastRow - firstRow)) {
            return;
        }
        if (streaming) {
            readStreamingRows();
        } else {
            readIndexedRows(firstRow, lastRow);
        }
        handler.onEnd(this);
    }

    private void readStreamingRows() throws ExcelException, HandlerException {
        for (Row row : sheet) {
            if (row == null) {
                continue;
            }
            if (columnIndexes == null) {
                columnIndexes = readHeader(row);
            } else if (!readRow(row)) {
                return;
            }
        }
    }

    private void readIndexedRows(int firstRow, int lastRow) throws ExcelException, HandlerException {
        columnIndexes = readHeader(sheet.getRow(firstRow));
        for (int index = firstRow + 1; index <= lastRow; index++) {
            Row row = sheet.getRow(index);
            if (row != null && !readRow(row)) {
                return;
            }
        }
    }

    private int[] readHeader(Row row) throws ExcelException, HandlerException {
        if (row == null) {
            throw new ExcelException(ExcelException.ERROR_COLUMN_NOT_MATCH, 0);
        }
        ExcelColumn[] columns = options.getColumns();
        int[] indexes = new int[columns.length];
        for (int index = 0; index < columns.length; index++) {
            indexes[index] = findHeaderIndex(row, columns[index], index);
        }
        if (copySheet != null) {
            copyRow(row, true);
        }
        options.getHandler().onHeaderRead(this, row);
        return indexes;
    }

    private int findHeaderIndex(Row row, ExcelColumn column, int expectedIndex) throws ExcelException {
        if (!options.isColumnsInOrder()) {
            int actualIndex = findCellIndex(row, column);
            if (actualIndex < 0) {
                throw new ExcelException(ExcelException.ERROR_COULD_NOT_FIND_COLUMN, expectedIndex);
            }
            return actualIndex;
        }
        Cell cell = row.getCell(expectedIndex);
        if (cell == null || cell.getCellType() != CellType.STRING
                || !column.getTitle().equals(cell.getStringCellValue())) {
            throw new ExcelException(ExcelException.ERROR_COLUMN_NOT_MATCH, expectedIndex);
        }
        return expectedIndex;
    }

    private boolean readRow(Row row) throws HandlerException {
        if (row == null) {
            return true;
        }
        if (copySheet != null) {
            copyRow(row, false);
        }
        Map<String, Object> data = new HashMap<>();
        List<ExcelColumn> errorColumns = readRow(data, row);
        return options.getHandler().onData(this, data,
                options.isFirstRowNumAsOne() ? row.getRowNum() + 1 : row.getRowNum(), errorColumns);
    }

    private void copyRow(Row row, boolean isHeader) throws HandlerException {
        Row copyRow = copySheet.createRow(row.getRowNum());
        ExcelUtils.copyRow(row, copyRow);
        options.getHandler().onRowCopied(this, row, copyRow, isHeader);
    }

    private List<ExcelColumn> readRow(Map<String, Object> data, Row row) {
        ExcelColumn[] columns = options.getColumns();
        List<ExcelColumn> errorColumns = null;
        for (int k = 0; k < columnIndexes.length; k++) {
            int index = columnIndexes[k];
            Cell cell = index < 0 ? null : row.getCell(index);
            if (cell == null) {
                continue;
            }
            ExcelColumn column = columns[k];
            Object value;
            try {
                value = ExcelUtils.getCellValue(cell, column.getType());
            } catch (Exception _) {
                try {
                    value = ExcelUtils.getCellValue(cell);
                } catch (Exception _) {
                    value = null;
                }
                if (errorColumns == null) {
                    errorColumns = new ArrayList<>(columns.length);
                }
                errorColumns.add(column);
            }
            data.put(column.getKey(), value);
        }
        return errorColumns;
    }

    private int findCellIndex(Row row, ExcelColumn column) throws ExcelException {
        int firstCell = row.getFirstCellNum();
        int lastCell = row.getLastCellNum();
        for (int i = firstCell; i <= lastCell; i++) {
            Cell cell = row.getCell(i);
            if (cell == null) {
                continue;
            }
            String title = Str.trimToEmpty(ExcelUtils.getStringCellValue(cell));
            switch (column.getMatchMode()) {
            case EXACTLY:
                if (column.getTitle().equals(title)) {
                    return i;
                }
                break;
            case STARTS_WITH:
                /* 匹配以 XX 开头的标题，例如 XX(*) */
                if (column.getTitle().startsWith(title)) {
                    return i;
                }
                break;
            case FUZZY:
                /* 匹配标题 XXY 中的子串 XY */
                if (column.getTitle().indexOf(title) >= 0) {
                    return i;
                }
                break;
            default:
                break;
            }
        }
        return -1;
    }
}
