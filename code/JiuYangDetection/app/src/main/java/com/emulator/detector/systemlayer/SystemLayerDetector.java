package com.emulator.detector.systemlayer;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.telephony.TelephonyManager;
import android.util.Log;
import com.emulator.detector.util.DetectionLogCollector;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 系统层模拟器检测类
 * 
 * 本类提供17种系统层检测方法，用于检测Android模拟器环境。
 * 基于文献研究实现，包含系统属性、文件、进程、设备ID、网络配置等多个维度的检测。
 * 
 * 检测方法列表：
 * 1. 系统属性检测 (detectByBuildProperties)
 * 2. 文件与路径检测 (detectBySpecificFiles)
 * 3. 进程与服务检测 (detectByProcessAndServices)
 * 4. 设备ID检测 (detectByDeviceIds)
 * 5. 网络配置检测 (detectByNetworkConfiguration)
 * 6. 已安装应用检测 (detectByInstalledApps)
 * 7. OpenGL渲染检测 (detectByOpenGLInfo)
 * 8. Hook框架检测 (detectHookFrameworks)
 * 9. 权限无关检测 (detectWithoutPermission)
 * 10. 系统时间检测 (detectBySystemTime)
 * 11. ADB调试检测 (detectADBDebugging)
 * 12. 系统目录检测 (detectBySystemDirectories)
 * 13. IMSI检测 (detectByIMSI)
 * 14. 电话号码检测 (detectByPhoneNumber)
 * 15. TelephonyManager综合检测 (detectByTelephonyManager)
 * 16. 上下文切换检测 (detectContextSwitch)
 * 17. TB内存缓存检测 (detectTBMemoryCache)(禁用)
 * 18. 未对齐访问检测 (detectUnalignedAccess)
 * 
 * 使用示例：
 * SystemLayerDetector.DetectionResult result = SystemLayerDetector.runAllDetections(context);
 * boolean isEmulator = result.isEmulator();
 * 
 * @author JiuYang
 * @version 1.0.0
 */
public final class SystemLayerDetector {

    private static final String TAG = "SystemLayerDetector";
    private static final String LAYER_NAME = "SystemLayer";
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
    
    /** 模拟器特有应用阈值 */
    public static final int EMULATOR_APP_THRESHOLD = 3;
    
    /** 最小运行时间阈值（毫秒）：1小时 */
    public static final long MIN_UPTIME_THRESHOLD = 3600000L;
    
    /** 模拟器常见IP前缀 */
    public static final String EMULATOR_IP_PREFIX = "10.0.2";
    
    /** 默认TTL值 */
    public static final int DEFAULT_TTL_VALUE = 64;
    
    /** 检测超时时间（毫秒） */
    private static final int DETECTION_TIMEOUT = 5000;
    
    /** Frida默认端口 */
    private static final int FRIDA_DEFAULT_PORT = 27042;
    
    // ==================== 模拟器关键词 ====================
    
    /** 系统属性关键词 */
    private static final String[] EMULATOR_PROPERTY_KEYWORDS = {
        "emulator", "generic", "sdk", "goldfish", "droid4x", 
        "vbox", "virtualbox", "genymotion", "bluestacks", "nox", "qemu"
    };
    
    /** 模拟器特有应用包名 */
    private static final String[] EMULATOR_APP_PACKAGES = {
        "com.bluestacks", "com.bignox.app", "com.genymotion.gmplayer", 
        "com.microvirt.launcher2", "com.android.emu", "com.qemu.hardware",
        "com.noxplayer", "com.kongyun.appstore", "com.mumu.store"
    };
    
    /** OpenGL模拟器关键词 */
    private static final String[] EMULATOR_OPENGL_KEYWORDS = {
        "SwiftShader", "Google", "Mesa", "Android Emulator", "VirtualBox",
        "Gallium", "llvmpipe", "software"
    };
    
    /** 模拟器特有文件路径 */
    private static final String[] EMULATOR_SPECIFIC_FILES = {
        "/dev/socket/qemud",
        "/dev/qemu_pipe",
        "/system/lib/libc_malloc_debug_qemu.so",
        "/sys/qemu_trace",
        "/system/bin/qemu-props",
        "/system/xbin/su",
        "/system/app/Superuser.apk",
        "/data/data/com.android.defcontainer",
        "/data/local/tmp/qemu-props"
    };
    
    /** 默认设备ID值 */
    private static final String[] DEFAULT_DEVICE_IDS = {
        "000000000000000", "00000000000000", "123456789012345",
        "868403000000000", "990000000000000"
    };
    
    /** 默认IMSI值 */
    private static final String[] DEFAULT_IMSI = {
        "310260000000000", "310260000000001", "460000000000000",
        "460001000000000", "000000000000000"
    };
    
    /** 默认电话号码模式（模拟器通常使用0000000000或类似格式） */
    private static final String[] DEFAULT_PHONE_PATTERNS = {
        "0000000000", "00000000000", "11111111111", "1234567890",
        "0123456789", "000000000", "111111111","15555215554"
    };
    
    // ==================== 构造方法 ====================
    
    /**
     * 私有构造方法，防止实例化
     * 本类所有方法都是静态方法，无需实例化
     */
    private SystemLayerDetector() {
        throw new UnsupportedOperationException("This class cannot be instantiated");
    }
    
    // ==================== 检测方法1：系统属性检测 ====================
    
    /**
     * 系统属性检测
     * 
     * 检测原理：根据文献5,9,15,24,25,31，模拟器的系统属性中包含特定关键词。
     * 模拟器在构建时会设置特定的品牌、型号、硬件等属性值。
     * 
     * 检测方式：
     * 使用反射或SystemProperties.get()读取关键系统属性
     * 检查属性值是否包含已知的模拟器关键词
     * 
     * @param context 上下文对象
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectByBuildProperties(Context context) {
        logD("开始执行系统属性检测...");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean hasAnomaly = false;
        
        try {
            // 需要检测的系统属性列表
            String[] propertyNames = {
                "ro.build.model",
                "ro.product.brand",
                "ro.product.device",
                "ro.product.manufacturer",
                "ro.hardware",
                "ro.bootloader",
                "ro.build.fingerprint",
                "ro.build.product",
                "ro.product.name",
                "ro.build.description"
            };
            
            List<String> detectedProperties = new ArrayList<>();
            List<String> propertyValues = new ArrayList<>();
            
            // 读取每个属性并检查关键词
            for (String propertyName : propertyNames) {
                String value = getSystemProperty(propertyName);
                propertyValues.add(propertyName + "=" + (value != null ? value : "null"));
                
                if (value != null && !value.isEmpty()) {
                    logD("检查属性 " + propertyName + ": " + value);
                    
                    // 检查是否包含模拟器关键词
                    if (containsEmulatorKeyword(value)) {
                        logW("检测到模拟器属性特征: " + propertyName + " = " + value);
                        detectedProperties.add(propertyName + "=" + value);
                        hasAnomaly = true;
                    }
                }
            }
            
            dataMap.put("propertyValues", String.join(" | ", propertyValues));
            dataMap.put("detectedProperties", detectedProperties);
            dataMap.put("threshold", "包含模拟器关键词（" + Arrays.toString(EMULATOR_PROPERTY_KEYWORDS) + "）");
            
            logD("系统属性检测完成，检测结果: " + (hasAnomaly ? "阳性" : "阴性"));
            
        } catch (Exception e) {
            logE("系统属性检测发生异常", e);
            dataMap.put("error", e.getMessage());
        }
        
        resultMap.put("result", hasAnomaly);
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    /**
     * 检查值是否包含模拟器关键词
     * 
     * @param value 要检查的属性值
     * @return true表示包含关键词
     */
    private static boolean containsEmulatorKeyword(String value) {
        String lowerValue = value.toLowerCase();
        for (String keyword : EMULATOR_PROPERTY_KEYWORDS) {
            if (lowerValue.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        return false;
    }
    
    /**
     * 获取系统属性值
     * 
     * 使用反射机制读取系统属性，兼容不同Android版本
     * 
     * @param propertyName 属性名称
     * @return 属性值，如果获取失败返回null
     */
    private static String getSystemProperty(String propertyName) {
        try {
            // 尝试使用SystemProperties.get()方法（需要反射）
            Class<?> systemPropertiesClass = Class.forName("android.os.SystemProperties");
            Method getMethod = systemPropertiesClass.getMethod("get", String.class);
            String value = (String) getMethod.invoke(null, propertyName);
            return value;
        } catch (Exception e) {
            // 如果反射失败，尝试从build.prop文件读取
            return readBuildProp(propertyName);
        }
    }
    
    /**
     * 从build.prop文件读取属性值
     * 
     * 作为反射读取的备用方案
     * 
     * @param propertyName 属性名称
     * @return 属性值
     */
    private static String readBuildProp(String propertyName) {
        try {
            File file = new File("/system/build.prop");
            if (!file.exists()) {
                return null;
            }
            
            BufferedReader reader = new BufferedReader(new FileReader(file));
            String line;
            
            while ((line = reader.readLine()) != null) {
                if (line.startsWith(propertyName + "=")) {
                    String value = line.substring(propertyName.length() + 1);
                    reader.close();
                    return value;
                }
            }
            
            reader.close();
            return null;
        } catch (IOException e) {
            Log.w(TAG, "读取build.prop文件失败: " + e.getMessage());
            return null;
        }
    }
    
    // ==================== 检测方法2：文件与路径检测 ====================
    
    /**
     * 文件与路径检测
     * 
     * 检测原理：根据文献3,6,22,25,28，模拟器存在特定文件或目录。
     * 模拟器在系统中会创建特定的文件和目录用于其功能实现。
     * 
     * 检测方式：
     * 检查模拟器特有的文件路径是否存在
     * 读取/proc/tty/drivers检查是否包含"goldfish"
     * 读取/proc/cpuinfo检查CPU信息
     * 
     * @param context 上下文对象
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectBySpecificFiles(Context context) {
        logD("开始执行文件与路径检测...");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean hasAnomaly = false;
        
        try {
            int detectedCount = 0;
            List<String> detectedFiles = new ArrayList<>();
            
            // 检查模拟器特有文件
            for (String filePath : EMULATOR_SPECIFIC_FILES) {
                if (checkFileExists(filePath)) {
                    logW("检测到模拟器特有文件: " + filePath);
                    detectedFiles.add(filePath);
                    detectedCount++;
                }
            }
            
            // 检查/proc/tty/drivers是否包含goldfish
            if (checkProcTtyDriversForGoldfish()) {
                logW("检测到/proc/tty/drivers包含goldfish");
                detectedFiles.add("/proc/tty/drivers");
                detectedCount++;
            }
            
            // 检查/proc/cpuinfo中的CPU信息
            if (checkCpuInfoForEmulator()) {
                logW("检测到/proc/cpuinfo包含模拟器特征");
                detectedFiles.add("/proc/cpuinfo");
                detectedCount++;
            }
            
            // 检查/dev目录下的模拟器设备
            if (checkDevDirectoryForEmulator()) {
                logW("检测到/dev目录存在模拟器设备");
                detectedFiles.add("/dev");
                detectedCount++;
            }
            
            hasAnomaly = detectedCount > 0;
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedFiles", detectedFiles);
            dataMap.put("totalFilesChecked", EMULATOR_SPECIFIC_FILES.length + 3); // 特有文件 + 3个额外检查
            dataMap.put("threshold", "检测到任何模拟器特有文件或特征则判定为阳性");
            
            logD("文件与路径检测完成，发现" + detectedCount + "个模拟器特征文件");
            
        } catch (Exception e) {
            logE("文件与路径检测发生异常", e);
            dataMap.put("error", e.getMessage());
        }
        
        resultMap.put("result", hasAnomaly);
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    /**
     * 检查文件是否存在
     * 
     * @param filePath 文件路径
     * @return true表示文件存在
     */
    private static boolean checkFileExists(String filePath) {
        try {
            File file = new File(filePath);
            return file.exists() && file.canRead();
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查/proc/tty/drivers是否包含goldfish
     * 
     * @return true表示包含goldfish
     */
    private static boolean checkProcTtyDriversForGoldfish() {
        try {
            File file = new File("/proc/tty/drivers");
            if (!file.exists()) {
                return false;
            }
            
            BufferedReader reader = new BufferedReader(new FileReader(file));
            String line;
            
            while ((line = reader.readLine()) != null) {
                if (line.toLowerCase().contains("goldfish")) {
                    reader.close();
                    return true;
                }
            }
            
            reader.close();
            return false;
        } catch (IOException e) {
            return false;
        }
    }
    
    /**
     * 检查/proc/cpuinfo中的CPU信息
     * 
     * @return true表示包含模拟器特征
     */
    private static boolean checkCpuInfoForEmulator() {
        try {
            File file = new File("/proc/cpuinfo");
            if (!file.exists()) {
                return false;
            }
            
            BufferedReader reader = new BufferedReader(new FileReader(file));
            String line;
            String content = "";
            
            while ((line = reader.readLine()) != null) {
                content += line.toLowerCase() + " ";
            }
            
            reader.close();
            
            // 检查是否包含模拟器特征关键词
            return content.contains("goldfish") || 
                   content.contains("qemu") ||
                   content.contains("emulator");
                   
        } catch (IOException e) {
            return false;
        }
    }
    
    /**
     * 检查/dev目录下的模拟器设备
     * 
     * @return true表示检测到模拟器设备
     */
    private static boolean checkDevDirectoryForEmulator() {
        try {
            File devDir = new File("/dev");
            if (!devDir.exists() || !devDir.isDirectory()) {
                return false;
            }
            
            String[] emulatorDevices = {
                "qemu_", "qemud", "socket/qemud", "ttyGSM",
                "ttyS", "console", "fuse"
            };
            
            String[] files = devDir.list();
            if (files == null) {
                return false;
            }
            
            for (String file : files) {
                for (String device : emulatorDevices) {
                    if (file.startsWith(device)) {
                        return true;
                    }
                }
            }
            
            return false;
        } catch (Exception e) {
            return false;
        }
    }
    
    // ==================== 检测方法3：进程与服务检测 ====================
    
    /**
     * 进程与服务检测
     * 
     * 检测原理：根据文献22,25,28，模拟器运行特定进程或服务。
     * 模拟器系统进程和后台服务会暴露其运行环境的本质。
     * 
     * 检测方式：
     * 读取/proc/self/maps检查是否包含libhoudini.so
     * 执行ps命令检查进程列表中的模拟器进程
     * 检查PackageManager中是否有模拟器特有包名
     * 检查运行的服务中是否有模拟器特有服务
     * 
     * @param context 上下文对象
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectByProcessAndServices(Context context) {
        Log.d(TAG, "开始执行进程与服务检测...");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean hasAnomaly = false;
        
        try {
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            
            // 检查libhoudini.so（ARM模拟支持库）
            boolean hasLibHoudini = checkLibHoudini();
            if (hasLibHoudini) {
                Log.w(TAG, "检测到libhoudini.so - ARM模拟支持库");
                detectedItems.add("libhoudini");
                detectedCount++;
            }
            
            // 检查模拟器特有进程
            boolean hasEmulatorProcesses = checkEmulatorProcesses();
            if (hasEmulatorProcesses) {
                Log.w(TAG, "检测到模拟器特有进程");
                detectedItems.add("emulator_processes");
                detectedCount++;
            }
            
            // 检查/proc/self/maps中的模拟器库
            boolean hasEmulatorLibs = checkProcMapsForEmulator();
            if (hasEmulatorLibs) {
                Log.w(TAG, "检测到/proc/self/maps包含模拟器库");
                detectedItems.add("emulator_libs");
                detectedCount++;
            }
            
            hasAnomaly = detectedCount > 0;
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("hasLibHoudini", hasLibHoudini);
            dataMap.put("hasEmulatorProcesses", hasEmulatorProcesses);
            dataMap.put("hasEmulatorLibs", hasEmulatorLibs);
            dataMap.put("threshold", "检测到任何模拟器特有进程或库则判定为阳性");
            
            Log.d(TAG, "进程与服务检测完成，发现" + detectedCount + "个模拟器特征");
            
        } catch (Exception e) {
            Log.e(TAG, "进程与服务检测发生异常: " + e.getMessage(), e);
            dataMap.put("error", e.getMessage());
        }
        
        resultMap.put("result", hasAnomaly);
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    /**
     * 检查libhoudini.so是否存在
     * 
     * libhoudini是Google提供的ARM模拟支持库，仅存在于模拟器中
     * 
     * @return true表示存在
     */
    private static boolean checkLibHoudini() {
        try {
            File libDir = new File("/system/lib/libhoudini.so");
            File lib64Dir = new File("/system/lib64/libhoudini.so");
            
            return libDir.exists() || lib64Dir.exists();
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查模拟器特有进程
     * 
     * @return true表示检测到模拟器进程
     */
    private static boolean checkEmulatorProcesses() {
        try {
            // 模拟器进程关键词
            String[] emulatorProcessNames = {
                "qemu", "emulator", "goldfish", "vbox86", "nox",
                "Genymotion", "BlueStacks", "Droid4X", "Mumu"
            };
            
            // 自身APP包名，用于排除误报
            String selfPackageName = "com.emulator.detector";
            
            // 读取/proc目录下的所有进程
            File procDir = new File("/proc");
            if (!procDir.exists()) {
                return false;
            }
            
            String[] processes = procDir.list();
            if (processes == null) {
                return false;
            }
            
            for (String process : processes) {
                // 检查是否是数字命名的进程目录
                if (process.matches("\\d+")) {
                    String cmdlinePath = "/proc/" + process + "/cmdline";
                    String cmdline = readFileContent(cmdlinePath);
                    
                    if (cmdline != null) {
                        String lowerCmdline = cmdline.toLowerCase();
                        for (String name : emulatorProcessNames) {
                            if (lowerCmdline.contains(name.toLowerCase())) {
                                // 排除自身APP的进程
                                if (!lowerCmdline.contains(selfPackageName.toLowerCase())) {
                                    Log.d(TAG, "发现模拟器进程: " + cmdline);
                                    logD("发现模拟器进程: " + cmdline);
                                    return true;
                                } else {
                                    logD("排除自身APP进程: " + cmdline);
                                }
                            }
                        }
                    }
                }
            }
            
            return false;
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 读取文件内容
     * 
     * @param filePath 文件路径
     * @return 文件内容
     */
    private static String readFileContent(String filePath) {
        try {
            java.io.RandomAccessFile file = new java.io.RandomAccessFile(filePath, "r");
            byte[] buffer = new byte[1024];
            int bytesRead = file.read(buffer);
            file.close();
            
            if (bytesRead > 0) {
                return new String(buffer, 0, bytesRead);
            }
            return "";
        } catch (IOException e) {
            return "";
        }
    }
    
    /**
     * 检查/proc/self/maps中的模拟器库
     * 
     * @return true表示检测到模拟器库
     */
    private static boolean checkProcMapsForEmulator() {
        try {
            File mapsFile = new File("/proc/self/maps");
            if (!mapsFile.exists()) {
                return false;
            }
            
            BufferedReader reader = new BufferedReader(new FileReader(mapsFile));
            String line;
            int emulatorLibCount = 0;
            
            String[] emulatorLibs = {
                "libhoudini", "goldfish", "qemu", "emulator",
                "vbox", "genymotion", "bluestacks"
            };
            
            // 自身APP包名，用于排除误报
            String selfPackageName = "com.emulator.detector";
            
            while ((line = reader.readLine()) != null) {
                for (String lib : emulatorLibs) {
                    if (line.toLowerCase().contains(lib.toLowerCase())) {
                        // 排除自身APP的库
                        if (!line.toLowerCase().contains(selfPackageName.toLowerCase())) {
                            emulatorLibCount++;
                            logD("发现模拟器库: " + lib);
                        } else {
                            logD("排除自身APP库: " + line);
                        }
                    }
                }
            }
            
            reader.close();
            
            // 如果检测到多个模拟器库，则认为是模拟器
            return emulatorLibCount > 2;
            
        } catch (IOException e) {
            return false;
        }
    }
    
    // ==================== 检测方法4：设备ID检测 ====================
    
    /**
     * 设备ID检测
     * 
     * 检测原理：根据文献5,13,25，模拟器的IMEI、IMSI通常为默认值。
     * 真实设备的设备ID具有唯一性和随机性，而模拟器使用默认值。
     * 
     * 检测方式：
     * 通过TelephonyManager获取IMEI和IMSI
     * 检查是否为默认值（000000000000000等）
     * 检查IMEI的TAC（前8位）是否与常见模拟器TAC匹配
     * 检查设备是否有多个IMEI（双卡）
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByDeviceIds(Context context) {
        Log.d(TAG, "开始执行设备ID检测...");
        
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            
            Map<String, Object> dataMap = new HashMap<>();
            boolean hasAnomaly = false;
            List<String> detectedItems = new ArrayList<>();
            
            if (tm == null) {
                Log.w(TAG, "无法获取TelephonyManager，设备ID检测降级处理");
                dataMap.put("error", "无法获取TelephonyManager");
            } else {
                // 检查IMEI
                String deviceId = getDeviceId(tm);
                Log.d(TAG, "设备ID: " + maskDeviceId(deviceId));
                dataMap.put("deviceId", maskDeviceId(deviceId));
                
                if (isDefaultDeviceId(deviceId)) {
                    Log.w(TAG, "检测到默认设备ID: " + maskDeviceId(deviceId));
                    detectedItems.add("default_device_id");
                    hasAnomaly = true;
                }
                
                // 检查IMSI
                String imsi = getSubscriberId(tm);
                Log.d(TAG, "IMSI: " + maskDeviceId(imsi));
                dataMap.put("imsi", maskDeviceId(imsi));
                
                if (isDefaultDeviceId(imsi)) {
                    Log.w(TAG, "检测到默认IMSI: " + maskDeviceId(imsi));
                    detectedItems.add("default_imsi");
                    hasAnomaly = true;
                }
                
                // 检查TAC是否匹配模拟器
                if (isEmulatorTac(deviceId)) {
                    Log.w(TAG, "检测到模拟器TAC: " + (deviceId != null ? deviceId.substring(0, 8) : "null"));
                    detectedItems.add("emulator_tac");
                    hasAnomaly = true;
                }
                
                // 检查是否有多个设备ID（双卡通常只在模拟器）
                if (checkMultipleDeviceIds(tm)) {
                    Log.w(TAG, "检测到多个设备ID，可能是模拟器");
                    detectedItems.add("multiple_device_ids");
                    hasAnomaly = true;
                }
            }
            
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "检测到默认设备ID、默认IMSI、模拟器TAC或多个设备ID");
            
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", hasAnomaly);
            resultMap.put("data", dataMap);
            
            Log.d(TAG, "设备ID检测完成，检测结果: " + (hasAnomaly ? "阳性" : "阴性"));
            return resultMap;
            
        } catch (SecurityException e) {
            Log.w(TAG, "设备ID检测权限被拒绝: " + e.getMessage());
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "权限被拒绝: " + e.getMessage());
            dataMap.put("threshold", "检测到默认设备ID、默认IMSI、模拟器TAC或多个设备ID");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "设备ID检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            dataMap.put("threshold", "检测到默认设备ID、默认IMSI、模拟器TAC或多个设备ID");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 获取设备ID
     * 
     * @param tm TelephonyManager实例
     * @return 设备ID
     */
    private static String getDeviceId(TelephonyManager tm) {
        try {
            // 尝试获取IMEI
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                return tm.getImei();
            } else {
                return tm.getDeviceId();
            }
        } catch (SecurityException e) {
            return null;
        }
    }
    
    /**
     * 获取用户ID（IMSI）
     * 
     * @param tm TelephonyManager实例
     * @return 用户ID
     */
    private static String getSubscriberId(TelephonyManager tm) {
        try {
            return tm.getSubscriberId();
        } catch (SecurityException e) {
            return null;
        }
    }
    
    /**
     * 脱敏设备ID（只显示前3位和后3位）
     * 
     * @param deviceId 原始设备ID
     * @return 脱敏后的设备ID
     */
    private static String maskDeviceId(String deviceId) {
        if (deviceId == null || deviceId.length() < 6) {
            return "null";
        }
        return deviceId.substring(0, 3) + "*****" + deviceId.substring(deviceId.length() - 3);
    }
    
    /**
     * 检查是否为默认设备ID
     * 
     * @param deviceId 设备ID
     * @return true表示是默认ID
     */
    private static boolean isDefaultDeviceId(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            return true;
        }
        
        for (String defaultId : DEFAULT_DEVICE_IDS) {
            if (deviceId.startsWith(defaultId)) {
                return true;
            }
        }
        
        // 检查是否全是0或全是相同数字
        char firstChar = deviceId.charAt(0);
        boolean allSame = true;
        for (char c : deviceId.toCharArray()) {
            if (c != firstChar && c != '0') {
                allSame = false;
                break;
            }
        }
        
        return allSame;
    }
    
    /**
     * 检查TAC是否为模拟器TAC
     * 
     * @param deviceId 设备ID
     * @return true表示是模拟器TAC
     */
    private static boolean isEmulatorTac(String deviceId) {
        if (deviceId == null || deviceId.length() < 8) {
            return false;
        }
        
        String tac = deviceId.substring(0, 8);
        
        // 常见模拟器TAC（仅示例）
        String[] emulatorTacs = {
            "35826001", "35826002", "35165201", "35209901",
            "99000000", "99000001", "99000002"
        };
        
        for (String emulatorTac : emulatorTacs) {
            if (tac.equals(emulatorTac)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查是否有多个设备ID
     * 
     * @param tm TelephonyManager实例
     * @return true表示有多个设备ID
     */
    private static boolean checkMultipleDeviceIds(TelephonyManager tm) {
        try {
            // 检查是否有多个设备ID
            // getDeviceIds()方法在较新的Android版本中不可用，使用替代方案
            String deviceId1 = tm.getDeviceId();
            String deviceId2 = null;
            
            // 尝试获取第二个设备ID（双卡情况）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    deviceId2 = tm.getDeviceId(1);
                } catch (Exception ignored) {
                }
            }
            
            return deviceId1 != null && deviceId2 != null && 
                   !deviceId1.equals(deviceId2);
        } catch (Exception e) {
            return false;
        }
    }
    
    // ==================== 检测方法5：网络配置检测 ====================
    
    /**
     * 网络配置检测
     * 
     * 检测原理：根据文献9,25，模拟器的网络配置与真实设备不同。
     * 模拟器使用虚拟网络接口，其IP地址、MAC地址等与真实设备有差异。
     * 
     * 检测方式：
     * 获取本机IP地址，检查是否为模拟器常见网段（10.0.2.x）
     * 获取网络接口名称，检查是否为eth0（模拟器）而非wlan0/rmnet
     * 获取MAC地址，检查前几个字节是否为虚拟网卡厂商
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByNetworkConfiguration(Context context) {
        Log.d(TAG, "开始执行网络配置检测...");
        
        try {
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            
            // 检查IP地址是否为模拟器网段
            String ipAddress = getLocalIpAddress();
            Log.d(TAG, "本机IP地址: " + ipAddress);
            
            if (isEmulatorIpAddress(ipAddress)) {
                Log.w(TAG, "检测到模拟器IP地址: " + ipAddress);
                detectedItems.add("emulator_ip");
                detectedCount++;
            }
            
            // 检查网络接口名称
            String networkInterface = getNetworkInterfaceName();
            Log.d(TAG, "网络接口: " + networkInterface);
            
            if (isEmulatorNetworkInterface(networkInterface)) {
                Log.w(TAG, "检测到模拟器网络接口: " + networkInterface);
                detectedItems.add("emulator_interface");
                detectedCount++;
            }
            
            // 检查MAC地址
            String macAddress = getMacAddress();
            Log.d(TAG, "MAC地址: " + macAddress);
            
            if (isVirtualMacAddress(macAddress)) {
                Log.w(TAG, "检测到虚拟MAC地址: " + macAddress);
                detectedItems.add("virtual_mac");
                detectedCount++;
            }
            
            // 检查网络类型
            if (isEmulatorNetworkType(context)) {
                Log.w(TAG, "检测到异常网络类型");
                detectedItems.add("emulator_network");
                detectedCount++;
            }
            
            Log.d(TAG, "网络配置检测完成，发现" + detectedCount + "个模拟器特征");
            
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            boolean result = detectedCount > 0;
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("ipAddress", getLocalIpAddress());
            dataMap.put("networkInterface", getNetworkInterfaceName());
            dataMap.put("macAddress", getMacAddress());
            dataMap.put("threshold", "检测到至少1个网络异常特征");
            
            resultMap.put("result", result);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "网络配置检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 获取本机IP地址
     * 
     * @return IP地址字符串
     */
    private static String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                
                if (networkInterface.isLoopback() || !networkInterface.isUp()) {
                    continue;
                }
                
                Enumeration<InetAddress> allAddresses = networkInterface.getInetAddresses();
                while (allAddresses.hasMoreElements()) {
                    InetAddress address = allAddresses.nextElement();
                    
                    if (address instanceof Inet4Address && 
                        address != null && 
                        !address.isLoopbackAddress()) {
                        return address.getHostAddress();
                    }
                }
            }
            
            return null;
        } catch (Exception e) {
            Log.w(TAG, "获取IP地址失败: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * 检查是否为模拟器IP地址
     * 
     * 模拟器IP地址通常为10.0.2.x网段
     * 
     * @param ipAddress IP地址
     * @return true表示是模拟器IP
     */
    private static boolean isEmulatorIpAddress(String ipAddress) {
        if (ipAddress == null || ipAddress.isEmpty()) {
            return false;
        }
        
        return ipAddress.startsWith(EMULATOR_IP_PREFIX + ".");
    }
    
    /**
     * 获取网络接口名称
     * 
     * @return 网络接口名称
     */
    private static String getNetworkInterfaceName() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                
                if (networkInterface.isLoopback() || !networkInterface.isUp()) {
                    continue;
                }
                
                String name = networkInterface.getName();
                
                // 忽略回环接口和虚拟接口
                if (name != null && !name.startsWith("lo") && !name.startsWith("tun")) {
                    return name;
                }
            }
            
            return null;
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 检查是否为模拟器网络接口
     * 
     * @param interfaceName 接口名称
     * @return true表示是模拟器接口
     */
    private static boolean isEmulatorNetworkInterface(String interfaceName) {
        if (interfaceName == null) {
            return false;
        }
        
        // 模拟器通常使用eth0
        // 真实设备通常使用wlan0、rmnet0、ccmni0等
        String lowerInterface = interfaceName.toLowerCase();
        
        return lowerInterface.equals("eth0") || 
               lowerInterface.equals("eth1") ||
               lowerInterface.startsWith("vnic");
    }
    
    /**
     * 获取MAC地址
     * 
     * @return MAC地址字符串
     */
    private static String getMacAddress() {
        try {
            List<NetworkInterface> interfaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            
            for (NetworkInterface networkInterface : interfaces) {
                if (networkInterface.getName().equalsIgnoreCase("wlan0") ||
                    networkInterface.getName().equalsIgnoreCase("eth0")) {
                    
                    byte[] mac = networkInterface.getHardwareAddress();
                    if (mac != null && mac.length == 6) {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < mac.length; i++) {
                            sb.append(String.format("%02X:", mac[i]));
                        }
                        return sb.substring(0, sb.length() - 1);
                    }
                }
            }
            
            return null;
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 检查是否为虚拟MAC地址
     * 
     * @param macAddress MAC地址
     * @return true表示是虚拟MAC
     */
    private static boolean isVirtualMacAddress(String macAddress) {
        if (macAddress == null || macAddress.isEmpty()) {
            return false;
        }
        
        // 常见虚拟网卡MAC地址前缀
        String[] virtualMacPrefixes = {
            "00:05:69", // VMware
            "00:0C:29", // VMware
            "00:50:56", // VMware
            "00:15:5D", // Hyper-V
            "00:1A:11", // Google
            "00:1B:21", // Google
            "08:00:27", // VirtualBox
            "52:54:00", // QEMU/KVM
            "F6:1D:76"  // Genymotion
        };
        
        String prefix = macAddress.substring(0, 8).toUpperCase();
        
        for (String virtualPrefix : virtualMacPrefixes) {
            if (prefix.equals(virtualPrefix)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查是否为模拟器网络类型
     * 
     * @param context 上下文对象
     * @return true表示是模拟器网络
     */
    private static boolean isEmulatorNetworkType(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) 
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
            
            if (cm == null) {
                return false;
            }
            
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            
            if (activeNetwork == null) {
                // 没有网络连接可能是模拟器
                return true;
            }
            
            // 检查网络类型
            int type = activeNetwork.getType();
            
            // 模拟器通常使用WIFI
            // 注意：TYPE_NOT_CONNECTED在Android SDK中不存在
            // 网络未连接的情况已在上面通过activeNetwork == null处理
            return type == ConnectivityManager.TYPE_WIFI;
                   
        } catch (Exception e) {
            return false;
        }
    }
    
    // ==================== 检测方法6：已安装应用检测 ====================
    
    /**
     * 已安装应用检测
     * 
     * 检测原理：根据文献6,20,25，模拟器预装特定应用或缺少真实设备常见应用。
     * 模拟器镜像中包含特定的应用包，这些应用在真实设备上不存在。
     * 
     * 检测方式：
     * 获取所有已安装应用包名
     * 检查是否包含模拟器特有应用
     * 检查是否缺少真实设备常见应用（运营商应用）
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByInstalledApps(Context context) {
        Log.d(TAG, "开始执行已安装应用检测...");
        
        try {
            PackageManager pm = context.getPackageManager();
            
            // 获取所有已安装应用
            List<ApplicationInfo> installedApps = pm.getInstalledApplications(0);
            
            if (installedApps == null || installedApps.isEmpty()) {
                Log.w(TAG, "无法获取已安装应用列表");
                Map<String, Object> resultMap = new HashMap<>();
                Map<String, Object> dataMap = new HashMap<>();
                dataMap.put("error", "无法获取已安装应用列表");
                resultMap.put("result", false);
                resultMap.put("data", dataMap);
                return resultMap;
            }
            
            List<String> emulatorApps = new ArrayList<>();
            
            // 检查每个已安装应用
            for (ApplicationInfo app : installedApps) {
                String packageName = app.packageName;
                
                if (packageName == null) {
                    continue;
                }
                
                // 检查是否匹配模拟器特有应用包名
                for (String emulatorPackage : EMULATOR_APP_PACKAGES) {
                    if (packageName.toLowerCase().contains(emulatorPackage.toLowerCase())) {
                        Log.d(TAG, "检测到模拟器应用: " + packageName);
                        emulatorApps.add(packageName);
                    }
                }
            }
            
            Log.d(TAG, "检测到" + emulatorApps.size() + "个模拟器应用");
            
            // 检查是否缺少真实设备常见应用
            boolean missingCommonApps = isMissingCommonApps(installedApps, pm);
            boolean result = emulatorApps.size() >= EMULATOR_APP_THRESHOLD || missingCommonApps;
            
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            
            dataMap.put("emulatorApps", emulatorApps);
            dataMap.put("emulatorAppCount", emulatorApps.size());
            dataMap.put("threshold", "模拟器应用数量>=3个或缺少常见应用");
            dataMap.put("missingCommonApps", missingCommonApps);
            
            if (emulatorApps.size() >= EMULATOR_APP_THRESHOLD) {
                Log.w(TAG, "检测到" + emulatorApps.size() + "个模拟器应用，超过阈值" + EMULATOR_APP_THRESHOLD);
            } else if (missingCommonApps) {
                Log.w(TAG, "缺少真实设备常见应用");
            } else {
                Log.d(TAG, "已安装应用检测完成，未检测到模拟器特征");
            }
            
            resultMap.put("result", result);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "已安装应用检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查是否缺少真实设备常见应用
     * 
     * 真实设备通常预装运营商应用、Google服务等
     * 
     * @param installedApps 已安装应用列表
     * @param pm PackageManager实例
     * @return true表示缺少常见应用
     */
    private static boolean isMissingCommonApps(List<ApplicationInfo> installedApps, PackageManager pm) {
        // 真实设备常见的应用
        String[] commonApps = {
            // 全球常见的十大应用
            "com.google.android.gsf",        // Google Services Framework
            "com.google.android.gms",        // Google Play Services
            "com.android.vending",           // Google Play Store
            "com.google.android.apps.photos", // Google Photos
            "com.android.chrome",             // Chrome
            "com.facebook.katana",                // Facebook 主应用
            "com.google.android.youtube",          // YouTube
            "com.whatsapp",                        // WhatsApp
            "com.instagram.android",                // Instagram
            "com.zhiliaoapp.musically",             // TikTok (国际版)
            "com.tencent.mm",                       // 微信 WeChat
            "com.facebook.orca",                    // Messenger
            "org.telegram.messenger",                // Telegram
            "com.ss.android.ugc.aweme",              // 抖音 (中国版)
            "com.tencent.mobileqq"                   // QQ
        };
        
        int foundCount = 0;
        
        for (String app : commonApps) {
            try {
                pm.getPackageInfo(app, 0);
                foundCount++;
            } catch (PackageManager.NameNotFoundException e) {
                // 应用不存在
            }
        }
        
        // 如果以上的常见应用少于2个，则可能是模拟器
        return foundCount < 1;
    }
    
    // ==================== 检测方法7：OpenGL渲染检测 ====================
    
    /**
     * OpenGL渲染检测
     * 
     * 检测原理：根据文献25，模拟器的OpenGL渲染器与真实设备不同。
     * 模拟器使用软件渲染或虚拟GPU，其渲染器信息会暴露这一特性。
     * 
     * 检测方式：
     * 获取OpenGL渲染器字符串（GL_RENDERER）
     * 获取OpenGL厂商字符串（GL_VENDOR）
     * 检查字符串是否包含模拟器关键词
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByOpenGLInfo(Context context) {
        Log.d(TAG, "开始执行OpenGL渲染检测...");
        
        // 注意：OpenGL检测需要GLSurfaceView上下文，无法在静态方法中直接完成
        // 实际使用需要在Activity中调用此方法
        
        Log.d(TAG, "OpenGL渲染检测需要Activity上下文，请在UI线程中调用具体实现");
        
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        
        dataMap.put("info", "OpenGL渲染检测需要Activity上下文，请在UI线程中调用具体实现");
        
        resultMap.put("result", false);
        resultMap.put("data", dataMap);
        
        return resultMap;
    }
    
    /**
     * 检查是否为模拟器OpenGL渲染器
     * 
     * @param renderer 渲染器名称
     * @return true表示是模拟器渲染器
     */
    public static boolean isEmulatorOpenGLRenderer(String renderer) {
        if (renderer == null || renderer.isEmpty()) {
            return false;
        }
        
        String lowerRenderer = renderer.toLowerCase();
        
        for (String keyword : EMULATOR_OPENGL_KEYWORDS) {
            if (lowerRenderer.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        
        // 检查是否是已知的软件渲染器
        String[] softwareRenderers = {
            "swiftshader", "llvmpipe", "software", "emulated"
        };
        
        for (String swRenderer : softwareRenderers) {
            if (lowerRenderer.contains(swRenderer)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查是否为模拟器OpenGL厂商
     * 
     * @param vendor 厂商名称
     * @return true表示是模拟器厂商
     */
    public static boolean isEmulatorOpenGLVendor(String vendor) {
        if (vendor == null || vendor.isEmpty()) {
            return false;
        }
        
        String lowerVendor = vendor.toLowerCase();
        
        // 常见模拟器厂商
        String[] emulatorVendors = {
            "google", "android", "emulator", "virtualbox", 
            "vmware", "qemu", "mesa"
        };
        
        for (String emuVendor : emulatorVendors) {
            if (lowerVendor.contains(emuVendor)) {
                return true;
            }
        }
        
        return false;
    }
    
    // ==================== 检测方法8：Hook框架检测 ====================
    
    /**
     * Hook框架检测
     * 
     * 检测原理：根据文献4,28，模拟器中常安装动态分析框架。
     * Xposed、Frida等框架用于应用分析和修改，在模拟器中很常见。
     * 
     * 检测方式：
     * 检查应用程序类加载器中是否包含Xposed相关类
     * 检查/proc/self/maps中是否包含frida相关库
     * 尝试连接Frida默认端口（27042, 27043）
     * 检查系统属性中是否有Xposed相关标记
     * 
     * @param context 上下文对象
     * @return true表示检测到Hook框架，false表示未检测到
     */
    public static Map<String, Object> detectHookFrameworks(Context context) {
        Log.d(TAG, "开始执行Hook框架检测...");
        
        try {
            int detectedCount = 0;
            List<String> detectedFrameworks = new ArrayList<>();
            
            // 检查Xposed框架
            if (checkXposedFramework(context)) {
                Log.w(TAG, "检测到Xposed框架");
                detectedFrameworks.add("Xposed");
                detectedCount++;
            }
            
            // 检查Frida框架
            if (checkFridaFramework()) {
                Log.w(TAG, "检测到Frida框架");
                detectedFrameworks.add("Frida");
                detectedCount++;
            }
            
            // 检查其他Hook框架
            if (checkOtherHookFrameworks()) {
                Log.w(TAG, "检测到其他Hook框架");
                detectedFrameworks.add("Other");
                detectedCount++;
            }
            
            Log.d(TAG, "Hook框架检测完成，发现" + detectedCount + "个Hook框架");
            
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            boolean result = detectedCount > 0;
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedFrameworks", detectedFrameworks);
            dataMap.put("threshold", "检测到至少1个Hook框架");
            
            resultMap.put("result", result);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "Hook框架检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查Xposed框架
     * 
     * @param context 上下文对象
     * @return true表示检测到Xposed
     */
    private static boolean checkXposedFramework(Context context) {
        try {
            // 方法1：检查Xposed相关类是否存在
            String[] xposedClasses = {
                "de.robv.android.xposed.XposedBridge",
                "de.robv.android.xposed.XC_MethodHook",
                "de.robv.android.xposed.callbacks.XC_LoadPackage"
            };
            
            for (String className : xposedClasses) {
                try {
                    Class.forName(className);
                    Log.d(TAG, "找到Xposed类: " + className);
                    return true;
                } catch (ClassNotFoundException e) {
                    // 类不存在，继续检查下一个
                }
            }
            
            // 方法2：检查Xposed安装的应用
            PackageManager pm = context.getPackageManager();
            List<ApplicationInfo> installedApps = pm.getInstalledApplications(0);
            
            if (installedApps != null) {
                for (ApplicationInfo app : installedApps) {
                    String packageName = app.packageName;
                    
                    // Xposed Installer包名
                    if (packageName != null && 
                        (packageName.equals("de.robv.android.xposed.installer") ||
                         packageName.contains("xposed"))) {
                        Log.d(TAG, "找到Xposed安装器: " + packageName);
                        return true;
                    }
                }
            }
            
            // 方法3：检查系统属性
            String xposedProp = getSystemProperty("ro.build.display.id");
            if (xposedProp != null && xposedProp.toLowerCase().contains("xposed")) {
                Log.d(TAG, "找到Xposed系统属性: " + xposedProp);
                return true;
            }
            
            return false;
            
        } catch (Exception e) {
            Log.w(TAG, "检查Xposed框架失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 检查Frida框架
     * 
     * @return true表示检测到Frida
     */
    private static boolean checkFridaFramework() {
        try {
            // 方法1：检查/proc/self/maps中的frida库
            File mapsFile = new File("/proc/self/maps");
            if (mapsFile.exists()) {
                BufferedReader reader = new BufferedReader(new FileReader(mapsFile));
                String line;
                
                while ((line = reader.readLine()) != null) {
                    if (line.toLowerCase().contains("frida") ||
                        line.toLowerCase().contains("gum")) {
                        reader.close();
                        Log.d(TAG, "找到Frida库: " + line);
                        return true;
                    }
                }
                
                reader.close();
            }
            
            // 方法2：检查默认端口
            if (checkFridaPort(FRIDA_DEFAULT_PORT)) {
                Log.d(TAG, "找到Frida默认端口: " + FRIDA_DEFAULT_PORT);
                return true;
            }
            
            // 方法3：检查进程中的frida-server
            if (checkFridaServer()) {
                Log.d(TAG, "找到frida-server进程");
                return true;
            }
            
            return false;
            
        } catch (Exception e) {
            Log.w(TAG, "检查Frida框架失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 检查Frida端口是否开放
     * 
     * @param port 端口号
     * @return true表示端口开放
     */
    private static boolean checkFridaPort(int port) {
        try {
            // 尝试连接端口
            java.net.Socket socket = new java.net.Socket();
            socket.connect(new java.net.InetSocketAddress("127.0.0.1", port), 1000);
            socket.close();
            return true;
        } catch (IOException e) {
            return false;
        }
    }
    
    /**
     * 检查frida-server进程
     * 
     * @return true表示存在frida-server
     */
    private static boolean checkFridaServer() {
        try {
            File file = new File("/data/local/tmp/frida-server");
            return file.exists();
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查其他Hook框架
     * 
     * @return true表示检测到其他Hook框架
     */
    private static boolean checkOtherHookFrameworks() {
        try {
            // 检查常见的Hook框架
            String[] hookFrameworks = {
                "substrate", "cydiasubstrate", "inject",
                "hook", "dynamic", "interceptor"
            };
            
            // 检查/proc/self/maps
            File mapsFile = new File("/proc/self/maps");
            if (mapsFile.exists()) {
                BufferedReader reader = new BufferedReader(new FileReader(mapsFile));
                String line;
                
                while ((line = reader.readLine()) != null) {
                    String lowerLine = line.toLowerCase();
                    for (String framework : hookFrameworks) {
                        if (lowerLine.contains(framework.toLowerCase())) {
                            reader.close();
                            Log.d(TAG, "找到Hook框架: " + line);
                            logD("找到Hook框架: " + line);
                            return true;
                        }
                    }
                }
                
                reader.close();
            }
            
            return false;
            
        } catch (Exception e) {
            return false;
        }
    }
    
    // ==================== 检测方法9：权限无关检测 ====================
    
    /**
     * 权限无关检测
     * 
     * 检测原理：根据文献31，无需权限即可获取的系统属性在模拟器和真实设备上可能不同。
     * 某些系统属性值可以反映设备的构建环境。
     * 
     * 检测方式：
     * 通过反射或无权限方式读取系统属性
     * 检查属性值是否包含测试或开发标记
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectWithoutPermission(Context context) {
        Log.d(TAG, "开始执行权限无关检测...");
        
        try {
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            
            // 需要检查的无权限系统属性
            String[][] properties = {
                {"ro.build.tags", null},         // 构建标签
                {"ro.build.type", null},         // 构建类型
                {"ro.build.user", null},         // 构建用户
                {"ro.build.host", null},         // 构建主机
                {"ro.build.flavor", null},       // 构建版本
                {"ro.build.description", null}   // 构建描述
            };
            
            for (int i = 0; i < properties.length; i++) {
                String propertyName = properties[i][0];
                String value = getSystemProperty(propertyName);
                
                if (value != null && !value.isEmpty()) {
                    Log.d(TAG, "属性 " + propertyName + ": " + value);
                    properties[i][1] = value;
                    
                    // 检查是否为测试或开发标记
                    if (isTestBuildProperty(value)) {
                        Log.w(TAG, "检测到测试构建属性: " + propertyName + " = " + value);
                        detectedItems.add(propertyName);
                        detectedCount++;
                    }
                }
            }
            
            // 检查Build类的信息（无需权限）
            if (isTestBuildInfo()) {
                Log.w(TAG, "检测到测试构建信息");
                detectedItems.add("BuildInfo");
                detectedCount++;
            }
            
            Log.d(TAG, "权限无关检测完成，发现" + detectedCount + "个模拟器特征");
            
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            boolean result = detectedCount > 0;
            
            // 收集属性数据
            Map<String, String> propertyValues = new HashMap<>();
            for (int i = 0; i < properties.length; i++) {
                if (properties[i][1] != null) {
                    propertyValues.put(properties[i][0], properties[i][1]);
                }
            }
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("propertyValues", propertyValues);
            dataMap.put("threshold", "检测到至少1个测试构建属性或信息");
            
            resultMap.put("result", result);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "权限无关检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查属性值是否为测试构建
     * 
     * @param value 属性值
     * @return true表示是测试构建
     */
    private static boolean isTestBuildProperty(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        
        String lowerValue = value.toLowerCase();
        
        // 测试构建标记
        String[] testMarkers = {
            "test-keys", "eng", "debug", "sdk", "userdebug",
            "default", "unknown", "anonymous"
        };
        
        for (String marker : testMarkers) {
            if (lowerValue.contains(marker)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查Build信息是否为测试版本
     * 
     * @return true表示是测试版本
     */
    private static boolean isTestBuildInfo() {
        // 检查Build标签
        String buildTags = Build.TAGS;
        if (buildTags != null && (buildTags.contains("test-keys") || 
                                  buildTags.contains("eng"))) {
            return true;
        }
        
        // 检查Build类型
        String buildType = Build.TYPE;
        if (buildType != null && (buildType.equals("eng") || 
                                  buildType.equals("debug") ||
                                  buildType.equals("userdebug"))) {
            return true;
        }
        
        // 检查Build用户
        String buildUser = Build.USER;
        if (buildUser != null && (buildUser.equals("test-keys") ||
                                  buildUser.equals("eng") ||
                                  buildUser.equals("android-build"))) {
            return true;
        }
        
        return false;
    }
    
    // ==================== 检测方法10：系统时间检测 ====================
    
    /**
     * 系统时间检测
     * 
     * 检测原理：根据文献9,20，模拟器的系统时间可能设置为默认值。
     * 新安装的模拟器或重置后的模拟器时间可能异常。
     * 
     * 检测方式：
     * 获取系统当前时间，检查是否为异常值（1970-01-01）
     * 获取系统运行时间（通过/proc/uptime）
     * 检查运行时间是否过短（如小于1小时）
     * 检查时区是否为默认时区（GMT）
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectBySystemTime(Context context) {
        Log.d(TAG, "开始执行系统时间检测...");
        
        try {
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            
            // 检查系统当前时间
            long systemTime = System.currentTimeMillis();
            Log.d(TAG, "系统时间: " + systemTime + "ms");
            
            // 检查是否为1970年（刚安装或重置）
            if (isEpochTime(systemTime)) {
                Log.w(TAG, "检测到系统时间为Unix纪元时间: " + systemTime);
                logW("检测到系统时间为Unix纪元时间: " + systemTime);
                detectedItems.add("epoch_time");
                detectedCount++;
            }
            
            // 检查系统运行时间
            long uptime = getSystemUptime();
            Log.d(TAG, "系统运行时间: " + uptime + "ms");
            
            if (isShortUptime(uptime)) {
                Log.w(TAG, "检测到系统运行时间过短: " + uptime + "ms");
                logW("检测到系统运行时间过短: " + uptime + "ms");
                detectedItems.add("short_uptime");
                detectedCount++;
            }
            
            // 检查时区
            String timezone = getSystemTimezone();
            Log.d(TAG, "系统时区: " + timezone);
            
            if (isDefaultTimezone(timezone)) {
                Log.w(TAG, "检测到默认时区: " + timezone);
                detectedItems.add("default_timezone");
                detectedCount++;
            }
            
            Log.d(TAG, "系统时间检测完成，发现" + detectedCount + "个模拟器特征");
            
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            boolean result = detectedCount > 0;
            
            // 这些变量已经在方法前面部分定义过了，不需要重新定义
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("systemTime", systemTime);
            dataMap.put("uptime", uptime);
            dataMap.put("timezone", timezone);
            dataMap.put("threshold", "检测到至少1个时间异常特征（接近1970年、运行时间过短、默认时区）");
            
            resultMap.put("result", result);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "系统时间检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查是否为Unix纪元时间
     * 
     * @param time 时间戳（毫秒）
     * @return true表示是纪元时间
     */
    private static boolean isEpochTime(long time) {
        // 1970年1月1日的时间戳是0
        // 我们设定一个阈值，例如 2 天 (2 * 24 * 60 * 60 * 1000 = 172800000ms)
        // 如果时间戳小于这个值，说明系统时间还在1970年初，通常意味着设备时钟重置或未同步
        long threshold = 2L * 24 * 60 * 60 * 1000; 
        return time >= 0 && time < threshold;
    }
    
    /**
     * 获取系统运行时间
     * 
     * @return 运行时间（毫秒）
     */
    private static long getSystemUptime() {
        return SystemClock.elapsedRealtime();
    }
    
    /**
     * 检查运行时间是否过短
     * 
     * @param uptime 运行时间（毫秒）
     * @return true表示运行时间过短
     */
    private static boolean isShortUptime(long uptime) {
        return uptime < MIN_UPTIME_THRESHOLD;
    }
    
    /**
     * 获取系统时区
     * 
     * @return 时区字符串
     */
    private static String getSystemTimezone() {
        try {
            java.util.TimeZone tz = java.util.TimeZone.getDefault();
            return tz.getID();
        } catch (Exception e) {
            return "Unknown";
        }
    }
    
    /**
     * 检查是否为默认时区
     * 
     * @param timezone 时区
     * @return true表示是默认时区
     */
    private static boolean isDefaultTimezone(String timezone) {
        if (timezone == null) {
            return true;
        }
        
        // 默认时区通常是GMT或UTC
        return timezone.equals("GMT") || 
               timezone.equals("UTC") ||
               timezone.equals("Etc/UTC") ||
               timezone.equals("Etc/GMT");
    }
    
    // ==================== 检测方法11：ADB调试检测 ====================
    
    /**
     * ADB调试检测
     * 
     * 检测原理：根据文献28，模拟器通常开启ADB调试。
     * 模拟器用于开发调试，通常默认开启ADB调试。
     * 
     * 检测方式：
     * 检查系统属性ro.debuggable是否为"1"
     * 检查Settings.Global.ADB_ENABLED是否为1
     * 检查是否可以通过Runtime.exec执行adb命令
     * 检查/dev/socket/adbd是否存在
     * 
     * @param context 上下文对象
     * @return true表示ADB调试已开启，false表示未开启
     */
    public static Map<String, Object> detectADBDebugging(Context context) {
        Log.d(TAG, "开始执行ADB调试检测...");
        
        try {
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            
            // 在方法开始处定义所有需要在结果中使用的变量，并设置默认值
            String debuggable = getSystemProperty("ro.debuggable");
            boolean adbEnabled = isAdbEnabled(context);
            boolean canExecuteAdb = canExecuteAdbCommand();
            boolean hasAdbdSocket = checkAdbdSocket();
            boolean usbDebuggingEnabled = isUsbDebuggingEnabled(context);
            
            // 检查ro.debuggable系统属性
            Log.d(TAG, "ro.debuggable: " + debuggable);
            
            if ("1".equals(debuggable)) {
                Log.w(TAG, "检测到ro.debuggable=1");
                detectedItems.add("debuggable");
                detectedCount++;
            }
            
            // 检查ADB_ENABLED设置
            if (adbEnabled) {
                Log.w(TAG, "检测到ADB调试已开启");
                detectedItems.add("adb_enabled");
                detectedCount++;
            }
            
            // 检查是否可以执行adb命令
            if (canExecuteAdb) {
                Log.w(TAG, "可以执行adb命令");
                detectedItems.add("adb_available");
                detectedCount++;
            }
            
            // 检查adbd socket
            if (hasAdbdSocket) {
                Log.w(TAG, "检测到adbd socket");
                detectedItems.add("adbd_socket");
                detectedCount++;
            }
            
            // 检查USB调试状态
            if (usbDebuggingEnabled) {
                Log.w(TAG, "检测到USB调试已开启");
                detectedItems.add("usb_debugging");
                detectedCount++;
            }
            
            Log.d(TAG, "ADB调试检测完成，发现" + detectedCount + "个ADB调试特征");
            
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            boolean result = detectedCount > 0;
            
            // 这些变量已经在方法前面部分定义过了，不需要重新定义
            
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("ro.debuggable", debuggable);
            dataMap.put("adbEnabled", adbEnabled);
            dataMap.put("canExecuteAdb", canExecuteAdb);
            dataMap.put("hasAdbdSocket", hasAdbdSocket);
            dataMap.put("usbDebuggingEnabled", usbDebuggingEnabled);
            dataMap.put("threshold", "检测到至少1个ADB调试特征");
            
            resultMap.put("result", result);
            resultMap.put("data", dataMap);
            
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "ADB调试检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查ADB是否启用
     * 
     * @param context 上下文对象
     * @return true表示已启用
     */
    private static boolean isAdbEnabled(Context context) {
        try {
            android.content.ContentResolver resolver = context.getContentResolver();
            String adbSetting = android.provider.Settings.Global.getString(
                resolver, "adb_enabled");
            
            return "1".equals(adbSetting);
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查是否可以执行adb命令
     * 
     * @return true表示可以执行
     */
    private static boolean canExecuteAdbCommand() {
        try {
            Process process = Runtime.getRuntime().exec("which adb");
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()));
            String line = reader.readLine();
            reader.close();
            process.waitFor();
            
            return line != null && !line.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查adbd socket是否存在
     * 
     * @return true表示存在
     */
    private static boolean checkAdbdSocket() {
        try {
            String[] socketPaths = {
                "/dev/socket/adbd",
                "/data/adb/socket/adbd"
            };
            
            for (String path : socketPaths) {
                File file = new File(path);
                if (file.exists()) {
                    return true;
                }
            }
            
            return false;
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查USB调试是否启用
     * 
     * @param context 上下文对象
     * @return true表示已启用
     */
    private static boolean isUsbDebuggingEnabled(Context context) {
        try {
            android.content.ContentResolver resolver = context.getContentResolver();
            int usbDebugging = android.provider.Settings.Global.getInt(
                resolver, "usb_debugging_enabled", 0);
            return usbDebugging == 1;
        } catch (Exception e) {
            return false;
        }
    }
    
    // ==================== 检测方法12：系统目录检测 ====================
    
    /**
     * 系统目录检测
     * 
     * 检测原理：根据文献25,28，模拟器的系统目录结构与真实设备存在差异。
     * 模拟器的目录结构、大小、权限等与真实设备不同。
     * 
     * 检测方式：
     * 检查/system目录下的文件权限是否异常宽松
     * 检查/data分区大小是否异常（模拟器通常较小）
     * 检查/proc/cpuinfo中的CPU信息是否包含"goldfish"或"qemu"
     * 检查/sys/class/power_supply/目录是否存在
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectBySystemDirectories(Context context) {
        Log.d(TAG, "开始执行系统目录检测...");
        
        try {
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            Map<String, Object> dataMap = new HashMap<>();
            
            // 检查CPU信息
            boolean cpuInfoAnomaly = checkCpuInfoForEmulator();
            dataMap.put("cpuInfoAnomaly", cpuInfoAnomaly);
            if (cpuInfoAnomaly) {
                Log.w(TAG, "检测到CPU信息包含模拟器特征");
                detectedItems.add("emulator_cpu");
                detectedCount++;
            }
            
            // 检查电池目录
            boolean powerSupplyAnomaly = !checkPowerSupplyDirectory();
            dataMap.put("powerSupplyAnomaly", powerSupplyAnomaly);
            if (powerSupplyAnomaly) {
                Log.w(TAG, "检测到电池电源目录不存在");
                detectedItems.add("no_power_supply");
                detectedCount++;
            }
            
            // 检查/data分区大小
            boolean dataPartitionAnomaly = isSmallDataPartition();
            dataMap.put("dataPartitionAnomaly", dataPartitionAnomaly);
            if (dataPartitionAnomaly) {
                Log.w(TAG, "检测到/data分区大小异常");
                detectedItems.add("small_data_partition");
                detectedCount++;
            }
            
            // 检查模拟器特有的目录结构
            boolean directoryStructureAnomaly = checkEmulatorDirectoryStructure();
            dataMap.put("directoryStructureAnomaly", directoryStructureAnomaly);
            if (directoryStructureAnomaly) {
                Log.w(TAG, "检测到模拟器特有目录结构");
                detectedItems.add("emulator_dirs");
                detectedCount++;
            }
            
            boolean hasAnomaly = detectedCount > 0;
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "检测到任何模拟器目录特征");
            
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", hasAnomaly);
            resultMap.put("data", dataMap);
            
            Log.d(TAG, "系统目录检测完成，发现" + detectedCount + "个模拟器特征，结果: " + (hasAnomaly ? "阳性" : "阴性"));
            return resultMap;
            
        } catch (Exception e) {
            Log.e(TAG, "系统目录检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            dataMap.put("threshold", "检测到任何模拟器目录特征");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    // ==================== 检测方法13：IMSI检测 ====================
    
    /**
     * IMSI检测
     * 
     * 检测原理：模拟器的IMSI通常为默认值或固定格式。
     * 真实设备的IMSI具有运营商信息和国家代码的有效组合。
     * 
     * 检测方式：
     * 通过TelephonyManager获取IMSI
     * 检查IMSI是否为默认值
     * 检查IMSI的MCC/MNC是否有效
     * 检查IMSI长度是否为15位
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByIMSI(Context context) {
        Log.d(TAG, "开始执行IMSI检测...");
        
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            
            Map<String, Object> dataMap = new HashMap<>();
            boolean hasAnomaly = false;
            List<String> detectedItems = new ArrayList<>();
            
            if (tm == null) {
                Log.w(TAG, "无法获取TelephonyManager，IMSI检测降级处理");
                dataMap.put("error", "无法获取TelephonyManager");
            } else {
                String imsi = tm.getSubscriberId();
                Log.d(TAG, "IMSI: " + maskDeviceId(imsi));
                dataMap.put("imsi", maskDeviceId(imsi));
                
                if (imsi != null && !imsi.isEmpty()) {
                    if (isDefaultIMSI(imsi)) {
                        Log.w(TAG, "检测到默认IMSI: " + maskDeviceId(imsi));
                        detectedItems.add("default_imsi");
                        hasAnomaly = true;
                    }
                    
                    if (!isValidImsiLength(imsi)) {
                        Log.w(TAG, "IMSI长度异常: " + imsi.length());
                        dataMap.put("imsiLength", imsi.length());
                        detectedItems.add("invalid_imsi_length");
                        hasAnomaly = true;
                    }
                    
                    if (!isValidMccMnc(imsi)) {
                        Log.w(TAG, "IMSI的MCC/MNC无效");
                        detectedItems.add("invalid_mcc_mnc");
                        hasAnomaly = true;
                    }

                    if (!hasAnomaly)
                    {
                        Log.w(TAG,"IMSI不为空: " + maskDeviceId(imsi));
                        detectedItems.add("unknown_imsi");
                        hasAnomaly = true;
                    }
                } else {
                    Log.w(TAG, "IMSI为空");
                    detectedItems.add("empty_imsi");
                    logW("IMSI为空");
                }
            }
            
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "IMSI为未知、为默认值、长度异常或MCC/MNC无效");
            
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", hasAnomaly);
            resultMap.put("data", dataMap);
            
            Log.d(TAG, "IMSI检测完成，检测结果: " + (hasAnomaly ? "阳性" : "阴性"));
            return resultMap;
            
        } catch (SecurityException e) {
            Log.w(TAG, "IMSI检测权限被拒绝: " + e.getMessage());
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "权限被拒绝: " + e.getMessage());
            dataMap.put("threshold", "IMSI为未知、为默认值、长度异常或MCC/MNC无效");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "IMSI检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            dataMap.put("threshold", "IMSI为未知、为默认值、长度异常或MCC/MNC无效");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查是否为默认IMSI
     * 
     * @param imsi IMSI字符串
     * @return true表示是默认IMSI
     */
    private static boolean isDefaultIMSI(String imsi) {
        if (imsi == null || imsi.isEmpty()) {
            return true;
        }
        
        for (String defaultImsi : DEFAULT_IMSI) {
            if (imsi.startsWith(defaultImsi)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查IMSI长度是否有效
     * 
     * @param imsi IMSI字符串
     * @return true表示长度有效
     */
    private static boolean isValidImsiLength(String imsi) {
        return imsi != null && (imsi.length() == 15 || imsi.length() == 14);
    }
    
    /**
     * 检查MCC/MNC是否有效
     * 
     * @param imsi IMSI字符串
     * @return true表示MCC/MNC有效
     */
    private static boolean isValidMccMnc(String imsi) {
        if (imsi == null || imsi.length() < 5) {
            return false;
        }
        
        String mcc = imsi.substring(0, 3);
        String mnc = imsi.substring(3, 5);
        
        try {
            int mccInt = Integer.parseInt(mcc);
            int mncInt = Integer.parseInt(mnc);
            
            return mccInt >= 200 && mccInt <= 999 && mncInt >= 0 && mncInt <= 99;
        } catch (NumberFormatException e) {
            return false;
        }
    }
    
    // ==================== 检测方法14：电话号码检测 ====================
    
    /**
     * 电话号码检测
     * 
     * 检测原理：模拟器的电话号码通常为默认值或固定格式。
     * 真实设备的电话号码具有有效的格式和前缀。
     * 
     * 检测方式：
     * 通过TelephonyManager获取电话号码
     * 检查电话号码是否为默认模式
     * 检查电话号码长度是否合理
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByPhoneNumber(Context context) {
        Log.d(TAG, "开始执行电话号码检测...");
        
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            
            Map<String, Object> dataMap = new HashMap<>();
            boolean hasAnomaly = false;
            List<String> detectedItems = new ArrayList<>();
            
            if (tm == null) {
                Log.w(TAG, "无法获取TelephonyManager，电话号码检测降级处理");
                dataMap.put("error", "无法获取TelephonyManager");
            } else {
                String phoneNumber = tm.getLine1Number();
                Log.d(TAG, "电话号码: " + maskPhoneNumber(phoneNumber));
                dataMap.put("phoneNumber", maskPhoneNumber(phoneNumber));
                
                if (phoneNumber != null && !phoneNumber.isEmpty())
                {
                    Log.w(TAG, "检测到电话号码不为空");
                    if (isDefaultPhoneNumber(phoneNumber)) {
                        Log.w(TAG, "检测到默认电话号码: " + maskPhoneNumber(phoneNumber));
                        detectedItems.add("default_phone_number");
                        hasAnomaly = true;
                    } else {
                        Log.w(TAG, "检测到非默认电话号码，判定为模拟器: " + maskPhoneNumber(phoneNumber));
                        detectedItems.add("non_default_phone_number");
                        hasAnomaly = true;
                    }
                    
                    if (!isValidPhoneNumberLength(phoneNumber)) {
                        Log.w(TAG, "电话号码长度异常: " + phoneNumber.length());
                        dataMap.put("phoneNumberLength", phoneNumber.length());
                        detectedItems.add("invalid_phone_number_length");
                        hasAnomaly = true;
                    }

                    if(!hasAnomaly)
                    {
                        Log.w(TAG,"检测到电话号码为非空字符串：" + phoneNumber);
                        dataMap.put("phoneNumber", phoneNumber);
                        detectedItems.add("unknown_phone_number");
                        hasAnomaly = true;
                    }
                } else {
                    if(phoneNumber == null && phoneNumber.isEmpty())
                    {
                        Log.w(TAG,"电话号码检测为空，判定为真实设备");
                        detectedItems.add("empty_phone_number");
                        logW("电话号码为空");
                    }
                }
            }
            
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "检测电话号码为默认电话号码、长度异常、未知电话号码");
            
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", hasAnomaly);
            resultMap.put("data", dataMap);
            
            Log.d(TAG, "电话号码检测完成，检测结果: " + (hasAnomaly ? "阳性" : "阴性"));
            return resultMap;
            
        } catch (SecurityException e) {
            Log.w(TAG, "电话号码检测权限被拒绝: " + e.getMessage());
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "权限被拒绝: " + e.getMessage());
            dataMap.put("threshold", "检测电话号码为默认电话号码、长度异常、未知电话号码");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "电话号码检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            dataMap.put("threshold", "检测电话号码为默认电话号码、长度异常、未知电话号码");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 脱敏电话号码
     * 
     * @param phoneNumber 原始电话号码
     * @return 脱敏后的电话号码
     */
    private static String maskPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.length() < 7) {
            return "null";
        }
        return phoneNumber.substring(0, 3) + "****" + phoneNumber.substring(phoneNumber.length() - 4);
    }
    
    /**
     * 检查是否为默认电话号码
     * 
     * @param phoneNumber 电话号码字符串
     * @return true表示是默认电话号码
     */
    private static boolean isDefaultPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            return true;
        }
        
        for (String pattern : DEFAULT_PHONE_PATTERNS) {
            if (phoneNumber.equals(pattern)) {
                return true;
            }
        }
        
        if (phoneNumber.matches("^0+$")) {
            return true;
        }
        
        if (phoneNumber.matches("^1+$")) {
            return true;
        }
        
        return false;
    }
    
    /**
     * 检查电话号码长度是否有效
     * 
     * @param phoneNumber 电话号码字符串
     * @return true表示长度有效
     */
    private static boolean isValidPhoneNumberLength(String phoneNumber) {
        if (phoneNumber == null) {
            return false;
        }
        
        int length = phoneNumber.length();
        return length >= 7 && length <= 15;
    }
    
    // ==================== 检测方法18：TelephonyManager综合检测 ====================
    
    /**
     * TelephonyManager综合检测
     * 
     * 检测原理：模拟器的TelephonyManager相关属性通常具有特征性。
     * 通过检查多个TelephonyManager属性来判断是否为模拟器。
     * 
     * 检测方式：
     * 检查网络运营商名称是否为默认
     * 检查网络运营商国家代码
     * 检查设备软件版本号
     * 检查语音邮件号码
     * 检查是否支持语音通话
     * 
     * @param context 上下文对象
     * @return true表示检测到模拟器特征，false表示正常设备
     */
    public static Map<String, Object> detectByTelephonyManager(Context context) {
        Log.d(TAG, "开始执行TelephonyManager检测...");
        
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            
            Map<String, Object> dataMap = new HashMap<>();
            int detectedCount = 0;
            List<String> detectedItems = new ArrayList<>();
            
            if (tm == null) {
                Log.w(TAG, "无法获取TelephonyManager，TelephonyManager检测降级处理");
                dataMap.put("error", "无法获取TelephonyManager");
            } else {
                String networkOperatorName = tm.getNetworkOperatorName();
                Log.d(TAG, "网络运营商名称: " + networkOperatorName);
                dataMap.put("networkOperatorName", networkOperatorName);
                
                if (isDefaultNetworkOperatorName(networkOperatorName)) {
                    Log.w(TAG, "检测到默认网络运营商名称: " + networkOperatorName);
                    detectedItems.add("default_operator");
                    detectedCount++;
                }
                
                String networkCountryIso = tm.getNetworkCountryIso();
                Log.d(TAG, "网络国家代码: " + networkCountryIso);
                dataMap.put("networkCountryIso", networkCountryIso);
                
                if (!isValidCountryCode(networkCountryIso)) {
                    Log.w(TAG, "检测到无效网络国家代码: " + networkCountryIso);
                    detectedItems.add("invalid_country");
                    detectedCount++;
                }
                
                String deviceSoftwareVersion = tm.getDeviceSoftwareVersion();
                Log.d(TAG, "设备软件版本: " + deviceSoftwareVersion);
                dataMap.put("deviceSoftwareVersion", deviceSoftwareVersion);
                
                if (isDefaultSoftwareVersion(deviceSoftwareVersion)) {
                    Log.w(TAG, "检测到默认软件版本: " + deviceSoftwareVersion);
                    detectedItems.add("default_version");
                    detectedCount++;
                }
                
                String voiceMailNumber = tm.getVoiceMailNumber();
                Log.d(TAG, "语音邮件号码: " + maskPhoneNumber(voiceMailNumber));
                dataMap.put("voiceMailNumber", maskPhoneNumber(voiceMailNumber));
                
                if (isDefaultVoiceMailNumber(voiceMailNumber)) {
                    Log.w(TAG, "检测到默认语音邮件号码: " + maskPhoneNumber(voiceMailNumber));
                    detectedItems.add("default_voicemail");
                    detectedCount++;
                }
                
                int phoneType = tm.getPhoneType();
                Log.d(TAG, "电话类型: " + getPhoneTypeName(phoneType));
                dataMap.put("phoneType", getPhoneTypeName(phoneType));
                
                if (phoneType == TelephonyManager.PHONE_TYPE_NONE) {
                    Log.w(TAG, "检测到无电话类型");
                    detectedItems.add("no_phone");
                    detectedCount++;
                }
                
                boolean isVoiceCapable = tm.isVoiceCapable();
                Log.d(TAG, "是否支持语音通话: " + isVoiceCapable);
                dataMap.put("isVoiceCapable", isVoiceCapable);
                
                if (!isVoiceCapable) {
                    Log.w(TAG, "设备不支持语音通话");
                    detectedItems.add("not_voice_capable");
                    detectedCount++;
                }
                
                boolean isSmsCapable = tm.isSmsCapable();
                Log.d(TAG, "是否支持短信: " + isSmsCapable);
                dataMap.put("isSmsCapable", isSmsCapable);
                
                if (!isSmsCapable) {
                    Log.w(TAG, "设备不支持短信");
                    detectedItems.add("not_sms_capable");
                    detectedCount++;
                }
                
                String simOperator = tm.getSimOperator();
                Log.d(TAG, "SIM运营商: " + simOperator);
                dataMap.put("simOperator", simOperator);
                
                if (isDefaultSimOperator(simOperator)) {
                    Log.w(TAG, "检测到默认SIM运营商: " + simOperator);
                    detectedItems.add("default_sim_operator");
                    detectedCount++;
                }
                
                String simOperatorName = tm.getSimOperatorName();
                Log.d(TAG, "SIM运营商名称: " + simOperatorName);
                dataMap.put("simOperatorName", simOperatorName);
                
                if (isDefaultSimOperatorName(simOperatorName)) {
                    Log.w(TAG, "检测到默认SIM运营商名称: " + simOperatorName);
                    detectedItems.add("default_sim_name");
                    detectedCount++;
                }
            }
            
            boolean hasAnomaly = detectedCount > 0;
            dataMap.put("detectedCount", detectedCount);
            dataMap.put("detectedItems", detectedItems);
            dataMap.put("threshold", "检测到任何TelephonyManager模拟器特征");
            
            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("result", hasAnomaly);
            resultMap.put("data", dataMap);
            
            Log.d(TAG, "TelephonyManager检测完成，发现" + detectedCount + "个模拟器特征，结果: " + (hasAnomaly ? "阳性" : "阴性"));
            return resultMap;
            
        } catch (SecurityException e) {
            Log.w(TAG, "TelephonyManager检测权限被拒绝: " + e.getMessage());
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", "权限被拒绝: " + e.getMessage());
            dataMap.put("threshold", "检测到任何TelephonyManager模拟器特征");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        } catch (Exception e) {
            Log.e(TAG, "TelephonyManager检测发生异常: " + e.getMessage(), e);
            Map<String, Object> resultMap = new HashMap<>();
            Map<String, Object> dataMap = new HashMap<>();
            dataMap.put("error", e.getMessage());
            dataMap.put("threshold", "检测到任何TelephonyManager模拟器特征");
            resultMap.put("result", false);
            resultMap.put("data", dataMap);
            return resultMap;
        }
    }
    
    /**
     * 检查是否为默认网络运营商名称
     * 
     * @param operatorName 运营商名称
     * @return true表示是默认名称
     */
    private static boolean isDefaultNetworkOperatorName(String operatorName) {
        if (operatorName == null || operatorName.isEmpty()) {
            return true;
        }
        
        String[] defaultNames = {"Android", "Emulator", "Unknown", ""};
        for (String name : defaultNames) {
            if (operatorName.equalsIgnoreCase(name)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查国家代码是否有效
     * 
     * @param countryCode 国家代码
     * @return true表示有效
     */
    private static boolean isValidCountryCode(String countryCode) {
        if (countryCode == null || countryCode.isEmpty()) {
            return false;
        }
        
        return countryCode.length() == 2 && countryCode.matches("^[a-zA-Z]+$");
    }
    
    /**
     * 检查是否为默认软件版本
     * 
     * @param version 软件版本
     * @return true表示是默认版本
     */
    private static boolean isDefaultSoftwareVersion(String version) {
        return version == null || version.isEmpty() || version.equals("0");
    }
    
    /**
     * 检查是否为默认语音邮件号码
     * 
     * @param voicemail 语音邮件号码
     * @return true表示是默认号码
     */
    private static boolean isDefaultVoiceMailNumber(String voicemail) {
        return voicemail == null || voicemail.isEmpty() || voicemail.equals("0");
    }
    
    /**
     * 获取电话类型名称
     * 
     * @param phoneType 电话类型
     * @return 名称字符串
     */
    private static String getPhoneTypeName(int phoneType) {
        switch (phoneType) {
            case TelephonyManager.PHONE_TYPE_NONE:
                return "NONE";
            case TelephonyManager.PHONE_TYPE_GSM:
                return "GSM";
            case TelephonyManager.PHONE_TYPE_CDMA:
                return "CDMA";
            case TelephonyManager.PHONE_TYPE_SIP:
                return "SIP";
            default:
                return "UNKNOWN";
        }
    }
    
    /**
     * 检查是否为默认SIM运营商
     * 
     * @param simOperator SIM运营商
     * @return true表示是默认运营商
     */
    private static boolean isDefaultSimOperator(String simOperator) {
        if (simOperator == null || simOperator.isEmpty()) {
            return true;
        }
        
        return simOperator.length() < 5 || simOperator.equals("00000");
    }
    
    /**
     * 检查是否为默认SIM运营商名称
     * 
     * @param simOperatorName SIM运营商名称
     * @return true表示是默认名称
     */
    private static boolean isDefaultSimOperatorName(String simOperatorName) {
        if (simOperatorName == null || simOperatorName.isEmpty()) {
            return true;
        }
        
        String[] defaultNames = {"Android", "Emulator", "Unknown", ""};
        for (String name : defaultNames) {
            if (simOperatorName.equalsIgnoreCase(name)) {
                return true;
            }
        }
        
        return false;
    }
    
    /**
     * 检查电池电源目录是否存在
     * 
     * @return true表示存在
     */
    private static boolean checkPowerSupplyDirectory() {
        try {
            File powerSupplyDir = new File("/sys/class/power_supply/");
            return powerSupplyDir.exists() && powerSupplyDir.isDirectory();
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查/data分区是否过小
     * 
     * 模拟器的/data分区通常较小
     * 
     * @return true表示分区过小
     */
    private static boolean isSmallDataPartition() {
        try {
            File dataDir = new File("/data");
            if (!dataDir.exists()) {
                return false;
            }
            
            StatFs statFs = new StatFs(dataDir.getPath());
            long blockSize = statFs.getBlockSize();
            long totalBlocks = statFs.getBlockCount();
            long totalSize = totalBlocks * blockSize;
            
            // 如果/data分区小于2GB，认为是模拟器
            return totalSize < 2L * 1024 * 1024 * 1024;
            
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查模拟器特有的目录结构
     * 
     * @return true表示检测到模拟器目录
     */
    private static boolean checkEmulatorDirectoryStructure() {
        try {
            // 模拟器特有的目录
            String[] emulatorDirs = {
                "/mnt/sdcard/bstfolder",     // BlueStacks
                "/data/data/com.bignox.app", // 夜神模拟器
                "/data/data/com.bluestacks", // BlueStacks
                "/data/data/com.genymotion"  // Genymotion
            };
            
            for (String dir : emulatorDirs) {
                File directory = new File(dir);
                if (directory.exists()) {
                    Log.d(TAG, "找到模拟器目录: " + dir);
                    return true;
                }
            }
            
            return false;
            
        } catch (Exception e) {
            return false;
        }
    }

    // ==================== 检测方法16：上下文切换检测 ====================
    
    /**
     * 上下文切换检测
     * 
     * 检测原理：基于线程竞态条件的上下文切换效率差异
     * 模拟器由于虚拟化开销，上下文切换效率与真实设备存在差异
     * 通过创建两个线程并发操作共享变量，观察竞态条件发生频率
     * 
     * 检测方式：
     * 创建两个线程，每个线程循环执行：增加共享变量值 -> 延迟 -> 减少共享变量值
     * 监控共享变量是否会达到2（两个线程同时执行增加操作的结果）
     * 如果在超时时间内达到2，则认为不是模拟器；否则认为是模拟器
     * 
     * @param context 上下文对象
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectContextSwitch(Context context) {
        Log.d(TAG, "开始执行上下文切换检测...");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean isEmulator = true;
        
        try {
            final java.util.concurrent.atomic.AtomicInteger lock = new java.util.concurrent.atomic.AtomicInteger(0);
            final boolean[] stopFlag = {false};
            final long startTime = System.currentTimeMillis();
            final long timeout = 3000; // 3秒超时
            
            // 创建并启动两个线程
            Thread thread1 = new Thread(() -> {
                while (!stopFlag[0]) {
                    int current = lock.incrementAndGet();
                    // 模拟NOP指令延迟
                    try {
                        Thread.sleep(1);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    lock.decrementAndGet();
                }
            });
            
            Thread thread2 = new Thread(() -> {
                while (!stopFlag[0]) {
                    int current = lock.incrementAndGet();
                    // 模拟NOP指令延迟
                    try {
                        Thread.sleep(1);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    lock.decrementAndGet();
                }
            });
            
            thread1.start();
            thread2.start();
            
            // 监控lock值是否达到2
            while (System.currentTimeMillis() - startTime < timeout) {
                if (lock.get() >= 2) {
                    isEmulator = false;
                    break;
                }
                // 短暂休眠，避免CPU占用过高
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            
            // 停止线程
            stopFlag[0] = true;
            thread1.interrupt();
            thread2.interrupt();
            
            try {
                thread1.join(500);
                thread2.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            
            long elapsedTime = System.currentTimeMillis() - startTime;
            
            dataMap.put("elapsedTime", elapsedTime);
            dataMap.put("finalLockValue", lock.get());
            dataMap.put("timeout", timeout);
            dataMap.put("threshold", "如果lock值达到2，则认为不是模拟器；否则认为是模拟器");
            
            Log.d(TAG, "上下文切换检测完成，耗时: " + elapsedTime + "ms, 最终lock值: " + lock.get() + ", 结果: " + (isEmulator ? "阳性" : "阴性"));
            
        } catch (Exception e) {
            Log.e(TAG, "上下文切换检测发生异常: " + e.getMessage(), e);
            dataMap.put("error", e.getMessage());
        }
        
        resultMap.put("result", isEmulator);
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    // ==================== 检测方法17：TB内存缓存检测 ====================

    /**
     * TB内存缓存检测
     * 
     * 检测原理：基于内存缓存行为的差异
     * 模拟器由于虚拟化开销，缓存行为与真实设备存在差异
     * 通过测量不同执行路径的时间差异，观察缓存行为模式
     * 
     * 检测方式：
     * 创建多个不同的函数，模拟不同的指令序列
     * 交替执行这些函数，模拟指令修改
     * 测量执行时间，观察缓存行为差异
     * 比较执行时间的差异，判断是否为模拟器
     * 
     * @param context 上下文对象
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectTBMemoryCache(Context context) {
        Log.d(TAG, "开始执行TB内存缓存检测...");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean isEmulator = true;
        
        try {
            final int iterations = 1000;
            final long[] selfTimes = new long[2];
            final long[] fixTimes = new long[2];
            
            // 模拟NOP指令的函数
            Runnable nopFunction = () -> {
                // 模拟NOP指令序列
                for (int i = 0; i < 100; i++) {
                    // 空操作，模拟NOP
                }
            };
            
            // 模拟其他指令的函数
            Runnable otherFunction = () -> {
                // 模拟其他指令序列
                int sum = 0;
                for (int i = 0; i < 100; i++) {
                    sum += i;
                }
            };

            // 交替执行不同函数，模拟指令修改
            // 第一次执行self类似操作
            {
                long startTime = System.nanoTime();
                for (int i = 0; i < 1; i++) {
                    for (int j = 0; j < iterations; j++) {
                        if (j % 2 == 0) {
                            nopFunction.run();
                        } else {
                            otherFunction.run();
                        }
                    }
                }
                selfTimes[0] = System.nanoTime() - startTime;
            }

            // 执行fix类似操作（纯计算）
            {
                long startTime = System.nanoTime();
                for (int i = 0; i < 1; i++) {
                    int sum = 0;
                    for (int j = 0; j < iterations * 100; j++) {
                        sum += j;
                    }
                }
                fixTimes[0] = System.nanoTime() - startTime;
            }

            // 再次执行fix操作
            {
                long startTime = System.nanoTime();
                for (int i = 0; i < 1; i++) {
                    int sum = 0;
                    for (int j = 0; j < iterations * 100; j++) {
                        sum += j;
                    }
                }
                fixTimes[1] = System.nanoTime() - startTime;
            }

            // 第二次执行self类似操作
            {
                long startTime = System.nanoTime();
                for (int i = 0; i < 1; i++) {
                    for (int j = 0; j < iterations; j++) {
                        if (j % 2 == 0) {
                            nopFunction.run();
                        } else {
                            otherFunction.run();
                        }
                    }
                }
                selfTimes[1] = System.nanoTime() - startTime;
            }

            // 计算时间差异
            long selfDiff = Math.abs(selfTimes[1] - selfTimes[0]);
            long fixDiff = Math.abs(fixTimes[1] - fixTimes[0]);
            
            // 计算差异比率
            double ratio = 0;
            if (fixDiff > 0) {
                ratio = (double) selfDiff / fixDiff;
            }
            
            // 判断是否为模拟器
            // 模拟器的缓存行为差异较小，真实设备的差异较大
            // 阈值根据实验调整
            isEmulator = ratio < 1.5;
            
            // 记录数据
            dataMap.put("selfTime1", selfTimes[0]);
            dataMap.put("selfTime2", selfTimes[1]);
            dataMap.put("fixTime1", fixTimes[0]);
            dataMap.put("fixTime2", fixTimes[1]);
            dataMap.put("selfDiff", selfDiff);
            dataMap.put("fixDiff", fixDiff);
            dataMap.put("ratio", ratio);
            dataMap.put("iterations", iterations);
            dataMap.put("threshold", "如果ratio < 1.5，则认为是模拟器；否则认为不是模拟器");
            
            Log.d(TAG, "TB内存缓存检测完成，self时间: " + selfTimes[0] + "ns / " + selfTimes[1] + "ns, " +
                  "fix时间: " + fixTimes[0] + "ns / " + fixTimes[1] + "ns, " +
                  "差异比率: " + ratio + ", 结果: " + (isEmulator ? "阳性" : "阴性"));
            
        } catch (Exception e) {
            Log.e(TAG, "TB内存缓存检测发生异常: " + e.getMessage(), e);
            dataMap.put("error", e.getMessage());
        }
        
        resultMap.put("result", isEmulator);
        resultMap.put("data", dataMap);
        return resultMap;
    }

    // ==================== 检测方法18：未对齐访问检测 ====================
    
    /**
     * 未对齐访问检测
     * 
     * 检测原理：基于未对齐内存访问的处理差异
     * 真实设备的CPU对未对齐内存访问有硬件支持，处理效率高
     * 模拟器由于虚拟化开销，未对齐访问的处理效率较低
     * 通过测量不同内存访问模式的性能差异来判断是否为模拟器
     * 
     * 检测方式：
     * 创建大的字节数组，模拟内存空间
     * 分别从对齐和未对齐的位置读取/写入数据
     * 测量两种访问模式的执行时间
     * 比较执行时间的差异，判断是否为模拟器
     * 
     * @param context 上下文对象
     * @return 包含检测结果和数据的Map
     */
    public static Map<String, Object> detectUnalignedAccess(Context context) {
        Log.d(TAG, "开始执行未对齐访问检测...");
        Map<String, Object> resultMap = new HashMap<>();
        Map<String, Object> dataMap = new HashMap<>();
        boolean isEmulator = true;
        
        try {
            final int arraySize = 1024 * 1024; // 1MB数组
            final int iterations = 100000;
            final byte[] buffer = new byte[arraySize];
            
            // 初始化数组
            for (int i = 0; i < arraySize; i++) {
                buffer[i] = (byte) (i % 256);
            }
            
            // 测量对齐访问时间
            long alignedTime = measureAlignedAccess(buffer, iterations);
            
            // 测量未对齐访问时间
            long unalignedTime = measureUnalignedAccess(buffer, iterations);
            
            // 计算时间比率
            double ratio = 0;
            if (alignedTime > 0) {
                ratio = (double) unalignedTime / alignedTime;
            }
            
            // 判断是否为模拟器
            // 模拟器的未对齐访问开销更大，比率更高
            // 阈值根据实验调整
            isEmulator = ratio > 2.0;
            
            // 记录数据
            dataMap.put("alignedTime", alignedTime);
            dataMap.put("unalignedTime", unalignedTime);
            dataMap.put("ratio", ratio);
            dataMap.put("iterations", iterations);
            dataMap.put("arraySize", arraySize);
            dataMap.put("threshold", "如果ratio > 2.0，则认为是模拟器；否则认为不是模拟器");
            
            Log.d(TAG, "未对齐访问检测完成，对齐时间: " + alignedTime + "ns, " +
                  "未对齐时间: " + unalignedTime + "ns, " +
                  "时间比率: " + ratio + ", 结果: " + (isEmulator ? "阳性" : "阴性"));
            
        } catch (Exception e) {
            Log.e(TAG, "未对齐访问检测发生异常: " + e.getMessage(), e);
            dataMap.put("error", e.getMessage());
        }
        
        resultMap.put("result", isEmulator);
        resultMap.put("data", dataMap);
        return resultMap;
    }
    
    /**
     * 测量对齐内存访问时间
     * 
     * @param buffer 数据缓冲区
     * @param iterations 迭代次数
     * @return 执行时间（纳秒）
     */
    private static long measureAlignedAccess(byte[] buffer, int iterations) {
        long startTime = System.nanoTime();
        int sum = 0;
        
        // 从对齐位置访问（4字节对齐）
        for (int i = 0; i < iterations; i++) {
            int index = (i * 4) % (buffer.length - 4);
            // 读取4个连续字节，模拟对齐访问
            sum += buffer[index] + buffer[index + 1] + buffer[index + 2] + buffer[index + 3];
        }
        
        return System.nanoTime() - startTime;
    }
    
    /**
     * 测量未对齐内存访问时间
     * 
     * @param buffer 数据缓冲区
     * @param iterations 迭代次数
     * @return 执行时间（纳秒）
     */
    private static long measureUnalignedAccess(byte[] buffer, int iterations) {
        long startTime = System.nanoTime();
        int sum = 0;
        
        // 从未对齐位置访问（偏移1字节）
        for (int i = 0; i < iterations; i++) {
            int index = (i * 4 + 1) % (buffer.length - 4);
            // 读取4个连续字节，模拟未对齐访问
            sum += buffer[index] + buffer[index + 1] + buffer[index + 2] + buffer[index + 3];
        }
        
        return System.nanoTime() - startTime;
    }
    
    // ==================== 辅助方法 ====================
    
    /**
     * 运行所有检测方法
     * 
     * 执行所有12种系统层检测方法，返回综合检测结果
     * 
     * @param context 上下文对象
     * @return DetectionResult 包含所有检测结果的对象
     */
    public static DetectionResult runAllDetections(Context context) {
        Log.i(TAG, "========== 开始执行所有系统层检测 ==========");
        
        DetectionResult result = new DetectionResult();
        
        try {
            // 1. 系统属性检测
            addDetectionResult(result, "系统属性检测", 
                detectByBuildProperties(context));
            
            // 2. 文件与路径检测
            addDetectionResult(result, "文件与路径检测", 
                detectBySpecificFiles(context));
            
            // 3. 进程与服务检测
            addDetectionResult(result, "进程与服务检测", 
                detectByProcessAndServices(context));
            
            // 4. 设备ID检测（需要权限）
            addDetectionResultWithPermissionForMap(result, "设备ID检测", 
                () -> detectByDeviceIds(context));
            
            // 5. 网络配置检测
            addDetectionResult(result, "网络配置检测", 
                detectByNetworkConfiguration(context));
            
            // 6. 已安装应用检测
            addDetectionResult(result, "已安装应用检测", 
                detectByInstalledApps(context));
            
            // 7. OpenGL渲染检测
            addDetectionResult(result, "OpenGL渲染检测", 
                detectByOpenGLInfo(context));
            
            // 8. Hook框架检测
            addDetectionResult(result, "Hook框架检测", 
                detectHookFrameworks(context));
            
            // 9. 权限无关检测
            addDetectionResult(result, "权限无关检测", 
                detectWithoutPermission(context));
            
            // 10. 系统时间检测
            addDetectionResult(result, "系统时间检测", 
                detectBySystemTime(context));
            
            // 11. ADB调试检测
            addDetectionResult(result, "ADB调试检测", 
                detectADBDebugging(context));
            
            // 12. 系统目录检测
            addDetectionResult(result, "系统目录检测", 
                detectBySystemDirectories(context));
            
            // 13. 上下文切换检测
            addDetectionResult(result, "上下文切换检测", 
                detectContextSwitch(context));
            
            // 14. TB内存缓存检测（已禁用）
            // addDetectionResult(result, "TB内存缓存检测", 
            //     detectTBMemoryCache(context));
            
            // 15. 未对齐访问检测
            addDetectionResult(result, "未对齐访问检测", 
                detectUnalignedAccess(context));
            
            // 16. IMSI检测
            addDetectionResultWithPermissionForMap(result, "IMSI检测", 
                () -> detectByIMSI(context));
            
            // 17. 电话号码检测
            addDetectionResultWithPermissionForMap(result, "电话号码检测", 
                () -> detectByPhoneNumber(context));
            
            // 18. TelephonyManager综合检测
            addDetectionResultWithPermissionForMap(result, "TelephonyManager综合检测", 
                () -> detectByTelephonyManager(context));
            
        } catch (Exception e) {
            Log.e(TAG, "执行检测时发生异常: " + e.getMessage(), e);
        }
        
        Log.i(TAG, "========== 检测完成 ==========");
        Log.i(TAG, result.toString());
        
        return result;
    }
    
    /**
     * 快速检测
     * 
     * 执行最关键的几个检测方法，快速判断是否为模拟器
     * 适合在应用启动时进行初步检测
     * 
     * @param context 上下文对象
     * @return DetectionResult 包含快速检测结果的对象
     */
    public static DetectionResult quickDetect(Context context) {
        Log.i(TAG, "========== 开始快速检测 ==========");
        
        DetectionResult result = new DetectionResult();
        
        try {
            // 快速检测核心指标
            addDetectionResult(result, "快速检测-系统属性", 
                detectByBuildProperties(context));
            
            addDetectionResult(result, "快速检测-文件检测", 
                detectBySpecificFiles(context));
            
            addDetectionResult(result, "快速检测-进程检测", 
                detectByProcessAndServices(context));
            
            addDetectionResult(result, "快速检测-权限无关", 
                detectWithoutPermission(context));
            
        } catch (Exception e) {
            Log.e(TAG, "执行快速检测时发生异常: " + e.getMessage(), e);
        }
        
        Log.i(TAG, "========== 快速检测完成 ==========");
        Log.i(TAG, result.toString());
        
        return result;
    }
    
    /**
     * 添加检测结果
     * 
     * @param result 检测结果对象
     * @param name 检测项名称
     * @param isPositive 是否为阳性（检测到模拟器特征）
     */
    public static void addDetectionResult(DetectionResult result, String name, boolean isPositive) {
        result.addDetection(name, isPositive);
        Log.d(TAG, name + ": " + (isPositive ? "阳性" : "阴性"));
    }
    
    /**
     * 添加检测结果（处理Map返回类型）
     * 
     * @param result 检测结果对象
     * @param name 检测项名称
     * @param detectionResult 包含检测结果和数据的Map
     */
    public static void addDetectionResult(DetectionResult result, String name, Map<String, Object> detectionResult) {
        boolean isPositive = false;
        Map<String, Object> data = null;
        
        if (detectionResult != null) {
            isPositive = (Boolean) detectionResult.getOrDefault("result", false);
            data = (Map<String, Object>) detectionResult.getOrDefault("data", null);
        }
        
        result.addDetection(name, isPositive, data);
        Log.d(TAG, name + ": " + (isPositive ? "阳性" : "阴性"));
    }
    
    /**
     * 添加检测结果（带权限处理）
     * 
     * @param result 检测结果对象
     * @param name 检测项名称
     * @param detector 检测器
     */
    private static void addDetectionResultWithPermission(DetectionResult result, String name, 
                                                          java.util.concurrent.Callable<Boolean> detector) {
        try {
            boolean isPositive = detector.call();
            addDetectionResult(result, name, isPositive);
        } catch (Exception e) {
            Log.w(TAG, name + "权限被拒绝或执行失败: " + e.getMessage());
        }
    }
    
    /**
     * 添加检测结果（带权限处理，处理Map返回类型）
     * 
     * @param result 检测结果对象
     * @param name 检测项名称
     * @param detector 检测器
     */
    private static void addDetectionResultWithPermissionForMap(DetectionResult result, String name, 
                                                          java.util.concurrent.Callable<Map<String, Object>> detector) {
        try {
            Map<String, Object> detectionResult = detector.call();
            addDetectionResult(result, name, detectionResult);
        } catch (Exception e) {
            Log.w(TAG, name + "权限被拒绝或执行失败: " + e.getMessage());
        }
    }
    
    // ==================== 检测结果内部类 ====================
    
    /**
     * 检测结果类
     * 
     * 用于封装系统层检测的结果，提供详细的检测信息统计和判断方法
     * 
     * 字段说明：
     * - layerName: 检测层名称
     * - detectionMap: 检测项映射表
     * - totalCount: 检测总数
     * - positiveCount: 阳性数
     */
    public static final class DetectionResult {
        
        /** 检测层名称 */
        private String layerName = "系统层";
        
        /** 检测项映射：检测名称 -> 检测结果 */
        private java.util.Map<String, Boolean> detectionMap;
        
        /** 检测数据映射：检测名称 -> 检测数据 */
        private java.util.Map<String, java.util.Map<String, Object>> detectionData;
        
        /** 检测总数 */
        private int totalCount;
        
        /** 阳性数（检测到模拟器特征的次数） */
        private int positiveCount;
        
        /**
         * 构造方法
         * 初始化检测结果对象
         */
        public DetectionResult() {
            this.detectionMap = new java.util.HashMap<>();
            this.detectionData = new java.util.HashMap<>();
        }
        
        /**
         * 添加检测结果
         * 
         * @param name 检测项名称
         * @param isPositive 是否为阳性（检测到模拟器特征）
         */
        public void addDetection(String name, boolean isPositive) {
            detectionMap.put(name, isPositive);
            totalCount++;
            if (isPositive) {
                positiveCount++;
            }
            Log.d(TAG, "检测项: " + name + " = " + (isPositive ? "阳性" : "阴性"));
        }
        
        /**
         * 添加检测结果和数据
         * 
         * @param name 检测项名称
         * @param isPositive 是否为阳性（检测到模拟器特征）
         * @param data 检测数据
         */
        public void addDetection(String name, boolean isPositive, java.util.Map<String, Object> data) {
            addDetection(name, isPositive);
            if (data != null && !data.isEmpty()) {
                detectionData.put(name, new java.util.HashMap<>(data));
            }
        }
        
        /**
         * 添加检测数据
         * 
         * @param name 检测项名称
         * @param data 检测数据
         */
        public void addDetectionData(String name, java.util.Map<String, Object> data) {
            if (data != null && !data.isEmpty()) {
                detectionData.put(name, new java.util.HashMap<>(data));
            }
        }
        
        /**
         * 获取检测数据
         * 
         * @param name 检测项名称
         * @return 检测数据，如果不存在返回null
         */
        public java.util.Map<String, Object> getDetectionData(String name) {
            return detectionData.get(name);
        }
        
        /**
         * 获取所有检测数据
         * 
         * @return 所有检测数据的拷贝
         */
        public java.util.Map<String, java.util.Map<String, Object>> getAllDetectionData() {
            return new java.util.HashMap<>(detectionData);
        }
        
        /**
         * 判断是否为模拟器
         * 
         * <p>判断逻辑：有任一检测阳性即判定为模拟器。</p>
         * 
         * @return true表示检测到模拟器
         */
        public boolean isEmulator() {
            return positiveCount >= 5;
        }
        
        /**
         * 获取检测总数
         * 
         * @return 检测总数
         */
        public int getTotalCount() {
            return totalCount;
        }
        
        /**
         * 获取阳性数
         * 
         * @return 阳性数
         */
        public int getPositiveCount() {
            return positiveCount;
        }
        
        /**
         * 获取检测项映射
         * 
         * @return 检测项映射
         */
        public java.util.Map<String, Boolean> getDetectionMap() {
            return new java.util.HashMap<>(detectionMap);
        }
        
        /**
         * 获取检测层名称
         * 
         * @return 检测层名称
         */
        public String getLayerName() {
            return layerName;
        }
        
        /**
         * 获取检测阳性率
         * 
         * @return 阳性率
         */
        public float getPositiveRate() {
            if (totalCount == 0) {
                return 0.0f;
            }
            return (float) positiveCount / totalCount;
        }
        
        /**
         * 获取检测率（与getPositiveRate相同，为兼容其他类使用）
         * 
         * @return 阳性率
         */
        public float getDetectionRate() {
            return getPositiveRate();
        }
        
        /**
         * 获取检测结果摘要
         * 
         * @return 摘要字符串
         */
        public String getSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("阳性").append(positiveCount).append("/").append(totalCount);
            sb.append(" (").append(String.format("%.1f%%", getPositiveRate() * 100)).append(")");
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
            sb.append("\"positiveRate\":").append(getPositiveRate()).append(",");
            sb.append("\"isEmulator\":").append(isEmulator()).append(",");
            sb.append("\"detections\":{");
            
            boolean first = true;
            for (java.util.Map.Entry<String, Boolean> entry : detectionMap.entrySet()) {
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
            for (java.util.Map.Entry<String, java.util.Map<String, Object>> entry : detectionData.entrySet()) {
                if (!first) {
                    sb.append(",");
                }
                sb.append("\"").append(entry.getKey()).append("\":{");
                
                boolean dataFirst = true;
                for (java.util.Map.Entry<String, Object> dataEntry : entry.getValue().entrySet()) {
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
            DetectionResult result = new DetectionResult();
            
            try {
                // 简单解析JSON（不使用第三方库）
                // 解析 layerName
                String layerNameKey = "\"layerName\":\"";
                int layerNameStart = json.indexOf(layerNameKey);
                if (layerNameStart >= 0) {
                    layerNameStart += layerNameKey.length();
                    int layerNameEnd = json.indexOf("\"", layerNameStart);
                    if (layerNameEnd > layerNameStart) {
                        result.layerName = json.substring(layerNameStart, layerNameEnd);
                    }
                }
                
                // 解析 totalCount
                String totalCountKey = "\"totalCount\":";
                int totalCountStart = json.indexOf(totalCountKey);
                if (totalCountStart >= 0) {
                    totalCountStart += totalCountKey.length();
                    int totalCountEnd = json.indexOf(",", totalCountStart);
                    if (totalCountEnd > totalCountStart) {
                        result.totalCount = Integer.parseInt(json.substring(totalCountStart, totalCountEnd).trim());
                    }
                }
                
                // 解析 positiveCount
                String positiveCountKey = "\"positiveCount\":";
                int positiveCountStart = json.indexOf(positiveCountKey);
                if (positiveCountStart >= 0) {
                    positiveCountStart += positiveCountKey.length();
                    int positiveCountEnd = json.indexOf(",", positiveCountStart);
                    if (positiveCountEnd > positiveCountStart) {
                        result.positiveCount = Integer.parseInt(json.substring(positiveCountStart, positiveCountEnd).trim());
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
                            
                            result.detectionMap.put(key, value);
                            
                            pos = detectionsJson.indexOf(",", valueStart);
                            if (pos < 0) break;
                            pos++;
                        }
                    }
                }
                
            } catch (Exception e) {
                Log.e(TAG, "解析JSON失败: " + e.getMessage());
            }
            
            return result;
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
            sb.append("║              系统层模拟器检测结果                         ║\n");
            sb.append("╠════════════════════════════════════════════════════════════╣\n");
            sb.append(String.format("║ 检测层: %-46s ║\n", layerName));
            sb.append(String.format("║ 检测总数: %-43d ║\n", totalCount));
            sb.append(String.format("║ 阳性数: %-45d ║\n", positiveCount));
            sb.append(String.format("║ 阳性率: %-45.2f%% ║\n", getPositiveRate() * 100));
            sb.append(String.format("║ 判定结果: %-43s ║\n", isEmulator() ? "模拟器" : "真实设备"));
            sb.append("╠════════════════════════════════════════════════════════════╣\n");
            sb.append("║ 检测详情:                                                ║\n");
            
            for (java.util.Map.Entry<String, Boolean> entry : detectionMap.entrySet()) {
                String name = entry.getKey();
                boolean result = entry.getValue();
                String status = result ? "阳性" : "阴性";
                sb.append(String.format("║   %-20s : %-28s ║\n", name, status));
            }
            
            sb.append("╚════════════════════════════════════════════════════════════╝");
            
            return sb.toString();
        }
    }
}