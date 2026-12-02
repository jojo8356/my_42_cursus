public final class SummingThread extends Thread {
    private final int number;
    private final int[] values;
    private final int start;
    private final int endExclusive;
    private long partialSum;

    public SummingThread(int number, int[] values, int start, int endExclusive) {
        super("SummingThread-" + number);
        if (values == null || start < 0 || endExclusive < start
                || endExclusive > values.length) {
            throw new IllegalArgumentException("Invalid summing range");
        }
        this.number = number;
        this.values = values;
        this.start = start;
        this.endExclusive = endExclusive;
    }

    @Override
    public void run() {
        for (int index = start; index < endExclusive; index++) {
            partialSum += values[index];
        }
        System.out.println("Thread " + number + ": from " + start + " to "
                + (endExclusive - 1) + " sum is " + partialSum);
    }

    public long getPartialSum() {
        return partialSum;
    }
}
