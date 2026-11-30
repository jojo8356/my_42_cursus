public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        int count = parseCount(args);
        Thread egg = new Egg(count);
        Thread hen = new Thread(new Hen(count), "Hen");
        egg.start();
        hen.start();
        try {
            egg.join();
            hen.join();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
        }
        for (int index = 0; index < count; index++) {
            System.out.println("Human");
        }
    }

    private static int parseCount(String[] args) {
        if (args.length != 1 || !args[0].startsWith("--count=")) {
            throw new IllegalArgumentException("Usage: java Program --count=N");
        }
        int count = Integer.parseInt(args[0].substring("--count=".length()));
        if (count < 0 || count > 1_000_000) {
            throw new IllegalArgumentException("Count must be between 0 and 1000000");
        }
        return count;
    }
}
