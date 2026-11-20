package com.emulator.detector.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.emulator.detector.R;
import com.emulator.detector.applayer.AppLayerDetector;
import com.emulator.detector.applayer.QuickTemporalTraceDetector;
import com.emulator.detector.hardwarelayer.HardwareLayerDetector;
import com.emulator.detector.systemlayer.SystemLayerDetector;

/**
 * 结果展示活动 - 显示模拟器检测结果
 * 
 * <p>支持展示：</p>
 * <ul>
 *   <li>单层检测结果（应用层/系统层/硬件层）</li>
 *   <li>综合检测结果（三层结果汇总）</li>
 * </ul>
 * 
 * <h2>界面特点：</h2>
 * <ul>
 *   <li>清晰的检测判定结果展示</li>
 *   <li>详细的检测项目和结果列表</li>
 *   <li>阳性率和检测统计信息</li>
 *   <li>返回重试功能</li>
 * </ul>
 * 
 * @author JiuYang
 * @version 1.0.0
 */
public class ResultActivity extends AppCompatActivity {
    
    private static final String TAG = "ResultActivity";
    
    // UI组件
    private TextView tvResultTitle;
    private TextView tvResultIcon;
    private TextView tvResultMessage;
    private TextView tvDetectionTime;
    private TextView tvStatistics;
    private CardView cardDetails;
    private TextView tvDetails;
    private Button btnBack;
    private Button btnReDetect;
    
    // 结果数据
    private String detectionLayer;
    private long detectionTime;
    private boolean isEmulator;
    private String resultType;
    private String resultJson;
    private String appResultJson;
    private String systemResultJson;
    private String hardwareResultJson;
    private String temporalResultJson;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);
        
        extractIntentData();
        initViews();
        displayResult();
        setupListeners();
    }
    
    /**
     * 提取Intent数据
     */
    private void extractIntentData() {
        detectionLayer = getIntent().getStringExtra("detection_layer");
        detectionTime = getIntent().getLongExtra("detection_time", 0);
        isEmulator = getIntent().getBooleanExtra("is_emulator", false);
        resultType = getIntent().getStringExtra("result_type");
        resultJson = getIntent().getStringExtra("result_json");
        appResultJson = getIntent().getStringExtra("app_result");
        systemResultJson = getIntent().getStringExtra("system_result");
        hardwareResultJson = getIntent().getStringExtra("hardware_result");
        temporalResultJson = getIntent().getStringExtra("temporal_result");
    }
    
    /**
     * 初始化视图组件
     */
    private void initViews() {
        tvResultTitle = findViewById(R.id.tv_result_title);
        tvResultIcon = findViewById(R.id.tv_result_icon);
        tvResultMessage = findViewById(R.id.tv_result_message);
        tvDetectionTime = findViewById(R.id.tv_detection_time);
        tvStatistics = findViewById(R.id.tv_statistics);
        cardDetails = findViewById(R.id.card_details);
        tvDetails = findViewById(R.id.tv_details);
        btnBack = findViewById(R.id.btn_back);
        btnReDetect = findViewById(R.id.btn_re_detect);
    }
    
    /**
     * 显示检测结果
     */
    private void displayResult() {
        // 设置标题
        tvResultTitle.setText(getLayerDisplayName(detectionLayer));
        
        // 设置结果图标和颜色
        if (isEmulator) {
            tvResultIcon.setText("⚠️");
            tvResultTitle.setTextColor(getColor(R.color.warning_orange));
            tvResultMessage.setText("检测到模拟器特征");
        } else {
            tvResultIcon.setText("✅");
            tvResultTitle.setTextColor(getColor(R.color.success_green));
            tvResultMessage.setText("未检测到明显模拟器特征");
        }
        
        // 设置检测时间
        tvDetectionTime.setText(String.format("检测耗时: %d ms", detectionTime));
        
        // 根据结果类型显示详细内容
        if ("comprehensive".equals(resultType)) {
            displayComprehensiveResult();
        } else if ("temporal".equals(resultType)) {
            displayTemporalResult();
        } else {
            displaySingleResult();
        }
    }
    
    /**
     * 显示时序检测结果
     */
    private void displayTemporalResult() {
        if (temporalResultJson != null) {
            try {
                org.json.JSONObject json = new org.json.JSONObject(temporalResultJson);
                
                // 解析时序检测的四个条件结果
                boolean conditionA = json.optBoolean("conditionA", false);
                boolean conditionB = json.optBoolean("conditionB", false);
                boolean conditionC = json.optBoolean("conditionC", false);
                boolean conditionD = json.optBoolean("conditionD", false);
                
                // 解析具体检测数据
                int installedAppCount = json.optInt("installedAppCount", 0);
                int photoCount = json.optInt("photoCount", 0);
                int smsCount = json.optInt("smsCount", 0);
                int callLogCount = json.optInt("callLogCount", 0);
                double deviceUptimeDays = json.optDouble("deviceUptimeDays", 0);
                double installTimeSpanDays = json.optDouble("installTimeSpanDays", 0);
                
                // 构建检测统计信息
                StringBuilder statistics = new StringBuilder();
                statistics.append("检测数据与结果：\n");
                statistics.append("1. 设备运行天数：").append(String.format("%.1f", deviceUptimeDays)).append("天\n");
                statistics.append("2. 已安装应用数量：").append(installedAppCount).append("个\n");
                statistics.append("3. 安装时间跨度：").append(String.format("%.1f", installTimeSpanDays)).append("天\n");
                statistics.append("4. 照片数量：").append(photoCount).append("张\n");
                statistics.append("5. 短信数量：").append(smsCount).append("条\n");
                statistics.append("6. 通话记录：").append(callLogCount).append("条\n\n");
                statistics.append("检测条件结果与阈值：\n");
                statistics.append("条件A（安装时间过度集中）：").append(conditionA ? "满足" : "不满足").append(" (跨度<7天判定满足)\n");
                statistics.append("条件B（安装时间逻辑错误）：").append(conditionB ? "满足" : "不满足").append(" (存在未来时间戳判定满足)\n");
                statistics.append("条件C（运行时间长但数据少）：").append(conditionC ? "满足" : "不满足").append(" (>30天且数据<10个判定满足)\n");
                statistics.append("条件D（运行时间短但数据多）：").append(conditionD ? "满足" : "不满足").append(" (<1天且数据>50个判定满足)\n");
                
                // 设置检测统计文本
                tvStatistics.setText(statistics.toString());
                
            } catch (Exception e) {
                tvStatistics.setText("使用痕迹时序检测完成");
            }
        } else {
            tvStatistics.setText("使用痕迹时序检测完成");
        }
        
        StringBuilder details = new StringBuilder();
        details.append("=== 使用痕迹时序检测详情 ===\n\n");
        
        if (temporalResultJson != null) {
            details.append(parseTemporalResult(temporalResultJson));
        } else {
            details.append("Error: temporalResultJson is null");
        }
        
        tvDetails.setText(details.toString());
    }
    
    /**
     * 解析并格式化时序检测结果
     * 
     * @param jsonResult JSON格式的时序检测结果
     * @return 格式化后的结果字符串
     */
    private String parseTemporalResult(String jsonResult) {
        StringBuilder formatted = new StringBuilder();
        
        try {
            org.json.JSONObject json = new org.json.JSONObject(jsonResult);
            
            String result = json.optString("result", "");
            String description = json.optString("description", "");
            boolean isEmulator = json.optBoolean("isEmulator", false);
            String riskLevel = json.optString("riskLevel", "");
            int riskScore = json.optInt("riskScore", 0);
            
            // 获取条件状态
            boolean conditionA = json.optBoolean("conditionA", false);
            boolean conditionB = json.optBoolean("conditionB", false);
            boolean conditionC = json.optBoolean("conditionC", false);
            boolean conditionD = json.optBoolean("conditionD", false);
            boolean conditionE = json.optBoolean("conditionE", false);
            
            // 获取检测数据
            int installedAppCount = json.optInt("installedAppCount", 0);
            int photoCount = json.optInt("photoCount", 0);
            int smsCount = json.optInt("smsCount", 0);
            int callLogCount = json.optInt("callLogCount", 0);
            double deviceUptimeDays = json.optDouble("deviceUptimeDays", 0);
            int installTimeCount = json.optInt("installTimeCount", 0);
            double installTimeSpanDays = json.optDouble("installTimeSpanDays", 0);
            
            // 构建详细报告
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("          使用痕迹时序检测报告\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
            
            formatted.append("【检测结论】\n");
            formatted.append("判定结果：").append(description).append("\n");
            formatted.append("风险等级：").append(riskLevel).append("\n");
            formatted.append("风险分数：").append(riskScore).append(" 分\n");
            formatted.append("设备类型：").append(isEmulator ? "仿真环境" : "真实设备").append("\n\n");
            
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【设备基础数据】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("• 设备运行天数：").append(String.format("%.1f", deviceUptimeDays)).append(" 天\n");
            formatted.append("• 已安装应用数：").append(installedAppCount).append(" 个\n");
            formatted.append("• 照片数量：").append(photoCount).append(" 张\n");
            formatted.append("• 短信数量：").append(smsCount).append(" 条\n");
            formatted.append("• 通话记录数：").append(callLogCount).append(" 条\n");
            formatted.append("• 总数据量：").append(photoCount + smsCount + callLogCount).append(" 个\n\n");
            
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【应用安装时间分析】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("• 有效安装记录：").append(installTimeCount).append(" 条\n");
            formatted.append("• 安装时间跨度：").append(String.format("%.1f", installTimeSpanDays)).append(" 天\n\n");
            
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【条件检测详情】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            
            // 条件A
            formatted.append("\n条件A：爆发式安装（80%应用在1小时内安装）\n");
            formatted.append("  ├── 检测结果：").append(conditionA ? "⚠️ 满足" : "✅ 不满足").append("\n");
            formatted.append("  ├── 得分：").append(conditionA ? "+3 分" : "+0 分").append("\n");
            formatted.append("  └── 说明：").append(conditionA ? "应用安装时间异常集中，符合模拟器脚本批量安装特征" : "应用安装时间分布合理，符合真实用户使用习惯").append("\n");
            
            // 条件B
            formatted.append("\n条件B：安装时间逻辑错误（存在未来时间戳等）\n");
            formatted.append("  ├── 检测结果：").append(conditionB ? "⚠️ 满足" : "✅ 不满足").append("\n");
            formatted.append("  ├── 得分：").append(conditionB ? "+3 分" : "+0 分").append("\n");
            formatted.append("  └── 说明：").append(conditionB ? "检测到异常的时间戳（可能是系统时间被修改）" : "安装时间戳均在合理范围内").append("\n");
            
            // 条件C
            formatted.append("\n条件C：长期运行但无痕迹（>7天且数据<10个）\n");
            formatted.append("  ├── 检测结果：").append(conditionC ? "⚠️ 满足" : "✅ 不满足").append("\n");
            formatted.append("  ├── 得分：").append(conditionC ? "+2 分" : "+0 分").append("\n");
            formatted.append("  └── 说明：运行").append(String.format("%.1f", deviceUptimeDays)).append("天，数据量").append(photoCount + smsCount + callLogCount);
            if (conditionC) {
                formatted.append("（异常：数据过少，符合模拟器挂机特征）");
            } else {
                formatted.append("（正常）");
            }
            formatted.append("\n");
            
            // 条件D
            formatted.append("\n条件D：短期运行但有大量历史数据（<1天且数据>50个）\n");
            formatted.append("  ├── 检测结果：").append(conditionD ? "⚠️ 满足" : "✅ 不满足").append("\n");
            formatted.append("  ├── 得分：").append(conditionD ? "-3 分" : "+0 分").append("\n");
            formatted.append("  └── 说明：运行").append(String.format("%.1f", deviceUptimeDays)).append("天，数据量").append(photoCount + smsCount + callLogCount);
            if (conditionD) {
                formatted.append("（正常：符合真机刚重启但有历史数据的特征）");
            } else {
                formatted.append("（正常）");
            }
            formatted.append("\n");
            
            // 条件E
            formatted.append("\n条件E：全新且空洞的环境（<1天且数据=0且应用<20）\n");
            formatted.append("  ├── 检测结果：").append(conditionE ? "⚠️ 满足" : "✅ 不满足").append("\n");
            formatted.append("  ├── 得分：").append(conditionE ? "+2 分" : "+0 分").append("\n");
            formatted.append("  └── 说明：").append(conditionE ? "环境过于干净，符合模拟器新镜像特征" : "环境数据正常").append("\n");
            
            formatted.append("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【风险评分汇总】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("• 条件A（爆发式安装）：").append(conditionA ? "+3" : "+0").append(" 分\n");
            formatted.append("• 条件B（时间逻辑错误）：").append(conditionB ? "+2" : "+0").append(" 分\n");
            formatted.append("• 条件C（长期运行无痕迹）：").append(conditionC ? "+2" : "+0").append(" 分\n");
            formatted.append("• 条件D（短期运行有大量历史数据）：").append(conditionD ? "-3" : "+0").append(" 分\n");
            formatted.append("• 条件E（全新空洞环境）：").append(conditionE ? "+2" : "+0").append(" 分\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("• 总分：").append(riskScore).append(" 分\n\n");
            
            formatted.append("【评分说明】\n");
            formatted.append("• >3分：很可能是仿真环境\n");
            formatted.append("• >0分：可能是仿真环境\n");
            formatted.append("• ≤0分：真实设备\n");
            formatted.append("────────────────────────────\n");
            
            // 最终判定
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【最终判定】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            if (riskScore >= 4) {
                formatted.append("⚠️  很可能是仿真环境（风险分数≥4分）\n\n");
                formatted.append("检测分析：该设备表现出明显的仿真环境特征，\n");
                formatted.append("如应用安装时间过于集中、数据量异常等。\n");
            } else if (riskScore >= 2) {
                formatted.append("⚡ 可能是仿真环境（风险分数2-3分）\n\n");
                formatted.append("检测分析：该设备部分检测指标存在异常，\n");
                formatted.append("建议结合其他检测方式进一步验证。\n");
            } else {
                formatted.append("✅ 真实设备（风险分数0-1分）\n\n");
                formatted.append("检测分析：该设备各项时序指标正常，\n");
                formatted.append("未发现明显的仿真环境特征。\n");
            }
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            
        } catch (Exception e) {
            formatted.append("解析检测结果时出错：").append(e.getMessage());
        }
        
        return formatted.toString();
    }
    
    /**
     * 显示单层检测结果
     */
    private void displaySingleResult() {
        if (resultJson != null) {
            if ("TEMPORAL_TRACE".equals(detectionLayer)) {
                try {
                    org.json.JSONObject json = new org.json.JSONObject(resultJson);
                    
                    // 解析时序检测的四个条件结果
                    boolean conditionA = json.optBoolean("conditionA", false);
                    boolean conditionB = json.optBoolean("conditionB", false);
                    boolean conditionC = json.optBoolean("conditionC", false);
                    boolean conditionD = json.optBoolean("conditionD", false);
                    
                    // 解析具体检测数据
                    int installedAppCount = json.optInt("installedAppCount", 0);
                    int photoCount = json.optInt("photoCount", 0);
                    int smsCount = json.optInt("smsCount", 0);
                    int callLogCount = json.optInt("callLogCount", 0);
                    double deviceUptimeDays = json.optDouble("deviceUptimeDays", 0);
                    double installTimeSpanDays = json.optDouble("installTimeSpanDays", 0);
                    
                    // 构建检测统计信息
                    StringBuilder statistics = new StringBuilder();
                    statistics.append("检测数据与结果：\n");
                    statistics.append("1. 设备运行天数：").append(String.format("%.1f", deviceUptimeDays)).append("天\n");
                    statistics.append("2. 已安装应用数量：").append(installedAppCount).append("个\n");
                    statistics.append("3. 安装时间跨度：").append(String.format("%.1f", installTimeSpanDays)).append("天\n");
                    statistics.append("4. 照片数量：").append(photoCount).append("张\n");
                    statistics.append("5. 短信数量：").append(smsCount).append("条\n");
                    statistics.append("6. 通话记录：").append(callLogCount).append("条\n\n");
                    statistics.append("检测条件结果与阈值：\n");
                    statistics.append("条件A（安装时间过度集中）：").append(conditionA ? "满足" : "不满足").append(" (跨度<7天判定满足)\n");
                    statistics.append("条件B（安装时间逻辑错误）：").append(conditionB ? "满足" : "不满足").append(" (存在未来时间戳判定满足)\n");
                    statistics.append("条件C（运行时间长但数据少）：").append(conditionC ? "满足" : "不满足").append(" (>30天且数据<10个判定满足)\n");
                    statistics.append("条件D（运行时间短但数据多）：").append(conditionD ? "满足" : "不满足").append(" (<1天且数据>50个判定满足)\n");
                    
                    // 设置检测统计文本
                    tvStatistics.setText(statistics.toString());
                    
                } catch (Exception e) {
                    tvStatistics.setText("检测完成");
                }
                
                // 显示详细结果
                StringBuilder details = new StringBuilder();
                details.append("=== ").append(getLayerDisplayName(detectionLayer)).append("检测详情 ===\n\n");
                details.append(parseTemporalResult(resultJson));
                tvDetails.setText(details.toString());
            } else {
                // 其他类型的检测结果
                try {
                    org.json.JSONObject json = new org.json.JSONObject(resultJson);
                    
                    // 解析检测项目列表
                    if (json.has("detections")) {
                        org.json.JSONObject detections = json.getJSONObject("detections");
                        int totalCount = json.optInt("totalCount", 0);
                        int positiveCount = json.optInt("positiveCount", 0);
                        
                        // 构建检测统计信息
                        StringBuilder statistics = new StringBuilder();
                        statistics.append("检测项目结果：\n");
                        statistics.append("总检测项目：").append(totalCount).append("个\n");
                        statistics.append("阳性项目：").append(positiveCount).append("个\n");
                        statistics.append("阴性项目：").append(totalCount - positiveCount).append("个\n");
                        
                        // 设置检测统计文本
                        tvStatistics.setText(statistics.toString());
                    } else {
                        tvStatistics.setText("检测完成");
                    }
                } catch (Exception e) {
                    tvStatistics.setText("检测完成");
                }
                
                // 显示详细结果
                StringBuilder details = new StringBuilder();
                details.append("=== ").append(getLayerDisplayName(detectionLayer)).append("检测详情 ===\n\n");
                details.append(parseAndFormatResult(resultJson, detectionLayer));
                tvDetails.setText(details.toString());
            }
        } else {
            tvStatistics.setText("检测完成");
            tvDetails.setText("Error: resultJson is null");
        }
    }
    
    /**
     * 显示综合检测结果
     */
    private void displayComprehensiveResult() {
        StringBuilder stats = new StringBuilder();
        stats.append("综合检测完成\n\n");
        
        // 应用层统计
        int appPositive = 0, appTotal = 0;
        if (appResultJson != null) {
            try {
                AppLayerDetector.DetectionResult appResult = 
                    AppLayerDetector.DetectionResult.fromJson(appResultJson);
                appPositive = appResult.getPositiveCount();
                appTotal = appResult.getTotalCount();
            } catch (Exception e) {
                // 解析失败
            }
        }
        
        // 系统层统计
        int systemPositive = 0, systemTotal = 0;
        if (systemResultJson != null) {
            try {
                SystemLayerDetector.DetectionResult systemResult = 
                    SystemLayerDetector.DetectionResult.fromJson(systemResultJson);
                systemPositive = systemResult.getPositiveCount();
                systemTotal = systemResult.getTotalCount();
            } catch (Exception e) {
                // 解析失败
            }
        }
        
        // 硬件层统计
        int hardwarePositive = 0, hardwareTotal = 0;
        if (hardwareResultJson != null) {
            try {
                HardwareLayerDetector.DetectionResult hardwareResult = 
                    HardwareLayerDetector.DetectionResult.fromJson(hardwareResultJson);
                hardwarePositive = hardwareResult.getPositiveCount();
                hardwareTotal = hardwareResult.getTotalCount();
            } catch (Exception e) {
                // 解析失败
            }
        }
        
        // 计算总计
        int totalPositive = appPositive + systemPositive + hardwarePositive;
        int totalDetection = appTotal + systemTotal + hardwareTotal;
        float rate = totalDetection > 0 ? (float) totalPositive / totalDetection * 100 : 0;
        
        stats.append(String.format("应用层: %d/%d 项阳性\n", appPositive, appTotal));
        stats.append(String.format("系统层: %d/%d 项阳性\n", systemPositive, systemTotal));
        stats.append(String.format("硬件层: %d/%d 项阳性\n", hardwarePositive, hardwareTotal));
        
        // 时序层统计
        int temporalPositive = 0;
        if (temporalResultJson != null) {
            try {
                org.json.JSONObject temporalJson = new org.json.JSONObject(temporalResultJson);
                boolean isEmulator = temporalJson.optBoolean("isEmulator", false);
                if (isEmulator) {
                    temporalPositive = 1;
                }
            } catch (Exception e) {
                // 解析失败
            }
        }
        stats.append(String.format("时序层: %d/1 项阳性\n", temporalPositive));
        totalPositive += temporalPositive;
        totalDetection += 1;
        rate = totalDetection > 0 ? (float) totalPositive / totalDetection * 100 : 0;
        
        stats.append(String.format("\n总计: %d/%d 项阳性 (%.1f%%)", totalPositive, totalDetection, rate));
        
        tvStatistics.setText(stats.toString());
        
        // 显示详细结果
        StringBuilder details = new StringBuilder();
        details.append("=== 综合检测详细结果 ===\n\n");
        
        if (appResultJson != null) {
            details.append("【应用层检测】\n");
            details.append(parseAndFormatResult(appResultJson, "APP_LAYER"));
            details.append("\n");
        }
        
        if (systemResultJson != null) {
            details.append("【系统层检测】\n");
            details.append(parseAndFormatResult(systemResultJson, "SYSTEM_LAYER"));
            details.append("\n");
        }
        
        if (hardwareResultJson != null) {
            details.append("【硬件层检测】\n");
            details.append(parseAndFormatResult(hardwareResultJson, "HARDWARE_LAYER"));
            details.append("\n");
        }
        
        if (temporalResultJson != null) {
            details.append("【时序层检测】\n");
            details.append(parseTemporalResult(temporalResultJson));
            details.append("\n");
        }
        
        tvDetails.setText(details.toString());
    }
    
    /**
     * 解析并格式化单层检测结果
     * 
     * @param jsonResult JSON格式的检测结果
     * @param layer 检测层类型
     * @return 格式化后的结果字符串
     */
    private String parseAndFormatResult(String jsonResult, String layer) {
        StringBuilder formatted = new StringBuilder();
        
        try {
            org.json.JSONObject json = new org.json.JSONObject(jsonResult);
            
            // 获取基础信息
            boolean isEmulator = json.optBoolean("isEmulator", false);
            int totalCount = json.optInt("totalCount", 0);
            int positiveCount = json.optInt("positiveCount", 0);
            double detectionRateDouble = json.optDouble("detectionRate", json.optDouble("positiveRate", 0.0));
            float detectionRate = (float) detectionRateDouble;
            String confidenceLevel = json.optString("confidenceLevel", "无");
            
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("       ").append(getLayerDisplayName(layer)).append("\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n");
            
            formatted.append("【检测结论】\n");
            formatted.append("判定结果：").append(isEmulator ? "⚠️ 检测到模拟器特征" : "✅ 未检测到明显模拟器特征").append("\n");
            formatted.append("阳性率：").append(String.format("%.1f%%", detectionRate * 100)).append("\n");
            formatted.append("置信度：").append(confidenceLevel).append("\n\n");
            
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【检测项目详情】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            
            // 解析检测项目列表
            if (json.has("detections")) {
                org.json.JSONObject detections = json.getJSONObject("detections");
                
                // 解析检测数据（如果有）
                org.json.JSONObject detectionData = null;
                if (json.has("detectionData")) {
                    detectionData = json.getJSONObject("detectionData");
                }
                
                int index = 1;
                java.util.Iterator<String> keysIterator = detections.keys();
                java.util.List<String> keyList = new java.util.ArrayList<>();
                while (keysIterator.hasNext()) {
                    keyList.add(keysIterator.next());
                }
                
                for (String key : keyList) {
                    boolean positive = detections.optBoolean(key, false);
                    String displayName = formatDetectionName(key);
                    String description = getDetectionDescription(layer, key);
                    
                    formatted.append("\n").append(index).append(". ").append(displayName).append("\n");
                    formatted.append("   ├── 检测结果：").append(positive ? "⚠️ 阳性" : "✅ 阴性").append("\n");
                    formatted.append("   └── 说明：").append(description).append("\n");
                    
                    // 显示检测数据（如果有）
                    if (detectionData != null && detectionData.has(key)) {
                        org.json.JSONObject data = detectionData.getJSONObject(key);
                        formatted.append("   └── 检测数据：");
                        
                        // 根据不同的检测项目显示不同的数据
                        if ("UsageProfileAnomaly".equals(key)) {
                            int contactCount = data.optInt("contactCount", -1);
                            int smsCount = data.optInt("smsCount", -1);
                            int callCount = data.optInt("callCount", -1);
                            boolean isEmulatorAppList = data.optBoolean("isEmulatorAppList", false);
                            
                            StringBuilder dataDetails = new StringBuilder();
                            dataDetails.append("联系人数量：");
                            dataDetails.append(contactCount >= 0 ? contactCount : "无权限");
                            dataDetails.append("，短信数量：");
                            dataDetails.append(smsCount >= 0 ? smsCount : "无权限");
                            dataDetails.append("，通话记录：");
                            dataDetails.append(callCount >= 0 ? callCount : "无权限");
                            dataDetails.append("，模拟器应用匹配：").append(isEmulatorAppList ? "是" : "否");
                            
                            formatted.append(dataDetails.toString()).append("\n");
                        } else {
                            // 对于其他检测项目，显示所有可用数据（不包括threshold）
                            java.util.Iterator<String> dataKeys = data.keys();
                            boolean firstData = true;
                            while (dataKeys.hasNext()) {
                                String dataKey = dataKeys.next();
                                if (!firstData) {
                                    formatted.append("，");
                                }
                                Object value = data.get(dataKey);
                                if (!"result".equals(dataKey) && !"threshold".equals(dataKey)) {
                                    formatted.append(dataKey).append("：").append(value);
                                    firstData = false;
                                }
                            }
                            if (!firstData) {
                                formatted.append("\n");
                            }
                        }
                        
                        // 显示判断条件（如果有）
                        if (data.has("threshold")) {
                            String threshold = data.optString("threshold", "");
                            if (!threshold.isEmpty()) {
                                formatted.append("   └── 判断条件：").append(threshold).append("\n");
                            }
                        }
                    }
                    
                    index++;
                }
            }
            
            formatted.append("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【统计信息】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("• 检测项目总数：").append(totalCount).append(" 个\n");
            formatted.append("• 阳性项目数：").append(positiveCount).append(" 个\n");
            formatted.append("• 阴性项目数：").append(totalCount - positiveCount).append(" 个\n");
            formatted.append("• 阳性率：").append(String.format("%.1f%%", detectionRate * 100)).append("\n");
            formatted.append("• 置信度：").append(confidenceLevel).append("\n\n");
            
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            formatted.append("【综合判定】\n");
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            if (isEmulator) {
                formatted.append("⚠️  该设备被判定为模拟器环境\n\n");
                formatted.append("建议：当前设备存在模拟器特征，\n");
                formatted.append("某些依赖设备真实性检测的应用可能会限制使用。\n");
            } else {
                formatted.append("✅  该设备被判定为真实设备\n\n");
                formatted.append("说明：未检测到明显的模拟器特征，\n");
                formatted.append("设备表现符合真实Android设备的特征。\n");
            }
            formatted.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
            
        } catch (Exception e) {
            formatted.append("解析检测结果时出错：").append(e.getMessage());
            formatted.append("\n原始数据：\n").append(jsonResult);
        }
        
        return formatted.toString();
    }
    
    /**
     * 格式化检测名称（英文转中文）
     */
    private String formatDetectionName(String name) {
        // 应用层检测项目中文名称
        if ("AutomatedInteraction".equals(name)) {
            return "自动化交互检测";
        } else if ("TimeBombBehavior".equals(name)) {
            return "时间炸弹行为检测";
        } else if ("DebuggingEnvironment".equals(name)) {
            return "调试环境检测";
        } else if ("InstallSourceAnomaly".equals(name)) {
            return "安装来源异常检测";
        } else if ("UIEnvironmentAnomaly".equals(name)) {
            return "UI环境异常检测";
        } else if ("BehaviorAnomalies".equals(name)) {
            return "行为异常检测";
        } else if ("UsageProfileAnomaly".equals(name)) {
            return "用户使用特征异常检测";
        } 
        // 系统层检测项目中文名称
        else if ("hasEmulatorFiles".equals(name)) {
            return "模拟器特有文件检测";
        } else if ("hasEmulatorProps".equals(name)) {
            return "模拟器系统属性检测";
        } else if ("hasQemuProps".equals(name)) {
            return "QEMU模拟器特征检测";
        } else if ("hasGenyMotionProps".equals(name)) {
            return "GenyMotion模拟器特征检测";
        } else if ("hasBlueStacksProps".equals(name)) {
            return "BlueStacks模拟器特征检测";
        } 
        // 硬件层检测项目中文名称
        else if ("hasCPUInfo".equals(name)) {
            return "CPU信息检测";
        } else if ("hasCPUCores".equals(name)) {
            return "CPU核心数检测";
        } else if ("hasCPUFreq".equals(name)) {
            return "CPU频率检测";
        } else if ("hasHardwareInfo".equals(name)) {
            return "硬件信息完整性检测";
        } 
        // 默认处理
        else {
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
    }
    
    /**
     * 获取检测项目的中文说明
     */
    private String getDetectionDescription(String layer, String key) {
        // 应用层检测项目说明
        if ("APP_LAYER".equals(layer)) {
            switch (key) {
                case "AutomatedInteraction": return "检测是否存在自动化交互行为。通过分析触摸事件的时间间隔方差和坐标分散度，判断是否为模拟器常用的自动化测试工具（如猴子测试）产生的规律性交互，真实用户的触摸事件通常具有更高的随机性。";
                case "TimeBombBehavior": return "检测应用是否存在时间炸弹行为。通过分析应用安装时间和系统运行时间，判断是否为新安装的模拟器环境，以及是否存在延迟执行的定时任务或代码，模拟器环境通常表现为新安装且运行时间短。";
                case "DebuggingEnvironment": return "检测是否运行在调试环境中。通过检查调试器连接状态、TracerPid字段，以及Xposed、Frida等Hook框架的存在，判断应用是否处于被调试或分析的环境中。";
                case "InstallSourceAnomaly": return "检测应用安装来源是否异常。通过检查应用的安装来源信息，判断是否来自模拟器常用的默认安装渠道，真实设备通常有多样化的应用安装来源。";
                case "UIEnvironmentAnomaly": return "检测UI环境设置是否异常。通过检查屏幕亮度模式、时区设置、ADB调试状态、开发者选项等UI相关设置，判断是否为模拟器默认的环境配置。";
                case "BehaviorAnomalies": return "检测应用行为是否存在异常。通过分析应用的运行行为特征，如CPU使用率、内存占用、网络请求模式等，判断是否符合真实应用的行为模式。";
                case "UsageProfileAnomaly": return "检测用户使用特征是否异常。通过分析联系人数量、短信数量、通话记录数量及应用匹配度，判断用户数据是否异常，模拟器通常表现为数据量少或与默认镜像高度匹配。";
                case "hasEmulatorApps": return "检测是否安装了模拟器相关应用";
                case "hasHookFrameworks": return "检测是否存在Xposed/Magisk等框架";
                case "hasDebuggableApps": return "检测是否存在可调试的应用";
                case "hasTestKeys": return "检测系统是否使用测试密钥签名";
                case "hasInvalidSignatures": return "检测是否存在无效签名的应用";
                case "hasSuspiciousPackages": return "检测是否存在可疑的包名";
                case "hasFridaServer": return "检测是否运行了Frida服务";
                case "hasVirtualApps": return "检测是否安装了虚拟定位/分身应用";
                default: return "应用层安全检测";
            }
        }
        // 系统层检测项目说明
        else if ("SYSTEM_LAYER".equals(layer)) {
            switch (key) {
                case "hasEmulatorFiles": return "检测是否存在模拟器特有的文件。模拟器在系统中会创建特定的文件和目录用于功能实现，如/dev/socket/qemud、/dev/qemu_pipe等，通过检查这些文件的存在性判断是否为模拟器环境。";
                case "hasEmulatorProps": return "检测模拟器相关的系统属性。模拟器在构建时会设置特定的品牌、型号、硬件等系统属性，如包含'emulator'、'generic'、'sdk'、'goldfish'等关键词，通过分析这些属性值判断是否为模拟器环境。";
                case "hasQemuProps": return "检测QEMU模拟器的特征属性。QEMU是Android模拟器的核心技术之一，会在系统属性中留下特定的标识，通过检测这些标识判断是否为QEMU模拟器。";
                case "hasGenyMotionProps": return "检测GenyMotion模拟器特征。GenyMotion是一种常用的Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为GenyMotion模拟器。";
                case "hasBlueStacksProps": return "检测BlueStacks模拟器特征。BlueStacks是一种常用的Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为BlueStacks模拟器。";
                case "hasLeapdroidProps": return "检测Leapdroid模拟器特征。Leapdroid是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Leapdroid模拟器。";
                case "hasAndyProps": return "检测Andy模拟器特征。Andy是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Andy模拟器。";
                case "hasKoplayerProps": return "检测Koplayer模拟器特征。Koplayer是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Koplayer模拟器。";
                case "hasMemuProps": return "检测Memu模拟器特征。Memu是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Memu模拟器。";
                case "hasNoxProps": return "检测Nox模拟器特征。Nox是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Nox模拟器。";
                case "hasLdPlayerProps": return "检测雷电模拟器特征。雷电模拟器是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为雷电模拟器。";
                case "hasXiaoMiProps": return "检测小米模拟器特征。小米模拟器是小米公司开发的Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为小米模拟器。";
                case "hasTiantianProps": return "检测天天模拟器特征。天天模拟器是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为天天模拟器。";
                case "has51模拟器Props": return "检测51模拟器特征。51模拟器是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为51模拟器。";
                case "hasDroid4xProps": return "检测Droid4X模拟器特征。Droid4X是一种Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Droid4X模拟器。";
                case "hasMumuProps": return "检测Mumu模拟器特征。Mumu是网易开发的Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Mumu模拟器。";
                case "hasWin模拟器Props": return "检测Win模拟器特征。Win模拟器是一种基于Windows系统的Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为Win模拟器。";
                case "hasJioPhoneProps": return "检测JioPhone模拟器特征。JioPhone模拟器是为JioPhone设备开发的Android模拟器，会在系统属性中留下特定的标识，通过检测这些标识判断是否为JioPhone模拟器。";
                case "hasRemixOSProps": return "检测RemixOS模拟器特征。RemixOS是一种基于Android的操作系统，会在系统属性中留下特定的标识，通过检测这些标识判断是否为RemixOS模拟器。";
                case "hasX86Props": return "检测X86架构模拟器特征。大多数Android模拟器基于X86架构，会在系统属性中留下特定的标识，通过检测这些标识判断是否为X86架构的模拟器。";
                case "hasChineseLanguage": return "检测系统语言设置。模拟器通常使用默认的系统语言，如英语或中文，通过检查语言设置判断是否为默认配置的模拟器环境。";
                case "hasFakeTimeZone": return "检测时区设置是否异常。模拟器通常使用默认的时区设置，如GMT/UTC，通过检查时区设置是否为默认值判断是否为模拟器环境。";
                case "hasFewSensors": return "检测可用传感器数量。模拟器通常只模拟了部分必要的传感器，可用传感器数量较少，通过检查传感器数量判断是否为模拟器环境。";
                case "hasNoTelephony": return "检测通话功能是否可用。大多数模拟器不支持真实的通话功能，通过检查通话功能的可用性判断是否为模拟器环境。";
                case "hasNoCamera": return "检测相机功能是否可用。模拟器通常不支持真实的相机功能或仅提供虚拟相机，通过检查相机功能的可用性判断是否为模拟器环境。";
                case "hasNoBluetooth": return "检测蓝牙功能是否可用。模拟器通常不支持真实的蓝牙功能，通过检查蓝牙功能的可用性判断是否为模拟器环境。";
                case "hasNoWiFi": return "检测WiFi功能是否可用。模拟器通常不支持真实的WiFi功能或仅提供虚拟WiFi，通过检查WiFi功能的可用性判断是否为模拟器环境。";
                case "hasNoMicrophone": return "检测麦克风功能是否可用。模拟器通常不支持真实的麦克风功能，通过检查麦克风功能的可用性判断是否为模拟器环境。";
                case "hasNoBattery": return "检测电池状态是否正常。模拟器通常不模拟真实的电池状态，通过检查电池状态是否异常判断是否为模拟器环境。";
                case "hasAccelerometer": return "检测加速度计传感器。模拟器可能不模拟或模拟不准确的加速度计传感器，通过检查加速度计传感器的存在和准确性判断是否为模拟器环境。";
                case "hasGyroscope": return "检测陀螺仪传感器。模拟器可能不模拟或模拟不准确的陀螺仪传感器，通过检查陀螺仪传感器的存在和准确性判断是否为模拟器环境。";
                case "hasProximitySensor": return "检测接近传感器。模拟器可能不模拟或模拟不准确的接近传感器，通过检查接近传感器的存在和准确性判断是否为模拟器环境。";
                case "hasLightSensor": return "检测光线传感器。模拟器可能不模拟或模拟不准确的光线传感器，通过检查光线传感器的存在和准确性判断是否为模拟器环境。";
                case "hasBarometerSensor": return "检测气压计传感器。模拟器通常不模拟气压计传感器，通过检查气压计传感器的存在判断是否为模拟器环境。";
                case "hasMagneticFieldSensor": return "检测磁场传感器。模拟器可能不模拟或模拟不准确的磁场传感器，通过检查磁场传感器的存在和准确性判断是否为模拟器环境。";
                case "hasRotationVectorSensor": return "检测旋转矢量传感器。模拟器可能不模拟或模拟不准确的旋转矢量传感器，通过检查旋转矢量传感器的存在和准确性判断是否为模拟器环境。";
                case "hasGameRotationVectorSensor": return "检测游戏旋转矢量传感器。模拟器可能不模拟或模拟不准确的游戏旋转矢量传感器，通过检查游戏旋转矢量传感器的存在和准确性判断是否为模拟器环境。";
                case "hasGeomagneticRotationVectorSensor": return "检测地磁旋转矢量传感器。模拟器可能不模拟或模拟不准确的地磁旋转矢量传感器，通过检查地磁旋转矢量传感器的存在和准确性判断是否为模拟器环境。";
                case "hasSignificantMotionSensor": return "检测显著运动传感器。模拟器通常不模拟显著运动传感器，通过检查显著运动传感器的存在判断是否为模拟器环境。";
                case "hasStepDetectorSensor": return "检测步态检测传感器。模拟器通常不模拟步态检测传感器，通过检查步态检测传感器的存在判断是否为模拟器环境。";
                case "hasStepCounterSensor": return "检测步数统计传感器。模拟器通常不模拟步数统计传感器，通过检查步数统计传感器的存在判断是否为模拟器环境。";
                case "hasHeartRateSensor": return "检测心率传感器。模拟器通常不模拟心率传感器，通过检查心率传感器的存在判断是否为模拟器环境。";
                case "hasPose6DOFSensor": return "检测6自由度姿态传感器。模拟器通常不模拟6自由度姿态传感器，通过检查6自由度姿态传感器的存在判断是否为模拟器环境。";
                case "hasStationaryDetectSensor": return "检测静止检测传感器。模拟器通常不模拟静止检测传感器，通过检查静止检测传感器的存在判断是否为模拟器环境。";
                case "hasMotionDetectSensor": return "检测运动检测传感器。模拟器通常不模拟运动检测传感器，通过检查运动检测传感器的存在判断是否为模拟器环境。";
                case "hasHeartBeatSensor": return "检测心跳传感器。模拟器通常不模拟心跳传感器，通过检查心跳传感器的存在判断是否为模拟器环境。";
                case "hasDynamicSensorMetaData": return "检测动态传感器元数据。模拟器通常不支持动态传感器，通过检查动态传感器元数据判断是否为模拟器环境。";
                case "hasLowRamDevice": return "检测设备内存配置。模拟器通常配置较低的内存，通过检查设备内存配置判断是否为模拟器环境。";
                case "hasFewAppsInstalled": return "检测已安装应用数量。模拟器通常只安装了必要的系统应用，已安装应用数量较少，通过检查应用数量判断是否为模拟器环境。";
                case "hasDefaultApps": return "检测默认应用配置。模拟器通常使用默认的应用配置，通过检查应用配置是否为默认值判断是否为模拟器环境。";
                case "hasAccessibilityServices": return "检测无障碍服务配置。模拟器通常不配置或使用默认的无障碍服务，通过检查无障碍服务配置判断是否为模拟器环境。";
                case "hasIncorrectBuildInfo": return "检测系统构建信息。模拟器的系统构建信息通常包含特定的标识，如'eng'、'test-keys'等，通过检查构建信息判断是否为模拟器环境。";
                case "hasDefaultWallpaper": return "检测壁纸设置。模拟器通常使用默认的系统壁纸，通过检查壁纸设置是否为默认值判断是否为模拟器环境。";
                case "hasIncorrectIMEI": return "检测IMEI是否异常。模拟器通常使用默认的或伪造的IMEI，通过检查IMEI是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIncorrectDeviceID": return "检测设备ID是否异常。模拟器通常使用默认的或伪造的设备ID，通过检查设备ID是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIncorrectAndroidID": return "检测Android ID是否异常。模拟器通常使用默认的或伪造的Android ID，通过检查Android ID是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIncorrectSIMSerial": return "检测SIM序列号是否异常。模拟器通常使用默认的或伪造的SIM序列号，通过检查SIM序列号是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIncorrectSubscriberID": return "检测Subscriber ID是否异常。模拟器通常使用默认的或伪造的Subscriber ID，通过检查Subscriber ID是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIncorrectWiFiMAC": return "检测WiFi MAC地址是否异常。模拟器通常使用默认的或伪造的WiFi MAC地址，通过检查WiFi MAC地址是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIncorrectBluetoothMAC": return "检测蓝牙MAC地址是否异常。模拟器通常使用默认的或伪造的蓝牙MAC地址，通过检查蓝牙MAC地址是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasHardwareIDMismatch": return "检测硬件ID一致性。模拟器的各种硬件ID可能存在不一致的情况，通过检查硬件ID的一致性判断是否为模拟器环境。";
                case "hasIncorrectBuildFingerprint": return "检测Build指纹是否异常。模拟器的Build指纹通常包含特定的标识，通过检查Build指纹是否为模拟器特有的值判断是否为模拟器环境。";
                case "hasIncorrectBuildModel": return "检测Build模型是否异常。模拟器的Build模型通常包含'emulator'、'generic'等关键词，通过检查Build模型判断是否为模拟器环境。";
                case "hasIncorrectBuildManufacturer": return "检测Build制造商是否异常。模拟器的Build制造商通常为'Google'或其他特定值，通过检查Build制造商判断是否为模拟器环境。";
                case "hasIncorrectBuildBrand": return "检测Build品牌是否异常。模拟器的Build品牌通常为'generic'或其他特定值，通过检查Build品牌判断是否为模拟器环境。";
                case "hasIncorrectBuildDevice": return "检测Build设备是否异常。模拟器的Build设备通常包含'emulator'、'generic'等关键词，通过检查Build设备判断是否为模拟器环境。";
                case "hasIncorrectBuildHardware": return "检测Build硬件是否异常。模拟器的Build硬件通常为'goldfish'、'qemu'等特定值，通过检查Build硬件判断是否为模拟器环境。";
                case "hasIncorrectBuildProduct": return "检测Build产品是否异常。模拟器的Build产品通常包含'emulator'、'generic'等关键词，通过检查Build产品判断是否为模拟器环境。";
                case "hasIncorrectBuildBoard": return "检测Build主板是否异常。模拟器的Build主板通常为'goldfish'、'qemu'等特定值，通过检查Build主板判断是否为模拟器环境。";
                case "casehasIncorrectBuildDisplay": return "检测Build显示ID是否异常。模拟器的Build显示ID通常包含特定的标识，通过检查Build显示ID判断是否为模拟器环境。";
                case "hasIncorrectBuildHost": return "检测Build主机名是否异常。模拟器的Build主机名通常为'android-build'或其他特定值，通过检查Build主机名判断是否为模拟器环境。";
                case "hasIncorrectBuildUser": return "检测Build用户名是否异常。模拟器的Build用户名通常为'android-build'或其他特定值，通过检查Build用户名判断是否为模拟器环境。";
                case "hasIncorrectBuildTags": return "检测Build标签是否异常。模拟器的Build标签通常包含'test-keys'、'eng'等关键词，通过检查Build标签判断是否为模拟器环境。";
                case "hasIncorrectBuildType": return "检测Build类型是否异常。模拟器的Build类型通常为'eng'或'debug'，通过检查Build类型判断是否为模拟器环境。";
                case "hasIncorrectBuildBootloader": return "检测Bootloader版本是否异常。模拟器的Bootloader版本通常为'unknown'或其他特定值，通过检查Bootloader版本判断是否为模拟器环境。";
                case "hasIncorrectBuildRadio": return "检测Radio版本是否异常。模拟器的Radio版本通常为'unknown'或其他特定值，通过检查Radio版本判断是否为模拟器环境。";
                case "hasIncorrectBuildSDKVersion": return "检测SDK版本是否异常。模拟器的SDK版本通常为最新版本或特定版本，通过检查SDK版本判断是否为模拟器环境。";
                case "hasIncorrectBuildSecurityPatch": return "检测安全补丁日期是否异常。模拟器的安全补丁日期通常为特定值或格式异常，通过检查安全补丁日期判断是否为模拟器环境。";
                case "hasIncorrectBuildKernel": return "检测内核版本是否异常。模拟器的内核版本通常包含特定的标识，如'qemu'、'emulator'等，通过检查内核版本判断是否为模拟器环境。";
                case "hasIncorrectBuildUptime": return "检测系统运行时间是否异常。模拟器通常运行时间较短，通过检查系统运行时间判断是否为新启动的模拟器环境。";
                case "hasIncorrectBuildIdleTimer": return "检测空闲计时器是否异常。模拟器的空闲计时器可能不准确或为默认值，通过检查空闲计时器判断是否为模拟器环境。";
                default: return "系统层安全检测";
            }
        }
        // 硬件层检测项目说明
        else if ("HARDWARE_LAYER".equals(layer)) {
            switch (key) {
                case "hasCPUInfo": return "检测CPU信息是否真实。模拟器的CPU信息通常包含特定的标识，如'goldfish'、'qemu'等，通过检查CPU信息中的关键词判断是否为模拟器环境。";
                case "hasCPUCores": return "检测CPU核心数是否合理。模拟器通常只模拟了1-2个CPU核心，通过检查CPU核心数判断是否为模拟器环境。";
                case "hasCPUFreq": return "检测CPU频率是否正常。模拟器的CPU频率通常与真实设备不同，且可能不支持动态频率调整，通过检查CPU频率判断是否为模拟器环境。";
                case "hasHardwareInfo": return "检测硬件信息是否完整。模拟器通常只模拟了部分必要的硬件组件，硬件信息可能不完整，通过检查硬件信息的完整性判断是否为模拟器环境。";
                case "hasDeviceInfo": return "检测设备信息是否正常。模拟器的设备信息通常包含特定的标识，如'generic'、'emulator'等，通过检查设备信息判断是否为模拟器环境。";
                case "hasModelInfo": return "检测型号信息是否正常。模拟器的型号信息通常为'Android SDK built for x86'等特定值，通过检查型号信息判断是否为模拟器环境。";
                case "hasManufacturerInfo": return "检测制造商信息是否正常。模拟器的制造商信息通常为'Google'或其他特定值，通过检查制造商信息判断是否为模拟器环境。";
                case "hasBrandInfo": return "检测品牌信息是否正常。模拟器的品牌信息通常为'generic'或其他特定值，通过检查品牌信息判断是否为模拟器环境。";
                case "hasProductInfo": return "检测产品信息是否正常。模拟器的产品信息通常包含'generic'、'sdk'等关键词，通过检查产品信息判断是否为模拟器环境。";
                case "hasBoardInfo": return "检测主板信息是否正常。模拟器的主板信息通常为'goldfish'、'qemu'等特定值，通过检查主板信息判断是否为模拟器环境。";
                case "hasHardwareInfo2": return "检测硬件信息是否正常。通过检查硬件信息的一致性和完整性，判断是否为模拟器环境。";
                case "hasSerialInfo": return "检测序列号是否正常。模拟器通常使用默认的或伪造的序列号，通过检查序列号是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasIDInfo": return "检测ID信息是否正常。模拟器的各种ID信息（如IMEI、MEID、Serial Number等）通常为默认值或伪造值，通过检查ID信息的真实性判断是否为模拟器环境。";
                case "hasFingerprintInfo": return "检测指纹信息是否真实。模拟器通常不支持或使用虚拟的指纹识别功能，通过检查指纹信息的真实性判断是否为模拟器环境。";
                case "hasBootInfo": return "检测启动信息是否正常。模拟器的启动信息通常包含特定的标识，通过检查启动信息判断是否为模拟器环境。";
                case "hasDisplayInfo": return "检测显示信息是否正常。模拟器的显示信息通常为固定值或格式异常，通过检查显示信息判断是否为模拟器环境。";
                case "hasBuildInfo": return "检测构建信息是否正常。模拟器的构建信息通常包含'test-keys'、'eng'等关键词，通过检查构建信息判断是否为模拟器环境。";
                case "hasBuildID": return "检测Build ID是否正常。模拟器的Build ID通常为特定值或格式异常，通过检查Build ID判断是否为模拟器环境。";
                case "hasTypeInfo": return "检测类型信息是否正常。模拟器的类型信息通常为'debug'或'eng'，通过检查类型信息判断是否为模拟器环境。";
                case "hasTagsInfo": return "检测标签信息是否正常。模拟器的标签信息通常包含'test-keys'、'release-keys'等关键词，通过检查标签信息判断是否为模拟器环境。";
                case "hasIMEI": return "检测IMEI是否真实。模拟器通常使用默认的或伪造的IMEI，如'000000000000000'，通过检查IMEI是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasDeviceID": return "检测设备ID是否真实。模拟器通常使用默认的或伪造的设备ID，通过检查设备ID是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasAndroidID": return "检测Android ID是否真实。模拟器通常使用默认的或伪造的Android ID，通过检查Android ID是否为默认值或格式异常判断是否为模拟器环境。";
                case "hasSIMInfo": return "检测SIM卡信息是否真实。模拟器通常不支持或使用虚拟的SIM卡，通过检查SIM卡信息的真实性判断是否为模拟器环境。";
                case "hasNetworkInfo": return "检测网络信息是否真实。模拟器的网络信息通常包含虚拟网络接口的标识，如'eth'、'br'等，通过检查网络信息判断是否为模拟器环境。";
                case "hasWiFiInfo": return "检测WiFi信息是否真实。模拟器的WiFi信息通常包含虚拟WiFi接口的标识，通过检查WiFi信息判断是否为模拟器环境。";
                case "hasBluetoothInfo": return "检测蓝牙信息是否真实。模拟器通常不支持或使用虚拟的蓝牙功能，通过检查蓝牙信息判断是否为模拟器环境。";
                case "hasGPUInfo": return "检测GPU信息是否真实。模拟器的GPU信息通常包含'SwiftShader'、'Google'等软件渲染器的标识，通过检查GPU信息判断是否为模拟器环境。";
                case "hasGPUVersion": return "检测GPU版本是否真实。模拟器的GPU版本通常与真实设备不同，通过检查GPU版本判断是否为模拟器环境。";
                case "hasGPURenderer": return "检测GPU渲染器是否真实。模拟器通常使用软件渲染器，如'SwiftShader'，通过检查GPU渲染器判断是否为模拟器环境。";
                case "hasOpenGLVersion": return "检测OpenGL版本是否真实。模拟器的OpenGL版本通常与真实设备不同，通过检查OpenGL版本判断是否为模拟器环境。";
                case "hasScreenSize": return "检测屏幕尺寸是否真实。模拟器的屏幕尺寸通常为固定值，通过检查屏幕尺寸判断是否为模拟器环境。";
                case "hasScreenDensity": return "检测屏幕密度是否真实。模拟器的屏幕密度通常为固定值，通过检查屏幕密度判断是否为模拟器环境。";
                case "hasScreenResolution": return "检测屏幕分辨率是否真实。模拟器的屏幕分辨率通常为固定值，通过检查屏幕分辨率判断是否为模拟器环境。";
                case "hasScreenOrientation": return "检测屏幕方向是否正常。模拟器的屏幕方向通常为默认值，通过检查屏幕方向判断是否为模拟器环境。";
                case "hasScreenRefreshRate": return "检测屏幕刷新率是否真实。模拟器的屏幕刷新率通常与真实设备不同，通过检查屏幕刷新率判断是否为模拟器环境。";
                case "hasTouchScreen": return "检测触摸屏是否真实。模拟器通常使用鼠标或键盘模拟触摸操作，通过检查触摸屏的真实性判断是否为模拟器环境。";
                case "hasInputDevices": return "检测输入设备是否真实。模拟器通常使用虚拟的输入设备，通过检查输入设备的真实性判断是否为模拟器环境。";
                case "hasKeyboard": return "检测键盘设备是否真实。模拟器的键盘设备通常为虚拟键盘，通过检查键盘设备的真实性判断是否为模拟器环境。";
                case "hasMouse": return "检测鼠标设备是否真实。模拟器通常支持鼠标操作，通过检查鼠标设备的存在判断是否为模拟器环境。";
                case "hasJoystick": return "检测游戏手柄是否真实。模拟器通常支持游戏手柄操作，通过检查游戏手柄的存在判断是否为模拟器环境。";
                case "hasTrackball": return "检测轨迹球是否真实。模拟器通常不模拟轨迹球设备，通过检查轨迹球设备的存在判断是否为模拟器环境。";
                case "hasDpad": return "检测方向键是否真实。模拟器通常不模拟方向键设备，通过检查方向键设备的存在判断是否为模拟器环境。";
                case "hasGamepad": return "检测游戏手柄是否真实。模拟器通常支持游戏手柄操作，通过检查游戏手柄设备的存在判断是否为模拟器环境。";
                case "hasVibrator": return "检测振动器是否真实。模拟器通常不支持或使用虚拟的振动器，通过检查振动器的真实性判断是否为模拟器环境。";
                case "hasLightSensor": return "检测光线传感器是否真实。模拟器通常不模拟或使用虚拟的光线传感器，通过检查光线传感器的真实性判断是否为模拟器环境。";
                case "hasProximitySensor2": return "检测接近传感器是否真实。模拟器通常不模拟或使用虚拟的接近传感器，通过检查接近传感器的真实性判断是否为模拟器环境。";
                case "hasTemperatureSensor": return "检测温度传感器是否真实。模拟器通常不模拟温度传感器，通过检查温度传感器的存在判断是否为模拟器环境。";
                case "hasBatteryStatus": return "检测电池状态是否真实。模拟器通常不模拟真实的电池状态，通过检查电池状态的真实性判断是否为模拟器环境。";
                case "hasBatteryHealth": return "检测电池健康状态是否真实。模拟器通常不模拟电池健康状态，通过检查电池健康状态的真实性判断是否为模拟器环境。";
                case "hasBatteryTechnology": return "检测电池技术是否真实。模拟器的电池技术通常为默认值，通过检查电池技术的真实性判断是否为模拟器环境。";
                case "hasBatteryVoltage": return "检测电池电压是否真实。模拟器的电池电压通常为默认值，通过检查电池电压的真实性判断是否为模拟器环境。";
                case "hasAudioInfo": return "检测音频信息是否真实。模拟器通常不支持或使用虚拟的音频功能，通过检查音频信息的真实性判断是否为模拟器环境。";
                case "hasMicrophoneInfo": return "检测麦克风信息是否真实。模拟器通常不支持或使用虚拟的麦克风功能，通过检查麦克风信息的真实性判断是否为模拟器环境。";
                case "hasCameraInfo": return "检测相机信息是否真实。模拟器通常不支持或使用虚拟的相机功能，通过检查相机信息的真实性判断是否为模拟器环境。";
                case "hasFlashInfo": return "检测闪光灯信息是否真实。模拟器通常不支持闪光灯功能，通过检查闪光灯信息的真实性判断是否为模拟器环境。";
                case "hasMediaInfo": return "检测媒体信息是否真实。模拟器的媒体信息通常与真实设备不同，通过检查媒体信息判断是否为模拟器环境。";
                case "hasUsbInfo": return "检测USB信息是否真实。模拟器通常不支持真实的USB设备连接，通过检查USB信息的真实性判断是否为模拟器环境。";
                case "hasWiFiDirectInfo": return "检测WiFi直连信息是否真实。模拟器通常不支持WiFi直连功能，通过检查WiFi直连信息的真实性判断是否为模拟器环境。";
                case "hasBluetoothLEInfo": return "检测蓝牙LE信息是否真实。模拟器通常不支持或使用虚拟的蓝牙LE功能，通过检查蓝牙LE信息的真实性判断是否为模拟器环境。";
                case "hasScrollerInfo": return "检测滚动器是否真实。模拟器的滚动器行为可能与真实设备不同，通过检查滚动器信息判断是否为模拟器环境。";
                case "hasLauncherInfo": return "检测启动器信息是否真实。模拟器的启动器信息通常为默认值，通过检查启动器信息判断是否为模拟器环境。";
                case "hasPowerInfo": return "检测电源信息是否真实。模拟器的电源管理行为可能与真实设备不同，通过检查电源信息判断是否为模拟器环境。";
                case "hasContextInfo": return "检测上下文信息是否真实。模拟器的上下文信息可能与真实设备不同，通过检查上下文信息判断是否为模拟器环境。";
                case "hasWindowInfo": return "检测窗口信息是否真实。模拟器的窗口系统可能与真实设备不同，通过检查窗口信息判断是否为模拟器环境。";
                case "hasDisplayMetrics": return "检测显示指标是否真实。模拟器的显示指标通常为固定值，通过检查显示指标判断是否为模拟器环境。";
                case "hasConfigurationInfo": return "检测配置信息是否真实。模拟器的配置信息通常为默认值，通过检查配置信息判断是否为模拟器环境。";
                case "hasSupportedABIs": return "检测支持的ABI是否真实。模拟器通常支持X86架构的ABI，通过检查支持的ABI判断是否为模拟器环境。";
                case "hasGLVersion": return "检测GL版本是否真实。模拟器的GL版本通常与真实设备不同，通过检查GL版本判断是否为模拟器环境。";
                case "hasGLExtensions": return "检测GL扩展是否真实。模拟器的GL扩展可能与真实设备不同，通过检查GL扩展判断是否为模拟器环境。";
                case "hasGLRenderers": return "检测GL渲染器是否真实。模拟器通常使用软件GL渲染器，通过检查GL渲染器判断是否为模拟器环境。";
                case "hasGLVendor": return "检测GL厂商是否真实。模拟器的GL厂商通常为'Google'或其他特定值，通过检查GL厂商判断是否为模拟器环境。";
                default: return "硬件层安全检测";
            }
        }
        
        return "安全检测项目";
    }
    
    /**
     * 获取检测层显示名称
     * 
     * @param layer 检测层类型
     * @return 显示名称
     */
    private String getLayerDisplayName(String layer) {
        if (layer == null) return "检测结果";
        
        switch (layer) {
            case "APP_LAYER":
                return "应用层检测结果";
            case "SYSTEM_LAYER":
                return "系统层检测结果";
            case "HARDWARE_LAYER":
                return "硬件层检测结果";
            case "ALL":
                return "综合检测结果";
            default:
                return "检测结果";
        }
    }
    
    /**
     * 设置按钮点击事件
     */
    private void setupListeners() {
        btnBack.setOnClickListener(v -> {
            finish();
        });
        
        btnReDetect.setOnClickListener(v -> {
            Toast.makeText(this, "点击主界面的检测按钮重新检测", Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}
