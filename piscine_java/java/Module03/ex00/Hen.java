public final class Hen implements Runnable {
    private final int count;

    public Hen(int count) {
        this.count = count;
    }

    @Override
    public void run() {
        for (int index = 0; index < count; index++) {
            System.out.println("Hen");
        }
    }
}
