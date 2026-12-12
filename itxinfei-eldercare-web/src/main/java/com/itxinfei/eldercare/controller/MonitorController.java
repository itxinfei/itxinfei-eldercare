package com.itxinfei.eldercare.controller;

import com.itxinfei.eldercare.base.ResponseResult;
import com.itxinfei.eldercare.constant.UserCacheConstant;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.software.os.FileSystem;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * 系统监控接口（管理端）。
 * <p>
 * 提供 Redis / 服务器（CPU、内存、磁盘、JVM）/ 在线用户三个维度的实时监控数据，
 * 供前端监控面板展示。数据均只读，不暴露密钥等敏感信息。
 */
@Slf4j
@Api(tags = "系统监控")
@RestController
@RequestMapping("/monitor")
public class MonitorController {

    @Autowired
    private StringRedisTemplate redisTemplate;

    /**
     * Redis 监控：内存、键数量、连接数等。
     *
     * @return Redis 指标
     */
    @GetMapping("/redis")
    @ApiOperation("Redis 监控")
    public ResponseResult<Map<String, Object>> redisInfo() {
        Map<String, Object> result = new LinkedHashMap<>();
        redisTemplate.execute((RedisConnection connection) -> {
            // INFO 采集 server/memory/clients/stats 关键指标
            Properties info = connection.info("server,memory,clients,stats");
            result.put("info", parseRedisInfo(info));
            // 当前键数量
            Long dbSize = connection.dbSize();
            result.put("dbSize", dbSize == null ? 0L : dbSize);
            return null;
        });
        return ResponseResult.success(result);
    }

    /**
     * 服务器监控：CPU / 内存 / 磁盘 / JVM。
     *
     * @return 服务器指标
     */
    @GetMapping("/server")
    @ApiOperation("服务器监控")
    public ResponseResult<Map<String, Object>> serverInfo() {
        SystemInfo systemInfo = new SystemInfo();
        HardwareAbstractionLayer hal = systemInfo.getHardware();
        CentralProcessor processor = hal.getProcessor();
        GlobalMemory memory = hal.getMemory();

        Map<String, Object> result = new LinkedHashMap<>();

        // CPU
        Map<String, Object> cpu = new LinkedHashMap<>();
        cpu.put("name", processor.getProcessorIdentifier().getName());
        cpu.put("physicalCoreCount", processor.getPhysicalProcessorCount());
        cpu.put("logicalCoreCount", processor.getLogicalProcessorCount());
        cpu.put("load", processor.getSystemLoadAverage(1)[0]);
        cpu.put("usage", Math.round(processor.getSystemCpuLoad(1000) * 10000) / 100.0);
        result.put("cpu", cpu);

        // 内存
        Map<String, Object> mem = new LinkedHashMap<>();
        mem.put("total", memory.getTotal());
        mem.put("available", memory.getAvailable());
        mem.put("used", memory.getTotal() - memory.getAvailable());
        mem.put("usage", Math.round((memory.getTotal() - memory.getAvailable()) * 10000.0 / memory.getTotal()) / 100.0);
        result.put("memory", mem);

        // 磁盘
        Map<String, Object> disk = new LinkedHashMap<>();
        long totalSpace = 0;
        long usableSpace = 0;
        FileSystem fileSystem = systemInfo.getOperatingSystem().getFileSystem();
        for (OSFileStore store : fileSystem.getFileStores()) {
            totalSpace += store.getTotalSpace();
            usableSpace += store.getUsableSpace();
        }
        disk.put("total", totalSpace);
        disk.put("usable", usableSpace);
        disk.put("used", totalSpace - usableSpace);
        disk.put("usage", totalSpace == 0 ? 0 : Math.round((totalSpace - usableSpace) * 10000.0 / totalSpace) / 100.0);
        result.put("disk", disk);

        // JVM
        Map<String, Object> jvm = new LinkedHashMap<>();
        Runtime runtime = Runtime.getRuntime();
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heap = memoryMXBean.getHeapMemoryUsage();
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        jvm.put("name", runtimeMXBean.getVmName());
        jvm.put("version", runtimeMXBean.getSpecVersion());
        jvm.put("startTime", runtimeMXBean.getStartTime());
        jvm.put("uptime", runtimeMXBean.getUptime());
        jvm.put("heapUsed", heap.getUsed());
        jvm.put("heapMax", heap.getMax());
        jvm.put("heapUsage", heap.getMax() == 0 ? 0 : Math.round(heap.getUsed() * 10000.0 / heap.getMax()) / 100.0);
        jvm.put("threadCount", ManagementFactory.getThreadMXBean().getThreadCount());
        result.put("jvm", jvm);

        return ResponseResult.success(result);
    }

    /**
     * 在线用户：扫描 Redis 会话键统计。
     *
     * @return 在线用户信息
     */
    @GetMapping("/online-users")
    @ApiOperation("在线用户监控")
    public ResponseResult<Map<String, Object>> onlineUsers() {
        Map<String, Object> result = new LinkedHashMap<>();
        Set<String> keys = redisTemplate.keys(UserCacheConstant.USER_TOKEN + "*");
        result.put("onlineCount", keys == null ? 0 : keys.size());
        // 在线用户列表（键值即用户名）
        result.put("onlineUsers", keys == null ? new java.util.ArrayList<>() : keys);
        return ResponseResult.success(result);
    }

    /**
     * 解析 Redis INFO 返回的键值行。
     *
     * @param info Redis INFO 原始内容（Properties，每个键一行）
     * @return 指标 Map
     */
    private Map<String, Object> parseRedisInfo(Properties info) {
        Map<String, Object> map = new HashMap<>();
        if (info == null) {
            return map;
        }
        // Properties 中每项即 "key=value" 或 "key:value" 形式的 Redis INFO 行
        for (String key : info.stringPropertyNames()) {
            String value = info.getProperty(key);
            map.put(key, value);
        }
        return map;
    }

}
