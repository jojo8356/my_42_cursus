import java.util.Scanner;

public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        boolean developerMode = false;
        for (String argument : args) {
            if (argument.equals("--profile=dev")) {
                developerMode = true;
            } else if (!argument.equals("--profile=prod")) {
                System.err.println("Usage: java Program [--profile=dev|--profile=prod]");
                System.exit(2);
                return;
            }
        }
        TransactionsService service = new TransactionsService();
        try (Scanner scanner = new Scanner(System.in)) {
            new Menu(service, scanner, developerMode).run();
        }
    }
}
