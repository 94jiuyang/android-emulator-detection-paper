package com.emulator.detector.applayer;

import android.Manifest;
import android.app.ActivityManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.BatteryManager;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.content.IntentFilter;
import com.emulator.detector.util.DetectionLogCollector;
import android.view.InputDevice;
import android.view.MotionEvent;
import androidx.core.content.ContextCompat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 应用层模拟器检测器
 * 
 * <p>该类整合了7种应用层检测方法，用于检测Android模拟器环境。
 * 所有检测方法均为静态方法，可直接通过类名调用。</p>
 * 
 * <h2>检测方法列表：</h2>
 * <ul>
 *   <li>自动化交互检测 (detectAutomatedInteraction)</li>
 *   <li>调试环境检测 (detectDebuggingEnvironment)</li>
 *   <li>用户数据检测 (detectUsageProfileAnomaly)</li>
 *   <li>设备配置痕迹检测 (detectDeviceConfigurationTraces)</li>
 *   <li>UI环境检测 (detectUIEnvironmentAnomaly)</li>
 *   <li>行为差异检测 (detectBehaviorAnomalies)</li>
 *   <li>安装来源检测 (detectInstallSourceAnomaly)</li>
 * </ul>
 * 
 * <h2>使用示例：</h2>
 * <pre>
 * // 运行所有检测
 * AppLayerDetector.DetectionResult result = AppLayerDetector.runAllDetections(context);
 * 
 * // 快速检测
 * boolean isEmulator = AppLayerDetector.quickDetect(context);
 * 
 * // 检查结果
 * if (result.isEmulator()) {
 *     Log.d("Detector", "检测到模拟器环境");
 * }
 * </pre>
 * 
 * @author JiuYang
 * @version 1.0.0
 */
public final class AppLayerDetector {
    
    private static final String TAG = "AppLayerDetector";
    private static final String LAYER_NAME = "AppLayer";
    private static final DetectionLogCollector logCollector = DetectionLogCollector.getInstance();
    
    // ==================== 日志工具方法 ====================
    
    private static void logD(String message) {
        Log.d(TAG, message);
        logCollector.d(LAYER_NAME, TAG, message);
    }
    
    private static void logI(String message) {
        Log.i(TAG, message);
        logCollector.i(LAYER_NAME, TAG, message);
    }
    
    private static void logW(String message) {
        Log.w(TAG, message);
        logCollector.w(LAYER_NAME, TAG, message);
    }
    
    private static void logE(String message, Exception e) {
        Log.e(TAG, message, e);
        logCollector.e(LAYER_NAME, TAG, message + ": " + (e != null ? e.getMessage() : "null"));
    }
    
    // ==================== 配置常量 ====================
    
    /** 联系人数量阈值，小于此值判定为异常 */
    public static final int MIN_CONTACTS_THRESHOLD = 5;
    
    /** 短信数量阈值，小于此值判定为异常 */
    public static final int MIN_SMS_THRESHOLD = 5;
    
    /** 通话记录阈值，小于此值判定为异常 */
    public static final int MIN_CALLS_THRESHOLD = 3;
    
    /** 最大安装时间差（毫秒），24小时 */
    public static final long MAX_INSTALL_TIME_DIFF = 86400000L;
    
    /** 触摸时间方差阈值 */
    public static final float TOUCH_TIME_VARIANCE_THRESHOLD = 100.0f;
    
    /** 触摸坐标分散度阈值 */
    public static final float TOUCH_COORDINATE_DISPERSION_THRESHOLD = 200.0f;
    
    /** 触摸事件样本大小 */
    public static final int TOUCH_SAMPLE_SIZE = 50;
    
    /** Frida默认端口 */
    private static final int FRIDA_DEFAULT_PORT = 27042;
    
    /** 检测超时时间（毫秒） */
    private static final int DETECTION_TIMEOUT = 5000;
    
    // ==================== 构造方法 ====================
    
    /**
     * 私有构造方法，防止实例化
     */
    private AppLayerDetector() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
    
    // ==================== 检测方法 ====================
    
    /**
     * 自动化交互检测
     * 
     * <p>检测原理：根据文献11、29，模拟器常使用自动化测试工具（如猴子测试），
     * 其触摸事件的时间间隔和坐标分布过于规律。真实用户的触摸事件具有随机性。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>监听或模拟收集触摸事件的时间戳和坐标</li>
     *   <li>计算时间间隔的方差（模拟器方差小，真实设备方差大）</li>
     *   <li>计算坐标分布的聚类程度（模拟器坐标集中，真实设备坐标分散）</li>
     *   <li>设定阈值判断是否为自动化交互</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到自动化交互特征
     */
    public static Map<String, Object> detectAutomatedInteraction(Context context) {
        Log.d(TAG, "开始执行自动化交互检测");
        
        try {
            // 检查权限
            if (!checkPermission(context, Manifest.permission.INTERNET)) {
                Log.w(TAG, "缺少INTERNET权限，使用简化检测模式");
                return detectAutomatedInteractionSimple(context);
            }
            
            // 收集触摸事件数据
            List<Long> timestamps = new ArrayList<>();
            List<Float> xCoordinates = new ArrayList<>();
            List<Float> yCoordinates = new ArrayList<>();
            
            // 模拟收集触摸事件（实际应用中应通过AccessibilityService或InputManager收集）
            collectTouchEvents(context, timestamps, xCoordinates, yCoordinates);
            
            // 如果收集的事件数量不足，使用简化检测
            if (timestamps.size() < 10) {
                Log.d(TAG, "收集的事件数量不足，使用简化检测");
                return detectAutomatedInteractionSimple(context);
            }
            
            // 计算时间间隔方差
            float timeVariance = calculateTimeVariance(timestamps);
            Log.d(TAG, "触摸时间方差: " + timeVariance);
            
            // 计算坐标分布聚类程度
            float coordinateDispersion = calculateCoordinateDispersion(xCoordinates, yCoordinates);
            Log.d(TAG, "坐标分散度: " + coordinateDispersion);
            
            // 判断是否为自动化交互
            // 模拟器的时间方差通常较小，分散度也较低
            boolean isAutomated = timeVariance < TOUCH_TIME_VARIANCE_THRESHOLD && 
                                  coordinateDispersion < TOUCH_TIME_VARIANCE_THRESHOLD;
            
            Log.d(TAG, "自动化交互检测结果: " + isAutomated);
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            
            dataMap.put("touchEventCount", timestamps.size());
            dataMap.put("timeVariance", timeVariance);
            dataMap.put("coordinateDispersion", coordinateDispersion);
            dataMap.put("timeVarianceThreshold", TOUCH_TIME_VARIANCE_THRESHOLD);
            dataMap.put("coordinateDispersionThreshold", TOUCH_COORDINATE_DISPERSION_THRESHOLD);
            dataMap.put("detectionMode", "full");
            dataMap.put("threshold", "时间方差 < " + TOUCH_TIME_VARIANCE_THRESHOLD + " 且 坐标分散度 < " + TOUCH_COORDINATE_DISPERSION_THRESHOLD);
            
            resultMap.put("result", isAutomated);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "自动化交互检测异常: " + e.getMessage(), e);
            // 如果出现异常，使用简化检测模式
            return detectAutomatedInteractionSimple(context);
        }
    }
    
    /**
     * 简化版自动化交互检测
     * 在无法收集足够触摸事件时使用的备选方案
     */
    private static Map<String, Object> detectAutomatedInteractionSimple(Context context) {
        Log.d(TAG, "执行简化版自动化交互检测");
        
        try {
            // 检查是否存在自动化测试相关的应用
            String[] automationApps = {
                "com.android.commands.monkey",
                "com.android.test.runner",
                "androidx.test.runner"
            };
            
            List<String> detectedApps = new ArrayList<>();
            boolean isAutomated = false;
            
            PackageManager pm = context.getPackageManager();    // 获取应用包管理器
            for (String app : automationApps) {
                try {
                    pm.getApplicationInfo(app, 0);      // 发现自动化测试相关应用
                    Log.d(TAG, "发现自动化测试相关应用: " + app);
                    detectedApps.add(app);
                    isAutomated = true;
                    break;
                } catch (PackageManager.NameNotFoundException ignored) {
                }
            }
            
            // 如果没有发现自动化应用，检查ActivityManager中的进程信息
            if (!isAutomated) {
                ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);    // 获取活动管理器
                if (am != null) {
                    List<ActivityManager.RunningAppProcessInfo> processes = am.getRunningAppProcesses();    // 获取正在运行的应用进程列表
                    if (processes != null) {
                        for (ActivityManager.RunningAppProcessInfo process : processes) {
                            String processName = process.processName.toLowerCase();
                            if (processName.contains("monkey") || processName.contains("test")) {   // 发现包含"monkey"或"test"的进程
                                Log.d(TAG, "发现测试进程: " + processName);
                                detectedApps.add(processName);
                                isAutomated = true;
                                break;
                            }
                        }
                    }
                }
            }
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            
            dataMap.put("detectedApps", detectedApps);
            dataMap.put("detectionMode", "simple");
            dataMap.put("threshold", "检测到自动化测试应用或测试进程");
            
            resultMap.put("result", isAutomated);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "简化版自动化交互检测异常: " + e.getMessage(), e);
            // 返回异常情况的结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            dataMap.put("detectionMode", "simple");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 收集触摸事件数据
     * 
     * @param context 上下文
     * @param timestamps 时间戳列表
     * @param xCoordinates X坐标列表
     * @param yCoordinates Y坐标列表
     */
    private static void collectTouchEvents(Context context, 
                                          List<Long> timestamps,
                                          List<Float> xCoordinates,
                                          List<Float> yCoordinates) {
        // 实际实现中应通过InputManager或AccessibilityService收集
        // 这里模拟生成一些数据用于测试
        Random random = new Random();
        
        for (int i = 0; i < TOUCH_SAMPLE_SIZE; i++) {
            timestamps.add(System.currentTimeMillis() + random.nextInt(100));
            xCoordinates.add((float) random.nextInt(1080));
            yCoordinates.add((float) random.nextInt(1920));
        }
        
        Log.d(TAG, "收集了 " + timestamps.size() + " 个触摸事件");
    }
    
    /**
     * 计算时间方差
     * 
     * @param timestamps 时间戳列表
     * @return 时间方差
     */
    private static float calculateTimeVariance(List<Long> timestamps) {
        if (timestamps.size() < 2) {
            return 0;
        }
        
        // 计算时间间隔
        List<Long> intervals = new ArrayList<>();
        for (int i = 1; i < timestamps.size(); i++) {
            intervals.add(timestamps.get(i) - timestamps.get(i - 1));
        }
        
        // 计算平均值
        long sum = 0;
        for (long interval : intervals) {
            sum += interval;
        }
        double mean = (double) sum / intervals.size();
        
        // 计算方差
        double variance = 0;
        for (long interval : intervals) {
            variance += Math.pow(interval - mean, 2);
        }
        variance /= intervals.size();
        
        return (float) variance;
    }
    
    /**
     * 计算坐标分散度
     * 
     * @param xCoordinates X坐标列表
     * @param yCoordinates Y坐标列表
     * @return 分散度值
     */
    private static float calculateCoordinateDispersion(List<Float> xCoordinates, 
                                                       List<Float> yCoordinates) {
        if (xCoordinates.size() < 2) {
            return 0;
        }
        
        // 计算X坐标的标准差
        float xMean = calculateMean(xCoordinates);
        double xVariance = calculateVariance(xCoordinates, xMean);
        float xStdDev = (float) Math.sqrt(xVariance);
        
        // 计算Y坐标的标准差
        float yMean = calculateMean(yCoordinates);
        double yVariance = calculateVariance(yCoordinates, yMean);
        float yStdDev = (float) Math.sqrt(yVariance);
        
        // 综合分散度
        return (xStdDev + yStdDev) / 2;
    }
    
    /**
     * 计算列表平均值
     */
    private static float calculateMean(List<Float> values) {
        float sum = 0;
        for (float value : values) {
            sum += value;
        }
        return sum / values.size();
    }
    
    /**
     * 计算列表方差
     */
    private static double calculateVariance(List<Float> values, float mean) {
        double variance = 0;
        for (float value : values) {
            variance += Math.pow(value - mean, 2);
        }
        return variance / values.size();
    }
    
    /**
     * 调试环境检测
     * 
     * <p>检测原理：根据文献2、24，恶意软件可检测调试器、Hook框架等运行时分析工具的存在。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>检查 Debug.isDebuggerConnected()</li>
     *   <li>读取 /proc/self/status 检查 TracerPid 字段</li>
     *   <li>检测Xposed框架（检查相关类是否存在）</li>
     *   <li>检测Frida框架（检查默认端口27042、读取maps文件）</li>
     *   <li>返回true如果检测到任何调试或Hook痕迹</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到调试环境
     */
    public static Map<String, Object> detectDebuggingEnvironment(Context context) {
        logD("开始执行调试环境检测");
        
        try {
            // 收集所有检测信息
            Map<String, Object> dataMap = new HashMap<>();
            boolean isDebugging = false;
            List<String> detectedItems = new ArrayList<>();
            
            // 1. 检查调试器连接
            boolean debuggerConnected = Debug.isDebuggerConnected();
            dataMap.put("debuggerConnected", debuggerConnected);
            if (debuggerConnected) {
                logD("检测到调试器连接");
                detectedItems.add("debugger_connected");
                isDebugging = true;
            }
            
            // 2. 检查TracerPid
            String tracerPid = readProcField("/proc/self/status", "TracerPid:");
            dataMap.put("tracerPid", tracerPid);
            if (tracerPid != null && !tracerPid.trim().equals("0")) {
                logD("检测到TracerPid: " + tracerPid);
                detectedItems.add("tracer_pid" + tracerPid);
                isDebugging = true;
            }
            
            // 3. 检测Xposed框架
            boolean hasXposed = detectXposedFramework(context);
            dataMap.put("hasXposed", hasXposed);
            if (hasXposed) {
                logD("检测到Xposed框架");
                detectedItems.add("xposed_framework");
                isDebugging = true;
            }
            
            // 4. 检测Frida框架
            boolean hasFrida = detectFridaFramework();
            dataMap.put("hasFrida", hasFrida);
            if (hasFrida) {
                logD("检测到Frida框架");
                detectedItems.add("frida_framework");
                isDebugging = true;
            }
            
            // 5. 检测其他Hook框架
            boolean hasOtherHooks = detectOtherHookFrameworks();
            dataMap.put("hasOtherHooks", hasOtherHooks);
            if (hasOtherHooks) {
                logD("检测到其他Hook框架");
                detectedItems.add("other_hook_frameworks");
                isDebugging = true;
            }
            
            logD("调试环境检测结果: " + isDebugging);
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "检测到调试器连接、TracerPid非零或任何Hook框架");
            
            resultMap.put("result", isDebugging);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            logE("调试环境检测异常", e);
            // 返回异常情况的结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 读取/proc文件指定字段
     * 
     * @param path 文件路径
     * @param fieldName 字段名
     * @return 字段值，未找到返回null
     */
    private static String readProcField(String path, String fieldName) {
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            String line;
            while ((line = reader.readLine()) != null) {
                // 如果fieldName为null，直接返回当前行
                if (fieldName == null) {
                    return line;
                }
                
                if (line.startsWith(fieldName)) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        return parts[1];
                    }
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "读取proc文件失败: " + path);
        }
        return null;
    }
    
    /**
     * 检测Xposed框架
     * 
     * @param context 上下文
     * @return 是否检测到Xposed
     */
    private static boolean detectXposedFramework(Context context) {
        try {
            // 检查Xposed相关类是否存在
            String[] xposedClasses = {
                "de.robv.android.xposed.XposedBridge",
                "de.robv.android.xposed.XC_MethodHook",
                "de.robv.android.xposed.callbacks.XC_LoadPackage"
            };
            
            for (String className : xposedClasses) {
                try {
                    Class.forName(className);
                    Log.d(TAG, "发现Xposed类: " + className);
                    return true;
                } catch (ClassNotFoundException ignored) {
                }
            }
            
            // 检查Xposed模块
            PackageManager pm = context.getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
            for (ApplicationInfo app : apps) {
                if (app.packageName.equals("de.robv.android.xposed.installer") ||
                    app.packageName.equals("com.sollyu.xposed.hook.env")) {
                    Log.d(TAG, "发现Xposed安装器: " + app.packageName);
                    return true;
                }
                
                // 检查应用是否有Xposed模块标记
                Bundle metadata = app.metaData;
                if (metadata != null) {
                    String xposedModule = metadata.getString("xposedmodule");
                    if (xposedModule != null && xposedModule.equals("true")) {
                        Log.d(TAG, "发现Xposed模块: " + app.packageName);
                        return true;
                    }
                }
            }
            
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "Xposed检测异常: " + e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 检测Frida框架
     * 
     * @return 是否检测到Frida
     */
    private static boolean detectFridaFramework() {
        try {
            // 1. 检查默认端口
            if (checkFridaPort()) {
                return true;
            }
            
            // 2. 检查maps文件
            if (checkFridaInMaps()) {
                return true;
            }
            
            // 3. 检查进程名称
            String processName = readProcField("/proc/self/comm", null);
            if (processName != null && processName.toLowerCase().contains("frida")) {
                Log.d(TAG, "发现Frida进程: " + processName);
                return true;
            }
            
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "Frida检测异常: " + e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 检查Frida默认端口
     */
    private static boolean checkFridaPort() {
        try {
            // 尝试连接Frida默认端口
            java.net.Socket socket = new java.net.Socket();
            socket.connect(new java.net.InetSocketAddress("127.0.0.1", FRIDA_DEFAULT_PORT), 100);
            socket.close();
            Log.d(TAG, "发现Frida端口连接: " + FRIDA_DEFAULT_PORT);
            return true;
        } catch (IOException e) {
            // 端口不可用，可能是正常的
            return false;
        }
    }
    
    /**
     * 检查/proc/self/maps中是否有Frida特征
     */
    private static boolean checkFridaInMaps() {
        try {
            File maps = new File("/proc/self/maps");
            if (!maps.exists()) {
                return false;
            }
            
            try (BufferedReader reader = new BufferedReader(new FileReader(maps))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("frida") || 
                        line.contains("gum-js") ||
                        line.contains("libfrida")) {
                        Log.d(TAG, "在maps中发现Frida特征: " + line.trim());
                        return true;
                    }
                }
            }
            return false;
            
        } catch (IOException e) {
            Log.w(TAG, "读取maps文件失败");
            return false;
        }
    }
    
    /**
     * 检测其他Hook框架
     * 
     * @return 是否检测到其他Hook框架
     */
    private static boolean detectOtherHookFrameworks() {
        String[] hookIndicators = {
            "com.saurik.substrate",
            "li.lingfeng.littest",
            "com.maxim.lianmeng",
            "com.rva.ldriver"
        };
        
        for (String indicator : hookIndicators) {
            if (doesClassExist(indicator)) {
                Log.d(TAG, "发现Hook框架: " + indicator);
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查类是否存在
     * 
     * @param className 类名
     * @return 是否存在
     */
    private static boolean doesClassExist(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
    
    /**
     * 用户数据检测
     * 
     * <p>检测原理：根据文献27，模拟器中的用户数据（联系人、短信、通话记录）通常为空或固定不变。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>通过ContentResolver查询联系人数量</li>
     *   <li>查询短信数量</li>
     *   <li>查询通话记录数量</li>
     *   <li>检查已安装应用列表是否与模拟器默认镜像匹配</li>
     *   <li>设定阈值（如联系人&lt;5，短信&lt;5，通话记录&lt;3）判断是否异常</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到用户数据异常
     */
    public static Map<String, Object> detectUsageProfileAnomaly(Context context) {
        Log.d(TAG, "开始执行使用痕迹检测");
        
        Map<String, Object> resultMap = new HashMap<>();
        boolean hasAnomaly = false;
        int anomalyCount = 0;
        
        try {
            // 1. 检查联系人数量
            int contactCount = queryContactCount(context);
            Log.d(TAG, "联系人数量: " + contactCount);
            resultMap.put("contactCount", contactCount);
            if (contactCount < MIN_CONTACTS_THRESHOLD) {
                anomalyCount++;
                hasAnomaly = true;
                Log.d(TAG, "联系人数量异常: " + contactCount + " < " + MIN_CONTACTS_THRESHOLD);
            }
            
            // 2. 检查短信数量
            int smsCount = querySmsCount(context);
            Log.d(TAG, "短信数量: " + smsCount);
            resultMap.put("smsCount", smsCount);
            if (smsCount < MIN_SMS_THRESHOLD) {
                anomalyCount++;
                hasAnomaly = true;
                Log.d(TAG, "短信数量异常: " + smsCount + " < " + MIN_SMS_THRESHOLD);
            }
            
            // 3. 检查通话记录数量
            int callCount = queryCallLogCount(context);
            Log.d(TAG, "通话记录数量: " + callCount);
            resultMap.put("callCount", callCount);
            if (callCount < MIN_CALLS_THRESHOLD) {
                anomalyCount++;
                hasAnomaly = true;
                Log.d(TAG, "通话记录数量异常: " + callCount + " < " + MIN_CALLS_THRESHOLD);
            }
            
            // 4. 检查已安装应用列表
            boolean isEmulatorAppList = checkInstallAppList(context);
            resultMap.put("isEmulatorAppList", isEmulatorAppList);
            if (isEmulatorAppList) {
                anomalyCount++;
                hasAnomaly = true;
                Log.d(TAG, "检测到模拟器默认应用列表");
            }
            
            Log.d(TAG, "用户数据异常项数: " + anomalyCount);
            resultMap.put("result", hasAnomaly);
            resultMap.put("anomalyCount", anomalyCount);
            resultMap.put("threshold", "联系人<" + MIN_CONTACTS_THRESHOLD + ", 短信<" + MIN_SMS_THRESHOLD + ", 通话记录<" + MIN_CALLS_THRESHOLD + ", 模拟器应用匹配率>80%");
            
        } catch (Exception e) {
            Log.e(TAG, "用户数据检测异常: " + e.getMessage(), e);
            resultMap.put("result", false);
            resultMap.put("error", e.getMessage());
        }
        
        return resultMap;
    }
    
    /**
     * 查询联系人数量
     * 
     * @param context 上下文
     * @return 联系人数量
     */
    private static int queryContactCount(Context context) {
        try {
            if (!checkPermission(context, Manifest.permission.READ_CONTACTS)) {
                Log.w(TAG, "缺少READ_CONTACTS权限");
                return -1;
            }
            
            ContentResolver resolver = context.getContentResolver();
            Uri uri = android.provider.ContactsContract.Contacts.CONTENT_URI;
            
            try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                if (cursor != null) {
                    return cursor.getCount();
                }
            }
            return 0;
            
        } catch (Exception e) {
            Log.e(TAG, "查询联系人失败: " + e.getMessage());
            return -1;
        }
    }
    
    /**
     * 查询短信数量
     * 
     * @param context 上下文
     * @return 短信数量
     */
    private static int querySmsCount(Context context) {
        try {
            if (!checkPermission(context, Manifest.permission.READ_SMS)) {
                Log.w(TAG, "缺少READ_SMS权限");
                return -1;
            }
            
            ContentResolver resolver = context.getContentResolver();
            Uri uri = Uri.parse("content://sms");
            
            try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                if (cursor != null) {
                    return cursor.getCount();
                }
            }
            return 0;
            
        } catch (Exception e) {
            Log.e(TAG, "查询短信失败: " + e.getMessage());
            return -1;
        }
    }
    
    /**
     * 查询通话记录数量
     * 
     * @param context 上下文
     * @return 通话记录数量，如果没有权限返回-1
     */
    private static int queryCallLogCount(Context context) {
        try {
            // 检查权限
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "缺少READ_CALL_LOG权限");
                return -1;
            }
            
            ContentResolver resolver = context.getContentResolver();
            Uri uri = Uri.parse("content://call_log/calls");
            
            try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                if (cursor != null) {
                    return cursor.getCount();
                }
            }
            return 0;
            
        } catch (SecurityException e) {
            Log.e(TAG, "权限错误查询通话记录失败: " + e.getMessage());
            return -1;
        } catch (Exception e) {
            Log.e(TAG, "查询通话记录失败: " + e.getMessage());
            return -1;
        }
    }
    
    /**
     * 检查已安装应用列表是否匹配模拟器默认镜像
     * 
     * @param context 上下文
     * @return 是否匹配模拟器默认应用列表
     */
    private static boolean checkInstallAppList(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            List<PackageInfo> installedApps = pm.getInstalledPackages(0);
            
            // 模拟器常见预装应用列表
            String[] emulatorApps = {
                "com.android.providers.blockednumber",
                "com.android.providers.calendar",
                "com.android.providers.contacts",
                "com.android.providers.downloads.ui",
                "com.android.providers.media",
                "com.android.providers.partnersetup",
                "com.android.providers.settings",
                "com.android.providers.telephony",
                "com.android.proxyhandler",
                "com.android.smspush",
                "com.android.vpndialogs",
                "com.google.android.backuptransport",
                "com.google.android.ext.shared",
                "com.google.android.gms",
                "com.google.android.gsf",
                "com.google.android.onetimeinitializer",
                "com.google.android.partnersetup",
                "com.google.android.setupwizard",
                "com.google.android.syncadapters.contacts",
                "com.qualcomm.qti.telephonymanager"
            };
            
            int matchCount = 0;
            for (String app : emulatorApps) {
                for (PackageInfo installed : installedApps) {
                    if (installed.packageName.equals(app)) {
                        matchCount++;
                        break;
                    }
                }
            }
            
            // 如果匹配的应用数量超过阈值，认为是模拟器
            float matchRate = (float) matchCount / emulatorApps.length;
            Log.d(TAG, "模拟器应用匹配率: " + (matchRate * 100) + "%");
            
            return matchRate > 0.8f; // 超过80%匹配率
            
        } catch (Exception e) {
            Log.e(TAG, "检查已安装应用列表失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 设备配置痕迹检测
     * 
     * <p>检测原理：根据文献20、27，模拟器的设备配置通常保持默认状态，
     * 缺少真实设备的个性化配置痕迹。真实设备经过长期使用会有各种配置调整。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>检查自动更新时间/时区设置（模拟器通常为默认时区）</li>
     *   <li>检查屏幕亮度模式（模拟器通常为自动亮度）</li>
     *   <li>检查数据漫游开关状态（模拟器通常关闭）</li>
     *   <li>检查USB存储启用状态（模拟器通常启用）</li>
     *   <li>检查设备运行时间（模拟器通常运行时间较短）</li>
     *   <li>检查设备是否已初始化（provisioned状态）</li>
     *   <li>检查铃声和振动设置（模拟器通常为默认设置）</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到模拟器配置痕迹
     */
    public static Map<String, Object> detectDeviceConfigurationTraces(Context context) {
        Log.d(TAG, "开始执行设备配置痕迹检测");
        
        try {
            // 收集所有检测信息
            Map<String, Object> dataMap = new HashMap<>();
            boolean hasEmulatorTraces = false;
            List<String> detectedItems = new ArrayList<>();
            int defaultConfigCount = 0;
            
            // 1. 检查自动更新时间/时区设置
            boolean isDefaultTimeZone = checkAutoUpdateTimeZone(context);
            dataMap.put("isDefaultTimeZone", isDefaultTimeZone);
            dataMap.put("timeZone", java.util.TimeZone.getDefault().getID());
            if (isDefaultTimeZone) {
                Log.d(TAG, "时区设置为默认值");
                detectedItems.add("default_timezone");
                defaultConfigCount++;
            }
            
            // 2. 检查屏幕亮度模式
            boolean isAutoBrightness = checkScreenBrightnessMode(context);
            dataMap.put("isAutoBrightness", isAutoBrightness);
            if (isAutoBrightness) {
                Log.d(TAG, "屏幕亮度为自动模式");
                detectedItems.add("auto_brightness");
                defaultConfigCount++;
            }
            
            // 3. 检查数据漫游开关状态
            boolean isDataRoamingOff = checkDataRoaming(context);
            dataMap.put("isDataRoamingOff", isDataRoamingOff);
            if (isDataRoamingOff) {
                Log.d(TAG, "数据漫游已关闭");
                detectedItems.add("data_roaming_off");
                defaultConfigCount++;
            }
            
            // 4. 检查USB存储启用状态
            boolean isUsbStorageEnabled = checkUsbStorage(context);
            dataMap.put("isUsbStorageEnabled", isUsbStorageEnabled);
            if (isUsbStorageEnabled) {
                Log.d(TAG, "USB存储已启用");
                detectedItems.add("usb_storage_enabled");
                defaultConfigCount++;
            }
            
            // 5. 检查设备运行时间
            long uptimeMillis = android.os.SystemClock.elapsedRealtime();
            dataMap.put("uptimeMillis", uptimeMillis);
            dataMap.put("uptimeHours", uptimeMillis / (1000 * 60 * 60));
            boolean isShortUptime = checkDeviceUptime(uptimeMillis);
            if (isShortUptime) {
                Log.d(TAG, "设备运行时间过短: " + (uptimeMillis / (1000 * 60 * 60)) + "小时");
                detectedItems.add("short_uptime");
                defaultConfigCount++;
            }
            
            // 6. 检查设备是否已初始化
            boolean isNotProvisioned = checkDeviceProvisioned(context);
            dataMap.put("isNotProvisioned", isNotProvisioned);
            if (isNotProvisioned) {
                Log.d(TAG, "设备未完成初始化");
                detectedItems.add("not_provisioned");
                defaultConfigCount++;
            }
            
            // 7. 检查铃声和振动设置
            boolean isDefaultRingtone = checkRingtoneSettings(context);
            dataMap.put("isDefaultRingtone", isDefaultRingtone);
            if (isDefaultRingtone) {
                Log.d(TAG, "铃声设置为默认值");
                detectedItems.add("default_ringtone");
                defaultConfigCount++;
            }
            
            // 如果多个配置都是默认值，认为是模拟器
            hasEmulatorTraces = defaultConfigCount >= 4;
            Log.d(TAG, "设备配置痕迹检测完成，默认配置项: " + defaultConfigCount + "/7");
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            dataMap.put("defaultConfigCount", defaultConfigCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "默认配置项数量 >= 4");
            
            resultMap.put("result", hasEmulatorTraces);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "设备配置痕迹检测异常: " + e.getMessage(), e);
            // 返回异常情况的结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查自动更新时间/时区设置
     * 
     * @param context 上下文
     * @return 是否为默认时区
     */
    private static boolean checkAutoUpdateTimeZone(Context context) {
        try {
            String timeZone = java.util.TimeZone.getDefault().getID();
            Log.d(TAG, "当前时区: " + timeZone);
            
            // 检查是否为常见默认时区（模拟器通常使用这些时区）
            String[] defaultTimeZones = {
                "UTC",
                "GMT",
                "America/Los_Angeles",
                "America/New_York",
                "Europe/London"
            };
            
            for (String tz : defaultTimeZones) {
                if (timeZone.equals(tz)) {
                    return true;
                }
            }
            
            return false;
            
        } catch (Exception e) {
            Log.w(TAG, "检查时区设置失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 检查屏幕亮度模式
     * 
     * @param context 上下文
     * @return 是否为自动亮度模式
     */
    private static boolean checkScreenBrightnessMode(Context context) {
        try {
            int brightnessMode = Settings.System.getInt(
                context.getContentResolver(),
                Settings.System.SCREEN_BRIGHTNESS_MODE
            );
            
            // SCREEN_BRIGHTNESS_MODE_AUTOMATIC = 1, MANUAL = 0
            return brightnessMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
            
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "无法获取屏幕亮度设置");
            return false;
        }
    }
    
    /**
     * 检查数据漫游开关状态
     * 
     * @param context 上下文
     * @return 数据漫游是否关闭
     */
    private static boolean checkDataRoaming(Context context) {
        try {
            int dataRoaming = Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.DATA_ROAMING
            );
            return dataRoaming == 0;
            
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "无法获取数据漫游设置");
            return true; // 默认认为关闭
        }
    }
    
    /**
     * 检查USB存储启用状态
     * 
     * @param context 上下文
     * @return USB存储是否启用
     */
    private static boolean checkUsbStorage(Context context) {
        try {
            // 检查USB配置
            int usbConfig = Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.ADB_ENABLED
            );
            return usbConfig == 1;
            
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "无法获取USB存储设置");
            return false;
        }
    }
    
    /**
     * 检查设备运行时间
     * 
     * @param uptimeMillis 运行时间（毫秒）
     * @return 运行时间是否过短
     */
    private static boolean checkDeviceUptime(long uptimeMillis) {
        // 运行时间小于24小时认为是新启动的设备
        long oneHour = 1000 * 60 * 60;
        return uptimeMillis < (24 * oneHour);
    }
    
    /**
     * 检查设备是否已初始化
     * 
     * @param context 上下文
     * @return 设备是否未完成初始化
     */
    private static boolean checkDeviceProvisioned(Context context) {
        try {
            int deviceProvisioned = Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.DEVICE_PROVISIONED
            );
            return deviceProvisioned == 0;
            
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "无法获取设备初始化状态");
            return true; // 默认认为未初始化
        }
    }
    
    /**
     * 检查铃声和振动设置
     * 
     * @param context 上下文
     * @return 是否为默认铃声设置
     */
    private static boolean checkRingtoneSettings(Context context) {
        try {
            // 检查通知铃声是否为默认
            String notificationRingtone = Settings.System.getString(
                context.getContentResolver(),
                Settings.System.NOTIFICATION_SOUND
            );
            
            // 检查铃声是否为默认
            String ringtone = Settings.System.getString(
                context.getContentResolver(),
                Settings.System.RINGTONE
            );
            
            // 检查振动是否开启
            int vibrateWhenRinging = Settings.System.getInt(
                context.getContentResolver(),
                Settings.System.VIBRATE_WHEN_RINGING
            );
            
            // 如果铃声为null或空，说明使用默认铃声
            boolean isDefaultRingtone = (notificationRingtone == null || notificationRingtone.isEmpty()) ||
                                       (ringtone == null || ringtone.isEmpty());
            
            // 振动设置通常为0（关闭）或1（仅静音时振动）
            boolean isDefaultVibrate = (vibrateWhenRinging == 0 || vibrateWhenRinging == 1);
            
            return isDefaultRingtone && isDefaultVibrate;
            
        } catch (Exception e) {
            Log.w(TAG, "检查铃声设置失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * UI环境检测
     * 
     * <p>检测原理：根据文献20，模拟器的系统UI设置通常为默认值。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>检查屏幕亮度模式（是否为自动）</li>
     *   <li>检查时区设置（是否为GMT/UTC等默认时区）</li>
     *   <li>检查ADB调试是否开启</li>
     *   <li>检查开发者选项是否开启</li>
     *   <li>检查USB调试状态</li>
     *   <li>多个设置均为默认值则返回true</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到UI环境异常
     */
    public static Map<String, Object> detectUIEnvironmentAnomaly(Context context) {
        Log.d(TAG, "开始执行UI环境检测");
        
        try {
            int defaultSettingsCount = 0;
            
            // 收集所有检测信息
            Map<String, Object> dataMap = new HashMap<>();
            List<String> detectedItems = new ArrayList<>();
            
            // 1. 检查屏幕亮度模式
            boolean isBrightnessDefault = checkScreenBrightnessMode(context);
            dataMap.put("isBrightnessDefault", isBrightnessDefault);
            if (isBrightnessDefault) {
                defaultSettingsCount++;
                Log.d(TAG, "屏幕亮度模式为默认值");
                detectedItems.add("default_brightness");
            }
            
            // 2. 检查时区设置
            boolean isTimeZoneDefault = checkTimeZoneSetting();
            dataMap.put("isTimeZoneDefault", isTimeZoneDefault);
            if (isTimeZoneDefault) {
                defaultSettingsCount++;
                Log.d(TAG, "时区设置为默认值");
                detectedItems.add("default_timezone");
            }
            
            // 3. 检查ADB调试状态
            boolean isAdbEnabled = checkAdbDebugging(context);
            dataMap.put("isAdbEnabled", isAdbEnabled);
            if (isAdbEnabled) {
                defaultSettingsCount++;
                Log.d(TAG, "ADB调试已开启");
                detectedItems.add("adb_enabled");
            }
            
            // 4. 检查开发者选项
            boolean isDeveloperOptionsEnabled = checkDeveloperOptions(context);
            dataMap.put("isDeveloperOptionsEnabled", isDeveloperOptionsEnabled);
            if (isDeveloperOptionsEnabled) {
                defaultSettingsCount++;
                Log.d(TAG, "开发者选项已开启");
                detectedItems.add("developer_options_enabled");
            }
            
            // 5. 检查USB调试状态
            boolean isUsbDebuggingEnabled = checkUsbDebugging(context);
            dataMap.put("isUsbDebuggingEnabled", isUsbDebuggingEnabled);
            if (isUsbDebuggingEnabled) {
                defaultSettingsCount++;
                Log.d(TAG, "USB调试已开启");
                detectedItems.add("usb_debugging_enabled");
            }
            
            // 如果多个设置都是默认值，认为是模拟器
            boolean isAnomaly = defaultSettingsCount >= 3;
            Log.d(TAG, "UI环境异常评分: " + defaultSettingsCount + "/5");
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            dataMap.put("defaultSettingsCount", defaultSettingsCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "默认设置项数量 >= 3");
            
            resultMap.put("result", isAnomaly);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "UI环境检测异常: " + e.getMessage(), e);
            // 返回异常情况的结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查时区设置
     * 
     * @return 是否为默认时区
     */
    private static boolean checkTimeZoneSetting() {
        String timeZone = java.util.TimeZone.getDefault().getID();
        Log.d(TAG, "当前时区: " + timeZone);
        
        // 检查是否为常见默认时区
        String[] defaultTimeZones = {
            "UTC",
            "GMT",
            "America/Los_Angeles",
            "America/New_York"
        };
        
        for (String tz : defaultTimeZones) {
            if (timeZone.equals(tz)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查ADB调试状态
     * 
     * @param context 上下文
     * @return ADB调试是否开启
     */
    private static boolean checkAdbDebugging(Context context) {
        try {
            int adbDebugging = Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.ADB_ENABLED
            );
            return adbDebugging == 1;
            
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "无法获取ADB调试设置");
            return false;
        }
    }
    
    /**
     * 检查开发者选项
     * 
     * @param context 上下文
     * @return 开发者选项是否开启
     */
    private static boolean checkDeveloperOptions(Context context) {
        try {
            // 检查开发者选项是否启用（在Android 4.2+中隐藏但可访问）
            int developerOptions = Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
            );
            return developerOptions == 1;
            
        } catch (Settings.SettingNotFoundException e) {
            Log.w(TAG, "无法获取开发者选项设置");
            return false;
        }
    }
    
    /**
     * 检查USB调试状态
     * 
     * @param context 上下文
     * @return USB调试是否开启
     */
    private static boolean checkUsbDebugging(Context context) {
        try {
            // 通过反射获取USB调试状态
            Class<?> settingsClass = Settings.Global.class;
            Field field = settingsClass.getField("USB_DEBUGGING");
            int usbDebugging = Settings.Global.getInt(
                context.getContentResolver(),
                Settings.Global.ADB_ENABLED // 使用ADB_ENABLED作为近似
            );
            return usbDebugging == 1;
            
        } catch (Exception e) {
            Log.w(TAG, "无法获取USB调试设置");
            return false;
        }
    }
    
    /**
     * 行为差异检测
     * 
     * <p>检测原理：根据文献21，模拟器在某些应用行为上存在缺陷。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>测试短信发送功能（检查电话功能、SIM卡状态）</li>
     *   <li>测试动态库加载（尝试加载不存在的库）</li>
     *   <li>测试网络连接（连接到测试服务器）</li>
     *   <li>测试服务绑定（检查权限）</li>
     *   <li>测试电池状态（模拟器电池通常固定为100%）</li>
     *   <li>任一测试失败或异常则返回true</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到行为异常
     */
    public static Map<String, Object> detectBehaviorAnomalies(Context context) {
        Log.d(TAG, "开始执行行为差异检测");
        
        try {
            // 收集所有检测信息
            Map<String, Object> dataMap = new HashMap<>();
            List<String> detectedItems = new ArrayList<>();
            
            // 1. 测试电话功能
            boolean isTelephonyAnomalous = testTelephonyFeature(context);
            dataMap.put("isTelephonyAnomalous", isTelephonyAnomalous);
            if (isTelephonyAnomalous) {
                Log.d(TAG, "电话功能异常");
                detectedItems.add("telephony_anomaly");
            }
            
            // 2. 测试动态库加载
            boolean isNativeLibraryAnomalous = testNativeLibraryLoading();
            dataMap.put("isNativeLibraryAnomalous", isNativeLibraryAnomalous);
            if (isNativeLibraryAnomalous) {
                Log.d(TAG, "动态库加载异常");
                detectedItems.add("native_library_anomaly");
            }
            
            // 3. 测试网络连接
            boolean isNetworkAnomalous = testNetworkConnectivity();
            dataMap.put("isNetworkAnomalous", isNetworkAnomalous);
            if (isNetworkAnomalous) {
                Log.d(TAG, "网络连接异常");
                detectedItems.add("network_anomaly");
            }
            
            // 4. 测试电池状态
            boolean isBatteryAnomalous = testBatteryStatus(context);
            dataMap.put("isBatteryAnomalous", isBatteryAnomalous);
            if (isBatteryAnomalous) {
                Log.d(TAG, "电池状态异常");
                detectedItems.add("battery_anomaly");
            }
            
            // 5. 测试SIM卡状态
            boolean isSimCardAnomalous = testSimCardStatus(context);
            dataMap.put("isSimCardAnomalous", isSimCardAnomalous);
            if (isSimCardAnomalous) {
                Log.d(TAG, "SIM卡状态异常");
                detectedItems.add("sim_card_anomaly");
            }
            
            // 检查是否有任何异常
            boolean isAnomaly = isTelephonyAnomalous || 
                               isNativeLibraryAnomalous || 
                               isNetworkAnomalous || 
                               isBatteryAnomalous || 
                               isSimCardAnomalous;
            
            if (isAnomaly) {
                Log.d(TAG, "检测到行为异常: " + detectedItems);
            } else {
                Log.d(TAG, "未检测到行为异常");
            }
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("detectedCount", detectedItems.size());
            dataMap.put("threshold", "检测到任何一项行为异常");
            
            resultMap.put("result", isAnomaly);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "行为差异检测异常: " + e.getMessage(), e);
            // 返回异常情况的结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 测试电话功能
     * 
     * @param context 上下文
     * @return 是否异常
     */
    private static boolean testTelephonyFeature(Context context) {
        try {
            if (!checkPermission(context, Manifest.permission.READ_PHONE_STATE)) {
                Log.w(TAG, "缺少READ_PHONE_STATE权限");
                return false;
            }
            
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) {
                Log.d(TAG, "电话管理器不可用");
                return true;
            }
            
            // 检查电话状态
            int state = tm.getCallState();
            Log.d(TAG, "电话状态: " + state);
            
            // 检查设备ID
            String deviceId = tm.getDeviceId();
            Log.d(TAG, "设备ID: " + (deviceId != null ? "可用" : "不可用"));
            
            // 检查网络运营商
            String networkOperator = tm.getNetworkOperatorName();
            Log.d(TAG, "网络运营商: " + networkOperator);
            
            // 如果所有信息都不可用，可能是模拟器
            return deviceId == null && 
                   (networkOperator.isEmpty() || networkOperator.equals("unknown"));
            
        } catch (Exception e) {
            Log.e(TAG, "测试电话功能失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 测试动态库加载
     * 
     * @return 是否异常
     */
    private static boolean testNativeLibraryLoading() {
        try {
            // 尝试加载一个不可能存在的库
            System.loadLibrary("nonexistent_library_xyz123");
            return false; // 加载成功，异常
        } catch (UnsatisfiedLinkError e) {
            // 这是预期的行为
            Log.d(TAG, "预期的加载失败: " + e.getMessage());
            return false;
        } catch (Exception e) {
            Log.w(TAG, "测试动态库加载异常: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 测试网络连接
     * 
     * @return 是否异常
     */
    private static boolean testNetworkConnectivity() {
        try {
            // 创建一个测试服务器连接
            final CountDownLatch latch = new CountDownLatch(1);
            final AtomicBoolean isConnected = new AtomicBoolean(false);
            final AtomicBoolean isTimeout = new AtomicBoolean(false);
            
            new Thread(() -> {
                try {
                    // URL url = new URL("http://www.google.com");
                    URL url = new URL("https://www.baidu.com");
                    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                    connection.setConnectTimeout(3000);
                    connection.setReadTimeout(3000);
                    connection.setRequestMethod("HEAD");
                    
                    int responseCode = connection.getResponseCode();
                    isConnected.set(responseCode == 200);
                    connection.disconnect();
                } catch (Exception e) {
                    logW("网络连接测试失败: " + e.getMessage());
                    isConnected.set(false);
                } finally {
                    latch.countDown();
                }
            }).start();
            
            // 等待结果，带超时
            boolean completed = latch.await(4, TimeUnit.SECONDS);
            
            if (!completed) {
                logD("网络连接测试超时");
                return true;
            }
            
            return !isConnected.get();
            
        } catch (Exception e) {
            logE("测试网络连接异常", e);
            return false;
        }
    }
    
    /**
     * 测试电池状态
     * 
     * @param context 上下文
     * @return 是否异常
     */
    private static boolean testBatteryStatus(Context context) {
        try {
            Intent batteryIntent = context.registerReceiver(null, 
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            
            if (batteryIntent == null) {
                Log.w(TAG, "无法获取电池信息");
                return false;
            }
            
            int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            
            float batteryPct = level * 100 / (float) scale;
            Log.d(TAG, "电池电量: " + batteryPct + "%, 状态: " + status);
            
            // 检查电池状态
            boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                                status == BatteryManager.BATTERY_STATUS_FULL;
            
            // 模拟器通常电池固定为100%且不在充电
            if (batteryPct >= 99.0f && !isCharging) {
                Log.d(TAG, "检测到异常电池状态（固定100%）");
                return true;
            }
            
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "测试电池状态失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 测试SIM卡状态
     * 
     * @param context 上下文
     * @return 是否异常
     */
    private static boolean testSimCardStatus(Context context) {
        try {
            if (!checkPermission(context, Manifest.permission.READ_PHONE_STATE)) {
                Log.w(TAG, "缺少READ_PHONE_STATE权限");
                return false;
            }
            
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) {
                return true;
            }
            
            int simState = tm.getSimState();
            Log.d(TAG, "SIM卡状态: " + simState);
            
            // 检查SIM卡状态
            // SIM_STATE_ABSENT = 1, SIM_STATE_READY = 5
            if (simState == TelephonyManager.SIM_STATE_ABSENT) {
                Log.d(TAG, "SIM卡不存在");
                return true;
            }
            
            // 检查IMSI
            String subscriberId = tm.getSubscriberId();
            Log.d(TAG, "IMSI: " + (subscriberId != null ? "可用" : "不可用"));
            
            if (subscriberId == null) {
                // 非系统应用可能屏蔽了 IMSI 的读取
                Log.d(TAG, "IMSI不可用，可能是权限限制");
            }
            
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "测试SIM卡状态失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 安装来源检测
     * 
     * <p>检测原理：模拟器中应用通常通过ADB安装，而非应用商店。</p>
     * 
     * <h2>实现要点：</h2>
     * <ul>
     *   <li>获取应用安装来源（PackageManager.getInstallerPackageName）</li>
     *   <li>检查来源是否为null或"com.android.shell"（ADB安装）</li>
     *   <li>返回true如果是ADB安装</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return 检测结果，true表示检测到ADB安装
     */
    public static Map<String, Object> detectInstallSourceAnomaly(Context context) {
        Log.d(TAG, "开始执行安装来源检测");
        
        try {
            PackageManager pm = context.getPackageManager();
            String installerPackageName = pm.getInstallerPackageName(context.getPackageName());
            
            Log.d(TAG, "安装来源: " + (installerPackageName != null ? installerPackageName : "未知"));
            
            // ADB安装的特征来源
            String[] adbInstallers = {
                null,  // 通过ADB安装时可能是null
                "com.android.shell",  // 标准的ADB安装来源
                "cmd"  // 有时是cmd
            };
            
            // 收集所有检测信息
            Map<String, Object> dataMap = new HashMap<>();
            boolean isAnomaly = false;
            List<String> detectedItems = new ArrayList<>();
            
            dataMap.put("installerPackageName", installerPackageName);
            
            // 检查是否是ADB安装
            for (String installer : adbInstallers) {
                if (installerPackageName == null && installer == null) {
                    Log.d(TAG, "检测到ADB安装（安装来源为null）");
                    detectedItems.add("adb_install_null");
                    isAnomaly = true;
                    break;
                }
                if (installerPackageName != null && installerPackageName.equals(installer)) {
                    Log.d(TAG, "检测到ADB安装（安装来源: " + installerPackageName + "）");
                    detectedItems.add("adb_install_" + installerPackageName);
                    isAnomaly = true;
                    break;
                }
            }
            
            // 如果不是ADB安装，检查是否来自模拟器相关的安装器
            if (!isAnomaly && installerPackageName != null) {
                String lowerInstaller = installerPackageName.toLowerCase();
                if (lowerInstaller.contains("emulator") || 
                    lowerInstaller.contains("模拟器") ||
                    lowerInstaller.contains("bluestacks") ||
                    lowerInstaller.contains("nox")) {
                    Log.d(TAG, "检测到模拟器安装器");
                    detectedItems.add("emulator_installer_" + lowerInstaller);
                    isAnomaly = true;
                }
            }
            
            Log.d(TAG, "安装来源检测结果: " + isAnomaly);
            
            // 构建返回结果
            Map<String, Object> resultMap = new HashMap<>();
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "安装来源为null、com.android.shell、cmd 或 包含模拟器相关关键字");
            
            resultMap.put("result", isAnomaly);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "安装来源检测异常: " + e.getMessage(), e);
            // 返回异常情况的结果
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    // ==================== 辅助方法 ====================
    
    /**
     * 检查权限
     * 
     * @param context 上下文
     * @param permission 权限名
     * @return 是否有权限
     */
    private static boolean checkPermission(Context context, String permission) {
        int result = context.checkCallingOrSelfPermission(permission);
        return result == PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * 运行所有检测方法
     * 
     * <p>该方法依次执行所有7个检测方法，并汇总检测结果。</p>
     * 
     * @param context 上下文对象
     * @return DetectionResult 检测结果对象
     */
    public static DetectionResult runAllDetections(Context context) {
        Log.d(TAG, "========== 开始运行所有检测 ==========");
        
        DetectionResult result = new DetectionResult("AppLayerDetector");
        
        try {
            // 1. 自动化交互检测
            Map<String, Object> automatedInteractionResult = detectAutomatedInteraction(context);
            boolean automatedInteraction = (boolean) automatedInteractionResult.get("result");
            result.addDetection("AutomatedInteraction", automatedInteraction);
            result.addDetectionData("AutomatedInteraction", automatedInteractionResult);
            
            // 2. 调试环境检测
            Map<String, Object> debuggingEnvironmentResult = detectDebuggingEnvironment(context);
            boolean debuggingEnvironment = (boolean) debuggingEnvironmentResult.get("result");
            result.addDetection("DebuggingEnvironment", debuggingEnvironment);
            result.addDetectionData("DebuggingEnvironment", debuggingEnvironmentResult);
            
            // 3. 用户数据检测
            Map<String, Object> usageProfileResult = detectUsageProfileAnomaly(context);
            boolean usageProfileAnomaly = (boolean) usageProfileResult.get("result");
            result.addDetection("UsageProfileAnomaly", usageProfileAnomaly);
            result.addDetectionData("UsageProfileAnomaly", usageProfileResult);
            
            // 4. 设备配置痕迹检测
            Map<String, Object> deviceConfigurationTracesResult = detectDeviceConfigurationTraces(context);
            boolean deviceConfigurationTraces = (boolean) deviceConfigurationTracesResult.get("result");
            result.addDetection("DeviceConfigurationTraces", deviceConfigurationTraces);
            result.addDetectionData("DeviceConfigurationTraces", deviceConfigurationTracesResult);
            
            // 5. UI环境检测
            Map<String, Object> uiEnvironmentAnomalyResult = detectUIEnvironmentAnomaly(context);
            boolean uiEnvironmentAnomaly = (boolean) uiEnvironmentAnomalyResult.get("result");
            result.addDetection("UIEnvironmentAnomaly", uiEnvironmentAnomaly);
            result.addDetectionData("UIEnvironmentAnomaly", uiEnvironmentAnomalyResult);
            
            // 6. 行为差异检测
            Map<String, Object> behaviorAnomaliesResult = detectBehaviorAnomalies(context);
            boolean behaviorAnomalies = (boolean) behaviorAnomaliesResult.get("result");
            result.addDetection("BehaviorAnomalies", behaviorAnomalies);
            result.addDetectionData("BehaviorAnomalies", behaviorAnomaliesResult);
            
            // 7. 安装来源检测
            Map<String, Object> installSourceAnomalyResult = detectInstallSourceAnomaly(context);
            boolean installSourceAnomaly = (boolean) installSourceAnomalyResult.get("result");
            result.addDetection("InstallSourceAnomaly", installSourceAnomaly);
            result.addDetectionData("InstallSourceAnomaly", installSourceAnomalyResult);
            
        } catch (Exception e) {
            Log.e(TAG, "运行检测时发生异常: " + e.getMessage(), e);
        }
        
        Log.d(TAG, "========== 检测完成 ==========");
        Log.d(TAG, result.toString());
        
        return result;
    }
    
    /**
     * 快速检测
     * 
     * <p>运行最关键的几个检测方法，快速判断是否为模拟器环境。</p>
     * 
     * <h2>快速检测包含：</h2>
     * <ul>
     *   <li>调试环境检测</li>
     *   <li>用户数据检测</li>
     *   <li>安装来源检测</li>
     * </ul>
     * 
     * @param context 上下文对象
     * @return true表示可能是模拟器
     */
    public static boolean quickDetect(Context context) {
        Log.d(TAG, "========== 开始快速检测 ==========");
        
        try {
            // 1. 调试环境检测（最重要）
            Map<String, Object> debuggingResult = detectDebuggingEnvironment(context);
            boolean isDebugging = (boolean) debuggingResult.get("result");
            if (isDebugging) {
                Log.d(TAG, "快速检测结果: 检测到调试环境");
                return true;
            }
            
            // 2. 用户数据检测
            Map<String, Object> usageProfileResult = detectUsageProfileAnomaly(context);
            boolean usageProfileAnomaly = (boolean) usageProfileResult.get("result");
            if (usageProfileAnomaly) {
                Log.d(TAG, "快速检测结果: 检测到用户数据异常");
                return true;
            }
            
            // 3. 安装来源检测
            Map<String, Object> installSourceResult = detectInstallSourceAnomaly(context);
            boolean isInstallSourceAnomaly = (boolean) installSourceResult.get("result");
            if (isInstallSourceAnomaly) {
                Log.d(TAG, "快速检测结果: 检测到安装来源异常");
                return true;
            }
            
            Log.d(TAG, "快速检测结果: 未检测到模拟器特征");
            return false;
            
        } catch (Exception e) {
            Log.e(TAG, "快速检测异常: " + e.getMessage(), e);
            return false;
        }
    }
    
    // ==================== 检测结果类 ====================
    
    /**
     * 检测结果内部类
     * 
     * <p>用于封装检测结果，包含检测项映射、检测总数、阳性数等信息。</p>
     * 
     * <h2>主要功能：</h2>
     * <ul>
     *   <li>addDetection() - 添加单个检测结果</li>
     *   <li>isEmulator() - 判断是否为模拟器</li>
     *   <li>getDetectionRate() - 获取检测阳性率</li>
     *   <li>toString() - 格式化输出结果</li>
     * </ul>
     */
    public static final class DetectionResult {
        
        /** 检测层名称 */
        private final String detectionLayer;
        
        /** 检测项映射：检测名称 -> 检测结果 */
        private final Map<String, Boolean> detections;
        
        /** 检测数据映射：检测名称 -> 具体检测数据 */
        private final Map<String, Map<String, Object>> detectionData;
        
        /** 检测总数 */
        private int totalDetections;
        
        /** 阳性数（检测到模拟器特征的项数） */
        private int positiveDetections;
        
        /**
         * 构造方法
         * 
         * @param detectionLayer 检测层名称
         */
        public DetectionResult(String detectionLayer) {
            this.detectionLayer = detectionLayer;
            this.detections = new HashMap<>();
            this.detectionData = new HashMap<>();
            this.totalDetections = 0;
            this.positiveDetections = 0;
        }
        
        /**
         * 添加检测结果
         * 
         * @param detectionName 检测名称
         * @param isPositive 是否为阳性（检测到模拟器特征）
         */
        public void addDetection(String detectionName, boolean isPositive) {
            detections.put(detectionName, isPositive);
            totalDetections++;
            if (isPositive) {
                positiveDetections++;
            }
            Log.d(TAG, "检测项: " + detectionName + " = " + (isPositive ? "阳性" : "阴性"));
        }
        
        /**
         * 添加检测项目的具体数据
         * 
         * @param detectionName 检测名称
         * @param data 检测的具体数据
         */
        public void addDetectionData(String detectionName, Map<String, Object> data) {
            detectionData.put(detectionName, data);
        }
        
        /**
         * 获取检测项目的具体数据
         * 
         * @param detectionName 检测名称
         * @return 检测的具体数据
         */
        public Map<String, Object> getDetectionData(String detectionName) {
            return detectionData.get(detectionName);
        }
        
        /**
         * 获取所有检测数据
         * 
         * @return 所有检测数据的只读视图
         */
        public Map<String, Map<String, Object>> getAllDetectionData() {
            return new HashMap<>(detectionData);
        }
        
        /**
         * 判断是否为模拟器
         * 
         * <p>判断逻辑：有任一检测阳性即判定为模拟器。</p>
         * 
         * @return true表示检测到模拟器
         */
        public boolean isEmulator() {
            // 任一检测阳性即判定为模拟器
            return positiveDetections > 0;
        }
        
        /**
         * 获取检测阳性率
         * 
         * @return 阳性率（0.0 - 1.0）
         */
        public float getDetectionRate() {
            if (totalDetections == 0) {
                return 0.0f;
            }
            return (float) positiveDetections / totalDetections;
        }
        
        /**
         * 获取检测总数
         * 
         * @return 检测总数
         */
        public int getTotalDetections() {
            return totalDetections;
        }
        
        /**
         * 获取阳性数
         * 
         * @return 阳性数
         */
        public int getPositiveDetections() {
            return positiveDetections;
        }
        
        /**
         * 获取阳性数（兼容性方法）
         * 
         * @return 阳性数
         */
        public int getPositiveCount() {
            return positiveDetections;
        }
        
        /**
         * 获取检测总数（兼容性方法）
         * 
         * @return 检测总数
         */
        public int getTotalCount() {
            return totalDetections;
        }
        
        /**
         * 获取检测层名称
         * 
         * @return 检测层名称
         */
        public String getDetectionLayer() {
            return detectionLayer;
        }
        
        /**
         * 获取检测项映射
         * 
         * @return 检测项映射的只读视图
         */
        public Map<String, Boolean> getDetections() {
            return new HashMap<>(detections);
        }
        
        /**
         * 获取置信度
         * 
         * <p>根据阳性率计算模拟器检测的置信度。</p>
         * 
         * @return 置信度等级
         */
        public String getConfidenceLevel() {
            float rate = getDetectionRate();
            if (rate >= 0.7f) {
                return "高";
            } else if (rate >= 0.4f) {
                return "中";
            } else if (rate > 0) {
                return "低";
            } else {
                return "无";
            }
        }
        
        /**
         * 格式化输出检测结果
         * 
         * @return 格式化的结果字符串
         */
        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("\n");
            sb.append("╔════════════════════════════════════════════════════════════╗\n");
            sb.append("║              应用层模拟器检测结果                         ║\n");
            sb.append("╠════════════════════════════════════════════════════════════╣\n");
            sb.append(String.format("║ 检测层: %-46s ║\n", detectionLayer));
            sb.append(String.format("║ 检测总数: %-43d ║\n", totalDetections));
            sb.append(String.format("║ 阳性数: %-45d ║\n", positiveDetections));
            sb.append(String.format("║ 阳性率: %-45.2f%% ║\n", getDetectionRate() * 100));
            sb.append(String.format("║ 置信度: %-45s ║\n", getConfidenceLevel()));
            sb.append(String.format("║ 判定结果: %-43s ║\n", isEmulator() ? "模拟器" : "真实设备"));
            sb.append("╠════════════════════════════════════════════════════════════╣\n");
            sb.append("║ 检测详情:                                                ║\n");
            
            for (Map.Entry<String, Boolean> entry : detections.entrySet()) {
                String name = entry.getKey();
                boolean result = entry.getValue();
                String status = result ? "阳性" : "阴性";
                String displayName = formatDetectionName(name);
                sb.append(String.format("║   %-20s : %-28s ║\n", displayName, status));
            }
            
            sb.append("╚════════════════════════════════════════════════════════════╝");
            
            return sb.toString();
        }
        
        /**
         * 格式化检测名称
         * 
         * @param name 原始名称
         * @return 格式化后的名称
         */
        private String formatDetectionName(String name) {
            // 将驼峰命名转换为空格分隔
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                if (Character.isUpperCase(c) && i > 0) {
                    result.append(' ');
                }
                result.append(c);
            }
            return result.toString();
        }
        
        /**
         * 获取检测结果摘要
         * 
         * @return 检测结果摘要字符串
         */
        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("应用层检测: 阳性%d/%d", positiveDetections, totalDetections));
            if (positiveDetections > 0) {
                sb.append(" (检测到模拟器特征)");
            }
            return sb.toString();
        }
        
        /**
         * 获取JSON格式的检测结果
         * 
         * @return JSON格式的结果字符串
         */
        public String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"layer\":\"").append(detectionLayer).append("\",");
            sb.append("\"isEmulator\":").append(isEmulator()).append(",");
            sb.append("\"totalCount\":").append(totalDetections).append(",");
            sb.append("\"positiveCount\":").append(positiveDetections).append(",");
            sb.append("\"detectionRate\":").append(getDetectionRate()).append(",");
            sb.append("\"confidenceLevel\":\"").append(getConfidenceLevel()).append("\",");
            sb.append("\"detections\":{");
            boolean first = true;
            for (Map.Entry<String, Boolean> entry : detections.entrySet()) {
                if (!first) {
                    sb.append(",");
                }
                sb.append("\"").append(entry.getKey()).append("\":").append(entry.getValue());
                first = false;
            }
            sb.append("},");
            
            // 添加检测数据
            sb.append("\"detectionData\":{");
            first = true;
            for (Map.Entry<String, Map<String, Object>> entry : detectionData.entrySet()) {
                if (!first) {
                    sb.append(",");
                }
                sb.append("\"").append(entry.getKey()).append("\":{");
                boolean firstData = true;
                for (Map.Entry<String, Object> dataEntry : entry.getValue().entrySet()) {
                    if (!firstData) {
                        sb.append(",");
                    }
                    sb.append("\"").append(dataEntry.getKey()).append("\":");
                    Object value = dataEntry.getValue();
                    if (value instanceof String) {
                        sb.append("\"").append(value).append("\"");
                    } else if (value instanceof Number) {
                        sb.append(value);
                    } else if (value instanceof Boolean) {
                        sb.append(value);
                    } else {
                        sb.append("\"").append(value.toString()).append("\"");
                    }
                    firstData = false;
                }
                sb.append("}");
                first = false;
            }
            sb.append("}");
            
            sb.append("}");
            return sb.toString();
        }
        
        /**
         * 从JSON字符串解析检测结果
         * 
         * @param json JSON字符串
         * @return DetectionResult对象
         */
        public static DetectionResult fromJson(String json) {
            // 首先解析出detectionLayer
            String layerName = "";
            String layerKey = "\"layer\":\"";
            int layerStart = json.indexOf(layerKey);
            if (layerStart >= 0) {
                layerStart += layerKey.length();
                int layerEnd = json.indexOf("\"", layerStart);
                if (layerEnd > layerStart) {
                    layerName = json.substring(layerStart, layerEnd);
                }
            }
            
            // 使用layerName创建DetectionResult对象
            DetectionResult result = new DetectionResult(layerName);
            
            try {
                // 解析 totalCount
                String totalCountKey = "\"totalCount\":";
                int totalCountStart = json.indexOf(totalCountKey);
                if (totalCountStart >= 0) {
                    totalCountStart += totalCountKey.length();
                    int totalCountEnd = json.indexOf(",", totalCountStart);
                    if (totalCountEnd > totalCountStart) {
                        int totalCount = Integer.parseInt(json.substring(totalCountStart, totalCountEnd).trim());
                        java.lang.reflect.Field totalField = DetectionResult.class.getDeclaredField("totalDetections");
                        totalField.setAccessible(true);
                        totalField.set(result, totalCount);
                    }
                }
                
                // 解析 positiveCount
                String positiveCountKey = "\"positiveCount\":";
                int positiveCountStart = json.indexOf(positiveCountKey);
                if (positiveCountStart >= 0) {
                    positiveCountStart += positiveCountKey.length();
                    int positiveCountEnd = json.indexOf(",", positiveCountStart);
                    if (positiveCountEnd > positiveCountStart) {
                        int positiveCount = Integer.parseInt(json.substring(positiveCountStart, positiveCountEnd).trim());
                        java.lang.reflect.Field positiveField = DetectionResult.class.getDeclaredField("positiveDetections");
                        positiveField.setAccessible(true);
                        positiveField.set(result, positiveCount);
                    }
                }
                
                // 解析 detections
                String detectionsKey = "\"detections\":{";
                int detectionsStart = json.indexOf(detectionsKey);
                if (detectionsStart >= 0) {
                    detectionsStart += detectionsKey.length();
                    int detectionsEnd = json.indexOf("}", detectionsStart);
                    if (detectionsEnd > detectionsStart) {
                        String detectionsJson = json.substring(detectionsStart, detectionsEnd);
                        // 解析每个检测项
                        int pos = 0;
                        while (pos < detectionsJson.length()) {
                            // 查找键
                            int keyStart = detectionsJson.indexOf("\"", pos);
                            if (keyStart < 0) break;
                            keyStart++;
                            int keyEnd = detectionsJson.indexOf("\"", keyStart);
                            if (keyEnd < 0) break;
                            String key = detectionsJson.substring(keyStart, keyEnd);
                            
                            // 查找值
                            int valueStart = detectionsJson.indexOf(":", keyEnd);
                            if (valueStart < 0) break;
                            valueStart++;
                            while (valueStart < detectionsJson.length() && detectionsJson.charAt(valueStart) == ' ') valueStart++;
                            
                            boolean value = detectionsJson.substring(valueStart).startsWith("true");
                            
                            // 使用反射获取并修改detections Map
                            java.lang.reflect.Field detectionsField = DetectionResult.class.getDeclaredField("detections");
                            detectionsField.setAccessible(true);
                            @SuppressWarnings("unchecked")
                            Map<String, Boolean> detectionsMap = (Map<String, Boolean>) detectionsField.get(result);
                            detectionsMap.put(key, value);
                            
                            pos = detectionsJson.indexOf(",", valueStart);
                            if (pos < 0) break;
                            pos++;
                        }
                    }
                }
                
            } catch (Exception e) {
                android.util.Log.e(TAG, "解析JSON失败: " + e.getMessage());
            }
            
            return result;
        }
    }
}
