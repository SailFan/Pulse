package com.pulse.executor;

import com.pulse.domain.Setting;
import com.pulse.repository.SettingRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 执行器路由：运行时动态选择 stub / http-injector，支持页面切换并持久化到 settings 表。
 * 切换只影响之后提交的任务，正在跑的不受影响。
 */
@Component
@RequiredArgsConstructor
public class ExecutorRouter implements InjectorExecutor {

    private final StubInjectorExecutor stub;
    private final HttpInjectorExecutor httpInjector;
    private final SettingRepository settingRepository;

    @Value("${pulse.executor.type:stub}")
    private String defaultType;

    private volatile String executorType;

    @PostConstruct
    public void init() {
        this.executorType = settingRepository.findById("executorType")
                .map(Setting::getValue)
                .filter(v -> !v.isBlank())
                .orElse(defaultType);
    }

    public String getExecutorType() {
        return executorType;
    }

    public void switchTo(String type) {
        this.executorType = normalize(type);
        settingRepository.save(new Setting("executorType", this.executorType));
    }

    @Override
    public ExecutionResult execute(RunRequest req, RunContext ctx) {
        if ("http-injector".equals(executorType)) {
            return httpInjector.execute(req, ctx);
        }
        return stub.execute(req, ctx);
    }

    private static String normalize(String type) {
        return "http-injector".equals(type) ? "http-injector" : "stub";
    }
}
