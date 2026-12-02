import java.util.Objects;

public final class User {
    private final int id;
    private final String name;
    private int balance;
    private final TransactionsList transactions;

    public User(String name, int balance) {
        this(name, balance, new TransactionsLinkedList());
    }

    public User(String name, int balance, TransactionsList transactions) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("User name must not be blank");
        }
        if (balance < 0) {
            throw new IllegalArgumentException("Balance must not be negative");
        }
        this.id = UserIdsGenerator.getInstance().generateId();
        this.name = name;
        this.balance = balance;
        this.transactions = Objects.requireNonNull(transactions,
                "Transactions list must not be null");
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getBalance() {
        return balance;
    }

    public void setBalance(int balance) {
        if (balance < 0) {
            throw new IllegalArgumentException("Balance must not be negative");
        }
        this.balance = balance;
    }

    public TransactionsList getTransactions() {
        return transactions;
    }

    public void addTransaction(Transaction transaction) {
        transactions.add(transaction);
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", name='" + name + "', balance=" + balance + "}";
    }
}
