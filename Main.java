
import java.io.IOException;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    public static void main(String[] args) throws IOException {

        // Load documents
        DocumentLoader loader = new DocumentLoader();

        Map<String, String> documents = new ConcurrentHashMap<>(
            loader.loadDocuments("documents")
        );

        // Initialize components
        TextProcessor processor = new TextProcessor();
        InvertedIndex index = new InvertedIndex();
        SnippetGenerator snippetGenerator = new SnippetGenerator();
        PhraseSearcher phraseSearcher = new PhraseSearcher();
        StopWordsFilter stopWordsFilter = new StopWordsFilter();
        TFIDFRanker ranker = new TFIDFRanker();

        // Build initial index
        for (String title : documents.keySet()) {
            String content = documents.get(title);
            List<String> tokens = processor.tokenize(content);
            index.addDocument(title, tokens);
        }

        // Start automatic document watcher
        DocumentWatcher watcher = new DocumentWatcher();

        Thread watcherThread = new Thread(() -> {
            try {
                watcher.watch(
                    java.util.List.of(java.nio.file.Paths.get("documents")),
                    documents,
                    processor,
                    index
                );
            } catch (IOException | InterruptedException e) {
                System.out.println("Document watcher stopped.");
            }
        });

        watcherThread.setDaemon(true);
        watcherThread.start();

        // Start search interface
        Scanner scanner = new Scanner(System.in);

        System.out.println("===== MINI SEARCH ENGINE =====");
        System.out.println("1. Normal Search");
        System.out.println("2. Phrase Search");

        while (true) {

            System.out.print("\nChoose search type (0 to exit): ");
            String choice = scanner.nextLine();

            if (choice.equals("0")) {
                System.out.println("Search Engine Closed.");
                break;
            }

            if (!choice.equals("1") && !choice.equals("2")) {
                System.out.println("Invalid search type.");
                continue;
            }

            System.out.print("Enter search words: ");
            String query = scanner.nextLine();

            List<String> queryTokens = processor.tokenize(query);

            if (queryTokens.isEmpty()) {
                System.out.println("Please enter a valid search query.");
                continue;
            }

            Map<String, Double> results = new HashMap<>();
            List<String> snippetTokens = queryTokens;

            if (choice.equals("1")) {

                // Normal Search
                List<String> filteredTokens =
                    stopWordsFilter.removeStopWords(queryTokens);

                snippetTokens = filteredTokens;

                if (filteredTokens.isEmpty()) {
                    System.out.println(
                        "Your search contains only common words."
                    );
                    continue;
                }

                results = ranker.calculateScores(
                    filteredTokens,
                    index,
                    documents.size()
                );

            } else {

                // Phrase Search
                for (String document : documents.keySet()) {

                    String content = documents.get(document);

                    if (phraseSearcher.containsPhrase(content, queryTokens)) {
                        results.put(document, 1.0);
                    }
                }
            }

            // Display results
            if (results.isEmpty()) {
                System.out.println("No documents found.");
                continue;
            }

            List<Map.Entry<String, Double>> rankedResults =
                new ArrayList<>(results.entrySet());

            rankedResults.sort(
                Map.Entry.comparingByValue(Comparator.reverseOrder())
            );

            System.out.println("\nRanked Search Results:");

            for (Map.Entry<String, Double> result : rankedResults) {

                String documentName = result.getKey();
                String content = documents.get(documentName);

                if (content == null) {
                    continue;
                }

                String snippet = "No snippet available.";

                for (String word : snippetTokens) {

                    snippet = snippetGenerator.generateSnippet(
                        content,
                        word
                    );

                    if (!snippet.equals("No snippet available.")) {
                        break;
                    }
                }

                System.out.println("\nDocument: " + documentName);
                System.out.printf(
                    "Score: %.4f%n",
                    result.getValue()
                );
                System.out.println("Snippet: " + snippet);
            }
        }

        scanner.close();
    }
}
