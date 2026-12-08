package com.pulse.common;

import org.springframework.scheduling.support.CronExpression;

/**
 * Cron 兼容：平台面向用户使用标准 5 段表达式（分 时 日 月 周），
 * Spring 的 CronExpression 需要 6 段（秒开头），这里统一补齐/解析。
 */
public final class CronSupport {

    private CronSupport() {
    }

    /** 5 段 -> 6 段（补秒=0）；6 段原样返回。 */
    public static String toSpring(String cron) {
        if (cron == null) {
            return null;
        }
        String c = cron.trim().replaceAll("\\s+", " ");
        if (c.isEmpty()) {
            return c;
        }
        return c.split(" ").length == 5 ? "0 " + c : c;
    }

    public static CronExpression parse(String cron) {
        return CronExpression.parse(toSpring(cron));
    }
}
