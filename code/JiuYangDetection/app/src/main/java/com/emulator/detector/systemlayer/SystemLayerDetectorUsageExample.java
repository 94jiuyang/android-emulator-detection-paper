package com.emulator.detector.systemlayer;

import java.util.Map;

/**
 * SystemLayerDetector使用示例
 * 
 * 演示如何调用系统层模拟器检测的各个方法
 * 
 * 使用场景：
 * 1. 全面检测：使用runAllDetections执行所有12种检测方法
 * 2. 快速检测：使用quickDetect快速判断是否为模拟器
 * 3. 单独检测：调用单个检测方法进行针对性检测
 * 4. 自定义检测：组合多个检测方法进行定制化检测
 * 
 * @author JiuYang
 * @version 1.0.0
 */
public class SystemLayerDetectorUsageExample {
    
    private static final String TAG = "SystemLayerDetectorExample";
    
    /**
     * 示例1：运行所有检测方法
     * 
     * 执行完整的12种系统层检测，适合需要全面评估的场景
     * 
     * @param context 上下文对象
     */
    public static void exampleRunAllDetections(android.content.Context context) {
        SystemLayerDetector.DetectionResult result = SystemLayerDetector.runAllDetections(context);
        
        // 输出检测结果
        System.out.println("检测层: " + result.getLayerName());
        System.out.println("检测总数: " + result.getTotalCount());
        System.out.println("阳性数: " + result.getPositiveCount());
        System.out.println("检测阳性率: " + String.format("%.2f%%", result.getDetectionRate() * 100));
        System.out.println("是否为模拟器: " + (result.isEmulator() ? "是" : "否"));
        
        // 输出详细检测项
        for (java.util.Map.Entry<String, Boolean> entry : result.getDetectionMap().entrySet()) {
            System.out.println("  - " + entry.getKey() + ": " + (entry.getValue() ? "阳性" : "阴性"));
        }
    }
    
    /**
     * 示例2：快速检测
     * 
     * 执行核心的几个检测方法，快速判断是否为模拟器
     * 适合应用启动时的初步检测
     * 
     * @param context 上下文对象
     */
    public static void exampleQuickDetect(android.content.Context context) {
        SystemLayerDetector.DetectionResult result = SystemLayerDetector.quickDetect(context);
        
        System.out.println("=== 快速检测结果 ===");
        System.out.println("是否为模拟器: " + (result.isEmulator() ? "是" : "否"));
        System.out.println("检测项数: " + result.getTotalCount());
        System.out.println("阳性项数: " + result.getPositiveCount());
    }
    
    /**
     * 示例3：单独检测方法演示
     * 
     * 演示如何调用单个检测方法
     * 
     * @param context 上下文对象
     */
    public static void exampleIndividualDetection(android.content.Context context) {
        System.out.println("=== 单独检测方法演示 ===");
        
        // 系统属性检测
        java.util.Map<String, Object> buildPropResult = SystemLayerDetector.detectByBuildProperties(context);
        boolean buildPropEmulator = (Boolean) buildPropResult.get("result");
        System.out.println("系统属性检测结果: " + (buildPropEmulator ? "阳性" : "阴性"));
        
        // 文件与路径检测
        java.util.Map<String, Object> fileResult = SystemLayerDetector.detectBySpecificFiles(context);
        boolean fileEmulator = (Boolean) fileResult.get("result");
        System.out.println("文件与路径检测结果: " + (fileEmulator ? "阳性" : "阴性"));
        
        // 进程与服务检测
        java.util.Map<String, Object> processResult = SystemLayerDetector.detectByProcessAndServices(context);
        boolean processEmulator = (Boolean) processResult.get("result");
        System.out.println("进程与服务检测结果: " + (processEmulator ? "阳性" : "阴性"));
        
        // 权限无关检测
        Map<String, Object> noPermissionResult = SystemLayerDetector.detectWithoutPermission(context);
        boolean noPermissionEmulator = (Boolean) noPermissionResult.get("result");
        System.out.println("权限无关检测结果: " + (noPermissionEmulator ? "阳性" : "阴性"));
        
        // ADB调试检测
        Map<String, Object> adbResult = SystemLayerDetector.detectADBDebugging(context);
        boolean adbEmulator = (Boolean) adbResult.get("result");
        System.out.println("ADB调试检测结果: " + (adbEmulator ? "阳性" : "阴性"));
    }
    
    /**
     * 示例4：自定义检测组合
     * 
     * 根据业务需求自定义检测组合
     * 
     * @param context 上下文对象
     */
    public static void exampleCustomDetection(android.content.Context context) {
        System.out.println("=== 自定义检测组合 ===");
        
        SystemLayerDetector.DetectionResult result = new SystemLayerDetector.DetectionResult();
        
        // 组合1：安全敏感型检测
        SystemLayerDetector.addDetectionResult(result, "安全-系统属性", 
            SystemLayerDetector.detectByBuildProperties(context));
        SystemLayerDetector.addDetectionResult(result, "安全-文件检测", 
            SystemLayerDetector.detectBySpecificFiles(context));
        SystemLayerDetector.addDetectionResult(result, "安全-进程检测", 
            SystemLayerDetector.detectByProcessAndServices(context));
        SystemLayerDetector.addDetectionResult(result, "安全-Hook框架", 
            SystemLayerDetector.detectHookFrameworks(context));
        SystemLayerDetector.addDetectionResult(result, "安全-ADB调试", 
            SystemLayerDetector.detectADBDebugging(context));
        
        // 组合2：性能相关检测
        SystemLayerDetector.addDetectionResult(result, "性能-OpenGL", 
            SystemLayerDetector.detectByOpenGLInfo(context));
        SystemLayerDetector.addDetectionResult(result, "性能-系统时间", 
            SystemLayerDetector.detectBySystemTime(context));
        
        System.out.println("安全检测阳性数: " + result.getPositiveCount());
        System.out.println("整体是否为模拟器: " + (result.isEmulator() ? "是" : "否"));
    }
    
    /**
     * 示例5：完整使用流程
     * 
     * 展示完整的检测流程，包括快速检测和详细检测的结合使用
     * 
     * @param context 上下文对象
     */
    public static void exampleCompleteUsage(android.content.Context context) {
        System.out.println("╔════════════════════════════════════════════════════════════╗");
        System.out.println("║          Android系统层模拟器检测完整使用流程               ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝");
        
        // 步骤1：快速检测，初步判断
        System.out.println("\n【步骤1】快速检测 - 初步判断");
        SystemLayerDetector.DetectionResult quickResult = SystemLayerDetector.quickDetect(context);
        System.out.println("快速检测结果: " + (quickResult.isEmulator() ? "可能是模拟器" : "初步排除"));
        
        // 步骤2：如果快速检测阳性，进行详细检测
        if (quickResult.isEmulator()) {
            System.out.println("\n【步骤2】详细检测 - 确认模拟器特征");
            SystemLayerDetector.DetectionResult detailedResult = SystemLayerDetector.runAllDetections(context);
            
            System.out.println("\n详细检测结果汇总:");
            System.out.println("  - 检测总数: " + detailedResult.getTotalCount());
            System.out.println("  - 阳性数: " + detailedResult.getPositiveCount());
            System.out.println("  - 阳性率: " + String.format("%.2f%%", detailedResult.getDetectionRate() * 100));
            
            // 分析具体的模拟器特征
            System.out.println("\n检测到的模拟器特征:");
            for (java.util.Map.Entry<String, Boolean> entry : detailedResult.getDetectionMap().entrySet()) {
                if (entry.getValue()) {
                    System.out.println("  ✗ " + entry.getKey());
                }
            }
            
            // 步骤3：给出最终判断
            System.out.println("\n【步骤3】最终判断");
            boolean isEmulator = detailedResult.isEmulator();
            System.out.println("最终判断: " + (isEmulator ? "该设备是Android模拟器" : "无法确认"));
        } else {
            System.out.println("\n【步骤2】快速检测未发现明显模拟器特征");
            System.out.println("建议：如果业务安全性要求高，可考虑进行详细检测");
        }
        
        System.out.println("\n╔════════════════════════════════════════════════════════════╗");
        System.out.println("║                      检测流程结束                          ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝");
    }
    
    /**
     * 主方法（用于测试）
     * 
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 注意：在实际Android应用中，context需要从Activity或Application获取
        // 这里仅作为代码结构展示
        System.out.println("请在Android环境中运行此示例，并传入有效的Context对象");
        System.out.println("\n推荐使用方式:");
        System.out.println("1. 在Activity中: SystemLayerDetectorUsageExample.exampleRunAllDetections(this);");
        System.out.println("2. 在Application中: SystemLayerDetectorUsageExample.exampleQuickDetect(getApplicationContext());");
        System.out.println("3. 在Service中: SystemLayerDetectorUsageExample.exampleCompleteUsage(getApplicationContext());");
    }
}
