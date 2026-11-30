import java.util.Scanner;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        int requests = 0;
        try (Scanner scanner = new Scanner(System.in)) {
            while (scanner.hasNext()) {
                if (!scanner.hasNextInt()) {
                    System.err.println("IllegalArgument");
                    System.exit(-1);
                    return;
                }
                int number = scanner.nextInt();
                if (number == 42) {
                    break;
                }
                if (digitSumIsPrime(number)) {
                    requests++;
                }
            }
        }
        System.out.println("Count of coffee-request : " + requests);
    }

    private static boolean digitSumIsPrime(int number) {
        int sum = 0;
        while (number > 0) {
            sum += number % 10;
            number /= 10;
        }
        if (sum < 2) {
            return false;
        }
        for (int divisor = 2; divisor * divisor <= sum; divisor++) {
            if (sum % divisor == 0) {
                return false;
            }
        }
        return true;
    }
}
