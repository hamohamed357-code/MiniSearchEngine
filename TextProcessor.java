
import java.util.ArrayList;
import java.util.List;

public class TextProcessor {

    public List<String> tokenize(String text) {

        // Step 1: Convert text to lowercase
        text = text.toLowerCase();

        // Step 2: Remove punctuation
        text = text.replaceAll("[^a-z0-9\\s]", " ");

        // Step 3: Split text into words
        String[] words = text.trim().split("\\s+");

        // Step 4: Store words in a list
        List<String> tokens = new ArrayList<>();

        for (String word : words) {

            if (!word.isEmpty()) {
                tokens.add(word);
            }
        }

        return tokens;
    }
}
