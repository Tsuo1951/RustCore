package com.tsuo1951.rustium.rust;

import java.nio.ByteBuffer;

/** JNI ABI 2. Gameplay code should acquire a MemoryPool.Buffer instead. */
public final class RustBridge {
    private RustBridge() {}

    static native int version();
    public static native boolean initializePool(long budget, int maxInput);
    public static native long acquire(int size);
    public static native void release(long handle);
    public static native void trimMemory();
    public static native long allocatedBytes();
    public static native long activeBytes();
    public static native long cachedBytes();
    public static native int availableBuffers();
    public static native long poolHits();
    public static native long poolMisses();

    public static native int compressionBound(int size);
    public static native int compress(long source, int size, long destination);
    public static native int decompress(long source, int size, long destination);
    public static native boolean write(long handle, byte[] data, int offset, int length);
    public static native boolean read(long handle, byte[] data, int offset, int length);

    private static native boolean transferDirect(long handle, ByteBuffer bytes,
                                                  int offset, int length, boolean write);

    /** Exclusive, live Java storage only. No pointer is retained after return. */
    public static boolean transfer(long handle, ByteBuffer bytes, int length, boolean write) {
        if (!bytes.isDirect() || (!write && bytes.isReadOnly())
                || length < 0 || length > bytes.remaining()) return false;
        return transferDirect(handle, bytes, bytes.position(), length, write);
    }
}
