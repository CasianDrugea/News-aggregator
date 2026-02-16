import java.io.*;
import java.util.*;

public class OutputWriter {

    // scriu toate articolele unice in fisierul global
    public static void writeAllArticles() throws IOException {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter("all_articles.txt"))) {
            for (Article a : SharedContext.uniqueArticles) {
                bw.write(a.uuid + " " + a.published);
                bw.newLine();
            }
        }
    }

    // generez si scriu raportul statistic
    public static void writeReports() throws IOException {
        long duplicateCount = SharedContext.rawArticlesList.size() - SharedContext.uniqueArticles.size();
        long uniqueCount = SharedContext.uniqueArticles.size();

        // determin autorul cu cele mai multe articole
        Map<String, Long> authorCounts = new HashMap<>();
        for (Article a : SharedContext.uniqueArticles) {
            if (a.author != null) {
                if (authorCounts.containsKey(a.author)) {
                    long oldVal = authorCounts.get(a.author);
                    authorCounts.put(a.author, oldVal + 1);
                } else {
                    authorCounts.put(a.author, 1L);
                }
            }
        }

        Map.Entry<String, Long> bestAuthEntry = null;
        for (Map.Entry<String, Long> entry : authorCounts.entrySet()) {
            if (bestAuthEntry == null) {
                bestAuthEntry = entry;
            } else {
                if (entry.getValue() > bestAuthEntry.getValue()) {
                    bestAuthEntry = entry;
                } else if (entry.getValue().equals(bestAuthEntry.getValue())) {
                    if (entry.getKey().compareTo(bestAuthEntry.getKey()) < 0) {
                        bestAuthEntry = entry;
                    }
                }
            }
        }

        // determin limba cea mai frecventa
        Map<String, Long> langCounts = new HashMap<>();
        for (Article a : SharedContext.uniqueArticles) {
            if (SharedContext.targetLanguages.contains(a.language)) {
                if (langCounts.containsKey(a.language)) {
                    long oldVal = langCounts.get(a.language);
                    langCounts.put(a.language, oldVal + 1);
                } else {
                    langCounts.put(a.language, 1L);
                }
            }
        }

        Map.Entry<String, Long> topLangEntry = null;
        for (Map.Entry<String, Long> entry : langCounts.entrySet()) {
            if (topLangEntry == null) {
                topLangEntry = entry;
            } else {
                if (entry.getValue() > topLangEntry.getValue()) {
                    topLangEntry = entry;
                } else if (entry.getValue().equals(topLangEntry.getValue())) {
                    if (entry.getKey().compareTo(topLangEntry.getKey()) < 0) {
                        topLangEntry = entry;
                    }
                }
            }
        }

        // determin categoria cu cele mai multe articole
        Map<String, Long> catCounts = new HashMap<>();
        for (Article a : SharedContext.uniqueArticles) {
            if (a.categories == null) {
                continue;
            }

            // folosesc un set ca sa nu numar aceeasi categorie de multipe ori
            Set<String> distinctCategoriesInArticle = new HashSet<>();
            for (String cat : a.categories) {
                distinctCategoriesInArticle.add(cat);
            }

            for (String c : distinctCategoriesInArticle) {
                if (SharedContext.targetCategories.contains(c)) {
                    if (catCounts.containsKey(c)) {
                        long oldVal = catCounts.get(c);
                        catCounts.put(c, oldVal + 1);
                    } else {
                        catCounts.put(c, 1L);
                    }
                }
            }
        }

        Map.Entry<String, Long> topCatEntry = null;
        for (Map.Entry<String, Long> entry : catCounts.entrySet()) {
            if (topCatEntry == null) {
                topCatEntry = entry;
            } else {
                if (entry.getValue() > topCatEntry.getValue()) {
                    topCatEntry = entry;
                } else if (entry.getValue().equals(topCatEntry.getValue())) {
                    if (entry.getKey().compareTo(topCatEntry.getKey()) < 0) {
                        topCatEntry = entry;
                    }
                }
            }
        }

        // determin cel mai recent articol si keyword-ul cel mai frecvent
        Article mostRecent = null;
        if (!SharedContext.uniqueArticles.isEmpty()) {
            mostRecent = SharedContext.uniqueArticles.get(0);
        }

        Map.Entry<String, Integer> topKwEntry = null;
        for (Map.Entry<String, Integer> e : SharedContext.keywordCounts.entrySet()) {
            if (topKwEntry == null) {
                topKwEntry = e;
                continue;
            }
            if (e.getValue() > topKwEntry.getValue()) {
                topKwEntry = e;
            } else if (e.getValue().equals(topKwEntry.getValue())) {
                if (e.getKey().compareTo(topKwEntry.getKey()) < 0) {
                    topKwEntry = e;
                }
            }
        }

        // scriu rezultatele calculate in fisier
        try (BufferedWriter bw = new BufferedWriter(new FileWriter("reports.txt"))) {
            bw.write("duplicates_found - " + duplicateCount);
            bw.newLine();
            bw.write("unique_articles - " + uniqueCount);
            bw.newLine();

            if (bestAuthEntry != null) {
                bw.write("best_author - " + bestAuthEntry.getKey() + " " + bestAuthEntry.getValue());
                bw.newLine();
            }
            if (topLangEntry != null) {
                bw.write("top_language - " + topLangEntry.getKey() + " " + topLangEntry.getValue());
                bw.newLine();
            }
            if (topCatEntry != null) {
                String normCat = SharedContext.categoryNormalizationCache.get(topCatEntry.getKey());
                bw.write("top_category - " + normCat + " " + topCatEntry.getValue());
                bw.newLine();
            }
            if (mostRecent != null) {
                bw.write("most_recent_article - " + mostRecent.published + " " + mostRecent.url);
                bw.newLine();
            }
            if (topKwEntry != null) {
                bw.write("top_keyword_en - " + topKwEntry.getKey() + " " + topKwEntry.getValue());
                bw.newLine();
            }
        }
    }

    // scriu lista cuvintelor cheie sortate
    public static void writeKeywords() throws IOException {
        List<Map.Entry<String, Integer>> sortedKw = new ArrayList<>(SharedContext.keywordCounts.entrySet());

        // sortez cuvintele descrescator dupa numar si alfabetic
        Collections.sort(sortedKw, new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                int valCmp = b.getValue().compareTo(a.getValue());
                if (valCmp != 0) {
                    return valCmp;
                }
                return a.getKey().compareTo(b.getKey());
            }
        });

        try (BufferedWriter bw = new BufferedWriter(new FileWriter("keywords_count.txt"))) {
            for (Map.Entry<String, Integer> e : sortedKw) {
                bw.write(e.getKey() + " " + e.getValue());
                bw.newLine();
            }
        }
    }

    // agregez si scriu articolele pentru o anumita categorie
    public static void writeCategoryFileAggregated(String category) {
        String key = SharedContext.categoryNormalizationCache.get(category);
        List<String> finalUuids = new ArrayList<>();

        // adun rezultatele partiale de la toate thread-urile
        for (int i = 0; i < SharedContext.P; i++) {
            List<String> part = SharedContext.partialCategoryMaps.get(i).get(key);
            if (part != null) {
                finalUuids.addAll(part);
            }
        }

        if (finalUuids.isEmpty()) {
            return;
        }
        
        // sortez si scriu in fisierul categoriei
        Collections.sort(finalUuids);

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(key + ".txt"))) {
            for (String uuid : finalUuids) {
                bw.write(uuid);
                bw.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // agregez si scriu articolele pentru o anumita limba
    public static void writeLanguageFileAggregated(String language) {
        List<String> finalUuids = new ArrayList<>();

        // adun rezultatele partiale de la toate thread-urile
        for (int i = 0; i < SharedContext.P; i++) {
            List<String> part = SharedContext.partialLanguageMaps.get(i).get(language);
            if (part != null) {
                finalUuids.addAll(part);
            }
        }

        if (finalUuids.isEmpty()) {
            return;
        }
        
        // sortez si scriu in fisierul corespunzator
        Collections.sort(finalUuids);

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(language + ".txt"))) {
            for (String uuid : finalUuids) {
                bw.write(uuid);
                bw.newLine();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}