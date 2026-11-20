# 应用层模拟器检测库（AppLayerDetector）

## 项目简介

本项目是一个 Android 应用层模拟器检测库，提供了 7 种不同的检测方法，用于检测 Android 模拟器环境。该库可以作为抗检测工具集的基础模块，帮助开发者识别运行在模拟器中的应用程序。

### 主要特性

- **集成度高**：所有检测方法整合在一个类中，便于集成和使用
- **检测全面**：覆盖自动化交互、调试环境、用户数据、设备配置痕迹、UI 环境、行为差异、安装来源等 7 个维度
- **易于使用**：提供静态方法和链式调用，支持快速检测和完整检测两种模式
- **结果清晰**：提供详细的检测结果和格式化输出
- **配置灵活**：支持自定义检测阈值

## 快速开始

### 导入方式

将 `AppLayerDetector.java` 文件复制到您的 Android 项目中，确保包名路径正确：

```
com/emulator/detector/applayer/AppLayerDetector.java
```

### 基本使用

#### 快速检测

```java
// 在 Activity 或 Service 中快速检测
boolean isEmulator = AppLayerDetector.quickDetect(context);

if (isEmulator) {
    Log.d("Detector", "检测到模拟器环境");
} else {
    Log.d("Detector", "未检测到模拟器");
}
```

#### 完整检测

```java
// 运行所有检测方法，获取详细结果
AppLayerDetector.DetectionResult result = AppLayerDetector.runAllDetections(context);

// 判断是否为模拟器
if (result.isEmulator()) {
    Log.d("Detector", "🚨 检测到模拟器！");
    Log.d("Detector", "阳性率: " + (result.getDetectionRate() * 100) + "%");
    Log.d("Detector", "置信度: " + result.getConfidenceLevel());
}

// 打印详细结果
Log.d("Detector", result.toString());
```

## 检测方法详解

本库包含以下 7 种检测方法，每种方法都基于特定的文献研究和实践观察：

### 1. 自动化交互检测（detectAutomatedInteraction）

**检测原理**：模拟器常使用自动化测试工具（如猴子测试），其触摸事件的时间间隔和坐标分布过于规律。真实用户的触摸事件具有随机性。

**检测方式**：
- 收集触摸事件的时间戳和坐标
- 计算时间间隔的方差（模拟器方差小，真实设备方差大）
- 计算坐标分布的聚类程度（模拟器坐标集中，真实设备坐标分散）
- 设定阈值判断是否为自动化交互

**配置参数**：
- `TOUCH_TIME_VARIANCE_THRESHOLD`：触摸时间方差阈值，默认为 100.0f
- `TOUCH_SAMPLE_SIZE`：触摸事件样本大小，默认为 50

### 2. 调试环境检测（detectDebuggingEnvironment）

**检测原理**：恶意软件可检测调试器、Hook 框架等运行时分析工具的存在。

**检测方式**：
- 检查 `Debug.isDebuggerConnected()`
- 读取 `/proc/self/status` 检查 TracerPid 字段
- 检测 Xposed 框架（检查相关类是否存在）
- 检测 Frida 框架（检查默认端口 27042、读取 maps 文件）
- 检测其他 Hook 框架

**返回值**：检测到任何调试或 Hook 痕迹返回 true

### 3. 用户数据检测（detectUsageProfileAnomaly）

**检测原理**：模拟器中的用户数据（联系人、短信、通话记录）通常为空或固定不变。

**检测方式**：
- 通过 ContentResolver 查询联系人数量
- 查询短信数量
- 查询通话记录数量
- 检查已安装应用列表是否与模拟器默认镜像匹配

**配置参数**：
- `MIN_CONTACTS_THRESHOLD`：联系人数量阈值，默认为 5
- `MIN_SMS_THRESHOLD`：短信数量阈值，默认为 5
- `MIN_CALLS_THRESHOLD`：通话记录阈值，默认为 3

**返回值**：任一数据项低于阈值返回 true

### 4. 设备配置痕迹检测（detectDeviceConfigurationTraces）

**检测原理**：模拟器的设备配置通常保持默认状态，缺少真实设备的个性化配置痕迹。真实设备经过长期使用会有各种配置调整。

**检测方式**：
- 检查自动更新时间/时区设置（模拟器通常为默认时区）
- 检查屏幕亮度模式（模拟器通常为自动亮度）
- 检查数据漫游开关状态（模拟器通常关闭）
- 检查USB存储启用状态（模拟器通常启用）
- 检查设备运行时间（模拟器通常运行时间较短）
- 检查设备是否已初始化（provisioned状态）
- 检查铃声和振动设置（模拟器通常为默认设置）

**返回值**：默认配置项数量 >= 4 返回 true

### 5. UI 环境检测（detectUIEnvironmentAnomaly）

**检测原理**：模拟器的系统 UI 设置通常为默认值。

**检测方式**：
- 检查屏幕亮度模式（是否为自动）
- 检查时区设置（是否为 GMT/UTC 等默认时区）
- 检查 ADB 调试是否开启
- 检查开发者选项是否开启
- 检查 USB 调试状态

**返回值**：多个设置均为默认值返回 true

### 6. 行为差异检测（detectBehaviorAnomalies）

**检测原理**：模拟器在某些应用行为上存在缺陷。

**检测方式**：
- 测试短信发送功能（检查电话功能、SIM 卡状态）
- 测试动态库加载（尝试加载不存在的库）
- 测试网络连接（连接到测试服务器）
- 测试电池状态（模拟器电池通常固定为 100%）
- 测试 SIM 卡状态

**返回值**：任一测试失败或异常返回 true

### 7. 安装来源检测（detectInstallSourceAnomaly）

**检测原理**：模拟器中应用通常通过 ADB 安装，而非应用商店。

**检测方式**：
- 获取应用安装来源（PackageManager.getInstallerPackageName）
- 检查来源是否为 null 或 "com.android.shell"（ADB 安装）
- 检测是否来自模拟器相关的安装器

**返回值**：如果是 ADB 安装返回 true

## 配置参数

在 `AppLayerDetector` 类中定义了以下配置常量，可根据实际需求调整：

```java
// 用户数据阈值配置
public static final int MIN_CONTACTS_THRESHOLD = 5;
public static final int MIN_SMS_THRESHOLD = 5;
public static final int MIN_CALLS_THRESHOLD = 3;

// 触摸事件配置
public static final float TOUCH_TIME_VARIANCE_THRESHOLD = 100.0f;
public static final int TOUCH_SAMPLE_SIZE = 50;

// Frida检测端口
private static final int FRIDA_DEFAULT_PORT = 27042;

// 检测超时时间
private static final int DETECTION_TIMEOUT = 5000;
```

## 检测结果类（DetectionResult）

`DetectionResult` 是 `AppLayerDetector` 的内部静态类，用于封装检测结果。

### 主要方法

| 方法名 | 返回值 | 说明 |
|--------|--------|------|
| `addDetection(String, boolean)` | void | 添加单个检测结果 |
| `isEmulator()` | boolean | 判断是否为模拟器 |
| `getDetectionRate()` | float | 获取检测阳性率（0.0-1.0） |
| `getTotalDetections()` | int | 获取检测总数 |
| `getPositiveDetections()` | int | 获取阳性数 |
| `getConfidenceLevel()` | String | 获取置信度等级（高/中/低/无） |
| `getDetections()` | Map<String, Boolean> | 获取检测项映射 |
| `toString()` | String | 格式化输出结果 |

### 判定逻辑

`isEmulator()` 方法的判定逻辑：有任一检测阳性即判定为模拟器。

### 输出示例

```
╔════════════════════════════════════════════════════════════╗
║              应用层模拟器检测结果                         ║
╠════════════════════════════════════════════════════════════════════╣
║ 检测层: AppLayerDetector                                ║
║ 检测总数: 7                                              ║
║ 阳性数: 3                                                ║
║ 阳性率: 42.86%                                           ║
║ 置信度: 中                                               ║
║ 判定结果: 模拟器                                         ║
╠════════════════════════════════════════════════════════════════════╣
║ 检测详情:                                                ║
║   Automated Interaction : 阳性                          ║
║   Debugging Environment : 阴性                          ║
║   Usage Profile Anomaly : 阳性                          ║
║   Device Configuration Traces : 阴性                     ║
║   UI Environment Anomaly : 阳性                         ║
║   Behavior Anomalies : 阴性                             ║
║   Install Source Anomaly : 阴性                         ║
╚════════════════════════════════════════════════════════════════════╝
```

## 权限要求

某些检测方法需要相应权限，建议在 AndroidManifest.xml 中添加以下权限：

```xml
<!-- 联系人权限 -->
<uses-permission android:name="android.permission.READ_CONTACTS" />

<!-- 短信权限 -->
<uses-permission android:name="android.permission.READ_SMS" />

<!-- 通话记录权限 -->
<uses-permission android:name="android.permission.READ_CALL_LOG" />

<!-- 电话状态权限 -->
<uses-permission android:name="android.permission.READ_PHONE_STATE" />

<!-- 网络权限 -->
<uses-permission android:name="android.permission.INTERNET" />
```

**注意**：对于 Android 6.0+ 版本，还需要在运行时请求这些权限。

## 高级用法

### 单独调用检测方法

```java
// 单独调用某个检测方法
boolean hasDebugTools = AppLayerDetector.detectDebuggingEnvironment(context);
boolean hasAnomalyData = AppLayerDetector.detectUsageProfileAnomaly(context);
boolean isAdbInstall = AppLayerDetector.detectInstallSourceAnomaly(context);

// 组合判断
int score = 0;
if (hasDebugTools) score++;
if (hasAnomalyData) score++;
if (isAdbInstall) score++;

if (score >= 2) {
    Log.d("Detector", "多项检测异常，可能是模拟器");
}
```

### 自定义检测策略

```java
// 只关心安全相关的检测
List<String> securityIssues = new ArrayList<>();

if (AppLayerDetector.detectDebuggingEnvironment(context)) {
    securityIssues.add("调试环境");
}
if (AppLayerDetector.detectInstallSourceAnomaly(context)) {
    securityIssues.add("ADB安装");
}

if (!securityIssues.isEmpty()) {
    Log.w("Detector", "发现安全隐患: " + securityIssues);
}
```

## 注意事项

1. **检测结果仅供参考**：任何检测方法都可能存在误判，建议综合多个检测结果进行判断。

2. **权限处理**：部分方法需要特定权限，缺失权限时会有降级处理，但检测准确性可能降低。

3. **性能考虑**：完整检测可能需要较长时间，建议在后台线程执行或使用快速检测模式。

4. **兼容性问题**：不同 Android 版本和不同模拟器可能存在差异，建议在目标环境充分测试。

5. **法律合规**：请确保使用本库符合相关法律法规，不要用于非法目的。

## 版本历史

### v1.0.0（当前版本）

- 初始版本发布
- 实现 7 种应用层检测方法
- 提供快速检测和完整检测两种模式
- 提供详细的检测结果输出

## 许可证

本项目仅供学习和研究使用。

## 贡献指南

欢迎提交 Issue 和 Pull Request 来改进这个项目。
