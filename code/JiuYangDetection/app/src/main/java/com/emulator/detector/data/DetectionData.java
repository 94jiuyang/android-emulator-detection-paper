package com.emulator.detector.data;

import java.util.Map;

/**
 * 检测数据抽象接口
 * 定义了检测数据的基本结构和操作方法
 */
public interface DetectionData {
    
    /**
     * 获取数据类型
     */
    String getDataType();
    
    /**
     * 获取数据ID
     */
    String getDataId();
    
    /**
     * 获取原始数据
     */
    Map<String, Object> getRawData();
    
    /**
     * 获取处理后的数据
     */
    Map<String, Object> getProcessedData();
    
    /**
     * 设置数据
     */
    void setData(Map<String, Object> data);
    
    /**
     * 添加数据项
     */
    void addData(String key, Object value);
    
    /**
     * 检查是否包含某个数据项
     */
    boolean containsKey(String key);
    
    /**
     * 获取数据项
     */
    Object get(String key);
    
    /**
     * 转换为Map
     */
    Map<String, Object> toMap();
    
    /**
     * 转换为JSON
     */
    String toJson();
}
