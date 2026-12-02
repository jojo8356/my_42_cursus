public interface TransactionsList {
    void add(Transaction transaction);

    void remove(String id);

    Transaction[] toArray();

    int size();
}
