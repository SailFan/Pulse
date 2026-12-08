package com.pulse.executor;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * 执行上下文：日志回调、进度回调、停止标志。
 * 执行器在每次 tick 检查 {@link #isStopRequested()}，收到停止后尽快终止。
 */
public class RunContext {

    private final AtomicBoolean stopRequested = new AtomicBoolean(false);
    private final Consumer<String> logSink;
    private final IntConsumer progressSink;

    public RunContext(Consumer<String> logSink, IntConsumer progressSink) {
        this.logSink = logSink;
        this.progressSink = progressSink;
    }

    public void requestStop() {
        stopRequested.set(true);
    }

    public boolean isStopRequested() {
        return stopRequested.get();
    }

    public void log(String line) {
        logSink.accept(line);
    }

    public void progress(int percent) {
        progressSink.accept(percent);
    }
}
