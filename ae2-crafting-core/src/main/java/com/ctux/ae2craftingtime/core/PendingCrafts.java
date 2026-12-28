package com.ctux.ae2craftingtime.core;

import java.util.ArrayDeque;

/** Dispatches for one output on one CPU. Returns consume oldest work and withdrawals undo newest work. */
final class PendingCrafts {
    private final ArrayDeque<Dispatch> queue = new ArrayDeque<>();

    void start(long amount) {
        queue.addLast(new Dispatch(amount));
    }

    boolean isEmpty() {
        return queue.isEmpty();
    }

    int size() {
        return queue.size();
    }

    long complete(long amount) {
        return consume(amount, false);
    }

    long withdraw(long amount) {
        return consume(amount, true);
    }

    private long consume(long amount, boolean newestFirst) {
        long left = amount;
        while (left > 0 && !queue.isEmpty()) {
            var dispatch = newestFirst ? queue.getLast() : queue.getFirst();
            long removed = Math.min(left, dispatch.remaining);
            left -= removed;
            dispatch.remaining -= removed;
            if (dispatch.remaining == 0) {
                if (newestFirst) queue.removeLast();
                else queue.removeFirst();
            }
        }
        return amount - left;
    }

    private static final class Dispatch {
        private long remaining;

        private Dispatch(long amount) {
            remaining = amount;
        }
    }
}
