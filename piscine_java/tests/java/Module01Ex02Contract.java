public final class Module01Ex02Contract {
    public static void main(String[] args) {
        UsersArrayList users = new UsersArrayList();
        User[] expected = new User[16];
        for (int index = 0; index < expected.length; index++) {
            expected[index] = new User("user" + index, index);
            users.add(expected[index]);
        }
        check(users.size() == expected.length, "size after growth");
        for (int index = 0; index < expected.length; index++) {
            check(users.getByIndex(index) == expected[index], "preserved index " + index);
            check(users.getById(expected[index].getId()) == expected[index],
                    "lookup id " + index);
        }
        expect(UserNotFoundException.class, () -> users.getById(-1));
        expect(IndexOutOfBoundsException.class, () -> users.getByIndex(-1));
        expect(IndexOutOfBoundsException.class, () -> users.getByIndex(users.size()));
        System.out.println("Module01 ex02 OK");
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
