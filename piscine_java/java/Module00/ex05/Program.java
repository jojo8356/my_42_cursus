import java.util.Scanner;

public final class Program {
    private static final int MAX_STUDENTS = 10;
    private static final int MAX_CLASSES = 10;
    private static final int LAST_TRAINING_DAY = 28;
    private static final String[] WEEKDAYS = {"MO", "TU", "WE", "TH", "FR"};

    private Program() {
    }

    public static void main(String[] args) {
        String[] students = new String[MAX_STUDENTS];
        int studentCount = 0;
        int[] classTimes = new int[MAX_CLASSES];
        int[] classDays = new int[MAX_CLASSES];
        int classCount = 0;
        int[][][] attendance = new int[MAX_STUDENTS][31][7];

        try (Scanner scanner = new Scanner(System.in)) {
            while (scanner.hasNext()) {
                String name = scanner.next();
                if (name.equals(".")) {
                    break;
                }
                if (name.length() > 10 || studentCount == MAX_STUDENTS
                        || findStudent(students, studentCount, name) >= 0) {
                    illegalArgument();
                    return;
                }
                students[studentCount++] = name;
            }

            while (scanner.hasNextInt()) {
                int time = scanner.nextInt();
                if (!scanner.hasNext()) {
                    illegalArgument();
                    return;
                }
                String weekday = scanner.next();
                int day = findWeekday(weekday);
                if (time < 1 || time > 6 || day < 0 || classCount == MAX_CLASSES
                        || hasClass(classTimes, classDays, classCount, time, day)) {
                    illegalArgument();
                    return;
                }
                classTimes[classCount] = time;
                classDays[classCount] = day;
                classCount++;
            }
            if (!scanner.hasNext() || !scanner.next().equals(".")) {
                illegalArgument();
                return;
            }

            while (scanner.hasNext()) {
                String name = scanner.next();
                if (name.equals(".")) {
                    break;
                }
                if (!scanner.hasNextInt()) {
                    illegalArgument();
                    return;
                }
                int time = scanner.nextInt();
                if (!scanner.hasNextInt()) {
                    illegalArgument();
                    return;
                }
                int date = scanner.nextInt();
                if (!scanner.hasNext()) {
                    illegalArgument();
                    return;
                }
                String status = scanner.next();
                int student = findStudent(students, studentCount, name);
                int weekday = date % 7;
                if (student < 0 || date < 1 || date > LAST_TRAINING_DAY
                        || time < 1 || time > 6
                        || !hasClass(classTimes, classDays, classCount, time, weekday)
                        || (!status.equals("HERE") && !status.equals("NOT_HERE"))) {
                    illegalArgument();
                    return;
                }
                attendance[student][date][time] = status.equals("HERE") ? 1 : -1;
            }
        }

        printTimetable(students, studentCount, classTimes, classDays,
                classCount, attendance);
    }

    private static int findStudent(String[] students, int count, String name) {
        for (int index = 0; index < count; index++) {
            if (students[index].equals(name)) {
                return index;
            }
        }
        return -1;
    }

    private static int findWeekday(String weekday) {
        for (int index = 0; index < WEEKDAYS.length; index++) {
            if (WEEKDAYS[index].equals(weekday)) {
                return index;
            }
        }
        return -1;
    }

    private static boolean hasClass(int[] times, int[] days, int count,
                                    int time, int day) {
        for (int index = 0; index < count; index++) {
            if (times[index] == time && days[index] == day) {
                return true;
            }
        }
        return false;
    }

    private static void printTimetable(String[] students, int studentCount,
                                       int[] times, int[] days, int classCount,
                                       int[][][] attendance) {
        boolean first = true;
        for (int date = 1; date <= LAST_TRAINING_DAY; date++) {
            int weekday = date % 7;
            for (int time = 1; time <= 6; time++) {
                if (hasClass(times, days, classCount, time, weekday)) {
                    if (!first) {
                        System.out.print(' ');
                    }
                    System.out.print(time + ":00 " + WEEKDAYS[weekday] + " "
                            + date + "|");
                    first = false;
                }
            }
        }
        System.out.println();

        for (int student = 0; student < studentCount; student++) {
            System.out.print(students[student]);
            for (int date = 1; date <= LAST_TRAINING_DAY; date++) {
                int weekday = date % 7;
                for (int time = 1; time <= 6; time++) {
                    if (hasClass(times, days, classCount, time, weekday)) {
                        System.out.print(' ');
                        int mark = attendance[student][date][time];
                        if (mark != 0) {
                            System.out.print(mark);
                        }
                        System.out.print('|');
                    }
                }
            }
            System.out.println();
        }
    }

    private static void illegalArgument() {
        System.err.println("IllegalArgument");
        System.exit(-1);
    }
}
