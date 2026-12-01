#!/usr/bin/env python3
"""Export one cumulative, independently buildable reference checkpoint."""
import argparse
from pathlib import Path
import re
import xml.etree.ElementTree as ET

PROJECT = Path(__file__).resolve().parents[1]
PACKAGE = Path("dev/javalearning/notes")
MAIN = {
    4: ["TitlePolicy.java", "Note.java", "NoteInput.java", "practice/DictionaryInput.java"],
    5: ["NotesException.java", "NoteRepository.java", "InMemoryNoteRepository.java",
        "NoteService.java", "Page.java", "practice/TypedFields.java"],
    6: ["NoteQueries.java", "practice/MenuTree.java"],
    7: [],
    8: ["DataFormats.java"],
    9: ["practice/ReportTotals.java"],
    10: ["JsonSnapshotStore.java", "FileNoteRepository.java", "App.java"],
}
TESTS = {
    4: ["NoteTest.java", "DictionaryInputTest.java"],
    5: ["RepositoryTest.java", "TypedFieldsTest.java"],
    6: ["LoopNoteQueriesTest.java", "CollectionContractsTest.java", "MenuTreeTest.java"],
    7: ["FailureBoundaryTest.java"],
    8: ["DataFormatsTest.java"],
    9: ["NoteQueriesTest.java", "ReportTotalsTest.java"],
    10: ["FileNoteRepositoryTest.java", "AppTest.java", "PackagedCliIT.java"],
}


def remove_method(source, name):
    pattern = r"\n    public (?:static )?[^\n]+\b" + name + r"\([^\n]*\) \{.*?\n    }\n"
    result, count = re.subn(pattern, "\n", source, flags=re.S)
    if count != 1:
        raise ValueError(f"expected exactly one method: {name}")
    return result


def checkpoint_source(name, source, chapter):
    if name == "NoteService.java":
        if chapter < 6:
            source = remove_method(source, "search")
        elif chapter < 9:
            source = source.replace("NoteQueries.searchStream(", "NoteQueries.searchLoop(")
    if name == "NoteQueries.java" and chapter < 9:
        for method in ("searchStream", "countLoop", "countStream"):
            source = remove_method(source, method)
        source = source.replace("import java.util.stream.Collectors;\n", "")
    return source


def checkpoint_pom(chapter):
    source = (PROJECT / "pom.xml").read_text(encoding="utf-8")
    if chapter == 10:
        return source
    namespace = "http://maven.apache.org/POM/4.0.0"
    ET.register_namespace("", namespace)
    ET.register_namespace("xsi", "http://www.w3.org/2001/XMLSchema-instance")
    tree = ET.fromstring(source)
    ns = {"m": namespace}
    tree.find("m:artifactId", ns).text = f"m1-notes-chapter-{chapter:02d}"
    dependencies = tree.find("m:dependencies", ns)
    for dependency in list(dependencies):
        if dependency.find("m:artifactId", ns).text == "jackson-databind":
            dependencies.remove(dependency)
    plugins = tree.find("m:build/m:plugins", ns)
    for plugin in list(plugins):
        if plugin.find("m:artifactId", ns).text in ("maven-shade-plugin", "maven-failsafe-plugin"):
            plugins.remove(plugin)
    ET.indent(tree)
    return '<?xml version="1.0" encoding="UTF-8"?>\n' + ET.tostring(tree, encoding="unicode") + "\n"


def export(chapter, output):
    files = {Path("pom.xml"): checkpoint_pom(chapter)}
    for number in range(4, chapter + 1):
        for folder, manifest in (("main", MAIN), ("test", TESTS)):
            for name in manifest[number]:
                relative = Path("src") / folder / "java" / PACKAGE / name
                source = (PROJECT / relative).read_text(encoding="utf-8")
                files[relative] = checkpoint_source(name, source, chapter)
    # Never overwrite an existing practice directory.
    output.mkdir(parents=True, exist_ok=False)
    for relative, content in files.items():
        destination = output / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(content, encoding="utf-8")
    (output / "CHECKPOINT.txt").write_text(
        f"Chapter {chapter:02d}; cumulative reference checkpoint.\n"
        "Practice in your own copy. Export refuses to overwrite an existing directory.\n"
        + "\n".join(str(path) for path in sorted(files)) + "\n", encoding="utf-8")
    print(output)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("chapter", type=int, choices=range(4, 11))
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    output = args.output or PROJECT.parents[1] / "work/M1" / f"chapter-{args.chapter:02d}"
    try:
        export(args.chapter, output.resolve())
    except (FileExistsError, ValueError) as failure:
        parser.exit(1, f"{failure}\nChoose a new output directory; existing work was not overwritten.\n")


if __name__ == "__main__":
    main()
