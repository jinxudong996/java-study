package dev.javalearning.notes;

import dev.javalearning.notes.practice.MenuTree;
import dev.javalearning.notes.practice.MenuTree.Menu;
import dev.javalearning.notes.practice.MenuTree.Node;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MenuTreeTest {
    @Test void sortsRootsAndChildrenAndDoesNotModifyInput() {
        List<Menu> input = List.of(new Menu(30, 0, 2, false),
                new Menu(22, 10, 1, false), new Menu(10, 0, 1, false),
                new Menu(21, 10, 1, false), new Menu(99, 10, 0, true));
        List<Menu> before = List.copyOf(input);
        List<Node> result = MenuTree.build(input);
        assertEquals(List.of(new Node(10, List.of(new Node(21, List.of()), new Node(22, List.of()))),
                new Node(30, List.of())), result);
        assertEquals(before, input);
        assertThrows(UnsupportedOperationException.class, () -> result.getFirst().children().clear());
    }

    @Test void rejectsMissingParentAndDuplicateIdsInsteadOfSilentlyDroppingData() {
        assertThrows(IllegalArgumentException.class,
                () -> MenuTree.build(List.of(new Menu(20, 999, 1, false))));
        assertThrows(IllegalArgumentException.class, () -> MenuTree.build(List.of(
                new Menu(10, 0, 1, false), new Menu(10, 0, 2, true))));
        assertThrows(IllegalArgumentException.class, () -> MenuTree.build(List.of(
                new Menu(10, 0, 1, true), new Menu(20, 10, 1, false))));
    }

    @Test void handlesEmptyInputAndRejectsSelfAndDisconnectedCycles() {
        assertTrue(MenuTree.build(List.of()).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> MenuTree.build(List.of(new Menu(10, 10, 1, false))));
        assertThrows(IllegalArgumentException.class, () -> MenuTree.build(List.of(
                new Menu(10, 20, 1, false), new Menu(20, 10, 1, false))));
    }
}
