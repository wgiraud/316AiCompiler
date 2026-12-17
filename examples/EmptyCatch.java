public class EmptyCatch {
    public static void demo() {
        try {
            Integer.parseInt("invalid");
        } catch (NumberFormatException ignored) {
        }
    }
}
