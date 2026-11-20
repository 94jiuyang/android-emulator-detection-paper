package com.emulator.detector.data;

import android.content.Context;
import android.util.Log;

import java.util.List;

/**
 * 数据管理类
 * 负责管理所有的数据存储和加载操作
 */
public class DataManager {
    
    private static final String TAG = "DataManager";
    private static DataManager instance;
    
    private final DataStorage storage;
    
    private DataManager(Context context) {
        // 使用文件存储实现
        this.storage = new FileDataStorage();
        this.storage.init(context);
    }
    
    public static DataManager getInstance(Context context) {
        if (instance == null) {
            synchronized (DataManager.class) {
                if (instance == null) {
                    instance = new DataManager(context.getApplicationContext());
                }
            }
        }
        return instance;
    }
    
    /**
     * 保存检测数据
     */
    public boolean saveDetectionData(DetectionData data) {
        Log.d(TAG, "保存检测数据: " + data.getDataType());
        return storage.saveData(data);
    }
    
    /**
     * 保存多个检测数据
     */
    public boolean saveDetectionDataList(List<DetectionData> dataList) {
        Log.d(TAG, "保存检测数据列表，共 " + dataList.size() + " 条数据");
        return storage.saveDataList(dataList);
    }
    
    /**
     * 加载检测数据
     */
    public DetectionData loadDetectionData(String dataId) {
        Log.d(TAG, "加载检测数据: " + dataId);
        return storage.loadData(dataId);
    }
    
    /**
     * 加载指定类型的所有检测数据
     */
    public List<DetectionData> loadDetectionDataByType(String dataType) {
        Log.d(TAG, "加载类型为 " + dataType + " 的检测数据");
        return storage.loadDataByType(dataType);
    }
    
    /**
     * 加载所有检测数据
     */
    public List<DetectionData> loadAllDetectionData() {
        Log.d(TAG, "加载所有检测数据");
        return storage.loadAllData();
    }
    
    /**
     * 删除检测数据
     */
    public boolean deleteDetectionData(String dataId) {
        Log.d(TAG, "删除检测数据: " + dataId);
        return storage.deleteData(dataId);
    }
    
    /**
     * 清空所有检测数据
     */
    public boolean clearAllDetectionData() {
        Log.d(TAG, "清空所有检测数据");
        return storage.clearAllData();
    }
    
    /**
     * 获取存储目录
     */
    public String getStorageDirectory() {
        return storage.getStorageDirectory();
    }
}
