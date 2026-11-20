package com.emulator.detector.plugin;

import android.content.Context;

import com.emulator.detector.data.DetectionData;

/**
 * 检测插件接口
 * 定义了检测插件的基本方法
 */
public interface DetectionPlugin {
    
    /**
     * 获取插件名称
     */
    String getPluginName();
    
    /**
     * 获取插件版本
     */
    String getPluginVersion();
    
    /**
     * 获取插件描述
     */
    String getPluginDescription();
    
    /**
     * 获取插件所属检测层标识
     */
    String getLayerName();
    
    /**
     * 执行检测
     */
    DetectionResult execute(Context context);
    
    /**
     * 执行快速检测
     */
    DetectionResult executeQuick(Context context);
    
    /**
     * 获取检测数据
     */
    DetectionData getDetectionData();
    
    /**
     * 检查是否需要权限
     */
    boolean requiresPermission();
    
    /**
     * 获取所需权限
     */
    String[] getRequiredPermissions();
    
    /**
     * 检查权限是否已授予
     */
    boolean hasPermission(Context context);
}
