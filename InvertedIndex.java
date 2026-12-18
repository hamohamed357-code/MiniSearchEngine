
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Iterator;

public class InvertedIndex {

    private Map<String, Map<String, Integer>> index;

    public InvertedIndex() {
        index = new HashMap<>();
    }

    // Add a document to the index
    public synchronized void addDocument(
            String documentName,
            List<String> tokens) {

        for (String word : tokens) {

            index.putIfAbsent(word, new HashMap<>());

            Map<String, Integer> documents = index.get(word);

            documents.put(
                documentName,
                documents.getOrDefault(documentName, 0) + 1
            );
        }
    }

    // Remove a document from the index
    public synchronized void removeDocument(String documentName) {

        Iterator<Map.Entry<String, Map<String, Integer>>> iterator =
            index.entrySet().iterator();

        while (iterator.hasNext()) {

            Map.Entry<String, Map<String, Integer>> entry =
                iterator.next();

            Map<String, Integer> documents = entry.getValue();

            documents.remove(documentName);

            // Remove words that are no longer used
            if (documents.isEmpty()) {
                iterator.remove();
            }
        }
    }

    // Update an existing document
    public synchronized void updateDocument(
            String documentName,
            List<String> newTokens) {

        removeDocument(documentName);

        addDocument(documentName, newTokens);
    }

    // Search for a word
    public synchronized Map<String, Integer> search(String word) {

        if (index.containsKey(word)) {
            return new HashMap<>(index.get(word));
        }

        return new HashMap<>();
    }

    // Display the complete index
    public synchronized void displayIndex() {

        for (String word : index.keySet()) {
            System.out.println(word + " -> " + index.get(word));
        }
    }
}
