package com.emulator.detector;

import android.content.Context;
import android.util.Log;

import com.emulator.detector.data.DataStorage;
import com.emulator.detector.data.DetectionData;
import com.emulator.detector.data.FileDataStorage;
import com.emulator.detector.plugin.DetectionPlugin;
import com.emulator.detector.plugin.DetectionResult;
import com.emulator.detector.plugin.PluginManager;
import com.emulator.detector.permission.PermissionManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模拟器检测统一管理类
 * 
 * <p>该类整合了应用层、系统层和硬件层三个检测层的检测功能，
 * 提供统一的接口进行综合检测或单独检测某一层。</p>
 * 
 * <h2>功能特性：</h2>
 * <ul>
 *   <li>应用层检测 - 7种检测方法</li>
 *   <li>系统层检测 - 18种检测方法</li>
 *   <li>硬件层检测 - 11种检测方法</li>
 *   <li>综合检测 - 一次性检测所有三层</li>
 * </ul>
 * 
 * @author JiuYang
 * @version 2.0.0
 */
public class EmulatorDetectorManager {
    
    private static final String TAG = "EmulatorDetectorManager";
    
    // 检测层类型
    public enum DetectionLayer {
        APP_LAYER("应用层", 7),
        SYSTEM_LAYER("系统层", 17),
        HARDWARE_LAYER("硬件层", 11),
        TEMPORAL_TRACE("时序层", 1),
        ALL("全部检测", 36);
        
        private final String displayName;
        private final int detectionCount;
        
        DetectionLayer(String displayName, int detectionCount) {
            this.displayName = displayName;
            this.detectionCount = detectionCount;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public int getDetectionCount() {
            return detectionCount;
        }
    }
    
    // 检测结果封装类
    public static class ComprehensiveResult {
        public final DetectionLayer layer;
        public final Object result;
        public final long detectionTime;
        public final boolean isEmulator;
        
        public ComprehensiveResult(DetectionLayer layer, Object result, long detectionTime) {
            this.layer = layer;
            this.result = result;
            this.detectionTime = detectionTime;
            this.isEmulator = detectIsEmulator(result);
        }
        
        private boolean detectIsEmulator(Object result) {
            if (result instanceof DetectionResult) {
                return ((DetectionResult) result).isEmulator();
            } else if (result instanceof AllLayersResult) {
                return ((AllLayersResult) result).isEmulator();
            }
            return false;
        }
    }
    
    /**
     * 私有构造方法，防止实例化
     */
    private EmulatorDetectorManager() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
    
    // ==================== 综合检测方法 ====================
    
    /**
     * 执行综合检测（检测所有四层）
     * 
     * @param context 上下文对象
     * @return ComprehensiveResult 包含四层检测结果的综合结果
     */
    public static ComprehensiveResult detectAll(Context context) {
        Log.d(TAG, "开始执行综合检测");
        long startTime = System.currentTimeMillis();
        
        // 采集层：填充统一数据模型
        com.emulator.detector.datalayer.DataManager.getInstance().initialize(context);
        
        PluginManager pluginManager = PluginManager.getInstance(context);
        List<DetectionPlugin> plugins = pluginManager.getAllPlugins();
        
        List<DetectionResult> results = new ArrayList<>();
        
        // 执行所有插件的检测
        for (DetectionPlugin plugin : plugins) {
            try {
                // 检查权限
                if (!plugin.hasPermission(context)) {
                    Log.w(TAG, "插件 " + plugin.getPluginName() + " 权限不足");
                    results.add(new PermissionDeniedResult(plugin.getRequiredPermissions()));
                    continue;
                }
                
                DetectionResult result = plugin.execute(context);
                results.add(result);
                
                // 持久化该层的采集快照
                persistSnapshot(plugin, context);
            } catch (Exception e) {
                Log.e(TAG, "执行插件 " + plugin.getPluginName() + " 时出错: " + e.getMessage(), e);
                results.add(new ErrorResult(plugin.getPluginName() + ": " + e.getMessage()));
            }
        }
        
        long endTime = System.currentTimeMillis();
        
        // 创建综合结果
        ComprehensiveResult combinedResult = new ComprehensiveResult(
            DetectionLayer.ALL,
            new AllLayersResult(results, plugins),
            endTime - startTime
        );
        
        return combinedResult;
    }
    
    /**
     * 持久化插件采集到的数据快照
     */
    private static void persistSnapshot(DetectionPlugin plugin, Context context) {
        try {
            DataStorage storage = new FileDataStorage();
            storage.init(context);
            DetectionData data = plugin.getDetectionData();
            if (data != null) {
                storage.saveData(data);
            }
        } catch (Exception e) {
            Log.w(TAG, "保存 " + plugin.getPluginName() + " 快照失败: " + e.getMessage());
        }
    }
    
    /**
     * 执行指定层的检测
     * 
     * @param context 上下文对象
     * @param layer 检测层类型
     * @return ComprehensiveResult 检测结果
     */
    public static ComprehensiveResult detectByLayer(Context context, DetectionLayer layer) {
        Log.d(TAG, "开始执行" + layer.getDisplayName() + "检测");
        long startTime = System.currentTimeMillis();
        
        PluginManager pluginManager = PluginManager.getInstance(context);
        DetectionPlugin plugin = getPluginByLayer(pluginManager, layer);
        
        Object result;
        if (plugin != null) {
            try {
                // 检查权限
                if (!plugin.hasPermission(context)) {
                    Log.w(TAG, "插件 " + plugin.getPluginName() + " 权限不足，无法执行检测");
                    // 返回权限不足的结果
                    result = new PermissionDeniedResult(plugin.getRequiredPermissions());
                } else {
                    result = plugin.execute(context);
                }
            } catch (Exception e) {
                Log.e(TAG, "执行插件 " + plugin.getPluginName() + " 时出错: " + e.getMessage(), e);
                result = new ErrorResult(e.getMessage());
            }
        } else {
            result = detectAll(context).result;
        }
        
        long endTime = System.currentTimeMillis();
        return new ComprehensiveResult(layer, result, endTime - startTime);
    }
    
    /**
     * 快速检测（使用各层的快速检测方法）
     * 
     * @param context 上下文对象
     * @return ComprehensiveResult 快速检测结果
     */
    public static ComprehensiveResult quickDetect(Context context) {
        Log.d(TAG, "开始执行快速检测");
        long startTime = System.currentTimeMillis();
        
        PluginManager pluginManager = PluginManager.getInstance(context);
        List<DetectionPlugin> plugins = pluginManager.getAllPlugins();
        
        List<DetectionResult> results = new ArrayList<>();
        
        // 执行所有插件的快速检测
        for (DetectionPlugin plugin : plugins) {
            try {
                // 检查权限
                if (!plugin.hasPermission(context)) {
                    Log.w(TAG, "插件 " + plugin.getPluginName() + " 权限不足");
                    results.add(new PermissionDeniedResult(plugin.getRequiredPermissions()));
                    continue;
                }
                
                DetectionResult result = plugin.executeQuick(context);
                results.add(result);
            } catch (Exception e) {
                Log.e(TAG, "执行插件 " + plugin.getPluginName() + " 快速检测时出错: " + e.getMessage(), e);
                results.add(new ErrorResult(plugin.getPluginName() + ": " + e.getMessage()));
            }
        }
        
        long endTime = System.currentTimeMillis();
        
        QuickResult quickResult = new QuickResult(results);
        return new ComprehensiveResult(DetectionLayer.ALL, quickResult, endTime - startTime);
    }
    
    // ==================== 辅助方法 ====================
    
    /**
     * 根据检测层获取对应的插件
     */
    private static DetectionPlugin getPluginByLayer(PluginManager pluginManager, DetectionLayer layer) {
        switch (layer) {
            case APP_LAYER:
                return pluginManager.getPluginByName("AppLayerDetector");
            case SYSTEM_LAYER:
                return pluginManager.getPluginByName("SystemLayerDetector");
            case HARDWARE_LAYER:
                return pluginManager.getPluginByName("HardwareLayerDetector");
            case TEMPORAL_TRACE:
                return pluginManager.getPluginByName("TemporalLayerDetector");
            default:
                return null;
        }
    }
    
    // ==================== 结果内部类 ====================
    
    /**
     * 多层综合检测结果
     */
    public static class AllLayersResult {
        private final List<DetectionResult> results;
        private final Map<String, DetectionResult> layerResults;
        private DetectionResult appResult;
        private DetectionResult systemResult;
        private DetectionResult hardwareResult;
        private DetectionResult temporalResult;
        
        public AllLayersResult(List<DetectionResult> results, List<DetectionPlugin> plugins) {
            this.results = results;
            this.layerResults = new LinkedHashMap<>();
            // 按插件所属层分类结果
            int index = 0;
            for (DetectionPlugin plugin : plugins) {
                if (index >= results.size()) {
                    break;
                }
                DetectionResult result = results.get(index);
                index++;
                if (result == null) {
                    continue;
                }
                layerResults.put(plugin.getLayerName(), result);
                switch (plugin.getLayerName()) {
                    case "app_layer":
                        this.appResult = result;
                        break;
                    case "system_layer":
                        this.systemResult = result;
                        break;
                    case "hardware_layer":
                        this.hardwareResult = result;
                        break;
                    case "temporal_layer":
                        this.temporalResult = result;
                        break;
                    default:
                        break;
                }
            }
        }
        
        public Map<String, DetectionResult> getLayerResults() {
            return layerResults;
        }
        
        public DetectionResult getLayerResult(String layerName) {
            return layerResults.get(layerName);
        }
        
        public DetectionResult getAppResult() {
            return appResult;
        }
        
        public DetectionResult getSystemResult() {
            return systemResult;
        }
        
        public DetectionResult getHardwareResult() {
            return hardwareResult;
        }
        
        public DetectionResult getTemporalResult() {
            return temporalResult;
        }
        
        /**
         * 判断是否为模拟器
         * 
         * 判定逻辑：检测方法超过13个阳性（总数的33.3%）即为模拟器
         */
        public boolean isEmulator() {
            return getTotalPositiveCount() > 13;
        }
        
        /**
         * 获取总阳性数
         */
        public int getTotalPositiveCount() {
            int count = 0;
            for (DetectionResult result : results) {
                count += result.getPositiveCount();
            }
            return count;
        }
        
        /**
         * 获取总检测数
         */
        public int getTotalDetectionCount() {
            return DetectionLayer.ALL.getDetectionCount();
        }
        
        /**
         * 获取检测阳性率
         */
        public float getDetectionRate() {
            int total = getTotalDetectionCount();
            if (total == 0) return 0f;
            return (float) getTotalPositiveCount() / total;
        }
        
        /**
         * 获取各层详细结果摘要
         */
        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== 综合检测结果 ===\n");
            
            for (DetectionResult result : results) {
                sb.append(result.getSummary()).append("\n");
            }
            
            sb.append(String.format("总计: 阳性 %d/%d (%.1f%%), 判定: %s",
                getTotalPositiveCount(),
                getTotalDetectionCount(),
                getDetectionRate() * 100,
                isEmulator() ? "模拟器" : "正常"));
            return sb.toString();
        }
    }
    
    /**
     * 快速检测结果
     */
    public static class QuickResult {
        private final List<DetectionResult> results;
        
        public QuickResult(List<DetectionResult> results) {
            this.results = results;
        }
        
        public boolean isEmulator() {
            for (DetectionResult result : results) {
                if (result.isEmulator()) {
                    return true;
                }
            }
            return false;
        }
        
        public int getPositiveLayerCount() {
            int count = 0;
            for (DetectionResult result : results) {
                if (result.isEmulator()) {
                    count++;
                }
            }
            return count;
        }
    }
    
    /**
     * 权限不足结果
     */
    public static class PermissionDeniedResult implements DetectionResult {
        private final String[] missingPermissions;
        
        public PermissionDeniedResult(String[] missingPermissions) {
            this.missingPermissions = missingPermissions;
        }
        
        @Override
        public boolean isEmulator() {
            return false;
        }
        
        @Override
        public float getScore() {
            return 0;
        }
        
        @Override
        public Map<String, Object> getDetails() {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("error", "权限不足");
            details.put("missing_permissions", missingPermissions);
            return details;
        }
        
        @Override
        public long getDetectionTime() {
            return 0;
        }
        
        @Override
        public int getDetectionCount() {
            return 0;
        }
        
        @Override
        public int getPositiveCount() {
            return 0;
        }
        
        @Override
        public float getDetectionRate() {
            return 0;
        }
        
        @Override
        public String getSummary() {
            return "权限不足，无法执行检测";
        }
    }
    
    /**
     * 错误结果
     */
    public static class ErrorResult implements DetectionResult {
        private final String errorMessage;
        
        public ErrorResult(String errorMessage) {
            this.errorMessage = errorMessage;
        }
        
        @Override
        public boolean isEmulator() {
            return false;
        }
        
        @Override
        public float getScore() {
            return 0;
        }
        
        @Override
        public Map<String, Object> getDetails() {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("error", errorMessage);
            return details;
        }
        
        @Override
        public long getDetectionTime() {
            return 0;
        }
        
        @Override
        public int getDetectionCount() {
            return 0;
        }
        
        @Override
        public int getPositiveCount() {
            return 0;
        }
        
        @Override
        public float getDetectionRate() {
            return 0;
        }
        
        @Override
        public String getSummary() {
            return "检测过程中出错: " + errorMessage;
        }
    }
    
    /**
     * 保存详细数据集到 JSON 文件
     * 
     * @param context 上下文对象
     * @return 保存的文件路径，如果保存失败返回 null
     */
    public static String saveDetailedDatasetToFile(Context context) {
        return saveDetailedDatasetToFile(context, null);
    }
    
    /**
     * 保存详细数据集到 JSON 文件
     * 
     * @param context 上下文对象
     * @param customFileName 自定义文件名（不含扩展名），如果为 null 则使用默认命名
     * @return 保存的文件路径，如果保存失败返回 null
     */
    public static String saveDetailedDatasetToFile(Context context, String customFileName) {
        Log.d(TAG, "开始保存详细数据集到文件...");
        
        try {
            ComprehensiveResult comprehensive = detectAll(context);
            AllLayersResult allResult = (AllLayersResult) comprehensive.result;
            
            DetailedDataset dataset = buildDetailedDataset(allResult);
            String jsonContent = dataset.toJson();
            
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss");
            String timestamp = sdf.format(new java.util.Date());
            
            String fileName = (customFileName != null && !customFileName.isEmpty())
                    ? customFileName + ".json"
                    : "emulator_detection_" + timestamp + ".json";
            
            java.io.File outputDir = getReportsFile(context);
            if (!outputDir.exists()) {
                outputDir.mkdirs();
            }
            
            java.io.File outputFile = new java.io.File(outputDir, fileName);
            java.io.FileWriter writer = new java.io.FileWriter(outputFile);
            writer.write(jsonContent);
            writer.close();
            
            Log.d(TAG, "详细数据集已保存到: " + outputFile.getAbsolutePath());
            return outputFile.getAbsolutePath();
        } catch (Exception e) {
            Log.e(TAG, "保存详细数据集失败: " + e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 获取检测报告保存目录
     * 
     * @param context 上下文对象
     * @return 报告保存目录的路径
     */
    public static String getReportsDirectory(Context context) {
        return getReportsFile(context).getAbsolutePath();
    }
    
    private static java.io.File getReportsFile(Context context) {
        boolean isExternal = android.os.Environment.getExternalStorageState()
                .equals(android.os.Environment.MEDIA_MOUNTED);
        if (isExternal) {
            return new java.io.File(context.getExternalFilesDir(null), "detection_reports");
        }
        return new java.io.File(context.getFilesDir(), "detection_reports");
    }
    
    // ==================== 详细数据集构建 ====================
    
    /**
     * 详细数据集
     */
    public static class DetailedDataset {
        private Map<String, Object> deviceInfo = new LinkedHashMap<>();
        private Map<String, Object> appLayer = new LinkedHashMap<>();
        private Map<String, Object> systemLayer = new LinkedHashMap<>();
        private Map<String, Object> hardwareLayer = new LinkedHashMap<>();
        private Map<String, Object> temporalTrace = new LinkedHashMap<>();
        private Map<String, Object> decisionModule = new LinkedHashMap<>();
        private Map<String, Object> uiDisplay = new LinkedHashMap<>();
        
        public void setDeviceInfo(Map<String, Object> deviceInfo) {
            this.deviceInfo = deviceInfo;
        }
        
        public void setAppLayer(Map<String, Object> appLayer) {
            this.appLayer = appLayer;
        }
        
        public void setSystemLayer(Map<String, Object> systemLayer) {
            this.systemLayer = systemLayer;
        }
        
        public void setHardwareLayer(Map<String, Object> hardwareLayer) {
            this.hardwareLayer = hardwareLayer;
        }
        
        public void setTemporalTrace(Map<String, Object> temporalTrace) {
            this.temporalTrace = temporalTrace;
        }
        
        public void setDecisionModule(Map<String, Object> decisionModule) {
            this.decisionModule = decisionModule;
        }
        
        public void setUiDisplay(Map<String, Object> uiDisplay) {
            this.uiDisplay = uiDisplay;
        }
        
        public Map<String, Object> getTemporalTrace() {
            return temporalTrace;
        }
        
        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("device_info", deviceInfo);
            result.put("app_layer", appLayer);
            result.put("system_layer", systemLayer);
            result.put("hardware_layer", hardwareLayer);
            result.put("temporal_trace", temporalTrace);
            result.put("decision_module", decisionModule);
            result.put("ui_display", uiDisplay);
            return result;
        }
        
        public String toJson() {
            return toJsonInternal(toMap());
        }
        
        private String toJsonInternal(Map<String, Object> map) {
            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            int count = 0;
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                count++;
                sb.append("  \"").append(entry.getKey()).append("\": ");
                sb.append(valueToJson(entry.getValue(), 1));
                if (count < map.size()) {
                    sb.append(",");
                }
                sb.append("\n");
            }
            sb.append("}");
            return sb.toString();
        }
        
        private String valueToJson(Object value, int indent) {
            String indentStr = "";
            for (int i = 0; i < indent; i++) {
                indentStr += "  ";
            }
            
            if (value == null) {
                return "null";
            } else if (value instanceof Map) {
                Map<?, ?> mapValue = (Map<?, ?>) value;
                if (mapValue.isEmpty()) {
                    return "{}";
                }
                StringBuilder sb = new StringBuilder();
                sb.append("{\n");
                int count = 0;
                for (Map.Entry<?, ?> entry : mapValue.entrySet()) {
                    count++;
                    sb.append(indentStr).append("  \"").append(entry.getKey()).append("\": ");
                    sb.append(valueToJson(entry.getValue(), indent + 1));
                    if (count < mapValue.size()) {
                        sb.append(",");
                    }
                    sb.append("\n");
                }
                sb.append(indentStr).append("}");
                return sb.toString();
            } else if (value instanceof java.util.List) {
                java.util.List<?> listValue = (java.util.List<?>) value;
                if (listValue.isEmpty()) {
                    return "[]";
                }
                StringBuilder sb = new StringBuilder();
                sb.append("[\n");
                for (int i = 0; i < listValue.size(); i++) {
                    sb.append(indentStr).append("  ").append(valueToJson(listValue.get(i), indent + 1));
                    if (i < listValue.size() - 1) {
                        sb.append(",");
                    }
                    sb.append("\n");
                }
                sb.append(indentStr).append("]");
                return sb.toString();
            } else if (value instanceof Number || value instanceof Boolean) {
                return value.toString();
            }
            return "\"" + escapeJson(value.toString()) + "\"";
        }
        
        private String escapeJson(String s) {
            if (s == null) {
                return "";
            }
            return s.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
        }
    }
    
    /**
     * 由一次综合检测结果构建完整数据集
     */
    public static DetailedDataset buildDetailedDataset(AllLayersResult allResult) {
        DetailedDataset dataset = new DetailedDataset();
        
        dataset.setDeviceInfo(collectDeviceInfo(allResult));
        dataset.setAppLayer(collectLayerData(allResult.getLayerResult("app_layer"), "app_layer"));
        dataset.setSystemLayer(collectLayerData(allResult.getLayerResult("system_layer"), "system_layer"));
        dataset.setHardwareLayer(collectLayerData(allResult.getLayerResult("hardware_layer"), "hardware_layer"));
        dataset.setTemporalTrace(collectTemporalTraceData(allResult));
        dataset.setDecisionModule(buildDecisionModule(dataset, allResult));
        dataset.setUiDisplay(collectUiDisplayData(allResult));
        
        return dataset;
    }
    
    private static Map<String, Object> collectDeviceInfo(AllLayersResult allResult) {
        Map<String, Object> deviceInfo = new LinkedHashMap<>();
        
        deviceInfo.put("device_id", "emulator_" + android.os.Build.DEVICE + "_" + System.currentTimeMillis());
        deviceInfo.put("device_type", allResult.isEmulator() ? "模拟器" : "真机");
        
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        deviceInfo.put("detection_time", sdf.format(new java.util.Date()));
        deviceInfo.put("android_version", android.os.Build.VERSION.RELEASE);
        
        return deviceInfo;
    }
    
    /**
     * 将插件结果转换为逐方法数据表
     */
    private static Map<String, Object> collectLayerData(DetectionResult layerResult, String layerName) {
        Map<String, Object> layerData = new LinkedHashMap<>();
        
        if (layerResult == null) {
            return layerData;
        }
        
        Map<String, Object> details = layerResult.getDetails();
        Object detectionsObject = details.get("detections");
        if (!(detectionsObject instanceof Map)) {
            return layerData;
        }
        
        Map<?, ?> detections = (Map<?, ?>) detectionsObject;
        for (Map.Entry<?, ?> entry : detections.entrySet()) {
            String methodName = String.valueOf(entry.getKey());
            Map<String, Object> methodData = new LinkedHashMap<>();
            methodData.put("result", entry.getValue());
            methodData.put("threshold", getThresholdDescription(layerName, methodName));
            layerData.put(methodName, methodData);
        }
        
        return layerData;
    }
    
    private static Map<String, Object> collectTemporalTraceData(AllLayersResult allResult) {
        Map<String, Object> temporalData = new LinkedHashMap<>();
        
        DetectionResult temporalResult = allResult.getTemporalResult();
        int riskScore = temporalResult != null ? (int) temporalResult.getScore() : 0;
        
        Map<String, Boolean> conditions = new LinkedHashMap<>();
        Map<String, Object> rawTemporal = new LinkedHashMap<>();
        if (temporalResult instanceof com.emulator.detector.plugin.impl.TemporalLayerPlugin.TemporalLayerPluginResult) {
            com.emulator.detector.plugin.impl.TemporalLayerPlugin.TemporalLayerPluginResult typed =
                    (com.emulator.detector.plugin.impl.TemporalLayerPlugin.TemporalLayerPluginResult) temporalResult;
            if (typed.getConditions() != null) {
                conditions.putAll(typed.getConditions());
            }
            if (typed.getTemporalData() != null) {
                rawTemporal.putAll(typed.getTemporalData());
            }
        }
        
        temporalData.put("install_times", rawTemporal.get("appInstallTimes"));
        temporalData.put("uptime_days", rawTemporal.get("deviceUptimeDays"));
        
        Map<String, Object> dataCounts = new LinkedHashMap<>();
        dataCounts.put("apps", rawTemporal.getOrDefault("installedAppCount", 0));
        dataCounts.put("photos", rawTemporal.getOrDefault("photoCount", 0));
        dataCounts.put("sms", rawTemporal.getOrDefault("smsCount", 0));
        dataCounts.put("calls", rawTemporal.getOrDefault("callLogCount", 0));
        temporalData.put("data_counts", dataCounts);
        
        temporalData.put("conditions", conditions);
        temporalData.put("risk_score", riskScore);
        temporalData.put("final_result", riskScore > 3 ? "LIKELY_EMULATOR"
                : (riskScore > 0 ? "SUSPECTED_EMULATOR" : "NORMAL"));
        temporalData.put("threshold", "riskScore>0判定为仿真环境");
        
        return temporalData;
    }
    
    private static Map<String, Object> buildDecisionModule(DetailedDataset dataset, AllLayersResult allResult) {
        Map<String, Object> decision = new LinkedHashMap<>();
        
        int appPositive = countPositiveResults(dataset.appLayer);
        int systemPositive = countPositiveResults(dataset.systemLayer);
        int hardwarePositive = countPositiveResults(dataset.hardwareLayer);
        
        int riskScore = 0;
        Object riskValue = dataset.temporalTrace.get("risk_score");
        if (riskValue instanceof Number) {
            riskScore = ((Number) riskValue).intValue();
        }
        boolean temporalIsEmulator = riskScore > 0;
        
        int totalPositive = appPositive + systemPositive + hardwarePositive + (temporalIsEmulator ? 1 : 0);
        int appTotal = dataset.appLayer.size();
        int systemTotal = dataset.systemLayer.size();
        int hardwareTotal = dataset.hardwareLayer.size();
        int totalCount = appTotal + systemTotal + hardwareTotal + 1;
        
        boolean isEmulator = totalPositive > 13;
        
        decision.put("is_emulator", isEmulator);
        decision.put("risk_level", getRiskLevel(totalPositive, totalCount));
        decision.put("positive_count", totalPositive);
        decision.put("total_count", totalCount);
        decision.put("detection_rate", totalCount > 0 ? (float) totalPositive / totalCount : 0f);
        
        Map<String, Object> layerDetails = new LinkedHashMap<>();
        
        Map<String, Object> appDetail = new LinkedHashMap<>();
        appDetail.put("positive_count", appPositive);
        appDetail.put("total_count", appTotal);
        appDetail.put("is_emulator", appPositive > 0);
        appDetail.put("threshold", "阳性数>0判定为模拟器");
        layerDetails.put("app_layer", appDetail);
        
        Map<String, Object> systemDetail = new LinkedHashMap<>();
        systemDetail.put("positive_count", systemPositive);
        systemDetail.put("total_count", systemTotal);
        systemDetail.put("is_emulator", systemPositive >= 5);
        systemDetail.put("threshold", "阳性数>=5判定为模拟器");
        layerDetails.put("system_layer", systemDetail);
        
        Map<String, Object> hardwareDetail = new LinkedHashMap<>();
        hardwareDetail.put("positive_count", hardwarePositive);
        hardwareDetail.put("total_count", hardwareTotal);
        hardwareDetail.put("is_emulator", hardwarePositive >= 6);
        hardwareDetail.put("threshold", "阳性数>=6判定为模拟器");
        layerDetails.put("hardware_layer", hardwareDetail);
        
        Map<String, Object> temporalDetail = new LinkedHashMap<>();
        temporalDetail.put("risk_score", riskScore);
        temporalDetail.put("is_emulator", temporalIsEmulator);
        temporalDetail.put("threshold", "riskScore>0判定为仿真环境");
        layerDetails.put("temporal_layer", temporalDetail);
        
        decision.put("layer_details", layerDetails);
        
        StringBuilder summary = new StringBuilder();
        if (appPositive > 0) {
            summary.append("应用层");
        }
        if (systemPositive >= 5) {
            if (summary.length() > 0) {
                summary.append("+");
            }
            summary.append("系统层");
        }
        if (hardwarePositive >= 6) {
            if (summary.length() > 0) {
                summary.append("+");
            }
            summary.append("硬件层");
        }
        if (temporalIsEmulator) {
            if (summary.length() > 0) {
                summary.append("+");
            }
            summary.append("时序层");
        }
        if (summary.length() > 0) {
            summary.append("检测到模拟器特征");
        } else {
            summary.append("未检测到模拟器特征");
        }
        decision.put("summary", summary.toString());
        
        return decision;
    }
    
    private static Map<String, Object> collectUiDisplayData(AllLayersResult allResult) {
        Map<String, Object> uiDisplay = new LinkedHashMap<>();
        
        DetectionResult appResult = allResult.getAppResult();
        DetectionResult systemResult = allResult.getSystemResult();
        DetectionResult hardwareResult = allResult.getHardwareResult();
        DetectionResult temporalResult = allResult.getTemporalResult();
        
        int appPositive = appResult != null ? appResult.getPositiveCount() : 0;
        int appTotal = appResult != null ? appResult.getDetectionCount() : 7;
        int systemPositive = systemResult != null ? systemResult.getPositiveCount() : 0;
        int systemTotal = systemResult != null ? systemResult.getDetectionCount() : 17;
        int hardwarePositive = hardwareResult != null ? hardwareResult.getPositiveCount() : 0;
        int hardwareTotal = hardwareResult != null ? hardwareResult.getDetectionCount() : 11;
        int temporalPositive = (temporalResult != null && temporalResult.isEmulator()) ? 1 : 0;
        
        int totalPositive = appPositive + systemPositive + hardwarePositive + temporalPositive;
        int totalDetection = appTotal + systemTotal + hardwareTotal + 1;
        float rate = totalDetection > 0 ? (float) totalPositive / totalDetection * 100 : 0;
        
        Map<String, Object> statistics = new LinkedHashMap<>();
        statistics.put("app_layer", String.format("%d/%d 项阳性", appPositive, appTotal));
        statistics.put("system_layer", String.format("%d/%d 项阳性", systemPositive, systemTotal));
        statistics.put("hardware_layer", String.format("%d/%d 项阳性", hardwarePositive, hardwareTotal));
        statistics.put("temporal_layer", String.format("%d/1 项阳性", temporalPositive));
        statistics.put("total", String.format("%d/%d 项阳性 (%.1f%%)", totalPositive, totalDetection, rate));
        uiDisplay.put("statistics", statistics);
        
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("app_layer", buildLayerDetails(appResult));
        details.put("system_layer", buildLayerDetails(systemResult));
        details.put("hardware_layer", buildLayerDetails(hardwareResult));
        details.put("temporal_layer", buildTemporalDetails(temporalResult));
        uiDisplay.put("details", details);
        
        return uiDisplay;
    }
    
    private static Map<String, Object> buildLayerDetails(DetectionResult layerResult) {
        Map<String, Object> layerDetails = new LinkedHashMap<>();
        if (layerResult == null) {
            return layerDetails;
        }
        
        layerDetails.put("is_emulator", layerResult.isEmulator());
        layerDetails.put("total_count", layerResult.getDetectionCount());
        layerDetails.put("positive_count", layerResult.getPositiveCount());
        layerDetails.put("detection_rate", layerResult.getDetectionRate());
        
        Map<String, Object> details = layerResult.getDetails();
        if (details.containsKey("detections")) {
            layerDetails.put("detections", details.get("detections"));
        }
        
        return layerDetails;
    }
    
    private static Map<String, Object> buildTemporalDetails(DetectionResult temporalResult) {
        Map<String, Object> temporalDetails = new LinkedHashMap<>();
        if (temporalResult == null) {
            return temporalDetails;
        }
        
        temporalDetails.put("is_emulator", temporalResult.isEmulator());
        temporalDetails.put("risk_score", (int) temporalResult.getScore());
        temporalDetails.put("description", temporalResult.isEmulator() ? "可能是仿真环境" : "真实设备");
        
        Map<String, Boolean> conditions = new LinkedHashMap<>();
        Map<String, Object> rawData = new LinkedHashMap<>();
        if (temporalResult instanceof com.emulator.detector.plugin.impl.TemporalLayerPlugin.TemporalLayerPluginResult) {
            com.emulator.detector.plugin.impl.TemporalLayerPlugin.TemporalLayerPluginResult typed =
                    (com.emulator.detector.plugin.impl.TemporalLayerPlugin.TemporalLayerPluginResult) temporalResult;
            if (typed.getConditions() != null) {
                conditions.putAll(typed.getConditions());
            }
            if (typed.getTemporalData() != null) {
                rawData.putAll(typed.getTemporalData());
            }
        }
        temporalDetails.put("conditions", conditions);
        
        Map<String, Object> dataCounts = new LinkedHashMap<>();
        dataCounts.put("apps", rawData.getOrDefault("installedAppCount", 0));
        dataCounts.put("photos", rawData.getOrDefault("photoCount", 0));
        dataCounts.put("sms", rawData.getOrDefault("smsCount", 0));
        dataCounts.put("calls", rawData.getOrDefault("callLogCount", 0));
        temporalDetails.put("data_counts", dataCounts);
        
        temporalDetails.put("device_uptime_days", rawData.getOrDefault("deviceUptimeDays", 0));
        temporalDetails.put("install_time_span_days", rawData.getOrDefault("installTimeSpanDays", 0));
        
        return temporalDetails;
    }
    
    private static int countPositiveResults(Map<String, Object> layerData) {
        int count = 0;
        for (Object value : layerData.values()) {
            if (value instanceof Map) {
                Map<?, ?> methodData = (Map<?, ?>) value;
                Object result = methodData.get("result");
                if (result instanceof Boolean && (Boolean) result) {
                    count++;
                }
            }
        }
        return count;
    }
    
    private static String getRiskLevel(int positive, int total) {
        float rate = total > 0 ? (float) positive / total : 0f;
        if (rate >= 0.7f) {
            return "HIGH";
        }
        if (rate >= 0.4f) {
            return "MEDIUM";
        }
        if (rate > 0f) {
            return "LOW";
        }
        return "NONE";
    }
    
    private static String getThresholdDescription(String layer, String method) {
        Map<String, String> thresholds = new LinkedHashMap<>();
        
        thresholds.put("app_layer:AutomatedInteraction", "时间方差<100且坐标分散度<200");
        thresholds.put("app_layer:DebuggingEnvironment", "检测到调试器连接、TracerPid非零或任何Hook框架");
        thresholds.put("app_layer:UsageProfileAnomaly", "联系人<5、短信<5、通话<3或模拟器应用匹配率>80%");
        thresholds.put("app_layer:DeviceConfigurationTraces", "默认配置项数量>=4");
        thresholds.put("app_layer:UIEnvironmentAnomaly", "默认设置项数量>=3");
        thresholds.put("app_layer:BehaviorAnomalies", "检测到任何一项行为异常");
        thresholds.put("app_layer:InstallSourceAnomaly", "安装来源异常或包含模拟器关键字");
        
        thresholds.put("system_layer:系统属性检测", "包含模拟器关键词");
        thresholds.put("system_layer:文件与路径检测", "存在模拟器特征文件");
        thresholds.put("system_layer:进程与服务检测", "存在模拟器特征进程或库");
        thresholds.put("system_layer:设备ID检测", "默认设备ID、默认IMSI或模拟器TAC");
        thresholds.put("system_layer:网络配置检测", "检测到至少1个网络异常特征");
        thresholds.put("system_layer:已安装应用检测", "模拟器应用数量>=3或缺少常见应用");
        thresholds.put("system_layer:OpenGL渲染检测", "渲染器包含模拟器关键词");
        thresholds.put("system_layer:Hook框架检测", "检测到至少1个Hook框架");
        thresholds.put("system_layer:权限无关检测", "检测到至少1个测试构建属性");
        thresholds.put("system_layer:系统时间检测", "检测到至少1个时间异常特征");
        thresholds.put("system_layer:ADB调试检测", "检测到至少1个ADB调试特征");
        thresholds.put("system_layer:系统目录检测", "检测到任何模拟器目录特征");
        thresholds.put("system_layer:上下文切换检测", "lock值未达到2");
        thresholds.put("system_layer:未对齐访问检测", "ratio>2.0");
        thresholds.put("system_layer:IMSI检测", "IMSI未知、默认或长度异常");
        thresholds.put("system_layer:电话号码检测", "默认号码、长度异常或未知");
        thresholds.put("system_layer:TelephonyManager综合检测", "检测到任何TelephonyManager异常特征");
        
        thresholds.put("hardware_layer:内存对齐访问检测", "未触发SIGBUS且性能比率<1.5");
        thresholds.put("hardware_layer:传感器数据统计检测", "传感器数据统计异常");
        thresholds.put("hardware_layer:电源状态检测", "电池或CPU频率信息异常");
        thresholds.put("hardware_layer:CPU架构检测", "CPU核心数<2或包含模拟器关键词");
        thresholds.put("hardware_layer:时序分析检测", "综合评分>=4.0");
        thresholds.put("hardware_layer:网络硬件检测", "模拟器网络接口或虚拟MAC");
        thresholds.put("hardware_layer:GPU渲染检测", "渲染时间<10ms或包含模拟器GPU关键词");
        thresholds.put("hardware_layer:温度传感器检测", "缺少温度传感器或数值异常");
        thresholds.put("hardware_layer:压力传感器检测", "缺少压力传感器或数值异常");
        thresholds.put("hardware_layer:GPS位置检测", "GPS提供者不可用或坐标异常");
        thresholds.put("hardware_layer:性能计数器检测", "计数器文件缺失或CPU频率异常");
        
        return thresholds.getOrDefault(layer + ":" + method, "根据具体检测规则判定");
    }
}
