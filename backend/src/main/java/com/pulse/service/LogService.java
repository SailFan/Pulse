package com.pulse.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * 任务控制台日志（内存缓冲）。生产环境应改为落盘 + 对象存储 + WebSocket 推送。
 */
@Service
public class LogService {

    private final Map<String, StringBuilder> buffers = new ConcurrentHashMap<>();

    public void append(String taskId, String line) {
        buffers.computeIfAbsent(taskId, k -> new StringBuilder()).append(line).append('\n');
    }

    public String get(String taskId) {
        StringBuilder sb = buffers.get(taskId);
        return sb == null ? "" : sb.toString();
    }

    public String tail(String taskId, int maxLines) {
        String all = get(taskId);
        if (maxLines <= 0 || all.isBlank()) {
            return all;
        }
        String[] lines = all.split("\n", -1);
        int from = Math.max(0, lines.length - maxLines);
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < lines.length; i++) {
            sb.append(lines[i]).append('\n');
        }
        return sb.toString();
    }
}
