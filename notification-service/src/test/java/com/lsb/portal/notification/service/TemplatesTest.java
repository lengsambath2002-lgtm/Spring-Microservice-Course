package com.lsb.portal.notification.service;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TemplatesTest {

    @Test
    void fillsPlaceholders() {
        assertThat(Templates.render("{employee}: {type} request", Map.of("employee", "Alice Smith", "type", "leave")))
                .isEqualTo("Alice Smith: leave request");
    }

    @Test
    void missingValuesLeaveNoStrayPunctuation() {
        Map<String, String> v = new HashMap<>();
        v.put("summary", "Annual leave 2027-09-01");
        v.put("note", null);
        assertThat(Templates.render("{summary}. {note}", v)).isEqualTo("Annual leave 2027-09-01.");
        assertThat(Templates.render("{summary} — waiting ({level})", Map.of("summary", "x"))).isEqualTo("x — waiting ()");
        assertThat(Templates.render("{unknown} Hello", Map.of())).isEqualTo("Hello");
    }

    @Test
    void valuesAreNotTemplates() {
        assertThat(Templates.render("{title}", Map.of("title", "Cost: $5 {employee}"))).isEqualTo("Cost: $5 {employee}");
    }

    @Test
    void truncates() {
        assertThat(Templates.truncate("abcdef", 4)).isEqualTo("abc…");
        assertThat(Templates.truncate("abc", 4)).isEqualTo("abc");
    }
}
