package com.pulse.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CronSupportTest {

    @Test
    void fiveFieldCronGetsSecondsPrefix() {
        assertEquals("0 * * * * *", CronSupport.toSpring("* * * * *"));
        assertEquals("0 0 2 * * *", CronSupport.toSpring("0 2 * * *"));
    }

    @Test
    void sixFieldCronKeptAsIs() {
        assertEquals("0 2 * * * *", CronSupport.toSpring("0 2 * * * *"));
    }

    @Test
    void parseWorks() {
        assertNotNull(CronSupport.parse("*/5 * * * *"));
        assertNotNull(CronSupport.parse("0 9 * * 1-5"));
    }

    @Test
    void invalidCronRejected() {
        assertThrows(Exception.class, () -> CronSupport.parse("not a cron"));
    }
}
