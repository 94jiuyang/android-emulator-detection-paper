# Android系统层模拟器检测库（SystemLayerDetector）

## 项目简介

SystemLayerDetector是一个专业的Android系统层模拟器检测库，专门用于识别运行在Android模拟器环境中的应用实例。本库集成了12种系统层检测方法，能够从系统属性、文件路径、进程服务、设备标识、网络配置等多个维度进行综合检测，为移动应用安全、游戏反作弊、设备真实性验证等场景提供可靠的技术支持。

本检测库的设计理念是提供一套完整、可扩展、易集成的模拟器检测解决方案。通过静态检测方法的设计，开发者无需复杂的初始化流程即可直接调用检测功能。同时，库内部实现了完善的异常处理机制，确保在各种设备环境下都能稳定运行，不会因检测逻辑导致应用崩溃。所有检测方法都经过详细的日志输出设计，便于开发者在调试阶段了解具体的检测过程和结果依据。

## 核心特性

本检测库具备多项核心特性，使其在同类产品中具有显著优势。首先是检测方法全面性，库中集成了12种系统层检测方法，覆盖了当前主流模拟器检测技术文献中提及的大部分检测维度，能够有效识别Android SDK模拟器、Genymotion、BlueStacks、夜神模拟器、雷电模拟器等多种常见模拟器环境。

其次是使用便捷性，所有检测方法均设计为静态方法，开发者可以直接通过类名调用，无需创建实例对象。这种设计参考了Android系统工具类的常见模式，如android.text.TextUtils、android.os.Build等，使得代码调用更加简洁直观。同时，库提供了runAllDetections和quickDetect两个聚合方法，前者执行完整检测流程，后者执行快速检测，满足不同场景的性能需求。

第三是结果可解析性，检测结果通过内部类DetectionResult进行封装，开发者可以获取检测总数、阳性数、阳性率等统计数据，也可以查看每个具体检测项的检测结果。这种设计使得检测结果不仅用于简单的真假判断，还可以用于详细的特征分析、风险评估等高级用途。

## 检测方法详解

### 系统属性检测（detectByBuildProperties）

系统属性检测是最基础也是最有效的模拟器识别方法之一。Android系统在构建时会设置一系列系统属性，这些属性中包含了设备型号、制造商、硬件信息等关键数据。真实设备的相关属性通常包含知名手机厂商的名称，如"samsung"、"huawei"、"xiaomi"、"oppo"、"vivo"等，而模拟器则倾向于使用通用名称或特定于模拟器的标识符。

本方法通过读取ro.build.model、ro.product.brand、ro.product.device、ro.product.manufacturer、ro.hardware、ro.bootloader、ro.build.fingerprint、ro.build.product等关键系统属性，检查这些属性的值是否包含模拟器特征关键词。检测的关键词列表包括"emulator"（模拟器通用标识）、"generic"（通用设备）、"sdk"（SDK模拟器）、"goldfish"（Android内核模拟器代号）、"droid4x"、"vbox"、"virtualbox"（VirtualBox相关）、"genymotion"、"bluestacks"、"nox"（夜神模拟器）、"qemu"（QEMU虚拟机）等。当任一属性值包含上述关键词时，方法返回true表示检测到模拟器特征。

需要注意的是，某些深度定制的模拟器可能会修改这些属性值以规避检测，因此建议将本方法与其他检测方法结合使用，以提高检测的可靠性。

### 文件与路径检测（detectBySpecificFiles）

文件与路径检测基于模拟器会在文件系统中留下特定痕迹这一事实。不同的模拟器软件在运行时会创建或使用特定的文件和目录，这些文件和目录在真实设备上通常不存在。通过检查这些特征文件的存在性，可以有效识别模拟器环境。

本方法检查的主要文件和目录包括：/dev/socket/qemud（Android SDK模拟器的qemud守护进程套接字）、/dev/qemu_pipe（QEMU管道设备）、/system/lib/libc_malloc_debug_qemu.so（QEMU内存调试库）、/sys/qemu_trace（QEMU跟踪设备）、/system/bin/qemu-props（QEMU属性设置工具）、/system/xbin/su（超级用户权限工具）、/system/app/Superuser.apk（超级用户管理应用）。同时还会检查/proc/tty/drivers文件是否包含"goldfish"字符串，这是Android内核模拟器的TTY驱动标识。

当检测到多个特征文件存在时，方法返回true。由于真实设备也可能存在某些文件（如/system/xbin/su在已root的真实设备上存在），因此本方法设计了权重机制，综合考虑检测到的文件数量和类型来判断是否为模拟器。

### 进程与服务检测（detectByProcessAndServices）

进程与服务检测通过分析系统中运行的进程和服务来识别模拟器特征。模拟器软件本身以及为模拟器环境定制的系统服务会在进程列表中留下可识别的痕迹。这种检测方法对于识别正在运行的模拟器软件特别有效。

本方法首先读取/proc/self/maps文件，检查当前进程的内存映射中是否包含libhoudini.so文件。libhoudini是Google开发的ARM兼容层，用于在x86架构的模拟器上运行ARM架构的应用，其存在是Android SDK模拟器的明确标志。其次，通过执行ps命令获取系统进程列表，检查是否存在模拟器相关的进程，如"qemu"、"emulator"、"genymotion"、"bluestacks"等进程名。

此外，本方法还会检查PackageManager中是否安装了模拟器特有的应用包名，如com.android.emulator（Android SDK模拟器）、com.genymotion.gmplayer（Genymotion播放器）、com.bignox.app（夜神模拟器）等。同时检测运行的服务中是否包含模拟器相关的服务标识。当发现任一模拟器特征时，方法返回true。

### 设备ID检测（detectByDeviceIds）

设备ID检测通过分析设备的唯一标识符来识别模拟器。真实设备的IMEI（国际移动设备识别码）和IMSI（国际移动用户识别码）是由运营商分配的唯一标识，具有特定的格式和编码规则。而模拟器的设备ID通常是默认值或随机生成的值，往往不符合标准格式。

本方法通过TelephonyManager获取设备的IMEI和IMSI，首先检查这些标识符是否为常见的默认值，如"000000000000000"、"123456789012345"等格式。其次，检查IMEI的TAC（Type Allocation Code，前8位）是否与已知的模拟器TAC匹配。TAC包含了设备的制造商和型号信息，真实设备的TAC在权威数据库中都有记录，而模拟器的TAC通常是伪造的或与实际设备不匹配。

另外，本方法还会检查设备是否具有多个IMEI（双卡情况），某些模拟器为了模拟双卡设备会生成多个IMEI，但这些IMEI之间缺乏逻辑关联性。通过综合分析这些设备ID特征，方法判断设备是否为模拟器。需要注意的是，本方法需要READ_PHONE_STATE权限，在无权限情况下会返回默认值或跳过检测。

### 网络配置检测（detectByNetworkConfiguration）

网络配置检测通过分析设备的网络参数来识别模拟器。模拟器的网络配置与真实设备存在显著差异，主要体现在IP地址、网络接口、MAC地址和网络延迟等方面。这种检测方法对于识别基于虚拟网络环境的模拟器特别有效。

本方法首先获取设备的IP地址，检查是否属于模拟器常见网段。Android SDK模拟器默认使用10.0.2.x网段，其中10.0.2.1通常是模拟器的网关地址，10.0.2.2是回路地址，10.0.2.3是DNS服务器地址。如果检测到IP地址以10.0.2开头，则很可能是运行在Android SDK模拟器中。

其次，本方法获取网络接口名称并检查其类型。真实设备通常使用wlan0（WiFi连接）或rmnet（移动数据连接）作为主要网络接口，而模拟器则倾向于使用eth0（以太网连接）。此外，还会检查MAC地址是否属于虚拟网卡厂商，如Google、VMware、VirtualBox等。如果MAC地址的前几个字节与这些厂商的OUI（组织唯一标识符）匹配，则可能是模拟器。

本方法还会进行ping测试并检查TTL（生存时间）值。模拟器发出的网络数据包TTL值通常为64或接近该值，而真实设备的TTL值则多种多样。通过综合分析这些网络特征，方法判断设备是否为模拟器。

### 已安装应用检测（detectByInstalledApps）

已安装应用检测通过分析设备上预装的应用来判断是否为模拟器。不同来源的模拟器会预装特定的应用，这些应用在真实设备上通常不存在。同时，真实设备通常会预装运营商定制应用和厂商应用，而模拟器环境往往缺少这些应用。

本方法首先获取设备上所有已安装的应用包名，然后检查是否包含模拟器特有的应用。主要检测的模拟器应用包名包括：com.bluestacks（BlueStacks）、com.bignox.app（夜神模拟器）、com.genymotion.gmplayer（Genymotion播放器）、com.microvirt.launcher2（逍遥模拟器）等。当检测到模拟器特有应用且数量超过预设阈值（EMULATOR_APP_THRESHOLD，默认值为3）时，方法返回true。

此外，本方法还会检查是否缺少真实设备上常见的应用，如运营商应用（中国移动、中国联通、中国电信等运营商相关应用）、系统更新应用、各厂商的官方应用等。如果设备上完全没有运营商应用且也没有常见的厂商应用，则可能是模拟器环境。

### OpenGL渲染检测（detectByOpenGLInfo）

OpenGL渲染检测通过分析设备的图形渲染信息来识别模拟器。真实设备的GPU通常来自知名厂商（如Qualcomm、ARM、Imagination Technologies等），使用硬件加速渲染。而模拟器为了兼容性考虑，往往使用软件渲染或虚拟GPU，其OpenGL渲染信息与真实设备有明显差异。

本方法通过获取OpenGL渲染上下文，读取GL_RENDERER（渲染器名称）和GL_VENDOR（厂商名称）两个关键参数。真实设备的渲染器通常是具体的GPU型号，如"Adreno (TM) 630"、"Mali-G78"等。而模拟器的渲染器名称则可能包含"SwiftShader"（软件渲染器）、"Google"（Google软件渲染）、"Mesa"（开源图形库）、"Android Emulator"（Android模拟器虚拟GPU）等标识。

当渲染器名称或厂商名称包含上述模拟器特征关键词时，方法返回true。这种检测方法对于识别使用软件渲染的模拟器特别有效，因为软件渲染在图形性能上与硬件渲染有明显差异，应用可以通过检测OpenGL信息来发现这种异常。

### Hook框架检测（detectHookFrameworks）

Hook框架检测用于识别设备上是否安装了动态分析框架。安全研究人员和攻击者常使用Xposed、Frida等框架来Hook应用程序的函数，以实现修改应用行为、绕过安全检查等目的。模拟器环境中安装这些框架的比例远高于真实设备，因此本方法可以作为一种辅助检测手段。

本方法首先检查应用程序的类加载器中是否包含Xposed框架的相关类，如XposedBridge、IXposedHook等。如果这些类存在于当前应用的类路径中，说明应用正在Xposed环境下运行。其次，检查/proc/self/maps文件中的内存映射，查找frida相关动态库的痕迹，如libfrida-gadget.so、libfrida-agent.so等。

此外，本方法还会尝试连接Frida的默认端口（27042、27043），检测是否有Frida服务正在运行。如果连接成功，则说明设备上运行着Frida服务器。最后，检查系统属性中是否有Xposed相关的标记，如ro.build.version.opengapps等。检测到任一Hook框架存在时，方法返回true。

### 权限无关检测（detectWithoutPermission）

权限无关检测是一类不需要任何特殊权限即可执行的检测方法，主要依赖于可以公开访问的系统属性。这类检测方法的优点是无需请求用户权限，用户体验好，适合在应用启动时进行初步检测。

本方法通过反射机制读取ro.build.tags（构建标签）、ro.build.type（构建类型）、ro.build.user（构建用户）、ro.build.host（构建主机）、ro.build.flavor（构建版本）等系统属性。真实设备的构建标签通常是"release-keys"或"test-keys"（正式发布版），而模拟器的构建标签则可能是"test-keys"（测试密钥）或"eng"（工程版）。

如果构建类型为"userdebug"或"eng"，说明设备处于调试或开发模式，这通常是模拟器环境的特点。构建用户和构建主机如果包含"android-build"、"generic"、"test"等关键词，也可能表明是模拟器环境。当检测到多个属性都符合模拟器特征时，方法返回true。

### 系统时间检测（detectBySystemTime）

系统时间检测通过分析设备的系统时间来识别模拟器。模拟器在首次启动时，系统时间通常被设置为默认值（如1970年1月1日，即Unix纪元时间戳为0的时间点），之后才会通过网络同步或手动设置来校正时间。如果在应用运行过程中检测到系统时间异常早或运行时间过短，则可能是模拟器环境。

本方法首先获取系统当前时间，检查是否是一个异常值。具体来说，如果当前时间早于某个合理的时间点（如2010年1月1日），则很可能是模拟器且时间未正确同步。其次，通过读取/proc/uptime文件获取系统的运行时间，如果运行时间过短（如小于1小时，MIN_UPTIME_THRESHOLD默认值为3600000毫秒），则可能是刚启动的模拟器。

此外，本方法还会检查设备的时区设置。模拟器在首次启动时通常使用默认时区（如GMT），而真实设备则会根据地理位置自动设置时区。如果设备时区为GMT且所在地区不是英国或冰岛，则可能是模拟器。

### ADB调试检测（detectADBDebugging）

ADB调试检测通过检查设备的调试状态来识别模拟器。Android模拟器在设计时就考虑了开发和调试需求，通常默认开启ADB调试功能。而真实设备在正常使用情况下ADB调试通常是关闭的，只有在开发者选项中手动开启后才可以使用。

本方法首先检查系统属性ro.debuggable的值，如果为"1"，说明设备允许调试任何应用（包括非系统应用），这是模拟器的典型特征。其次，检查Settings.Global.ADB_ENABLED设置项的值，如果为1，表示ADB调试已开启。

此外，本方法还会尝试通过Runtime.exec执行adb命令，如"adb version"、"adb devices"等。如果能够成功执行并获得预期输出，说明设备上存在ADB工具，这通常是模拟器的特征。最后，检查/dev/socket/adbd套接字文件是否存在，adbd是ADB守护进程的套接字文件，其存在表明ADB服务正在运行。当检测到调试状态开启时，方法返回true。

### 系统目录检测（detectBySystemDirectories）

系统目录检测通过分析系统目录的结构和特征来识别模拟器。模拟器的文件系统与真实设备存在细微差异，这些差异主要体现在目录权限、分区大小、系统文件等方面。

本方法首先检查/system目录下的文件权限是否异常宽松。真实设备的系统文件通常具有严格的权限控制，只有系统进程才能修改。而某些模拟器为了便于调试和定制，可能会放宽这些权限限制。其次，检查/data分区的大小，模拟器的/data分区通常较小（如几个GB），而真实设备的/data分区通常在几十GB以上。

本方法还会检查/proc/cpuinfo文件中的CPU信息，查找是否包含"goldfish"或"qemu"等模拟器特有的CPU标识。Android SDK模拟器使用虚拟的ARM处理器，其CPU信息中会包含这些标识。此外，检查/sys/class/power_supply/目录是否存在，真实设备通常有电源管理相关的sysfs节点，而某些模拟器可能缺少这些节点。当检测到多个目录特征符合模拟器特征时，方法返回true。

## 配置参数说明

本检测库定义了多个配置参数，用于调整检测的灵敏度和阈值。这些参数均定义为类中的静态常量，开发者可以根据实际需求进行修改，但建议保留默认值以获得最佳的检测效果。

EMULATOR_APP_THRESHOLD定义了模拟器特有应用的检测阈值，默认值为3。这意味着当检测到3个或更多模拟器特有应用时，才会判定为检测阳性。设置这个阈值是为了减少误报，因为某些真实设备上可能安装了模拟器应用（如用户为了测试目的在真实设备上安装了模拟器应用），但通常不会安装多个。

MIN_UPTIME_THRESHOLD定义了系统运行时间的最小阈值，默认值为3600000毫秒（即1小时）。如果系统运行时间小于此值，检测方法会将其视为模拟器特征。这个阈值基于这样的假设：真实设备通常会持续运行较长时间，而模拟器可能经常重启。

EMULATOR_IP_PREFIX定义了模拟器IP地址的前缀，默认值为"10.0.2"。这是Android SDK模拟器的默认网段，如果设备IP地址以此开头，则很可能是运行在Android SDK模拟器中。

DEFAULT_TTL_VALUE定义了默认的TTL值，默认值为64。这是模拟器网络数据包的典型TTL值，用于网络配置检测中的TTL验证。

## 检测结果类说明

DetectionResult是本检测库定义的内部类，用于封装检测结果并提供结果分析方法。该类包含以下字段：layerName表示检测层名称，固定为"系统层"；detectionMap是一个Map，键为检测项名称，值为检测结果（true表示阳性，false表示阴性）；totalCount表示执行的总检测数；positiveCount表示检测阳性的数量。

DetectionResult类提供了以下方法：addDetection(String name, boolean isPositive)用于添加单个检测项的结果；isEmulator()用于判断是否为模拟器，其逻辑为只要有任一检测阳性即返回true；getDetectionRate()返回检测阳性率，即阳性数除以检测总数；getTotalCount()返回检测总数；getPositiveCount()返回阳性数；getLayerName()返回检测层名称；getDetectionMap()返回检测项映射表；toString()返回格式化的检测结果字符串。

开发者可以通过访问DetectionResult对象来获取详细的检测信息，不仅可以判断是否为模拟器，还可以分析具体的模拟器特征，用于进一步的安全分析或风险评估。

## 权限要求

本检测库中部分检测方法需要特定权限才能正常工作，为了保证应用的兼容性和用户体验，检测方法内部已经实现了权限检查逻辑，在权限被拒绝时会返回默认值或跳过检测。

READ_PHONE_STATE权限用于设备ID检测方法（detectByDeviceIds），用于获取设备的IMEI和IMSI。如果应用未声明此权限或用户拒绝了此权限，检测方法会返回false（表示未检测到模拟器特征），并记录警告日志。建议在需要使用设备ID检测时，在AndroidManifest.xml中声明此权限，并在运行时请求用户授权。

INTERNET权限用于网络配置检测方法（detectByNetworkConfiguration），用于执行ping测试和获取网络信息。虽然本方法不直接进行网络通信，但某些网络操作可能需要此权限。建议声明此权限以确保检测方法的完整性。

ACCESS_NETWORK_STATE和ACCESS_WIFI_STATE权限用于获取网络接口信息，这些权限在较新的Android版本中属于普通权限，不需要用户显式授权。建议在AndroidManifest.xml中声明这些权限。

需要注意的是，即使没有上述权限，检测库中的其他方法仍然可以正常工作，开发者可以根据应用的权限策略选择性地使用不同的检测方法。

## Android版本兼容性

本检测库在设计时充分考虑了Android系统的版本差异，针对不同版本可能存在的API变化做了兼容性处理。

在系统属性读取方面，本库使用反射机制来访问SystemProperties类，这在大多数Android设备上都是可行的。但需要注意的是，SystemProperties类在某些设备上可能被限制访问，检测方法会捕获SecurityException并使用备选方案。

在文件读取方面，/proc和/sys文件系统在所有Android版本上都存在且格式基本一致，因此文件检测方法具有良好的兼容性。但某些模拟器特有的文件路径可能在不同版本或不同模拟器软件上有所差异。

在TelephonyManager API方面，本库使用了兼容性的API调用方式，避免使用已废弃的方法。对于Android 10及以上版本，由于隐私限制，获取IMEI等设备标识符需要特殊的权限处理，检测方法已针对这些限制做了适配。

在OpenGL检测方面，GL_RENDERER和GL_VENDOR参数在所有支持OpenGL ES的Android版本上都可以获取，但不同版本的Android可能在EGL配置上存在细微差异。

## 使用示例

### 完整检测流程

运行所有12种系统层检测方法，获取完整的检测结果：

```java
// 在Activity中使用
SystemLayerDetector.DetectionResult result = SystemLayerDetector.runAllDetections(context);

// 输出检测结果
if (result.isEmulator()) {
    Log.w(TAG, "检测到模拟器环境！");
    Log.d(TAG, "检测阳性率: " + String.format("%.2f%%", result.getDetectionRate() * 100));
    
    // 输出详细的模拟器特征
    for (Map.Entry<String, Boolean> entry : result.getDetectionMap().entrySet()) {
        if (entry.getValue()) {
            Log.d(TAG, "检测到特征: " + entry.getKey());
        }
    }
} else {
    Log.i(TAG, "未检测到模拟器特征");
}
```

### 快速检测流程

在应用启动时执行快速检测，快速判断是否为模拟器环境：

```java
// 在Application的onCreate方法中调用
SystemLayerDetector.DetectionResult quickResult = SystemLayerDetector.quickDetect(context);

if (quickResult.isEmulator()) {
    // 可能是模拟器，执行更详细的检测
    SystemLayerDetector.DetectionResult detailedResult = SystemLayerDetector.runAllDetections(context);
    
    if (detailedResult.getDetectionRate() > 0.5) {
        // 超过一半的检测项阳性，确定为模拟器
        Log.w(TAG, "确认检测到模拟器环境");
        // 可以采取相应措施，如限制功能、弹出警告等
    }
}
```

### 自定义检测组合

根据业务需求选择特定的检测方法进行组合：

```java
// 创建自定义检测结果
SystemLayerDetector.DetectionResult customResult = new SystemLayerDetector.DetectionResult();

// 仅选择安全性相关的检测方法
SystemLayerDetector.addDetectionResult(customResult, "系统属性", 
    SystemLayerDetector.detectByBuildProperties(context));
SystemLayerDetector.addDetectionResult(customResult, "文件检测", 
    SystemLayerDetector.detectBySpecificFiles(context));
SystemLayerDetector.addDetectionResult(customResult, "Hook框架", 
    SystemLayerDetector.detectHookFrameworks(context));
SystemLayerDetector.addDetectionResult(customResult, "ADB调试", 
    SystemLayerDetector.detectADBDebugging(context));

// 分析自定义检测结果
if (customResult.isEmulator()) {
    Log.e(TAG, "检测到安全相关的模拟器特征");
}
```

### 单独检测方法使用

如果只需要确认某一特定特征，可以使用单独的检测方法：

```java
// 检查是否存在Hook框架
boolean hasHook = SystemLayerDetector.detectHookFrameworks(context);
if (hasHook) {
    Log.w(TAG, "检测到Xposed或Frida框架");
    // 采取相应措施
}

// 检查是否为Android SDK模拟器
boolean isSdkEmulator = SystemLayerDetector.detectByNetworkConfiguration(context);
if (isSdkEmulator) {
    Log.w(TAG, "检测到Android SDK模拟器的网络特征");
}

// 检查系统时间是否异常
boolean abnormalTime = SystemLayerDetector.detectBySystemTime(context);
if (abnormalTime) {
    Log.w(TAG, "检测到系统时间异常");
}
```

## 集成指南

### 添加依赖

将SystemLayerDetector类复制到你的Android项目的相应包路径下。推荐的包路径为com.emulator.detector.systemlayer，你可以根据项目结构进行调整。

### 配置权限

根据需要使用的检测方法，在AndroidManifest.xml中添加相应权限：

```xml
<!-- 设备ID检测需要 -->
<uses-permission android:name="android.permission.READ_PHONE_STATE" />

<!-- 网络相关检测可能需要 -->
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
```

### 运行时权限处理

对于READ_PHONE_STATE权限，由于它属于危险权限，需要在运行时请求用户授权：

```java
// 检查权限
if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) 
        != PackageManager.PERMISSION_GRANTED) {
    // 请求权限
    ActivityCompat.requestPermissions(this,
        new String[]{Manifest.permission.READ_PHONE_STATE},
        REQUEST_CODE_PHONE_STATE);
} else {
    // 权限已获取，可以执行检测
    performDetection();
}
```

## 最佳实践

在使用本检测库时，建议遵循以下最佳实践以获得最佳的检测效果和用户体验：

首先是分层检测策略，建议在应用启动时使用quickDetect进行初步筛查，如果初步检测结果为阳性，再使用runAllDetections进行详细检测。这种策略可以在保证安全性的同时，最小化对应用启动性能的影响。

其次是结果综合判断，不建议仅根据单一检测方法的结果做出最终判断。真实设备有时可能表现出某些模拟器特征（如已root的真实设备可能存在模拟器特有的文件），因此建议综合多个检测方法的结果进行判断。当阳性率超过一定阈值（如30%至50%）时，再认定为模拟器环境更为合理。

第三是定期更新检测规则，模拟器软件在不断更新以规避检测，建议定期关注模拟器检测领域的新进展，适时更新检测库的关键词列表和检测逻辑。

第四是隐私合规性提醒，在使用本检测库时，请确保符合相关法律法规和隐私政策的要求。向用户清晰说明检测的目的和范围，并获得用户的知情同意。

## 常见问题解答

问：检测结果为阳性但设备确实是真实设备怎么办？

这种情况通常发生在已root的真实设备或安装了模拟器相关应用的设备上。建议调高检测阈值或排除某些检测方法。你可以根据具体业务场景定制检测策略，对于非安全性要求极高的场景，可以适当放宽检测标准。

问：如何减少误报？

可以采取以下措施减少误报：一是将EMULATOR_APP_THRESHOLD阈值调高，减少因安装模拟器应用导致的误报；二是排除某些在特定设备上容易产生误报的检测方法；三是结合应用自身的业务逻辑进行综合判断。

问：检测方法对性能的影响如何？

大部分检测方法都是轻量级的，执行时间在毫秒级。runAllDetections方法由于执行12种检测方法，总耗时可能在100-500毫秒之间。建议在后台线程执行检测，避免阻塞主线程影响用户体验。

问：是否支持在Native层使用？

当前版本仅提供Java层的实现。如果需要在Native层使用，可以使用JNI调用Java方法，或者基于本库的检测逻辑用C/C++重新实现。

## 更新日志

版本1.0.0（初始版本）：完成12种系统层检测方法的实现；提供DetectionResult结果封装类；提供runAllDetections和quickDetect辅助方法；包含完整的中文注释和日志输出；支持Android 5.0及以上版本。

## 许可证

本项目采用Apache License 2.0许可证开源。

## 贡献指南

欢迎对本检测库进行改进和扩展。如果你发现了bug或有新的检测方法建议，请提交Issue或Pull Request。

## 联系方式

如有问题或建议，请联系项目维护团队。
