class UsedThrowable {
    void fail() {
        throw new IllegalStateException("failure");
    }
    Throwable create() {
        return new RuntimeException("returned");
    }
    void use() {
        Throwable value = new RuntimeException("saved");
        consume(value);
        consume(new RuntimeException("argument"));
    }
    void consume(Throwable value) {}
}
