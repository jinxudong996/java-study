package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.*;

class DataFormatsTest {
    @Test void distinguishesUtf16CodePointsAndUtf8Bytes() {
        String text = "🙂";
        assertEquals(2, text.length());
        assertEquals(1, text.codePointCount(0, text.length()));
        assertEquals(4, text.getBytes(StandardCharsets.UTF_8).length);
    }
    @Test void oneInstantCanBelongToDifferentDates() {
        Instant instant = Instant.parse("2026-11-24T16:30:00Z");
        assertEquals(LocalDate.of(2026, 11, 25), instant.atZone(ZoneId.of("Asia/Shanghai")).toLocalDate());
        assertEquals(LocalDate.of(2026, 11, 24), instant.atZone(ZoneId.of("UTC")).toLocalDate());
        assertTrue(DataFormats.display(instant, ZoneId.of("Asia/Shanghai")).endsWith("+08:00"));
    }
    @Test void validatesMiBAndOverflow() {
        assertEquals(1_048_576L, DataFormats.bytesFromMiB(1));
        assertThrows(IllegalArgumentException.class, () -> DataFormats.bytesFromMiB(-1));
        assertThrows(ArithmeticException.class, () -> DataFormats.bytesFromMiB(Long.MAX_VALUE));
    }
    @Test void financialYearBoundaryIsExplicit() {
        assertEquals("2025-Q4", DataFormats.fiscalQuarter(LocalDate.of(2026, 3, 31)));
        assertEquals("2026-Q1", DataFormats.fiscalQuarter(LocalDate.of(2026, 4, 1)));
        assertEquals("2026-Q2", DataFormats.fiscalQuarter(LocalDate.of(2026, 7, 1)));
        assertEquals("2026-Q3", DataFormats.fiscalQuarter(LocalDate.of(2026, 10, 1)));
    }
    @Test void reportBatchDateDoesNotBecomeTheServerDate() {
        Clock clock = Clock.fixed(Instant.parse("2026-04-01T00:00:00Z"), ZoneOffset.UTC);
        LocalDate reportDate = LocalDate.of(2026, 3, 31);
        assertEquals("2026-Q1", DataFormats.fiscalQuarter(LocalDate.now(clock)));
        assertEquals("2025-Q4", DataFormats.fiscalQuarter(reportDate));
    }
    @Test void displayRoundTripsTheSameInstantAcrossZones() {
        Instant instant = Instant.parse("2026-11-24T16:30:00Z");
        for (String zone : new String[] {"UTC", "Asia/Shanghai"}) {
            assertEquals(instant, Instant.parse(DataFormats.display(instant, ZoneId.of(zone))));
        }
    }
    @Test void ratioDistinguishesUnknownZeroAndRounding() {
        assertTrue(DataFormats.ratio(null, BigDecimal.TEN).isEmpty());
        assertTrue(DataFormats.ratio(BigDecimal.ONE, BigDecimal.ZERO).isEmpty());
        assertEquals(new BigDecimal("0.0000"), DataFormats.ratio(BigDecimal.ZERO, BigDecimal.TEN).orElseThrow());
        assertEquals(new BigDecimal("0.3333"), DataFormats.ratio(BigDecimal.ONE, new BigDecimal("3")).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> DataFormats.ratio(new BigDecimal("-1"), BigDecimal.TEN));
    }
    @Test void decimalEqualityAndUnboxingHaveDifferentRules() {
        assertNotEquals(new BigDecimal("1.0"), new BigDecimal("1.00"));
        assertEquals(0, new BigDecimal("1.0").compareTo(new BigDecimal("1.00")));
        Integer count = null;
        assertThrows(NullPointerException.class, () -> { int primitive = count; });
    }
}
