public class DiscardedThrowable {
    // Construction succeeds, but this statement does not throw the created object.
    public static void demonstrate() {
        new IllegalStateException("Falha que nao foi lancada");
    }
}
