class ExplicitIdentity {
    // Intentionally comparing the identities of interned values.
    boolean sameCanonicalObject(String a, String b) {
        return a.intern() == b.intern();
    }
}
