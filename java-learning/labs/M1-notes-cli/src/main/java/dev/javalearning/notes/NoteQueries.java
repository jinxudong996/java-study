package dev.javalearning.notes;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class NoteQueries {
    private NoteQueries() { }

    public static final Comparator<Note> RECENT_FIRST =
            Comparator.comparing(Note::updatedAt).reversed()
                    .thenComparing(note -> note.id().toString());

    private static String key(String keyword) {
        if (keyword == null) throw new IllegalArgumentException("keyword must not be null");
        return keyword.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean matches(Note note, String key) {
        return note.title().toLowerCase(Locale.ROOT).contains(key)
                || note.content().toLowerCase(Locale.ROOT).contains(key);
    }

    public static List<Note> searchLoop(List<Note> source, String keyword) {
        String key = key(keyword);
        List<Note> result = new ArrayList<>();
        for (Note note : source) {
            if (matches(note, key)) result.add(note);
        }
        result.sort(RECENT_FIRST);
        return List.copyOf(result);
    }

    public static List<Note> searchStream(List<Note> source, String keyword) {
        String key = key(keyword);
        return source.stream().filter(note -> matches(note, key))
                .sorted(RECENT_FIRST).toList();
    }

    public static Map<LocalDate, Long> countLoop(List<Note> source, ZoneId zone) {
        Map<LocalDate, Long> result = new LinkedHashMap<>();
        for (Note note : source) {
            LocalDate date = note.createdAt().atZone(zone).toLocalDate();
            result.merge(date, 1L, Long::sum);
        }
        return result;
    }

    public static Map<LocalDate, Long> countStream(List<Note> source, ZoneId zone) {
        return source.stream().collect(Collectors.groupingBy(
                note -> note.createdAt().atZone(zone).toLocalDate(),
                LinkedHashMap::new, Collectors.counting()));
    }
}
