import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

public class SharedContext {
    // creez mapper static
    public static final ObjectMapper mapper = new ObjectMapper(); 

    public static int P;
    public static CyclicBarrier barrier;

    // structuri de date globale
    public static List<String> inputFiles = new ArrayList<>();
    public static Set<String> targetLanguages = new HashSet<>();
    public static Set<String> targetCategories = new HashSet<>();
    public static Set<String> excludedWords = new HashSet<>();
    public static Map<String, String> categoryNormalizationCache = new HashMap<>();
    public static final Pattern SPLIT_PATTERN = Pattern.compile("\\s+");
    public static List<List<Article>> partialRawArticles = new ArrayList<>();
    public static List<List<Article>> partialUniqueArticles = new ArrayList<>();
    public static List<List<Article>> sortedChunks;
    public static int[] offsets;
    public static Article[] globalRawArray;
    public static Article[] globalUniqueArray;
    public static List<Article> rawArticlesList;
    public static List<Article> uniqueArticles;
    public static ConcurrentHashMap<String, Integer> uuidCounts = new ConcurrentHashMap<>();
    public static ConcurrentHashMap<String, Integer> titleCounts = new ConcurrentHashMap<>();
    public static ConcurrentHashMap<String, Integer> keywordCounts = new ConcurrentHashMap<>();
    public static List<String> sortedCategories;
    public static List<String> sortedLanguages;
    public static AtomicInteger fileIndex = new AtomicInteger(0);
    public static AtomicInteger processIndex = new AtomicInteger(0);
    public static AtomicInteger specialWriteTaskIndex = new AtomicInteger(0);
    public static AtomicInteger writeCatIndex = new AtomicInteger(0);
    public static AtomicInteger writeLangIndex = new AtomicInteger(0);
    public static List<Map<String, List<String>>> partialCategoryMaps = new ArrayList<>();
    public static List<Map<String, List<String>>> partialLanguageMaps = new ArrayList<>();

    // dimensiunea unui batch pentru citirea articolelor
    public static final int BATCH_SIZE = 500;

    // initializare partitii pentru thread-uri
    public static void initPartitions(int threads) {
        offsets = new int[threads];
        sortedChunks = new ArrayList<>(threads);
        for (int i = 0; i < threads; i++) {
            partialCategoryMaps.add(new HashMap<>());
            partialLanguageMaps.add(new HashMap<>());
            partialRawArticles.add(new ArrayList<>());
            partialUniqueArticles.add(new ArrayList<>());
            sortedChunks.add(null);
        }
    }
}