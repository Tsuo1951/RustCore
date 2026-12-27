package com.tsuo1951.rustium.memory;

import com.tsuo1951.rustium.rust.RustBridge;
import com.tsuo1951.rustium.rust.RustLoader;

import java.util.Objects;

public final class MemoryPool {
    private static final long MAX_MEMORY = 8L * 1024 * 1024;
    private static final int BUFFER_SIZE = 256 * 1024;

    private static volatile boolean initialized;

    private MemoryPool() {}

    public static synchronized boolean initialize() {
        if (initialized) return true;
        if (!RustLoader.isAvailable()) return false;

        initialized = RustBridge.initializePool(
                MAX_MEMORY,
                BUFFER_SIZE
        );

        return initialized;
    }

    public static Buffer acquire(int size) {
        if (!initialized || size <= 0 || size > BUFFER_SIZE) {
            return null;
        }

        long handle = RustBridge.acquire(size);

        return handle == 0 ? null : new Buffer(handle, size);
    }

    public static long allocatedBytes() {
        return initialized ? RustBridge.allocatedBytes() : 0L;
    }

    public static long cachedBytes() {
        return initialized ? RustBridge.cachedBytes() : 0L;
    }

    public static long activeBytes() {
        return initialized ? RustBridge.activeBytes() : 0L;
    }

    public static void trim() {
        if (initialized) {
            RustBridge.trimMemory();
        }
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static final class Buffer implements AutoCloseable {
        private long handle;
        private final int capacity;

        private Buffer(long handle, int capacity) {
            this.handle = handle;
            this.capacity = capacity;
        }

        public synchronized boolean write(byte[] data) {
            Objects.requireNonNull(data);
            ensureOpen();

            if (data.length > capacity) return false;

            return RustBridge.write(handle, data, 0, data.length);
        }

        public synchronized boolean read(byte[] destination) {
            Objects.requireNonNull(destination);
            ensureOpen();

            if (destination.length > capacity) return false;

            return RustBridge.read(
                    handle,
                    destination,
                    0,
                    destination.length
            );
        }

        public int capacity() {
            return capacity;
        }

        public synchronized boolean isClosed() {
            return handle == 0;
        }

        private void ensureOpen() {
            if (handle == 0) {
                throw new IllegalStateException(
                        "Rustium buffer already released"
                );
            }
        }

        @Override
        public synchronized void close() {
            if (handle != 0) {
                RustBridge.release(handle);
                handle = 0;
            }
        }
    }
}
