package com.emulator.detector.data;

import android.content.Context;

import java.util.List;

/**
 * 数据存储接口
 * 定义了数据的存储和加载方法
 */
public interface DataStorage {
    
    /**
     * 初始化存储
     */
    void init(Context context);
    
    /**
     * 保存单个检测数据
     */
    boolean saveData(DetectionData data);
    
    /**
     * 保存多个检测数据
     */
    boolean saveDataList(List<DetectionData> dataList);
    
    /**
     * 加载检测数据
     */
    DetectionData loadData(String dataId);
    
    /**
     * 加载指定类型的所有数据
     */
    List<DetectionData> loadDataByType(String dataType);
    
    /**
     * 加载所有数据
     */
    List<DetectionData> loadAllData();
    
    /**
     * 删除数据
     */
    boolean deleteData(String dataId);
    
    /**
     * 清空所有数据
     */
    boolean clearAllData();
    
    /**
     * 获取存储目录
     */
    String getStorageDirectory();
}
