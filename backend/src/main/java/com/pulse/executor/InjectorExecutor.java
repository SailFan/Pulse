package com.pulse.executor;

/**
 * 执行层唯一抽象。实现：
 * <ul>
 *   <li>{@code StubInjectorExecutor}：默认，模拟执行，无 Docker 环境打通闭环。</li>
 *   <li>{@code HttpInjectorExecutor}：对接真实 injector 服务的 /api/run。</li>
 * </ul>
 * 通过 {@code pulse.executor.type} 切换。
 */
public interface InjectorExecutor {

    ExecutionResult execute(RunRequest request, RunContext context);
}
