package com.pulse.service;

import com.pulse.common.ApiException;
import com.pulse.domain.Injector;
import com.pulse.dto.InjectorDtos.CreateInjectorRequest;
import com.pulse.dto.InjectorDtos.InjectorResponse;
import com.pulse.repository.InjectorRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class InjectorService {

    private final InjectorRepository injectorRepository;

    private final RestTemplate rest;

    public InjectorService(InjectorRepository injectorRepository) {
        this.injectorRepository = injectorRepository;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(3000);
        f.setReadTimeout(3000);
        this.rest = new RestTemplate(f);
    }

    public List<InjectorResponse> list() {
        return injectorRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    public InjectorResponse create(CreateInjectorRequest req) {
        Injector inj = Injector.builder()
                .id(UUID.randomUUID().toString())
                .name(req.name())
                .baseUrl(normalizeUrl(req.baseUrl()))
                .status("OFFLINE")
                .createdAt(Instant.now())
                .build();
        inj = injectorRepository.save(inj);
        heartbeat(inj);
        return toResponse(injectorRepository.save(inj));
    }

    public InjectorResponse update(String id, CreateInjectorRequest req) {
        Injector inj = injectorRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Injector 不存在: " + id));
        inj.setName(req.name());
        inj.setBaseUrl(normalizeUrl(req.baseUrl()));
        return toResponse(injectorRepository.save(inj));
    }

    public void delete(String id) {
        Injector inj = injectorRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Injector 不存在: " + id));
        injectorRepository.delete(inj);
    }

    /** 执行器用：选一个在线 injector 的地址，否则回退到默认配置。 */
    public String resolveBaseUrl(String fallback) {
        return injectorRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(i -> "ONLINE".equals(i.getStatus()))
                .map(Injector::getBaseUrl)
                .findFirst()
                .orElse(fallback);
    }

    /** 定时心跳：每 10 秒拉取各 injector 的 /api/info，更新在线状态和宿主机资源。 */
    @Scheduled(fixedRate = 10_000, initialDelay = 5_000)
    public void heartbeatAll() {
        for (Injector inj : injectorRepository.findAll()) {
            heartbeat(inj);
            injectorRepository.save(inj);
        }
    }

    @SuppressWarnings("unchecked")
    private void heartbeat(Injector inj) {
        try {
            Map<String, Object> info = rest.getForObject(inj.getBaseUrl() + "/api/info", Map.class);
            if (info != null) {
                inj.setStatus("ONLINE");
                inj.setLastHeartbeat(Instant.now());
                inj.setSystemCpu(num(info.get("systemCpu")));
                inj.setProcessCpu(num(info.get("processCpu")));
                inj.setMemUsedBytes(lng(info.get("memUsedBytes")));
                inj.setMemTotalBytes(lng(info.get("memTotalBytes")));
                inj.setNetRxBps(lng(info.get("netRxBps")));
                inj.setNetTxBps(lng(info.get("netTxBps")));
                inj.setOpenFiles(lng(info.get("openFiles")));
                return;
            }
        } catch (Exception e) {
            // 不可达 → 离线
        }
        inj.setStatus("OFFLINE");
    }

    private static String normalizeUrl(String url) {
        String u = url.trim();
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }

    private static Double num(Object v) {
        return v instanceof Number n ? n.doubleValue() : null;
    }

    private static Long lng(Object v) {
        return v instanceof Number n ? n.longValue() : null;
    }

    private InjectorResponse toResponse(Injector i) {
        return new InjectorResponse(i.getId(), i.getName(), i.getBaseUrl(), i.getStatus(),
                i.getLastHeartbeat(), i.getSystemCpu(), i.getProcessCpu(),
                i.getMemUsedBytes(), i.getMemTotalBytes(), i.getNetRxBps(), i.getNetTxBps(),
                i.getOpenFiles(), i.getCreatedAt());
    }
}
