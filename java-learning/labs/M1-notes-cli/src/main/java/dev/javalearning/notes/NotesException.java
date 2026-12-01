package dev.javalearning.notes;

public class NotesException extends RuntimeException {
    public enum Code { NOT_FOUND, DUPLICATE_ID, STORAGE }
    private final Code code;

    public NotesException(Code code, String message) { this(code, message, null); }

    public NotesException(Code code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public Code code() { return code; }
}
