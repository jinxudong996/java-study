package dev.javalearning.notes;

public final class TitlePolicy {
    public static final int MAX_CODE_POINTS = 20;

    public String normalize(String rawTitle) {
        if (rawTitle == null) throw new IllegalArgumentException("title must not be null");
        String title = rawTitle.strip();
        if (title.isEmpty()) throw new IllegalArgumentException("title must not be blank");
        if (title.codePointCount(0, title.length()) > MAX_CODE_POINTS) {
            throw new IllegalArgumentException("title exceeds 20 code points");
        }
        return title;
    }
}
