import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class SearchEngineGUI extends JFrame {

    // ================= THEME =================

    private static final String FONT = pickFont();

    private static final Color BACKGROUND  = new Color(245, 247, 251);
    private static final Color INK         = new Color(28, 36, 56);
    private static final Color MUTED       = new Color(110, 120, 142);
    private static final Color LINE        = new Color(228, 232, 242);
    private static final Color ACCENT      = new Color(79, 70, 229);
    private static final Color ACCENT_DARK = new Color(67, 56, 202);
    private static final Color ACCENT_SOFT = new Color(238, 240, 255);
    private static final int   MAXW        = Integer.MAX_VALUE;

    private static String pickFont() {
        Set<String> names = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment()
                               .getAvailableFontFamilyNames()));
        for (String f : new String[]{
                "Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter",
                "Roboto", "Ubuntu", "Noto Sans", "DejaVu Sans"}) {
            if (names.contains(f)) return f;
        }
        return "SansSerif";
    }

    private static Font font(int style, int size) {
        return new Font(FONT, style, size);
    }

    private static JLabel label(String text, int style, int size, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(font(style, size));
        l.setForeground(c);
        return l;
    }

    private static void lockHeight(JComponent c) {
        c.setMaximumSize(new Dimension(MAXW, c.getPreferredSize().height));
    }

    // ================= STATE =================

    private HintField searchField;
    private SegmentedControl modeControl;
    private RoundedButton searchButton;
    private JPanel resultsPanel;
    private JScrollPane resultsScroll;
    private JLabel resultsSubtitle;
    private JPanel chipsPanel;
    private JLabel statusLabel;

    private final LinkedList<String> history = new LinkedList<>();
    private List<String> lastSearchWords = new ArrayList<>();
    private boolean searching = false;

    // Search Engine components
    private Map<String, String> documents;
    private TextProcessor processor;
    private InvertedIndex index;
    private SnippetGenerator snippetGenerator;
    private PhraseSearcher phraseSearcher;
    private StopWordsFilter stopWordsFilter;
    private TFIDFRanker ranker;

    public SearchEngineGUI() throws IOException {

        initializeSearchEngine();

        setTitle("Mini Search Engine");
        setSize(1000, 760);
        setMinimumSize(new Dimension(820, 600));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(BACKGROUND);

        mainPanel.add(buildHeader(), BorderLayout.NORTH);
        mainPanel.add(buildContent(), BorderLayout.CENTER);
        mainPanel.add(buildFooter(), BorderLayout.SOUTH);

        setContentPane(mainPanel);

        searchButton.addActionListener(e -> performSearch());
        searchField.addActionListener(e -> performSearch());

        setVisible(true);
        searchField.requestFocusInWindow();
    }

    // ================= HEADER =================

    private JPanel buildHeader() {

        GradientPanel header = new GradientPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(new EmptyBorder(26, 36, 20, 36));

        // ----- brand row -----
        JPanel brand = new JPanel(new BorderLayout(14, 0));
        brand.setOpaque(false);
        brand.setBorder(new EmptyBorder(0, 8, 0, 8));

        RoundedPanel logo = new RoundedPanel(44, new Color(255, 255, 255, 42), null, 0);
        logo.setLayout(new GridBagLayout());
        logo.setPreferredSize(new Dimension(44, 44));
        logo.add(new Glyph(Glyph.SEARCH, Color.WHITE, 24));

        JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
        titles.setOpaque(false);
        titles.add(label("Mini Search Engine", Font.BOLD, 24, Color.WHITE));
        titles.add(label("Find information across your local documents",
                         Font.PLAIN, 14, new Color(210, 214, 255)));

        JPanel logoWrap = new JPanel(new GridBagLayout());
        logoWrap.setOpaque(false);
        logoWrap.add(logo);

        brand.add(logoWrap, BorderLayout.WEST);
        brand.add(titles, BorderLayout.CENTER);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        lockHeight(brand);

        // ----- search pill -----
        RoundedPanel pill = new RoundedPanel(60, Color.WHITE, null, 8);
        pill.setPad(6, 8);
        pill.setLayout(new BorderLayout(8, 0));

        JPanel magWrap = new JPanel(new GridBagLayout());
        magWrap.setOpaque(false);
        magWrap.setBorder(new EmptyBorder(0, 12, 0, 2));
        magWrap.add(new Glyph(Glyph.SEARCH, new Color(150, 158, 178), 22));

        searchField = new HintField("Search by keywords\u2026");
        searchField.setFont(font(Font.PLAIN, 17));
        searchField.setForeground(INK);
        searchField.setCaretColor(ACCENT);
        searchField.setBorder(null);
        searchField.setOpaque(false);

        searchButton = new RoundedButton(
            "Search", ACCENT, ACCENT_DARK, Color.WHITE, 40);
        searchButton.setFont(font(Font.BOLD, 15));
        searchButton.setBorder(new EmptyBorder(0, 28, 0, 28));
        searchButton.setPreferredSize(new Dimension(124, 44));

        pill.add(magWrap, BorderLayout.WEST);
        pill.add(searchField, BorderLayout.CENTER);
        pill.add(searchButton, BorderLayout.EAST);
        pill.setAlignmentX(Component.LEFT_ALIGNMENT);
        lockHeight(pill);

        // ----- mode toggle + recent searches -----
        modeControl = new SegmentedControl("Keywords", "Exact phrase");
        modeControl.setToolTipText(
            "Keywords: ranked by relevance.  Exact phrase: words must appear together.");
        modeControl.setOnChange(() -> searchField.setHint(
            modeControl.getSelectedIndex() == 0
                ? "Search by keywords\u2026"
                : "Type an exact phrase\u2026"));

        chipsPanel = new JPanel();
        chipsPanel.setLayout(new BoxLayout(chipsPanel, BoxLayout.X_AXIS));
        chipsPanel.setOpaque(false);

        JPanel chipsWrap = new JPanel(new GridBagLayout());
        chipsWrap.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.anchor = GridBagConstraints.WEST;
        gc.weightx = 1;
        gc.fill = GridBagConstraints.NONE;
        chipsWrap.add(chipsPanel, gc);

        JPanel controls = new JPanel(new BorderLayout(18, 0));
        controls.setOpaque(false);
        controls.setBorder(new EmptyBorder(0, 8, 0, 8));
        controls.add(modeControl, BorderLayout.WEST);
        controls.add(chipsWrap, BorderLayout.CENTER);
        controls.setAlignmentX(Component.LEFT_ALIGNMENT);
        lockHeight(controls);

        header.add(brand);
        header.add(Box.createVerticalStrut(20));
        header.add(pill);
        header.add(Box.createVerticalStrut(8));
        header.add(controls);

        return header;
    }

    // ================= CONTENT =================

    private JPanel buildContent() {

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(BACKGROUND);
        content.setBorder(new EmptyBorder(22, 44, 6, 36));

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(0, 0, 14, 0));

        JLabel resultsTitle = label("Results", Font.BOLD, 20, INK);
        resultsTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        resultsSubtitle = label("Your search results will appear here.",
                                Font.PLAIN, 13, MUTED);
        resultsSubtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        top.add(resultsTitle);
        top.add(Box.createVerticalStrut(4));
        top.add(resultsSubtitle);

        resultsPanel = new ScrollableColumn();
        resultsPanel.setLayout(new BoxLayout(resultsPanel, BoxLayout.Y_AXIS));
        resultsPanel.setBackground(BACKGROUND);
        resultsPanel.setBorder(new EmptyBorder(0, 0, 0, 8));

        resultsPanel.add(createMessageCard(
            "Ready when you are",
            "Type a word or phrase above to search your documents."));

        // cards recompute their text height when the window width changes
        resultsPanel.addComponentListener(new ComponentAdapter() {
            private int lastWidth = -1;
            @Override
            public void componentResized(ComponentEvent e) {
                if (resultsPanel.getWidth() != lastWidth) {
                    lastWidth = resultsPanel.getWidth();
                    invalidateTree(resultsPanel);
                    resultsPanel.revalidate();
                }
            }
        });

        resultsScroll = new JScrollPane(resultsPanel);
        resultsScroll.setBorder(null);
        resultsScroll.setOpaque(false);
        resultsScroll.getViewport().setBackground(BACKGROUND);
        resultsScroll.setHorizontalScrollBarPolicy(
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JScrollBar bar = resultsScroll.getVerticalScrollBar();
        bar.setUI(new ModernScrollBarUI());
        bar.setPreferredSize(new Dimension(12, 0));
        bar.setUnitIncrement(18);
        bar.setBackground(BACKGROUND);

        content.add(top, BorderLayout.NORTH);
        content.add(resultsScroll, BorderLayout.CENTER);

        return content;
    }

    private static void invalidateTree(Component c) {
        c.invalidate();
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                invalidateTree(child);
            }
        }
    }

    // ================= FOOTER =================

    private JPanel buildFooter() {

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(BACKGROUND);
        footer.setBorder(new CompoundBorder(
            new MatteBorder(1, 0, 0, 0, LINE),
            new EmptyBorder(10, 44, 12, 44)));

        statusLabel = label(" ", Font.PLAIN, 12, MUTED);

        footer.add(statusLabel, BorderLayout.WEST);
        footer.add(label("Powered by Java  \u00B7  TF-IDF ranking",
                         Font.PLAIN, 12, MUTED), BorderLayout.EAST);

        updateStatus();
        new javax.swing.Timer(1500, e -> updateStatus()).start();

        return footer;
    }

    private void updateStatus() {
        int n = documents.size();
        String text = "<html><span style='color:#22c55e'>&#9679;</span>&nbsp; "
            + n + " document" + (n == 1 ? "" : "s") + " indexed</html>";
        if (!text.equals(statusLabel.getText())) {
            statusLabel.setText(text);
        }
    }

    // ================= WHICH FOLDERS TO SEARCH =================
    // By default: your whole user folder (Documents, Desktop, Downloads...)
    // plus the local "documents" folder.
    // To search a whole drive instead, run with:
    //   java -Dsearch.roots="C:\\;D:\\" SearchEngineGUI      (Windows)
    //   java -Dsearch.roots="/" SearchEngineGUI                (Linux/macOS)

    private List<Path> getSearchRoots() {

        List<Path> roots = new ArrayList<>();

        String custom = System.getProperty("search.roots");

        if (custom != null && !custom.isBlank()) {
            for (String part : custom.split(java.io.File.pathSeparator)) {
                if (!part.isBlank()) {
                    roots.add(Paths.get(part.trim()));
                }
            }
        } else {
            roots.add(Paths.get(System.getProperty("user.home")));
            roots.add(Paths.get("documents").toAbsolutePath());
        }

        return roots;
    }

    // ================= INITIALIZE SEARCH ENGINE =================

    private void initializeSearchEngine() throws IOException {

        DocumentLoader loader = new DocumentLoader();

        List<Path> roots = getSearchRoots();

        documents = new ConcurrentHashMap<>(
            loader.loadDocuments(roots)
        );

        processor = new TextProcessor();
        index = new InvertedIndex();
        snippetGenerator = new SnippetGenerator();
        phraseSearcher = new PhraseSearcher();
        stopWordsFilter = new StopWordsFilter();
        ranker = new TFIDFRanker();

        // Build initial index
        for (String documentName : documents.keySet()) {

            String content = documents.get(documentName);

            List<String> tokens = processor.tokenize(content);

            index.addDocument(documentName, tokens);
        }

        // Start automatic file monitoring
        DocumentWatcher watcher = new DocumentWatcher();

        Thread watcherThread = new Thread(() -> {

            try {

                watcher.watch(
                    roots,
                    documents,
                    processor,
                    index
                );

            } catch (IOException e) {

                System.out.println(
                    "Document watcher stopped: " + e.getMessage()
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
            }
        });

        watcherThread.setDaemon(true);
        watcherThread.start();
    }

    // ================= PERFORM SEARCH =================

    private void performSearch() {

        if (searching) {
            return;
        }

        String query = searchField.getText().trim();

        if (query.isEmpty()) {
            showMessage("Empty search",
                "Please enter a word or phrase to search.");
            return;
        }

        List<String> queryTokens = processor.tokenize(query);

        if (queryTokens.isEmpty()) {
            showMessage("Invalid search",
                "Please enter a valid search query.");
            return;
        }

        String selectedType =
            modeControl.getSelectedIndex() == 0
                ? "Normal Search" : "Phrase Search";

        List<String> snippetTokens = queryTokens;

        if ("Normal Search".equals(selectedType)) {

            snippetTokens = stopWordsFilter.removeStopWords(queryTokens);

            if (snippetTokens.isEmpty()) {
                showMessage("No searchable words",
                    "Your search contains only common words.");
                return;
            }
        }

        // Busy state
        searching = true;
        searchButton.setBusy(true);
        searchButton.setText("Searching\u2026");

        resultsSubtitle.setText("Searching your documents\u2026");

        resultsPanel.removeAll();
        resultsPanel.add(createMessageCard(
            "Please wait\u2026",
            "Finding the most relevant documents."));
        resultsPanel.revalidate();
        resultsPanel.repaint();

        // Background search
        List<String> finalSnippetTokens = snippetTokens;
        List<String> finalQueryTokens = queryTokens;

        SwingWorker<Map<String, Double>, Void> worker =
            new SwingWorker<>() {

            @Override
            protected Map<String, Double> doInBackground() {

                Map<String, Double> results = new HashMap<>();

                if ("Normal Search".equals(selectedType)) {

                    results = ranker.calculateScores(
                        finalSnippetTokens,
                        index,
                        documents.size()
                    );

                } else {

                    for (String documentName : documents.keySet()) {

                        String content = documents.get(documentName);

                        if (content != null &&
                            phraseSearcher.containsPhrase(
                                content,
                                finalQueryTokens
                            )) {

                            results.put(documentName, 1.0);
                        }
                    }
                }

                return results;
            }

            @Override
            protected void done() {

                try {

                    Map<String, Double> results = get();

                    addToHistory(query);

                    displayResults(
                        results,
                        finalSnippetTokens,
                        query,
                        "Phrase Search".equals(selectedType)
                    );

                } catch (Exception e) {

                    showMessage("Search error",
                        "Something went wrong while searching.");

                    e.printStackTrace();

                } finally {

                    searching = false;
                    searchButton.setBusy(false);
                    searchButton.setText("Search");
                }
            }
        };

        worker.execute();
    }

    // ================= SEARCH HISTORY =================

    private void addToHistory(String query) {

        history.removeIf(h -> h.equalsIgnoreCase(query));
        history.addFirst(query);

        // Keep only the latest 10 searches
        while (history.size() > 10) {
            history.removeLast();
        }

        refreshChips();
    }

    private void refreshChips() {

        chipsPanel.removeAll();

        if (!history.isEmpty()) {

            chipsPanel.add(label("Recent", Font.BOLD, 12,
                                 new Color(255, 255, 255, 170)));
            chipsPanel.add(Box.createHorizontalStrut(10));

            int shown = 0;

            for (String h : history) {

                if (shown++ >= 4) {
                    break;
                }

                String text = h.length() > 18 ? h.substring(0, 17) + "\u2026" : h;

                RoundedButton chip = new RoundedButton(
                    text,
                    new Color(255, 255, 255, 40),
                    new Color(255, 255, 255, 85),
                    Color.WHITE, 30);
                chip.setFont(font(Font.PLAIN, 12));
                chip.setBorder(new EmptyBorder(5, 13, 5, 13));
                chip.setToolTipText(h);
                chip.addActionListener(e -> {
                    searchField.setText(h);
                    performSearch();
                });

                chipsPanel.add(chip);
                chipsPanel.add(Box.createHorizontalStrut(8));
            }
        }

        chipsPanel.revalidate();
        chipsPanel.repaint();
    }

    // ================= DISPLAY RESULTS =================

    private void displayResults(
            Map<String, Double> results,
            List<String> snippetTokens,
            String query,
            boolean exactPhrase) {

        lastSearchWords = new ArrayList<>(snippetTokens);

        resultsPanel.removeAll();

        if (results.isEmpty()) {

            resultsSubtitle.setText("No matching documents found.");

            resultsPanel.add(createMessageCard(
                "No results found",
                "Try another keyword or phrase."));

        } else {

            int n = results.size();

            resultsSubtitle.setText(
                n + (n == 1 ? " document" : " documents")
                + " matched \u201C" + query + "\u201D");

            List<Map.Entry<String, Double>> rankedResults =
                new ArrayList<>(results.entrySet());

            rankedResults.sort(
                Map.Entry.comparingByValue(Comparator.reverseOrder()));

            double max = rankedResults.get(0).getValue();

            for (Map.Entry<String, Double> result : rankedResults) {

                String documentName = result.getKey();
                String content = documents.get(documentName);

                if (content == null) {
                    continue;
                }

                String snippet = "No snippet available.";

                for (String word : snippetTokens) {

                    snippet = snippetGenerator.generateSnippet(content, word);

                    if (!snippet.equals("No snippet available.")) {
                        break;
                    }
                }

                snippet = snippet.replaceAll("\\s+", " ").trim();

                double score = result.getValue();
                double fraction = max > 0 ? score / max : 1.0;

                resultsPanel.add(createResultCard(
                    documentName, score, fraction,
                    exactPhrase, snippet, snippetTokens));
                resultsPanel.add(Box.createVerticalStrut(12));
            }
        }

        resultsPanel.revalidate();
        resultsPanel.repaint();

        SwingUtilities.invokeLater(() ->
            resultsScroll.getVerticalScrollBar().setValue(0));
    }

    // ================= RESULT CARD =================

    private static String[] splitName(String documentName) {

        String file = documentName;
        String folder = "";

        try {
            Path p = Paths.get(documentName);
            if (p.getFileName() != null) file = p.getFileName().toString();
            if (p.getParent() != null) folder = p.getParent().toString();
        } catch (RuntimeException ignored) { }

        String pretty = file;
        if (pretty.toLowerCase().endsWith(".txt")) {
            pretty = pretty.substring(0, pretty.length() - 4);
        }
        pretty = pretty.replace('_', ' ');

        if (folder.length() > 64) {
            folder = "\u2026" + folder.substring(folder.length() - 63);
        }

        return new String[]{pretty, folder};
    }

    private JPanel createResultCard(
            String documentName,
            double score,
            double fraction,
            boolean exactPhrase,
            String snippet,
            List<String> searchWords) {

        String[] parts = splitName(documentName);

        RoundedPanel card = new RoundedPanel(20, Color.WHITE, LINE, 0);
        card.setFitHeight(true);
        card.setPad(16, 18);
        card.setLayout(new BorderLayout(0, 10));

        // ----- top row: icon, names, relevance -----
        RoundedPanel badge = new RoundedPanel(26, ACCENT_SOFT, null, 0);
        badge.setLayout(new GridBagLayout());
        badge.setPreferredSize(new Dimension(44, 44));
        badge.add(new Glyph(Glyph.DOC, ACCENT, 24));

        JPanel badgeWrap = new JPanel(new BorderLayout());
        badgeWrap.setOpaque(false);
        badgeWrap.add(badge, BorderLayout.NORTH);

        JPanel names = new JPanel(new GridLayout(0, 1, 0, 2));
        names.setOpaque(false);
        names.add(label(parts[0], Font.BOLD, 16, INK));
        if (!parts[1].isEmpty()) {
            names.add(label(parts[1], Font.PLAIN, 12, MUTED));
        }

        JPanel namesWrap = new JPanel(new GridBagLayout());
        namesWrap.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.weightx = 1;
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        namesWrap.add(names, gc);

        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setOpaque(false);

        if (exactPhrase) {

            JLabel exact = label("Exact phrase", Font.BOLD, 12, ACCENT);
            exact.setAlignmentX(Component.RIGHT_ALIGNMENT);
            right.add(Box.createVerticalStrut(6));
            right.add(exact);

        } else {

            JLabel pct = label(Math.round(fraction * 100) + "% match",
                               Font.BOLD, 12, ACCENT);
            pct.setAlignmentX(Component.RIGHT_ALIGNMENT);
            pct.setToolTipText(String.format("TF-IDF score: %.4f", score));

            RelevanceBar bar = new RelevanceBar(fraction);
            bar.setAlignmentX(Component.RIGHT_ALIGNMENT);

            right.add(pct);
            right.add(Box.createVerticalStrut(6));
            right.add(bar);
        }

        JPanel top = new JPanel(new BorderLayout(14, 0));
        top.setOpaque(false);
        top.add(badgeWrap, BorderLayout.WEST);
        top.add(namesWrap, BorderLayout.CENTER);
        top.add(right, BorderLayout.EAST);

        // ----- snippet with highlighted words -----
        JTextPane snippetArea = new JTextPane() {
            @Override
            public Dimension getPreferredSize() {
                int avail = resultsPanel.getWidth() - 36 - 8;
                if (avail < 240) avail = 600;
                setSize(avail, Short.MAX_VALUE);
                Dimension d = super.getPreferredSize();
                return new Dimension(avail, d.height);
            }
        };
        snippetArea.setFont(font(Font.PLAIN, 14));
        snippetArea.setEditable(false);
        snippetArea.setOpaque(false);
        snippetArea.setBorder(new EmptyBorder(0, 58, 0, 0));

        highlightSnippet(snippetArea, snippet, searchWords);

        // ----- bottom row: open button -----
        RoundedButton openButton = new RoundedButton(
            "Open document  \u2192",
            ACCENT_SOFT, new Color(224, 228, 255), ACCENT, 32);
        openButton.setFont(font(Font.BOLD, 12));
        openButton.setBorder(new EmptyBorder(8, 16, 8, 16));
        openButton.addActionListener(e -> openDocument(documentName));

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bottom.setOpaque(false);
        bottom.add(openButton);

        card.add(top, BorderLayout.NORTH);
        card.add(snippetArea, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);

        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openDocument(documentName);
            }
        });

        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }

    // ================= OPEN FULL DOCUMENT =================

    private void openDocument(String documentName) {

        String content = documents.get(documentName);

        if (content == null) {
            JOptionPane.showMessageDialog(
                this, "Document could not be found.",
                "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String[] parts = splitName(documentName);

        JFrame documentFrame = new JFrame(parts[0]);
        documentFrame.setSize(820, 680);
        documentFrame.setLocationRelativeTo(this);
        documentFrame.setLayout(new BorderLayout());

        // ----- header -----
        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setBackground(Color.WHITE);
        header.setBorder(new CompoundBorder(
            new MatteBorder(0, 0, 1, 0, LINE),
            new EmptyBorder(18, 28, 18, 28)));

        RoundedPanel badge = new RoundedPanel(26, ACCENT_SOFT, null, 0);
        badge.setLayout(new GridBagLayout());
        badge.setPreferredSize(new Dimension(44, 44));
        badge.add(new Glyph(Glyph.DOC, ACCENT, 24));

        JPanel badgeWrap = new JPanel(new BorderLayout());
        badgeWrap.setOpaque(false);
        badgeWrap.add(badge, BorderLayout.NORTH);

        JPanel names = new JPanel(new GridLayout(0, 1, 0, 3));
        names.setOpaque(false);
        names.add(label(parts[0], Font.BOLD, 21, INK));
        if (!parts[1].isEmpty()) {
            names.add(label(parts[1], Font.PLAIN, 12, MUTED));
        }

        header.add(badgeWrap, BorderLayout.WEST);
        header.add(names, BorderLayout.CENTER);

        // ----- text -----
        JTextPane area = new JTextPane();
        area.setCaret(new DefaultCaret() {
            @Override public void paint(Graphics g) { }
        });
        area.setEditable(false);
        area.setBackground(Color.WHITE);
        area.setBorder(new EmptyBorder(24, 32, 24, 32));

        StyledDocument doc = area.getStyledDocument();
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setFontFamily(attrs, FONT);
        StyleConstants.setFontSize(attrs, 16);
        StyleConstants.setForeground(attrs, INK);
        StyleConstants.setLineSpacing(attrs, 0.35f);
        StyleConstants.setSpaceBelow(attrs, 6f);

        int matches = 0;
        int firstMatch = -1;

        try {
            doc.insertString(0, content, attrs);
            doc.setParagraphAttributes(0, doc.getLength(), attrs, false);

            Highlighter hl = area.getHighlighter();
            Highlighter.HighlightPainter painter =
                new DefaultHighlighter.DefaultHighlightPainter(
                    new Color(255, 226, 120));

            String lower = content.toLowerCase();

            outer:
            for (String w : lastSearchWords) {

                if (w.isEmpty()) continue;

                String word = w.toLowerCase();
                int pos = 0;

                while ((pos = lower.indexOf(word, pos)) != -1) {

                    if (pos + word.length() <= doc.getLength()) {
                        hl.addHighlight(pos, pos + word.length(), painter);
                        matches++;
                        if (firstMatch == -1 || pos < firstMatch) firstMatch = pos;
                    }

                    pos += word.length();

                    if (matches > 3000) break outer;
                }
            }
        } catch (BadLocationException e) {
            e.printStackTrace();
        }

        area.setCaretPosition(Math.max(firstMatch, 0));

        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(null);
        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setUI(new ModernScrollBarUI());
        bar.setPreferredSize(new Dimension(12, 0));
        bar.setUnitIncrement(18);
        bar.setBackground(Color.WHITE);

        // ----- footer -----
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(BACKGROUND);
        footer.setBorder(new CompoundBorder(
            new MatteBorder(1, 0, 0, 0, LINE),
            new EmptyBorder(8, 28, 10, 28)));
        footer.add(label(
            matches > 0
                ? matches + " highlighted match" + (matches == 1 ? "" : "es")
                : "No search terms to highlight",
            Font.PLAIN, 12, MUTED), BorderLayout.WEST);

        documentFrame.add(header, BorderLayout.NORTH);
        documentFrame.add(scroll, BorderLayout.CENTER);
        documentFrame.add(footer, BorderLayout.SOUTH);

        documentFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        documentFrame.setVisible(true);
    }

    // ================= HIGHLIGHT SEARCH WORDS =================

    private void highlightSnippet(
            JTextPane textPane,
            String snippet,
            List<String> searchWords) {

        StyledDocument doc = textPane.getStyledDocument();

        Style normalStyle = textPane.addStyle("Normal", null);
        StyleConstants.setFontFamily(normalStyle, FONT);
        StyleConstants.setForeground(normalStyle, new Color(70, 80, 100));
        StyleConstants.setFontSize(normalStyle, 14);

        Style highlightStyle = textPane.addStyle("Highlight", null);
        StyleConstants.setFontFamily(highlightStyle, FONT);
        StyleConstants.setFontSize(highlightStyle, 14);
        StyleConstants.setForeground(highlightStyle, ACCENT_DARK);
        StyleConstants.setBold(highlightStyle, true);
        StyleConstants.setBackground(highlightStyle, new Color(224, 231, 255));

        SimpleAttributeSet spacing = new SimpleAttributeSet();
        StyleConstants.setLineSpacing(spacing, 0.25f);

        String lowerSnippet = snippet.toLowerCase();

        int position = 0;

        try {

            while (position < snippet.length()) {

                int nextMatch = -1;
                int matchLength = 0;

                for (String word : searchWords) {

                    if (word.isEmpty()) {
                        continue;
                    }

                    int found = lowerSnippet.indexOf(
                        word.toLowerCase(), position);

                    if (found != -1 &&
                        (nextMatch == -1 || found < nextMatch)) {

                        nextMatch = found;
                        matchLength = word.length();
                    }
                }

                if (nextMatch == -1) {

                    doc.insertString(doc.getLength(),
                        snippet.substring(position), normalStyle);

                    break;
                }

                if (nextMatch > position) {

                    doc.insertString(doc.getLength(),
                        snippet.substring(position, nextMatch), normalStyle);
                }

                doc.insertString(doc.getLength(),
                    snippet.substring(nextMatch, nextMatch + matchLength),
                    highlightStyle);

                position = nextMatch + matchLength;
            }

            doc.setParagraphAttributes(0, doc.getLength(), spacing, false);

        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }

    // ================= MESSAGE CARD =================

    private JPanel createMessageCard(String message, String description) {

        RoundedPanel card = new RoundedPanel(20, Color.WHITE, LINE, 0);
        card.setFitHeight(true);
        card.setPad(34, 20);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        RoundedPanel badge = new RoundedPanel(64, ACCENT_SOFT, null, 0);
        badge.setLayout(new GridBagLayout());
        badge.setPreferredSize(new Dimension(64, 64));
        badge.setMaximumSize(new Dimension(64, 64));
        badge.add(new Glyph(Glyph.SEARCH, ACCENT, 28));
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel messageLabel = label(message, Font.BOLD, 18, INK);
        messageLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel descriptionLabel = label(description, Font.PLAIN, 13, MUTED);
        descriptionLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        card.add(badge);
        card.add(Box.createVerticalStrut(16));
        card.add(messageLabel);
        card.add(Box.createVerticalStrut(6));
        card.add(descriptionLabel);

        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        return card;
    }

    // ================= SHOW MESSAGE =================

    private void showMessage(String title, String message) {

        resultsPanel.removeAll();

        resultsSubtitle.setText(title);

        resultsPanel.add(createMessageCard(title, message));

        resultsPanel.revalidate();
        resultsPanel.repaint();
    }

    // ================= CUSTOM COMPONENTS =================

    /** Column of cards that always matches the width of the scroll pane. */
    static class ScrollableColumn extends JPanel implements Scrollable {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(r.height - 40, 40); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** Header with a diagonal gradient and soft decorative circles. */
    static class GradientPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, new Color(49, 46, 129),
                                          w, h, new Color(99, 102, 241)));
            g2.fillRect(0, 0, w, h);
            g2.setColor(new Color(255, 255, 255, 18));
            g2.fill(new Ellipse2D.Float(w - 240, -130, 340, 340));
            g2.setColor(new Color(255, 255, 255, 12));
            g2.fill(new Ellipse2D.Float(w - 420, 50, 220, 220));
            g2.dispose();
        }
    }

    /** Rounded panel with optional border line and soft shadow. */
    static class RoundedPanel extends JPanel {
        private final int arc, shadow;
        private final Color fill, line;
        private boolean fitHeight = false;

        RoundedPanel(int arc, Color fill, Color line, int shadow) {
            this.arc = arc; this.fill = fill; this.line = line; this.shadow = shadow;
            setOpaque(false);
        }

        void setPad(int vertical, int horizontal) {
            setBorder(new EmptyBorder(shadow + vertical, shadow + horizontal,
                                      shadow + vertical, shadow + horizontal));
        }

        void setFitHeight(boolean b) { fitHeight = b; }

        @Override
        public Dimension getMaximumSize() {
            return fitHeight
                ? new Dimension(MAXW, getPreferredSize().height)
                : super.getMaximumSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            for (int k = 1; k <= shadow - 2; k++) {
                g2.setColor(new Color(20, 24, 60, 7));
                g2.fill(new RoundRectangle2D.Float(
                    shadow - k, shadow - k + 2,
                    w - 2 * shadow + 2 * k, h - 2 * shadow + 2 * k,
                    arc + 2 * k, arc + 2 * k));
            }

            RoundRectangle2D.Float body = new RoundRectangle2D.Float(
                shadow + 0.5f, shadow + 0.5f,
                w - 2 * shadow - 1, h - 2 * shadow - 1, arc, arc);
            g2.setColor(fill);
            g2.fill(body);
            if (line != null) {
                g2.setColor(line);
                g2.draw(body);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Flat rounded button with hover / pressed / busy states. */
    static class RoundedButton extends JButton {
        private final Color base, hover;
        private final int arc;
        private boolean busy = false;

        RoundedButton(String text, Color base, Color hover, Color textColor, int arc) {
            super(text);
            this.base = base; this.hover = hover; this.arc = arc;
            setForeground(textColor);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 18, 8, 18));
        }

        void setBusy(boolean b) { busy = b; repaint(); }

        private static Color blend(Color a, Color b, double t) {
            return new Color(
                (int) (a.getRed() * (1 - t) + b.getRed() * t),
                (int) (a.getGreen() * (1 - t) + b.getGreen() * t),
                (int) (a.getBlue() * (1 - t) + b.getBlue() * t),
                a.getAlpha());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = busy ? blend(base, Color.WHITE, 0.35)
                    : getModel().isPressed() ? hover
                    : getModel().isRollover() ? hover : base;
            g2.setColor(c);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), arc, arc));
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Two-option pill toggle used for the search mode. */
    static class SegmentedControl extends JPanel {
        private final String[] labels;
        private int selected = 0;
        private Runnable onChange;
        private final Font segFont = font(Font.BOLD, 13);

        SegmentedControl(String... labels) {
            this.labels = labels;
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    int segW = (getWidth() - 8) / SegmentedControl.this.labels.length;
                    int idx = Math.max(0, Math.min(
                        SegmentedControl.this.labels.length - 1, (e.getX() - 4) / Math.max(segW, 1)));
                    if (idx != selected) {
                        selected = idx;
                        repaint();
                        if (onChange != null) onChange.run();
                    }
                }
            });
        }

        void setOnChange(Runnable r) { onChange = r; }
        int getSelectedIndex() { return selected; }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(segFont);
            int widest = 0;
            for (String l : labels) widest = Math.max(widest, fm.stringWidth(l));
            return new Dimension((widest + 40) * labels.length + 8, 38);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();

            g2.setColor(new Color(255, 255, 255, 38));
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));

            int segW = (w - 8) / labels.length;
            g2.setFont(segFont);
            FontMetrics fm = g2.getFontMetrics();

            for (int i = 0; i < labels.length; i++) {
                int x = 4 + i * segW;
                if (i == selected) {
                    g2.setColor(Color.WHITE);
                    g2.fill(new RoundRectangle2D.Float(x, 4, segW, h - 8, h - 8, h - 8));
                    g2.setColor(ACCENT);
                } else {
                    g2.setColor(new Color(255, 255, 255, 225));
                }
                int tx = x + (segW - fm.stringWidth(labels[i])) / 2;
                int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(labels[i], tx, ty);
            }
            g2.dispose();
        }
    }

    /** Text field that shows grey hint text while empty. */
    static class HintField extends JTextField {
        private String hint;

        HintField(String hint) { this.hint = hint; }

        void setHint(String h) { hint = h; repaint(); }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(new Color(155, 162, 180));
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                Insets in = getInsets();
                g2.drawString(hint, in.left,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    /** Small line icons drawn with Java2D (no image files needed). */
    static class Glyph extends JComponent {
        static final int SEARCH = 0, DOC = 1;
        private final int kind, size;
        private final Color color;

        Glyph(int kind, Color color, int size) {
            this.kind = kind; this.color = color; this.size = size;
            setPreferredSize(new Dimension(size, size));
            setMinimumSize(new Dimension(size, size));
            setMaximumSize(new Dimension(size, size));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float s = size;
            g2.setColor(color);
            g2.setStroke(new BasicStroke(s / 10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            if (kind == SEARCH) {
                g2.draw(new Ellipse2D.Float(0.14f * s, 0.14f * s, 0.55f * s, 0.55f * s));
                g2.drawLine((int) (0.63f * s), (int) (0.63f * s), (int) (0.88f * s), (int) (0.88f * s));
            } else {
                Path2D.Float page = new Path2D.Float();
                page.moveTo(0.24f * s, 0.10f * s);
                page.lineTo(0.60f * s, 0.10f * s);
                page.lineTo(0.80f * s, 0.30f * s);
                page.lineTo(0.80f * s, 0.90f * s);
                page.lineTo(0.24f * s, 0.90f * s);
                page.closePath();
                g2.draw(page);
                Path2D.Float fold = new Path2D.Float();
                fold.moveTo(0.60f * s, 0.10f * s);
                fold.lineTo(0.60f * s, 0.30f * s);
                fold.lineTo(0.80f * s, 0.30f * s);
                g2.draw(fold);
                g2.drawLine((int) (0.36f * s), (int) (0.52f * s), (int) (0.68f * s), (int) (0.52f * s));
                g2.drawLine((int) (0.36f * s), (int) (0.68f * s), (int) (0.68f * s), (int) (0.68f * s));
            }
            g2.dispose();
        }
    }

    /** Thin bar showing a result's relevance compared with the best match. */
    static class RelevanceBar extends JComponent {
        private final double fraction;

        RelevanceBar(double fraction) {
            this.fraction = Math.max(0.04, Math.min(1.0, fraction));
            setPreferredSize(new Dimension(110, 6));
            setMaximumSize(new Dimension(110, 6));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setColor(new Color(229, 232, 246));
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
            g2.setPaint(new GradientPaint(0, 0, new Color(99, 102, 241),
                                          w, 0, new Color(139, 92, 246)));
            g2.fill(new RoundRectangle2D.Float(0, 0, (float) (w * fraction), h, h, h));
            g2.dispose();
        }
    }

    /** Slim rounded scrollbar without arrow buttons. */
    static class ModernScrollBarUI extends javax.swing.plaf.basic.BasicScrollBarUI {

        private JButton zeroButton() {
            JButton b = new JButton();
            Dimension d = new Dimension(0, 0);
            b.setPreferredSize(d); b.setMinimumSize(d); b.setMaximumSize(d);
            return b;
        }

        @Override protected JButton createDecreaseButton(int o) { return zeroButton(); }
        @Override protected JButton createIncreaseButton(int o) { return zeroButton(); }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isThumbRollover() || isDragging
                ? new Color(170, 178, 200) : new Color(200, 206, 222));
            g2.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 2, r.width - 4, r.height - 4,
                                               r.width - 4, r.width - 4));
            g2.dispose();
        }
    }

    // ================= MAIN =================

    public static void main(String[] args) {

        // crisper text
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");

        try {
            UIManager.setLookAndFeel(
                UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) { }

        SwingUtilities.invokeLater(() -> {

            try {

                new SearchEngineGUI();

            } catch (IOException e) {

                JOptionPane.showMessageDialog(
                    null,
                    "Could not load documents folder:\n" + e.getMessage(),
                    "Startup Error",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}
