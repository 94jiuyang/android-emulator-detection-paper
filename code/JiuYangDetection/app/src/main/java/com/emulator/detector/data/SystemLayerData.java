package com.emulator.detector.data;

/**
 * 系统层检测数据
 */
public class SystemLayerData extends BaseDetectionData {
    
    public static final String DATA_TYPE = "system_layer";
    
    public SystemLayerData() {
        super(DATA_TYPE);
    }
    
    @Override
    public void processData() {
        // 系统层数据处理逻辑
    }
}
