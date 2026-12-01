package dev.javalearning.notes.practice;

/** Synthetic dictionary input; no enterprise dependencies or persistence fields. */
public record DictionaryInput(String name, String type) {
    public DictionaryInput {
        if (name == null || name.isBlank() || type == null || type.isBlank()) {
            throw new IllegalArgumentException("name and type must not be blank");
        }
        name = name.strip();
        type = type.strip();
    }
}
