import java.util.Objects;
import java.util.UUID;

public final class Transaction {
    public enum Category {
        DEBITS,
        CREDITS
    }

    private final UUID id;
    private final User recipient;
    private final User sender;
    private final Category category;
    private final int amount;

    public Transaction(User recipient, User sender, Category category, int amount) {
        this(UUID.randomUUID(), recipient, sender, category, amount);
    }

    public Transaction(UUID id, User recipient, User sender,
                       Category category, int amount) {
        this.id = Objects.requireNonNull(id, "Transaction id must not be null");
        this.recipient = Objects.requireNonNull(recipient, "Recipient must not be null");
        this.sender = Objects.requireNonNull(sender, "Sender must not be null");
        this.category = Objects.requireNonNull(category, "Category must not be null");
        validateAmount(category, amount);
        this.amount = amount;
    }

    private static void validateAmount(Category category, int amount) {
        if ((category == Category.DEBITS && amount >= 0)
                || (category == Category.CREDITS && amount <= 0)) {
            throw new IllegalArgumentException("Amount sign does not match category");
        }
    }

    public UUID getId() {
        return id;
    }

    public User getRecipient() {
        return recipient;
    }

    public User getSender() {
        return sender;
    }

    public Category getCategory() {
        return category;
    }

    public int getAmount() {
        return amount;
    }

    @Override
    public String toString() {
        return "Transaction{id=" + id + ", sender=" + sender.getId()
                + ", recipient=" + recipient.getId() + ", category="
                + category + ", amount=" + amount + "}";
    }
}
