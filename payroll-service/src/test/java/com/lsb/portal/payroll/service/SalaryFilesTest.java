package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.EmployeeDto;
import com.lsb.portal.payroll.dto.SalaryLine;
import com.lsb.portal.payroll.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SalaryFilesTest {

    final SalaryFiles files = new SalaryFiles();

    @Test
    void csv_withQuotedAmounts() {
        String csv = "EmployeeId,Full Name,Salary\r\n3,Alice,\"$1,200\"\r\n\r\nbob@lsb.com,Bob,900\r\n";
        List<SalaryLine> rows = files.read(new MockMultipartFile("file", "s.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)));
        assertThat(rows).containsExactly(new SalaryLine("3", "$1,200"), new SalaryLine("bob@lsb.com", "900"));
    }

    @Test
    void theTemplate_readsBack() {
        byte[] template = files.template(List.of(new EmployeeDto(3L, "Alice", "a@lsb.com", null, null, true)));
        List<SalaryLine> rows = files.read(new MockMultipartFile("file", "t.xlsx", SalaryFiles.XLSX, template));
        assertThat(rows).containsExactly(new SalaryLine("3", ""));       // salary left for HR
    }

    @Test
    void otherFormats_andEmptyFiles_are400() {
        assertThatThrownBy(() -> files.read(new MockMultipartFile("file", "s.pdf", "application/pdf", new byte[]{1})))
                .isInstanceOf(BadRequestException.class).hasMessageContaining(".xlsx");
        assertThatThrownBy(() -> files.read(new MockMultipartFile("file", "s.csv", "text/csv", "EmployeeId,Name,Salary\n".getBytes())))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("no salary rows");
        assertThatThrownBy(() -> files.read(new MockMultipartFile("file", "s.csv", "text/csv", new byte[0])))
                .isInstanceOf(BadRequestException.class);
    }
}
