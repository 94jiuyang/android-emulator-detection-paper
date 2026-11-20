package com.emulator.detector.permission;

/**
 * 权限请求回调接口
 * 用于处理权限请求的结果
 */
public interface PermissionCallback {
    
    /**
     * 权限请求成功
     */
    void onPermissionGranted();
    
    /**
     * 权限请求失败
     * @param missingPermissions 缺失的权限
     */
    void onPermissionDenied(String[] missingPermissions);
    
    /**
     * 权限请求被取消
     */
    void onPermissionCanceled();
}
