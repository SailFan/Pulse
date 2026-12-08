package com.pulse.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulse.common.ApiException;
import com.pulse.domain.MetricSample;
import com.pulse.domain.Report;
import com.pulse.domain.SystemSample;
import com.pulse.dto.ReportDtos.ErrorDetail;
import com.pulse.dto.ReportDtos.ErrorTimePoint;
import com.pulse.dto.ReportDtos.ReportResponse;
import com.pulse.dto.ReportDtos.SystemMetricPoint;
import com.pulse.dto.ReportDtos.SystemMetricSeries;
import com.pulse.dto.ReportDtos.TimeSeriesPoint;
import com.pulse.executor.ExecutionResult;
import com.pulse.executor.ExecutionResult.Metrics;
import com.pulse.executor.ExecutionResult.Sample;
import com.pulse.executor.ExecutionResult.SystemMetricSample;
import com.pulse.repository.MetricSampleRepository;
import com.pulse.repository.ReportRepository;
import com.pulse.repository.SystemSampleRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ReportRepository reportRepository;
    private final MetricSampleRepository metricSampleRepository;
    private final SystemSampleRepository systemSampleRepository;
    private final ObjectMapper objectMapper;

    @Value("${pulse.report.dir:./data/reports}")
    private String reportDir;

    public Report save(String taskId, Metrics m, String html, List<Sample> samples,
                       List<SystemMetricSample> systemMetrics,
                       List<ExecutionResult.ErrorDetail> errors,
                       List<ExecutionResult.ErrorTimePoint> errorTimeSeries) {
        Path dir = Path.of(reportDir, taskId);
        Path indexPath = dir.resolve("index.html");
        try {
            Files.createDirectories(dir);
            Files.writeString(indexPath, html == null ? "<html><body>无报告</body></html>" : html,
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("报告落盘失败: " + e.getMessage(), e);
        }
        Report r = Report.builder()
                .id(UUID.randomUUID().toString())
                .taskId(taskId)
                .minResponseTime(m.min()).meanResponseTime(m.mean())
                .p50(m.p50()).p90(m.p90()).p95(m.p95()).p99(m.p99()).maxResponseTime(m.max())
                .totalRequests(m.totalRequests()).successCount(m.successCount())
                .errorCount(m.errorCount()).errorRate(m.errorRate()).rps(m.rps())
                .summaryText(String.format("总请求 %d，成功率 %.2f%%，平均 %.1fms，p95 %.1fms，RPS %.1f",
                        m.totalRequests(), (1 - m.errorRate()) * 100, m.mean(), m.p95(), m.rps()))
                .errors(serializeErrors(errors))
                .errorTimeSeries(serializeTimeSeries(errorTimeSeries))
                .reportPath(indexPath.toString())
                .createdAt(Instant.now())
                .build();
        r = reportRepository.save(r);

        if (samples != null && !samples.isEmpty()) {
            List<MetricSample> rows = samples.stream()
                    .map(s -> MetricSample.builder()
                            .id(UUID.randomUUID().toString())
                            .taskId(taskId)
                            .seq(s.seq())
                            .activeUsers(s.activeUsers())
                            .rps(s.rps())
                            .latencyMs(s.latencyMs())
                            .errorRate(s.errorRate())
                            .build())
                    .toList();
            metricSampleRepository.saveAll(rows);
        }

        if (systemMetrics != null && !systemMetrics.isEmpty()) {
            List<SystemSample> sysRows = systemMetrics.stream()
                    .map(s -> SystemSample.builder()
                            .id(UUID.randomUUID().toString())
                            .taskId(taskId)
                            .seq(s.seq())
                            .metric(s.metric())
                            .value(s.value())
                            .build())
                    .toList();
            systemSampleRepository.saveAll(sysRows);
        }
        return r;
    }

    public ReportResponse get(String taskId) {
        Report r = findByTaskId(taskId);
        return new ReportResponse(r.getTaskId(),
                r.getMinResponseTime(), r.getMeanResponseTime(),
                r.getP50(), r.getP90(), r.getP95(), r.getP99(), r.getMaxResponseTime(),
                r.getTotalRequests(), r.getSuccessCount(), r.getErrorCount(),
                r.getErrorRate(), r.getRps(), r.getSummaryText(),
                deserializeErrors(r.getErrors()), deserializeTimeSeries(r.getErrorTimeSeries()), r.getCreatedAt());
    }

    public String getHtml(String taskId) {
        Report r = findByTaskId(taskId);
        try {
            return Files.readString(Path.of(r.getReportPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("报告读取失败: " + e.getMessage(), e);
        }
    }

    @org.springframework.transaction.annotation.Transactional
    public void deleteByTaskId(String taskId) {
        metricSampleRepository.deleteByTaskId(taskId);
        systemSampleRepository.deleteByTaskId(taskId);
        reportRepository.findByTaskId(taskId).ifPresent(r -> {
            try {
                Files.deleteIfExists(Path.of(r.getReportPath()));
            } catch (Exception ignored) {
                // 文件删除失败忽略
            }
            reportRepository.delete(r);
        });
    }

    public List<ErrorDetail> getErrors(String taskId) {
        Report r = findByTaskId(taskId);
        return deserializeErrors(r.getErrors());
    }

    public List<TimeSeriesPoint> getTimeSeries(String taskId) {
        findByTaskId(taskId);
        return metricSampleRepository.findByTaskIdOrderBySeqAsc(taskId).stream()
                .map(s -> new TimeSeriesPoint(s.getSeq(),
                        s.getActiveUsers() == null ? 0 : s.getActiveUsers(),
                        d(s.getRps()), d(s.getLatencyMs()), d(s.getErrorRate())))
                .toList();
    }

    public List<SystemMetricSeries> getSystemMetrics(String taskId) {
        findByTaskId(taskId);
        Map<String, List<SystemMetricPoint>> grouped = new LinkedHashMap<>();
        for (SystemSample s : systemSampleRepository.findByTaskIdOrderBySeqAsc(taskId)) {
            grouped.computeIfAbsent(s.getMetric(), k -> new ArrayList<>())
                    .add(new SystemMetricPoint(s.getSeq(), d(s.getValue())));
        }
        return grouped.entrySet().stream()
                .map(e -> new SystemMetricSeries(e.getKey(), e.getValue()))
                .toList();
    }

    private String serializeErrors(List<ExecutionResult.ErrorDetail> errors) {
        if (errors == null || errors.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(errors);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private String serializeTimeSeries(List<ExecutionResult.ErrorTimePoint> ts) {
        if (ts == null || ts.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(ts);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private List<ErrorTimePoint> deserializeTimeSeries(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<ErrorTimePoint>>() {
            });
        } catch (IOException e) {
            return List.of();
        }
    }

    private List<ErrorDetail> deserializeErrors(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<ErrorDetail>>() {
            });
        } catch (IOException e) {
            return List.of();
        }
    }

    private Report findByTaskId(String taskId) {
        return reportRepository.findByTaskId(taskId)
                .orElseThrow(() -> ApiException.notFound("报告不存在: " + taskId));
    }

    private static double d(Double v) {
        return v == null ? 0 : v;
    }
}
