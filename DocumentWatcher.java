import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DocumentWatcher {

    private WatchService watchService;
    private final Map<WatchKey, Path> keys = new HashMap<>();

    // Watches every root folder AND all its sub-folders
    public void watch(
            List<Path> roots,
            Map<String, String> documents,
            TextProcessor processor,
            InvertedIndex index
    ) throws IOException, InterruptedException {

        watchService = FileSystems.getDefault().newWatchService();

        for (Path root : roots) {
            if (Files.isDirectory(root)) {
                registerTree(root, root);
            }
        }

        System.out.println(
            "Watching " + keys.size() + " folders for changes...");

        while (true) {

            WatchKey key = watchService.take();
            Path dir = keys.get(key);

            if (dir == null) {
                key.reset();
                continue;
            }

            for (WatchEvent<?> event : key.pollEvents()) {

                WatchEvent.Kind<?> kind = event.kind();

                if (kind == StandardWatchEventKinds.OVERFLOW) {
                    continue;
                }

                Path filePath = dir.resolve((Path) event.context());

                // A new folder appeared: start watching it too
                if (kind == StandardWatchEventKinds.ENTRY_CREATE
                        && Files.isDirectory(filePath)
                        && !DocumentLoader.shouldSkipDir(filePath)) {
                    try {
                        registerTree(filePath, filePath);
                    } catch (IOException ignored) { }
                    continue;
                }

                if (!DocumentLoader.isTextFile(filePath)) {
                    continue;
                }

                String documentName =
                    filePath.toAbsolutePath().toString();

                if (kind == StandardWatchEventKinds.ENTRY_DELETE) {

                    documents.remove(documentName);
                    index.removeDocument(documentName);

                    System.out.println("Document deleted: " + documentName);

                } else {

                    try {
                        if (Files.size(filePath)
                                > DocumentLoader.MAX_FILE_SIZE) {
                            continue;
                        }

                        String content = Files.readString(filePath);

                        List<String> tokens = processor.tokenize(content);

                        index.updateDocument(documentName, tokens);
                        documents.put(documentName, content);

                        System.out.println(
                            "Document updated: " + documentName);

                    } catch (IOException | RuntimeException e) {
                        System.out.println(
                            "Could not read: " + documentName);
                    }
                }
            }

            if (!key.reset()) {
                keys.remove(key);
            }
        }
    }

    private void registerTree(Path start, Path root) throws IOException {

        Files.walkFileTree(start, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult preVisitDirectory(
                    Path dir, BasicFileAttributes attrs) {

                if (!dir.equals(root) && DocumentLoader.shouldSkipDir(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }

                try {
                    WatchKey key = dir.register(
                        watchService,
                        StandardWatchEventKinds.ENTRY_CREATE,
                        StandardWatchEventKinds.ENTRY_MODIFY,
                        StandardWatchEventKinds.ENTRY_DELETE
                    );
                    keys.put(key, dir);
                } catch (IOException | RuntimeException e) {
                    // can't watch this folder: skip it
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(
                    Path file, IOException exc) {
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
