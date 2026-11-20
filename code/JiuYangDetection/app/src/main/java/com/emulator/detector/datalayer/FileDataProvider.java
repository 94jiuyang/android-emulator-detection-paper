package com.emulator.detector.datalayer;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

/**
 * 文件数据提供者
 * 用于采集文件系统相关的数据
 */
public class FileDataProvider implements DataProvider {
    private Context context;
    
    @Override
    public void initialize(Context context) {
        this.context = context;
    }
    
    @Override
    public void collectData(DataModel model) {
        // 检查模拟器特有文件
        String[] emulatorSpecificFiles = {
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
        
        for (String filePath : emulatorSpecificFiles) {
            boolean exists = checkFileExists(filePath);
            model.setData("file.exists." + filePath.replace("/", "_"), String.valueOf(exists), DataCollectionStatus.SUCCESS);
        }
        
        // 检查/proc/tty/drivers是否包含goldfish
        boolean hasGoldfish = checkProcTtyDriversForGoldfish();
        model.setData("file.proc.tty.drivers.goldfish", String.valueOf(hasGoldfish), DataCollectionStatus.SUCCESS);
        
        // 检查/proc/cpuinfo中的CPU信息
        boolean hasEmulatorCpuInfo = checkCpuInfoForEmulator();
        model.setData("file.proc.cpuinfo.emulator", String.valueOf(hasEmulatorCpuInfo), DataCollectionStatus.SUCCESS);
        
        // 检查/dev目录下的模拟器设备
        boolean hasEmulatorDevices = checkDevDirectoryForEmulator();
        model.setData("file.dev.emulator.devices", String.valueOf(hasEmulatorDevices), DataCollectionStatus.SUCCESS);
    }
    
    @Override
    public boolean checkPermission(Context context) {
        // 文件读取不需要权限
        return true;
    }
    
    /**
     * 检查文件是否存在
     * @param filePath 文件路径
     * @return true表示文件存在
     */
    private boolean checkFileExists(String filePath) {
        try {
            File file = new File(filePath);
            return file.exists() && file.canRead();
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 检查/proc/tty/drivers是否包含goldfish
     * @return true表示包含goldfish
     */
    private boolean checkProcTtyDriversForGoldfish() {
        try {
            File file = new File("/proc/tty/drivers");
            if (!file.exists()) {
                return false;
            }
            
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                
                while ((line = reader.readLine()) != null) {
                    if (line.toLowerCase().contains("goldfish")) {
                        return true;
                    }
                }
            }
            
            return false;
        } catch (IOException e) {
            return false;
        }
    }
    
    /**
     * 检查/proc/cpuinfo中的CPU信息
     * @return true表示包含模拟器特征
     */
    private boolean checkCpuInfoForEmulator() {
        try {
            File file = new File("/proc/cpuinfo");
            if (!file.exists()) {
                return false;
            }
            
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                
                while ((line = reader.readLine()) != null) {
                    String lowerLine = line.toLowerCase();
                    if (lowerLine.contains("goldfish") || 
                        lowerLine.contains("qemu") ||
                        lowerLine.contains("emulator")) {
                        return true;
                    }
                }
            }
            
            return false;
        } catch (IOException e) {
            return false;
        }
    }
    
    /**
     * 检查/dev目录下的模拟器设备
     * @return true表示检测到模拟器设备
     */
    private boolean checkDevDirectoryForEmulator() {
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
}
