package com.emulator.detector.applayer;

/**
 * 应用层模拟器检测器使用示例
 * 
 * <p>该文件展示了如何使用 AppLayerDetector 类进行模拟器检测。</p>
 * 
 * <h2>使用方式：</h2>
 * <ul>
 *   <li>方式1：运行所有检测，获取详细结果</li>
 *   <li>方式2：快速检测，快速判断</li>
 *   <li>方式3：单独调用某个检测方法</li>
 * </ul>
 * 
 * @author JiuYang
 */
public class AppLayerDetectorUsageExample {
    
    /**
     * 方式1：运行所有检测
     * 
     * <pre>
     * // 在Activity或Service中调用
     * AppLayerDetector.DetectionResult result = AppLayerDetector.runAllDetections(context);
     * 
     * // 判断结果
     * if (result.isEmulator()) {
     *     Log.d("Detector", "检测到模拟器环境");
     *     Log.d("Detector", "阳性率: " + (result.getDetectionRate() * 100) + "%");
     *     Log.d("Detector", "置信度: " + result.getConfidenceLevel());
     * }
     * 
     * // 查看详细结果
     * Log.d("Detector", result.toString());
     * 
     * // 获取单个检测项结果
     * Map&lt;String, Boolean&gt; detections = result.getDetections();
     * for (Map.Entry&lt;String, Boolean&gt; entry : detections.entrySet()) {
     *     Log.d("Detector", entry.getKey() + ": " + (entry.getValue() ? "阳性" : "阴性"));
     * }
     * </pre>
     */
    public static void exampleRunAllDetections(android.content.Context context) {
        // 运行所有检测
        AppLayerDetector.DetectionResult result = AppLayerDetector.runAllDetections(context);
        
        // 判断是否为模拟器
        if (result.isEmulator()) {
            android.util.Log.d("Example", "🚨 检测到模拟器环境！");
            android.util.Log.d("Example", "📊 阳性率: " + String.format("%.2f%%", result.getDetectionRate() * 100));
            android.util.Log.d("Example", "🎯 置信度: " + result.getConfidenceLevel());
        } else {
            android.util.Log.d("Example", "✅ 未检测到模拟器特征");
        }
        
        // 打印详细结果
        android.util.Log.d("Example", result.toString());
    }
    
    /**
     * 方式2：快速检测
     * 
     * <pre>
     * // 快速检测，返回boolean结果
     * boolean isEmulator = AppLayerDetector.quickDetect(context);
     * 
     * if (isEmulator) {
     *     // 处理模拟器环境
     *     Log.d("Detector", "检测到模拟器");
     * } else {
     *     Log.d("Detector", "未检测到模拟器");
     * }
     * </pre>
     */
    public static void exampleQuickDetect(android.content.Context context) {
        // 快速检测
        boolean isEmulator = AppLayerDetector.quickDetect(context);
        
        if (isEmulator) {
            android.util.Log.d("Example", "⚠️ 快速检测结果: 可能是模拟器环境");
        } else {
            android.util.Log.d("Example", "✅ 快速检测结果: 未检测到模拟器特征");
        }
    }
    
    /**
     * 方式3：单独调用检测方法
     * 
     * <pre>
     * // 单独调用某个检测方法
     * boolean hasDebugTools = AppLayerDetector.detectDebuggingEnvironment(context);
     * boolean hasAnomalyData = AppLayerDetector.detectUsageProfileAnomaly(context);
     * boolean isAdbInstall = AppLayerDetector.detectInstallSourceAnomaly(context);
     * 
     * // 组合判断
     * int score = 0;
     * if (hasDebugTools) score++;
     * if (hasAnomalyData) score++;
     * if (isAdbInstall) score++;
     * 
     * if (score >= 2) {
     *     Log.d("Detector", "多项检测异常，可能是模拟器");
     * }
     * </pre>
     */
    public static void exampleIndividualDetection(android.content.Context context) {
        // 单独调用检测方法
        java.util.Map<String, Object> debugEnvResult = AppLayerDetector.detectDebuggingEnvironment(context);
        boolean debugEnv = (boolean) debugEnvResult.get("result");
        java.util.Map<String, Object> usageProfileResult = AppLayerDetector.detectUsageProfileAnomaly(context);
        boolean dataAnomaly = (boolean) usageProfileResult.get("result");
        java.util.Map<String, Object> uiAnomalyResult = AppLayerDetector.detectUIEnvironmentAnomaly(context);
        boolean uiAnomaly = (boolean) uiAnomalyResult.get("result");
        java.util.Map<String, Object> behaviorAnomalyResult = AppLayerDetector.detectBehaviorAnomalies(context);
        boolean behaviorAnomaly = (boolean) behaviorAnomalyResult.get("result");
        java.util.Map<String, Object> installSourceResult = AppLayerDetector.detectInstallSourceAnomaly(context);
        boolean installSource = (boolean) installSourceResult.get("result");
        
        android.util.Log.d("Example", "调试环境检测: " + (debugEnv ? "阳性" : "阴性"));
        android.util.Log.d("Example", "用户数据异常: " + (dataAnomaly ? "阳性" : "阴性"));
        android.util.Log.d("Example", "UI环境异常: " + (uiAnomaly ? "阳性" : "阴性"));
        android.util.Log.d("Example", "行为差异检测: " + (behaviorAnomaly ? "阳性" : "阴性"));
        android.util.Log.d("Example", "安装来源异常: " + (installSource ? "阳性" : "阴性"));
        
        // 组合判断
        int positiveCount = 0;
        if (debugEnv) positiveCount++;
        if (dataAnomaly) positiveCount++;
        if (uiAnomaly) positiveCount++;
        if (behaviorAnomaly) positiveCount++;
        if (installSource) positiveCount++;
        
        android.util.Log.d("Example", "综合评分: " + positiveCount + "/6");
        
        if (positiveCount >= 2) {
            android.util.Log.d("Example", "⚠️ 多项检测异常，可能是模拟器环境");
        }
    }
    
    /**
     * 方式4：自定义检测组合
     * 
     * <pre>
     * // 根据需求选择检测方法
     * List&lt;String&gt; selectedDetections = new ArrayList&lt;&gt;();
     * 
     * // 只关心安全相关检测
     * if (AppLayerDetector.detectDebuggingEnvironment(context)) {
     *     selectedDetections.add("调试环境");
     * }
     * if (AppLayerDetector.detectInstallSourceAnomaly(context)) {
     *     selectedDetections.add("安装来源");
     * }
     * 
     * // 根据检测结果采取不同策略
     * if (!selectedDetections.isEmpty()) {
     *     Log.w("Detector", "发现安全隐患: " + selectedDetections);
     * }
     * </pre>
     */
    public static void exampleCustomDetection(android.content.Context context) {
        java.util.List<String> securityIssues = new java.util.ArrayList<>();
        
        // 只关心安全相关的检测
        java.util.Map<String, Object> debugEnvResult = AppLayerDetector.detectDebuggingEnvironment(context);
        boolean debugEnv = (boolean) debugEnvResult.get("result");
        if (debugEnv) {
            securityIssues.add("调试环境");
        }
        java.util.Map<String, Object> installSourceResult = AppLayerDetector.detectInstallSourceAnomaly(context);
        boolean installSourceAnomaly = (boolean) installSourceResult.get("result");
        if (installSourceAnomaly) {
            securityIssues.add("ADB安装");
        }
        
        if (!securityIssues.isEmpty()) {
            android.util.Log.w("Example", "⚠️ 发现安全风险: " + securityIssues);
        } else {
            android.util.Log.d("Example", "✅ 未发现明显安全风险");
        }
    }
    
    /**
     * 完整使用示例
     * 
     * <pre>
     * public class MainActivity extends AppCompatActivity {
     *     @Override
     *     protected void onCreate(Bundle savedInstanceState) {
     *         super.onCreate(savedInstanceState);
     *         setContentView(R.layout.activity_main);
     *         
     *         // 方式1：快速检测
     *         boolean isEmulator = AppLayerDetector.quickDetect(this);
     *         if (isEmulator) {
     *             showEmulatorWarning();
     *             return;
     *         }
     *         
     *         // 方式2：详细检测
     *         AppLayerDetector.DetectionResult result = AppLayerDetector.runAllDetections(this);
     *         showDetectionResult(result);
     *     }
     *     
     *     private void showEmulatorWarning() {
     *         new AlertDialog.Builder(this)
     *             .setTitle("警告")
     *             .setMessage("检测到模拟器环境，某些功能可能受限")
     *             .setPositiveButton("确定", null)
     *             .show();
     *     }
     *     
     *     private void showDetectionResult(AppLayerDetector.DetectionResult result) {
     *         Log.d("MainActivity", result.toString());
     *     }
     * }
     * </pre>
     */
    public static void exampleCompleteUsage(android.content.Context context) {
        // 完整的使用示例
        android.util.Log.d("Example", "========== 开始完整检测示例 ==========");
        
        // 1. 快速检测
        android.util.Log.d("Example", "\n1. 快速检测:");
        boolean quickResult = AppLayerDetector.quickDetect(context);
        android.util.Log.d("Example", "   结果: " + (quickResult ? "模拟器" : "真实设备"));
        
        // 2. 运行所有检测
        android.util.Log.d("Example", "\n2. 完整检测:");
        AppLayerDetector.DetectionResult fullResult = AppLayerDetector.runAllDetections(context);
        android.util.Log.d("Example", fullResult.toString());
        
        // 3. 单独检测
        android.util.Log.d("Example", "\n3. 单独检测项:");
        java.util.Map<String, Object> debugEnvResult = AppLayerDetector.detectDebuggingEnvironment(context);
        boolean debugEnv = (boolean) debugEnvResult.get("result");
        android.util.Log.d("Example", "   调试环境: " + 
            (debugEnv ? "阳性" : "阴性"));
        java.util.Map<String, Object> usageProfileResult = AppLayerDetector.detectUsageProfileAnomaly(context);
        boolean dataAnomaly = (boolean) usageProfileResult.get("result");
        android.util.Log.d("Example", "   用户数据: " + (dataAnomaly ? "阳性" : "阴性"));
        java.util.Map<String, Object> installSourceResult = AppLayerDetector.detectInstallSourceAnomaly(context);
        boolean installSourceAnomaly = (boolean) installSourceResult.get("result");
        android.util.Log.d("Example", "   安装来源: " + 
            (installSourceAnomaly ? "阳性" : "阴性"));
        
        android.util.Log.d("Example", "========== 检测示例完成 ==========");
    }
}
