package com.pulse.injector;

import com.pulse.injector.dto.RunDtos.InjectorMetricPoint;
import oshi.SystemInfo;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;
import oshi.software.os.OSProcess;
import oshi.software.os.OperatingSystem;

/**
 * injector 自身资源采集（OSHI）：CPU / 内存 / 网卡速率 / 文件句柄，
 * 用于判断压测机是否先于被测系统到达瓶颈。
 */
public class InjectorMetricsCollector {

    private final HardwareAbstractionLayer hal;
    private final OperatingSystem os;
    private final int pid;

    private OSProcess prevProc;
    private long[] prevCpuTicks;
    private long prevRx = -1;
    private long prevTx = -1;
    private long prevNetTime = -1;

    public InjectorMetricsCollector() {
        SystemInfo si = new SystemInfo();
        this.hal = si.getHardware();
        this.os = si.getOperatingSystem();
        this.pid = os.getProcessId();
    }

    public InjectorMetricPoint sample(int seq) {
        long[] ticks = hal.getProcessor().getSystemCpuLoadTicks();
        double systemCpu = prevCpuTicks == null ? 0
                : clamp(hal.getProcessor().getSystemCpuLoadBetweenTicks(prevCpuTicks) * 100);
        prevCpuTicks = ticks;

        OSProcess proc = os.getProcess(pid);
        double processCpu = prevProc == null ? 0 : clamp(proc.getProcessCpuLoadBetweenTicks(prevProc) * 100);
        prevProc = proc;

        GlobalMemory mem = hal.getMemory();
        long memUsed = mem.getTotal() - mem.getAvailable();

        long[] net = netBps();
        long openFiles = proc.getOpenFiles();

        return new InjectorMetricPoint(seq, r1(systemCpu), r1(processCpu), memUsed,
                net[0], net[1], openFiles);
    }

    private long[] netBps() {
        long rx = 0;
        long tx = 0;
        for (NetworkIF nif : hal.getNetworkIFs()) {
            nif.updateAttributes();
            rx += nif.getBytesRecv();
            tx += nif.getBytesSent();
        }
        long now = System.currentTimeMillis();
        long[] result = {0L, 0L};
        if (prevRx >= 0 && now > prevNetTime) {
            double sec = (now - prevNetTime) / 1000.0;
            result[0] = (long) ((rx - prevRx) / sec);
            result[1] = (long) ((tx - prevTx) / sec);
        }
        prevRx = rx;
        prevTx = tx;
        prevNetTime = now;
        return result;
    }

    /** 宿主机内存总量。 */
    public long memTotal() {
        return hal.getMemory().getTotal();
    }

    private static double clamp(double v) {
        if (v < 0) {
            return 0;
        }
        return Math.min(v, 100);
    }

    private static double r1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
