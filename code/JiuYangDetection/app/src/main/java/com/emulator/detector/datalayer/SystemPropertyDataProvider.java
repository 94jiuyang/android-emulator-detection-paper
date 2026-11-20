package com.emulator.detector.datalayer;

import android.content.Context;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Method;

/**
 * 系统属性数据提供者
 * 用于采集系统属性数据
 */
public class SystemPropertyDataProvider implements DataProvider {
    private Context context;
    
    @Override
    public void initialize(Context context) {
        this.context = context;
    }
    
    @Override
    public void collectData(DataModel model) {
        // 采集系统属性
        String[] propertyNames = {
            "ro.build.model",
            "ro.product.brand",
            "ro.product.device",
            "ro.product.manufacturer",
            "ro.hardware",
            "ro.bootloader",
            "ro.build.fingerprint",
            "ro.build.product",
            "ro.product.name",
            "ro.build.description"
        };
        
        for (String propertyName : propertyNames) {
            try {
                String value = getSystemProperty(propertyName);
                model.setData(propertyName, value, DataCollectionStatus.SUCCESS);
            } catch (Exception e) {
                model.setData(propertyName, null, DataCollectionStatus.ERROR);
            }
        }
        
        // 采集Build类中的属性
        model.setData("build.brand", Build.BRAND, DataCollectionStatus.SUCCESS);
        model.setData("build.model", Build.MODEL, DataCollectionStatus.SUCCESS);
        model.setData("build.manufacturer", Build.MANUFACTURER, DataCollectionStatus.SUCCESS);
        model.setData("build.product", Build.PRODUCT, DataCollectionStatus.SUCCESS);
        model.setData("build.hardware", Build.HARDWARE, DataCollectionStatus.SUCCESS);
        model.setData("build.fingerprint", Build.FINGERPRINT, DataCollectionStatus.SUCCESS);
    }
    
    @Override
    public boolean checkPermission(Context context) {
        // 系统属性读取不需要权限
        return true;
    }
    
    /**
     * 获取系统属性值
     * @param propertyName 属性名称
     * @return 属性值
     */
    private String getSystemProperty(String propertyName) {
        try {
            // 尝试使用SystemProperties.get()方法（需要反射）
            Class<?> systemPropertiesClass = Class.forName("android.os.SystemProperties");
            Method getMethod = systemPropertiesClass.getMethod("get", String.class);
            String value = (String) getMethod.invoke(null, propertyName);
            return value;
        } catch (Exception e) {
            // 如果反射失败，尝试从build.prop文件读取
            return readBuildProp(propertyName);
        }
    }
    
    /**
     * 从build.prop文件读取属性值
     * @param propertyName 属性名称
     * @return 属性值
     */
    private String readBuildProp(String propertyName) {
        try {
            File file = new File("/system/build.prop");
            if (!file.exists()) {
                return null;
            }
            
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith(propertyName + "=")) {
                        String value = line.substring(propertyName.length() + 1);
                        return value;
                    }
                }
            }
            
            return null;
        } catch (IOException e) {
            return null;
        }
    }
}
