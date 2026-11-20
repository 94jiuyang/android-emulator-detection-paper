package com.emulator.detector.plugin.impl;

import android.content.Context;

import com.emulator.detector.applayer.QuickTemporalTraceDetector;
import com.emulator.detector.data.DetectionData;
import com.emulator.detector.data.TemporalLayerData;
import com.emulator.detector.plugin.BaseDetectionResult;
import com.emulator.detector.plugin.DetectionPlugin;
import com.emulator.detector.plugin.DetectionResult;
import com.emulator.detector.plugin.LayerQuickResult;

import java.util.Map;

/**
 * 时序层检测插件
 */
public class TemporalLayerPlugin implements DetectionPlugin {
    
    private TemporalLayerData detectionData;
    
    @Override
    public String getPluginName() {
        return "TemporalLayerDetector";
    }
    
    @Override
    public String getLayerName() {
        return "temporal_layer";
    }
    
    @Override
    public String getPluginVersion() {
        return "1.0.0";
    }
    
    @Override
    public String getPluginDescription() {
        return "时序层模拟器检测插件，包含4种检测方法";
    }
    
    @Override
    public DetectionResult execute(Context context) {
        long startTime = System.currentTimeMillis();
        
        try {
            // 调用现有的时序层检测
            QuickTemporalTraceDetector detector = new QuickTemporalTraceDetector(context);
            QuickTemporalTraceDetector.DetectionResult temporalResult = detector.detect();
            
            long endTime = System.currentTimeMillis();
            
            // 构建检测数据
            detectionData = new TemporalLayerData();
            detectionData.setData(detector.getDetectionData());
            detectionData.processData();
            
            // 构建检测结果
            return new TemporalLayerPluginResult(
                    temporalResult.isEmulator(),
                    temporalResult.getRiskScore(),
                    endTime - startTime,
                    1, // 时序层综合评分为一项指标
                    temporalResult.isEmulator() ? 1 : 0,
                    detector.getConditionStatus(),
                    detector.getDetectionData()
            );
        } catch (Exception e) {
            android.util.Log.e("TemporalLayerPlugin", "执行检测时出错: " + e.getMessage(), e);
            // 返回错误结果
            return new ErrorResult(e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }
    
    @Override
    public DetectionResult executeQuick(Context context) {
        long startTime = System.currentTimeMillis();
        
        try {
            boolean temporalQuick = QuickTemporalTraceDetector.quickDetect(context);
            
            return new LayerQuickResult(
                    temporalQuick,
                    "时序层",
                    System.currentTimeMillis() - startTime,
                    1,
                    temporalQuick ? 1 : 0
            );
        } catch (Exception e) {
            android.util.Log.e("TemporalLayerPlugin", "执行快速检测时出错: " + e.getMessage(), e);
            return new ErrorResult(e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }
    
    /**
     * 错误结果实现
     */
    private static class ErrorResult implements DetectionResult {
        private final String errorMessage;
        private final long detectionTime;
        
        public ErrorResult(String errorMessage, long detectionTime) {
            this.errorMessage = errorMessage;
            this.detectionTime = detectionTime;
        }
        
        @Override
        public boolean isEmulator() {
            return false;
        }
        
        @Override
        public float getScore() {
            return 0;
        }
        
        @Override
        public java.util.Map<String, Object> getDetails() {
            java.util.Map<String, Object> details = new java.util.LinkedHashMap<>();
            details.put("error", errorMessage);
            return details;
        }
        
        @Override
        public long getDetectionTime() {
            return detectionTime;
        }
        
        @Override
        public int getDetectionCount() {
            return 0;
        }
        
        @Override
        public int getPositiveCount() {
            return 0;
        }
        
        @Override
        public float getDetectionRate() {
            return 0;
        }
        
        @Override
        public String getSummary() {
            return "时序层检测出错: " + errorMessage;
        }
    }
    
    @Override
    public DetectionData getDetectionData() {
        return detectionData;
    }
    
    @Override
    public boolean requiresPermission() {
        return true;
    }
    
    @Override
    public String[] getRequiredPermissions() {
        return new String[]{
            android.Manifest.permission.READ_EXTERNAL_STORAGE,
            android.Manifest.permission.READ_PHONE_STATE,
            android.Manifest.permission.READ_SMS,
            android.Manifest.permission.READ_CALL_LOG
        };
    }
    
    @Override
    public boolean hasPermission(Context context) {
        for (String permission : getRequiredPermissions()) {
            if (context.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }
    
    /**
     * 时序层检测结果实现
     */
    public static class TemporalLayerPluginResult extends BaseDetectionResult {
        
        private final Map<String, Boolean> conditions;
        private final Map<String, Object> temporalData;
        
        public TemporalLayerPluginResult(boolean isEmulator, float score, long detectionTime, 
                                       int detectionCount, int positiveCount, 
                                       Map<String, Boolean> conditions,
                                       Map<String, Object> temporalData) {
            super(isEmulator, score, detectionTime, detectionCount, positiveCount);
            
            this.conditions = conditions;
            this.temporalData = temporalData;
            
            // 添加检测详情
            addDetail("conditions", conditions);
        }
        
        public Map<String, Boolean> getConditions() {
            return conditions;
        }
        
        public Map<String, Object> getTemporalData() {
            return temporalData;
        }
        
        @Override
        public String getSummary() {
            return "时序层检测: " + super.getSummary();
        }
    }
}
