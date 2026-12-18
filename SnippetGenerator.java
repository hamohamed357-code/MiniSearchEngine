public class SnippetGenerator {

    public String generateSnippet(String content, String keyword) {

        String lowerContent = content.toLowerCase();
        String lowerKeyword = keyword.toLowerCase();

        int position = lowerContent.indexOf(lowerKeyword);

        if (position == -1) {
            return "No snippet available.";
        }

        int start = Math.max(0, position - 30);
        int end = Math.min(content.length(), position + 70);

        return "..." + content.substring(start, end) + "...";
    }
}
