public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        User alice = new User(1, "Alice", 500);
        User bob = new User(2, "Bob", 200);
        Transaction transaction = new Transaction(
                bob, alice, Transaction.Category.DEBITS, -75);

        System.out.println(alice);
        System.out.println(bob);
        System.out.println(transaction);
    }
}
