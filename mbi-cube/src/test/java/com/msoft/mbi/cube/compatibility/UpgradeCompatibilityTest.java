package com.msoft.mbi.cube.compatibility;

import com.msoft.mbi.cube.multi.calculation.Calculation;
import com.msoft.mbi.cube.multi.generation.PrinterExcel;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UpgradeCompatibilityTest {
    @TempDir Path directory;

    @Test void bundledMathParserEvaluatesVariablesOnTheCurrentJdk() throws Exception {
        var calculation = new Calculation("[Revenue] / [Units]");
        calculation.setVariableValue("revenue", 125.0);
        calculation.setVariableValue("units", 5.0);
        assertEquals(25.0, calculation.calculateValue());
    }

    @Test void excelPrinterProducesAReadableWorkbookWithTitleAndData() throws Exception {
        com.msoft.mbi.cube.multi.generation.ColorUtil.getCoresExcelHTML();
        Path file = directory.resolve("report.xls");
        try (var output = new FileOutputStream(file.toFile())) {
            var printer = new PrinterExcel(output, true, "Sales report");
            printer.startPrinting();
            printer.printColumn("data", "Revenue");
            printer.closeLine();
            printer.endPrinting();
        }
        try (var input = Files.newInputStream(file); var workbook = new HSSFWorkbook(input)) {
            var sheet = workbook.getSheet("Cube");
            assertEquals("Sales report", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("Revenue", sheet.getRow(2).getCell(0).getStringCellValue());
        }
    }
}
