package com.horror.monstervillager;

/** Starea comenzilor de zbor: local pe client, autoritativa pe server. */
public final class Controls {
    public static final State NONE = new State(false, false, false);
    private static final java.util.Map<java.util.UUID, State> SERVER = new java.util.HashMap<>();
    private static State local = NONE;

    private Controls() { }

    public record State(boolean up, boolean down, boolean boost) { }

    public static void setLocal(State state) {
        local = state == null ? NONE : state;
    }

    public static State local() {
        return local;
    }

    public static void set(java.util.UUID player, State state) {
        if (state == null || state.equals(NONE)) SERVER.remove(player);
        else SERVER.put(player, state);
    }

    public static State forPlayer(java.util.UUID player) {
        return SERVER.getOrDefault(player, NONE);
    }

    public static void clear(java.util.UUID player) {
        SERVER.remove(player);
    }
}
