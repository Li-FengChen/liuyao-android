package cn.liuyao.pocket;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

final class FolderImport {
    private static final String[] CHILDREN = {
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE
    };

    private record Directory(String id, String path) {}

    static String read(ContentResolver resolver, AppStorage storage, Uri tree, List<Knowledge.Note> notes,
                       List<String> failures, Function<Exception, String> readable) throws IOException {
        String rootId = DocumentsContract.getTreeDocumentId(tree);
        Uri document = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
        String rootName;
        try (Cursor info = resolver.query(document, new String[]{Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (info == null || !info.moveToFirst()) throw new IOException("无法读取所选文件夹");
            rootName = segment(info.getString(0));
        }
        String origin = tree.getAuthority() + "/" + rootId;
        ArrayDeque<Directory> pending = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        pending.add(new Directory(rootId, rootName));
        while (!pending.isEmpty() && !Thread.currentThread().isInterrupted()) {
            Directory directory = pending.removeFirst();
            if (!visited.add(directory.id())) continue;
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, directory.id());
            try (Cursor entries = resolver.query(children, CHILDREN, null, null, null)) {
                if (entries == null) throw new IOException("无法列出目录");
                while (!Thread.currentThread().isInterrupted() && entries.moveToNext()) {
                    String id = entries.getString(0);
                    String name = entries.getString(1);
                    String type = entries.getString(2);
                    if (id == null || name == null) continue;
                    String path = directory.path() + "/" + segment(name);
                    if (Document.MIME_TYPE_DIR.equals(type)) {
                        pending.addLast(new Directory(id, path));
                    } else if (AppStorage.isMarkdown(name)) {
                        Uri file = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                        try (InputStream input = resolver.openInputStream(file)) {
                            notes.add(storage.importFile(name, input, path, origin));
                        } catch (Exception failure) {
                            failures.add(path + " · " + readable.apply(failure));
                        }
                    }
                }
            } catch (Exception failure) {
                failures.add(directory.path() + " · " + readable.apply(failure));
            }
        }
        return rootName;
    }

    private static String segment(String title) {
        if (title == null || title.trim().isEmpty()) return "未命名文件夹";
        if (title.equals(".") || title.equals("..")) return "[" + title + "]";
        return title.replace('/', '／').replace('\\', '＼');
    }
}
