public final class Module01Ex04Contract {
    public static void main(String[] args) {
        TransactionsService service = new TransactionsService();
        User alice = new User("Alice", 100);
        User bob = new User("Bob", 25);
        service.addUser(alice);
        service.addUser(bob);

        service.performTransfer(alice.getId(), bob.getId(), 40);
        check(service.getUserBalance(alice.getId()) == 60, "sender balance");
        check(service.getUserBalance(bob.getId()) == 65, "recipient balance");
        Transaction debit = service.getTransactionsForUser(alice.getId())[0];
        Transaction credit = service.getTransactionsForUser(bob.getId())[0];
        check(debit.getId().equals(credit.getId()), "pair shares transaction id");
        check(debit.getAmount() == -40 && credit.getAmount() == 40,
                "paired signs");
        check(service.checkTransactions().length == 0, "valid pair is acknowledged");

        service.removeTransaction(alice.getId(), debit.getId());
        Transaction[] broken = service.checkTransactions();
        check(broken.length == 1 && broken[0] == credit, "orphan is reported");
        check(service.getUserBalance(alice.getId()) == 60
                && service.getUserBalance(bob.getId()) == 65,
                "debug removal does not rewrite balances");

        expect(IllegalTransactionException.class,
                () -> service.performTransfer(alice.getId(), bob.getId(), 61));
        check(service.getUserBalance(alice.getId()) == 60
                && service.getTransactionsForUser(alice.getId()).length == 0,
                "failed transfer is atomic");
        expect(IllegalTransactionException.class,
                () -> service.performTransfer(alice.getId(), bob.getId(), 0));
        expect(UserNotFoundException.class,
                () -> service.getUserBalance(999));
        System.out.println("Module01 ex04 OK");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expect(Class<? extends Throwable> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable error) {
            if (type.isInstance(error)) {
                return;
            }
            throw new AssertionError("Wrong exception: " + error, error);
        }
        throw new AssertionError("Expected exception " + type.getSimpleName());
    }
}
