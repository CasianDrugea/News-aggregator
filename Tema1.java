import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.CyclicBarrier;

public class Tema1 {
    public static void main(String[] args) throws IOException, InterruptedException {

        if (args.length < 3) {
        System.out.println("Introdu 3 argumente!");
        return;
    }
        SharedContext.P = Integer.parseInt(args[0]);
        String articlesFile = args[1];
        String inputsFile = args[2];

        // Initializarea contextului partajat
        InputLoader.load(articlesFile, inputsFile);

        SharedContext.sortedCategories = new ArrayList<>(SharedContext.targetCategories);
        Collections.sort(SharedContext.sortedCategories);

        SharedContext.sortedLanguages = new ArrayList<>(SharedContext.targetLanguages);
        Collections.sort(SharedContext.sortedLanguages);

        SharedContext.initPartitions(SharedContext.P);
        SharedContext.barrier = new CyclicBarrier(SharedContext.P);

        // pornire thread-uri
        Thread[] threads = new Thread[SharedContext.P];
        for (int i = 0; i < SharedContext.P; i++) {
            threads[i] = new Thread(new NewsWorker(i));
            threads[i].start();
        }

        // terminare thread-uri
        for (int i = 0; i < SharedContext.P; i++) {
            threads[i].join();
        }
    }
}