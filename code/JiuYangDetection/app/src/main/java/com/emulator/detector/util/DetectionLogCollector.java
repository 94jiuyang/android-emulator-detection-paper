package com.emulator.detector.util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 检测日志收集器
 * 
 * <p>用于收集和管理检测过程中的日志信息，支持不同检测层的日志分类。</p>
 * 
 * @author JiuYang
 * @version 1.0.0
 * @since 2026-03-08
 */
public class DetectionLogCollector {
    
    /** 日志条目类 */
    public static class LogEntry {
        private final String layer;      // 检测层
        private final String tag;        // 日志标签
        private final String level;      // 日志级别
        private final String message;    // 日志内容
        private final long timestamp;    // 时间戳
        
        public LogEntry(String layer, String tag, String level, String message) {
            this.layer = layer;
            this.tag = tag;
            this.level = level;
            this.message = message;
            this.timestamp = System.currentTimeMillis();
        }
        
        public String getLayer() {
            return layer;
        }
        
        public String getTag() {
            return tag;
        }
        
        public String getLevel() {
            return level;
        }
        
        public String getMessage() {
            return message;
        }
        
        public long getTimestamp() {
            return timestamp;
        }
        
        @Override
        public String toString() {
            return "[" + level + "] " + tag + ": " + message;
        }
    }
    
    private static final DetectionLogCollector INSTANCE = new DetectionLogCollector();
    private final List<LogEntry> logs = new CopyOnWriteArrayList<>();
    
    private DetectionLogCollector() {
    }
    
    /**
     * 获取单例实例
     * 
     * @return 日志收集器实例
     */
    public static DetectionLogCollector getInstance() {
        return INSTANCE;
    }
    
    /**
     * 添加日志
     * 
     * @param layer 检测层
     * @param tag 日志标签
     * @param level 日志级别
     * @param message 日志内容
     */
    public void addLog(String layer, String tag, String level, String message) {
        logs.add(new LogEntry(layer, tag, level, message));
    }
    
    /**
     * 添加调试日志
     * 
     * @param layer 检测层
     * @param tag 日志标签
     * @param message 日志内容
     */
    public void d(String layer, String tag, String message) {
        addLog(layer, tag, "DEBUG", message);
    }
    
    /**
     * 添加信息日志
     * 
     * @param layer 检测层
     * @param tag 日志标签
     * @param message 日志内容
     */
    public void i(String layer, String tag, String message) {
        addLog(layer, tag, "INFO", message);
    }
    
    /**
     * 添加警告日志
     * 
     * @param layer 检测层
     * @param tag 日志标签
     * @param message 日志内容
     */
    public void w(String layer, String tag, String message) {
        addLog(layer, tag, "WARN", message);
    }
    
    /**
     * 添加错误日志
     * 
     * @param layer 检测层
     * @param tag 日志标签
     * @param message 日志内容
     */
    public void e(String layer, String tag, String message) {
        addLog(layer, tag, "ERROR", message);
    }
    
    /**
     * 获取所有日志
     * 
     * @return 日志列表
     */
    public List<LogEntry> getAllLogs() {
        return new ArrayList<>(logs);
    }
    
    /**
     * 根据检测层获取日志
     * 
     * @param layer 检测层
     * @return 该检测层的日志列表
     */
    public List<LogEntry> getLogsByLayer(String layer) {
        List<LogEntry> layerLogs = new ArrayList<>();
        for (LogEntry entry : logs) {
            if (layer.equals(entry.getLayer())) {
                layerLogs.add(entry);
            }
        }
        return layerLogs;
    }
    
    /**
     * 清空所有日志
     */
    public void clear() {
        logs.clear();
    }
    
    /**
     * 获取日志总数
     * 
     * @return 日志总数
     */
    public int size() {
        return logs.size();
    }
    
    /**
     * 检查是否有日志
     * 
     * @return 是否有日志
     */
    public boolean isEmpty() {
        return logs.isEmpty();
    }
}
