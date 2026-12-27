package com.tsuo1951.rustium.rust;

public final class RustBridge {

    private RustBridge() {}

    static native int version();

    public static native boolean initializePool(
            long maxMemory,
            int bufferSize
    );

    public static native long acquire(int size);

    public static native void release(long handle);

    public static native long allocatedBytes();

    public static native long cachedBytes();

    public static native long activeBytes();

    public static native int availableBuffers();

    public static native long poolHits();

    public static native long poolMisses();

    public static native void trimMemory();

    public static native int compress(
            long sourceHandle,
            int sourceSize,
            long destinationHandle
    );

    public static native int decompress(
            long sourceHandle,
            int sourceSize,
            long destinationHandle
    );

    public static native boolean write(
            long handle,
            byte[] data,
            int offset,
            int length
    );

    public static native boolean read(
            long handle,
            byte[] data,
            int offset,
            int length
    );
}
