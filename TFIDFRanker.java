import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TFIDFRanker {

    public Map<String, Double> calculateScores(
            List<String> queryTokens,
            InvertedIndex index,
            int totalDocuments) {

        Map<String, Double> scores = new HashMap<>();

        for (String word : queryTokens) {

            Map<String, Integer> wordResults = index.search(word);

            int documentFrequency = wordResults.size();

            double idf = Math.log(
                (double) (totalDocuments + 1) /
                (documentFrequency + 1)
            ) + 1;

            for (String document : wordResults.keySet()) {

                int termFrequency = wordResults.get(document);

                double tfidf = termFrequency * idf;

                scores.put(
                    document,
                    scores.getOrDefault(document, 0.0) + tfidf
                );
            }
        }

        return scores;
    }
}
