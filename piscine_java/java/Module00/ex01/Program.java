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
            boolean prime = true;
            for (int divisor = 2;
                 (long) divisor * divisor <= number;
                 divisor++) {
                iterations++;
                if (number % divisor == 0) {
                    prime = false;
                    break;
                }
            }
            System.out.println(prime + " " + iterations);
        }
    }

    private static void illegalArgument() {
        System.err.println("IllegalArgument");
        System.exit(-1);
    }
}
