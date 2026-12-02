public final class Egg extends Thread {
    private final int count;

    public Egg(int count) {
        super("Egg");
        this.count = count;
    }

    @Override
    public void run() {
        for (int index = 0; index < count; index++) {
            System.out.println("Egg");
        }
    }
}
