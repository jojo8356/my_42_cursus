public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        UsersList users = new UsersArrayList();
        users.add(new User("Alice", 500));
        users.add(new User("Bob", 200));
        System.out.println("Users: " + users.size());
        System.out.println(users.getById(users.getByIndex(1).getId()));
    }
}
