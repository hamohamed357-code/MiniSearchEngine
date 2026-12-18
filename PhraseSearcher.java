import java.util.List;

public class PhraseSearcher {

    public boolean containsPhrase(String content, List<String> phraseTokens) {

        TextProcessor processor = new TextProcessor();

        List<String> documentTokens = processor.tokenize(content);

        if (phraseTokens.isEmpty()) {
            return false;
        }

        for (int i = 0; i <= documentTokens.size() - phraseTokens.size(); i++) {

            boolean matches = true;

            for (int j = 0; j < phraseTokens.size(); j++) {

                if (!documentTokens.get(i + j).equals(phraseTokens.get(j))) {
                    matches = false;
                    break;
                }
            }

            if (matches) {
                return true;
            }
        }

        return false;
    }
}
