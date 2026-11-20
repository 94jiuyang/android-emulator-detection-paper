package com.emulator.detector.hardwarelayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import com.emulator.detector.util.DetectionLogCollector;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import android.os.Bundle;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.Semaphore;

/**
 * 硬件层模拟器检测器
 * 
 * 本类提供11种硬件层模拟器检测方法，用于识别运行在Android模拟器环境中的应用。
 * 检测方法涵盖传感器分析、电源管理、CPU架构、性能时序、网络硬件、GPU渲染、
 * 温度/压力传感器、GPS位置等多个硬件维度。
 * 
 * 检测方法列表：
 * 1. 内存对齐访问检测 (detectByUnalignedAccess)
 * 2. 传感器数据统计检测 (detectBySensorStatistics)
 * 3. 电源与电池状态检测 (detectByPowerInfo)
 * 4. CPU架构检测 (detectCPUAnomaly)
 * 5. 时序分析与性能检测 (detectByTimingAnalysis)
 * 6. 网络接口硬件检测 (detectNetworkHardware)
 * 7. GPU渲染检测 (detectGPUAnomaly)
 * 8. 温度传感器检测 (detectTemperatureSensor)
 * 9. 压力传感器检测 (detectPressureSensor)
 * 10. GPS位置检测 (detectGPSAnomaly)
 * 11. 性能计数器检测 (detectPerformanceCounter)
 * 
 * 使用建议：
 * 1. 调用runAllDetections()执行完整检测流程
 * 2. 调用quickDetect()进行快速初步判断
 * 3. 根据DetectionResult.isEmulator()获取最终判断结果
 * 
 * 注意事项：
 * - JNI方法需要配合hardware-detector库使用
 * - 传感器检测需要相应硬件支持
 * - 部分检测需要root权限才能完整工作
 * 
 * @author JiuYang
 * @version 1.0.0
 */
public class HardwareLayerDetector {
    
    /** 类标签，用于日志输出 */
    private static final String TAG = "HardwareLayerDetector";
    private static final String LAYER_NAME = "HardwareLayer";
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
    
    /** 加速计均值阈值：低于此值可能是模拟器（文献8推荐阈值5.0） */
    public static final float ACCELEROMETER_MEAN_THRESHOLD = 5.0f;
    
    /** 传感器方差阈值：低于此值可能是模拟器 */
    public static final float SENSOR_VARIANCE_THRESHOLD = 0.1f;
    
    /** 时序阈值乘数：模拟器通常比真实设备慢2倍以上 */
    public static final float TIMING_THRESHOLD_MULTIPLIER = 2.0f;
    
    /** CPU核心数阈值：模拟器通常单核或双核 */
    public static final int CPU_CORE_THRESHOLD = 2;
    
    /** GPU渲染时间阈值：低于此值可能是模拟器（单位：ms） */
    public static final int GPU_RENDER_TIME_THRESHOLD = 10;
    
    /** 传感器样本数量：收集的数据样本数量 */
    public static final int SENSOR_SAMPLE_COUNT = 100;
    
    /** 传感器数据收集超时时间（毫秒） */
    public static final int SENSOR_COLLECTION_TIMEOUT = 5000;
    
    /** 电池状态检测超时时间（毫秒） */
    public static final int BATTERY_DETECTION_TIMEOUT = 3000;
    
    /** 温度传感器合理范围下限（摄氏度） */
    public static final float TEMPERATURE_MIN = -40.0f;
    
    /** 温度传感器合理范围上限（摄氏度） */
    public static final float TEMPERATURE_MAX = 85.0f;
    
    /** 压力传感器合理范围下限（hPa） */
    public static final float PRESSURE_MIN = 300.0f;
    
    /** 压力传感器合理范围上限（hPa） */
    public static final float PRESSURE_MAX = 1100.0f;
    
    /** 性能计数器异常阈值（指令执行时间毫秒） */
    public static final long PERFORMANCE_COUNTER_THRESHOLD = 100;
    
    /** 渲染性能异常阈值（纳秒） */
    public static final long RENDER_PERFORMANCE_THRESHOLD = 100000000L;
    
    // ==================== 模拟器关键词列表 ====================
    
    /** CPU信息中的模拟器特征关键词 */
    private static final String[] EMULATOR_CPU_KEYWORDS = {
        "goldfish",      // Android内核模拟器CPU
        "qemu",          // QEMU虚拟机
        "emulator",      // 模拟器通用标识
        "virtual",       // 虚拟化标识
        "android",       // Android相关
        "unknown"        // 未知CPU
    };
    
    /** 网络接口中的模拟器特征关键词 */
    private static final String[] EMULATOR_NETWORK_KEYWORDS = {
        "eth",           // 以太网接口（模拟器常用）
        "br",            // 网桥接口
        "vnic",          // 虚拟网络接口
        "vmnet",         // VMware虚拟网络
    };
    
    /** 虚拟网卡厂商MAC地址前缀（OUI） */
    private static final String[] VIRTUAL_MAC_PREFIXES = {
        "00:0C:29",      // VMware
        "00:15:5D",      // Hyper-V
        "00:50:56",      // VMware旧版
        "00:05:69",      // VirtualBox
        "08:00:27",      // VirtualBox
        "52:54:00",      // QEMU/KVM
        "00:16:E3",      // Parallels
        "00:1C:42",      // Parallels
    };
    
    /** 软件渲染器关键词 */
    private static final String[] SOFTWARE_RENDER_KEYWORDS = {
        "SwiftShader",   // Intel软件渲染
        "Google",        // Google软件渲染
        "Mesa",          // 开源图形库
        "llvmpipe",      // LLVM软件渲染
        "softpipe",      // 软件管道
        "swiftshader",   // SwiftShader小写
        "emulated",      // 软件模拟
        "Host",          // 宿主机渲染
    };
    
    // ==================== JNI库加载 ====================
    
    /** JNI库加载状态标记 */
    private static final AtomicBoolean jniLoaded = new AtomicBoolean(false);
    
    /** JNI加载错误信息 */
    private static final AtomicReference<String> jniLoadError = new AtomicReference<>();
    
    static {
        try {
            System.loadLibrary("hardware-detector");
            logD("JNI库加载成功: hardware-detector");
            jniLoaded.set(true);
        } catch (UnsatisfiedLinkError e) {
            logE("JNI库加载失败: " + e.getMessage(), null);
            jniLoadError.set("JNI库加载失败: " + e.getMessage());
            // 不抛出异常，允许Java层检测方法继续工作
        }
    }
    
    /**
     * 检查JNI库是否已加载
     * 
     * @return boolean true表示JNI库已加载，false表示未加载
     */
    public static boolean isJniLoaded() {
        return jniLoaded.get();
    }
    
    /**
     * 获取JNI加载错误信息
     * 
     * @return String JNI加载错误信息，如果无错误返回null
     */
    public static String getJniLoadError() {
        return jniLoadError.get();
    }
    
    // ==================== JNI原生方法声明 ====================
    

    
    /**
     * 内存对齐访问检测（JNI方法）
     * 
     * 根据文献7,16,26，真实设备对未对齐内存访问会抛出异常，
     * 而模拟器可能正常处理或行为不一致。
     * 
     * JNI实现要点：
     * - 分配内存，尝试未对齐的读取/写入操作
     * - 检查是否抛出SIGBUS或SIGSEGV信号
     * - 比较对齐访问与未对齐访问的性能差异
     * 
     * @return boolean true表示检测到模拟器特征，false表示正常
     */
    public native static Map<String, Object> detectUnalignedAccess();
    

    

    
    // ==================== 检测方法1：内存对齐访问检测（JNI实现） ====================
    
    /**
     * 内存对齐访问检测包装器
     * 
     * 提供统一的调用接口，处理JNI库未加载的情况
     * 
     * @param context 上下文对象（此参数为API兼容性保留）
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectByUnalignedAccess(Context context) {
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean hasAnomaly = false;
        
        if (!jniLoaded.get()) {
            Log.w(TAG, "JNI库未加载，跳过内存对齐访问检测");
            dataMap.put("error", "JNI库未加载");
        } else {
            try {
                // 调用JNI方法获取检测结果和原始数据
                Map<String, Object> jniResult = detectUnalignedAccess();
                
                if (jniResult != null) {
                    // 提取检测结果
                    if (jniResult.containsKey("result")) {
                        Object resultValue = jniResult.get("result");
                        if (resultValue instanceof Boolean) {
                            hasAnomaly = (Boolean) resultValue;
                        }
                    }
                    
                    // 提取详细数据
                    if (jniResult.containsKey("data")) {
                        Object dataValue = jniResult.get("data");
                        if (dataValue instanceof Map) {
                            dataMap.putAll((Map<? extends String, ?>) dataValue);
                        }
                    }
                }
                
                Log.d(TAG, "内存对齐访问检测结果: " + (hasAnomaly ? "阳性" : "阴性"));
            } catch (UnsatisfiedLinkError e) {
                Log.e(TAG, "JNI方法调用失败: " + e.getMessage());
                dataMap.put("error", "JNI方法调用失败: " + e.getMessage());
            }
        }
        
        dataMap.put("threshold", "未对齐内存访问在真实设备上会触发异常，模拟器会捕获并处理");
        resultMap.put("result", hasAnomaly);
        resultMap.put("data", dataMap);
        
        return resultMap;
    }
    
    // ==================== Java层检测方法 ====================
    
    // ==================== 检测方法5：传感器数据统计检测 ====================
    
    /**
     * 传感器数据统计检测（重构版）
     *
     * 根据文献8,13,21，模拟器的传感器数据通常方差较小，过于平滑。
     * 本方法通过分析加速度计数据的多种统计特征来检测模拟器。
     *
     * 重构说明：
     * - 采用多指标综合评分，避免单一阈值误判
     * - 增加样本量至50，提高统计可靠性
     * - 引入变异系数、数据范围、相邻差异均值等指标
     * - 每个异常特征分配分数，总分超过阈值判为模拟器
     *
     * @param context 上下文对象
     * @return Map<String, Object> 包含检测结果、详细数据和评分信息的Map对象
     */
    public static Map<String, Object> detectBySensorStatistics(Context context) {
        Log.d(TAG, "开始传感器数据统计检测（重构版）");

        // 默认返回结构
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();

        if (context == null) {
            Log.e(TAG, "上下文对象为null");
            dataMap.put("error", "上下文对象为null");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }

        SensorManager sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) {
            Log.e(TAG, "无法获取SensorManager");
            dataMap.put("error", "无法获取SensorManager");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }

        Sensor accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer == null) {
            Log.w(TAG, "设备不支持加速度计传感器");
            dataMap.put("error", "设备不支持加速度计传感器");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }

        // 采样参数
        final int SAMPLE_COUNT = 50;                     // 增加样本量
        final long TIMEOUT_MS = 2000;                     // 超时时间2秒

        final List<Float> accelData = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);

        SensorEventListener listener = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                    float x = event.values[0];
                    float y = event.values[1];
                    float z = event.values[2];
                    float magnitude = (float) Math.sqrt(x * x + y * y + z * z);
                    accelData.add(magnitude);

                    if (accelData.size() >= SAMPLE_COUNT) {
                        latch.countDown();
                    }
                }
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
                // 忽略
            }
        };

        try {
            boolean registered = sensorManager.registerListener(listener, accelerometer,
                    SensorManager.SENSOR_DELAY_NORMAL);
            if (!registered) {
                Log.e(TAG, "无法注册加速度计监听器");
                dataMap.put("error", "无法注册加速度计监听器");
                resultMap.put("result", false);
                resultMap.put("data", dataMap);
                return resultMap;
            }

            boolean completed = latch.await(TIMEOUT_MS, TimeUnit.MILLISECONDS);
            sensorManager.unregisterListener(listener);

            if (!completed || accelData.size() < SAMPLE_COUNT / 2) {
                Log.w(TAG, "传感器数据收集不足，实际样本数: " + accelData.size());
                dataMap.put("error", "传感器数据收集不足");
                resultMap.put("result", false);
                resultMap.put("data", dataMap);
                return resultMap;
            }

            // ========== 统计计算 ==========
            int n = accelData.size();
            double sum = 0, sumSq = 0;
            float min = Float.MAX_VALUE, max = Float.MIN_VALUE;
            for (float v : accelData) {
                sum += v;
                sumSq += v * v;
                if (v < min) min = v;
                if (v > max) max = v;
            }
            double mean = sum / n;
            double variance = (sumSq / n) - (mean * mean);
            double stdDev = Math.sqrt(Math.max(0, variance));

            // 变异系数 (CV) = 标准差 / 均值
            double cv = (mean > 0) ? stdDev / mean : 0;

            // 数据范围
            float range = max - min;

            // 相邻差异绝对值均值
            double diffSum = 0;
            for (int i = 1; i < n; i++) {
                diffSum += Math.abs(accelData.get(i) - accelData.get(i - 1));
            }
            double meanAbsDiff = diffSum / (n - 1);

            // 重复值比例（连续相同值或变化极小）
            int constantCount = 0;
            for (int i = 1; i < n; i++) {
                if (Math.abs(accelData.get(i) - accelData.get(i - 1)) < 1e-6) {
                    constantCount++;
                }
            }
            double constantRatio = (n > 1) ? (double) constantCount / (n - 1) : 0;

            // 记录原始数据
            dataMap.put("sampleCount", n);
            dataMap.put("mean", mean);
            dataMap.put("variance", variance);
            dataMap.put("stdDev", stdDev);
            dataMap.put("min", min);
            dataMap.put("max", max);
            dataMap.put("range", range);
            dataMap.put("cv", cv);
            dataMap.put("meanAbsDiff", meanAbsDiff);
            dataMap.put("constantRatio", constantRatio);

            Log.d(TAG, "加速度计统计数据:");
            Log.d(TAG, String.format("  - 样本数: %d", n));
            Log.d(TAG, String.format("  - 均值: %.4f", mean));
            Log.d(TAG, String.format("  - 方差: %.8f", variance));
            Log.d(TAG, String.format("  - 标准差: %.6f", stdDev));
            Log.d(TAG, String.format("  - 变异系数: %.6f", cv));
            Log.d(TAG, String.format("  - 范围: %.6f", range));
            Log.d(TAG, String.format("  - 相邻差均值: %.6f", meanAbsDiff));
            Log.d(TAG, String.format("  - 常数比例: %.2f%%", constantRatio * 100));

            // ========== 综合评分 ==========
            double totalScore = 0.0;
            StringBuilder reason = new StringBuilder();

            // 1. 范围极小（模拟器常见）
            if (range < 0.001) {
                totalScore += 3.0;
                reason.append("范围极小;");
            } else if (range < 0.01) {
                totalScore += 1.0;
                reason.append("范围偏小;");
            }

            // 2. 方差极小（模拟器常见）
            if (variance < 1e-5) {
                totalScore += 3.0;
                reason.append("方差极小;");
            } else if (variance < 5e-5) {
                totalScore += 1.5;
                reason.append("方差偏小;");
            }

            // 3. 变异系数极小（模拟器常见）
            if (cv < 0.0005) {
                totalScore += 3.0;
                reason.append("变异系数极小;");
            } else if (cv < 0.001) {
                totalScore += 1.5;
                reason.append("变异系数偏小;");
            }

            // 4. 相邻差异均值极小（数据过于平滑）
            if (meanAbsDiff < 1e-4) {
                totalScore += 2.0;
                reason.append("相邻差异极小;");
            }

            // 5. 常数比例过高（重复值太多）
            if (constantRatio > 0.9) {
                totalScore += 2.0;
                reason.append("重复值过多;");
            }

            // 6. 标准差极小（直接判断）
            if (stdDev < 0.005) {
                totalScore += 1.5;
                reason.append("标准差过小;");
            }

            // 判断阈值（可根据实际数据调整）
            boolean isEmulator = totalScore >= 4.0;
            resultMap.put("result", isEmulator);

            dataMap.put("totalScore", totalScore);
            dataMap.put("reason", reason.toString());
            dataMap.put("threshold", "综合评分 ≥ 4.0 判定为模拟器");

            Log.d(TAG, "检测完成，总分: " + totalScore + "，判定: " + (isEmulator ? "模拟器" : "真实设备"));

        } catch (InterruptedException e) {
            Log.e(TAG, "传感器数据收集被中断", e);
            Thread.currentThread().interrupt();
            dataMap.put("error", "传感器数据收集被中断");
            resultMap.put("result", false);
        } catch (Exception e) {
            Log.e(TAG, "传感器检测发生异常", e);
            dataMap.put("error", "传感器检测发生异常: " + e.getMessage());
            resultMap.put("result", false);
        } finally {
            // 确保监听器被注销
            try {
                sensorManager.unregisterListener(listener);
            } catch (Exception ignored) {}
        }

        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法6：电源与电池状态检测 ====================
    
    /**
     * 电源与电池状态检测
     * 
     * 根据文献6,9,15,20，模拟器的电源管理存在缺陷。
     * 本方法通过分析电池状态信息来检测模拟器特征。
     * 
     * 检测要点：
     * - 电池电量是否长时间不变
     * - 是否有电压、电流信息
     * - 充电状态变化频率
     * - CPU频率缩放是否可用
     * 
     * @param context 上下文对象
     * @return Map<String, Object> 包含检测结果、详细数据和判断条件的Map对象
     */
    public static Map<String, Object> detectByPowerInfo(Context context) {
        Log.d(TAG, "开始电源与电池状态检测");
        
        if (context == null) {
            Log.e(TAG, "上下文对象为null，跳过电源检测");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "上下文对象为null");
            dataMap.put("threshold", "电池电流信息缺失 或 电池电量长时间不变 或 CPU频率为0 或 CPU频率目录不存在");
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        final List<Integer> batteryLevels = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicBoolean detectedEmulator = new AtomicBoolean(false);
        final AtomicInteger receiverCount = new AtomicInteger(0);
        
        // 电源信息检测变量
        boolean allSame = false;
        File cpuFreqFile = null;
        File cpuFreqDirFile = null;
        
        // 创建电池状态广播接收器
        BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                int health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1);
                int temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
                int voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
                String technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                
                if (level >= 0 && scale > 0) {
                    int batteryPct = (int) (100f * level / scale);
                    batteryLevels.add(batteryPct);
                    Log.d(TAG, "电池电量采样: " + batteryPct + "%");
                    Log.d(TAG, "  - 充电状态: " + getBatteryStatusString(status));
                    Log.d(TAG, "  - 电池健康: " + getBatteryHealthString(health));
                    Log.d(TAG, "  - 充电类型: " + getPluggedTypeString(plugged));
                    Log.d(TAG, "  - 温度: " + (temperature / 10.0f) + "°C");
                    Log.d(TAG, "  - 电压: " + voltage + "mV");
                    Log.d(TAG, "  - 电池技术: " + technology);
                    
                    // 收集3个样本后停止
                    if (batteryLevels.size() >= 3) {
                        latch.countDown();
                    }
                }
                
                // 2秒后强制结束
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (latch.getCount() > 0) {
                        latch.countDown();
                    }
                }, BATTERY_DETECTION_TIMEOUT);
            }
        };
        
        try {
            // 注册广播接收器
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent intent = context.registerReceiver(batteryReceiver, filter);
            
            if (intent == null) {
                Log.e(TAG, "无法注册电池状态广播接收器");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法注册电池状态广播接收器");
                dataMap.put("threshold", "电池电流信息缺失 或 电池电量长时间不变 或 CPU频率为0 或 CPU频率目录不存在");
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            receiverCount.incrementAndGet();
            Log.d(TAG, "已注册电池状态广播接收器");
            
            // 等待数据收集
            boolean completed = latch.await(BATTERY_DETECTION_TIMEOUT + 1000, TimeUnit.MILLISECONDS);
            
            // 注销广播接收器
            if (receiverCount.get() > 0) {
                try {
                    context.unregisterReceiver(batteryReceiver);
                    receiverCount.decrementAndGet();
                    Log.d(TAG, "已注销电池状态广播接收器");
                } catch (IllegalArgumentException e) {
                    Log.w(TAG, "广播接收器注销失败: " + e.getMessage());
                }
            }
            
            if (!completed) {
                Log.w(TAG, "电池数据收集超时，实际收集样本数: " + batteryLevels.size());
            }
            
            // 检查电池信息
            BatteryManager batteryManager = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
            if (batteryManager != null) {
                // 检查电流信息
                int currentNow = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                int energyCounter = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER);
                int chargeCounter = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
                
                Log.d(TAG, "电池性能计数器:");
                Log.d(TAG, "  - 当前电流: " + currentNow + " uA");
                Log.d(TAG, "  - 能量: " + energyCounter + " nWh");
                Log.d(TAG, "  - 电荷: " + chargeCounter + " nAh");
                
                // 模拟器通常没有电流信息
                if (currentNow == 0 && energyCounter == Integer.MIN_VALUE) {
                    Log.d(TAG, "电池电流信息缺失（current=" + currentNow + ", energy=" + energyCounter + 
                        "），检测为模拟器特征");
                    detectedEmulator.set(true);
                }
                
                // 检查电池电量变化
                if (batteryLevels.size() >= 2) {
                    allSame = true;
                    for (int i = 1; i < batteryLevels.size(); i++) {
                        if (!batteryLevels.get(i).equals(batteryLevels.get(i - 1))) {
                            allSame = false;
                            break;
                        }
                    }
                    
                    if (allSame && batteryLevels.size() >= 2) {
                        Log.d(TAG, "电池电量长时间不变，检测为模拟器特征");
                        detectedEmulator.set(true);
                    }
                }
            }
            
            // 检查CPU频率缩放
            String cpuFreqPath = "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq";
            cpuFreqFile = new File(cpuFreqPath);
            if (cpuFreqFile != null && cpuFreqFile.exists()) {
                try (RandomAccessFile reader = new RandomAccessFile(cpuFreqFile, "r")) {
                    String line = reader.readLine();
                    reader.close();
                    
                    if (line != null) {
                        long freq = Long.parseLong(line.trim());
                        Log.d(TAG, "CPU当前频率: " + freq + " KHz");
                        
                        if (freq == 0) {
                            Log.d(TAG, "CPU频率为0，检测为模拟器特征");
                            detectedEmulator.set(true);
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "无法读取CPU频率: " + e.getMessage());
                }
            }
            
            // 检查CPU频率可用性
            String cpuFreqDir = "/sys/devices/system/cpu/cpu0/cpufreq";
            cpuFreqDirFile = new File(cpuFreqDir);
            if (cpuFreqDirFile != null && !cpuFreqDirFile.exists()) {
                Log.d(TAG, "CPU频率目录不存在，检测为模拟器特征");
                detectedEmulator.set(true);
            }
            
        } catch (InterruptedException e) {
            Log.e(TAG, "电池检测被中断: " + e.getMessage());
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Log.e(TAG, "电池检测发生异常: " + e.getMessage(), e);
        }
        
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", detectedEmulator.get());
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("batteryLevels", batteryLevels);
        dataMap.put("batteryLevelCount", batteryLevels.size());
        dataMap.put("allLevelsSame", batteryLevels.size() >= 2 ? allSame : false);
        dataMap.put("cpuFreqFileExists", cpuFreqFile != null ? cpuFreqFile.exists() : false);
        dataMap.put("cpuFreqDirExists", cpuFreqDirFile != null ? cpuFreqDirFile.exists() : false);
        dataMap.put("threshold", "电池电流信息缺失 或 电池电量长时间不变 或 CPU频率为0 或 CPU频率目录不存在");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    /**
     * 获取电池状态字符串
     */
    private static String getBatteryStatusString(int status) {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "充电中";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "放电中";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "未充电";
            case BatteryManager.BATTERY_STATUS_FULL: return "已充满";
            default: return "未知";
        }
    }
    
    /**
     * 获取电池健康状态字符串
     */
    private static String getBatteryHealthString(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "良好";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "过热";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "损坏";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "过压";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "未知故障";
            case BatteryManager.BATTERY_HEALTH_COLD: return "过冷";
            default: return "未知";
        }
    }
    
    /**
     * 获取充电类型字符串
     */
    private static String getPluggedTypeString(int plugged) {
        switch (plugged) {
            case BatteryManager.BATTERY_PLUGGED_AC: return "AC充电器";
            case BatteryManager.BATTERY_PLUGGED_USB: return "USB充电";
            case BatteryManager.BATTERY_PLUGGED_WIRELESS: return "无线充电";
            default: return "未充电";
        }
    }
    
    // ==================== 检测方法7：CPU架构检测 ====================
    
    /**
     * CPU架构检测
     * 
     * 根据文献15,23,25，模拟器的CPU信息与真实设备不同。
     * 本方法通过分析/proc/cpuinfo文件来检测模拟器特征。
     * 
     * 检测要点：
     * - CPU核心数（模拟器通常单核或双核）
     * - CPU型号是否包含模拟器关键词
     * - 支持的CPU特性列表
     * 
     * @param context 上下文对象
     * @return Map<String, Object> 包含检测结果、详细数据和判断条件的Map对象
     */
    public static Map<String, Object> detectCPUAnomaly(Context context) {
        Log.d(TAG, "开始CPU架构检测");
        
        // CPU检测变量
        String cpuInfo = null;
        int processorCount = 0;
        int featureLineCount = 0;
        boolean hasEmulatorKeyword = false;
        
        try {
            // 读取/proc/cpuinfo文件
            cpuInfo = readFile("/proc/cpuinfo");
            
            if (cpuInfo == null || cpuInfo.isEmpty()) {
                Log.e(TAG, "无法读取CPU信息");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法读取CPU信息");
                dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            Log.d(TAG, "CPU信息内容长度: " + cpuInfo.length() + " 字符");
            
            // 统计processor字段数量（CPU核心数）
            processorCount = 0;
            featureLineCount = 0;
            hasEmulatorKeyword = false;
            StringBuilder features = new StringBuilder();
            
            String[] lines = cpuInfo.split("\n");
            for (String line : lines) {
                if (line.startsWith("processor")) {
                    processorCount++;
                }
                
                if (line.startsWith("Features") || line.startsWith("flags")) {
                    featureLineCount++;
                    features.append(line).append("\n");
                }
                
                // 检查CPU型号是否包含模拟器关键词
                if (line.startsWith("model name") || line.startsWith("Hardware") || 
                    line.startsWith("Processor") || line.startsWith("CPU implementer")) {
                    String value = line.substring(line.indexOf(":") + 1).trim();
                    Log.d(TAG, "CPU信息字段: " + value);
                    for (String keyword : EMULATOR_CPU_KEYWORDS) {
                        if (value.toLowerCase().contains(keyword.toLowerCase())) {
                            Log.d(TAG, "CPU信息包含模拟器关键词 '" + keyword + "': " + value);
                            hasEmulatorKeyword = true;
                            break;
                        }
                    }
                }
            }
            
            Log.d(TAG, "检测结果:");
            Log.d(TAG, "  - CPU核心数: " + processorCount);
            Log.d(TAG, "  - 特性行数: " + featureLineCount);
            Log.d(TAG, "  - 包含模拟器关键词: " + hasEmulatorKeyword);
            
            // 检查CPU核心数
            if (processorCount < CPU_CORE_THRESHOLD) {
                Log.d(TAG, "CPU核心数过少（" + processorCount + "），检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("processorCount", processorCount);
                dataMap.put("featureLineCount", featureLineCount);
                dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
                dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
                dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查CPU信息关键词
            if (hasEmulatorKeyword) {
                Log.d(TAG, "CPU信息包含模拟器特征关键词");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("processorCount", processorCount);
                dataMap.put("featureLineCount", featureLineCount);
                dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
                dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
                dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查CPU特性列表
            if (featureLineCount == 0) {
                Log.d(TAG, "未找到CPU特性信息，检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("processorCount", processorCount);
                dataMap.put("featureLineCount", featureLineCount);
                dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
                dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
                dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查goldfish CPU（Android内核模拟器）
            if (cpuInfo.contains("goldfish")) {
                Log.d(TAG, "检测到goldfish CPU（Android模拟器）");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("processorCount", processorCount);
                dataMap.put("featureLineCount", featureLineCount);
                dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
                dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
                dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查CPU实现者是否为模拟器相关厂商
            if (cpuInfo.contains("0x41") && cpuInfo.contains("ARM")) {
                // 正常ARM处理器
                Log.d(TAG, "检测到ARM处理器");
            } else if (cpuInfo.contains("unknown")) {
                Log.d(TAG, "CPU实现者未知，检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("processorCount", processorCount);
                dataMap.put("featureLineCount", featureLineCount);
                dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
                dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
                dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 额外检查：CPU实现者字段
            if (cpuInfo.contains("CPU implementer") && cpuInfo.contains(": 0x")) {
                String[] parts = cpuInfo.split("CPU implementer");
                for (int i = 1; i < parts.length; i++) {
                    String value = parts[i].trim();
                    if (value.startsWith(": ")) {
                        value = value.substring(2).split("\n")[0].trim();
                        Log.d(TAG, "CPU实现者: " + value);
                        // 0x41是ARM，0x51是高通，0x43是苹果等
                        if (!value.startsWith("0x41") && !value.startsWith("0x43") && 
                            !value.startsWith("0x42") && !value.startsWith("0x4d")) {
                            Log.d(TAG, "CPU实现者非主流厂商，检测为模拟器特征");
                            Map<String, Object> resultMap = new HashMap<>();
                            resultMap.put("result", true);
                            
                            Map<String, Object> dataMap = new HashMap<>();
                            dataMap.put("processorCount", processorCount);
                            dataMap.put("featureLineCount", featureLineCount);
                            dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
                            dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
                            dataMap.put("cpuImplementer", value);
                            dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
                            
                            resultMap.put("data", dataMap);
                            return resultMap;
                        }
                    }
                }
            }
            
        } catch (Exception e) {
            Log.e(TAG, "CPU检测发生异常: " + e.getMessage(), e);
        }
        
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", false);
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("processorCount", processorCount);
        dataMap.put("featureLineCount", featureLineCount);
        dataMap.put("hasEmulatorKeyword", hasEmulatorKeyword);
        dataMap.put("cpuInfoLength", cpuInfo != null ? cpuInfo.length() : 0);
        dataMap.put("threshold", "CPU核心数 < " + CPU_CORE_THRESHOLD + " 或 包含模拟器关键词 或 未找到CPU特性信息 或 CPU实现者未知");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法8：时序分析与性能检测 ====================
    
    /**
     * 时序分析与性能检测
     * 
     * 根据文献23,26,28，模拟器与真实设备在性能时序上存在差异。
     * 本方法通过测量各种操作的执行时间来检测模拟器特征。
     * 
     * 检测要点：
     * - 系统调用时间开销（getpid()循环调用）
     * - 内存访问时间（顺序/随机访问）
     * - 浮点运算时间（计算π）
     * - 上下文切换时间（通过线程切换）
     * 
     * @param context 上下文对象
     * @return Map<String, Object> 包含检测结果、详细数据和判断条件的Map对象
     */
    // public static Map<String, Object> detectByTimingAnalysis(Context context) {
    //     Log.d(TAG, "开始时序分析与性能检测");
        
    //     try {
    //         // 测量系统调用时间
    //         long syscallStart = System.nanoTime();
    //         for (int i = 0; i < 10000; i++) {
    //             Process.myPid();
    //         }
    //         long syscallTime = System.nanoTime() - syscallStart;
    //         double syscallAvg = syscallTime / 10000.0;
            
    //         Log.d(TAG, "系统调用时间:");
    //         Log.d(TAG, "  - 总时间: " + (syscallTime / 1000.0) + " us");
    //         Log.d(TAG, "  - 平均时间: " + String.format("%.2f", syscallAvg) + " ns");
            
    //         // 测量内存访问时间
    //         int[] array = new int[10000];
    //         for (int i = 0; i < array.length; i++) {
    //             array[i] = i;
    //         }
            
    //         long memSeqStart = System.nanoTime();
    //         int sum = 0;
    //         for (int i = 0; i < array.length; i++) {
    //             sum += array[i];
    //         }
    //         long memSeqTime = System.nanoTime() - memSeqStart;
            
    //         // 随机访问（模拟缓存未命中）
    //         Random random = new Random(42);
    //         long memRandStart = System.nanoTime();
    //         sum = 0;
    //         for (int i = 0; i < array.length; i++) {
    //             sum += array[random.nextInt(array.length)];
    //         }
    //         long memRandTime = System.nanoTime() - memRandStart;
            
    //         Log.d(TAG, "内存访问时间:");
    //         Log.d(TAG, "  - 顺序访问: " + (memSeqTime / 1000.0) + " us");
    //         Log.d(TAG, "  - 随机访问: " + (memRandTime / 1000.0) + " us");
    //         Log.d(TAG, "  - 访问比率: " + String.format("%.2f", (double) memRandTime / memSeqTime));
            
    //         // 测量浮点运算时间
    //         long fpStart = System.nanoTime();
    //         double pi = 0;
    //         for (int i = 0; i < 1000000; i++) {
    //             pi += Math.pow(-1, i) / (2 * i + 1);
    //         }
    //         pi *= 4;
    //         long fpTime = System.nanoTime() - fpStart;
            
    //         Log.d(TAG, "浮点运算时间:");
    //         Log.d(TAG, "  - π计算值: " + String.format("%.10f", pi));
    //         Log.d(TAG, "  - 执行时间: " + (fpTime / 1000.0) + " us");
            
    //         // 测量上下文切换时间
    //         final CountDownLatch latch = new CountDownLatch(1);
    //         final AtomicReference<Long> threadTime = new AtomicReference<>();
            
    //         Thread worker = new Thread(() -> {
    //             try {
    //                 Thread.sleep(1);
    //             } catch (InterruptedException e) {
    //                 // 忽略中断
    //             }
    //             latch.countDown();
    //         });
            
    //         long contextStart = System.nanoTime();
    //         worker.start();
    //         latch.await(100, TimeUnit.MILLISECONDS);
    //         long contextTime = System.nanoTime() - contextStart;
            
    //         Log.d(TAG, "上下文切换时间: " + (contextTime / 1000.0) + " us");
            
    //         // 测量文件I/O时间
    //         String testFilePath = "/data/local/tmp/timing_test_" + System.currentTimeMillis();
    //         long ioStart = System.nanoTime();
    //         try (RandomAccessFile ioFile = new RandomAccessFile(testFilePath, "rw")) {
    //             for (int i = 0; i < 1000; i++) {
    //                 ioFile.writeInt(i);
    //             }
    //             ioFile.seek(0);
    //             for (int i = 0; i < 1000; i++) {
    //                 ioFile.readInt();
    //             }
    //         } catch (Exception e) {
    //             Log.w(TAG, "文件I/O测试失败: " + e.getMessage());
    //         }
    //         long ioTime = System.nanoTime() - ioStart;
    //         new File(testFilePath).delete();
            
    //         Log.d(TAG, "文件I/O时间: " + (ioTime / 1000.0) + " us");
            
    //         // 性能分析判断
    //         // 模拟器通常在系统调用和内存访问上比真实设备慢
    //         boolean syscallSlow = syscallAvg > 500; // 超过500ns可能是模拟器
    //         boolean memAccessSlow = memRandTime > memSeqTime * 3; // 随机访问太慢可能是模拟器
    //         boolean fpSlow = fpTime > 5000000; // 浮点运算超过5ms可能是模拟器
    //         boolean ioSlow = ioTime > 5000000; // 文件I/O超过5ms可能是模拟器
            
    //         if (syscallSlow) {
    //             Log.d(TAG, "系统调用时间异常，检测为模拟器特征");
    //             Log.d(TAG, "  - 平均系统调用时间: " + String.format("%.2f", syscallAvg) + " ns (阈值: 500 ns)");
    //             Map<String, Object> resultMap = new HashMap<>();
    //             resultMap.put("result", true);
                
    //             Map<String, Object> dataMap = new HashMap<>();
    //             dataMap.put("syscallAvg", syscallAvg);
    //             dataMap.put("memSeqTime", memSeqTime);
    //             dataMap.put("memRandTime", memRandTime);
    //             dataMap.put("fpTime", fpTime);
    //             dataMap.put("contextTime", contextTime);
    //             dataMap.put("ioTime", ioTime);
    //             dataMap.put("threshold", "系统调用时间 > 500ns 或 内存访问比例异常 或 浮点运算时间 > 5ms 或 文件I/O时间 > 5ms");
                
    //             resultMap.put("data", dataMap);
    //             return resultMap;
    //         }
            
    //         if (memAccessSlow) {
    //             Log.d(TAG, "内存访问模式异常（比率: " + 
    //                 String.format("%.2f", (double) memRandTime / memSeqTime) + 
    //                 "），检测为模拟器特征");
    //             Map<String, Object> resultMap = new HashMap<>();
    //             resultMap.put("result", true);
                
    //             Map<String, Object> dataMap = new HashMap<>();
    //             dataMap.put("syscallAvg", syscallAvg);
    //             dataMap.put("memSeqTime", memSeqTime);
    //             dataMap.put("memRandTime", memRandTime);
    //             dataMap.put("fpTime", fpTime);
    //             dataMap.put("contextTime", contextTime);
    //             dataMap.put("ioTime", ioTime);
    //             dataMap.put("threshold", "系统调用时间 > 500ns 或 内存访问比例异常 或 浮点运算时间 > 5ms 或 文件I/O时间 > 5ms");
                
    //             resultMap.put("data", dataMap);
    //             return resultMap;
    //         }
            
    //         if (fpSlow) {
    //             Log.d(TAG, "浮点运算性能异常，检测为模拟器特征");
    //             Log.d(TAG, "  - 浮点运算时间: " + (fpTime / 1000.0) + " us (阈值: 5000 us)");
    //             Map<String, Object> resultMap = new HashMap<>();
    //             resultMap.put("result", true);
                
    //             Map<String, Object> dataMap = new HashMap<>();
    //             dataMap.put("syscallAvg", syscallAvg);
    //             dataMap.put("memSeqTime", memSeqTime);
    //             dataMap.put("memRandTime", memRandTime);
    //             dataMap.put("fpTime", fpTime);
    //             dataMap.put("contextTime", contextTime);
    //             dataMap.put("ioTime", ioTime);
    //             dataMap.put("threshold", "系统调用时间 > 500ns 或 内存访问比例异常 或 浮点运算时间 > 5ms 或 文件I/O时间 > 5ms");
                
    //             resultMap.put("data", dataMap);
    //             return resultMap;
    //         }
            
    //         if (ioSlow) {
    //             Log.d(TAG, "文件I/O性能异常，检测为模拟器特征");
    //             Log.d(TAG, "  - 文件I/O时间: " + (ioTime / 1000.0) + " us (阈值: 5000 us)");
    //             Map<String, Object> resultMap = new HashMap<>();
    //             resultMap.put("result", true);
                
    //             Map<String, Object> dataMap = new HashMap<>();
    //             dataMap.put("syscallAvg", syscallAvg);
    //             dataMap.put("memSeqTime", memSeqTime);
    //             dataMap.put("memRandTime", memRandTime);
    //             dataMap.put("fpTime", fpTime);
    //             dataMap.put("contextTime", contextTime);
    //             dataMap.put("ioTime", ioTime);
    //             dataMap.put("threshold", "系统调用时间 > 500ns 或 内存访问比例异常 或 浮点运算时间 > 5ms 或 文件I/O时间 > 5ms");
                
    //             resultMap.put("data", dataMap);
    //             return resultMap;
    //         }
            
    //     } catch (Exception e) {
    //         Log.e(TAG, "时序分析发生异常: " + e.getMessage(), e);
    //         Map<String, Object> resultMap = new HashMap<>();
    //         resultMap.put("result", false);
            
    //         Map<String, Object> dataMap = new HashMap<>();
    //         dataMap.put("error", "时序分析发生异常: " + e.getMessage());
    //         dataMap.put("threshold", "系统调用时间 > 500ns 或 内存访问比例异常 或 浮点运算时间 > 5ms 或 文件I/O时间 > 5ms");
            
    //         resultMap.put("data", dataMap);
    //         return resultMap;
    //     }
        
    //     // 未检测到模拟器特征
    //     Map<String, Object> resultMap = new HashMap<>();
    //     resultMap.put("result", false);
        
    //     Map<String, Object> dataMap = new HashMap<>();
    //     dataMap.put("threshold", "系统调用时间 > 500ns 或 内存访问比例异常 或 浮点运算时间 > 5ms 或 文件I/O时间 > 5ms");
        
    //     resultMap.put("data", dataMap);
    //     return resultMap;
    // }

    /**
     * 时序分析与性能检测（改进版）
     * 
     * 根据文献23,26,28，模拟器与真实设备在性能时序上存在差异。
     * 本方法通过测量各种操作的执行时间来检测模拟器特征。
     * 
     * 改进说明：
     * - 内存测试使用20MB数组，预生成随机索引，确保超出缓存
     * - 上下文切换使用Semaphore交替传递令牌，测量稳定
     * - 阈值根据真实设备与模拟器实测数据校准
     * - 采用综合评分，总分≥4判定为模拟器
     *
     * @param context 上下文对象
     * @return Map<String, Object> 包含检测结果、详细数据和评分信息的Map对象
     */
    public static Map<String, Object> detectByTimingAnalysis(Context context) {
        Log.d(TAG, "开始改进版时序分析与性能检测");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();

        try {
            // ========== 预热阶段 ==========
            warmUp();

            // ========== 多次测量取中位数 ==========
            int testRounds = 5; // 测试轮数

            // 1. 系统调用时间
            double syscallAvgMedian = measureSyscallTime(testRounds);

            // 2. 内存访问比率（顺序/随机访问时间比）
            double memRatioMedian = measureMemoryRatio(testRounds);

            // 3. 浮点运算时间
            double fpTimeMedian = measureFloatingPointTime(testRounds);

            // 4. 上下文切换时间
            double contextTimeMedian = measureContextSwitchTime(testRounds);

            // 5. 文件I/O时间
            double ioTimeMedian = measureFileIOTime(context, testRounds);

            // 记录原始数据
            dataMap.put("syscallAvg", syscallAvgMedian);
            dataMap.put("memRatio", memRatioMedian);
            dataMap.put("fpTime", fpTimeMedian);
            dataMap.put("contextTime", contextTimeMedian);
            dataMap.put("ioTime", ioTimeMedian);

            // ========== 综合评分 ==========
            double totalScore = 0.0;
            StringBuilder reason = new StringBuilder();

            // 系统调用：模拟器快（<80ns）
            if (syscallAvgMedian < 80) {
                totalScore += 2.0;
                reason.append("系统调用过快;");
            }

            // 内存比率：模拟器低（<5.0）
            if (memRatioMedian < 5.0) {
                totalScore += 2.0;
                reason.append("内存比率过低;");
            }

            // 浮点运算：模拟器快（<8ms）
            if (fpTimeMedian < 8_000_000) {
                totalScore += 2.0;
                reason.append("浮点运算过快;");
            }

            // 上下文切换：模拟器慢（>5ms）
            if (contextTimeMedian > 5_000_000) {
                totalScore += 2.0;
                reason.append("上下文切换过慢;");
            }

            // 文件I/O：模拟器快（<10ms）
            if (ioTimeMedian < 10_000_000) {
                totalScore += 2.0;
                reason.append("文件I/O过快;");
            }

            // 判定阈值：总分≥4判定为模拟器
            boolean isEmulator = totalScore >= 4.0;
            resultMap.put("result", isEmulator);

            dataMap.put("totalScore", totalScore);
            dataMap.put("reason", reason.toString());
            dataMap.put("threshold", "综合评分 ≥ 4.0 判定为模拟器");
            resultMap.put("data", dataMap);

            Log.d(TAG, "检测完成，总分: " + totalScore + "，判定: " + (isEmulator ? "模拟器" : "真实设备"));

        } catch (Exception e) {
            Log.e(TAG, "时序分析发生异常: " + e.getMessage(), e);
            resultMap.put("result", false);
            dataMap.put("error", "时序分析发生异常: " + e.getMessage());
            dataMap.put("threshold", "综合评分 ≥ 4.0 判定为模拟器");
            resultMap.put("data", dataMap);
        }
        return resultMap;
    }

    // ==================== 辅助方法 ====================

    /** 预热，触发JIT并稳定CPU频率 */
    private static void warmUp() {
        double dummy = 0;
        for (int i = 0; i < 200000; i++) {
            dummy += Math.sqrt(i);
        }
        try {
            Thread.sleep(10);
        } catch (InterruptedException ignored) {}
    }

    /** 测量系统调用时间（多次取中位数） */
    private static double measureSyscallTime(int rounds) {
        long[] times = new long[rounds];
        for (int r = 0; r < rounds; r++) {
            long start = System.nanoTime();
            for (int i = 0; i < 10000; i++) {
                Process.myPid();
            }
            times[r] = System.nanoTime() - start;
        }
        return median(times) / 10000.0;
    }

    /** 测量内存访问比率（随机/顺序）多次取中位数 */
    private static double measureMemoryRatio(int rounds) {
        // 使用20MB数组（int为4字节，5_000_000个约20MB）
        int size = 5_000_000;
        int[] array = new int[size];
        for (int i = 0; i < size; i++) {
            array[i] = i;
        }

        // 预生成随机索引
        Random rand = new Random(42);
        int[] randomIndices = new int[size];
        for (int i = 0; i < size; i++) {
            randomIndices[i] = rand.nextInt(size);
        }

        double[] ratios = new double[rounds];
        for (int r = 0; r < rounds; r++) {
            // 顺序访问
            long seqStart = System.nanoTime();
            int sum = 0;
            for (int i = 0; i < size; i++) {
                sum += array[i];
            }
            long seqTime = System.nanoTime() - seqStart;

            // 随机访问（使用预生成索引）
            long randStart = System.nanoTime();
            sum = 0;
            for (int i = 0; i < size; i++) {
                sum += array[randomIndices[i]];
            }
            long randTime = System.nanoTime() - randStart;

            ratios[r] = (double) randTime / seqTime;
        }
        return median(ratios);
    }

    /** 测量浮点运算时间（多次取中位数） */
    private static double measureFloatingPointTime(int rounds) {
        long[] times = new long[rounds];
        for (int r = 0; r < rounds; r++) {
            long start = System.nanoTime();
            double pi = 0.0;
            int iterations = 5_000_000;
            for (int i = 0; i < iterations; i++) {
                double term = (i & 1) == 0 ? 1.0 : -1.0;
                pi += term / (2 * i + 1);
            }
            pi *= 4;
            times[r] = System.nanoTime() - start;
        }
        return median(times);
    }

    /** 测量上下文切换时间（改进版：使用Semaphore交替传递） */
    private static double measureContextSwitchTime(int rounds) {
        long[] times = new long[rounds];
        for (int r = 0; r < rounds; r++) {
            final Semaphore semA = new Semaphore(1);
            final Semaphore semB = new Semaphore(0);
            final int switches = 1000; // 切换次数
            final CountDownLatch latch = new CountDownLatch(2);
            final AtomicLong totalTime = new AtomicLong(0);

            Thread t1 = new Thread(() -> {
                latch.countDown();
                try {
                    latch.await();
                    for (int i = 0; i < switches; i++) {
                        semA.acquire();
                        semB.release();
                    }
                } catch (InterruptedException ignored) {}
            });

            Thread t2 = new Thread(() -> {
                latch.countDown();
                try {
                    latch.await();
                    long start = System.nanoTime();
                    for (int i = 0; i < switches; i++) {
                        semB.acquire();
                        semA.release();
                    }
                    totalTime.set(System.nanoTime() - start);
                } catch (InterruptedException ignored) {}
            });

            t1.start();
            t2.start();

            try {
                t1.join();
                t2.join();
            } catch (InterruptedException ignored) {}

            // 每次切换时间（往返两次切换，单次切换 = 总时间 / (2*switches)）
            times[r] = totalTime.get() / (2L * switches);
        }
        return median(times);
    }

    /** 测量文件I/O时间（多次取中位数） */
    private static double measureFileIOTime(Context context, int rounds) {
        long[] times = new long[rounds];
        File cacheDir = context.getCacheDir();
        for (int r = 0; r < rounds; r++) {
            File testFile = new File(cacheDir, "timing_test_" + System.nanoTime() + ".tmp");
            long start = System.nanoTime();
            try (RandomAccessFile file = new RandomAccessFile(testFile, "rw")) {
                for (int i = 0; i < 1000; i++) {
                    file.writeInt(i);
                }
                file.seek(0);
                for (int i = 0; i < 1000; i++) {
                    file.readInt();
                }
            } catch (Exception e) {
                Log.w(TAG, "文件I/O测试失败: " + e.getMessage());
                times[r] = Long.MAX_VALUE;
            } finally {
                testFile.delete();
            }
            times[r] = System.nanoTime() - start;
        }
        long[] validTimes = Arrays.stream(times).filter(t -> t < Long.MAX_VALUE).toArray();
        if (validTimes.length == 0) return Double.MAX_VALUE;
        return median(validTimes);
    }

    /** 计算中位数（long数组） */
    private static double median(long[] values) {
        Arrays.sort(values);
        int mid = values.length / 2;
        if (values.length % 2 == 0) {
            return (values[mid - 1] + values[mid]) / 2.0;
        } else {
            return values[mid];
        }
    }

    /** 计算中位数（double数组） */
    private static double median(double[] values) {
        Arrays.sort(values);
        int mid = values.length / 2;
        if (values.length % 2 == 0) {
            return (values[mid - 1] + values[mid]) / 2.0;
        } else {
            return values[mid];
        }
    }
    
    // ==================== 检测方法9：网络接口硬件检测 ====================
    
    /**
     * 网络接口硬件检测
     * 
     * 根据文献15,25，模拟器的网络接口与真实设备不同。
     * 本方法通过分析网络接口信息来检测模拟器特征。
     * 
     * 检测要点：
     * - 接口名称是否包含模拟器特征
     * - MAC地址前几位是否为常见虚拟网卡厂商
     * - IPv6地址是否存在
     * 
     * @param context 上下文对象
     * @return boolean true表示检测到模拟器特征，false表示正常
     */
    public static Map<String, Object> detectNetworkHardware(Context context) {
        Log.d(TAG, "开始网络接口硬件检测");
        
        // 网络检测变量
        int interfaceCount = 0;
        boolean hasEmulatorInterface = false;
        boolean hasVirtualMac = false;
        int virtualMacCount = 0;
        boolean hasWifiInterface = false;
        
        try {
            // 获取网络接口列表
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            
            if (interfaces == null) {
                Log.e(TAG, "无法获取网络接口列表");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法获取网络接口列表");
                dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            for (NetworkInterface netInt : Collections.list(interfaces)) {
                interfaceCount++;
                String name = netInt.getName();
                
                Log.d(TAG, "发现网络接口: " + name);
                
                // 检查接口名称
                for (String keyword : EMULATOR_NETWORK_KEYWORDS) {
                    if (name.toLowerCase().contains(keyword.toLowerCase())) {
                        Log.d(TAG, "接口名称包含模拟器特征 '" + keyword + "': " + name);
                        hasEmulatorInterface = true;
                    }
                }
                
                // 检查MAC地址
                byte[] mac = netInt.getHardwareAddress();
                if (mac != null && mac.length >= 3) {
                    String macStr = String.format("%02X:%02X:%02X", mac[0], mac[1], mac[2]);
                    Log.d(TAG, "接口MAC地址: " + macStr);
                    
                    // 检查是否为虚拟网卡厂商
                    for (String prefix : VIRTUAL_MAC_PREFIXES) {
                        if (macStr.equals(prefix)) {
                            Log.d(TAG, "检测到虚拟网卡MAC前缀: " + macStr);
                            hasVirtualMac = true;
                            virtualMacCount++;
                        }
                    }
                }
                
                // 检查IPv6地址
                Enumeration<InetAddress> addresses = netInt.getInetAddresses();
                boolean hasIpv6 = false;
                for (InetAddress addr : Collections.list(addresses)) {
                    if (addr instanceof Inet6Address) {
                        hasIpv6 = true;
                        break;
                    }
                }
                
                if (!hasIpv6) {
                    Log.d(TAG, "接口 " + name + " 无IPv6地址");
                }
            }
            
            Log.d(TAG, "检测结果汇总:");
            Log.d(TAG, "  - 接口总数: " + interfaceCount);
            Log.d(TAG, "  - 虚拟MAC数量: " + virtualMacCount);
            
            // 判断逻辑
            if (virtualMacCount > 0) {
                Log.d(TAG, "检测到" + virtualMacCount + "个虚拟网卡MAC地址");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("interfaceCount", interfaceCount);
                dataMap.put("virtualMacCount", virtualMacCount);
                dataMap.put("hasEmulatorInterface", hasEmulatorInterface);
                dataMap.put("hasWifiInterface", hasWifiInterface);
                dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            if (hasEmulatorInterface) {
                Log.d(TAG, "检测到模拟器特征网络接口");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("interfaceCount", interfaceCount);
                dataMap.put("virtualMacCount", virtualMacCount);
                dataMap.put("hasEmulatorInterface", hasEmulatorInterface);
                dataMap.put("hasWifiInterface", hasWifiInterface);
                dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查是否是单一以太网接口（模拟器特征）
            if (interfaceCount == 1 && hasEmulatorInterface) {
                Log.d(TAG, "单一网络接口且为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("interfaceCount", interfaceCount);
                dataMap.put("virtualMacCount", virtualMacCount);
                dataMap.put("hasEmulatorInterface", hasEmulatorInterface);
                dataMap.put("hasWifiInterface", hasWifiInterface);
                dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查是否有wifi接口（真实设备通常有）
            for (NetworkInterface netInt : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (netInt.getName().toLowerCase().contains("wlan") || 
                    netInt.getName().toLowerCase().contains("wifi")) {
                    hasWifiInterface = true;
                    break;
                }
            }
            
            if (!hasWifiInterface && interfaceCount < 2) {
                Log.d(TAG, "缺少WiFi接口且网络接口总数少，检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("interfaceCount", interfaceCount);
                dataMap.put("virtualMacCount", virtualMacCount);
                dataMap.put("hasEmulatorInterface", hasEmulatorInterface);
                dataMap.put("hasWifiInterface", hasWifiInterface);
                dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
        } catch (Exception e) {
            Log.e(TAG, "网络硬件检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "网络硬件检测发生异常: " + e.getMessage());
            dataMap.put("interfaceCount", interfaceCount);
            dataMap.put("virtualMacCount", virtualMacCount);
            dataMap.put("hasEmulatorInterface", hasEmulatorInterface);
            dataMap.put("hasWifiInterface", hasWifiInterface);
            dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 未检测到模拟器特征
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", false);
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("interfaceCount", interfaceCount);
        dataMap.put("virtualMacCount", virtualMacCount);
        dataMap.put("hasEmulatorInterface", hasEmulatorInterface);
        dataMap.put("hasWifiInterface", hasWifiInterface);
        dataMap.put("threshold", "包含模拟器网络接口关键词 或 包含虚拟网卡MAC地址 或 缺少WiFi接口且网络接口总数少");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法10：GPU渲染检测 ====================
    
    /**
     * GPU渲染检测
     * 
     * 根据文献25，模拟器的GPU渲染与真实设备不同。
     * 本方法通过获取和分析GPU渲染信息来检测模拟器特征。
     * 
     * 检测要点：
     * - 渲染器字符串是否包含软件渲染关键词
     * - 测试渲染性能
     * - 检查支持的GL扩展列表是否完整
     * 
     * @param context 上下文对象
     * @return boolean true表示检测到模拟器特征，false表示正常
     */
    public static Map<String, Object> detectGPUAnomaly(Context context) {
        Log.d(TAG, "开始GPU渲染检测");
        
        // 初始化检测数据变量
        int renderCount = 0;
        String gpuVendor = "Unknown";
        String gpuRenderer = "Unknown";
        String eglVersion = "Unknown";
        String openglVersion = "Unknown";
        long totalRenderTime = 0;
        
        EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
        EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
        EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;
        
        try {
            // 获取EGL实例
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                Log.e(TAG, "无法获取EGL显示");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法获取EGL显示");
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 初始化EGL
            int[] version = new int[2];
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                Log.e(TAG, "EGL初始化失败");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "EGL初始化失败");
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            Log.d(TAG, "EGL版本: " + version[0] + "." + version[1]);
            
            // 配置EGL
            int[] configSpec = {
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            };
            
            int[] numConfigs = new int[1];
            EGLConfig[] configs = new EGLConfig[1];
            if (!EGL14.eglChooseConfig(eglDisplay, configSpec, 0, configs, 0, configs.length, numConfigs, 0)) {
                Log.e(TAG, "无法选择EGL配置");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法选择EGL配置");
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 创建EGL上下文
            int[] attribList = {
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
                EGL14.EGL_NONE
            };
            
            eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], 
                EGL14.EGL_NO_CONTEXT, attribList, 0);
            
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                Log.e(TAG, "无法创建EGL上下文");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法创建EGL上下文");
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 创建Pbuffer表面
            int[] surfaceAttribs = {
                EGL14.EGL_WIDTH, 16,
                EGL14.EGL_HEIGHT, 16,
                EGL14.EGL_NONE
            };
            
            eglSurface = EGL14.eglCreatePbufferSurface(eglDisplay, configs[0], surfaceAttribs, 0);
            
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e(TAG, "无法创建EGL表面");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法创建EGL表面");
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 绑定上下文
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                Log.e(TAG, "无法绑定EGL上下文");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法绑定EGL上下文");
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 获取GPU信息
            String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
            String vendor = GLES20.glGetString(GLES20.GL_VENDOR);
            String versionStr = GLES20.glGetString(GLES20.GL_VERSION);
            String extensions = GLES20.glGetString(GLES20.GL_EXTENSIONS);
            
            // 更新检测数据变量
            gpuRenderer = renderer != null ? renderer : gpuRenderer;
            gpuVendor = vendor != null ? vendor : gpuVendor;
            openglVersion = versionStr != null ? versionStr : openglVersion;
            eglVersion = version[0] + "." + version[1];
            
            Log.d(TAG, "GPU渲染器: " + renderer);
            Log.d(TAG, "GPU厂商: " + vendor);
            Log.d(TAG, "GL版本: " + versionStr);
            Log.d(TAG, "扩展数量: " + (extensions != null ? extensions.split(" ").length : 0));
            
            // 检查软件渲染器
            if (renderer != null) {
                for (String keyword : SOFTWARE_RENDER_KEYWORDS) {
                    if (renderer.toLowerCase().contains(keyword.toLowerCase())) {
                        Log.d(TAG, "检测到软件渲染器 '" + keyword + "': " + renderer);
                        Map<String, Object> resultMap = new HashMap<>();
                        resultMap.put("result", true);
                        
                        Map<String, Object> dataMap = new HashMap<>();
                        dataMap.put("renderCount", renderCount);
                        dataMap.put("gpuVendor", gpuVendor);
                        dataMap.put("gpuRenderer", gpuRenderer);
                        dataMap.put("eglVersion", eglVersion);
                        dataMap.put("openglVersion", openglVersion);
                        dataMap.put("averageRenderTime", renderCount > 0 ? (double)totalRenderTime / renderCount : 0);
                        dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                        
                        resultMap.put("data", dataMap);
                        return resultMap;
                    }
                }
            }
            
            // 检查厂商
            if (vendor != null && vendor.toLowerCase().contains("google")) {
                Log.d(TAG, "检测到Google软件渲染厂商");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("renderCount", renderCount);
                dataMap.put("gpuVendor", gpuVendor);
                dataMap.put("gpuRenderer", gpuRenderer);
                dataMap.put("eglVersion", eglVersion);
                dataMap.put("openglVersion", openglVersion);
                dataMap.put("averageRenderTime", renderCount > 0 ? (double)totalRenderTime / renderCount : 0);
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查扩展列表
            if (extensions != null) {
                String[] extList = extensions.split(" ");
                Log.d(TAG, "GPU扩展列表样本: ");
                for (int i = 0; i < Math.min(10, extList.length); i++) {
                    Log.d(TAG, "  - " + extList[i]);
                }
                
                // 软件渲染器的扩展列表通常较短
                if (extList.length < 50) {
                    Log.d(TAG, "GPU扩展列表过短（" + extList.length + "），可能是软件渲染");
                    Map<String, Object> resultMap = new HashMap<>();
                    resultMap.put("result", true);
                    
                    Map<String, Object> dataMap = new HashMap<>();
                    dataMap.put("renderCount", renderCount);
                    dataMap.put("gpuVendor", gpuVendor);
                    dataMap.put("gpuRenderer", gpuRenderer);
                    dataMap.put("eglVersion", eglVersion);
                    dataMap.put("openglVersion", openglVersion);
                    dataMap.put("averageRenderTime", renderCount > 0 ? (double)totalRenderTime / renderCount : 0);
                    dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                    
                    resultMap.put("data", dataMap);
                    return resultMap;
                }
            }
            
            // 性能测试：简单渲染操作
            long renderStart = System.nanoTime();
            
            // 创建简单的着色器程序
            String vertexShaderCode = 
                "attribute vec4 aPosition;\n" +
                "void main() {\n" +
                "    gl_Position = aPosition;\n" +
                "}\n";
            
            String fragmentShaderCode = 
                "precision mediump float;\n" +
                "uniform vec4 uColor;\n" +
                "void main() {\n" +
                "    gl_FragColor = uColor;\n" +
                "}\n";
            
            // 编译顶点着色器
            int vertexShader = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER);
            GLES20.glShaderSource(vertexShader, vertexShaderCode);
            GLES20.glCompileShader(vertexShader);
            
            int[] compiled = new int[1];
            GLES20.glGetShaderiv(vertexShader, GLES20.GL_COMPILE_STATUS, compiled, 0);
            if (compiled[0] == 0) {
                Log.e(TAG, "顶点着色器编译失败: " + GLES20.glGetShaderInfoLog(vertexShader));
            }
            
            // 编译片段着色器
            int fragmentShader = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER);
            GLES20.glShaderSource(fragmentShader, fragmentShaderCode);
            GLES20.glCompileShader(fragmentShader);
            
            GLES20.glGetShaderiv(fragmentShader, GLES20.GL_COMPILE_STATUS, compiled, 0);
            if (compiled[0] == 0) {
                Log.e(TAG, "片段着色器编译失败: " + GLES20.glGetShaderInfoLog(fragmentShader));
            }
            
            // 链接程序
            int program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, vertexShader);
            GLES20.glAttachShader(program, fragmentShader);
            GLES20.glLinkProgram(program);
            
            int[] linked = new int[1];
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0);
            if (linked[0] == 0) {
                Log.e(TAG, "程序链接失败: " + GLES20.glGetProgramInfoLog(program));
            }
            
            // 渲染简单的三角形
            float[] vertices = {
                0.0f,  0.5f, 0.0f,
                -0.5f, -0.5f, 0.0f,
                0.5f, -0.5f, 0.0f
            };
            
            FloatBuffer vertexBuffer = ByteBuffer.allocateDirect(vertices.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .put(vertices);
            vertexBuffer.position(0);
            
            int[] buffers = new int[1];
            GLES20.glGenBuffers(1, buffers, 0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[0]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices.length * 4, 
                vertexBuffer, GLES20.GL_STATIC_DRAW);
            
            GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            GLES20.glUseProgram(program);
            
            int positionHandle = GLES20.glGetAttribLocation(program, "aPosition");
            GLES20.glEnableVertexAttribArray(positionHandle);
            GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer);
            
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
            GLES20.glFinish();
            
            long renderTime = System.nanoTime() - renderStart;
            Log.d(TAG, "简单渲染操作时间: " + (renderTime / 1000.0) + " us");
            
            // 如果渲染时间异常长，可能是软件渲染
            if (renderTime > RENDER_PERFORMANCE_THRESHOLD) {
                Log.d(TAG, "渲染时间异常长（" + (renderTime / 1000000.0) + " ms），可能是软件渲染");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("renderCount", renderCount);
                dataMap.put("gpuVendor", gpuVendor);
                dataMap.put("gpuRenderer", gpuRenderer);
                dataMap.put("eglVersion", eglVersion);
                dataMap.put("openglVersion", openglVersion);
                dataMap.put("averageRenderTime", renderCount > 0 ? (double)totalRenderTime / renderCount : 0);
                dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 清理资源
            GLES20.glDeleteBuffers(1, buffers, 0);
            GLES20.glDeleteShader(vertexShader);
            GLES20.glDeleteShader(fragmentShader);
            GLES20.glDeleteProgram(program);
            
        } catch (Exception e) {
            Log.e(TAG, "GPU渲染检测发生异常: " + e.getMessage(), e);
        } finally {
            // 清理EGL资源
            try {
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, 
                        EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    
                    if (eglSurface != EGL14.EGL_NO_SURFACE) {
                        EGL14.eglDestroySurface(eglDisplay, eglSurface);
                    }
                    
                    if (eglContext != EGL14.EGL_NO_CONTEXT) {
                        EGL14.eglDestroyContext(eglDisplay, eglContext);
                    }
                    
                    EGL14.eglTerminate(eglDisplay);
                }
            } catch (Exception e) {
                Log.w(TAG, "EGL资源清理失败: " + e.getMessage());
            }
        }
        
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", false);
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("renderCount", renderCount);
        dataMap.put("gpuVendor", gpuVendor);
        dataMap.put("gpuRenderer", gpuRenderer);
        dataMap.put("eglVersion", eglVersion);
        dataMap.put("openglVersion", openglVersion);
        dataMap.put("averageRenderTime", renderCount > 0 ? (double)totalRenderTime / renderCount : 0);
        dataMap.put("threshold", "渲染时间 < " + GPU_RENDER_TIME_THRESHOLD + "ms 或 包含模拟器GPU关键词 或 EGL初始化失败 或 OpenGL版本异常");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法11：温度传感器检测 ====================
    
    /**
     * 温度传感器检测
     * 
     * 根据文献10，模拟器通常缺少温度传感器或返回固定值。
     * 本方法通过检测温度传感器来判断模拟器特征。
     * 
     * 检测要点：
     * - 是否有温度传感器（TYPE_AMBIENT_TEMPERATURE）
     * - 温度值是否变化
     * - 温度范围是否合理（-40°C到+85°C）
     * 
     * @param context 上下文对象
     * @return boolean true表示检测到模拟器特征，false表示正常
     */
    public static Map<String, Object> detectTemperatureSensor(Context context) {
        Log.d(TAG, "开始温度传感器检测");
        
        if (context == null) {
            Log.e(TAG, "上下文对象为null，跳过温度传感器检测");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "上下文对象为null");
            dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        SensorManager sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) {
            Log.e(TAG, "无法获取SensorManager");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "无法获取SensorManager");
            dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 获取温度传感器
        Sensor temperatureSensor = sensorManager.getDefaultSensor(Sensor.TYPE_AMBIENT_TEMPERATURE);
        
        if (temperatureSensor == null) {
            Log.w(TAG, "设备不支持温度传感器");
            // 没有温度传感器可能是模拟器特征
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", true);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("hasTemperatureSensor", false);
            dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        Log.d(TAG, "温度传感器信息:");
        Log.d(TAG, "  - 名称: " + temperatureSensor.getName());
        Log.d(TAG, "  - 厂商: " + temperatureSensor.getVendor());
        Log.d(TAG, "  - 分辨率: " + temperatureSensor.getResolution());
        Log.d(TAG, "  - 最小延迟: " + temperatureSensor.getMinDelay());
        
        // 收集温度数据
        final List<Float> temperatures = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicInteger listenerCount = new AtomicInteger(0);
        
        SensorEventListener listener = new SensorEventListener() {
            private int sampleCount = 0;
            
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (event.sensor.getType() == Sensor.TYPE_AMBIENT_TEMPERATURE) {
                    float temp = event.values[0];
                    temperatures.add(temp);
                    sampleCount++;
                    Log.d(TAG, "温度样本" + sampleCount + ": " + String.format("%.2f", temp) + "°C");
                    
                    if (temperatures.size() >= 10) {
                        latch.countDown();
                    }
                }
            }
            
            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
                Log.d(TAG, "温度传感器精度变化: " + accuracy);
            }
        };
        
        try {
            // 注册传感器监听器
            boolean registered = sensorManager.registerListener(
                listener, 
                temperatureSensor, 
                SensorManager.SENSOR_DELAY_NORMAL
            );
            
            if (!registered) {
                Log.e(TAG, "无法注册温度传感器监听器");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法注册温度传感器监听器");
                dataMap.put("hasTemperatureSensor", true);
                dataMap.put("sensorName", temperatureSensor.getName());
                dataMap.put("sensorVendor", temperatureSensor.getVendor());
                dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            listenerCount.incrementAndGet();
            Log.d(TAG, "已注册温度传感器监听器");
            
            // 等待数据收集
            boolean completed = latch.await(3000, TimeUnit.MILLISECONDS);
            
            // 注销传感器监听器
            if (listenerCount.get() > 0) {
                sensorManager.unregisterListener(listener);
                listenerCount.decrementAndGet();
                Log.d(TAG, "已注销温度传感器监听器");
            }
            
            if (!completed) {
                Log.w(TAG, "温度数据收集超时，实际收集样本数: " + temperatures.size());
            }
            
            if (temperatures.isEmpty()) {
                Log.e(TAG, "未收集到任何温度数据");
                // 没有温度数据可能是模拟器
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("hasTemperatureSensor", true);
                dataMap.put("sensorName", temperatureSensor.getName());
                dataMap.put("sensorVendor", temperatureSensor.getVendor());
                dataMap.put("sampleCount", 0);
                dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 分析温度数据
            float min = Float.MAX_VALUE;
            float max = Float.MIN_VALUE;
            float sum = 0;
            
            for (float temp : temperatures) {
                if (temp < min) min = temp;
                if (temp > max) max = temp;
                sum += temp;
            }
            
            float mean = sum / temperatures.size();
            float range = max - min;
            
            Log.d(TAG, "温度数据分析:");
            Log.d(TAG, "  - 样本数: " + temperatures.size());
            Log.d(TAG, "  - 均值: " + String.format("%.2f", mean) + "°C");
            Log.d(TAG, "  - 范围: " + String.format("%.2f", range) + "°C");
            Log.d(TAG, "  - 最小值: " + String.format("%.2f", min) + "°C");
            Log.d(TAG, "  - 最大值: " + String.format("%.2f", max) + "°C");
            
            // 检查温度范围是否合理
            if (mean < TEMPERATURE_MIN || mean > TEMPERATURE_MAX) {
                Log.d(TAG, "温度值超出合理范围（" + mean + "°C），检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("hasTemperatureSensor", true);
                dataMap.put("sensorName", temperatureSensor.getName());
                dataMap.put("sensorVendor", temperatureSensor.getVendor());
                dataMap.put("sampleCount", temperatures.size());
                dataMap.put("meanTemperature", mean);
                dataMap.put("minTemperature", min);
                dataMap.put("maxTemperature", max);
                dataMap.put("temperatureRange", range);
                dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查温度是否长时间不变
            if (range < 0.1f) {
                Log.d(TAG, "温度值长时间不变（范围: " + String.format("%.2f", range) + "°C），检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("hasTemperatureSensor", true);
                dataMap.put("sensorName", temperatureSensor.getName());
                dataMap.put("sensorVendor", temperatureSensor.getVendor());
                dataMap.put("sampleCount", temperatures.size());
                dataMap.put("meanTemperature", mean);
                dataMap.put("minTemperature", min);
                dataMap.put("maxTemperature", max);
                dataMap.put("temperatureRange", range);
                dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查温度值是否为固定值
            if (temperatures.size() > 1) {
                boolean allSame = true;
                for (int i = 1; i < temperatures.size(); i++) {
                    if (Math.abs(temperatures.get(i) - temperatures.get(i - 1)) > 0.01f) {
                        allSame = false;
                        break;
                    }
                }
                
                if (allSame) {
                    Log.d(TAG, "所有温度采样值相同，检测为模拟器特征");
                    Map<String, Object> resultMap = new HashMap<>();
                    resultMap.put("result", true);
                    
                    Map<String, Object> dataMap = new HashMap<>();
                    dataMap.put("hasTemperatureSensor", true);
                    dataMap.put("sensorName", temperatureSensor.getName());
                    dataMap.put("sensorVendor", temperatureSensor.getVendor());
                    dataMap.put("sampleCount", temperatures.size());
                    dataMap.put("meanTemperature", mean);
                    dataMap.put("minTemperature", min);
                    dataMap.put("maxTemperature", max);
                    dataMap.put("temperatureRange", range);
                    dataMap.put("allSameValues", true);
                    dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
                    
                    resultMap.put("data", dataMap);
                    return resultMap;
                }
            }
            
        } catch (InterruptedException e) {
            Log.e(TAG, "温度检测被中断: " + e.getMessage());
            Thread.currentThread().interrupt();
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "温度检测被中断: " + e.getMessage());
            dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "温度检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "温度检测发生异常: " + e.getMessage());
            dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 未检测到模拟器特征
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", false);
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("hasTemperatureSensor", true);
        dataMap.put("threshold", "缺少温度传感器 或 温度值超出合理范围 或 温度值长时间不变 或 所有温度采样值相同");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法12：压力传感器检测 ====================
    
    /**
     * 压力传感器检测
     * 
     * 模拟器通常没有压力传感器，或者压力传感器返回固定值。
     * 本方法通过检测压力传感器来判断模拟器特征。
     * 
     * 检测要点：
     * - 是否有压力传感器（TYPE_PRESSURE）
     * - 压力值是否变化
     * - 压力范围是否合理（300-1100 hPa）
     * 
     * @param context 上下文对象
     * @return boolean true表示检测到模拟器特征，false表示正常
     */
    public static Map<String, Object> detectPressureSensor(Context context) {
        Log.d(TAG, "开始压力传感器检测");
        
        if (context == null) {
            Log.e(TAG, "上下文对象为null，跳过压力传感器检测");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "上下文对象为null");
            dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        SensorManager sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager == null) {
            Log.e(TAG, "无法获取SensorManager");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "无法获取SensorManager");
            dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 获取压力传感器
        Sensor pressureSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE);
        
        if (pressureSensor == null) {
            Log.w(TAG, "设备不支持压力传感器");
            // 没有压力传感器可能是模拟器特征
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", true);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("hasPressureSensor", false);
            dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        Log.d(TAG, "压力传感器信息:");
        Log.d(TAG, "  - 名称: " + pressureSensor.getName());
        Log.d(TAG, "  - 厂商: " + pressureSensor.getVendor());
        Log.d(TAG, "  - 分辨率: " + pressureSensor.getResolution());
        Log.d(TAG, "  - 最小延迟: " + pressureSensor.getMinDelay());
        
        // 收集压力数据
        final List<Float> pressures = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicInteger listenerCount = new AtomicInteger(0);
        
        SensorEventListener listener = new SensorEventListener() {
            private int sampleCount = 0;
            
            @Override
            public void onSensorChanged(SensorEvent event) {
                if (event.sensor.getType() == Sensor.TYPE_PRESSURE) {
                    float pressure = event.values[0];
                    pressures.add(pressure);
                    sampleCount++;
                    Log.d(TAG, "压力样本" + sampleCount + ": " + String.format("%.2f", pressure) + " hPa");
                    
                    if (pressures.size() >= 10) {
                        latch.countDown();
                    }
                }
            }
            
            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {
                Log.d(TAG, "压力传感器精度变化: " + accuracy);
            }
        };
        
        try {
            // 注册传感器监听器
            boolean registered = sensorManager.registerListener(
                listener, 
                pressureSensor, 
                SensorManager.SENSOR_DELAY_NORMAL
            );
            
            if (!registered) {
                Log.e(TAG, "无法注册压力传感器监听器");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", false);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法注册压力传感器监听器");
                dataMap.put("hasPressureSensor", true);
                dataMap.put("sensorName", pressureSensor.getName());
                dataMap.put("sensorVendor", pressureSensor.getVendor());
                dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            listenerCount.incrementAndGet();
            Log.d(TAG, "已注册压力传感器监听器");
            
            // 等待数据收集
            boolean completed = latch.await(3000, TimeUnit.MILLISECONDS);
            
            // 注销传感器监听器
            if (listenerCount.get() > 0) {
                sensorManager.unregisterListener(listener);
                listenerCount.decrementAndGet();
                Log.d(TAG, "已注销压力传感器监听器");
            }
            
            if (!completed) {
                Log.w(TAG, "压力数据收集超时，实际收集样本数: " + pressures.size());
            }
            
            if (pressures.isEmpty()) {
                Log.e(TAG, "未收集到任何压力数据");
                // 没有压力数据可能是模拟器
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("hasPressureSensor", true);
                dataMap.put("sensorName", pressureSensor.getName());
                dataMap.put("sensorVendor", pressureSensor.getVendor());
                dataMap.put("sampleCount", 0);
                dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 分析压力数据
            float min = Float.MAX_VALUE;
            float max = Float.MIN_VALUE;
            float sum = 0;
            
            for (float pressure : pressures) {
                if (pressure < min) min = pressure;
                if (pressure > max) max = pressure;
                sum += pressure;
            }
            
            float mean = sum / pressures.size();
            float range = max - min;
            
            Log.d(TAG, "压力数据分析:");
            Log.d(TAG, "  - 样本数: " + pressures.size());
            Log.d(TAG, "  - 均值: " + String.format("%.2f", mean) + " hPa");
            Log.d(TAG, "  - 范围: " + String.format("%.2f", range) + " hPa");
            Log.d(TAG, "  - 最小值: " + String.format("%.2f", min) + " hPa");
            Log.d(TAG, "  - 最大值: " + String.format("%.2f", max) + " hPa");
            
            // 检查压力范围是否合理
            if (mean < PRESSURE_MIN || mean > PRESSURE_MAX) {
                Log.d(TAG, "压力值超出合理范围（" + mean + " hPa），检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("hasPressureSensor", true);
                dataMap.put("sensorName", pressureSensor.getName());
                dataMap.put("sensorVendor", pressureSensor.getVendor());
                dataMap.put("sampleCount", pressures.size());
                dataMap.put("meanPressure", mean);
                dataMap.put("minPressure", min);
                dataMap.put("maxPressure", max);
                dataMap.put("pressureRange", range);
                dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查压力是否长时间不变
            if (range < 0.1f) {
                Log.d(TAG, "压力值长时间不变（范围: " + String.format("%.2f", range) + " hPa），检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("hasPressureSensor", true);
                dataMap.put("sensorName", pressureSensor.getName());
                dataMap.put("sensorVendor", pressureSensor.getVendor());
                dataMap.put("sampleCount", pressures.size());
                dataMap.put("meanPressure", mean);
                dataMap.put("minPressure", min);
                dataMap.put("maxPressure", max);
                dataMap.put("pressureRange", range);
                dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 检查压力值是否为固定值
            if (pressures.size() > 1) {
                boolean allSame = true;
                for (int i = 1; i < pressures.size(); i++) {
                    if (Math.abs(pressures.get(i) - pressures.get(i - 1)) > 0.01f) {
                        allSame = false;
                        break;
                    }
                }
                
                if (allSame) {
                    Log.d(TAG, "所有压力采样值相同，检测为模拟器特征");
                    Map<String, Object> resultMap = new HashMap<>();
                    resultMap.put("result", true);
                    
                    Map<String, Object> dataMap = new HashMap<>();
                    dataMap.put("hasPressureSensor", true);
                    dataMap.put("sensorName", pressureSensor.getName());
                    dataMap.put("sensorVendor", pressureSensor.getVendor());
                    dataMap.put("sampleCount", pressures.size());
                    dataMap.put("meanPressure", mean);
                    dataMap.put("minPressure", min);
                    dataMap.put("maxPressure", max);
                    dataMap.put("pressureRange", range);
                    dataMap.put("allSameValues", true);
                    dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
                    
                    resultMap.put("data", dataMap);
                    return resultMap;
                }
            }
            
        } catch (InterruptedException e) {
            Log.e(TAG, "压力检测被中断: " + e.getMessage());
            Thread.currentThread().interrupt();
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "压力检测被中断: " + e.getMessage());
            dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "压力检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "压力检测发生异常: " + e.getMessage());
            dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 未检测到模拟器特征
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", false);
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("hasPressureSensor", true);
        dataMap.put("threshold", "缺少压力传感器 或 压力值超出合理范围 或 压力值长时间不变 或 所有压力采样值相同");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法13：GPS位置检测 ====================
    
    /**
     * GPS位置检测
     * 
     * 模拟器的GPS行为通常与真实设备不同，存在以下特征：
     * - 位置长时间不变（固定位置）
     * - 坐标过于规整（如整数或固定小数）
     * - 位置跳跃过快（超出物理可能）
     * - 精度异常高或固定
     * - 使用默认模拟器坐标
     * 
     * 本方法通过分析GPS定位数据来判断模拟器特征。
     * 
     * 检测要点：
     * - GPS提供者是否可用
     * - 收集多个位置样本，分析变化规律
     * - 检查坐标是否为固定值
     * - 检查位置移动速度是否合理
     * - 检查坐标精度是否异常
     * 
     * @param context 上下文对象
     * @return boolean true表示检测到模拟器特征，false表示正常
     */
    public static Map<String, Object> detectGPSAnomaly(Context context) {
        Log.d(TAG, "开始GPS位置检测");
        
        if (context == null) {
            Log.e(TAG, "上下文对象为null，跳过GPS检测");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "上下文对象为null");
            dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) {
            Log.e(TAG, "无法获取LocationManager");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "无法获取LocationManager");
            dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Log.w(TAG, "GPS提供者未启用");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", true);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("gpsProviderEnabled", false);
            dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        final List<Location> locations = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicInteger listenerCount = new AtomicInteger(0);
        final AtomicBoolean detectedEmulator = new AtomicBoolean(false);
        
        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (location != null) {
                    locations.add(location);
                    Log.d(TAG, "GPS位置样本" + locations.size() + ": " +
                        String.format("%.6f", location.getLatitude()) + ", " +
                        String.format("%.6f", location.getLongitude()) + 
                        " (精度: " + location.getAccuracy() + "m, 时间: " + 
                        location.getTime() + ")");
                    
                    if (locations.size() >= 10) {
                        latch.countDown();
                    }
                }
            }
            
            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
                Log.d(TAG, "GPS状态变化: provider=" + provider + ", status=" + status);
            }
            
            @Override
            public void onProviderEnabled(String provider) {
                Log.d(TAG, "GPS提供者启用: " + provider);
            }
            
            @Override
            public void onProviderDisabled(String provider) {
                Log.d(TAG, "GPS提供者禁用: " + provider);
            }
        };
        
        try {
            // 使用主线程的Looper来处理位置更新回调
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                1000,
                1,
                listener,
                Looper.getMainLooper()
            );
            listenerCount.incrementAndGet();
            Log.d(TAG, "已注册GPS位置监听器");
            
            boolean completed = latch.await(5000, TimeUnit.MILLISECONDS);
            
            if (listenerCount.get() > 0) {
                locationManager.removeUpdates(listener);
                listenerCount.decrementAndGet();
                Log.d(TAG, "已注销GPS位置监听器");
            }
            
            if (!completed) {
                Log.w(TAG, "GPS数据收集超时，实际收集样本数: " + locations.size());
            }
            
            if (locations.isEmpty()) {
                Log.e(TAG, "未收集到任何GPS数据");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("sampleCount", 0);
                dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            analyzeGPSData(locations, detectedEmulator);
            
        } catch (SecurityException e) {
            Log.e(TAG, "GPS权限被拒绝: " + e.getMessage());
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", true);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "GPS权限被拒绝: " + e.getMessage());
            dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (InterruptedException e) {
            Log.e(TAG, "GPS检测被中断: " + e.getMessage());
            Thread.currentThread().interrupt();
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "GPS检测被中断: " + e.getMessage());
            dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "GPS检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "GPS检测发生异常: " + e.getMessage());
            dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 未检测到模拟器特征或使用了analyzeGPSData方法的检测结果
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", detectedEmulator.get());
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("sampleCount", locations.size());
        dataMap.put("threshold", "GPS提供者不可用 或 坐标为默认模拟器坐标 或 所有位置采样值相同 或 坐标精度异常");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    private static void analyzeGPSData(List<Location> locations, AtomicBoolean detectedEmulator) {
        if (locations.size() < 2) {
            Log.w(TAG, "GPS数据样本不足，无法进行完整分析");
            return;
        }
        
        double minLat = Double.MAX_VALUE;
        double maxLat = Double.MIN_VALUE;
        double minLng = Double.MAX_VALUE;
        double maxLng = Double.MIN_VALUE;
        double sumLat = 0;
        double sumLng = 0;
        float minAccuracy = Float.MAX_VALUE;
        float maxAccuracy = Float.MIN_VALUE;
        
        for (Location loc : locations) {
            double lat = loc.getLatitude();
            double lng = loc.getLongitude();
            float accuracy = loc.getAccuracy();
            
            if (lat < minLat) minLat = lat;
            if (lat > maxLat) maxLat = lat;
            if (lng < minLng) minLng = lng;
            if (lng > maxLng) maxLng = lng;
            
            sumLat += lat;
            sumLng += lng;
            
            if (accuracy < minAccuracy) minAccuracy = accuracy;
            if (accuracy > maxAccuracy) maxAccuracy = accuracy;
        }
        
        double meanLat = sumLat / locations.size();
        double meanLng = sumLng / locations.size();
        double latRange = maxLat - minLat;
        double lngRange = maxLng - minLng;
        
        Log.d(TAG, "GPS数据分析:");
        Log.d(TAG, "  - 样本数: " + locations.size());
        Log.d(TAG, "  - 纬度范围: " + String.format("%.6f", minLat) + " - " + 
              String.format("%.6f", maxLat) + " (跨度: " + 
              String.format("%.6f", latRange) + ")");
        Log.d(TAG, "  - 经度范围: " + String.format("%.6f", minLng) + " - " + 
              String.format("%.6f", maxLng) + " (跨度: " + 
              String.format("%.6f", lngRange) + ")");
        Log.d(TAG, "  - 精度范围: " + minAccuracy + "m - " + maxAccuracy + "m");
        
        if (latRange < 0.0001 && lngRange < 0.0001) {
            Log.d(TAG, "GPS坐标长时间不变（纬度跨度: " + 
                  String.format("%.6f", latRange) + ", 经度跨度: " + 
                  String.format("%.6f", lngRange) + "），检测为模拟器特征");
            detectedEmulator.set(true);
        }
        
        checkCoordinatePatterns(locations, detectedEmulator);
        checkLocationJumps(locations, detectedEmulator);
        checkGPSAccuracy(locations, minAccuracy, maxAccuracy, detectedEmulator);
        checkDefaultEmulatorCoordinates(meanLat, meanLng, detectedEmulator);
    }
    
    private static void checkCoordinatePatterns(List<Location> locations, AtomicBoolean detectedEmulator) {
        int fixedCoordinateCount = 0;
        int roundedCoordinateCount = 0;
        
        for (Location loc : locations) {
            double lat = loc.getLatitude();
            double lng = loc.getLongitude();
            
            double latFraction = Math.abs(lat - Math.round(lat));
            double lngFraction = Math.abs(lng - Math.round(lng));
            
            if (latFraction < 0.000001 && lngFraction < 0.000001) {
                roundedCoordinateCount++;
            }
            
            if (locations.size() > 1) {
                Location firstLoc = locations.get(0);
                if (Math.abs(lat - firstLoc.getLatitude()) < 0.000001 &&
                    Math.abs(lng - firstLoc.getLongitude()) < 0.000001) {
                    fixedCoordinateCount++;
                }
            }
        }
        
        if (fixedCoordinateCount >= locations.size() - 1) {
            Log.d(TAG, "所有GPS坐标样本完全相同（" + fixedCoordinateCount + "/" + 
                  locations.size() + "），检测为模拟器特征");
            detectedEmulator.set(true);
        }
        
        if (roundedCoordinateCount > locations.size() * 0.8) {
            Log.d(TAG, "大部分GPS坐标为整数或简单小数（" + roundedCoordinateCount + "/" + 
                  locations.size() + "），检测为模拟器特征");
            detectedEmulator.set(true);
        }
    }
    
    private static void checkLocationJumps(List<Location> locations, AtomicBoolean detectedEmulator) {
        for (int i = 1; i < locations.size(); i++) {
            Location prev = locations.get(i - 1);
            Location curr = locations.get(i);
            
            long timeDiff = curr.getTime() - prev.getTime();
            
            if (timeDiff > 0 && timeDiff < 60000) {
                float[] results = new float[1];
                Location.distanceBetween(
                    prev.getLatitude(), prev.getLongitude(),
                    curr.getLatitude(), curr.getLongitude(),
                    results
                );
                double distance = results[0];
                double speed = distance / (timeDiff / 1000.0);
                
                if (speed > 343) {
                    Log.d(TAG, "GPS位置跳跃过快: " + String.format("%.2f", speed) + 
                          " m/s（" + String.format("%.2f", distance) + "m in " + 
                          (timeDiff / 1000.0) + "s），检测为模拟器特征");
                    detectedEmulator.set(true);
                }
                
                if (speed > 100 && timeDiff < 1000) {
                    Log.d(TAG, "GPS位置瞬间跳跃: " + String.format("%.2f", speed) + 
                          " m/s in " + timeDiff + "ms，检测为模拟器特征");
                    detectedEmulator.set(true);
                }
            }
        }
    }
    
    private static void checkGPSAccuracy(List<Location> locations, float minAccuracy, 
            float maxAccuracy, AtomicBoolean detectedEmulator) {
        
        boolean allSameAccuracy = true;
        for (int i = 1; i < locations.size(); i++) {
            if (Math.abs(locations.get(i).getAccuracy() - locations.get(i - 1).getAccuracy()) > 0.01) {
                allSameAccuracy = false;
                break;
            }
        }
        
        if (allSameAccuracy && locations.size() > 1) {
            Log.d(TAG, "GPS精度固定不变（" + minAccuracy + "m），检测为模拟器特征");
            detectedEmulator.set(true);
        }
        
        if (minAccuracy < 1.0f) {
            Log.d(TAG, "GPS精度异常高（" + minAccuracy + "m），检测为模拟器特征");
            detectedEmulator.set(true);
        }
        
        if (maxAccuracy > 500) {
            Log.d(TAG, "GPS精度异常低（" + maxAccuracy + "m），可能是模拟器特征");
            detectedEmulator.set(true);
        }
    }
    
    private static void checkDefaultEmulatorCoordinates(double meanLat, double meanLng, 
            AtomicBoolean detectedEmulator) {
        
        if (Math.abs(meanLat) < 0.0001 && Math.abs(meanLng) < 0.0001) {
            Log.d(TAG, "GPS坐标为(0, 0)，检测为模拟器特征");
            detectedEmulator.set(true);
            return;
        }
        
        double googleEmulatorLat = 37.422;
        double googleEmulatorLng = -122.084;
        
        if (Math.abs(meanLat - googleEmulatorLat) < 0.01 && 
            Math.abs(meanLng - googleEmulatorLng) < 0.01) {
            Log.d(TAG, "GPS坐标接近Google模拟器默认位置（" +
                  String.format("%.4f", meanLat) + ", " + 
                  String.format("%.4f", meanLng) + "），检测为模拟器特征");
            detectedEmulator.set(true);
        }
        
        double[][] emulatorCoordinates = {
            {37.422, -122.084},
            {40.7128, -74.0060},
            {51.5074, -0.1278},
            {35.6762, 139.6503},
            {39.9042, 116.4074}
        };
        
        for (double[] coords : emulatorCoordinates) {
            if (Math.abs(meanLat - coords[0]) < 0.001 && 
                Math.abs(meanLng - coords[1]) < 0.001) {
                Log.d(TAG, "GPS坐标接近常见城市坐标（" + 
                      String.format("%.4f", meanLat) + ", " + 
                      String.format("%.4f", meanLng) + "），可能是模拟器特征");
                detectedEmulator.set(true);
                break;
            }
        }
    }

    /**
     * 性能计数器检测
     * 
     * 根据文献23，模拟器的性能计数器与真实硬件不同。
     * 本方法尝试读取性能计数器来判断模拟器特征。
     * 
     * 检测要点：
     * - 尝试读取性能计数器（需要root权限）
     * - 检查支持的性能事件列表
     * - 测量指令执行计数器是否合理
     * - 检查缓存命中/未命中计数器
     * 
     * 注意：此检测方法需要root权限，在非root设备上可能不可用
     * 
     * @param context 上下文对象
     * @return boolean true表示检测到模拟器特征，false表示正常或无法检测
     */
    public static Map<String, Object> detectPerformanceCounter(Context context) {
        Log.d(TAG, "开始性能计数器检测");
        
        if (context == null) {
            Log.e(TAG, "上下文对象为null，跳过性能计数器检测");
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", false);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "上下文对象为null");
            dataMap.put("threshold", "多个性能计数器文件不存在 或 CPU频率异常低 或 指令执行时间异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 检查是否具有root权限
        boolean isRoot = checkRootPermission();
        if (!isRoot) {
            Log.w(TAG, "设备未root，性能计数器访问受限");
        }
        
        // 尝试读取性能计数器相关文件
        try {
            String[] perfPaths = {
                "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq",
                "/proc/stat",
                "/proc/interrupts"
            };
            
            boolean allPathsExist = true;
            for (String path : perfPaths) {
                File file = new File(path);
                if (!file.exists()) {
                    Log.d(TAG, "性能计数器文件不存在: " + path);
                    allPathsExist = false;
                } else {
                    Log.d(TAG, "性能计数器文件存在: " + path);
                }
            }
            
            if (!allPathsExist) {
                Log.d(TAG, "多个性能计数器文件不存在，检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("allPathsExist", allPathsExist);
                dataMap.put("isRoot", isRoot);
                dataMap.put("threshold", "多个性能计数器文件不存在 或 CPU频率异常低 或 指令执行时间异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            // 读取CPU频率信息
            String cpuFreqPath = "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq";
            File cpuFreqFile = new File(cpuFreqPath);
            if (cpuFreqFile.exists()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(cpuFreqFile))) {
                    String line = reader.readLine();
                    if (line != null) {
                        long cpuFreq = Long.parseLong(line.trim());
                        Log.d(TAG, "当前CPU频率: " + cpuFreq + " kHz");
                        
                        if (cpuFreq < 100000) {
                            Log.d(TAG, "CPU频率异常低（" + cpuFreq + " kHz），检测为模拟器特征");
                            Map<String, Object> resultMap = new HashMap<>();
                            resultMap.put("result", true);
                            
                            Map<String, Object> dataMap = new HashMap<>();
                            dataMap.put("allPathsExist", allPathsExist);
                            dataMap.put("isRoot", isRoot);
                            dataMap.put("cpuFreq", cpuFreq);
                            dataMap.put("threshold", "多个性能计数器文件不存在 或 CPU频率异常低 或 指令执行时间异常");
                            
                            resultMap.put("data", dataMap);
                            return resultMap;
                        }
                    }
                }
            }
            
            // 测量指令执行时间
            long startTime = System.nanoTime();
            long instructionCount = 0;
            for (int i = 0; i < 1000000; i++) {
                instructionCount++;
            }
            long endTime = System.nanoTime();
            long duration = (endTime - startTime) / 1000000;
            
            Log.d(TAG, "指令执行时间: " + duration + " ms，指令数: " + instructionCount);
            
            if (duration > PERFORMANCE_COUNTER_THRESHOLD) {
                Log.d(TAG, "指令执行时间异常（" + duration + " ms > " + 
                      PERFORMANCE_COUNTER_THRESHOLD + " ms），检测为模拟器特征");
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("result", true);
                
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("allPathsExist", allPathsExist);
                dataMap.put("isRoot", isRoot);
                dataMap.put("instructionExecutionTime", duration);
                dataMap.put("instructionCount", instructionCount);
                dataMap.put("threshold", "多个性能计数器文件不存在 或 CPU频率异常低 或 指令执行时间异常");
                
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
        } catch (Exception e) {
            Log.e(TAG, "性能计数器检测发生异常: " + e.getMessage());
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", true);
            
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "性能计数器检测发生异常: " + e.getMessage());
            dataMap.put("isRoot", isRoot);
            dataMap.put("threshold", "多个性能计数器文件不存在 或 CPU频率异常低 或 指令执行时间异常");
            
            resultMap.put("data", dataMap);
            return resultMap;
        }
        
        // 未检测到模拟器特征
        Map<String, Object> resultMap = new HashMap<>();
        resultMap.put("result", false);
        
        Map<String, Object> dataMap = new HashMap<>();
        dataMap.put("allPathsExist", true);
        dataMap.put("isRoot", isRoot);
        dataMap.put("threshold", "多个性能计数器文件不存在 或 CPU频率异常低 或 指令执行时间异常");
        
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 辅助方法 ====================
    
    /**
     * 检查设备是否具有root权限
     * 
     * @return boolean true表示设备已root，false表示未root
     */
    private static boolean checkRootPermission() {
        try {
            java.lang.Process process = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            if (line != null && line.toLowerCase().contains("uid=0")) {
                Log.d(TAG, "设备具有root权限");
                return true;
            }
        } catch (Exception e) {
            Log.d(TAG, "设备不具有root权限: " + e.getMessage());
        }
        return false;
    }
    
    /**
     * 读取文件内容
     * 
     * @param filePath 文件路径
     * @return String 文件内容，如果读取失败返回null
     */
    private static String readFile(String filePath) {
        try {
            java.io.RandomAccessFile file = new java.io.RandomAccessFile(filePath, "r");
            byte[] buffer = new byte[1024];
            int bytesRead = file.read(buffer);
            file.close();
            
            if (bytesRead > 0) {
                return new String(buffer, 0, bytesRead);
            }
            return "";
        } catch (Exception e) {
            Log.e(TAG, "读取文件失败: " + filePath + ", 错误: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * 读取系统文件内容
     * 
     * @param filePath 文件路径
     * @return String 文件内容，如果读取失败返回null
     */
    private static String readSystemFile(String filePath) {
        try {
            RandomAccessFile file = new RandomAccessFile(filePath, "r");
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = file.readLine()) != null) {
                content.append(line).append("\n");
            }
            file.close();
            return content.toString();
        } catch (Exception e) {
            Log.e(TAG, "读取系统文件失败: " + filePath + ", 错误: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * 运行所有硬件层检测方法
     * 
     * 本方法执行完整的硬件层检测流程，包括所有10种检测方法。
     * 检测结果封装在DetectionResult对象中返回。
     * 
     * @param context 上下文对象，用于访问系统服务和硬件信息
     * @return DetectionResult 包含所有检测结果的封装对象
     */
    public static DetectionResult runAllDetections(Context context) {
        Log.d(TAG, "开始运行所有硬件层检测");
        DetectionResult result = new DetectionResult("HardwareLayerDetector");
        
        // JNI方法检测（如果已加载JNI库）
        if (jniLoaded.get()) {
            addDetectionResult(result, "内存对齐访问检测", 
                detectByUnalignedAccess(context), true);
        } else {
            Log.w(TAG, "JNI库未加载，跳过JNI相关检测");
        }
        
        // Java层方法检测
        addDetectionResult(result, "传感器数据统计检测", 
            detectBySensorStatistics(context), true);
        addDetectionResult(result, "电源状态检测", 
            detectByPowerInfo(context), true);
        addDetectionResult(result, "CPU架构检测", 
            detectCPUAnomaly(context), true);
        addDetectionResult(result, "时序分析检测", 
            detectByTimingAnalysis(context), true);
        addDetectionResult(result, "网络硬件检测", 
            detectNetworkHardware(context), true);
        addDetectionResult(result, "GPU渲染检测", 
            detectGPUAnomaly(context), true);
        addDetectionResult(result, "温度传感器检测", 
            detectTemperatureSensor(context), true);
        addDetectionResult(result, "压力传感器检测", 
            detectPressureSensor(context), true);
        addDetectionResult(result, "GPS位置检测", 
            detectGPSAnomaly(context), true);
        addDetectionResult(result, "性能计数器检测", 
            detectPerformanceCounter(context), true);
        
        Log.d(TAG, "所有硬件层检测完成，阳性数: " + result.positiveCount + 
              ", 总数: " + result.totalCount);
        
        return result;
    }
    
    /**
     * 快速检测（运行最关键的几个检测方法）
     * 
     * 本方法执行最关键的几个检测方法，用于快速判断设备是否为模拟器。
     * 
     * @param context 上下文对象
     * @return DetectionResult 包含快速检测结果的封装对象
     */
    public static DetectionResult quickDetect(Context context) {
        Log.d(TAG, "开始快速硬件层检测");
        DetectionResult result = new DetectionResult("HardwareLayerDetector");
        
        // 快速检测关键项目
        addDetectionResult(result, "传感器数据统计检测", 
            detectBySensorStatistics(context), true);
        addDetectionResult(result, "CPU架构检测", 
            detectCPUAnomaly(context), true);
        addDetectionResult(result, "网络硬件检测", 
            detectNetworkHardware(context), true);
        
        Log.d(TAG, "快速硬件层检测完成，阳性数: " + result.positiveCount + 
              ", 总数: " + result.totalCount);
        
        return result;
    }
    
    /**
     * 添加检测结果
     * 
     * 将单个检测结果添加到DetectionResult对象中。
     * 
     * @param result DetectionResult对象
     * @param detectionName 检测项名称
     * @param isPositive 是否为阳性（检测到模拟器特征）
     * @param requiresPermission 是否需要权限
     */
    private static void addDetectionResult(DetectionResult result, String detectionName, 
            boolean isPositive, boolean requiresPermission) {
        if (isPositive) {
            Log.d(TAG, "检测到模拟器特征: " + detectionName);
        }
        result.addDetection(detectionName, isPositive);
    }
    
    /**
     * 添加检测结果（支持Map返回值）
     * 
     * 将单个检测结果添加到DetectionResult对象中，并存储详细检测数据。
     * 
     * @param result DetectionResult对象
     * @param detectionName 检测项名称
     * @param detectionResultMap 检测结果Map，包含result、data等字段
     * @param requiresPermission 是否需要权限
     */
    private static void addDetectionResult(DetectionResult result, String detectionName, 
            Map<String, Object> detectionResultMap, boolean requiresPermission) {
        boolean isPositive = false;
        Map<String, Object> data = null;
        
        if (detectionResultMap != null) {
            // 提取检测结果（是否为模拟器）
            if (detectionResultMap.containsKey("result")) {
                Object resultValue = detectionResultMap.get("result");
                if (resultValue instanceof Boolean) {
                    isPositive = (Boolean) resultValue;
                } 
            }
            
            // 提取详细检测数据
            if (detectionResultMap.containsKey("data")) {
                Object dataValue = detectionResultMap.get("data");
                if (dataValue instanceof Map) {
                    data = new HashMap<>();
                    for (Map.Entry<?, ?> entry : ((Map<?, ?>) dataValue).entrySet()) {
                        if (entry.getKey() instanceof String) {
                            data.put((String) entry.getKey(), entry.getValue());
                        }
                    }
                }
            }
            
            // 如果没有专门的data字段，将整个Map作为数据
            if (data == null || data.isEmpty()) {
                data = new HashMap<>(detectionResultMap);
                data.remove("result"); // 移除result字段，避免重复
            }
        }
        
        if (isPositive) {
            Log.d(TAG, "检测到模拟器特征: " + detectionName);
        }
        
        // 添加检测结果和详细数据
        result.addDetection(detectionName, isPositive, data);
    }
    
    // ==================== 检测结果内部类 ====================
    
    /**
     * 硬件层检测结果封装类
     * 
     * 本内部类用于封装硬件层模拟器检测的结果信息，
     * 提供统一的接口来访问检测结果。
     * 
     * @author Android模拟器检测研究组
     * @version 1.0.0
     */
    public static class DetectionResult {
        
        /** 检测层名称 */
        private final String layerName;
        
        /** 检测项结果映射 */
        private final Map<String, Boolean> detections;
        
        /** 检测数据映射：检测名称 -> 检测数据 */
        private final Map<String, Map<String, Object>> detectionData;
        
        /** 检测总数 */
        private int totalCount;
        
        /** 阳性数（检测到模拟器特征的次数） */
        private int positiveCount;
        
        /**
         * 构造函数
         * 
         * @param layerName 检测层名称
         */
        public DetectionResult(String layerName) {
            this.layerName = layerName;
            this.detections = new HashMap<>();
            this.detectionData = new HashMap<>();
            this.totalCount = 0;
            this.positiveCount = 0;
        }
        
        /**
         * 添加检测结果
         * 
         * @param detectionName 检测项名称
         * @param isPositive 是否为阳性
         */
        public void addDetection(String detectionName, boolean isPositive) {
            detections.put(detectionName, isPositive);
            totalCount++;
            if (isPositive) {
                positiveCount++;
            }
            Log.d(TAG, "添加检测结果: " + detectionName + " = " + 
                  (isPositive ? "阳性" : "阴性"));
        }
        
        /**
         * 添加检测结果和数据
         * 
         * @param detectionName 检测项名称
         * @param isPositive 是否为阳性
         * @param data 检测数据
         */
        public void addDetection(String detectionName, boolean isPositive, Map<String, Object> data) {
            addDetection(detectionName, isPositive);
            if (data != null && !data.isEmpty()) {
                detectionData.put(detectionName, new HashMap<>(data));
            }
        }
        
        /**
         * 添加检测数据
         * 
         * @param detectionName 检测项名称
         * @param data 检测数据
         */
        public void addDetectionData(String detectionName, Map<String, Object> data) {
            if (data != null && !data.isEmpty()) {
                detectionData.put(detectionName, new HashMap<>(data));
            }
        }
        
        /**
         * 获取检测数据
         * 
         * @param detectionName 检测项名称
         * @return 检测数据，如果不存在返回null
         */
        public Map<String, Object> getDetectionData(String detectionName) {
            return detectionData.get(detectionName);
        }
        
        /**
         * 获取所有检测数据
         * 
         * @return 所有检测数据的拷贝
         */
        public Map<String, Map<String, Object>> getAllDetectionData() {
            return new HashMap<>(detectionData);
        }
        
        /**
         * 获取所有检测结果
         * 
         * @return 检测项名称到检测结果的映射
         */
        public Map<String, Boolean> getDetections() {
            return new HashMap<>(detections);
        }
        
        /**
         * 判断是否为模拟器
         * 
         * 判定逻辑：只要有六检测项为阳性，即判定为模拟器
         * 
         * @return boolean true表示检测到模拟器，false表示正常设备
         */
        public boolean isEmulator() {
            boolean result = positiveCount >= 6;
            Log.d(TAG, "模拟器判定结果: " + (result ? "是模拟器" : "正常设备") + 
                  "（阳性数: " + positiveCount + "）");
            return result;
        }
        
        /**
         * 获取检测阳性率
         * 
         * @return float 阳性率（0.0到1.0之间）
         */
        public float getDetectionRate() {
            if (totalCount == 0) {
                return 0.0f;
            }
            return (float) positiveCount / totalCount;
        }
        
        /**
         * 获取检测层名称
         * 
         * @return String 检测层名称
         */
        public String getLayerName() {
            return layerName;
        }
        
        /**
         * 获取检测总数
         * 
         * @return int 检测总数
         */
        public int getTotalCount() {
            return totalCount;
        }
        
        /**
         * 获取阳性数
         * 
         * @return int 阳性数
         */
        public int getPositiveCount() {
            return positiveCount;
        }
        
        /**
         * 获取阴性数
         * 
         * @return int 阴性数
         */
        public int getNegativeCount() {
            return totalCount - positiveCount;
        }
        
        /**
         * 获取所有检测项名称
         * 
         * @return List 检测项名称列表
         */
        public List<String> getDetectionNames() {
            return new ArrayList<>(detections.keySet());
        }
        
        /**
         * 获取指定检测项的结果
         * 
         * @param detectionName 检测项名称
         * @return Boolean 检测结果，如果不存在返回null
         */
        public Boolean getDetectionResult(String detectionName) {
            return detections.get(detectionName);
        }
        
        /**
         * 获取所有阳性检测项名称
         * 
         * @return List 阳性检测项名称列表
         */
        public List<String> getPositiveDetectionNames() {
            List<String> positiveNames = new ArrayList<>();
            for (Map.Entry<String, Boolean> entry : detections.entrySet()) {
                if (entry.getValue()) {
                    positiveNames.add(entry.getKey());
                }
            }
            return positiveNames;
        }
        
        /**
         * 获取所有阴性检测项名称
         * 
         * @return List 阴性检测项名称列表
         */
        public List<String> getNegativeDetectionNames() {
            List<String> negativeNames = new ArrayList<>();
            for (Map.Entry<String, Boolean> entry : detections.entrySet()) {
                if (!entry.getValue()) {
                    negativeNames.add(entry.getKey());
                }
            }
            return negativeNames;
        }
        
        /**
         * 检测结果摘要信息
         * 
         * @return String 格式化的检测结果摘要
         */
        public String getSummary() {
            return String.format("检测层: %s, 阳性: %d/%d (%.1f%%), 判定: %s",
                layerName,
                positiveCount,
                totalCount,
                getDetectionRate() * 100,
                isEmulator() ? "模拟器" : "正常");
        }
        
        /**
         * 转换为字符串表示
         * 
         * @return String 格式化的检测结果字符串
         */
        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== ").append(layerName).append(" 检测结果 ===\n");
            sb.append(String.format("检测总数: %d\n", totalCount));
            sb.append(String.format("阳性数: %d\n", positiveCount));
            sb.append(String.format("阴性数: %d\n", getNegativeCount()));
            sb.append(String.format("阳性率: %.2f%%\n", getDetectionRate() * 100));
            sb.append(String.format("模拟器判定: %s\n", isEmulator() ? "是" : "否"));
            
            if (!getPositiveDetectionNames().isEmpty()) {
                sb.append("\n阳性检测项:\n");
                for (String name : getPositiveDetectionNames()) {
                    sb.append("  - ").append(name).append("\n");
                }
            }
            
            if (!getNegativeDetectionNames().isEmpty()) {
                sb.append("\n阴性检测项:\n");
                for (String name : getNegativeDetectionNames()) {
                    sb.append("  - ").append(name).append("\n");
                }
            }
            
            return sb.toString();
        }
        
        /**
         * 转换为JSON格式
         * 
         * @return JSON字符串
         */
        public String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"layerName\":\"").append(layerName).append("\",");
            sb.append("\"totalCount\":").append(totalCount).append(",");
            sb.append("\"positiveCount\":").append(positiveCount).append(",");
            sb.append("\"negativeCount\":").append(getNegativeCount()).append(",");
            sb.append("\"detectionRate\":").append(getDetectionRate()).append(",");
            sb.append("\"isEmulator\":").append(isEmulator()).append(",");
            sb.append("\"positiveDetectionNames\":[");
            boolean first = true;
            for (String name : getPositiveDetectionNames()) {
                if (!first) {
                    sb.append(",");
                }
                sb.append("\"").append(name).append("\"");
                first = false;
            }
            sb.append("],");
            sb.append("\"detections\":{");
            first = true;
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
                
                boolean dataFirst = true;
                for (Map.Entry<String, Object> dataEntry : entry.getValue().entrySet()) {
                    if (!dataFirst) {
                        sb.append(",");
                    }
                    sb.append("\"").append(dataEntry.getKey()).append("\":");
                    
                    Object value = dataEntry.getValue();
                    if (value instanceof String) {
                        sb.append("\"").append(value).append("\"");
                    } else if (value instanceof Number || value instanceof Boolean) {
                        sb.append(value);
                    } else {
                        sb.append("\"").append(value).append("\"");
                    }
                    
                    dataFirst = false;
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
            // 首先解析出layerName
            String layerName = "";
            String layerNameKey = "\"layerName\":\"";
            int layerNameStart = json.indexOf(layerNameKey);
            if (layerNameStart >= 0) {
                layerNameStart += layerNameKey.length();
                int layerNameEnd = json.indexOf("\"", layerNameStart);
                if (layerNameEnd > layerNameStart) {
                    layerName = json.substring(layerNameStart, layerNameEnd);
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
                        java.lang.reflect.Field totalField = DetectionResult.class.getDeclaredField("totalCount");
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
                        java.lang.reflect.Field positiveField = DetectionResult.class.getDeclaredField("positiveCount");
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