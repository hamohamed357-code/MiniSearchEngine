import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DocumentLoader {

    // Files bigger than this are skipped (huge logs would slow everything down)
    public static final long MAX_FILE_SIZE = 5L * 1024 * 1024; // 5 MB

    // Folders that never contain documents you care about
    private static final Set<String> SKIP_DIRS = Set.of(
        "node_modules", "appdata", "windows", "program files",
        "program files (x86)", "programdata", "$recycle.bin",
        "system volume information", "library", "proc", "sys",
        "dev", "snap", "venv", ".git", "target", "build"
    );

    public static boolean shouldSkipDir(Path dir) {
        Path nameP = dir.getFileName();
        if (nameP == null) return false;            // root like C:\ or /
        String name = nameP.toString().toLowerCase(Locale.ROOT);
        return name.startsWith(".") || SKIP_DIRS.contains(name);
    }

    public static boolean isTextFile(Path file) {
        return file.getFileName().toString()
                   .toLowerCase(Locale.ROOT).endsWith(".txt");
    }

    // Old behaviour: one folder (now also searches its sub-folders)
    public Map<String, String> loadDocuments(String folderPath)
            throws IOException {
        return loadDocuments(List.of(Paths.get(folderPath)));
    }

    // New: scan several root folders recursively.
    // The key of each document is its full path, so two files with
    // the same name in different folders do not overwrite each other.
    public Map<String, String> loadDocuments(List<Path> roots)
            throws IOException {

        Map<String, String> documents = new LinkedHashMap<>();

        for (Path root : roots) {

            if (!Files.isDirectory(root)) {
                continue;
            }

            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {

                @Override
                public FileVisitResult preVisitDirectory(
                        Path dir, BasicFileAttributes attrs) {
                    if (!dir.equals(root) && shouldSkipDir(dir)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(
                        Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile()
                            && isTextFile(file)
                            && attrs.size() <= MAX_FILE_SIZE) {
                        try {
                            String content = Files.readString(file);
                            documents.put(
                                file.toAbsolutePath().toString(), content);
                        } catch (IOException | RuntimeException e) {
                            // unreadable or not valid text: skip it
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(
                        Path file, IOException exc) {
                    return FileVisitResult.CONTINUE; // no permission, etc.
                }
            });
        }

        return documents;
    }
}
