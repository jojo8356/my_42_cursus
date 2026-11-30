public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        User first = new User("Alice", 500);
        User second = new User("Bob", 200);
        System.out.println(first);
        System.out.println(second);
    }
}
