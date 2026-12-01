package dev.javalearning.notes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public final class DataFormats {
    private DataFormats() { }

    public static String display(Instant instant, ZoneId zone) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(instant.atZone(zone));
    }

    public static long bytesFromMiB(long mib) {
        if (mib < 0) throw new IllegalArgumentException("negative capacity");
        return Math.multiplyExact(mib, 1024L * 1024L);
    }

    // 本练习约定：4 月起算，按起始年份命名；不推定所有企业都使用此规则。
    public static String fiscalQuarter(LocalDate date) {
        int month = date.getMonthValue();
        int year = month >= 4 ? date.getYear() : date.getYear() - 1;
        int quarter = ((month + 8) % 12) / 3 + 1;
        return year + "-Q" + quarter;
    }

    public static Optional<BigDecimal> ratio(BigDecimal part, BigDecimal total) {
        if (part == null || total == null) return Optional.empty();
        if (part.signum() < 0 || total.signum() < 0) {
            throw new IllegalArgumentException("negative count");
        }
        if (total.signum() == 0) return Optional.empty();
        return Optional.of(part.divide(total, 4, RoundingMode.HALF_UP));
    }
}
