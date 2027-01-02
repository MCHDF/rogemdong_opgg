package moe.mchdf.web;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.time.DayOfWeek;

/** Formatting helpers for the templates. Everything is shown in KST, like the server. */
public final class Fmt {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("M월 d일 HH:mm");
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm");

    public static String dateTime(long millis) {
        return DATE_TIME.format(Instant.ofEpochMilli(millis).atZone(KST));
    }

    public static String fullDateTime(long millis) {
        return FULL.format(Instant.ofEpochMilli(millis).atZone(KST));
    }

    /** "3분 전", "2시간 전", "어제", or the date. */
    public static String ago(long millis) {
        long seconds = (System.currentTimeMillis() - millis) / 1000;
        if (seconds < 60) return "방금";
        if (seconds < 3600) return (seconds / 60) + "분 전";
        if (seconds < 86400) return (seconds / 3600) + "시간 전";
        long days = seconds / 86400;
        if (days < 7) return days == 1 ? "어제" : days + "일 전";
        return dateTime(millis);
    }

    /** "1시간 4분", "12분 30초", "48초". */
    public static String duration(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s >= 3600) return (s / 3600) + "시간 " + (s % 3600 / 60) + "분";
        if (s >= 60) return (s / 60) + "분 " + (s % 60) + "초";
        return s + "초";
    }

    /** "14분째", "1시간 4분째": how long something still going on has lasted. */
    public static String soFar(long ms) {
        if (ms < 60_000) return "방금 시작";
        return (ms >= 3_600_000 ? duration(ms) : ms / 60_000 + "분") + "째";
    }

    /** "2:05.3", for boss fight times where tenths matter. */
    public static String clock(long ms) {
        long tenths = ms / 100;
        return (tenths / 600) + ":" + String.format("%02d", tenths / 10 % 60) + "." + (tenths % 10);
    }

    /** "45%"; a share above zero that would round to 0% reads "<1%". */
    public static String percent(double fraction) {
        if (fraction > 0 && fraction < 0.005) return "<1%";
        return Math.round(fraction * 100) + "%";
    }

    public static String number(long value) {
        return String.format("%,d", value);
    }

    /** Start of this ISO week (Monday 00:00 KST), the same week the shop limits use. */
    public static long weekStart() {
        return ZonedDateTime.now(KST).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .truncatedTo(ChronoUnit.DAYS).toInstant().toEpochMilli();
    }

    private Fmt() {
    }
}
