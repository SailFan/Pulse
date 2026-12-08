package com.pulse.injector;

import com.pulse.injector.dto.RunDtos.InjectorMetricPoint;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 心跳/信息接口：后端定时拉取，用于 Injector 管理页面展示在线状态与宿主机资源。
 */
@RestController
@RequestMapping("/api/info")
public class InjectorInfoController {

    private final InjectorMetricsCollector collector = new InjectorMetricsCollector();

    @GetMapping
    public Map<String, Object> info() {
        InjectorMetricPoint p = collector.sample(0);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", "UP");
        m.put("systemCpu", p.systemCpuLoad());
        m.put("processCpu", p.processCpuLoad());
        m.put("memUsedBytes", p.memUsedBytes());
        m.put("memTotalBytes", collector.memTotal());
        m.put("netRxBps", p.netRxBps());
        m.put("netTxBps", p.netTxBps());
        m.put("openFiles", p.openFiles());
        return m;
    }
}
