import com.fasterxml.jackson.core.type.TypeReference;
import java.io.File;
import java.util.*;

public class NewsWorker implements Runnable {
    int id;

    public NewsWorker(int id) {
        this.id = id;
    }

    @Override
    public void run() {
        try {
            // citesc articolele și le stochez în bufferul local
            readArticlesPhase();
            SharedContext.barrier.await();

            // concatenez toate articolele raw într-un array global
            mergeRawArticlesPhase();
            SharedContext.barrier.await();

            // numar aparitiile UUID și Title
            countAppearancesPhase();
            SharedContext.barrier.await();

            // filtrez duplicatele
            filterDuplicatesPhase();
            SharedContext.barrier.await();

            // pun articolele unice intr-un array global
            mergeUniqueArticlesPhase();
            SharedContext.barrier.await();

            // procesez pe baza de metadata și keywords
            processMetadataAndKeywordsPhase();
            SharedContext.barrier.await();

            // sortez articolele finale
            sortArticlesPhase();
            SharedContext.barrier.await();

            // scriu in fisierele de output
            writeOutputFilesPhase();
            SharedContext.barrier.await();

        } catch (Throwable e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    // citesc fisierele JSON
    private void readArticlesPhase() throws Exception {
        List<Article> myRawBuffer = SharedContext.partialRawArticles.get(id);
        while (true) {
            // iau urmatorul index de fisier in mod atomic
            int idx = SharedContext.fileIndex.getAndIncrement();
            if (idx >= SharedContext.inputFiles.size()) break;
            
            // citesc si parsez fisierul curent
            File f = new File(SharedContext.inputFiles.get(idx));
            List<Article> articlesFromFile = SharedContext.mapper.readValue(f, new TypeReference<List<Article>>() {});
            
            // adaug articolele gasite in buffer-ul
            if (articlesFromFile != null) {
                myRawBuffer.addAll(articlesFromFile);
            }
        }
    }

    // copiez articolele citite in array-ul global
    private void mergeRawArticlesPhase() throws Exception {
        // doar thread-ul 0 aloca memoria globala necesara
        if (id == 0) {
            int length = 0;
            for (int i = 0; i < SharedContext.P; i++) {
                SharedContext.offsets[i] = length;
                length += SharedContext.partialRawArticles.get(i).size();
            }
            SharedContext.globalRawArray = new Article[length];
        }
        SharedContext.barrier.await();

        // copiez in array-ul global la offset-ul calculat
        int myStartIdx = SharedContext.offsets[id];
        List<Article> myPart = SharedContext.partialRawArticles.get(id);
        for (int i = 0; i < myPart.size(); i++) {
            SharedContext.globalRawArray[myStartIdx + i] = myPart.get(i);
        }
        SharedContext.partialRawArticles.set(id, null);
        SharedContext.barrier.await();

        // pregatesc lista globala pentru etapa urmatoare
        if (id == 0) {
            SharedContext.rawArticlesList = Arrays.asList(SharedContext.globalRawArray);
            SharedContext.processIndex.set(0);
        }
    }

    // numar aparitiile fiecarui articol
    private void countAppearancesPhase() {
        Map<String, Integer> localUuidCounts = new HashMap<>();
        Map<String, Integer> localTitleCounts = new HashMap<>();

        while (true) {
            // iau un batch de articole pentru procesare
            int start = SharedContext.processIndex.getAndAdd(SharedContext.BATCH_SIZE);
            if (start >= SharedContext.rawArticlesList.size())
                break;
            int end = Math.min(start + SharedContext.BATCH_SIZE, SharedContext.rawArticlesList.size());

            // numar aparitiile local
            for (int i = start; i < end; i++) {
                Article a = SharedContext.rawArticlesList.get(i);
                localUuidCounts.merge(a.uuid, 1, Integer::sum);
                localTitleCounts.merge(a.title, 1, Integer::sum);
            }
        }

        // unesc numaratorile locale cu cele globale in mod sincronizat
        synchronized (SharedContext.uuidCounts) {
            for (Map.Entry<String, Integer> e : localUuidCounts.entrySet()) {
                SharedContext.uuidCounts.merge(e.getKey(), e.getValue(), Integer::sum);
            }
        }
        synchronized (SharedContext.titleCounts) {
            for (Map.Entry<String, Integer> e : localTitleCounts.entrySet()) {
                SharedContext.titleCounts.merge(e.getKey(), e.getValue(), Integer::sum);
            }
        }
    }

    // pastrez doar articolele care apar o singura data
    private void filterDuplicatesPhase() throws Exception {
        if (id == 0)
            SharedContext.processIndex.set(0);
        SharedContext.barrier.await();

        List<Article> myUniqueBuffer = SharedContext.partialUniqueArticles.get(id);
        while (true) {
            // procesez batch-uri de articole
            int start = SharedContext.processIndex.getAndAdd(SharedContext.BATCH_SIZE);
            if (start >= SharedContext.rawArticlesList.size())
                break;
            int end = Math.min(start + SharedContext.BATCH_SIZE, SharedContext.rawArticlesList.size());

            for (int i = start; i < end; i++) {
                Article a = SharedContext.rawArticlesList.get(i);
                // verific daca articolul este unic global
                if (SharedContext.uuidCounts.get(a.uuid) == 1 && SharedContext.titleCounts.get(a.title) == 1) {
                    myUniqueBuffer.add(a);
                }
            }
        }
    }

    // fac merge  listelor locale de articole unice
    private void mergeUniqueArticlesPhase() throws Exception {
        // thread 0 calculeaza dimensiunea finala si aloca spatiul
        if (id == 0) {
            int length = 0;
            for (int i = 0; i < SharedContext.P; i++) {
                SharedContext.offsets[i] = length;
                length += SharedContext.partialUniqueArticles.get(i).size();
            }
            SharedContext.globalUniqueArray = new Article[length];
        }
        SharedContext.barrier.await();

        // copiez articolele unice in structura globala
        int myStartIdx = SharedContext.offsets[id];
        List<Article> myUniquePart = SharedContext.partialUniqueArticles.get(id);
        for (int i = 0; i < myUniquePart.size(); i++) {
            SharedContext.globalUniqueArray[myStartIdx + i] = myUniquePart.get(i);
        }
        SharedContext.partialUniqueArticles.set(id, null);
        SharedContext.barrier.await();

        if (id == 0) {
            SharedContext.uniqueArticles = Arrays.asList(SharedContext.globalUniqueArray);
            SharedContext.processIndex.set(0);
        }
    }

    // procesez categoriile, limbile si keyword-urile
    private void processMetadataAndKeywordsPhase() {
        Map<String, List<String>> myCategoryMap = SharedContext.partialCategoryMaps.get(id);
        Map<String, List<String>> myLanguageMap = SharedContext.partialLanguageMaps.get(id);
        Map<String, Integer> localKeywords = new HashMap<>();

        while (true) {
            int start = SharedContext.processIndex.getAndAdd(SharedContext.BATCH_SIZE);
            if (start >= SharedContext.uniqueArticles.size())
                break;
            int end = Math.min(start + SharedContext.BATCH_SIZE, SharedContext.uniqueArticles.size());

            for (int i = start; i < end; i++) {
                Article a = SharedContext.uniqueArticles.get(i);

                boolean isEnglish = "english".equals(a.language);
                Map<String, Integer> targetMap;
                if (isEnglish == false) {
                    targetMap = null;
                } else {
                    targetMap = localKeywords;
                }

                processKeywordsRegex(a.text, targetMap);

                // normalizez si grupez categoriile
                if (a.categories != null) {
                    Set<String> seen = new HashSet<>();
                    for (String c : a.categories) {
                        if (seen.contains(c))
                            continue;
                        seen.add(c);
                        String key = SharedContext.categoryNormalizationCache.get(c);
                        if (key != null) {
                            myCategoryMap.computeIfAbsent(key, k -> new ArrayList<>()).add(a.uuid);
                        }
                    }
                }

                // grupez dupa limba
                if (SharedContext.targetLanguages.contains(a.language)) {
                    myLanguageMap.computeIfAbsent(a.language, k -> new ArrayList<>()).add(a.uuid);
                }
            }
        }

        // unesc sincronizat rezultatele keywords in map-ul global
        synchronized (SharedContext.keywordCounts) {
            for (Map.Entry<String, Integer> e : localKeywords.entrySet()) {
                SharedContext.keywordCounts.merge(e.getKey(), e.getValue(), Integer::sum);
            }
        }
    }

    // sortez articolele
    private void sortArticlesPhase() throws Exception { // Adaugat throws Exception
        Comparator<Article> articleComparator = (a, b) -> {
            int dateCmp = b.published.compareTo(a.published);
            if (dateCmp != 0)
                return dateCmp;
            return a.uuid.compareTo(b.uuid);
        };

        // calculez intervalul similar ca in laboratoare
        int totalSize = SharedContext.uniqueArticles.size();
        int mySortStart = (int) (id * (double) totalSize / SharedContext.P);
        int mySortEnd = (int) Math.min((id + 1) * (double) totalSize / SharedContext.P, totalSize);

        List<Article> myLocalSortedChunk = new ArrayList<>();
        if (mySortStart < mySortEnd) {
            for (int i = mySortStart; i < mySortEnd; i++) {
                myLocalSortedChunk.add(SharedContext.uniqueArticles.get(i));
            }
        }
        
        // sortez intervalul
        myLocalSortedChunk.sort(articleComparator);
        SharedContext.sortedChunks.set(id, myLocalSortedChunk);
        SharedContext.barrier.await();

        // thread 0 face merge-ul final cu PriorityQueue
        if (id == 0) {
            Comparator<ChunkHead> pqComparator = (h1, h2)-> articleComparator.compare(h1.article, h2.article);
            PriorityQueue<ChunkHead> pq = new PriorityQueue<>(pqComparator);
            
            // initializez coada cu primul element din fiecare chunk
            for (int i = 0; i < SharedContext.P;i++) {
                List<Article> chunk = SharedContext.sortedChunks.get(i);
                if (chunk != null && !chunk.isEmpty())
                    pq.add(new ChunkHead(chunk.get(0), i, 0));
            }
            
            // extrag minimul si adaug urmatorul element din acelasi chunk
            List<Article> finalSortedList = new ArrayList<>(totalSize);
            while (!pq.isEmpty()) {
                ChunkHead min = pq.poll();
                finalSortedList.add(min.article);
                List<Article> originChunk = SharedContext.sortedChunks.get(min.chunkIndex);
                int nextIdx = min.articleIndex + 1;
                if (nextIdx < originChunk.size())
                    pq.add(new ChunkHead(originChunk.get(nextIdx), min.chunkIndex, nextIdx));
            }
            SharedContext.uniqueArticles = finalSortedList;
        }
    }

    private void writeOutputFilesPhase() throws Exception {
        while (true) {
            int task = SharedContext.specialWriteTaskIndex.getAndIncrement();
            if (task == 0)
                OutputWriter.writeAllArticles();
            else if (task == 1)
                OutputWriter.writeReports();
            else if (task == 2)
                OutputWriter.writeKeywords();
            else break;
        }
        // scriu fisierele pentru categorii
        while (true) {
            int catIdx = SharedContext.writeCatIndex.getAndIncrement();
            if (catIdx >= SharedContext.sortedCategories.size())
                break;
            OutputWriter.writeCategoryFileAggregated(SharedContext.sortedCategories.get(catIdx));
        }
        // scriu fisierele pentru limbi
        while (true) {
            int langIdx = SharedContext.writeLangIndex.getAndIncrement();
            if (langIdx >= SharedContext.sortedLanguages.size())
                break;
            OutputWriter.writeLanguageFileAggregated(SharedContext.sortedLanguages.get(langIdx));
        }
    }

    // procesez cuvintele folosind regex
    private void processKeywordsRegex(String text, Map<String, Integer> targetMap) {
        if (text == null || text.isEmpty())
            return;

        String[] rawWords = text.split("\\s+");
        Set<String> wordsInThisArticle = new HashSet<>();

        for (String raw : rawWords) {
            String cleanWord = ""; 
            
            // parcurg fiecare litera si verific cu regex
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                c = Character.toLowerCase(c);
                if (String.valueOf(c).matches("[a-z]")) {
                    cleanWord += c; 
                }
            }

            // salvez cuvantul doar daca map-ul este valid
            if (targetMap != null && cleanWord.length() > 0) {
                if (!SharedContext.excludedWords.contains(cleanWord)) {
                    wordsInThisArticle.add(cleanWord);
                }
            }
        }

        // adaug rezultatele in map-ul local
        if (targetMap != null) {
            for (String w : wordsInThisArticle) {
                targetMap.merge(w, 1, Integer::sum);
            }
        }
    }
}