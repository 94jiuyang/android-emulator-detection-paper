package com.emulator.detector.data;

import android.content.Context;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 基于文件系统的数据存储实现
 * 使用JSON文件存储检测数据
 */
public class FileDataStorage implements DataStorage {
    
    private static final String STORAGE_DIR = "detection_data";
    private File storageDirectory;
    
    @Override
    public void init(Context context) {
        boolean isExternal = android.os.Environment.getExternalStorageState().equals(
                android.os.Environment.MEDIA_MOUNTED);
        
        if (isExternal) {
            storageDirectory = new File(context.getExternalFilesDir(null), STORAGE_DIR);
        } else {
            storageDirectory = new File(context.getFilesDir(), STORAGE_DIR);
        }
        
        if (!storageDirectory.exists()) {
            storageDirectory.mkdirs();
        }
    }
    
    @Override
    public boolean saveData(DetectionData data) {
        try {
            String fileName = data.getDataId() + ".json";
            File file = new File(storageDirectory, fileName);
            
            FileWriter writer = new FileWriter(file);
            writer.write(data.toJson());
            writer.close();
            
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    @Override
    public boolean saveDataList(List<DetectionData> dataList) {
        boolean allSuccess = true;
        for (DetectionData data : dataList) {
            if (!saveData(data)) {
                allSuccess = false;
            }
        }
        return allSuccess;
    }
    
    @Override
    public DetectionData loadData(String dataId) {
        try {
            String fileName = dataId + ".json";
            File file = new File(storageDirectory, fileName);
            
            if (!file.exists()) {
                return null;
            }
            
            FileReader reader = new FileReader(file);
            StringBuilder sb = new StringBuilder();
            int charRead;
            while ((charRead = reader.read()) != -1) {
                sb.append((char) charRead);
            }
            reader.close();
            
            // 这里需要实现JSON解析，将JSON字符串转换为DetectionData对象
            // 由于时间限制，这里返回null，实际项目中需要实现完整的解析逻辑
            return null;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
    
    @Override
    public List<DetectionData> loadDataByType(String dataType) {
        List<DetectionData> dataList = new ArrayList<>();
        File[] files = storageDirectory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().startsWith(dataType)) {
                    // 解析文件内容并添加到列表
                }
            }
        }
        return dataList;
    }
    
    @Override
    public List<DetectionData> loadAllData() {
        List<DetectionData> dataList = new ArrayList<>();
        File[] files = storageDirectory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".json")) {
                    // 解析文件内容并添加到列表
                }
            }
        }
        return dataList;
    }
    
    @Override
    public boolean deleteData(String dataId) {
        String fileName = dataId + ".json";
        File file = new File(storageDirectory, fileName);
        return file.delete();
    }
    
    @Override
    public boolean clearAllData() {
        File[] files = storageDirectory.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        return true;
    }
    
    @Override
    public String getStorageDirectory() {
        return storageDirectory.getAbsolutePath();
    }
}
