package cn.liuyao.pocket;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class LibraryTree {
    private static final String INDICES = "总览与索引";
    private static final String NUMERALS = "一二三四五六七八九十";
    private static final Pattern VOLUME = Pattern.compile("^卷([一二三四五六七八九十]+)");
    private static final Pattern CHAPTER = Pattern.compile("^(\\d{1,6})[-_.、 ]");

    static final class Folder {
        final String name;
        final String path;
        final boolean imported;
        final Map<String, Folder> children = new HashMap<>();
        final List<Knowledge.Note> notes = new ArrayList<>();
        int total;

        Folder(String name, String path, boolean imported) {
            this.name = imported ? name : displayName(name);
            this.path = path;
            this.imported = imported;
        }

        Folder child(String name) {
            return children.computeIfAbsent(name, key -> new Folder(key, path.isEmpty() ? key : path + "/" + key, imported));
        }
    }

    private final Folder root;
    private final Map<String, String> locations = new HashMap<>();

    LibraryTree(Collection<Knowledge.Note> notes, boolean imported) {
        root = new Folder("", "", imported);
        List<Knowledge.Note> entries = new ArrayList<>();
        for (Knowledge.Note note : notes) {
            if (note.imported() != imported) continue;
            entries.add(note);
            folderFor(parentOf(note), true);
        }
        for (Knowledge.Note note : entries) {
            Folder folder = folderFor(parentOf(note), false);
            String stem = note.fileName().replaceFirst("(?i)-MOC\\.(md|markdown)$", "");
            if (note.importPath().isEmpty() && !stem.equals(note.fileName()) && folder.children.containsKey(stem)) {
                folder = folder.children.get(stem);
            }
            folder.notes.add(note);
            locations.put(note.id(), folder.path);
        }
        summarize(root);
    }

    Folder folder(String path) { return folderFor(path, false); }

    boolean contains(Folder folder, Knowledge.Note note) {
        String path = locations.get(note.id());
        return path != null && (folder.path.isEmpty() || path.equals(folder.path) || path.startsWith(folder.path + "/"));
    }

    List<Folder> directories(Folder folder) {
        Collator order = Collator.getInstance(Locale.SIMPLIFIED_CHINESE);
        List<Folder> entries = new ArrayList<>(folder.children.values());
        entries.sort((left, right) -> {
            if (left.path.equals(right.path)) return 0;
            if (left.name.equals(INDICES)) return 1;
            if (right.name.equals(INDICES)) return -1;
            if (left.name.equals("专题")) return 1;
            if (right.name.equals("专题")) return -1;
            int chapter = Integer.compare(chapterOrder(lastPart(left.path)), chapterOrder(lastPart(right.path)));
            if (chapter != 0) return chapter;
            int volume = Integer.compare(volumeOrder(left.name), volumeOrder(right.name));
            return volume != 0 ? volume : order.compare(left.name, right.name);
        });
        return entries;
    }

    private Folder folderFor(String path, boolean create) {
        Folder folder = root;
        if (path.isEmpty()) return folder;
        for (String part : path.split("/")) {
            folder = create ? folder.child(part) : folder.children.get(part);
            if (folder == null) return null;
        }
        return folder;
    }

    private static String parentOf(Knowledge.Note note) {
        if (note.imported()) {
            if (!note.importPath().isEmpty()) return note.importFolder();
            String book = note.book().trim().replace('/', '／');
            String volume = note.volume().trim().replace('/', '／');
            return book.isEmpty() ? volume : volume.isEmpty() ? book : book + "/" + volume;
        }
        String id = note.id().startsWith("典籍/") ? note.id().substring("典籍/".length()) : note.id();
        int slash = id.lastIndexOf('/');
        return slash < 0 ? INDICES : id.substring(0, slash);
    }

    private static int summarize(Folder folder) {
        Collator order = Collator.getInstance(Locale.SIMPLIFIED_CHINESE);
        folder.notes.sort((left, right) -> {
            int chapter = Integer.compare(chapterOrder(left.fileName()), chapterOrder(right.fileName()));
            return chapter != 0 ? chapter : order.compare(left.fileName(), right.fileName());
        });
        folder.total = folder.notes.size();
        for (Folder child : folder.children.values()) folder.total += summarize(child);
        return folder.total;
    }

    private static int chapterOrder(String fileName) {
        if (isIndex(fileName)) return -1;
        Matcher chapter = CHAPTER.matcher(fileName);
        return chapter.find() ? Integer.parseInt(chapter.group(1)) : Integer.MAX_VALUE;
    }

    static boolean isIndex(String fileName) {
        return fileName.equalsIgnoreCase("README.md") || fileName.toUpperCase(Locale.ROOT).contains("-MOC.");
    }

    static String displayName(String name) { return name.replaceFirst("^\\d{1,6}_", ""); }

    private static String lastPart(String path) { return path.substring(path.lastIndexOf('/') + 1); }

    private static int volumeOrder(String name) {
        Matcher volume = VOLUME.matcher(name);
        if (!volume.find()) return Integer.MAX_VALUE;
        String number = volume.group(1);
        int ten = number.indexOf('十');
        if (ten < 0) return NUMERALS.indexOf(number.charAt(0)) + 1;
        int tens = ten == 0 ? 1 : NUMERALS.indexOf(number.charAt(0)) + 1;
        int ones = ten + 1 < number.length() ? NUMERALS.indexOf(number.charAt(ten + 1)) + 1 : 0;
        return tens * 10 + ones;
    }
}
