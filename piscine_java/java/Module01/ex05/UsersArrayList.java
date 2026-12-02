import java.util.Arrays;
import java.util.Objects;

public final class UsersArrayList implements UsersList {
    private static final int INITIAL_CAPACITY = 10;
    private User[] users = new User[INITIAL_CAPACITY];
    private int size;

    @Override
    public void add(User user) {
        Objects.requireNonNull(user, "User must not be null");
        ensureCapacity();
        users[size++] = user;
    }

    @Override
    public User getById(int id) {
        for (int index = 0; index < size; index++) {
            if (users[index].getId() == id) {
                return users[index];
            }
        }
        throw new UserNotFoundException(id);
    }

    @Override
    public User getByIndex(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("User index: " + index);
        }
        return users[index];
    }

    @Override
    public int size() {
        return size;
    }

    private void ensureCapacity() {
        if (size == users.length) {
            int expanded = users.length + Math.max(1, users.length / 2);
            users = Arrays.copyOf(users, expanded);
        }
    }
}
