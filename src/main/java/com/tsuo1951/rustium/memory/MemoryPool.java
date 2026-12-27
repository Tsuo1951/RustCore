package com.tsuo1951.rustium.memory;

import com.mojang.logging.LogUtils;
import com.tsuo1951.rustium.rust.RustBridge;
import com.tsuo1951.rustium.rust.RustLoader;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public final class MemoryPool {
    public static final long BUDGET = 8L * 1024 * 1024;
    public static final int MAX_INPUT = 2 * 1024 * 1024;
    private static final AtomicLong HEAP_BYTES = new AtomicLong();
    private static volatile boolean initialized;
    private static volatile boolean rust;

    private MemoryPool() {}

    /** Returns true when either backend is ready. Use usesRust() for the codec. */
    public static synchronized boolean initialize() {
        if (initialized) return true;
        RustLoader.initialize();
        if (RustLoader.isAvailable()) {
            try {
                rust = RustBridge.initializePool(BUDGET, MAX_INPUT);
            } catch (LinkageError failure) {
                LogUtils.getLogger().warn("[Rustium] Incomplete JNI library. Using Java", failure);
            }
        }
        initialized = true;
        return true;
    }

    public static boolean isInitialized() { return initialized; }
    public static boolean usesRust() { return initialized && rust; }
    public static long allocatedBytes() { return usesRust() ? RustBridge.allocatedBytes() : HEAP_BYTES.get(); }
    public static long activeBytes() { return usesRust() ? RustBridge.activeBytes() : HEAP_BYTES.get(); }
    public static long cachedBytes() { return usesRust() ? RustBridge.cachedBytes() : 0; }
    public static int availableBuffers() { return usesRust() ? RustBridge.availableBuffers() : 0; }
    public static long hits() { return usesRust() ? RustBridge.poolHits() : 0; }
    public static long misses() { return usesRust() ? RustBridge.poolMisses() : 0; }

    public static void trim() {
        if (usesRust()) RustBridge.trimMemory();
    }

    /** Null means invalid request, disabled pool or no room. Keep the original data. */
    public static Buffer acquire(int size) {
        if (!initialized || size <= 0 || size > MAX_INPUT) return null;
        if (rust) return acquireRust(size);
        long used;
        do {
            used = HEAP_BYTES.get();
            if (size > BUDGET - used) return null;
        } while (!HEAP_BYTES.compareAndSet(used, used + size));

        try {
            return new Buffer(size, new byte[size]);
        } catch (RuntimeException | Error failure) {
            HEAP_BYTES.addAndGet(-size);
            throw failure;
        }
    }

    private static Buffer acquireRust(int size) {
        Buffer buffer = new Buffer(size, null);
        buffer.handle = RustBridge.acquire(size);
        return buffer.handle == 0 ? null : buffer;
    }

    /** One owner per lease. Close in a try-with-resources block, including codec results. */
    public static final class Buffer implements AutoCloseable {
        private final int capacity;
        private byte[] heap;
        private long handle;
        private int length;
        private boolean closed;

        private Buffer(int capacity, byte[] heap) {
            this.capacity = capacity;
            this.heap = heap;
        }

        public int capacity() { return capacity; }
        public synchronized int length() { ensureOpen(); return length; }
        public synchronized boolean isClosed() { return closed; }

        private void ensureOpen() {
            if (closed) throw new IllegalStateException("Closed Rustium buffer");
        }

        public boolean write(byte[] bytes) {
            return write(bytes, 0, bytes.length);
        }

        public synchronized boolean write(byte[] bytes, int offset, int count) {
            ensureOpen();
            Objects.checkFromIndexSize(offset, count, bytes.length);
            if (count > capacity) return false;
            length = 0;
            if (heap != null) {
                System.arraycopy(bytes, offset, heap, 0, count);
            } else if (!RustBridge.write(handle, bytes, offset, count)) {
                return false;
            }
            length = count;
            return true;
        }

        public boolean read(byte[] destination) {
            return read(destination, 0, destination.length);
        }

        public synchronized boolean read(byte[] destination, int offset, int count) {
            ensureOpen();
            Objects.checkFromIndexSize(offset, count, destination.length);
            if (count > length) return false;
            if (heap == null) return RustBridge.read(handle, destination, offset, count);
            System.arraycopy(heap, 0, destination, offset, count);
            return true;
        }

        /** Consumes remaining bytes on success. Do not mutate/free storage concurrently. */
        public synchronized boolean write(ByteBuffer src) {
            ensureOpen();
            int n = src.remaining();
            if (n > capacity) return false;
            int start = src.position();
            length = 0;
            if (heap != null) {
                src.get(heap, 0, n);
            } else if (src.isDirect()) {
                if (!RustBridge.transfer(handle, src, n, true)) return false;
                src.position(start + n);
            } else {
                if (!src.hasArray() || !write(src.array(), src.arrayOffset() + start, n)) return false;
                src.position(start + n);
            }
            length = n;
            return true;
        }

        /** Copies exactly length() bytes and advances the destination on success. */
        public synchronized boolean read(ByteBuffer dst) {
            ensureOpen();
            if (dst.isReadOnly() || length > dst.remaining()) return false;
            int start = dst.position();
            if (heap != null) {
                dst.put(heap, 0, length);
            } else if (dst.isDirect()) {
                if (!RustBridge.transfer(handle, dst, length, false)) return false;
                dst.position(start + length);
            } else {
                if (!dst.hasArray() || !read(dst.array(), dst.arrayOffset() + start, length)) return false;
                dst.position(start + length);
            }
            return true;
        }

        /** Raw LZ4 scratch output. Null leaves this input available for the original path. */
        public synchronized Buffer tryCompress() {
            ensureOpen();
            if (heap != null || length == 0 || length > MAX_INPUT) return null;
            int bound = RustBridge.compressionBound(length);
            return bound <= 0 ? null : transform(bound, false);
        }

        /** The expected size comes from the owner, never an unchecked allocation hint. */
        public synchronized Buffer tryDecompress(int expectedSize) {
            ensureOpen();
            if (heap != null || length == 0 || expectedSize <= 0 || expectedSize > MAX_INPUT) {
                return null;
            }
            return transform(expectedSize, true);
        }

        private Buffer transform(int size, boolean decode) {
            Buffer result = acquireRust(size);
            if (result == null) return null;
            boolean success = false;
            try {
                int written = decode
                        ? RustBridge.decompress(handle, length, result.handle)
                        : RustBridge.compress(handle, length, result.handle);
                if (written <= 0 || written > size || (decode && written != size)) return null;
                result.length = written;
                success = true;
                return result;
            } finally {
                if (!success) result.close();
            }
        }

        @Override
        public synchronized void close() {
            if (closed) return;
            closed = true;
            length = 0;
            if (heap != null) {
                heap = null;
                HEAP_BYTES.addAndGet(-capacity);
            } else {
                long id = handle;
                handle = 0;
                RustBridge.release(id);
            }
        }
    }
}
