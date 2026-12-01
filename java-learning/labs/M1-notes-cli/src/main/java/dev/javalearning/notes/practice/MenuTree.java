package dev.javalearning.notes.practice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Synthetic IWW-like collection exercise. Root parent ID is zero. */
public final class MenuTree {
    private MenuTree() { }

    public record Menu(long id, long parentId, int sort, boolean button) {
        public Menu {
            if (id <= 0 || parentId < 0) throw new IllegalArgumentException("invalid menu id");
        }
    }

    public record Node(long id, List<Node> children) {
        public Node { children = List.copyOf(children); }
    }

    private static final class MutableNode {
        final long id;
        final List<MutableNode> children = new ArrayList<>();
        MutableNode(long id) { this.id = id; }
        Node snapshot() {
            List<Node> result = new ArrayList<>();
            for (MutableNode child : children) result.add(child.snapshot());
            return new Node(id, result);
        }
    }

    public static List<Node> build(List<Menu> input) {
        Set<Long> unique = new HashSet<>();
        for (Menu menu : input) {
            if (!unique.add(menu.id())) throw new IllegalArgumentException("duplicate id: " + menu.id());
        }
        List<Menu> menus = new ArrayList<>(input);
        menus.removeIf(Menu::button);
        menus.sort(Comparator.comparingInt(Menu::sort).thenComparingLong(Menu::id));
        Map<Long, Menu> byId = new LinkedHashMap<>();
        Map<Long, MutableNode> nodes = new LinkedHashMap<>();
        for (Menu menu : menus) {
            byId.put(menu.id(), menu);
            nodes.put(menu.id(), new MutableNode(menu.id()));
        }
        // Validate even disconnected components: missing parents and cycles are errors.
        for (Menu menu : menus) {
            Set<Long> path = new HashSet<>();
            Menu cursor = menu;
            while (cursor.parentId() != 0) {
                if (!path.add(cursor.id())) throw new IllegalArgumentException("menu cycle");
                cursor = byId.get(cursor.parentId());
                if (cursor == null) throw new IllegalArgumentException("missing parent");
            }
        }
        List<MutableNode> roots = new ArrayList<>();
        for (Menu menu : menus) {
            MutableNode node = nodes.get(menu.id());
            if (menu.parentId() == 0) roots.add(node);
            else nodes.get(menu.parentId()).children.add(node);
        }
        List<Node> result = new ArrayList<>();
        for (MutableNode root : roots) result.add(root.snapshot());
        return List.copyOf(result);
    }
}
