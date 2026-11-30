import java.util.Objects;

public final class TransactionsLinkedList implements TransactionsList {
    private Node head;
    private Node tail;
    private int size;

    @Override
    public void add(Transaction transaction) {
        Node node = new Node(Objects.requireNonNull(transaction,
                "Transaction must not be null"));
        if (tail == null) {
            head = node;
        } else {
            tail.next = node;
        }
        tail = node;
        size++;
    }

    @Override
    public void remove(String id) {
        if (id == null) {
            throw new IllegalArgumentException("Transaction id must not be null");
        }
        Node previous = null;
        Node current = head;
        while (current != null && !current.value.getId().equals(id)) {
            previous = current;
            current = current.next;
        }
        if (current == null) {
            throw new TransactionNotFoundException(id);
        }
        if (previous == null) {
            head = current.next;
        } else {
            previous.next = current.next;
        }
        if (tail == current) {
            tail = previous;
        }
        size--;
        if (size == 0) {
            head = null;
            tail = null;
        }
    }

    @Override
    public Transaction[] toArray() {
        Transaction[] result = new Transaction[size];
        Node current = head;
        for (int index = 0; index < size; index++) {
            result[index] = current.value;
            current = current.next;
        }
        return result;
    }

    @Override
    public int size() {
        return size;
    }

    private static final class Node {
        private final Transaction value;
        private Node next;

        private Node(Transaction value) {
            this.value = value;
        }
    }
}
