package com.emulator.detector.datalayer;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * 数据管理器
 * 管理所有的数据提供者，提供统一的数据采集和查询接口
 */
public class DataManager {
    private static DataManager instance;
    private final List<DataProvider> dataProviders = new ArrayList<>();
    private DataModel dataModel;
    private boolean isInitialized = false;
    private long cacheTTL = 5000; // 默认缓存时间：5000毫秒
    private long lastCollectionTime = 0;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    
    /**
     * 获取单例实例
     * @return DataManager实例
     */
    public static synchronized DataManager getInstance() {
        if (instance == null) {
            instance = new DataManager();
        }
        return instance;
    }
    
    /**
     * 初始化数据管理器
     * @param context 上下文
     */
    public void initialize(Context context) {
        if (isInitialized) {
            return;
        }
        
        // 注册数据提供者
        dataProviders.add(new SystemPropertyDataProvider());
        dataProviders.add(new FileDataProvider());
        dataProviders.add(new NetworkDataProvider());
        dataProviders.add(new DeviceIdDataProvider());
        dataProviders.add(new AppDataProvider());
        
        // 初始化所有数据提供者
        for (DataProvider provider : dataProviders) {
            provider.initialize(context);
        }
        
        // 采集数据
        collectData(context);
        
        isInitialized = true;
    }
    
    /**
     * 采集数据
     * @param context 上下文
     */
    public void collectData(Context context) {
        lock.writeLock().lock();
        try {
            dataModel = new DataModel();
            
            // 调用所有数据提供者采集数据
            for (DataProvider provider : dataProviders) {
                provider.collectData(dataModel);
            }
            
            lastCollectionTime = System.currentTimeMillis();
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * 获取数据模型
     * @return 数据模型
     */
    public DataModel getDataModel() {
        lock.readLock().lock();
        try {
            // 检查缓存是否过期
            if (dataModel != null && System.currentTimeMillis() - lastCollectionTime < cacheTTL) {
                return dataModel;
            }
        } finally {
            lock.readLock().unlock();
        }
        
        // 缓存过期，重新采集数据
        return null;
    }
    
    /**
     * 获取数据
     * @param key 数据键
     * @return 数据值
     */
    public String getData(String key) {
        DataModel model = getDataModel();
        if (model == null) {
            return null;
        }
        return model.getData(key);
    }
    
    /**
     * 获取数据收集状态
     * @param key 数据键
     * @return 数据收集状态
     */
    public DataCollectionStatus getStatus(String key) {
        DataModel model = getDataModel();
        if (model == null) {
            return DataCollectionStatus.NOT_AVAILABLE;
        }
        return model.getStatus(key);
    }
    
    /**
     * 检查数据是否可用
     * @param key 数据键
     * @return 数据是否可用
     */
    public boolean isDataAvailable(String key) {
        DataModel model = getDataModel();
        if (model == null) {
            return false;
        }
        return model.isDataAvailable(key);
    }
    
    /**
     * 重新采集数据
     * @param context 上下文
     */
    public void refreshData(Context context) {
        collectData(context);
    }
    
    /**
     * 重新采集数据
     * @param context 上下文
     * @param force 是否强制刷新
     */
    public void refreshData(Context context, boolean force) {
        if (force) {
            collectData(context);
        } else {
            // 检查缓存是否过期
            boolean expired;
            lock.readLock().lock();
            try {
                expired = (dataModel == null || System.currentTimeMillis() - lastCollectionTime >= cacheTTL);
            } finally {
                lock.readLock().unlock();
            }
            if (expired) {
                collectData(context);
            }
        }
    }
    
    /**
     * 设置缓存时间
     * @param ttlMillis 缓存时间（毫秒）
     */
    public void setCacheTTL(long ttlMillis) {
        this.cacheTTL = ttlMillis;
    }
}
