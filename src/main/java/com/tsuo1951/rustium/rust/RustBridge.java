package com.tsuo1951.rustium.rust;

import java.nio.ByteBuffer;

final class RustBridge {

    private RustBridge() {}

    static native int version();

    static native long allocatedBytes();

    static native int compress(
            ByteBuffer input,
            int inputSize,
            ByteBuffer output
    );

    static native int decompress(
            ByteBuffer input,
            int inputSize,
            ByteBuffer output
    );

    static native void trimMemory();
}
