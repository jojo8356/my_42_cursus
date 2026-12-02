package fr._42.app;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

public final class ReflectionApp {
    private static final List<String> CLASS_NAMES = List.of("User", "Car");

    private ReflectionApp() {
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            run(scanner);
        } catch (ReflectiveOperationException | IllegalArgumentException error) {
            System.err.println("Reflection error: " + error.getMessage());
            System.exit(1);
        }
    }

    private static void run(Scanner scanner) throws ReflectiveOperationException {
        System.out.println("Classes:");
        CLASS_NAMES.forEach(System.out::println);
        System.out.println("---------------------");
        System.out.println("Enter class name:");
        String className = requiredLine(scanner);
        if (!CLASS_NAMES.contains(className)) {
            throw new IllegalArgumentException("Unknown class: " + className);
        }
        Class<?> selected = Class.forName("fr._42.classes." + className);
        Field[] fields = selected.getDeclaredFields();
        Method[] methods = Arrays.stream(selected.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !method.isSynthetic())
                .filter(method -> !method.getName().equals("toString"))
                .sorted(Comparator.comparing(ReflectionApp::signature))
                .toArray(Method[]::new);

        System.out.println("---------------------");
        System.out.println("fields:");
        for (Field field : fields) {
            System.out.println(field.getType().getSimpleName() + " " + field.getName());
        }
        System.out.println("methods:");
        for (Method method : methods) {
            System.out.println(signature(method));
        }

        Constructor<?> constructor = selected.getDeclaredConstructor();
        Object instance = constructor.newInstance();
        System.out.println("---------------------");
        System.out.println("Let's create an object.");
        for (Field field : fields) {
            System.out.println(field.getName() + ":");
            field.setAccessible(true);
            field.set(instance, parseValue(field.getType(), requiredLine(scanner)));
        }
        System.out.println("Object created: " + instance);

        System.out.println("---------------------");
        System.out.println("Enter name of the field for changing:");
        String fieldName = requiredLine(scanner);
        Field field = findField(fields, fieldName);
        System.out.println("Enter " + field.getType().getSimpleName() + " value:");
        field.set(instance, parseValue(field.getType(), requiredLine(scanner)));
        System.out.println("Object updated: " + instance);

        System.out.println("---------------------");
        System.out.println("Enter name of the method for call:");
        String selectedSignature = requiredLine(scanner);
        Method method = findMethod(methods, selectedSignature);
        List<Object> arguments = new ArrayList<>();
        for (Class<?> parameterType : method.getParameterTypes()) {
            System.out.println("Enter " + parameterType.getSimpleName() + " value:");
            arguments.add(parseValue(parameterType, requiredLine(scanner)));
        }
        Object result = method.invoke(instance, arguments.toArray());
        if (method.getReturnType() != void.class) {
            System.out.println("Method returned:");
            System.out.println(result);
        }
    }

    private static Field findField(Field[] fields, String name) {
        for (Field field : fields) {
            if (field.getName().equals(name)) {
                return field;
            }
        }
        throw new IllegalArgumentException("Unknown field: " + name);
    }

    private static Method findMethod(Method[] methods, String expected) {
        for (Method method : methods) {
            if (signature(method).equals(expected)) {
                return method;
            }
        }
        throw new IllegalArgumentException("Unknown method: " + expected);
    }

    private static String signature(Method method) {
        StringBuilder result = new StringBuilder();
        result.append(method.getReturnType().getSimpleName()).append(' ')
                .append(method.getName()).append('(');
        Class<?>[] parameters = method.getParameterTypes();
        for (int index = 0; index < parameters.length; index++) {
            if (index > 0) {
                result.append(',');
            }
            result.append(parameters[index].getSimpleName());
        }
        return result.append(')').toString();
    }

    private static Object parseValue(Class<?> type, String value) {
        if (type == String.class) {
            return value;
        }
        if (type == Integer.class || type == int.class) {
            return Integer.valueOf(value);
        }
        if (type == Long.class || type == long.class) {
            return Long.valueOf(value);
        }
        if (type == Double.class || type == double.class) {
            return Double.valueOf(value);
        }
        if (type == Boolean.class || type == boolean.class) {
            if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                throw new IllegalArgumentException("Boolean value must be true or false");
            }
            return Boolean.valueOf(value);
        }
        throw new IllegalArgumentException("Unsupported type: " + type.getName());
    }

    private static String requiredLine(Scanner scanner) {
        if (!scanner.hasNextLine()) {
            throw new IllegalArgumentException("Unexpected end of input");
        }
        return scanner.nextLine().trim();
    }
}
