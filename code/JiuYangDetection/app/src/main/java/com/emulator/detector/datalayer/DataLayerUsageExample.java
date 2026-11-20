package com.emulator.detector.datalayer;

import android.content.Context;
import android.util.Log;

/**
 * 数据抽象层使用示例
 * 展示如何在检测方法中使用统一的数据抽象层
 */
public class DataLayerUsageExample {
    private static final String TAG = "DataLayerUsageExample";
    
    /**
     * 示例：使用数据抽象层进行系统属性检测
     * @param context 上下文
     * @return 检测结果
     */
    public static boolean detectBySystemProperties(Context context) {
        // 初始化数据管理器
        DataManager dataManager = DataManager.getInstance();
        dataManager.initialize(context);
        
        // 检查系统属性数据
        String model = dataManager.getData("ro.build.model");
        String brand = dataManager.getData("ro.product.brand");
        String manufacturer = dataManager.getData("ro.product.manufacturer");
        String hardware = dataManager.getData("ro.hardware");
        
        // 检查数据是否可用
        boolean isModelAvailable = dataManager.isDataAvailable("ro.build.model");
        boolean isBrandAvailable = dataManager.isDataAvailable("ro.product.brand");
        boolean isManufacturerAvailable = dataManager.isDataAvailable("ro.product.manufacturer");
        boolean isHardwareAvailable = dataManager.isDataAvailable("ro.hardware");
        
        Log.d(TAG, "Model: " + model + " (available: " + isModelAvailable + ")");
        Log.d(TAG, "Brand: " + brand + " (available: " + isBrandAvailable + ")");
        Log.d(TAG, "Manufacturer: " + manufacturer + " (available: " + isManufacturerAvailable + ")");
        Log.d(TAG, "Hardware: " + hardware + " (available: " + isHardwareAvailable + ")");
        
        // 检测模拟器特征
        boolean isEmulator = false;
        
        // 检查系统属性是否包含模拟器关键词
        if (isModelAvailable && containsEmulatorKeyword(model)) {
            isEmulator = true;
        } else if (isBrandAvailable && containsEmulatorKeyword(brand)) {
            isEmulator = true;
        } else if (isManufacturerAvailable && containsEmulatorKeyword(manufacturer)) {
            isEmulator = true;
        } else if (isHardwareAvailable && containsEmulatorKeyword(hardware)) {
            isEmulator = true;
        }
        
        return isEmulator;
    }
    
    /**
     * 示例：使用数据抽象层进行文件检测
     * @param context 上下文
     * @return 检测结果
     */
    public static boolean detectByFiles(Context context) {
        // 初始化数据管理器
        DataManager dataManager = DataManager.getInstance();
        dataManager.initialize(context);
        
        // 检查模拟器特有文件
        boolean hasQemuPipe = Boolean.parseBoolean(dataManager.getData("file.exists._dev_qemu_pipe"));
        boolean hasQemudSocket = Boolean.parseBoolean(dataManager.getData("file.exists._dev_socket_qemud"));
        boolean hasGoldfish = Boolean.parseBoolean(dataManager.getData("file.proc.tty.drivers.goldfish"));
        boolean hasEmulatorCpuInfo = Boolean.parseBoolean(dataManager.getData("file.proc.cpuinfo.emulator"));
        
        Log.d(TAG, "hasQemuPipe: " + hasQemuPipe);
        Log.d(TAG, "hasQemudSocket: " + hasQemudSocket);
        Log.d(TAG, "hasGoldfish: " + hasGoldfish);
        Log.d(TAG, "hasEmulatorCpuInfo: " + hasEmulatorCpuInfo);
        
        // 只要检测到任何一个模拟器文件特征，就认为是模拟器
        return hasQemuPipe || hasQemudSocket || hasGoldfish || hasEmulatorCpuInfo;
    }
    
    /**
     * 示例：使用数据抽象层进行网络检测
     * @param context 上下文
     * @return 检测结果
     */
    public static boolean detectByNetwork(Context context) {
        // 初始化数据管理器
        DataManager dataManager = DataManager.getInstance();
        dataManager.initialize(context);
        
        // 检查网络特征
        boolean isEmulatorIp = Boolean.parseBoolean(dataManager.getData("network.ip.emulator"));
        boolean isEmulatorInterface = Boolean.parseBoolean(dataManager.getData("network.interface.emulator"));
        boolean isVirtualMac = Boolean.parseBoolean(dataManager.getData("network.mac.virtual"));
        boolean isEmulatorNetwork = Boolean.parseBoolean(dataManager.getData("network.type.emulator"));
        
        Log.d(TAG, "isEmulatorIp: " + isEmulatorIp);
        Log.d(TAG, "isEmulatorInterface: " + isEmulatorInterface);
        Log.d(TAG, "isVirtualMac: " + isVirtualMac);
        Log.d(TAG, "isEmulatorNetwork: " + isEmulatorNetwork);
        
        // 只要检测到任何一个网络异常特征，就认为是模拟器
        return isEmulatorIp || isEmulatorInterface || isVirtualMac || isEmulatorNetwork;
    }
    
    /**
     * 检查值是否包含模拟器关键词
     * @param value 要检查的值
     * @return true表示包含关键词
     */
    private static boolean containsEmulatorKeyword(String value) {
        if (value == null) {
            return false;
        }
        
        String lowerValue = value.toLowerCase();
        String[] emulatorKeywords = {
            "emulator", "generic", "sdk", "goldfish", "droid4x", 
            "vbox", "virtualbox", "genymotion", "bluestacks", "nox", "qemu"
        };
        
        for (String keyword : emulatorKeywords) {
            if (lowerValue.contains(keyword)) {
                return true;
            }
        }
        
        return false;
    }
}
