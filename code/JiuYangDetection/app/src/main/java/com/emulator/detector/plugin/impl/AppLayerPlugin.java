package com.emulator.detector.plugin.impl;

import android.content.Context;

import com.emulator.detector.applayer.AppLayerDetector;
import com.emulator.detector.data.AppLayerData;
import com.emulator.detector.data.DetectionData;
import com.emulator.detector.plugin.BaseDetectionResult;
import com.emulator.detector.plugin.DetectionPlugin;
import com.emulator.detector.plugin.DetectionResult;
import com.emulator.detector.plugin.LayerQuickResult;

import java.util.Map;

/**
 * 应用层检测插件
 */
public class AppLayerPlugin implements DetectionPlugin {
    
    private AppLayerData detectionData;
    
    @Override
    public String getPluginName() {
        return "AppLayerDetector";
    }
    
    @Override
    public String getLayerName() {
        return "app_layer";
    }
    
    @Override
    public String getPluginVersion() {
        return "1.0.0";
    }
    
    @Override
    public String getPluginDescription() {
        return "应用层模拟器检测插件，包含7种检测方法";
    }
    
    @Override
    public DetectionResult execute(Context context) {
        long startTime = System.currentTimeMillis();
        
        try {
            // 调用现有的应用层检测
            AppLayerDetector.DetectionResult appResult = AppLayerDetector.runAllDetections(context);
            
            long endTime = System.currentTimeMillis();
            
            // 构建检测数据
            detectionData = new AppLayerData();
            detectionData.addData("detection_results", appResult.getAllDetectionData());
            detectionData.processData();
            
            // 构建检测结果
            return new AppLayerPluginResult(
                    appResult.isEmulator(),
                    appResult.getDetectionRate() * 100,
                    endTime - startTime,
                    appResult.getTotalCount(),
                    appResult.getPositiveCount(),
                    appResult.getDetections()
            );
        } catch (Exception e) {
            android.util.Log.e("AppLayerPlugin", "执行检测时出错: " + e.getMessage(), e);
            // 返回错误结果
            return new ErrorResult(e.getMessage(), System.currentTimeMillis() - startTime);
        }
    }
    
    @Override
    public DetectionResult executeQuick(Context context) {
        long startTime = System.currentTimeMillis();
        
        try {
            boolean appQuick = AppLayerDetector.quickDetect(context);
            
            return new LayerQuickResult(
                    appQuick,
                    "应用层",
                    System.currentTimeMillis() - startTime,
                    7,
                    appQuick ? 1 : 0
            );
        } catch (Exception e) {
            android.util.Log.e("AppLayerPlugin", "执行快速检测时出错: " + e.getMessage(), e);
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
            return "应用层检测出错: " + errorMessage;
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
            android.Manifest.permission.READ_PHONE_STATE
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
     * 应用层检测结果实现
     */
    private static class AppLayerPluginResult extends BaseDetectionResult {
        
        public AppLayerPluginResult(boolean isEmulator, float score, long detectionTime, 
                                  int detectionCount, int positiveCount, 
                                  Map<String, Boolean> detections) {
            super(isEmulator, score, detectionTime, detectionCount, positiveCount);
            
            // 添加检测详情
            addDetail("detections", detections);
        }
        
        @Override
        public String getSummary() {
            return "应用层检测: " + super.getSummary();
        }
    }
}
