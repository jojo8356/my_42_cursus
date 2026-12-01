import java.util.Scanner;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            if (!scanner.hasNextInt()) {
                illegalArgument();
                return;
            }
            int number = scanner.nextInt();
            if (number <= 1) {
                illegalArgument();
                return;
            }

            int iterations = 0;
            int divisor = 2;
            boolean prime = true;
            while (true) {
                // Count each comparison of the loop bound, including the final
                // false comparison for a prime number (as required by the subject).
                iterations++;
                if ((long) divisor * divisor > number) {
                    break;
                }
                if (number % divisor == 0) {
                    prime = false;
                    break;
                }
                divisor++;
            }
            System.out.println(prime + " " + iterations);
        }
    }

    private static void illegalArgument() {
        System.err.println("IllegalArgument");
        System.exit(-1);
    }
}
