class DeadException {
    void fail() {
        new IllegalStateException("not thrown");
    }
}
