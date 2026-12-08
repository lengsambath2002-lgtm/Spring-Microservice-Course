package com.lsb.portal.payroll.controller;

import com.lsb.portal.payroll.dto.OvertimePayRequest;
import com.lsb.portal.payroll.dto.OvertimePayResult;
import com.lsb.portal.payroll.service.OvertimePayService;
import com.lsb.portal.payroll.service.SalaryFiles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

// Overtime pay from the monthly salaries (bizweb /admin/salary-import). Salaries are NOT stored.
@RestController
@RequestMapping("/api/payroll/overtime-pay")
@Tag(name = "Overtime pay")
@PreAuthorize("hasRole('HR_ADMIN')")
@RequiredArgsConstructor
public class OvertimePayController {

    private final OvertimePayService service;
    private final SalaryFiles files;

    @PostMapping
    @Operation(summary = "Price the approved overtime of [from, to] from salaries sent as JSON")
    public OvertimePayResult calculate(@Valid @RequestBody OvertimePayRequest request) {
        return service.calculate(request);
    }

    @GetMapping("/template")
    @Operation(summary = "Excel template: EmployeeId, Full Name, Salary (one row per active employee)")
    public ResponseEntity<byte[]> template() {
        return excel(files.template(service.activeEmployees()), "salary_template.xlsx");
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Same, from the filled template (.xlsx, .xls or .csv)")
    public OvertimePayResult upload(@RequestPart("file") MultipartFile file,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                    @RequestParam(required = false) Integer salaryYear,
                                    @RequestParam(required = false) Integer salaryMonth) {
        return service.calculate(new OvertimePayRequest(from, to, salaryYear, salaryMonth, files.read(file)));
    }

    @PostMapping(value = "/export", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Same, answered as an Excel file (one row per overtime + a total per employee)")
    public ResponseEntity<byte[]> export(@RequestPart("file") MultipartFile file,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) Integer salaryYear,
                                         @RequestParam(required = false) Integer salaryMonth) {
        OvertimePayResult result = service.calculate(
                new OvertimePayRequest(from, to, salaryYear, salaryMonth, files.read(file)));
        return excel(files.export(result), "overtime_pay_" + from + "_" + to + ".xlsx");
    }

    private static ResponseEntity<byte[]> excel(byte[] body, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(SalaryFiles.XLSX))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")          // salaries inside: don't cache
                .body(body);
    }
}
