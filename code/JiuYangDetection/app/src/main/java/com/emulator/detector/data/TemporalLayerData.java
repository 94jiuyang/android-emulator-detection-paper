package com.emulator.detector.data;

/**
 * 时序层检测数据
 */
public class TemporalLayerData extends BaseDetectionData {
    
    public static final String DATA_TYPE = "temporal_layer";
    
    public TemporalLayerData() {
        super(DATA_TYPE);
    }
    
    @Override
    public void processData() {
        // 时序层数据处理逻辑
    }
}
