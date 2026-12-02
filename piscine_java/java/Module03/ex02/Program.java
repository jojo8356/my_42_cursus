import java.util.concurrent.ThreadLocalRandom;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        int arraySize = parseOption(args, "--arraySize=");
        int threadCount = parseOption(args, "--threadsCount=");
        if (arraySize < 1 || arraySize > 2_000_000
                || threadCount < 1 || threadCount > arraySize) {
            throw new IllegalArgumentException("Invalid array or thread count");
        }

        int[] values = new int[arraySize];
        long expectedSum = 0;
        for (int index = 0; index < arraySize; index++) {
            values[index] = ThreadLocalRandom.current().nextInt(1000);
            expectedSum += values[index];
        }
        System.out.println("Sum: " + expectedSum);

        int chunkSize = (arraySize + threadCount - 1) / threadCount;
        if ((long) chunkSize * (threadCount - 1) >= arraySize) {
            chunkSize = arraySize / threadCount;
        }
        SummingThread[] workers = new SummingThread[threadCount];
        int start = 0;
        for (int index = 0; index < threadCount; index++) {
            int endExclusive = index == threadCount - 1
                    ? arraySize : Math.min(arraySize, start + chunkSize);
            workers[index] = new SummingThread(index + 1, values, start, endExclusive);
            workers[index].start();
            start = endExclusive;
        }

        long threadedSum = 0;
        try {
            for (SummingThread worker : workers) {
                worker.join();
                threadedSum += worker.getPartialSum();
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
        }
        System.out.println("Sum by threads: " + threadedSum);
        if (threadedSum != expectedSum) {
            throw new IllegalStateException("Threaded sum differs from sequential sum");
        }
    }

    private static int parseOption(String[] args, String prefix) {
        for (String argument : args) {
            if (argument.startsWith(prefix)) {
                return Integer.parseInt(argument.substring(prefix.length()));
            }
        }
        throw new IllegalArgumentException("Missing option " + prefix);
    }
}
