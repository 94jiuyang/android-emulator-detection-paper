# 系统层模拟器检测总结

## 1. 概述

`SystemLayerDetector.java` 是一个全面的系统层模拟器检测类，提供了15种不同维度的检测方法，用于识别Android模拟器环境。该类基于文献研究实现，通过检查系统属性、文件路径、进程、设备ID、网络配置等多个方面的特征来判断设备是否为模拟器。

## 2. 检测方法分类

### 2.1 系统属性检测

**方法名：** `detectByBuildProperties`

**检测原理：** 模拟器的系统属性中包含特定关键词。

**检测方式：**
- 使用反射或`SystemProperties.get()`读取关键系统属性
- 检查属性值是否包含已知的模拟器关键词

**检测的属性包括：**
- `ro.build.model`
- `ro.product.brand`
- `ro.product.device`
- `ro.product.manufacturer`
- `ro.hardware`
- `ro.bootloader`
- `ro.build.fingerprint`
- `ro.build.product`
- `ro.product.name`
- `ro.build.description`

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.2 文件与路径检测

**方法名：** `detectBySpecificFiles`

**检测原理：** 模拟器存在特定文件或目录。

**检测方式：**
- 检查模拟器特有的文件路径是否存在
- 读取`/proc/tty/drivers`检查是否包含"goldfish"
- 读取`/proc/cpuinfo`检查CPU信息
- 检查`/dev`目录下的模拟器设备

**模拟器特有文件包括：**
- `/dev/socket/qemud`
- `/dev/qemu_pipe`
- `/system/lib/libc_malloc_debug_qemu.so`
- `/sys/qemu_trace`
- `/system/bin/qemu-props`
- `/system/xbin/su`
- `/system/app/Superuser.apk`
- `/data/data/com.android.defcontainer`
- `/data/local/tmp/qemu-props`

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.3 进程与服务检测

**方法名：** `detectByProcessAndServices`

**检测原理：** 模拟器运行特定进程或服务。

**检测方式：**
- 检查`libhoudini.so`（ARM模拟支持库）
- 检查模拟器特有进程
- 检查`/proc/self/maps`中的模拟器库

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.4 设备ID检测

**方法名：** `detectByDeviceIds`

**检测原理：** 模拟器的IMEI、IMSI通常为默认值。

**检测方式：**
- 通过TelephonyManager获取IMEI和IMSI
- 检查是否为默认值（000000000000000等）
- 检查IMEI的TAC（前8位）是否与常见模拟器TAC匹配
- 检查设备是否有多个IMEI（双卡）

**返回结果：** `boolean` - true表示检测到模拟器特征

### 2.5 网络配置检测

**方法名：** `detectByNetworkConfiguration`

**检测原理：** 模拟器的网络配置与真实设备不同。

**检测方式：**
- 获取本机IP地址，检查是否为模拟器常见网段（10.0.2.x）
- 获取网络接口名称，检查是否为eth0（模拟器）而非wlan0/rmnet
- 获取MAC地址，检查前几个字节是否为虚拟网卡厂商
- 检查网络类型是否为WIFI

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.6 已安装应用检测

**方法名：** `detectByInstalledApps`

**检测原理：** 模拟器预装特定应用或缺少真实设备常见应用。

**检测方式：**
- 获取所有已安装应用包名
- 检查是否包含模拟器特有应用
- 检查是否缺少真实设备常见应用（运营商应用）

**模拟器特有应用包名包括：**
- `com.bluestacks`
- `com.bignox.app`
- `com.genymotion.gmplayer`
- `com.microvirt.launcher2`
- `com.android.emu`
- `com.qemu.hardware`
- `com.noxplayer`
- `com.kongyun.appstore`
- `com.mumu.store`

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.7 OpenGL渲染检测

**方法名：** `detectByOpenGLInfo`

**检测原理：** 模拟器的OpenGL渲染器与真实设备不同。

**检测方式：**
- 获取OpenGL渲染器字符串（GL_RENDERER）
- 获取OpenGL厂商字符串（GL_VENDOR）
- 检查字符串是否包含模拟器关键词

**注意：** 需要Activity上下文，建议在UI线程中调用

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.8 Hook框架检测

**方法名：** `detectHookFrameworks`

**检测原理：** 模拟器中常安装动态分析框架。

**检测方式：**
- 检查应用程序类加载器中是否包含Xposed相关类
- 检查`/proc/self/maps`中是否包含frida相关库
- 尝试连接Frida默认端口（27042）
- 检查系统属性中是否有Xposed相关标记
- 检查其他Hook框架

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.9 权限无关检测

**方法名：** `detectWithoutPermission`

**检测原理：** 无需权限即可获取的系统属性在模拟器和真实设备上可能不同。

**检测方式：**
- 通过反射或无权限方式读取系统属性
- 检查属性值是否包含测试或开发标记

**检测的属性包括：**
- `ro.build.tags`
- `ro.build.type`
- `ro.build.user`
- `ro.build.host`
- `ro.build.flavor`
- `ro.build.description`

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.10 系统时间检测

**方法名：** `detectBySystemTime`

**检测原理：** 模拟器的系统时间可能设置为默认值。

**检测方式：**
- 获取系统当前时间，检查是否为异常值（1970-01-01）
- 获取系统运行时间（通过`/proc/uptime`）
- 检查运行时间是否过短（如小于1小时）
- 检查时区是否为默认时区（GMT）

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.11 ADB调试检测

**方法名：** `detectADBDebugging`

**检测原理：** 模拟器通常开启ADB调试。

**检测方式：**
- 检查系统属性`ro.debuggable`是否为"1"
- 检查`Settings.Global.ADB_ENABLED`是否为1
- 检查是否可以通过`Runtime.exec`执行adb命令
- 检查`/dev/socket/adbd`是否存在
- 检查USB调试是否启用

**返回结果：** `Map<String, Object>` - 包含检测结果和详细数据

### 2.12 系统目录检测

**方法名：** `detectBySystemDirectories`

**检测原理：** 模拟器的系统目录结构与真实设备存在差异。

**检测方式：**
- 检查CPU信息是否包含模拟器特征
- 检查电池电源目录是否存在
- 检查/data分区大小是否异常
- 检查模拟器特有的目录结构

**返回结果：** `boolean` - true表示检测到模拟器特征

### 2.13 IMSI检测

**方法名：** `detectByIMSI`

**检测原理：** 模拟器的IMSI通常为默认值或固定格式。

**检测方式：**
- 通过TelephonyManager获取IMSI
- 检查IMSI是否为默认值
- 检查IMSI的MCC/MNC是否有效
- 检查IMSI长度是否为15位

**返回结果：** `boolean` - true表示检测到模拟器特征

### 2.14 电话号码检测

**方法名：** `detectByPhoneNumber`

**检测原理：** 模拟器的电话号码通常为默认值或固定格式。

**检测方式：**
- 通过TelephonyManager获取电话号码
- 检查电话号码是否为默认模式
- 检查电话号码长度是否合理

**默认电话号码模式包括：**
- "0000000000"
- "00000000000"
- "11111111111"
- "1234567890"
- "0123456789"
- "000000000"
- "111111111"

**返回结果：** `boolean` - true表示检测到模拟器特征

### 2.15 TelephonyManager综合检测

**方法名：** `detectByTelephonyManager`

**检测原理：** 模拟器的TelephonyManager相关属性通常具有特征性。

**检测方式：**
- 检查网络运营商名称是否为默认
- 检查网络运营商国家代码
- 检查设备软件版本号
- 检查语音邮件号码
- 检查是否支持语音通话

**返回结果：** `boolean` - true表示检测到模拟器特征

## 3. 配置常量

| 常量名 | 值 | 说明 |
|-------|-----|------|
| `EMULATOR_APP_THRESHOLD` | 3 | 模拟器特有应用阈值 |
| `MIN_UPTIME_THRESHOLD` | 3600000L | 最小运行时间阈值（毫秒）：1小时 |
| `EMULATOR_IP_PREFIX` | "10.0.2" | 模拟器常见IP前缀 |
| `DEFAULT_TTL_VALUE` | 64 | 默认TTL值 |
| `DETECTION_TIMEOUT` | 5000 | 检测超时时间（毫秒） |
| `FRIDA_DEFAULT_PORT` | 27042 | Frida默认端口 |

## 4. 模拟器关键词

### 4.1 系统属性关键词
```java
["emulator", "generic", "sdk", "goldfish", "droid4x", "vbox", "virtualbox", "genymotion", "bluestacks", "nox", "qemu"]
```

### 4.2 OpenGL模拟器关键词
```java
["SwiftShader", "Google", "Mesa", "Android Emulator", "VirtualBox", "Gallium", "llvmpipe", "software"]
```

### 4.3 默认设备ID值
```java
["000000000000000", "00000000000000", "123456789012345", "868403000000000", "990000000000000"]
```

### 4.4 默认IMSI值
```java
["310260000000000", "310260000000001", "460000000000000", "460001000000000", "000000000000000"]
```

## 5. 使用示例

```java
// 示例1：运行单个检测方法
Map<String, Object> result = SystemLayerDetector.detectByBuildProperties(context);
boolean isEmulator = (boolean) result.get("result");
Map<String, Object> data = (Map<String, Object>) result.get("data");

// 示例2：运行布尔类型的检测方法
boolean isEmulator = SystemLayerDetector.detectByDeviceIds(context);
```

## 6. 实现细节

### 6.1 结果返回格式

大部分检测方法返回`Map<String, Object>`格式，包含以下结构：
- `result`: `boolean` - 检测结果，true表示检测到模拟器特征
- `data`: `Map<String, Object>` - 详细检测数据

数据Map中通常包含：
- `detectedCount`: 检测到的异常项数量
- `detectedItems`: 检测到的异常项列表
- `threshold`: 判定阈值说明
- 其他方法特定的详细信息

### 6.2 异常处理

所有检测方法都包含异常处理逻辑，确保即使某个检测步骤失败，整个检测过程仍能继续并返回有意义的结果。

### 6.3 权限处理

需要权限的检测方法（如设备ID、IMSI检测）会捕获SecurityException异常，并在权限被拒绝时返回合理的结果。

## 7. 总结

`SystemLayerDetector`提供了全面的系统层模拟器检测能力，通过多个维度的检测方法可以有效地识别Android模拟器环境。该类设计灵活，可以单独使用某个检测方法，也可以组合使用多个方法以提高检测准确性。

在实际应用中，可以根据具体需求选择合适的检测方法组合，并根据返回的详细数据进行进一步分析和处理。