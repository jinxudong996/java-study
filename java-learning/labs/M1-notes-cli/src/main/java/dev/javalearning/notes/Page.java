package dev.javalearning.notes;

import java.util.List;

public record Page<T>(List<T> items, long total) {
    public Page {
        items = List.copyOf(items);
        if (total < items.size()) throw new IllegalArgumentException("invalid total");
    }
}
