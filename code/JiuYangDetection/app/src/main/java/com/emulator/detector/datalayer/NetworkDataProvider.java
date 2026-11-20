package com.emulator.detector.datalayer;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/**
 * 网络数据提供者
 * 用于采集网络相关的数据
 */
public class NetworkDataProvider implements DataProvider {
    private Context context;
    
    @Override
    public void initialize(Context context) {
        this.context = context;
    }
    
    @Override
    public void collectData(DataModel model) {
        // 获取本机IP地址
        String ipAddress = getLocalIpAddress();
        model.setData("network.ip.address", ipAddress, DataCollectionStatus.SUCCESS);
        
        // 检查是否为模拟器IP地址
        boolean isEmulatorIp = isEmulatorIpAddress(ipAddress);
        model.setData("network.ip.emulator", String.valueOf(isEmulatorIp), DataCollectionStatus.SUCCESS);
        
        // 获取网络接口名称
        String networkInterface = getNetworkInterfaceName();
        model.setData("network.interface.name", networkInterface, DataCollectionStatus.SUCCESS);
        
        // 检查是否为模拟器网络接口
        boolean isEmulatorInterface = isEmulatorNetworkInterface(networkInterface);
        model.setData("network.interface.emulator", String.valueOf(isEmulatorInterface), DataCollectionStatus.SUCCESS);
        
        // 获取MAC地址
        String macAddress = getMacAddress();
        model.setData("network.mac.address", macAddress, DataCollectionStatus.SUCCESS);
        
        // 检查是否为虚拟MAC地址
        boolean isVirtualMac = isVirtualMacAddress(macAddress);
        model.setData("network.mac.virtual", String.valueOf(isVirtualMac), DataCollectionStatus.SUCCESS);
        
        // 检查网络类型
        boolean isEmulatorNetwork = isEmulatorNetworkType(context);
        model.setData("network.type.emulator", String.valueOf(isEmulatorNetwork), DataCollectionStatus.SUCCESS);
    }
    
    @Override
    public boolean checkPermission(Context context) {
        // 网络信息获取不需要权限
        return true;
    }
    
    /**
     * 获取本机IP地址
     * @return IP地址字符串
     */
    private String getLocalIpAddress() {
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
            return null;
        }
    }
    
    /**
     * 检查是否为模拟器IP地址
     * @param ipAddress IP地址
     * @return true表示是模拟器IP
     */
    private boolean isEmulatorIpAddress(String ipAddress) {
        if (ipAddress == null || ipAddress.isEmpty()) {
            return false;
        }
        
        return ipAddress.startsWith("10.0.2.");
    }
    
    /**
     * 获取网络接口名称
     * @return 网络接口名称
     */
    private String getNetworkInterfaceName() {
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
     * @param interfaceName 接口名称
     * @return true表示是模拟器接口
     */
    private boolean isEmulatorNetworkInterface(String interfaceName) {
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
     * @return MAC地址字符串
     */
    private String getMacAddress() {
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
     * @param macAddress MAC地址
     * @return true表示是虚拟MAC
     */
    private boolean isVirtualMacAddress(String macAddress) {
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
     * @param context 上下文对象
     * @return true表示是模拟器网络
     */
    private boolean isEmulatorNetworkType(Context context) {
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
            return type == ConnectivityManager.TYPE_WIFI;
                    
        } catch (Exception e) {
            return false;
        }
    }
}
