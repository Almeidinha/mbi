package com.msoft.mbi.cube.limits;

import com.msoft.mbi.cube.multi.generation.JsonPrinter;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

class ReportBudgetTest {
    ReportBudget.Limits limits() { return new ReportBudget.Limits(2,2,3,2,10,8,100); }
    @Test void acceptsExactBoundaryThenRejectsTheOverflowRow() {
        ReportBudget budget = new ReportBudget(limits()); budget.row(); budget.row();
        assertEquals("REPORT_ROW_LIMIT",assertThrows(ReportLimitException.class,budget::row).getCode());
    }
    @Test void dimensionsAndMetricAllocationsAreBounded() {
        ReportBudget budget = new ReportBudget(limits()); budget.dimension(); budget.dimension();
        assertThrows(ReportLimitException.class,budget::dimension);
        budget.metricCells(3); assertThrows(ReportLimitException.class,() -> budget.metricCells(1));
    }
    @Test void deadlineUsesMonotonicClockAndIsCheckedWithoutWaiting() {
        AtomicLong time = new AtomicLong(); ReportBudget budget = new ReportBudget(limits(),time::get);
        time.set(99_000_000); assertDoesNotThrow(budget::check);
        time.set(100_000_000); assertEquals("REPORT_TIMEOUT",assertThrows(ReportLimitException.class,budget::check).getCode());
    }
    @Test void outputStopsBeforeAllocatingTooManyCells() {
        var json = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode();
        JsonPrinter printer = new JsonPrinter(json,new ReportBudget(limits())); printer.openLine();
        printer.printColumn("style","one"); printer.printColumn("style","two");
        assertThrows(ReportLimitException.class,() -> printer.printColumn("style","three"));
    }
    @Test void boundsIndividualValuesAggregateTextAndCellSpans() {
        ReportBudget budget = new ReportBudget(limits());
        assertThrows(ReportLimitException.class,() -> budget.value("123456789"));
        budget.outputText("12345678"); assertThrows(ReportLimitException.class,() -> budget.outputText("123"));
        assertThrows(ReportLimitException.class,() -> budget.outputCell(Integer.MAX_VALUE,Integer.MAX_VALUE));
    }
    @Test void interruptionCancelsRatherThanReturningPartialTotals() {
        Thread.currentThread().interrupt();
        try { assertEquals("REPORT_CANCELLED",assertThrows(ReportLimitException.class,() -> new ReportBudget(limits()).check()).getCode()); }
        finally { Thread.interrupted(); }
    }
    @Test void invalidLimitsFailClosed() {
        assertThrows(IllegalArgumentException.class,() -> new ReportBudget.Limits(0,2,3,2,10,8,100));
    }
}
