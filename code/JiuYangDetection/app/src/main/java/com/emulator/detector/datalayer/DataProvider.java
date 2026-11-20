package com.emulator.detector.datalayer;

import android.content.Context;

/**
 * 数据提供者接口
 * 定义数据采集的方法
 */
public interface DataProvider {
    /**
     * 初始化数据提供者
     * @param context 上下文
     */
    void initialize(Context context);
    
    /**
     * 采集数据
     * @param model 数据模型
     */
    void collectData(DataModel model);
    
    /**
     * 检查权限
     * @param context 上下文
     * @return 是否有权限
     */
    boolean checkPermission(Context context);
}
