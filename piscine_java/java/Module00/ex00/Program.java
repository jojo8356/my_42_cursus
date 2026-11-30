public final class Program {
    private Program() {
    }

    public static void main(String[] args) {
        int number = 479598;
        int sum = 0;
        int remaining = number;

        while (remaining > 0) {
            sum += remaining % 10;
            remaining /= 10;
        }
        System.out.println(sum);
    }
}
