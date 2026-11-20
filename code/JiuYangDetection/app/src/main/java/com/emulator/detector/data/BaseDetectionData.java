package com.emulator.detector.data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 检测数据基础实现类
 * 提供了DetectionData接口的通用实现
 */
public abstract class BaseDetectionData implements DetectionData {
    
    protected final String dataType;
    protected final String dataId;
    protected final Map<String, Object> rawData;
    protected final Map<String, Object> processedData;
    
    public BaseDetectionData(String dataType) {
        this.dataType = dataType;
        this.dataId = dataType + "_" + System.currentTimeMillis();
        this.rawData = new LinkedHashMap<>();
        this.processedData = new LinkedHashMap<>();
    }
    
    @Override
    public String getDataType() {
        return dataType;
    }
    
    @Override
    public String getDataId() {
        return dataId;
    }
    
    @Override
    public Map<String, Object> getRawData() {
        return rawData;
    }
    
    @Override
    public Map<String, Object> getProcessedData() {
        return processedData;
    }
    
    @Override
    public void setData(Map<String, Object> data) {
        if (data != null) {
            rawData.putAll(data);
        }
    }
    
    @Override
    public void addData(String key, Object value) {
        rawData.put(key, value);
    }
    
    @Override
    public boolean containsKey(String key) {
        return rawData.containsKey(key) || processedData.containsKey(key);
    }
    
    @Override
    public Object get(String key) {
        if (rawData.containsKey(key)) {
            return rawData.get(key);
        }
        return processedData.get(key);
    }
    
    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data_type", dataType);
        result.put("data_id", dataId);
        result.put("raw_data", rawData);
        result.put("processed_data", processedData);
        return result;
    }
    
    @Override
    public String toJson() {
        return toJsonInternal(toMap());
    }
    
    protected String toJsonInternal(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        int count = 0;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            count++;
            sb.append("\"").append(entry.getKey()).append("\": ");
            sb.append(valueToJson(entry.getValue(), 1));
            if (count < map.size()) {
                sb.append(",");
            }
        }
        sb.append("}");
        return sb.toString();
    }
    
    protected String valueToJson(Object value, int indent) {
        if (value == null) {
            return "null";
        } else if (value instanceof Map) {
            Map<?, ?> mapValue = (Map<?, ?>) value;
            if (mapValue.isEmpty()) {
                return "{}";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            int count = 0;
            for (Map.Entry<?, ?> entry : mapValue.entrySet()) {
                count++;
                sb.append("\"").append(entry.getKey()).append("\": ");
                sb.append(valueToJson(entry.getValue(), indent + 1));
                if (count < mapValue.size()) {
                    sb.append(",");
                }
            }
            sb.append("}");
            return sb.toString();
        } else if (value instanceof java.util.List) {
            java.util.List<?> listValue = (java.util.List<?>) value;
            if (listValue.isEmpty()) {
                return "[]";
            }
            StringBuilder sb = new StringBuilder();
            sb.append("[");
            for (int i = 0; i < listValue.size(); i++) {
                sb.append(valueToJson(listValue.get(i), indent + 1));
                if (i < listValue.size() - 1) {
                    sb.append(",");
                }
            }
            sb.append("]");
            return sb.toString();
        } else if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        } else {
            return "\"" + escapeJson(value.toString()) + "\"";
        }
    }
    
    protected String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
    
    /**
     * 处理数据
     * 子类可以重写此方法来实现特定的数据处理逻辑
     */
    public void processData() {
        // 默认实现，子类可以重写
    }
}
