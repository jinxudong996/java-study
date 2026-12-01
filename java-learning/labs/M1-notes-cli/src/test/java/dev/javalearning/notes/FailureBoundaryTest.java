package dev.javalearning.notes;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

class FailureBoundaryTest {
    static class Probe implements AutoCloseable {
        boolean closed;
        @Override public void close() throws IOException {
            closed = true;
            throw new IOException("close failed");
        }
    }
    @Test void closesResourceAndRetainsPrimaryFailure() {
        Probe probe = new Probe();
        IOException failure = assertThrows(IOException.class, () -> {
            try (probe) { throw new IOException("read failed"); }
        });
        assertTrue(probe.closed);
        assertEquals("read failed", failure.getMessage());
        assertEquals("close failed", failure.getSuppressed()[0].getMessage());
    }
    @Test void wrappingRetainsTheCause() {
        IOException cause = new IOException("permission denied");
        NotesException failure = new NotesException(NotesException.Code.STORAGE, "cannot read snapshot", cause);
        assertSame(cause, failure.getCause());
    }
}
