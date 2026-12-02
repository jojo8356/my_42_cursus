public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        User alice = new User("Alice", 500);
        User bob = new User("Bob", 200);
        Transaction payment = new Transaction(
                bob, alice, Transaction.Category.DEBITS, -75);
        alice.addTransaction(payment);
        System.out.println("Alice transactions: "
                + alice.getTransactions().toArray().length);
        System.out.println(alice.getTransactions().toArray()[0]);
    }
}
