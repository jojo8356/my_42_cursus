import java.util.Scanner;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        long encodedMinimums = 0;
        long place = 1;
        int weeks = 0;

        try (Scanner scanner = new Scanner(System.in)) {
            while (scanner.hasNext()) {
                String token = scanner.next();
                if (token.equals("42")) {
                    break;
                }
                if (!token.equals("Week") || !scanner.hasNextInt()) {
                    illegalArgument();
                    return;
                }
                int week = scanner.nextInt();
                if (week != weeks + 1 || week > 18) {
                    illegalArgument();
                    return;
                }

                int minimum = 10;
                for (int test = 0; test < 5; test++) {
                    if (!scanner.hasNextInt()) {
                        illegalArgument();
                        return;
                    }
                    int grade = scanner.nextInt();
                    if (grade < 1 || grade > 9) {
                        illegalArgument();
                        return;
                    }
                    if (grade < minimum) {
                        minimum = grade;
                    }
                }
                encodedMinimums += minimum * place;
                place *= 10;
                weeks++;
            }
        }

        long divisor = place / 10;
        for (int week = 1; week <= weeks; week++) {
            int minimum = (int) ((encodedMinimums / divisor) % 10);
            System.out.print("Week " + week + " ");
            for (int mark = 0; mark < minimum; mark++) {
                System.out.print('=');
            }
            System.out.println('>');
            divisor /= 10;
        }
    }

    private static void illegalArgument() {
        System.err.println("IllegalArgument");
        System.exit(-1);
    }
}
