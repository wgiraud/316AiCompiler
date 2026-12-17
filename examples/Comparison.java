public class Comparison {
    public static boolean sameUser(String first, String second) {
        return first == second;
    }

    public static void main(String[] args) {
        System.out.println(sameUser(new String("Wagner"), new String("Wagner")));
    }
}
