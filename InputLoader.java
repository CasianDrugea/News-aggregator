import java.io.*;
import java.util.Set;

public class InputLoader {

    public static void load(String articlesFile, String inputsFile) throws IOException {
        // incarc lista de fisiere JSON
        File articlesFileObj = new File(articlesFile);
        File articlesDir = articlesFileObj.getParentFile();

        try (BufferedReader br = new BufferedReader(new FileReader(articlesFileObj))) {
            String line = br.readLine();
            while ((line = br.readLine()) != null) {
                File jsonFile = new File(articlesDir, line.trim());
                SharedContext.inputFiles.add(jsonFile.getCanonicalPath());
            }
        }
        // incarc fisierele de configurare
        File inputsFileObj = new File(inputsFile);
        File inputsDir = inputsFileObj.getParentFile();

        try (BufferedReader br = new BufferedReader(new FileReader(inputsFileObj))) {
            String line = br.readLine();
            String langPath = br.readLine();
            String catPath = br.readLine();
            String wordsPath = br.readLine();

            loadSet(new File(inputsDir, langPath.trim()), SharedContext.targetLanguages, false);
            loadSet(new File(inputsDir, catPath.trim()), SharedContext.targetCategories, false);

            // prelucrez categoriile pentru normalizare
            for (String cat : SharedContext.targetCategories) {
                String normalized = cat.replaceAll("\\s+", "_").replace(",", "");
                SharedContext.categoryNormalizationCache.put(cat, normalized);
            }

            loadSet(new File(inputsDir, wordsPath.trim()), SharedContext.excludedWords, true);
        }
    }

    // functie auxiliara pentru incarcarea unui set din fisier
    private static void loadSet(File file, Set<String> targetSet, boolean toLowerCase) throws IOException {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                String val = line.trim();
                if (toLowerCase) val = val.toLowerCase();
                targetSet.add(val);
            }
        }
    }
}