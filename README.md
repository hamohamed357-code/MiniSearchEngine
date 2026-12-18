# Mini Search Engine

A desktop and CLI full-text search engine in Java featuring an inverted index, TF-IDF relevance ranking, stop-word filtering, exact phrase search, contextual snippet highlighting, and live filesystem monitoring.

![Mini Search Engine GUI](screenshots/search-gui.png)

## Overview

`MiniSearchEngine` indexes local `.txt` documents in memory using an inverted index (`word -> {document -> frequency}`) and serves two query modes:

1. **Normal Search (Keywords):** Tokenizes queries, removes common stop words, scores matching documents using TF-IDF (`termFrequency * idf`), and returns ranked results with contextual snippets and highlighted search terms.
2. **Exact Phrase Search:** Scans tokenized document sequences (`PhraseSearcher`) to match exact multi-word phrases in order.

A background daemon thread (`DocumentWatcher`) uses Java NIO `WatchService` to detect newly created, modified, or deleted `.txt` files and update the index automatically without restarting the application.

## Key Features

- **Text Tokenization & Normalization (`TextProcessor`):** Lowercases text, strips punctuation (`[^a-z0-9\s]`), and splits into normalized word tokens.
- **Stop-Word Filtering (`StopWordsFilter`):** Filters common English stop words during keyword searches while retaining all tokens for exact phrase matching.
- **Thread-Safe Inverted Index (`InvertedIndex`):** Synchronized `Map<String, Map<String, Integer>>` supporting incremental document addition, removal, and updates.
- **TF-IDF Relevance Ranking (`TFIDFRanker`):** Computes smoothed IDF `log((totalDocuments + 1) / (documentFrequency + 1)) + 1` multiplied by term frequency and summed across query tokens.
- **Exact Phrase Matching (`PhraseSearcher`):** Sliding-window token sequence matching over normalized document tokens.
- **Snippet Generation & Term Highlighting (`SnippetGenerator` + `SearchEngineGUI`):** Extracts surrounding context around matched terms and highlights keywords in results and document previews.
- **Live Document Monitoring (`DocumentWatcher`):** Watches root directories recursively using `java.nio.file.WatchService`, automatically skipping system/build directories (`node_modules`, `.git`, `target`, `build`, `venv`, etc.) and files larger than 5 MB.
- **Interactive Java Swing UI (`SearchEngineGUI`):** Background `SwingWorker` search execution, mode toggle (`Keywords` / `Exact phrase`), recent search history chips (up to 10 queries), relevance bars, and full document viewer.
- **Console Mode (`Main`):** Interactive CLI search loop over the `documents/` directory.

## Technology Stack

- **Language:** Java (JDK 21+ recommended; compiles and runs cleanly on JDK 21 and JDK 22)
- **GUI:** Java Swing (`JFrame`, `SwingWorker`, custom 2D rounded panels and scrollbars)
- **File I/O & Monitoring:** Java NIO (`Files.walkFileTree`, `WatchService`)
- **Concurrency:** `ConcurrentHashMap`, synchronized `InvertedIndex`, daemon watcher thread, `SwingWorker`
- **External Dependencies:** None (uses the standard JDK only)

## Architecture

```text
MiniSearchEngine/
├── Main.java                 # CLI entry point (indexes ./documents and runs console search loop)
├── SearchEngineGUI.java      # Swing GUI entry point (background search, history, snippets, preview)
├── DocumentLoader.java       # Recursive .txt loader (5 MB cap, skips system/build directories)
├── DocumentWatcher.java      # WatchService daemon updating index on create/modify/delete
├── TextProcessor.java        # Lowercasing, punctuation stripping, whitespace tokenization
├── StopWordsFilter.java      # Common stop-word removal for keyword queries
├── InvertedIndex.java        # Synchronized term -> document -> frequency index
├── TFIDFRanker.java          # Smoothed TF-IDF scoring across query terms
├── PhraseSearcher.java       # Contiguous token-sequence matcher for exact phrases
├── SnippetGenerator.java       # Extracts preview snippet around matched keywords
├── documents/                # 12 sample .txt documents for testing and demonstration
└── screenshots/              # Captured GUI screenshot
```

## Prerequisites

- **Java Development Kit (JDK) 21 or newer** (`javac` and `java` on `PATH`)

## Installation and Usage

### 1. Compile

From the repository root:

```bash
mkdir out
javac -d out *.java
```

### 2. Run the Swing GUI

By default, `SearchEngineGUI` indexes your home directory and the local `documents/` folder. To scope indexing strictly to the bundled `documents/` corpus (faster startup for demoing):

```bash
java -Dsearch.roots=documents -cp out SearchEngineGUI
```

Or to scan custom directories:

```bash
# Windows (semicolon-separated)
java -Dsearch.roots="C:\path\to\docs;documents" -cp out SearchEngineGUI

# Linux / macOS (colon-separated)
java -Dsearch.roots="/path/to/docs:documents" -cp out SearchEngineGUI
```

### 3. Run the CLI Interface

```bash
java -cp out Main
```

## Sample Search Examples

Using the bundled 12-document corpus in `documents/`:

| Mode | Example Query | Expected Behavior |
| --- | --- | --- |
| **Keywords (TF-IDF)** | `artificial intelligence neural` | Ranks `Artificial_Intelligence.txt` highest based on term frequency and IDF weighting. |
| **Keywords (TF-IDF)** | `encryption network security` | Surfaces `Cybersecurity.txt` and `Computer_Networks.txt` with highlighted keyword snippets. |
| **Exact Phrase** | `renewable energy` | Matches documents containing the exact consecutive token sequence `renewable` followed by `energy`. |
| **Stop-word Handling** | `the and of` | Prompts that the query contains only common words when using Keyword mode. |
