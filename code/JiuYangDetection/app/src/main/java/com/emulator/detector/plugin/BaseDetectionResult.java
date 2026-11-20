package com.emulator.detector.plugin;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 基础检测结果实现类
 * 提供了DetectionResult接口的通用实现
 */
public abstract class BaseDetectionResult implements DetectionResult {
    
    protected final boolean isEmulator;
    protected final float score;
    protected final long detectionTime;
    protected final int detectionCount;
    protected final int positiveCount;
    protected final Map<String, Object> details;
    
    public BaseDetectionResult(boolean isEmulator, float score, long detectionTime, 
                              int detectionCount, int positiveCount) {
        this.isEmulator = isEmulator;
        this.score = score;
        this.detectionTime = detectionTime;
        this.detectionCount = detectionCount;
        this.positiveCount = positiveCount;
        this.details = new LinkedHashMap<>();
    }
    
    @Override
    public boolean isEmulator() {
        return isEmulator;
    }
    
    @Override
    public float getScore() {
        return score;
    }
    
    @Override
    public Map<String, Object> getDetails() {
        return details;
    }
    
    @Override
    public long getDetectionTime() {
        return detectionTime;
    }
    
    @Override
    public int getDetectionCount() {
        return detectionCount;
    }
    
    @Override
    public int getPositiveCount() {
        return positiveCount;
    }
    
    @Override
    public float getDetectionRate() {
        if (detectionCount == 0) {
            return 0;
        }
        return (float) positiveCount / detectionCount;
    }
    
    @Override
    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("检测结果: ").append(isEmulator ? "模拟器" : "正常");
        sb.append("，得分: ").append(score);
        sb.append("，耗时: ").append(detectionTime).append("ms");
        sb.append("，检测方法: ").append(positiveCount).append("/").append(detectionCount);
        return sb.toString();
    }
    
    public void addDetail(String key, Object value) {
        details.put(key, value);
    }
}
