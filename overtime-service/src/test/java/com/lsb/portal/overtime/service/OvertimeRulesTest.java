package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.entity.DayType;
import com.lsb.portal.overtime.entity.OvertimeCategory;
import com.lsb.portal.overtime.entity.OvertimePolicy;
import com.lsb.portal.overtime.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// bizweb's numbers (now the seeded SW / NON_SW categories) and what happens when HR changes them
class OvertimeRulesTest {

    final OvertimePolicy policy = new OvertimePolicy();
    final OvertimeCategory sw = new OvertimeCategory("SW", "Software", 40, 3, 2.0, 6, 6);
    final OvertimeCategory nonSw = new OvertimeCategory("NON_SW", "Other", 12, 3, 2.0, 5, 5);

    static final WorkCalendar CAL = new WorkCalendar(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Map.of(LocalDate.of(2027, 4, 14), "Khmer New Year"));

    @Test
    void dayType_comesFromTheCalendar() {
        assertThat(OvertimeRules.dayType(LocalDate.of(2027, 4, 13), CAL)).isEqualTo(DayType.WEEKDAY);
        assertThat(OvertimeRules.dayType(LocalDate.of(2027, 4, 14), CAL)).isEqualTo(DayType.HOLIDAY);
        assertThat(OvertimeRules.dayType(LocalDate.of(2027, 4, 17), CAL)).isEqualTo(DayType.WEEKEND);
    }

    @Test
    void underOneHour_isRefused_andTheMinimumIsPolicy() {
        assertThatThrownBy(() -> OvertimeRules.checkLength(59, DayType.WEEKDAY, sw, policy, null, true))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("at least 60 minutes");
        policy.setMinMinutes(30);
        assertThatCode(() -> OvertimeRules.checkLength(45, DayType.WEEKDAY, sw, policy, null, true)).doesNotThrowAnyException();
    }

    @Test
    void weekday_maxThreeHours_andJustificationAfterTwo() {
        assertThatCode(() -> OvertimeRules.checkLength(120, DayType.WEEKDAY, sw, policy, null, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> OvertimeRules.checkLength(150, DayType.WEEKDAY, sw, policy, " ", true))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("justification");
        assertThatCode(() -> OvertimeRules.checkLength(150, DayType.WEEKDAY, sw, policy, "release night", true))
                .doesNotThrowAnyException();
        assertThatCode(() -> OvertimeRules.checkLength(150, DayType.WEEKDAY, sw, policy, null, false))
                .doesNotThrowAnyException();                                     // HR changing hours
        assertThatThrownBy(() -> OvertimeRules.checkLength(181, DayType.WEEKDAY, sw, policy, "x", true))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("at most 3 hours");
    }

    @Test
    void weekendAndHoliday_limitsDependOnTheCategory() {
        assertThatCode(() -> OvertimeRules.checkLength(360, DayType.WEEKEND, sw, policy, null, true)).doesNotThrowAnyException();
        assertThatThrownBy(() -> OvertimeRules.checkLength(360, DayType.HOLIDAY, nonSw, policy, null, true))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("at most 5 hours for category NON_SW");
        nonSw.setMaxHolidayHours(8);
        assertThatCode(() -> OvertimeRules.checkLength(360, DayType.HOLIDAY, nonSw, policy, null, true)).doesNotThrowAnyException();
    }
}
