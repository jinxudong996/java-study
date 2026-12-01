package dev.javalearning.notes.practice;

import java.lang.reflect.Field;

/** A small reflection exercise, not a general enterprise query utility. */
public final class TypedFields {
    private TypedFields() { }

    public static <T> T read(Object target, String name, Class<T> expected)
            throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        if (!field.trySetAccessible()) {
            throw new IllegalAccessException("field inaccessible: " + name);
        }
        return expected.cast(field.get(target));
    }
}
