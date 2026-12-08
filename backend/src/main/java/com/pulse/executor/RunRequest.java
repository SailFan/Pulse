package com.pulse.executor;

/**
 * 一次执行请求：脚本 + 环境 + 压力模型参数 + 测试数据，与执行器实现解耦。
 */
public record RunRequest(
        String taskId,
        String scriptContent,
        String scriptLang,
        String baseUrl,
        String headers,
        Integer connectTimeoutMs,
        Integer readTimeoutMs,
        String loadModel,
        int concurrency,
        int durationSeconds,
        int rampSeconds,
        Integer targetRps,
        Integer stepUsers,
        Integer stepDurationSeconds,
        String testDataContent,
        String testDataFormat,
        String feederStrategy) {
}
