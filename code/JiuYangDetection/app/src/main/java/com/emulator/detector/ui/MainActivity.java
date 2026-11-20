package com.emulator.detector.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.List;
import android.os.Build;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.emulator.detector.applayer.AppLayerDetector;
import com.emulator.detector.applayer.QuickTemporalTraceDetector;
import com.emulator.detector.hardwarelayer.HardwareLayerDetector;
import com.emulator.detector.systemlayer.SystemLayerDetector;
import com.emulator.detector.EmulatorDetectorManager;
import com.emulator.detector.util.DetectionLogCollector;
import com.emulator.detector.R;

/**
 * 主活动 - 模拟器检测应用入口界面
 * 
 * <p>提供简约风格的检测选择界面，用户可以选择：</p>
 * <ul>
 *   <li>应用层检测 - 检测应用层面的模拟器特征</li>
 *   <li>系统层检测 - 检测系统层面的模拟器特征</li>
 *   <li>硬件层检测 - 检测硬件层面的模拟器特征</li>
 *   <li>综合检测 - 检测所有层面的模拟器特征</li>
 * </ul>
 * 
 * <h2>界面特点：</h2>
 * <ul>
 *   <li>简约设计 - 清晰的卡片式布局</li>
 *   <li>直观操作 - 易于理解的按钮选项</li>
 *   <li>实时反馈 - 检测进度和结果提示</li>
 * </ul>
 * 
 * @author JiuYang
 * @version 1.0.0
 */
public class MainActivity extends AppCompatActivity {
   // 日志标签
    private static final String TAG = "MainActivity";
    private static final String PERMISSION_LAYER = "PermissionLayer";
    
    // 运行时权限请求码
    private static final int PERMISSIONS_REQUEST_CODE = 100;
    
    // 需要请求的权限列表
    private static final String[] REQUIRED_PERMISSIONS = {
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_SMS,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    };
    
    // Android 13+ 新增的媒体权限
    private static final String[] MEDIA_PERMISSIONS = {
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VIDEO",
        "android.permission.READ_MEDIA_AUDIO"
    };
    
    // Android 12及以下的存储权限
    private static final String[] STORAGE_PERMISSIONS = {
        Manifest.permission.READ_EXTERNAL_STORAGE
    };
    
    // UI组件
    private Button btnAppLayer;
    private Button btnSystemLayer;
    private Button btnHardwareLayer;
    private Button btnTemporalTrace;
    private Button btnComprehensive;
    private Button btnViewLogs;
    private ProgressBar progressBar;
    private TextView tvStatus;
    private TextView tvTitle;
    
    // 日志收集器
    private final DetectionLogCollector logCollector = DetectionLogCollector.getInstance();
    
    // 检测管理器（使用静态方法，无需实例化）
    private static final EmulatorDetectorManager detectorManager = null;
    
    // 当前要执行的检测层
    private EmulatorDetectorManager.DetectionLayer pendingDetectionLayer;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        initViews();
        setupListeners();
        
        tvStatus.setText("就绪，请选择检测类型");
        
        // 在应用启动时延迟一下再请求权限，确保界面已经完全加载
        new Handler().postDelayed(() -> {
            requestAllPermissions();
        }, 100);
    }
    
    /**
     * 检查并请求所有必要的权限
     */
    private void requestAllPermissions() {
        List<String> missingPermissions = new ArrayList<>();
        
        // 检查基本权限
        for (String permission : REQUIRED_PERMISSIONS) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                missingPermissions.add(permission);
                logCollector.w(PERMISSION_LAYER, TAG, "缺少权限：" + permission);
            }
        }
        
        // 根据Android版本添加存储/媒体权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ 使用新的媒体权限
            for (String permission : MEDIA_PERMISSIONS) {
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    missingPermissions.add(permission);
                    logCollector.w(PERMISSION_LAYER, TAG, "缺少权限：" + permission);
                }
            }
        } else {
            // Android 12及以下使用旧的存储权限
            for (String permission : STORAGE_PERMISSIONS) {
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    missingPermissions.add(permission);
                    logCollector.w(PERMISSION_LAYER, TAG, "缺少权限：" + permission);
                }
            }
        }
        
        // 请求所有缺失的权限
        if (!missingPermissions.isEmpty()) {
            logCollector.d(PERMISSION_LAYER, TAG, "请求缺失的权限：" + missingPermissions);
            ActivityCompat.requestPermissions(
                this,
                missingPermissions.toArray(new String[0]),
                PERMISSIONS_REQUEST_CODE
            );
        } else {
            logCollector.d(PERMISSION_LAYER, TAG, "所有必要权限已授予");
        }
    }
    
    /**
     * 检查所有必要权限是否已授予
     * @return 是否所有必要权限都已授予
     */
    private boolean areAllPermissionsGranted() {
        // 检查基本权限
        for (String permission : REQUIRED_PERMISSIONS) {
            // 暂时跳过READ_CALL_LOG权限的检查，因为它可能导致权限请求失败
            if (permission.equals(Manifest.permission.READ_CALL_LOG)) {
                continue;
            }
            
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                logCollector.w(PERMISSION_LAYER, TAG, "权限未授予：" + permission);
                return false;
            }
        }
        
        // 根据Android版本检查存储/媒体权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ 检查媒体权限
            for (String permission : MEDIA_PERMISSIONS) {
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    logCollector.w(PERMISSION_LAYER, TAG, "权限未授予：" + permission);
                    return false;
                }
            }
        } else {
            // Android 12及以下检查存储权限
            for (String permission : STORAGE_PERMISSIONS) {
                if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                    logCollector.w(PERMISSION_LAYER, TAG, "权限未授予：" + permission);
                    return false;
                }
            }
        }
        
        logCollector.d(PERMISSION_LAYER, TAG, "所有必要权限已授予");
        return true;
    }
    
    /**
     * 初始化视图组件
     */
    private void initViews() {
        tvTitle = findViewById(R.id.tv_title);
        tvStatus = findViewById(R.id.tv_status);
        progressBar = findViewById(R.id.progress_bar);
        
        btnAppLayer = findViewById(R.id.btn_app_layer);
        btnSystemLayer = findViewById(R.id.btn_system_layer);
        btnHardwareLayer = findViewById(R.id.btn_hardware_layer);
        btnTemporalTrace = findViewById(R.id.btn_temporal_trace);
        btnComprehensive = findViewById(R.id.btn_comprehensive);
        btnViewLogs = findViewById(R.id.btn_view_logs);
        
        // 使用静态方法，无需实例化
    }
    
    /**
     * 设置点击事件监听器
     */
    private void setupListeners() {
        // 应用层检测按钮
        btnAppLayer.setOnClickListener(v -> {
            showDetectionConfirmation(
                EmulatorDetectorManager.DetectionLayer.APP_LAYER,
                "应用层检测",
                "将检测7种应用层模拟器特征，包括：\n\n" +
                "• 自动化交互行为检测\n" +
                "• 特殊应用安装检测\n" +
                "• 传感器数据检测\n" +
                "• 设备标识符检测\n" +
                "• 应用环境检测\n" +
                "• 运行时特征检测\n" +
                "• 性能特征检测"
            );
        });
        
        // 系统层检测按钮
        btnSystemLayer.setOnClickListener(v -> {
            showDetectionConfirmation(
                EmulatorDetectorManager.DetectionLayer.SYSTEM_LAYER,
                "系统层检测",
                "将检测17种系统层模拟器特征，包括：\n\n" +
                "• 模拟器特有属性检测\n" +
                "• 系统构建标识检测\n" +
                "• 硬件信息检测\n" +
                "• 系统特征检测\n" +
                "• 进程和环境检测\n" +
                "• 文件系统特征检测\n" +
                "• 网络配置检测\n" +
                "• 系统服务检测\n" +
                "• 已知模拟器检测\n" +
                "• 系统完整性检测"
            );
        });
        
        // 硬件层检测按钮
        btnHardwareLayer.setOnClickListener(v -> {
            showDetectionConfirmation(
                EmulatorDetectorManager.DetectionLayer.HARDWARE_LAYER,
                "硬件层检测",
                "将检测11种硬件层模拟器特征，包括：\n\n" +
                "• 内存对齐访问检测\n" +
                "• 传感器数据统计检测\n" +
                "• 电源与电池状态检测\n" +
                "• CPU架构检测\n" +
                "• 时序分析检测\n" +
                "• 网络硬件检测\n" +
                "• GPU渲染检测\n" +
                "• 温度传感器检测\n" +
                "• 压力传感器检测\n" +
                "• GPS位置检测"
            );
        });
        
        // 使用痕迹时序检测按钮
        btnTemporalTrace.setOnClickListener(v -> {
            showTemporalTraceConfirmation();
        });
        
        // 综合检测按钮
        btnComprehensive.setOnClickListener(v -> {
            showDetectionConfirmation(
                EmulatorDetectorManager.DetectionLayer.ALL,
                "综合检测",
                "将一次性检测所有三个层面的模拟器特征：\n\n" +
                "• 应用层：7种检测方法\n" +
                "• 系统层：17种检测方法\n" +
                "• 硬件层：11种检测方法\n" +
                "• 时序层：1种检测方法\n\n" +
                "总计：36种检测方法\n\n" +
                "这是最全面的检测方式，但耗时相对较长。"
            );
        });
        
        // 查看日志按钮
        btnViewLogs.setOnClickListener(v -> {
            showLogsDialog();
        });
    }
    
    /**
     * 显示检测确认对话框
     * 
     * @param layer 检测层类型
     * @param title 对话框标题
     * @param message 对话框内容
     */
    private void showDetectionConfirmation(
            EmulatorDetectorManager.DetectionLayer layer,
            String title,
            String message) {
        
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("开始检测", (dialog, which) -> {
                performDetection(layer);
            })
            .setNegativeButton("取消", null)
            .show();
    }
    
    /**
     * 显示使用痕迹时序检测确认对话框
     */
    private void showTemporalTraceConfirmation() {
        new AlertDialog.Builder(this)
            .setTitle("使用痕迹时序检测")
            .setMessage("将检测4种时序痕迹特征，包括：\n\n" +
            "• 应用安装时间过度集中检测\n" +
            "• 安装时间逻辑错误检测\n" +
            "• 运行时间长但数据少检测\n" +
            "• 运行时间短但数据多检测\n\n" +
            "该检测通过分析应用安装时间分布和设备运行时间与数据量的关系来识别仿真环境。")
            .setPositiveButton("开始检测", (dialog, which) -> {
                performTemporalTraceDetection();
            })
            .setNegativeButton("取消", null)
            .show();
    }
    
    /**
     * 执行检测
     * 
     * @param layer 检测层类型
     */
    private void performDetection(EmulatorDetectorManager.DetectionLayer layer) {
        // 保存当前要执行的检测层
        pendingDetectionLayer = layer;
        
        // 检查权限
        if (!areAllPermissionsGranted()) {
            // 如果权限未授予，请求权限
            requestAllPermissions();
            return;
        }
        
        // 权限已授予，执行检测
        setLoadingState(true);
        
        tvStatus.setText("正在执行" + layer.getDisplayName() + "...");
        
        // 在子线程中执行检测
        new Thread(() -> {
            try {
                // 执行检测
                EmulatorDetectorManager.ComprehensiveResult result = 
                    EmulatorDetectorManager.detectByLayer(MainActivity.this, layer);
                
                // 如果是综合检测，保存详细数据集
                final String[] filePath = new String[1];
                if (layer == EmulatorDetectorManager.DetectionLayer.ALL) {
                    filePath[0] = EmulatorDetectorManager.saveDetailedDatasetToFile(MainActivity.this);
                }
                
                // 跳转到结果页面
                runOnUiThread(() -> {
                    navigateToResult(result);
                    
                    // 如果是综合检测，显示保存路径
                    if (layer == EmulatorDetectorManager.DetectionLayer.ALL) {
                        if (filePath[0] != null) {
                            showSavePathDialog(filePath[0]);
                            android.util.Log.d("MainActivity", "检测报告保存路径: " + filePath[0]);
                        } else {
                            Toast.makeText(MainActivity.this, "检测报告保存失败", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
                
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, "检测失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                    setLoadingState(false);
                    tvStatus.setText("检测失败，请重试");
                });
            }
        }).start();
    }
    
    /**
     * 显示保存路径对话框
     * 
     * @param filePath 文件保存路径
     */
    private void showSavePathDialog(String filePath) {
        String reportsDir = EmulatorDetectorManager.getReportsDirectory(this);
        String fileName = filePath.substring(filePath.lastIndexOf("/") + 1);
        
        new android.app.AlertDialog.Builder(this)
            .setTitle("检测报告已保存")
            .setMessage("文件名称：" + fileName + "\n\n" +
                       "保存目录：\n" + reportsDir + "\n\n" +
                       "完整路径：\n" + filePath)
            .setPositiveButton("确定", null)
            .setNeutralButton("复制路径", (dialog, which) -> {
                android.content.ClipboardManager clipboard = 
                    (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("文件路径", filePath);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "路径已复制到剪贴板", Toast.LENGTH_SHORT).show();
            })
            .show();
    }
    
    /**
     * 显示检测日志对话框
     */
    private void showLogsDialog() {
        if (logCollector.isEmpty()) {
            Toast.makeText(this, "暂无检测日志", Toast.LENGTH_SHORT).show();
            return;
        }
        
        StringBuilder logMessage = new StringBuilder();
        
        // 按检测层分组显示
        logMessage.append("===== 权限层日志 =====\n");
        for (DetectionLogCollector.LogEntry entry : logCollector.getLogsByLayer("PermissionLayer")) {
            logMessage.append(entry.toString()).append("\n");
        }
        
        logMessage.append("\n===== 应用层日志 =====\n");
        for (DetectionLogCollector.LogEntry entry : logCollector.getLogsByLayer("AppLayer")) {
            logMessage.append(entry.toString()).append("\n");
        }
        
        logMessage.append("\n===== 系统层日志 =====\n");
        for (DetectionLogCollector.LogEntry entry : logCollector.getLogsByLayer("SystemLayer")) {
            logMessage.append(entry.toString()).append("\n");
        }
        
        logMessage.append("\n===== 硬件层日志 =====\n");
        for (DetectionLogCollector.LogEntry entry : logCollector.getLogsByLayer("HardwareLayer")) {
            logMessage.append(entry.toString()).append("\n");
        }
        
        logMessage.append("\n===== 时序层日志 =====\n");
        for (DetectionLogCollector.LogEntry entry : logCollector.getLogsByLayer("TemporalLayer")) {
            logMessage.append(entry.toString()).append("\n");
        }
        
        // 创建可滚动的文本视图
        TextView textView = new TextView(this);
        textView.setText(logMessage.toString());
        textView.setPadding(16, 16, 16, 16);
        textView.setTextSize(12);
        
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(textView);
        
        new AlertDialog.Builder(this)
            .setTitle("检测日志")
            .setView(scrollView)
            .setPositiveButton("确定", null)
            .setNeutralButton("复制日志", (dialog, which) -> {
                android.content.ClipboardManager clipboard = 
                    (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("检测日志", logMessage.toString());
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "日志已复制到剪贴板", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("清除日志", (dialog, which) -> {
                logCollector.clear();
                Toast.makeText(this, "日志已清除", Toast.LENGTH_SHORT).show();
            })
            .show();
    }
    
    /**
     * 处理权限请求结果
     */
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            boolean allGranted = true;
            List<String> grantedPermissions = new ArrayList<>();
            List<String> deniedPermissions = new ArrayList<>();
            
            // 检查所有权限是否都已授予
            for (int i = 0; i < permissions.length; i++) {
                if (grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                    grantedPermissions.add(permissions[i]);
                } else {
                    deniedPermissions.add(permissions[i]);
                    allGranted = false;
                }
            }
            
            // 记录权限结果
            if (!grantedPermissions.isEmpty()) {
                logCollector.d(PERMISSION_LAYER, TAG, "已授予的权限：" + grantedPermissions);
            }
            if (!deniedPermissions.isEmpty()) {
                logCollector.w(PERMISSION_LAYER, TAG, "被拒绝的权限：" + deniedPermissions);
            }
            
            if (allGranted) {
                logCollector.d(PERMISSION_LAYER, TAG, "所有请求的权限都已授予");
                // 权限已授予，继续执行之前的检测
                if (pendingDetectionLayer != null) {
                    performDetection(pendingDetectionLayer);
                    pendingDetectionLayer = null;
                }
            } else {
                logCollector.w(PERMISSION_LAYER, TAG, "部分权限未授予，某些检测项可能无法正常工作");
                // 权限未授予，显示提示
                Toast.makeText(
                    this,
                    "部分权限未授予，某些检测项可能无法正常工作",
                    Toast.LENGTH_LONG
                ).show();
            }
        }
    }
    
    /**
     * 执行使用痕迹时序检测
     */
    private void performTemporalTraceDetection() {
        // 检查权限
        if (!areAllPermissionsGranted()) {
            // 如果权限未授予，请求权限
            // 时序检测不依赖于所有权限，所以不保存pendingDetectionLayer
            requestAllPermissions();
            
            // 即使权限未授予，也继续执行检测（因为时序检测可能不需要所有权限）
            Toast.makeText(this, "部分权限未授予，某些检测项可能无法正常工作", Toast.LENGTH_LONG).show();
        }
        
        setLoadingState(true);
        
        tvStatus.setText("正在检测使用痕迹时序特征...");
        
        new Thread(() -> {
            try {
                QuickTemporalTraceDetector detector = new QuickTemporalTraceDetector(MainActivity.this);
                QuickTemporalTraceDetector.DetectionResult result = detector.detect();
                
                runOnUiThread(() -> {
                    navigateToTemporalResult(result);
                });
                
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "时序检测失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
                    setLoadingState(false);
                    tvStatus.setText("检测失败，请重试");
                });
            }
        }).start();
    }
    
    // /**
    //  * 执行综合检测
    //  */
    // private void performComprehensiveDetection() {
    //     setLoadingState(true);
        
    //     tvStatus.setText("正在进行综合检测...");
        
    //     new Thread(() -> {
    //         try {
    //             EmulatorDetectorManager.ComprehensiveResult result = 
    //                 EmulatorDetectorManager.detectAll(this);
                
    //             String filePath = EmulatorDetectorManager.saveDetailedDatasetToFile(this);
                
    //             runOnUiThread(() -> {
    //                 navigateToResult(result);
                    
    //                 if (filePath != null) {
    //                     showSavePathDialog(filePath);
    //                     android.util.Log.d("MainActivity", "检测报告保存路径: " + filePath);
    //                 } else {
    //                     Toast.makeText(this, "检测报告保存失败", Toast.LENGTH_SHORT).show();
    //                 }
    //             });
                
    //         } catch (Exception e) {
    //             runOnUiThread(() -> {
    //                 Toast.makeText(this, "综合检测失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
    //                 setLoadingState(false);
    //                 tvStatus.setText("检测失败，请重试");
    //             });
    //         }
    //     }).start();
    // }
    
    /**
     * 跳转到结果页面
     * 
     * @param result 检测结果
     */
    private void navigateToResult(EmulatorDetectorManager.ComprehensiveResult result) {
        setLoadingState(false);
        
        Intent intent = new Intent(this, ResultActivity.class);
        intent.putExtra("detection_layer", result.layer.name());
        intent.putExtra("detection_time", result.detectionTime);
        intent.putExtra("is_emulator", result.isEmulator);
        
        // 将结果对象转换为JSON字符串传递
        if (result.result instanceof EmulatorDetectorManager.AllLayersResult) {
            // 综合结果
            intent.putExtra("result_type", "comprehensive");
            EmulatorDetectorManager.AllLayersResult allResult = 
                (EmulatorDetectorManager.AllLayersResult) result.result;
            
            // 使用 getter 方法访问各层结果
            if (allResult.getAppResult() != null) {
                intent.putExtra("app_result", allResult.getAppResult().getSummary());
            }
            if (allResult.getSystemResult() != null) {
                intent.putExtra("system_result", allResult.getSystemResult().getSummary());
            }
            if (allResult.getHardwareResult() != null) {
                intent.putExtra("hardware_result", allResult.getHardwareResult().getSummary());
            }
            if (allResult.getTemporalResult() != null) {
                intent.putExtra("temporal_result", allResult.getTemporalResult().getSummary());
            }
            
        } else {
            // 单层结果
            intent.putExtra("result_type", "single");
            // 使用toJson()方法获取JSON格式的字符串
            String jsonResult = "";
            if (result.result instanceof AppLayerDetector.DetectionResult) {
                jsonResult = ((AppLayerDetector.DetectionResult) result.result).toJson();
            } else if (result.result instanceof SystemLayerDetector.DetectionResult) {
                jsonResult = ((SystemLayerDetector.DetectionResult) result.result).toJson();
            } else if (result.result instanceof HardwareLayerDetector.DetectionResult) {
                jsonResult = ((HardwareLayerDetector.DetectionResult) result.result).toJson();
            } else if (result.result instanceof QuickTemporalTraceDetector.DetectionResult) {
                jsonResult = ((QuickTemporalTraceDetector.DetectionResult) result.result).toJson();
            } else {
                jsonResult = result.result.toString();
            }
            intent.putExtra("result_json", jsonResult);
        }
        
        startActivity(intent);
        tvStatus.setText("检测完成，结果已展示");
    }
    
    /**
     * 跳转到时序检测结果页面
     * 
     * @param result 时序检测结果
     */
    private void navigateToTemporalResult(QuickTemporalTraceDetector.DetectionResult result) {
        setLoadingState(false);
        
        Intent intent = new Intent(this, ResultActivity.class);
        intent.putExtra("detection_layer", "TEMPORAL_TRACE");
        intent.putExtra("detection_time", 0);
        intent.putExtra("is_emulator", result.isEmulator());
        intent.putExtra("result_type", "temporal");
        intent.putExtra("temporal_result", result.toJson());
        
        startActivity(intent);
        tvStatus.setText("检测完成，结果已展示");
    }
    
    /**
     * 设置加载状态
     * 
     * @param loading 是否正在加载
     */
    private void setLoadingState(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        
        btnAppLayer.setEnabled(!loading);
        btnSystemLayer.setEnabled(!loading);
        btnHardwareLayer.setEnabled(!loading);
        btnTemporalTrace.setEnabled(!loading);
        btnComprehensive.setEnabled(!loading);
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        tvStatus.setText("就绪，请选择检测类型");
    }
}
