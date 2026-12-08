package com.lsb.portal.payroll.service;

import com.lsb.portal.payroll.dto.OvertimeDto;
import com.lsb.portal.payroll.dto.OvertimePayResult.Line;
import com.lsb.portal.payroll.entity.PayrollPolicy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

// The bizweb numbers: $880 / 22 days / 8 h = $5.00 an hour; weekday x1.5 (paid at most 2 h, 3 h if justified),
// weekend / holiday x2; meal $2 (weekday from 1 h, weekend from 5 h), $5 on Khmer New Year & co.
class OvertimePayCalculatorTest {

    final PayrollPolicy policy = new PayrollPolicy();
    final BigDecimal rate = OvertimePayCalculator.hourlyRate(new BigDecimal("880"), 22, policy);

    static OvertimeDto ot(String dayType, int fromH, int fromM, int toH, int toM, String justification) {
        LocalTime start = LocalTime.of(fromH, fromM);
        LocalTime end = LocalTime.of(toH, toM);
        int minutes = (toH * 60 + toM) - (fromH * 60 + fromM);
        return new OvertimeDto(1L, 3L, "Alice", LocalDate.of(2027, 4, 14), start, end, minutes, dayType, "SW",
                "release", justification, "APPROVED");
    }

    @Test
    void hourlyRate() {
        assertThat(rate).isEqualByComparingTo("5.0000");
    }

    @Test
    void weekday_paysAtMost2Hours_at150Percent_plusMeal() {
        Line l = OvertimePayCalculator.price(ot("WEEKDAY", 17, 30, 20, 0, null), null, rate, policy);
        assertThat(l.totalHours()).isEqualByComparingTo("2.50");
        assertThat(l.paidHours()).isEqualByComparingTo("2.00");
        assertThat(l.overtimeFee()).isEqualByComparingTo("15.00");
        assertThat(l.mealFee()).isEqualByComparingTo("2.00");
        assertThat(l.totalFee()).isEqualByComparingTo("17.00");
    }

    @Test
    void weekday_withAJustification_paysUpTo3Hours() {
        Line l = OvertimePayCalculator.price(ot("WEEKDAY", 17, 30, 21, 0, "release night"), null, rate, policy);
        assertThat(l.paidHours()).isEqualByComparingTo("3.00");
        assertThat(l.overtimeFee()).isEqualByComparingTo("22.50");
    }

    @Test
    void shortWeekday_noMeal_andHalfUpRounding() {
        Line l = OvertimePayCalculator.price(ot("WEEKDAY", 17, 30, 18, 15, null), null, rate, policy);
        assertThat(l.overtimeFee()).isEqualByComparingTo("5.63");          // 5 x 0.75 x 1.5 = 5.625
        assertThat(l.mealFee()).isEqualByComparingTo("0.00");
    }

    @Test
    void weekend_allHours_at200Percent_mealFrom5Hours() {
        Line six = OvertimePayCalculator.price(ot("WEEKEND", 9, 0, 15, 0, null), null, rate, policy);
        assertThat(six.paidHours()).isEqualByComparingTo("6.00");
        assertThat(six.overtimeFee()).isEqualByComparingTo("60.00");
        assertThat(six.mealFee()).isEqualByComparingTo("2.00");

        Line four = OvertimePayCalculator.price(ot("WEEKEND", 9, 0, 13, 0, null), null, rate, policy);
        assertThat(four.mealFee()).isEqualByComparingTo("0.00");
    }

    @Test
    void specialHoliday_meal5() {
        Line l = OvertimePayCalculator.price(ot("HOLIDAY", 8, 0, 13, 0, null), "Khmer New Year Day 2", rate, policy);
        assertThat(l.overtimeFee()).isEqualByComparingTo("50.00");
        assertThat(l.mealFee()).isEqualByComparingTo("5.00");
        assertThat(l.holiday()).isEqualTo("Khmer New Year Day 2");

        Line other = OvertimePayCalculator.price(ot("HOLIDAY", 8, 0, 13, 0, null), "Victory Day", rate, policy);
        assertThat(other.mealFee()).isEqualByComparingTo("2.00");
    }

    @Test
    void everyNumberComesFromThePolicy() {
        policy.setWeekdayMultiplier(new BigDecimal("2"));
        policy.setWeekdayPaidHoursCap(new BigDecimal("1"));
        policy.setWeekdayMealFee(new BigDecimal("3.50"));
        policy.getSpecialHolidayKeywords().add("victory");
        Line l = OvertimePayCalculator.price(ot("WEEKDAY", 17, 30, 20, 0, null), null, rate, policy);
        assertThat(l.overtimeFee()).isEqualByComparingTo("10.00");
        assertThat(l.mealFee()).isEqualByComparingTo("3.50");
        assertThat(OvertimePayCalculator.isSpecial("Victory Day", policy)).isTrue();
    }

    @Test
    void salaryText() {
        assertThat(OvertimePayCalculator.parseSalary("$1,200.50")).isEqualByComparingTo("1200.50");
        assertThat(OvertimePayCalculator.parseSalary(" 880 ")).isEqualByComparingTo("880");
        assertThat(OvertimePayCalculator.parseSalary("abc")).isNull();
        assertThat(OvertimePayCalculator.parseSalary("-5")).isNull();
        assertThat(OvertimePayCalculator.parseSalary("")).isNull();
    }
}
