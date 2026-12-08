package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.EmployeeDto;
import com.lsb.portal.payroll.dto.OvertimePayResult;
import com.lsb.portal.payroll.dto.OvertimePayResult.EmployeePay;
import com.lsb.portal.payroll.dto.OvertimePayResult.Line;
import com.lsb.portal.payroll.dto.SalaryLine;
import com.lsb.portal.payroll.exception.BadRequestException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// The salary file (bizweb salary import): columns EmployeeId (or e-mail), Full Name, Salary; first row = header.
// .xlsx / .xls / .csv in, .xlsx out. Never written to disk.
@Component
public class SalaryFiles {

    public static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final int MAX_ROWS = 5000;

    public List<SalaryLine> read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("The salary file is required");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        try (InputStream in = file.getInputStream()) {
            if (name.endsWith(".csv")) {
                return readCsv(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
            if (name.endsWith(".xlsx") || name.endsWith(".xls")) {
                return readExcel(in);
            }
        } catch (IOException e) {
            throw new BadRequestException("Could not read the file: " + e.getMessage());
        }
        throw new BadRequestException("Only .xlsx, .xls and .csv files are supported");
    }

    static List<SalaryLine> readCsv(String content) {
        String[] rows = content.replace("\r", "").split("\n");
        List<SalaryLine> result = new ArrayList<>();
        for (int i = 1; i < rows.length; i++) {                     // row 0 = header
            if (rows[i].isBlank()) {
                continue;
            }
            List<String> cells = csvCells(rows[i]);
            result.add(new SalaryLine(cells.isEmpty() ? "" : cells.get(0), cells.size() > 2 ? cells.get(2) : ""));
            checkSize(result);
        }
        if (result.isEmpty()) {
            throw new BadRequestException("The file has no salary rows (row 1 is the header)");
        }
        return result;
    }

    // Quotes allow commas inside a cell: "$1,200"
    static List<String> csvCells(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (char c : line.toCharArray()) {
            if (c == '"') {
                quoted = !quoted;
            } else if (c == ',' && !quoted) {
                cells.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        cells.add(current.toString().trim());
        return cells;
    }

    private static List<SalaryLine> readExcel(InputStream in) throws IOException {
        DataFormatter format = new DataFormatter();
        List<SalaryLine> result = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                if (row.getRowNum() == 0 || isEmpty(row, format)) {
                    continue;
                }
                result.add(new SalaryLine(text(row.getCell(0), format), text(row.getCell(2), format)));
                checkSize(result);
            }
        }
        if (result.isEmpty()) {
            throw new BadRequestException("The file has no salary rows (row 1 is the header)");
        }
        return result;
    }

    private static String text(Cell cell, DataFormatter format) {
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.NUMERIC) {               // 1200 or 3, not "1200.0" / "3.0"
            return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
        }
        return format.formatCellValue(cell).trim();
    }

    private static boolean isEmpty(Row row, DataFormatter format) {
        for (Cell cell : row) {
            if (!format.formatCellValue(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static void checkSize(List<SalaryLine> rows) {
        if (rows.size() > MAX_ROWS) {
            throw new BadRequestException("At most " + MAX_ROWS + " salary rows per file");
        }
    }

    // Template: one row per active employee, salary left empty for HR
    public byte[] template(List<EmployeeDto> employees) {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Salaries");
            header(sheet, "EmployeeId", "Full Name", "Salary");
            int r = 1;
            for (EmployeeDto e : employees) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(e.id());
                row.createCell(1).setCellValue(e.fullName() == null ? "" : e.fullName());
                row.createCell(2).setCellValue("");
            }
            return bytes(wb);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Export: one row per overtime, then a total row per employee (bizweb generateOvertimeExportExcel)
    public byte[] export(OvertimePayResult result) {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("Overtime pay");
            header(sheet, "Row", "EmployeeId", "Employee", "Date", "Start", "End", "Day type", "Holiday", "Total hours",
                    "Paid hours", "Multiplier", "Basic salary", "Overtime fee", "Meal fee", "Total fee", "Reason");
            int r = 1;
            for (EmployeePay e : result.employees()) {
                for (Line l : e.lines()) {
                    Row row = sheet.createRow(r++);
                    cells(row, e.row(), e.employeeId(), e.employeeName(), l.date(), l.startTime(), l.endTime(),
                            l.dayType(), l.holiday(), l.totalHours(), l.paidHours(), l.multiplier(), e.basicSalary(),
                            l.overtimeFee(), l.mealFee(), l.totalFee(), l.reason());
                }
                Row total = sheet.createRow(r++);
                cells(total, e.row(), e.employeeId(), e.employeeName() + " (total)", null, null, null, null, null,
                        e.totalHours(), e.paidHours(), null, e.basicSalary(), e.overtimeFee(), e.mealFee(), e.totalFee(), null);
            }
            Row grand = sheet.createRow(r);
            cells(grand, null, null, "TOTAL " + result.currency(), null, null, null, null, null, null, null, null, null,
                    result.totalOvertimeFee(), result.totalMealFee(), result.totalFee(), null);
            return bytes(wb);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void header(Sheet sheet, String... names) {
        Row row = sheet.createRow(0);
        for (int i = 0; i < names.length; i++) {
            row.createCell(i).setCellValue(names[i]);
        }
    }

    private static void cells(Row row, Object... values) {
        for (int i = 0; i < values.length; i++) {
            Object v = values[i];
            Cell cell = row.createCell(i);
            if (v instanceof Number n) {
                cell.setCellValue(n.doubleValue());
            } else if (v != null) {
                cell.setCellValue(v.toString());
            }
        }
    }

    private static byte[] bytes(Workbook wb) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        }
    }
}
