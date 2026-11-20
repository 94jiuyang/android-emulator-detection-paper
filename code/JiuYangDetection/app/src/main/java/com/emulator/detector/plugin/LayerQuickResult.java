package com.emulator.detector.plugin;

/**
 * 快速检测结果实现类
 * 用于承载各层快速检测的判决与名义指标数
 */
public class LayerQuickResult extends BaseDetectionResult {
    
    private final String summaryPrefix;
    
    public LayerQuickResult(boolean isEmulator, String summaryPrefix,
                            long detectionTime, int detectionCount, int positiveCount) {
        super(isEmulator, 0, detectionTime, detectionCount, positiveCount);
        this.summaryPrefix = summaryPrefix;
    }
    
    @Override
    public String getSummary() {
        return summaryPrefix + "快速检测: " + (isEmulator() ? "模拟器" : "正常");
    }
}
