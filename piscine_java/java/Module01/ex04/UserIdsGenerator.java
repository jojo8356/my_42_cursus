public final class UserIdsGenerator {
    private static final UserIdsGenerator INSTANCE = new UserIdsGenerator();
    private int lastGeneratedId;

    private UserIdsGenerator() {
    }

    public static UserIdsGenerator getInstance() {
        return INSTANCE;
    }

    public synchronized int generateId() {
        if (lastGeneratedId == Integer.MAX_VALUE) {
            throw new IllegalStateException("User id space exhausted");
        }
        return ++lastGeneratedId;
    }
}
