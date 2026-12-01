package dev.javalearning.notes;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;

public final class App {
    private static final String USAGE = "usage: <file> add <title> <content> | <file> get <id> | "
            + "<file> update <id> <title> <content> | <file> delete <id> | "
            + "<file> list | <file> search <keyword>";

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            if (args.length < 2) throw new IllegalArgumentException(USAGE);
            NoteService service = new NoteService(
                    new FileNoteRepository(new JsonSnapshotStore(Path.of(args[0]))),
                    Clock.systemUTC(), UUID::randomUUID);
            switch (args[1]) {
                case "add" -> {
                    requireCount(args, 4);
                    print(service.create(new NoteInput(args[2], args[3])), out);
                }
                case "get" -> {
                    requireCount(args, 3);
                    print(service.get(UUID.fromString(args[2])), out);
                }
                case "update" -> {
                    requireCount(args, 5);
                    print(service.update(UUID.fromString(args[2]), new NoteInput(args[3], args[4])), out);
                }
                case "delete" -> {
                    requireCount(args, 3);
                    service.delete(UUID.fromString(args[2]));
                    out.println("deleted=" + args[2]);
                }
                case "list" -> {
                    requireCount(args, 2);
                    service.search("").forEach(note -> print(note, out));
                }
                case "search" -> {
                    requireCount(args, 3);
                    service.search(args[2]).forEach(note -> print(note, out));
                }
                default -> throw new IllegalArgumentException(USAGE);
            }
            return 0;
        } catch (IllegalArgumentException failure) {
            err.println("INVALID_INPUT: " + failure.getMessage());
            return 2;
        } catch (NotesException failure) {
            err.println(failure.code() + ": " + failure.getMessage());
            if (failure.code() == NotesException.Code.STORAGE) failure.printStackTrace(err);
            return failure.code() == NotesException.Code.STORAGE ? 4 : 3;
        }
    }

    private static void requireCount(String[] args, int expected) {
        if (args.length != expected) throw new IllegalArgumentException(USAGE);
    }

    private static void print(Note note, PrintStream out) {
        // JSON 保留原内容；终端用转义展示，避免笔记内容插入控制字符。
        out.printf("id=%s title=%s content=%s updatedAt=%s%n", note.id(),
                escaped(note.title()), escaped(note.content()), note.updatedAt());
    }

    private static String escaped(String text) {
        StringBuilder result = new StringBuilder();
        text.codePoints().forEach(codePoint -> {
            if (Character.isISOControl(codePoint)) result.append(String.format("\\u%04x", codePoint));
            else result.appendCodePoint(codePoint);
        });
        return result.toString();
    }
}
