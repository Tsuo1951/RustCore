package com.tsuo1951.rustium.memory;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MemoryPool {
    private static final int BUFFER_SIZE = 256 * 1024;
    private static final int MAX_BUFFERS = 32;

    private static final ArrayDeque<ByteBuffer> POOL =
            new ArrayDeque<>(MAX_BUFFERS);

    private static int allocated;
    private static long hits;
    private static long misses;

    private MemoryPool() {}

    public static synchronized Lease acquire() {
        ByteBuffer buffer = POOL.pollFirst();

        if (buffer != null) {
            hits++;
            buffer.clear();
            return new Lease(buffer);
        }

        misses++;

        if (allocated >= MAX_BUFFERS) {
            return null;
        }

        buffer = ByteBuffer.allocateDirect(BUFFER_SIZE);
        allocated++;

        return new Lease(buffer);
    }

    private static synchronized void release(ByteBuffer buffer) {
        buffer.clear();
        POOL.addFirst(buffer);
    }

    public static synchronized void trim() {
        allocated -= POOL.size();
        POOL.clear();
    }

    public static synchronized long reservedBytes() {
        return (long) allocated * BUFFER_SIZE;
    }

    public static synchronized int availableBuffers() {
        return POOL.size();
    }

    public static synchronized long getHits() {
        return hits;
    }

    public static synchronized long getMisses() {
        return misses;
    }

    public static final class Lease implements AutoCloseable {
        private final ByteBuffer buffer;
        private final AtomicBoolean closed = new AtomicBoolean();

        private Lease(ByteBuffer buffer) {
            this.buffer = buffer;
        }

        public ByteBuffer buffer() {
            if (closed.get()) {
                throw new IllegalStateException("Buffer already released");
            }

            return buffer;
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                release(buffer);
            }
        }
    }
}
