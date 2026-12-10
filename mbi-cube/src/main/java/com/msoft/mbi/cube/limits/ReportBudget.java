package com.msoft.mbi.cube.limits;

import java.util.function.LongSupplier;

/** Per-report accounting; shared by ingestion, cube allocation, calculation and rendering. */
public final class ReportBudget {
    public record Limits(long rows, long dimensions, long metricCells, long outputCells,
                         long outputCharacters, int valueCharacters, long timeoutMillis) {
        public Limits {
            if (rows < 1 || rows >= Integer.MAX_VALUE || dimensions < 1 || metricCells < 1 || outputCells < 1
                    || outputCharacters < 1 || valueCharacters < 1 || timeoutMillis < 1 || timeoutMillis > 3_600_000)
                throw new IllegalArgumentException("Report limits must be positive (timeout at most one hour)");
        }
        public static Limits defaults() { return new Limits(10_000,20_000,100_000,200_000,5_000_000,16_384,30_000); }
    }
    private final Limits limits;
    private final LongSupplier clock;
    private final long started;
    private long rows, dimensions, metricCells, outputCells, outputCharacters;

    public ReportBudget(Limits limits) { this(limits, System::nanoTime); }
    public ReportBudget(Limits limits, LongSupplier clock) {
        this.limits = limits; this.clock = clock; started = clock.getAsLong();
    }
    public Limits limits() { return limits; }
    public void check() {
        if (Thread.currentThread().isInterrupted()) throw new ReportLimitException("REPORT_CANCELLED");
        if (clock.getAsLong() - started >= limits.timeoutMillis() * 1_000_000L)
            throw new ReportLimitException("REPORT_TIMEOUT");
    }
    public long remainingNanos() {
        check();
        return Math.max(1,limits.timeoutMillis() * 1_000_000L - (clock.getAsLong() - started));
    }
    public int remainingSeconds() {
        check();
        long remaining = limits.timeoutMillis() * 1_000_000L - (clock.getAsLong() - started);
        return (int) Math.max(1, (remaining + 999_999_999L) / 1_000_000_000L);
    }
    public void row() { check(); rows = reserve(rows,1,limits.rows(),"REPORT_ROW_LIMIT"); }
    public void dimension() { check(); dimensions = reserve(dimensions,1,limits.dimensions(),"REPORT_DIMENSION_LIMIT"); }
    public void metricCells(long count) { check(); metricCells = reserve(metricCells,count,limits.metricCells(),"REPORT_CELL_LIMIT"); }
    public void outputCell(int colspan, int rowspan) {
        check();
        long area = (long) Math.max(1,colspan) * Math.max(1,rowspan);
        outputCells = reserve(outputCells,area,limits.outputCells(),"REPORT_OUTPUT_LIMIT");
    }
    public void value(String value) {
        check();
        if (value != null && value.length() > limits.valueCharacters()) throw new ReportLimitException("REPORT_VALUE_LIMIT");
    }
    public void outputText(String value) {
        value(value);
        outputCharacters = reserve(outputCharacters,value == null ? 0 : value.length(),limits.outputCharacters(),"REPORT_OUTPUT_LIMIT");
    }
    private long reserve(long used, long count, long maximum, String code) {
        if (count < 0 || count > maximum - used) throw new ReportLimitException(code);
        return used + count;
    }
}
