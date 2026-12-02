package fr._42.numbers;

import fr._42.numbers.exceptions.IllegalNumberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NumberWorkerTest {
    private final NumberWorker worker = new NumberWorker();

    @DisplayName("Prime values, including the largest signed int prime")
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 5, 7, 97, 9973, 2147483647})
    void isPrimeForPrimes(int number) {
        assertTrue(worker.isPrime(number), "expected prime: " + number);
    }

    @DisplayName("Composite values with small and large factors")
    @ParameterizedTest
    @ValueSource(ints = {4, 9, 25, 49, 169, 2147483646})
    void isPrimeForNotPrimes(int number) {
        assertFalse(worker.isPrime(number), "expected composite: " + number);
    }

    @DisplayName("Zero, one and negative values are rejected")
    @ParameterizedTest
    @ValueSource(ints = {-2147483648, -17, -1, 0, 1})
    void isPrimeForIncorrectNumbers(int number) {
        assertThrows(IllegalNumberException.class, () -> worker.isPrime(number));
    }

    @DisplayName("Digit sum agrees with ten-plus boundary fixtures")
    @ParameterizedTest
    @CsvFileSource(resources = "/data.csv", numLinesToSkip = 1)
    void digitsSumFromCsv(int number, int expected) {
        assertEquals(expected, worker.digitsSum(number));
    }

    @Test
    void digitsSumOfZeroIsZero() {
        assertEquals(0, worker.digitsSum(0));
    }
}
