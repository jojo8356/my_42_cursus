public final class AlternatingPrinter {
    private boolean eggTurn = true;

    public synchronized void printEgg() {
        while (!eggTurn) {
            waitForTurn();
        }
        System.out.println("Egg");
        eggTurn = false;
        notifyAll();
    }

    public synchronized void printHen() {
        while (eggTurn) {
            waitForTurn();
        }
        System.out.println("Hen");
        eggTurn = true;
        notifyAll();
    }

    private void waitForTurn() {
        try {
            wait();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Thread interrupted while waiting", interrupted);
        }
    }
}
