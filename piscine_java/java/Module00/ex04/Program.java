import java.util.Scanner;

public final class Program {
    private static final int ALPHABET_SIZE = Character.MAX_VALUE + 1;
    private static final int LIMIT = 10;

    private Program() {
    }

    public static void main(String[] args) {
        String text;
        try (Scanner scanner = new Scanner(System.in)) {
            text = scanner.hasNextLine() ? scanner.nextLine() : "";
        }

        int[] frequencies = new int[ALPHABET_SIZE];
        char[] characters = text.toCharArray();
        for (char character : characters) {
            frequencies[character]++;
        }

        char[] topCharacters = new char[LIMIT];
        int[] topFrequencies = new int[LIMIT];
        int topSize = 0;
        for (int code = 0; code < ALPHABET_SIZE; code++) {
            int frequency = frequencies[code];
            if (frequency == 0) {
                continue;
            }
            int position = 0;
            while (position < topSize
                    && (topFrequencies[position] > frequency
                    || (topFrequencies[position] == frequency
                    && topCharacters[position] < (char) code))) {
                position++;
            }
            if (position >= LIMIT) {
                continue;
            }
            int newSize = Math.min(topSize + 1, LIMIT);
            for (int move = newSize - 1; move > position; move--) {
                topCharacters[move] = topCharacters[move - 1];
                topFrequencies[move] = topFrequencies[move - 1];
            }
            topCharacters[position] = (char) code;
            topFrequencies[position] = frequency;
            topSize = newSize;
        }

        if (topSize == 0) {
            return;
        }
        int maximum = topFrequencies[0];
        for (int row = 10; row >= 0; row--) {
            int lastColumn = -1;
            for (int column = 0; column < topSize; column++) {
                int height = topFrequencies[column] * 10 / maximum;
                if (row <= height) {
                    lastColumn = column;
                }
            }
            for (int column = 0; column <= lastColumn; column++) {
                if (column > 0) {
                    System.out.print(' ');
                }
                int height = topFrequencies[column] * 10 / maximum;
                if (row == height) {
                    System.out.print(topFrequencies[column]);
                } else if (row < height) {
                    System.out.print('#');
                }
            }
            System.out.println();
        }
        for (int column = 0; column < topSize; column++) {
            if (column > 0) {
                System.out.print(' ');
            }
            System.out.print(topCharacters[column]);
        }
        System.out.println();
    }
}
