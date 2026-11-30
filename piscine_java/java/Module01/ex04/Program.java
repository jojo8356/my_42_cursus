public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        TransactionsService service = new TransactionsService();
        User alice = new User("Alice", 500);
        User bob = new User("Bob", 100);
        service.addUser(alice);
        service.addUser(bob);
        service.performTransfer(alice.getId(), bob.getId(), 75);

        System.out.println(alice.getName() + " balance: "
                + service.getUserBalance(alice.getId()));
        System.out.println(bob.getName() + " balance: "
                + service.getUserBalance(bob.getId()));
        System.out.println("Unpaired transactions: "
                + service.checkTransactions().length);
    }
}
