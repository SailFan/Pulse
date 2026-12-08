package com.pulse.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.domain.SystemSample;
import com.pulse.repository.SystemSampleRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 系统监控采集器：压测期间从 Prometheus 定时拉取被测系统指标，
 * 存入 system_samples（seq 对齐压测时序）。采集失败不影响压测主流程。
 */
@Component
@RequiredArgsConstructor
public class MonitorCollector {

    private final SystemSampleRepository systemSampleRepository;
    private final ObjectMapper objectMapper;

    /** 启动采集线程；无监控配置时返回 null。stopFlag 置 true 后线程退出。 */
    public Thread start(String taskId, String baseUrl, String queries, AtomicBoolean stopFlag) {
        if (baseUrl == null || baseUrl.isBlank() || queries == null || queries.isBlank()) {
            return null;
        }
        List<Query> list = parseQueries(queries);
        if (list.isEmpty()) {
            return null;
        }
        Thread t = new Thread(() -> collect(taskId, baseUrl, list, stopFlag), "monitor-" + taskId);
        t.setDaemon(true);
        t.start();
        return t;
    }

    private void collect(String taskId, String baseUrl, List<Query> queries, AtomicBoolean stopFlag) {
        RestTemplate rest = new RestTemplate();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(3000);
        rest.setRequestFactory(factory);
        long start = System.currentTimeMillis();
        int seq = 0;
        while (!stopFlag.get()) {
            for (Query q : queries) {
                double v = fetch(rest, baseUrl, q.expr());
                try {
                    systemSampleRepository.save(SystemSample.builder()
                            .id(UUID.randomUUID().toString())
                            .taskId(taskId)
                            .seq(seq)
                            .metric(q.name())
                            .value(v)
                            .build());
                } catch (Exception ignored) {
                    // 存储失败不中断采集
                }
            }
            sleepQuietly(5000);
            seq = (int) ((System.currentTimeMillis() - start) / 1000);
        }
    }

    private List<Query> parseQueries(String queries) {
        List<Query> list = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(queries);
            if (root.isArray()) {
                for (JsonNode n : root) {
                    String name = n.path("name").asText();
                    String expr = n.path("expr").asText();
                    if (!name.isBlank() && !expr.isBlank()) {
                        list.add(new Query(name, expr));
                    }
                }
            }
        } catch (Exception ignored) {
            // 查询配置非法则忽略
        }
        return list;
    }

    private double fetch(RestTemplate rest, String baseUrl, String expr) {
        try {
            String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/api/v1/query")
                    .queryParam("query", expr)
                    .toUriString();
            JsonNode root = rest.getForObject(url, JsonNode.class);
            if (root == null) {
                return 0;
            }
            JsonNode result = root.path("data").path("result");
            if (!result.isArray() || result.isEmpty()) {
                return 0;
            }
            JsonNode value = result.get(0).path("value");
            if (value.isArray() && value.size() >= 2) {
                return Double.parseDouble(value.get(1).asText());
            }
            return 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private record Query(String name, String expr) {
    }
}
