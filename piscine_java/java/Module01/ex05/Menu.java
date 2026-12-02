import java.util.Scanner;

public final class Menu {
    private static final String SEPARATOR = "---------------------------------------------------------";
    private final TransactionsService service;
    private final Scanner scanner;
    private final boolean developerMode;

    public Menu(TransactionsService service, Scanner scanner, boolean developerMode) {
        if (service == null || scanner == null) {
            throw new IllegalArgumentException("Service and scanner are required");
        }
        this.service = service;
        this.scanner = scanner;
        this.developerMode = developerMode;
    }

    public void run() {
        boolean running = true;
        while (running) {
            printMenu();
            if (!scanner.hasNext()) {
                return;
            }
            if (!scanner.hasNextInt()) {
                System.out.println("Invalid command");
                scanner.next();
                continue;
            }
            int command = scanner.nextInt();
            try {
                if (developerMode) {
                    running = runDeveloperCommand(command);
                } else {
                    running = runStandardCommand(command);
                }
            } catch (RuntimeException error) {
                System.out.println("Error: " + error.getMessage());
            }
            if (running) {
                System.out.println(SEPARATOR);
            }
        }
    }

    private boolean runStandardCommand(int command) {
        switch (command) {
            case 1:
                addUser();
                return true;
            case 2:
                showBalance();
                return true;
            case 3:
                transfer();
                return true;
            case 4:
                showTransactions();
                return true;
            case 5:
                return false;
            default:
                System.out.println("Invalid command");
                return true;
        }
    }

    private boolean runDeveloperCommand(int command) {
        switch (command) {
            case 1:
                addUser();
                return true;
            case 2:
                showBalance();
                return true;
            case 3:
                transfer();
                return true;
            case 4:
                showTransactions();
                return true;
            case 5:
                removeTransaction();
                return true;
            case 6:
                checkTransactions();
                return true;
            case 7:
                return false;
            default:
                System.out.println("Invalid command");
                return true;
        }
    }

    private void addUser() {
        System.out.println("Enter a user name and a balance");
        if (!scanner.hasNext()) {
            throw new IllegalArgumentException("A name is required");
        }
        String name = scanner.next();
        int balance = requiredInt();
        User user = new User(name, balance);
        service.addUser(user);
        System.out.println("User with id = " + user.getId() + " is added");
    }

    private void showBalance() {
        System.out.println("Enter a user ID");
        User user = service.getUserById(requiredInt());
        System.out.println(user.getName() + " - " + user.getBalance());
    }

    private void transfer() {
        System.out.println("Enter a sender ID, a recipient ID, and a transfer amount");
        int senderId = requiredInt();
        int recipientId = requiredInt();
        int amount = requiredInt();
        service.performTransfer(senderId, recipientId, amount);
        System.out.println("The transfer is completed");
    }

    private void showTransactions() {
        System.out.println("Enter a user ID");
        int userId = requiredInt();
        Transaction[] transactions = service.getTransactionsForUser(userId);
        for (Transaction transaction : transactions) {
            if (transaction.getCategory() == Transaction.Category.DEBITS) {
                System.out.println("To " + transaction.getRecipient().getName()
                        + "(id = " + transaction.getRecipient().getId() + ") "
                        + transaction.getAmount() + " with id = "
                        + transaction.getId());
            } else {
                System.out.println("From " + transaction.getSender().getName()
                        + "(id = " + transaction.getSender().getId() + ") +"
                        + transaction.getAmount() + " with id = "
                        + transaction.getId());
            }
        }
    }

    private void removeTransaction() {
        System.out.println("Enter a user ID and a transfer ID");
        int userId = requiredInt();
        if (!scanner.hasNext()) {
            throw new IllegalArgumentException("A transfer id is required");
        }
        String transactionId = scanner.next();
        Transaction removed = null;
        for (Transaction transaction : service.getTransactionsForUser(userId)) {
            if (transaction.getId().equals(transactionId)) {
                removed = transaction;
                break;
            }
        }
        service.removeTransaction(userId, transactionId);
        System.out.println("Transfer " + removed.getCategory() + " "
                + removed.getAmount() + " removed");
    }

    private void checkTransactions() {
        System.out.println("Check results:");
        Transaction[] invalid = service.checkTransactions();
        for (Transaction transaction : invalid) {
            System.out.println("Unpaired transfer id = " + transaction.getId()
                    + " amount = " + transaction.getAmount());
        }
    }

    private int requiredInt() {
        if (!scanner.hasNextInt()) {
            throw new IllegalArgumentException("An integer value is required");
        }
        return scanner.nextInt();
    }

    private void printMenu() {
        System.out.println("1. Add a user");
        System.out.println("2. View user balances");
        System.out.println("3. Perform a transfer");
        System.out.println("4. View all transactions for a specific user");
        if (developerMode) {
            System.out.println("5. DEV - remove a transfer by ID");
            System.out.println("6. DEV - check transfer validity");
            System.out.println("7. Finish execution");
        } else {
            System.out.println("5. Finish execution");
        }
    }
}
