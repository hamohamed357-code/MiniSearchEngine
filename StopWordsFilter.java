
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;

public class StopWordsFilter {

    private Set<String> stopWords;

    public StopWordsFilter() {

        stopWords = new HashSet<>(Arrays.asList(
            "the", "is", "a", "an", "and",
            "of", "in", "to", "for", "on",
            "with", "this", "that", "are",
            "was", "were", "be", "by", "it"
        ));
    }

    public List<String> removeStopWords(List<String> tokens) {

        List<String> filteredTokens = new ArrayList<>();

        for (String word : tokens) {

            if (!stopWords.contains(word)) {
                filteredTokens.add(word);
            }
        }

        return filteredTokens;
    }
}
