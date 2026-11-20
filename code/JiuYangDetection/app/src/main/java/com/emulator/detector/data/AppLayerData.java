package com.emulator.detector.data;

/**
 * 应用层检测数据
 */
public class AppLayerData extends BaseDetectionData {
    
    public static final String DATA_TYPE = "app_layer";
    
    public AppLayerData() {
        super(DATA_TYPE);
    }
    
    @Override
    public void processData() {
        // 应用层数据处理逻辑
        // 可以在这里添加数据清洗、转换等操作
    }
}
