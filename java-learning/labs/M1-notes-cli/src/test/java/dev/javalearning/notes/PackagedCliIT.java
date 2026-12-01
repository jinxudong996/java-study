package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Failsafe runs this after packaging; each command launches the actual shaded jar. */
class PackagedCliIT {
    @TempDir Path directory;
    record Result(int exitCode, String output) { }

    private Result run(String... arguments) throws Exception {
        Path jar = Path.of("target/m1-notes-cli-0.1.0.jar").toAbsolutePath();
        assertTrue(Files.isRegularFile(jar), "package must produce the runnable jar");
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", jar.toString(), directory.resolve("notes.json").toString()));
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        try {
            assertTrue(process.waitFor(10, TimeUnit.SECONDS), "CLI process timed out");
            return new Result(process.exitValue(),
                    new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    @Test @Timeout(45)
    void packagedJarRestoresDataAcrossProcessesAndReportsFailures() throws Exception {
        Result created = run("add", "Java 🙂", "中文\n\"引号\"");
        assertEquals(0, created.exitCode(), created.output());
        var matcher = Pattern.compile("id=([0-9a-f-]{36})").matcher(created.output());
        assertTrue(matcher.find(), created.output());
        String id = matcher.group(1);
        Result restored = run("get", id);
        assertEquals(0, restored.exitCode(), restored.output());
        assertTrue(restored.output().contains("title=Java 🙂"));
        assertTrue(restored.output().contains("content=中文\\u000a\"引号\""));
        Result updated = run("update", id, "SQL", "新正文");
        assertEquals(0, updated.exitCode(), updated.output());
        Result reopened = run("get", id);
        assertEquals(0, reopened.exitCode(), reopened.output());
        assertTrue(reopened.output().contains("title=SQL"));
        assertEquals(2, run("get", "bad-id").exitCode());
        assertEquals(0, run("delete", id).exitCode());
        assertEquals(3, run("get", id).exitCode());
        Files.writeString(directory.resolve("notes.json"), "{broken");
        assertEquals(4, run("add", "不可覆盖坏文件", "").exitCode());
        assertEquals("{broken", Files.readString(directory.resolve("notes.json")));
    }
}
