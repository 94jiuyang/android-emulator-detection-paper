package com.emulator.detector.data;

/**
 * 硬件层检测数据
 */
public class HardwareLayerData extends BaseDetectionData {
    
    public static final String DATA_TYPE = "hardware_layer";
    
    public HardwareLayerData() {
        super(DATA_TYPE);
    }
    
    @Override
    public void processData() {
        // 硬件层数据处理逻辑
    }
}
