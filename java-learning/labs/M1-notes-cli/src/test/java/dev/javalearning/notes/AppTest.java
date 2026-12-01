package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static dev.javalearning.notes.NoteTest.ID;
import static org.junit.jupiter.api.Assertions.*;

class AppTest {
    @TempDir Path directory;
    @Test void runsAcrossIndependentInvocations() {
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        var out = new PrintStream(output);
        var err = new PrintStream(errors);
        assertEquals(0, App.run(args("add", "Java", "正文"), out, err));
        String id = output.toString().split(" ")[0].substring(3);
        assertEquals(0, App.run(args("update", id, "SQL", "新正文"), out, err));
        assertEquals(0, App.run(args("get", id), out, err));
        assertEquals(0, App.run(args("search", "sql"), out, err));
        assertTrue(output.toString().contains("title=SQL"));
        assertEquals(0, App.run(args("delete", id), out, err));
        assertEquals(3, App.run(args("get", id), out, err));
    }
    @Test void separatesInputBusinessAndStorageFailures() throws Exception {
        var errors = new ByteArrayOutputStream();
        var err = new PrintStream(errors);
        assertEquals(2, App.run(args("add", " ", ""), System.out, err));
        assertEquals(2, App.run(args("get", "invalid-uuid"), System.out, err));
        assertEquals(3, App.run(args("get", ID.toString()), System.out, err));
        Files.writeString(directory.resolve("notes.json"), "{broken");
        assertEquals(4, App.run(args("list"), System.out, err));
        assertTrue(errors.toString().contains("STORAGE"));
    }
    private String[] args(String... command) {
        List<String> result = new ArrayList<>();
        result.add(directory.resolve("notes.json").toString());
        result.addAll(List.of(command));
        return result.toArray(String[]::new);
    }
}
