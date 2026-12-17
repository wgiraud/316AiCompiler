class CustomThrowable {
    static class Failure extends RuntimeException {}
    void fail() {
        new Failure();
    }
}
