package com.erul.industry;

/** Tick-local auxiliary transaction. A failed commit may also be rolled back. */
public interface FactoryCharge {
    int available(int limit);
    boolean commit(int count);
    void rollback();
    String reason();
    default void finish() {}

    FactoryCharge NONE = new FactoryCharge() {
        public int available(int limit) { return limit; }
        public boolean commit(int count) { return count > 0; }
        public void rollback() {}
        public String reason() { return ""; }
    };

    static FactoryCharge blocked(String reason) {
        return new FactoryCharge() {
            public int available(int limit) { return 0; }
            public boolean commit(int count) { return false; }
            public void rollback() {}
            public String reason() { return reason; }
        };
    }
}
