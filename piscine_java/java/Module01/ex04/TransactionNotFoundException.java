public final class TransactionNotFoundException extends RuntimeException {
    public TransactionNotFoundException(String id) {
        super("Transaction with id " + id + " was not found");
    }
}
