package com.emulator.detector.plugin.impl;

import android.content.Context;

import com.emulator.detector.data.DetectionData;
import com.emulator.detector.data.HardwareLayerData;
import com.emulator.detector.hardwarelayer.HardwareLayerDetector;
import com.emulator.detector.plugin.BaseDetectionResult;
import com.emulator.detector.plugin.DetectionPlugin;
import com.emulator.detector.plugin.DetectionResult;
import com.emulator.detector.plugin.LayerQuickResult;

import java.util.Map;

/**
 * 硬件层检测插件
 */
public class HardwareLayerPlugin implements DetectionPlugin {
    
    private HardwareLayerData detectionData;
    
    @Override
    public String getPluginName() {
        return "HardwareLayerDetector";
    }
    
    @Override
    public String getLayerName() {
        return "hardware_layer";
    }
    
    @Override
    public String getPluginVersion() {
        return "1.0.0";
    }
    
    @Override
    public String getPluginDescription() {
        return "硬件层模拟器检测插件，包含11种检测方法";
    }
    
    @Override
    public DetectionResult execute(Context context) {
        long startTime = System.currentTimeMillis();
        
        try {
            // 调用现有的硬件层检测
            HardwareLayerDetector.DetectionResult hardwareResult = HardwareLayerDetector.runAllDetections(context);
            
            long endTime = System.currentTimeMillis();
            
            // 构建检测数据
            detectionData = new HardwareLayerData();
            detectionData.addData("detection_results", hardwareResult.getAllDetectionData());
            detectionData.processData();
            
            // 构建检测结果
            return new HardwareLayerPluginResult(
                    hardwareResult.isEmulator(),
                    hardwareResult.getDetectionRate() * 100,
                    endTime - startTime,
                    hardwareResult.getTotalCount(),
                    hardwareResult.getPositiveCount(),
                    hardwareResult.getDetections()
            );
        } catch (Exception e) {
            android.util.Log.e("HardwareLayerPlugin", "执行检测时出错: " + e.getMessage(), e);
            // 返回错误结果
            return new ErrorResult(e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }
    
    @Override
    public DetectionResult executeQuick(Context context) {
        long startTime = System.currentTimeMillis();
        
        try {
            HardwareLayerDetector.DetectionResult hardwareQuick = HardwareLayerDetector.quickDetect(context);
            
            return new LayerQuickResult(
                    hardwareQuick.getPositiveCount() > 0,
                    "硬件层",
                    System.currentTimeMillis() - startTime,
                    hardwareQuick.getTotalCount(),
                    hardwareQuick.getPositiveCount()
            );
        } catch (Exception e) {
            android.util.Log.e("HardwareLayerPlugin", "执行快速检测时出错: " + e.getMessage(), e);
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
            return "硬件层检测出错: " + errorMessage;
        }
    }
    
    @Override
    public DetectionData getDetectionData() {
        return detectionData;
    }
    
    @Override
    public boolean requiresPermission() {
        return false;
    }
    
    @Override
    public String[] getRequiredPermissions() {
        return new String[0];
    }
    
    @Override
    public boolean hasPermission(Context context) {
        return true;
    }
    
    /**
     * 硬件层检测结果实现
     */
    private static class HardwareLayerPluginResult extends BaseDetectionResult {
        
        public HardwareLayerPluginResult(boolean isEmulator, float score, long detectionTime, 
                                       int detectionCount, int positiveCount, 
                                       Map<String, Boolean> detections) {
            super(isEmulator, score, detectionTime, detectionCount, positiveCount);
            
            // 添加检测详情
            addDetail("detections", detections);
        }
        
        @Override
        public String getSummary() {
            return "硬件层检测: " + super.getSummary();
        }
    }
}
