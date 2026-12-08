package com.pulse.web;

import com.pulse.dto.ReportDtos.ReportResponse;
import com.pulse.dto.ReportDtos.SystemMetricSeries;
import com.pulse.dto.ReportDtos.TimeSeriesPoint;
import com.pulse.service.ReportService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/{taskId}")
    public ReportResponse get(@PathVariable String taskId) {
        return reportService.get(taskId);
    }

    @GetMapping(value = "/{taskId}/html", produces = "text/html;charset=UTF-8")
    public String html(@PathVariable String taskId) {
        return reportService.getHtml(taskId);
    }

    @GetMapping("/{taskId}/timeseries")
    public List<TimeSeriesPoint> timeSeries(@PathVariable String taskId) {
        return reportService.getTimeSeries(taskId);
    }

    @GetMapping("/{taskId}/system-metrics")
    public List<SystemMetricSeries> systemMetrics(@PathVariable String taskId) {
        return reportService.getSystemMetrics(taskId);
    }
}
