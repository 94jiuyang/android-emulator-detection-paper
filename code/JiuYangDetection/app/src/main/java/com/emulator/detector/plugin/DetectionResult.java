package com.emulator.detector.plugin;

import java.util.Map;

/**
 * 检测结果接口
 * 定义了检测结果的基本方法
 */
public interface DetectionResult {
    
    /**
     * 获取检测结果是否为模拟器
     */
    boolean isEmulator();
    
    /**
     * 获取检测得分
     */
    float getScore();
    
    /**
     * 获取检测详情
     */
    Map<String, Object> getDetails();
    
    /**
     * 获取检测耗时
     */
    long getDetectionTime();
    
    /**
     * 获取检测方法数量
     */
    int getDetectionCount();
    
    /**
     * 获取阳性检测数量
     */
    int getPositiveCount();
    
    /**
     * 获取检测率
     */
    float getDetectionRate();
    
    /**
     * 获取检测摘要
     */
    String getSummary();
}
