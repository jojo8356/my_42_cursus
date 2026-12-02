package fr._42.numbers;

import fr._42.numbers.exceptions.IllegalNumberException;

public final class NumberWorker {
    public boolean isPrime(int number) {
        if (number <= 1) {
            throw new IllegalNumberException(number);
        }
        for (int divisor = 2; (long) divisor * divisor <= number; divisor++) {
            if (number % divisor == 0) {
                return false;
            }
        }
        return true;
    }

    public int digitsSum(int number) {
        long remaining = Math.abs((long) number);
        int sum = 0;
        while (remaining > 0) {
            sum += (int) (remaining % 10);
            remaining /= 10;
        }
        return sum;
    }
}
