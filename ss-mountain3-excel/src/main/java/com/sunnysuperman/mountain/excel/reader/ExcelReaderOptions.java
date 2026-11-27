package com.sunnysuperman.mountain.excel.reader;

public class ExcelReaderOptions {
    private boolean streaming = true;

    private int streamingRowCacheSize = 100;

    private Handler handler;

    private ExcelColumn[] columns;

    private boolean columnsInOrder;

    private boolean firstRowNumAsOne;

    private boolean copy;

    private boolean copyRowCache = true;

    private int copyRowCacheSize = 0;

    public ExcelReaderOptions setStreaming(boolean streaming) {
        this.streaming = streaming;
        return this;
    }

    public ExcelReaderOptions setStreamingRowCacheSize(int streamingRowCacheSize) {
        this.streamingRowCacheSize = streamingRowCacheSize;
        return this;
    }

    public ExcelReaderOptions setHandler(Handler handler) {
        this.handler = handler;
        if (handler instanceof BatchHandler && copy && copyRowCache && copyRowCacheSize <= 0) {
            this.copyRowCacheSize = Math.round(((BatchHandler<?>) handler).getBatchNum() * 1.2f);
        }
        return this;
    }

    public ExcelReaderOptions setColumns(ExcelColumn[] columns) {
        this.columns = columns;
        return this;
    }

    public ExcelReaderOptions setColumnsInOrder(boolean columnsInOrder) {
        this.columnsInOrder = columnsInOrder;
        return this;
    }

    public ExcelReaderOptions setFirstRowNumAsOne(boolean firstRowNumAsOne) {
        this.firstRowNumAsOne = firstRowNumAsOne;
        return this;
    }

    public ExcelReaderOptions setCopy(boolean copy) {
        this.copy = copy;
        return this;
    }

    public ExcelReaderOptions setCopyRowCache(boolean copyRowCache) {
        this.copyRowCache = copyRowCache;
        return this;
    }

    public ExcelReaderOptions setCopyRowCacheSize(int copyRowCacheSize) {
        this.copyRowCacheSize = copyRowCacheSize;
        this.copy = true;
        return this;
    }

    public boolean isStreaming() {
        return streaming;
    }

    public int getStreamingRowCacheSize() {
        return streamingRowCacheSize;
    }

    public Handler getHandler() {
        return handler;
    }

    public ExcelColumn[] getColumns() {
        return columns;
    }

    public boolean isColumnsInOrder() {
        return columnsInOrder;
    }

    public boolean isFirstRowNumAsOne() {
        return firstRowNumAsOne;
    }

    public boolean isCopy() {
        return copy;
    }

    public boolean isCopyRowCache() {
        return copyRowCache;
    }

    public int getCopyRowCacheSize() {
        return copyRowCacheSize;
    }
}
