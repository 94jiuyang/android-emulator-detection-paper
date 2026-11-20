package com.emulator.detector.permission;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限管理类
 * 负责检查和请求权限，确保检测过程不会因权限问题中断
 */
public class PermissionManager {
    
    private static final String TAG = "PermissionManager";
    private static PermissionManager instance;
    
    private final Context context;
    
    private PermissionManager(Context context) {
        this.context = context.getApplicationContext();
    }
    
    public static PermissionManager getInstance(Context context) {
        if (instance == null) {
            synchronized (PermissionManager.class) {
                if (instance == null) {
                    instance = new PermissionManager(context);
                }
            }
        }
        return instance;
    }
    
    /**
     * 检查单个权限
     */
    public boolean checkPermission(String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * 检查多个权限
     */
    public boolean checkPermissions(String[] permissions) {
        for (String permission : permissions) {
            if (!checkPermission(permission)) {
                return false;
            }
        }
        return true;
    }
    
    /**
     * 获取缺失的权限
     */
    public String[] getMissingPermissions(String[] permissions) {
        List<String> missingPermissions = new ArrayList<>();
        for (String permission : permissions) {
            if (!checkPermission(permission)) {
                missingPermissions.add(permission);
            }
        }
        return missingPermissions.toArray(new String[0]);
    }
    
    /**
     * 检查是否需要请求权限
     */
    public boolean shouldRequestPermissions(String[] permissions) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false;
        }
        return getMissingPermissions(permissions).length > 0;
    }
    
    /**
     * 获取权限状态描述
     */
    public String getPermissionStatusDescription(String[] permissions) {
        List<String> missingPermissions = new ArrayList<>();
        for (String permission : permissions) {
            if (!checkPermission(permission)) {
                missingPermissions.add(permission);
            }
        }
        
        if (missingPermissions.isEmpty()) {
            return "所有权限已授予";
        } else {
            return "缺少以下权限: " + String.join(", ", missingPermissions);
        }
    }
    
    /**
     * 记录权限状态
     */
    public void logPermissionStatus(String[] permissions) {
        for (String permission : permissions) {
            boolean granted = checkPermission(permission);
            Log.d(TAG, "权限状态 - " + permission + ": " + (granted ? "已授予" : "未授予"));
        }
    }
    
    /**
     * 获取权限友好名称
     */
    public String getPermissionFriendlyName(String permission) {
        switch (permission) {
            case android.Manifest.permission.READ_EXTERNAL_STORAGE:
                return "读取存储权限";
            case android.Manifest.permission.WRITE_EXTERNAL_STORAGE:
                return "写入存储权限";
            case android.Manifest.permission.READ_PHONE_STATE:
                return "读取电话状态权限";
            case android.Manifest.permission.READ_SMS:
                return "读取短信权限";
            case android.Manifest.permission.READ_CALL_LOG:
                return "读取通话记录权限";
            case android.Manifest.permission.ACCESS_NETWORK_STATE:
                return "访问网络状态权限";
            default:
                return permission;
        }
    }
}
