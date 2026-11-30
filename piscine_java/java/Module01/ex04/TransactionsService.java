import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class TransactionsService {
    private final UsersList users;

    public TransactionsService() {
        this(new UsersArrayList());
    }

    public TransactionsService(UsersList users) {
        this.users = Objects.requireNonNull(users, "Users list must not be null");
    }

    public void addUser(User user) {
        users.add(user);
    }

    public User getUserById(int id) {
        return users.getById(id);
    }

    public int getUserBalance(int id) {
        return getUserById(id).getBalance();
    }

    public void performTransfer(int senderId, int recipientId, int amount) {
        if (amount <= 0) {
            throw new IllegalTransactionException("Transfer amount must be positive");
        }
        if (senderId == recipientId) {
            throw new IllegalTransactionException("A user cannot transfer to itself");
        }
        User sender = getUserById(senderId);
        User recipient = getUserById(recipientId);
        if (sender.getBalance() < amount) {
            throw new IllegalTransactionException("Insufficient balance");
        }
        int recipientBalance;
        try {
            recipientBalance = Math.addExact(recipient.getBalance(), amount);
        } catch (ArithmeticException overflow) {
            throw new IllegalTransactionException("Recipient balance would overflow");
        }

        String transactionId = UUID.randomUUID().toString();
        Transaction debit = new Transaction(transactionId, recipient, sender,
                Transaction.Category.DEBITS, -amount);
        Transaction credit = new Transaction(transactionId, recipient, sender,
                Transaction.Category.CREDITS, amount);
        sender.addTransaction(debit);
        recipient.addTransaction(credit);
        sender.setBalance(sender.getBalance() - amount);
        recipient.setBalance(recipientBalance);
    }

    public Transaction[] getTransactionsForUser(int userId) {
        return getUserById(userId).getTransactions().toArray();
    }

    public void removeTransaction(int userId, String transactionId) {
        getUserById(userId).getTransactions().remove(transactionId);
    }

    public Transaction[] checkTransactions() {
        Map<String, List<Transaction>> byId = new LinkedHashMap<>();
        for (int userIndex = 0; userIndex < users.size(); userIndex++) {
            Transaction[] transactions = users.getByIndex(userIndex)
                    .getTransactions().toArray();
            for (Transaction transaction : transactions) {
                byId.computeIfAbsent(transaction.getId(), ignored -> new ArrayList<>())
                        .add(transaction);
            }
        }

        List<Transaction> invalid = new ArrayList<>();
        for (List<Transaction> pair : byId.values()) {
            if (!isValidPair(pair)) {
                invalid.addAll(pair);
            }
        }
        return invalid.toArray(new Transaction[0]);
    }

    private static boolean isValidPair(List<Transaction> pair) {
        if (pair.size() != 2) {
            return false;
        }
        Transaction first = pair.get(0);
        Transaction second = pair.get(1);
        if (first.getCategory() == second.getCategory()) {
            return false;
        }
        return first.getSender().getId() == second.getSender().getId()
                && first.getRecipient().getId() == second.getRecipient().getId()
                && (long) first.getAmount() + second.getAmount() == 0L;
    }
}
