package com.emulator.detector.datalayer;

import java.util.HashMap;
import java.util.Map;

/**
 * 统一数据模型
 * 包含所有检测所需字段，使用Map存储属性，便于扩展新属性
 * 每个数据项都有对应的CollectionStatus，检测方法可以据此判断数据是否可信
 */
public class DataModel {
    private final Map<String, String> data = new HashMap<>();
    private final Map<String, DataCollectionStatus> statusMap = new HashMap<>();
    
    /**
     * 设置数据
     * @param key 数据键
     * @param value 数据值
     * @param status 数据收集状态
     */
    public void setData(String key, String value, DataCollectionStatus status) {
        data.put(key, value);
        statusMap.put(key, status);
    }
    
    /**
     * 获取数据
     * @param key 数据键
     * @return 数据值
     */
    public String getData(String key) {
        return data.get(key);
    }
    
    /**
     * 获取数据收集状态
     * @param key 数据键
     * @return 数据收集状态
     */
    public DataCollectionStatus getStatus(String key) {
        return statusMap.get(key);
    }
    
    /**
     * 检查数据是否可用
     * @param key 数据键
     * @return 数据是否可用
     */
    public boolean isDataAvailable(String key) {
        DataCollectionStatus status = statusMap.get(key);
        return status != null && status == DataCollectionStatus.SUCCESS;
    }
    
    /**
     * 获取所有数据
     * @return 所有数据
     */
    public Map<String, String> getAllData() {
        return new HashMap<>(data);
    }
    
    /**
     * 获取所有数据状态
     * @return 所有数据状态
     */
    public Map<String, DataCollectionStatus> getAllStatus() {
        return new HashMap<>(statusMap);
    }
}
