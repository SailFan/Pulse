package com.pulse.service;

import com.pulse.common.CronSupport;
import com.pulse.domain.TestPlan;
import com.pulse.repository.TestPlanRepository;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

/**
 * 轻量定时任务：每 30 秒轮询一次启用了定时的测试计划（仅 API / UI 类型），
 * 用上次触发时间 + Cron 计算下一次时间，到点触发一次，避免重复执行。
 */
@Component
@RequiredArgsConstructor
public class PlanScheduler {

    private static final Logger log = LoggerFactory.getLogger(PlanScheduler.class);

    private final TestPlanRepository testPlanRepository;
    private final TestPlanService testPlanService;

    /** 正在执行的计划，避免同一计划并发触发。 */
    private final Set<String> running = ConcurrentHashMap.newKeySet();

    @Scheduled(fixedDelay = 30_000, initialDelay = 15_000)
    public void tick() {
        Instant now = Instant.now();
        for (TestPlan tp : testPlanRepository.findAll()) {
            if (!Boolean.TRUE.equals(tp.getScheduleEnabled())
                    || tp.getScheduleCron() == null || tp.getScheduleCron().isBlank()) {
                continue;
            }
            try {
                CronExpression cron = CronSupport.parse(tp.getScheduleCron());
                Instant base = tp.getLastTriggeredAt() != null ? tp.getLastTriggeredAt() : tp.getCreatedAt();
                ZonedDateTime next = cron.next(base.atZone(ZoneId.systemDefault()));
                if (next == null || next.toInstant().isAfter(now)) {
                    continue;
                }
                if (!running.add(tp.getId())) {
                    continue;
                }
                // 多实例防重：原子抢占“上次触发时间”，抢到才执行
                Instant expected = tp.getLastTriggeredAt();
                int claimed = expected == null
                        ? testPlanRepository.claimIfNeverTriggered(tp.getId(), now)
                        : testPlanRepository.claimIfUnchanged(tp.getId(), now, expected);
                if (claimed == 0) {
                    running.remove(tp.getId());
                    continue;
                }
                try {
                    testPlanService.runScheduled(tp);
                    log.info("定时任务已触发：{}（cron={}）", tp.getName(), tp.getScheduleCron());
                } catch (Exception e) {
                    log.warn("定时任务执行失败：{} -> {}", tp.getName(), e.getMessage());
                } finally {
                    running.remove(tp.getId());
                }
            } catch (Exception e) {
                log.warn("Cron 解析失败：plan={}, cron={}, err={}",
                        tp.getId(), tp.getScheduleCron(), e.getMessage());
            }
        }
    }
}
