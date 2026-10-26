package com.elfmcys.ysm.natives;

import com.elfmcys.ysm.util.Closeable;

import java.util.concurrent.atomic.AtomicBoolean;

public class NativeObject implements Closeable {
    private final long ptr;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public NativeObject(long ptr) {
        this.ptr = ptr;
    }

    public long get() {
        checkClosed();
        return ptr;
    }

    private void checkClosed() {
        if (closed.getAcquire()) {
            throw new IllegalStateException("Native object has been closed");
        }
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            nDestroy(ptr);
        }
    }

    // 上游 native 取消了 nShare（不透明指针改为 shared_ptr，由 native 侧共享），
    // Java 侧只用 nDestroy 释放。
    private static native void nDestroy(long ptr);
}
