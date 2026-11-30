public final class Module01Ex03Contract {
    public static void main(String[] args) {
        User alice = new User("Alice", 100);
        User bob = new User("Bob", 0);
        User carol = new User("Carol", 0);
        TransactionsLinkedList list = new TransactionsLinkedList();
        Transaction first = new Transaction(bob, alice,
                Transaction.Category.DEBITS, -10);
        Transaction middle = new Transaction(carol, alice,
                Transaction.Category.DEBITS, -20);
        Transaction last = new Transaction(bob, carol,
                Transaction.Category.CREDITS, 30);
        list.add(first);
        list.add(middle);
        list.add(last);
        check(list.size() == 3, "three appended nodes");
        check(list.toArray()[1] == middle, "insertion order");

        list.remove(first.getId());
        list.remove(last.getId());
        check(list.size() == 1 && list.toArray()[0] == middle,
                "head/tail deletion");
        list.remove(middle.getId());
        check(list.size() == 0 && list.toArray().length == 0, "empty list state");
        list.add(first);
        check(list.toArray()[0] == first, "append after emptying");
        expect(TransactionNotFoundException.class, () -> list.remove("missing"));
        System.out.println("Module01 ex03 OK");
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
