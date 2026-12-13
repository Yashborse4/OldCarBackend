package com.carselling.oldcar.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class DateUtilsTest {

    @Test
    void formatAndDayBoundaries_workCorrectly() {
        LocalDateTime dt = LocalDateTime.of(2026, 5, 10, 14, 30, 45);
        assertEquals("2026-05-10 14:30:45", DateUtils.format(dt));
        assertEquals(LocalDateTime.of(2026, 5, 10, 0, 0, 0), DateUtils.getStartOfDay(dt));
        assertEquals(23, DateUtils.getEndOfDay(dt).getHour());
        assertEquals(59, DateUtils.getEndOfDay(dt).getMinute());
    }

    @Test
    void withinLastPeriods_evaluatesRelativeToNow() {
        assertTrue(DateUtils.isWithinLastDays(LocalDateTime.now().minusDays(1), 3));
        assertFalse(DateUtils.isWithinLastDays(LocalDateTime.now().minusDays(5), 3));
        assertTrue(DateUtils.isWithinLastHours(LocalDateTime.now().minusHours(1), 2));
        assertFalse(DateUtils.isWithinLastHours(LocalDateTime.now().minusHours(5), 2));
    }
}
