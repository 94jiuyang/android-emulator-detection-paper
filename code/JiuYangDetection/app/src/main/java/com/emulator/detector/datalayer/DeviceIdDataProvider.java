package com.emulator.detector.datalayer;

import android.content.Context;
import android.Manifest;
import android.os.Build;
import android.telephony.TelephonyManager;
import androidx.core.content.ContextCompat;

/**
 * 设备ID数据提供者
 * 用于采集设备ID相关的数据
 */
public class DeviceIdDataProvider implements DataProvider {
    private Context context;
    
    @Override
    public void initialize(Context context) {
        this.context = context;
    }
    
    @Override
    public void collectData(DataModel model) {
        try {
            TelephonyManager tm = (TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE);
            
            if (tm == null) {
                model.setData("device.id.imei", null, DataCollectionStatus.NOT_AVAILABLE);
                model.setData("device.id.imsi", null, DataCollectionStatus.NOT_AVAILABLE);
                return;
            }
            
            // 检查权限
            if (!checkPermission(context)) {
                model.setData("device.id.imei", null, DataCollectionStatus.PERMISSION_DENIED);
                model.setData("device.id.imsi", null, DataCollectionStatus.PERMISSION_DENIED);
                return;
            }
            
            // 获取IMEI
            String imei = getDeviceId(tm);
            if (imei == null) {
                // 检查是否是权限被拒绝
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        tm.getImei();
                    } else {
                        tm.getDeviceId();
                    }
                } catch (SecurityException e) {
                    model.setData("device.id.imei", null, DataCollectionStatus.PERMISSION_DENIED);
                } catch (Exception e) {
                    model.setData("device.id.imei", null, DataCollectionStatus.ERROR);
                }
            } else {
                model.setData("device.id.imei", imei, DataCollectionStatus.SUCCESS);
                
                // 检查TAC是否匹配模拟器
                boolean isEmulatorTac = isEmulatorTac(imei);
                model.setData("device.id.tac.emulator", String.valueOf(isEmulatorTac), DataCollectionStatus.SUCCESS);
            }
            
            // 获取IMSI
            String imsi = getSubscriberId(tm);
            if (imsi == null) {
                // 检查是否是权限被拒绝
                try {
                    tm.getSubscriberId();
                } catch (SecurityException e) {
                    model.setData("device.id.imsi", null, DataCollectionStatus.PERMISSION_DENIED);
                } catch (Exception e) {
                    model.setData("device.id.imsi", null, DataCollectionStatus.ERROR);
                }
            } else {
                model.setData("device.id.imsi", imsi, DataCollectionStatus.SUCCESS);
            }
            
            // 检查是否为默认设备ID
            boolean isDefaultImei = isDefaultDeviceId(imei);
            model.setData("device.id.imei.default", String.valueOf(isDefaultImei), DataCollectionStatus.SUCCESS);
            
            boolean isDefaultImsi = isDefaultDeviceId(imsi);
            model.setData("device.id.imsi.default", String.valueOf(isDefaultImsi), DataCollectionStatus.SUCCESS);
            
            // 检查是否有多个设备ID
            try {
                boolean hasMultipleDeviceIds = checkMultipleDeviceIds(tm);
                model.setData("device.id.multiple", String.valueOf(hasMultipleDeviceIds), DataCollectionStatus.SUCCESS);
            } catch (SecurityException e) {
                model.setData("device.id.multiple", null, DataCollectionStatus.PERMISSION_DENIED);
            } catch (Exception e) {
                model.setData("device.id.multiple", null, DataCollectionStatus.ERROR);
            }
            
        } catch (SecurityException e) {
            model.setData("device.id.imei", null, DataCollectionStatus.PERMISSION_DENIED);
            model.setData("device.id.imsi", null, DataCollectionStatus.PERMISSION_DENIED);
            model.setData("device.id.multiple", null, DataCollectionStatus.PERMISSION_DENIED);
        } catch (Exception e) {
            model.setData("device.id.imei", null, DataCollectionStatus.ERROR);
            model.setData("device.id.imsi", null, DataCollectionStatus.ERROR);
            model.setData("device.id.multiple", null, DataCollectionStatus.ERROR);
        }
    }
    
    @Override
    public boolean checkPermission(Context context) {
        // 检查是否有READ_PHONE_STATE权限
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * 获取设备ID
     * @param tm TelephonyManager实例
     * @return 设备ID
     */
    private String getDeviceId(TelephonyManager tm) {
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
     * @param tm TelephonyManager实例
     * @return 用户ID
     */
    private String getSubscriberId(TelephonyManager tm) {
        try {
            return tm.getSubscriberId();
        } catch (SecurityException e) {
            return null;
        }
    }
    
    /**
     * 检查是否为默认设备ID
     * @param deviceId 设备ID
     * @return true表示是默认ID
     */
    private boolean isDefaultDeviceId(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            return true;
        }
        
        // 默认设备ID值
        String[] defaultDeviceIds = {
            "000000000000000", "00000000000000", "123456789012345",
            "868403000000000", "990000000000000"
        };
        
        for (String defaultId : defaultDeviceIds) {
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
     * @param deviceId 设备ID
     * @return true表示是模拟器TAC
     */
    private boolean isEmulatorTac(String deviceId) {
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
     * @param tm TelephonyManager实例
     * @return true表示有多个设备ID
     */
    private boolean checkMultipleDeviceIds(TelephonyManager tm) {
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
}
