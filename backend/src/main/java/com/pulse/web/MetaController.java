package com.pulse.web;

import com.pulse.executor.ExecutorRouter;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/meta")
@RequiredArgsConstructor
public class MetaController {

    private final ExecutorRouter executorRouter;

    @GetMapping
    public Map<String, String> meta() {
        return Map.of("executorType", executorRouter.getExecutorType());
    }

    @PostMapping("/executor")
    public Map<String, String> switchExecutor(@RequestBody Map<String, String> body) {
        executorRouter.switchTo(body.get("executorType"));
        return Map.of("executorType", executorRouter.getExecutorType());
    }
}
