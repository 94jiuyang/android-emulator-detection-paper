package com.emulator.detector.applayer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.CallLog;
import android.provider.MediaStore;
import android.util.Log;
import com.emulator.detector.util.DetectionLogCollector;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 快速时序痕迹检测器
 * 
 * <p>该类通过分析两个维度的时序数据来检测Android设备是否为仿真环境：</p>
 * <ul>
 *   <li>应用安装时间分布 - 检测安装时间是否过度集中或存在逻辑错误</li>
 *   <li>设备运行时间与数据量关系 - 检测数据量与运行时长是否匹配</li>
 * </ul>
 * 
 * <h2>检测原理：</h2>
 * <p>真实设备的使用模式通常具有自然的时间分布特征，而仿真环境或沙箱往往缺乏这种自然特征。
 * 例如，真实设备的用户活动（安装应用、拍照、短信等）时间戳会呈现自然分布，
 * 而仿真环境的数据往往是同时生成或缺乏时间逻辑的。</p>
 * 
 * <h2>风险评分规则：</h2>
 * <ul>
 *   <li>>0分：疑似模拟器，分数越高嫌疑越大</li>
 *   <li>≤0分：疑似真机</li>
 * </ul>
 * 
 * <h2>使用示例：</h2>
 * <pre>
 * // 在Activity中创建并执行检测
 * QuickTemporalTraceDetector detector = new QuickTemporalTraceDetector();
 * QuickTemporalTraceDetector.DetectionResult result = detector.detect(context);
 * 
 * // 获取详细报告
 * String report = detector.getDetailedReport();
 * Log.d("TemporalTrace", report);
 * 
 * // 获取风险分数
 * int score = detector.getRiskScore();
 * QuickTemporalTraceDetector.RiskLevel level = detector.getRiskLevel();
 * </pre>
 * 
 * @author JiuYang
 * @version 1.0.0
 * @since 2026-01-10
 */
public class QuickTemporalTraceDetector {
    
    /** 日志标签 */
    private static final String TAG = "QuickTemporalTrace";
    private static final String LAYER_NAME = "TemporalLayer";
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
    
    /** 权限请求码 */
    private static final int PERMISSION_REQUEST_CODE = 1001;
    
    // ==================== 时间常量定义 ====================
    
    /** 7天的时间毫秒数（604800000毫秒） */
    private static final long SEVEN_DAYS_IN_MILLIS = 7L * 24 * 60 * 60 * 1000;
    
    /** 30天的时间毫秒数（2592000000毫秒） */
    private static final long THIRTY_DAYS_IN_MILLIS = 30L * 24 * 60 * 60 * 1000;
    
    /** 1天的时间毫秒数（86400000毫秒） */
    private static final long ONE_DAY_IN_MILLIS = 1L * 24 * 60 * 60 * 1000;
    
    /** 1年的时间毫秒数（31536000000毫秒） */
    private static final long ONE_YEAR_IN_MILLIS = 365L * 24 * 60 * 60 * 1000;
    
    // ==================== 数据阈值常量定义 ====================
    
    /** 条件C的数据量阈值（数据少于10个视为异常少） */
    private static final int MIN_DATA_COUNT_THRESHOLD = 10;
    
    /** 条件D的数据量阈值（数据多于50个视为异常多） */
    private static final int MAX_DATA_COUNT_THRESHOLD = 50;
    
    // ==================== 成员变量 ====================
    
    /** 上下文对象 */
    private Context context;
    
    /** 包管理器 */
    private PackageManager packageManager;
    
    /** 内容解析器 */
    private ContentResolver contentResolver;
    
    /** 检测数据集合 */
    private Map<String, Object> detectionData;
    
    /** 风险分数 */
    private int riskScore;
    
    /** 风险等级 */
    private RiskLevel riskLevel;
    
    /** 条件满足状态记录（用于生成详细报告） */
    private Map<String, Boolean> conditionStatus;
    
    // ==================== 枚举定义 ====================
    
    /**
     * 检测结果枚举
     * 
     * <p>表示设备被判定为真实设备或仿真环境的不同级别。</p>
     */
    public enum DetectionResult {
        REAL_DEVICE("真实设备"),
        SUSPECTED_EMULATOR("可能是仿真环境"),
        LIKELY_EMULATOR("很可能是仿真环境");
        
        private final String description;
        private int riskScore;
        private java.util.Map<String, Boolean> conditionStatus;
        private java.util.Map<String, Object> detectionData;
        
        DetectionResult(String description) {
            this.description = description;
            this.riskScore = 0;
            this.conditionStatus = new java.util.HashMap<>();
            this.detectionData = new java.util.HashMap<>();
        }
        
        public String getDescription() {
            return description;
        }
        
        public RiskLevel getRiskLevel() {
            switch (this) {
                case LIKELY_EMULATOR:
                    return RiskLevel.HIGH;
                case SUSPECTED_EMULATOR:
                    return RiskLevel.MEDIUM;
                default:
                    return RiskLevel.LOW;
            }
        }
        
        public boolean isEmulator() {
            return this != REAL_DEVICE;
        }
        
        public void setDetectionInfo(int score, java.util.Map<String, Boolean> conditions, java.util.Map<String, Object> data) {
            this.riskScore = score;
            this.conditionStatus = conditions;
            this.detectionData = data;
        }
        
        public int getRiskScore() {
            return riskScore;
        }
        
        public String toJson() {
            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"result\":\"").append(this.name()).append("\",");
            json.append("\"description\":\"").append(description).append("\",");
            json.append("\"isEmulator\":").append(isEmulator()).append(",");
            json.append("\"riskLevel\":\"").append(getRiskLevel().name()).append("\",");
            json.append("\"riskScore\":").append(riskScore).append(",");
            
            json.append("\"conditionA\":").append(conditionStatus.getOrDefault("A", false)).append(",");
            json.append("\"conditionB\":").append(conditionStatus.getOrDefault("B", false)).append(",");
            json.append("\"conditionC\":").append(conditionStatus.getOrDefault("C", false)).append(",");
            json.append("\"conditionD\":").append(conditionStatus.getOrDefault("D", false)).append(",");
            json.append("\"conditionE\":").append(conditionStatus.getOrDefault("E", false)).append(",");
            
            json.append("\"installedAppCount\":").append(detectionData.getOrDefault("installedAppCount", 0)).append(",");
            json.append("\"photoCount\":").append(detectionData.getOrDefault("photoCount", 0)).append(",");
            json.append("\"smsCount\":").append(detectionData.getOrDefault("smsCount", 0)).append(",");
            json.append("\"callLogCount\":").append(detectionData.getOrDefault("callLogCount", 0)).append(",");
            json.append("\"deviceUptimeDays\":").append(detectionData.getOrDefault("deviceUptimeDays", 0)).append(",");
            
            Object installTimesObj = detectionData.get("appInstallTimes");
            if (installTimesObj instanceof java.util.List) {
                java.util.List<?> installTimes = (java.util.List<?>) installTimesObj;
                json.append("\"installTimeCount\":").append(installTimes.size()).append(",");
                if (!installTimes.isEmpty()) {
                    long minTime = java.util.Collections.min((java.util.List<java.lang.Long>) installTimes);
                    long maxTime = java.util.Collections.max((java.util.List<java.lang.Long>) installTimes);
                    long timeSpan = maxTime - minTime;
                    double days = timeSpan / (1000.0 * 60 * 60 * 24);
                    json.append("\"installTimeSpanDays\":").append(String.format(java.util.Locale.getDefault(), "%.1f", days)).append(",");
                } else {
                    json.append("\"installTimeSpanDays\":0.0,");
                }
            } else {
                json.append("\"installTimeCount\":0,");
                json.append("\"installTimeSpanDays\":0.0,");
            }
            
            if (json.charAt(json.length() - 1) == ',') {
                json.deleteCharAt(json.length() - 1);
            }
            json.append("}");
            return json.toString();
        }
    }
    
    /**
     * 风险等级枚举
     * 
     * <p>表示设备风险的不同级别。</p>
     */
    public enum RiskLevel {
        /** 低风险 - 对应真实设备 */
        LOW("低风险"),
        
        /** 中等风险 - 对应可疑设备 */
        MEDIUM("中等风险"),
        
        /** 高风险 - 对应仿真环境 */
        HIGH("高风险");
        
        /** 等级描述文本 */
        private final String description;
        
        /**
         * 构造函数
         * 
         * @param description 等级描述文本
         */
        RiskLevel(String description) {
            this.description = description;
        }
        
        /**
         * 获取等级描述文本
         * 
         * @return 描述文本
         */
        public String getDescription() {
            return description;
        }
    }
    
    // ==================== 构造函数 ====================
    
    /**
     * 默认构造函数
     * 
     * <p>创建检测器实例，初始化内部数据结构。</p>
     */
    public QuickTemporalTraceDetector() {
        this.detectionData = new HashMap<>();
        this.conditionStatus = new HashMap<>();
        this.riskScore = 0;
        this.riskLevel = RiskLevel.LOW;
    }
    
    /**
     * 带上下文的构造函数
     * 
     * <p>创建检测器实例并设置上下文，便于后续直接调用detect()方法。</p>
     * 
     * @param context 上下文对象
     */
    public QuickTemporalTraceDetector(Context context) {
        this();
        this.context = context;
        initializeContext();
    }
    
    // ==================== 公共方法 ====================
    
    /**
     * 检测方法（主入口）
     * 
     * <p>执行完整的时序痕迹检测，包括数据收集和风险评估。</p>
     * 
     * <h2>执行流程：</h2>
     * <ol>
     *   <li>检查并请求必要权限</li>
     *   <li>收集各类检测数据（应用安装时间、设备运行时长、数据量等）</li>
     *   <li>计算四个检测条件的风险分数</li>
     *   <li>根据总分判定检测结果</li>
     * </ol>
     * 
     * @return DetectionResult 检测结果枚举值
     */
    public DetectionResult detect() {
        if (context == null) {
            logE("上下文为null，无法执行检测", null);
            return DetectionResult.REAL_DEVICE;
        }
        
        initializeContext();
        
        logD("========== 开始时序痕迹检测 ==========");
        
        // 收集检测数据
        collectDetectionData();
        
        // 计算风险分数（使用改进的启发式检测）
        calculateRiskScore();
        
        // 记录检测结果
        logD("检测完成，风险分数：" + riskScore + "，检测结果：" + getDetectionResult().name());
        logD("条件满足情况：A=" + conditionStatus.get("A") + 
              " B=" + conditionStatus.get("B") + 
              " C=" + conditionStatus.get("C") + 
              " D=" + conditionStatus.get("D") +
              " E=" + conditionStatus.get("E"));
        
        DetectionResult result = getDetectionResult();
        result.setDetectionInfo(riskScore, conditionStatus, detectionData);
        return result;
    }
    
    /**
     * 快速检测方法
     * 
     * <p>执行简化的时序痕迹检测，只检查最明显的仿真环境特征。</p>
     * <p>此方法速度较快，适用于需要快速判断的场景。</p>
     * 
     * @return true表示检测到仿真环境特征，false表示未检测到明显特征
     */
    public boolean quickDetect() {
        try {
            collectDetectionData();
            
            int score = checkEnvironmentRisk();
            return score > 0;
            
        } catch (Exception e) {
            Log.e(TAG, "快速检测过程中发生异常", e);
            return false;
        }
    }
    
    /**
     * 快速检测方法（静态方法）
     * 
     * <p>执行简化的时序痕迹检测，只检查最明显的仿真环境特征。</p>
     * 
     * @param context 上下文对象
     * @return true表示检测到仿真环境特征，false表示未检测到明显特征
     */
    public static boolean quickDetect(Context context) {
        QuickTemporalTraceDetector detector = new QuickTemporalTraceDetector(context);
        return detector.quickDetect();
    }
    
    /**
     * 获取风险分数
     * 
     * @return 当前计算的风险分数
     */
    public int getRiskScore() {
        return riskScore;
    }
    
    /**
     * 获取风险等级
     * 
     * @return 当前的风险等级枚举值
     */
    public RiskLevel getRiskLevel() {
        return riskLevel;
    }
    
    /**
     * 获取检测数据集合
     * 
     * <p>返回在检测过程中收集的各类数据，用于调试或生成详细报告。</p>
     * 
     * @return 检测数据Map，key包括：appInstallTimes、deviceUptimeDays、installedAppCount等
     */
    public Map<String, Object> getDetectionData() {
        return new HashMap<>(detectionData);
    }
    
    /**
     * 获取条件满足状态
     * 
     * @return 条件满足状态Map，key为"A"、"B"、"C"、"D"、"E"
     */
    public Map<String, Boolean> getConditionStatus() {
        return new HashMap<>(conditionStatus);
    }
    
    /**
     * 获取详细检测报告
     * 
     * <p>生成格式化的检测报告，包含所有检测数据、风险评估和判断依据。</p>
     * 
     * @return 格式化的检测报告字符串
     */
    public String getDetailedReport() {
        StringBuilder report = new StringBuilder();
        report.append("\n========== 时序痕迹检测报告 ==========\n");
        report.append("检测时间：").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date())).append("\n");
        
        // 设备信息
        report.append("\n【设备基本信息】\n");
        report.append("设备运行天数：").append(detectionData.get("deviceUptimeDays")).append("天\n");
        
        // 数据量统计
        report.append("\n【数据量统计】\n");
        report.append("已安装应用数量：").append(detectionData.get("installedAppCount")).append("个\n");
        report.append("照片数量：").append(detectionData.get("photoCount")).append("张\n");
        report.append("短信数量：").append(detectionData.get("smsCount")).append("条\n");
        report.append("通话记录数量：").append(detectionData.get("callLogCount")).append("条\n");
        report.append("总数据量：").append(getTotalDataCount()).append("个\n");
        
        // 安装时间分析
        report.append("\n【应用安装时间分析】\n");
        List<Long> installTimes = (List<Long>) detectionData.get("appInstallTimes");
        if (installTimes != null && !installTimes.isEmpty()) {
            report.append("有效安装时间记录数：").append(installTimes.size()).append("个\n");
            long minTime = Collections.min(installTimes);
            long maxTime = Collections.max(installTimes);
            long timeSpan = maxTime - minTime;
            double days = timeSpan / (1000.0 * 60 * 60 * 24);
            report.append("安装时间跨度：").append(String.format(Locale.getDefault(), "%.1f", days)).append("天\n");
            
            // 分析安装时间分布
            Set<Long> uniqueTimes = new HashSet<>(installTimes);
            report.append("不同安装时间数量：").append(uniqueTimes.size()).append("个\n");
            
            // 计算80%安装时间跨度
            Collections.sort(installTimes);
            int index80 = (int) (installTimes.size() * 0.8);
            if (index80 > 0 && index80 < installTimes.size()) {
                long span80 = installTimes.get(index80) - installTimes.get(0);
                double hours80 = span80 / (1000.0 * 60 * 60);
                report.append("80%应用安装时间跨度：").append(String.format(Locale.getDefault(), "%.1f", hours80)).append("小时\n");
            }
        }
        
        // 风险评估结果
        report.append("\n【风险评估结果】\n");
        report.append("风险分数：").append(riskScore).append("分\n");
        report.append("风险等级：").append(riskLevel.getDescription()).append("\n");
        report.append("检测结果：").append(getDetectionResult().name()).append("\n");
        
        // 条件满足情况
        report.append("\n【条件满足情况】\n");
        report.append("条件A（爆发式安装）：").append(conditionStatus.get("A") ? "满足" : "不满足").append("\n");
        report.append("条件B（时间逻辑错误）：").append(conditionStatus.get("B") ? "满足" : "不满足").append("\n");
        report.append("条件C（长期运行无痕迹）：").append(conditionStatus.get("C") ? "满足" : "不满足").append("\n");
        report.append("条件D（刚开机有大量历史数据）：").append(conditionStatus.get("D") ? "满足" : "不满足").append("\n");
        report.append("条件E（全新空洞环境）：").append(conditionStatus.get("E") ? "满足" : "不满足").append("\n");
        
        report.append("\n========================================\n");
        
        return report.toString();
    }
    
    // ==================== 私有方法 ====================
    
    /**
     * 初始化上下文对象
     */
    private void initializeContext() {
        if (context != null) {
            packageManager = context.getPackageManager();
            contentResolver = context.getContentResolver();
        }
    }
    
    /**
     * 收集检测数据
     * 
     * <p>收集用于时序痕迹分析的各种数据。</p>
     */
    private void collectDetectionData() {
        Log.d(TAG, "开始收集检测数据...");
        
        // 收集应用安装时间
        List<Long> appInstallTimes = collectAppInstallTimes();
        detectionData.put("appInstallTimes", appInstallTimes);
        Log.d(TAG, "收集到" + appInstallTimes.size() + "个有效安装时间记录");
        logD("收集到的安装时间记录：" + appInstallTimes);
        
        // 获取设备运行时间
        long systemUptime = SystemClock.elapsedRealtime();
        // 计算设备运行天数（使用浮点数计算，保留一位小数）
        double deviceUptimeDays = (double) systemUptime / ONE_DAY_IN_MILLIS;
        // 存储为Double类型
        detectionData.put("deviceUptimeDays", deviceUptimeDays);
        Log.d(TAG, "设备运行时间：" + String.format("%.1f", deviceUptimeDays) + "天");
        logD("systemUptime：" + systemUptime);
        logD("设备运行时间：" + deviceUptimeDays + "天");
        
        // 获取已安装应用数量（排除系统应用）
        int appCount = getInstalledAppCount();
        detectionData.put("installedAppCount", appCount);
        Log.d(TAG, "已安装应用数量：" + appCount);
        logD("已安装应用数量：" + appCount);
        
        // 获取照片数量
        int photoCount = getPhotoCount();
        detectionData.put("photoCount", photoCount);
        Log.d(TAG, "照片数量：" + photoCount);
        logD("照片数量：" + photoCount);
        
        // 获取短信数量
        int smsCount = getSmsCount();
        detectionData.put("smsCount", smsCount);
        Log.d(TAG, "短信数量：" + smsCount);
        logD("短信数量：" + smsCount);
        
        // 获取通话记录数量
        int callLogCount = getCallLogCount();
        detectionData.put("callLogCount", callLogCount);
        Log.d(TAG, "通话记录数量：" + callLogCount);
        logD("通话记录数量：" + callLogCount); 
        
        // 计算总数据量
        int totalDataCount = getTotalDataCount();
        detectionData.put("totalDataCount", totalDataCount);
        Log.d(TAG, "总数据量：" + totalDataCount);
        
        Log.d(TAG, "检测数据收集完成");

    }
    
    /**
     * 收集应用安装时间列表
     * 
     * <p>获取所有已安装应用的安装时间戳。</p>
     * 
     * @return 安装时间戳列表
     */
    private List<Long> collectAppInstallTimes() {
        List<Long> installTimes = new ArrayList<>();
        
        try {
            List<PackageInfo> packages = packageManager.getInstalledPackages(0);
            
            for (PackageInfo packageInfo : packages) {
                // 排除系统应用，只保留用户应用
                if ((packageInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
                    if (packageInfo.firstInstallTime > 0) {
                        installTimes.add(packageInfo.firstInstallTime);
                    }
                }
            }
            
        } catch (Exception e) {
            Log.e(TAG, "获取应用安装时间失败", e);
        }
        
        return installTimes;
    }
    
    /**
     * 获取已安装应用数量（排除系统应用）
     * 
     * @return 用户应用数量
     */
    private int getInstalledAppCount() {
        try {
            List<PackageInfo> packages = packageManager.getInstalledPackages(0);
            int count = 0;
            
            for (PackageInfo packageInfo : packages) {
                if ((packageInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
                    count++;
                }
            }
            
            return count;
            
        } catch (Exception e) {
            Log.e(TAG, "获取已安装应用数量失败", e);
            return 0;
        }
    }
    
    /**
     * 获取照片数量
     * 
     * <p>需要READ_EXTERNAL_STORAGE权限（Android 12及以下）或READ_MEDIA_IMAGES权限（Android 13+）。</p>
     * 
     * @return 照片数量
     */
    private int getPhotoCount() {
        try {
            boolean hasPermission = false;
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13+ 检查媒体权限
                hasPermission = ContextCompat.checkSelfPermission(context, "android.permission.READ_MEDIA_IMAGES") 
                        == PackageManager.PERMISSION_GRANTED;
            } else {
                // Android 12及以下检查存储权限
                hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) 
                        == PackageManager.PERMISSION_GRANTED;
            }
            
            if (!hasPermission) {
                Log.w(TAG, "无照片访问权限，无法获取照片数量");
                return 0;
            }
            
            int count = 0;
            Uri imageUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            android.database.Cursor cursor = contentResolver.query(
                imageUri,
                new String[]{MediaStore.Images.Media._ID},
                null,
                null,
                null
            );
            
            if (cursor != null) {
                count = cursor.getCount();
                cursor.close();
            }
            
            return count;
            
        } catch (Exception e) {
            Log.e(TAG, "获取照片数量失败", e);
            return 0;
        }
    }
    
    /**
     * 获取短信数量
     * 
     * <p>需要READ_SMS权限。</p>
     * 
     * @return 短信数量
     */
    private int getSmsCount() {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) 
                    != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "无READ_SMS权限，无法获取短信数量");
                return 0;
            }
            
            int count = 0;
            android.database.Cursor cursor = contentResolver.query(
                Uri.parse("content://sms"),
                new String[]{"_id"},
                null,
                null,
                null
            );
            
            if (cursor != null) {
                count = cursor.getCount();
                cursor.close();
            }
            
            return count;
            
        } catch (Exception e) {
            Log.e(TAG, "获取短信数量失败", e);
            return 0;
        }
    }
    
    /**
     * 获取通话记录数量
     * 
     * <p>需要READ_CALL_LOG权限。</p>
     * 
     * @return 通话记录数量
     */
    private int getCallLogCount() {
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) 
                    != PackageManager.PERMISSION_GRANTED) {
                Log.w(TAG, "无READ_CALL_LOG权限，无法获取通话记录数量");
                return 0;
            }
            
            int count = 0;
            android.database.Cursor cursor = contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                new String[]{CallLog.Calls._ID},
                null,
                null,
                null
            );
            
            if (cursor != null) {
                count = cursor.getCount();
                cursor.close();
            }
            
            return count;
            
        } catch (Exception e) {
            Log.e(TAG, "获取通话记录数量失败", e);
            return 0;
        }
    }
    
    /**
     * 获取总数据量
     * 
     * <p>计算应用、照片、短信、通话记录的总和。</p>
     * 
     * @return 总数据量
     */
    private int getTotalDataCount() {
        int count = 0;
        
        try {
            count += (Integer) detectionData.getOrDefault("installedAppCount", 0);
            count += (Integer) detectionData.getOrDefault("photoCount", 0);
            count += (Integer) detectionData.getOrDefault("smsCount", 0);
            count += (Integer) detectionData.getOrDefault("callLogCount", 0);
        } catch (Exception e) {
            Log.e(TAG, "计算总数据量失败", e);
        }
        
        return count;
    }
    
    /**
     * 获取应用数量（单独获取）
     * 
     * @return 应用数量
     */
    private int getAppCount() {
        return (Integer) detectionData.getOrDefault("installedAppCount", 0);
    }
    
    // ==================== 改进版：启发式检测 ====================
    
    /**
     * 综合评分检测
     * 
     * <p>使用改进的启发式算法检测模拟器环境。</p>
     * 
     * @return > 0 表示疑似模拟器，分数越高嫌疑越大；<= 0 表示疑似真机
     */
    private int checkEnvironmentRisk() {
        int score = 0;
        
        double uptimeDays = 0;
        int totalDataCount = 0;
        List<Long> installTimes = null;
        
        try {
            // 数据预处理
            if (detectionData.containsKey("deviceUptimeDays")) {
                Object uptimeObj = detectionData.get("deviceUptimeDays");
                if (uptimeObj instanceof Double) {
                    uptimeDays = (Double) uptimeObj;
                } else if (uptimeObj instanceof Long) {
                    uptimeDays = (Long) uptimeObj;
                }
            }
            totalDataCount = getTotalDataCount(); // 包含应用、照片、短信等
            installTimes = (List<Long>) detectionData.get("appInstallTimes");
        } catch (Exception e) {
            Log.e(TAG, "数据预处理失败", e);
        }
        
        Log.d(TAG, "检测数据: 运行天数=" + String.format("%.1f", uptimeDays) + ", 数据量=" + totalDataCount);
        
        // ------------------------------------------------
        // 1. 条件 A：应用安装时间爆发式集中 (模拟器脚本特征)
        // ------------------------------------------------
        // 真机用户安装应用是渐进的，或者新手机几天内装完。
        // 模拟器脚本往往在几分钟内安装大量应用。
        if (installTimes != null && installTimes.size() > 10) {
            Collections.sort(installTimes);
            // 计算 80% 应用安装的时间跨度
            int index = (int) (installTimes.size() * 0.8);
            long span = installTimes.get(index) - installTimes.get(0);
            
            // 如果跨度小于 10 分钟 -> 极高概率模拟器
            if (span < TimeUnit.MINUTES.toMillis(10)) {
                Log.d(TAG, "条件A：极速安装 (10分钟内)");
                conditionStatus.put("A", true);
                score += 4;
            }
            // 如果安装 80% 的应用只用了不到 1 小时 -> 强烈模拟器特征
            else if (span < TimeUnit.HOURS.toMillis(1)) {
                Log.d(TAG, "条件A：爆发式安装 (1小时内装好80%应用)");
                conditionStatus.put("A", true);
                score += 3;
            } else {
                conditionStatus.put("A", false);
            }
        } else {
            conditionStatus.put("A", false);
        }
        
        // ------------------------------------------------
        // 2. 条件 B：时间逻辑错误
        // ------------------------------------------------
        if (checkTimeLogicError(installTimes)) {
            Log.d(TAG, "条件B：时间逻辑错误");
            conditionStatus.put("B", true);
            score += 2;
        } else {
            conditionStatus.put("B", false);
        }
        
        // ------------------------------------------------
        // 3. 条件 C：长期运行但无痕迹 (模拟器挂机特征)
        // ------------------------------------------------
        // 逻辑：开机很久了，但什么数据都没有产生
        if (uptimeDays > 7 && totalDataCount < 10) {
            Log.d(TAG, "条件C：长期运行(>7天)但数据极少(<10)");
            conditionStatus.put("C", true);
            score += 2;
        } else {
            conditionStatus.put("C", false);
        }
        
        // ------------------------------------------------
        // 4. 条件 D：短期运行但有大量历史数据 (真机特征！)
        // ------------------------------------------------
        // 修正：真机刚重启，uptime为0，但照片短信都在。这是典型真机行为。
        if (uptimeDays < 1 && totalDataCount > 50) {
            Log.d(TAG, "条件D：刚开机就有大量历史数据 -> 典型真机特征");
            conditionStatus.put("D", true);
            score -= 3; // 减分，代表是真机
        } else {
            conditionStatus.put("D", false);
        }
        
        // ------------------------------------------------
        // 5. 条件 E：全新且空洞的环境 (模拟器新镜像特征)
        // ------------------------------------------------
        // 逻辑：刚开机(uptime小) 且 数据几乎为空 且 应用很少
        // 这排除了用户"刚买的真机"（真机新机通常也会有几个预装应用和几个必要软件）
        // 模拟器往往只有系统应用，用户应用极少
        int appCount = getAppCount(); // 单独获取应用数量
        if (uptimeDays < 1 && totalDataCount <= 50 && appCount < 20) {
            Log.d(TAG, "条件E：新环境且应用极少(<20)且数据全空 -> 疑似模拟器");
            conditionStatus.put("E", true);
            score += 2;
        } else {
            conditionStatus.put("E", false);
        }
        
        Log.d(TAG, "环境启发式检测最终评分: " + score);
        return score;
    }
    
    /**
     * 辅助方法：检测时间逻辑错误
     * 
     * @param installTimes 安装时间列表
     * @return true表示存在时间逻辑错误
     */
    private boolean checkTimeLogicError(List<Long> installTimes) {
        if (installTimes == null) return false;
        
        long currentTime = System.currentTimeMillis();
        int futureCount = 0;
        int sameCount = 0;
        long lastTime = -1;
        
        for (long time : installTimes) {
            // 1. 未来时间检测
            if (time > currentTime + TimeUnit.DAYS.toMillis(1)) {
                futureCount++;
            }
            // 2. 完全重复时间检测 (模拟器批量安装特征)
            if (time == lastTime) {
                sameCount++;
            }
            lastTime = time;
        }
        
        if (futureCount > 0) {
            Log.w(TAG, "发现未来时间戳");
            return true;
        }
        
        // 如果超过 50% 的应用时间戳完全相同 (且不是0)
        if (sameCount > installTimes.size() * 0.5 && installTimes.get(0) != 0) {
            Log.w(TAG, "大量应用安装时间完全相同");
            return true;
        }
        
        return false;
    }
    
    /**
     * 计算风险分数
     * 
     * <p>使用改进的启发式检测方法计算风险分数。</p>
     */
    private void calculateRiskScore() {
        Log.d(TAG, "开始计算风险分数...");
        
        riskScore = checkEnvironmentRisk();
        
        // 根据风险分数确定风险等级
        if (riskScore > 3) {
            riskLevel = RiskLevel.HIGH;
        } else if (riskScore > 0) {
            riskLevel = RiskLevel.MEDIUM;
        } else {
            riskLevel = RiskLevel.LOW;
        }
        
        Log.d(TAG, "风险分数计算完成，总分：" + riskScore + "，风险等级：" + riskLevel.name());
    }
    
    /**
     * 获取最终检测结果
     * 
     * @return 根据风险分数确定的检测结果枚举值
     */
    private DetectionResult getDetectionResult() {
        if (riskScore > 3) {
            return DetectionResult.LIKELY_EMULATOR;
        } else if (riskScore > 0) {
            return DetectionResult.SUSPECTED_EMULATOR;
        } else {
            return DetectionResult.REAL_DEVICE;
        }
    }
}
