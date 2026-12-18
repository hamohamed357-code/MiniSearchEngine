# Mini Search Engine (Java)

A Java-based desktop search engine that indexes local text documents and allows users to search through them efficiently. The project demonstrates fundamental concepts of information retrieval, data structures, text processing, file handling, and multithreading through a graphical user interface.

## Features

- **Document Loading:** Reads `.txt` files from a local documents folder.
- **Text Tokenization:** Converts text into searchable words by removing punctuation and normalizing text.
- **Inverted Index:** Maps each word to the documents containing it and tracks word frequency.
- **Multi-Keyword Search:** Searches documents using multiple keywords.
- **TF-IDF Ranking:** Ranks search results based on keyword relevance.
- **Phrase Search:** Finds documents containing an exact phrase.
- **Stop Words Filtering:** Removes common words from normal search queries.
- **Search Snippets:** Displays relevant text around matching keywords.
- **Keyword Highlighting:** Highlights matching search terms in result snippets.
- **Open Document:** Allows users to open and read the full content of a document.
- **Search History:** Keeps track of the latest 10 searches during the current application session.
- **Automatic File Monitoring:** Detects newly created, modified, and deleted documents while the application is running.
- **Graphical User Interface:** Provides an interactive desktop interface built with Java Swing.
- **Background Search Processing:** Uses SwingWorker to perform searches without freezing the GUI.

## Technologies Used

- Java (JDK 21)
- Java Swing (GUI Development)
- Java Collections Framework
- Java NIO (File Handling and WatchService)
- Multithreading and Concurrency
- TF-IDF Information Retrieval
- Visual Studio Code

## Project Structure

```text
MiniSearchEngine/
├── Main.java
├── DocumentLoader.java
├── TextProcessor.java
├── InvertedIndex.java
├── SnippetGenerator.java
├── PhraseSearcher.java
├── StopWordsFilter.java
├── TFIDFRanker.java
├── DocumentWatcher.java
├── SearchEngineGUI.java
├── README.md
└── documents/
    ├── Artificial_Intelligence.txt
    ├── Space_Exploration.txt
    ├── Renewable_Energy.txt
    ├── Electric_Vehicles.txt
    ├── Robotics_and_Automation.txt
    ├── Cybersecurity.txt
    ├── Ocean_Conservation.txt
    ├── Computer_Networks.txt
    ├── Healthy_Sleep.txt
    ├── The_History_of_The_Internet.txt
    ├── Data_Structures.txt
    └── Volcanoes.txt
```

## How to Run

1. Install Java JDK 21 or later.
2. Clone or download this repository.
3. Open the project folder in Visual Studio Code.
4. Make sure the `documents` folder contains the text files.
5. Run `SearchEngineGUI.java` to launch the graphical application.
6. Enter a search query and select the desired search mode.
7. Browse the results and open documents directly from the interface.

## Search Modes

### 1. Normal Search

- Searches for one or more keywords.
- Filters common stop words.
- Uses TF-IDF to calculate document relevance.
- Displays ranked search results with relevant snippets.

### 2. Phrase Search

- Searches for an exact sequence of words.
- Returns documents containing the requested phrase.

## Graphical User Interface

The application provides an interactive desktop interface with:

- Search input and search mode selection.
- Search history dropdown.
- Ranked search results.
- Highlighted matching keywords.
- Document preview through the Open Document button.
- Loading feedback during search operations.

## Automatic Document Monitoring

The application monitors the `documents` folder while running.

- Creating a new `.txt` file automatically adds it to the index.
- Modifying an existing file updates its indexed content.
- Deleting a file removes it from the index.

This allows the search engine to keep its index synchronized with changes in the local document collection.

## Sample Documents

The project includes 12 text documents covering different topics, including:

- Artificial Intelligence
- Space Exploration
- Renewable Energy
- Electric Vehicles
- Robotics and Automation
- Cybersecurity
- Ocean Conservation
- Computer Networks
- Healthy Sleep
- Internet History
- Data Structures
- Volcanoes

These documents provide a varied dataset for testing keyword searches and phrase matching.

## Future Improvements

- Persistent search history.
- Search suggestions and autocomplete.
- Support for additional document formats.
- More advanced ranking algorithms.
- Improved file monitoring and error handling.
