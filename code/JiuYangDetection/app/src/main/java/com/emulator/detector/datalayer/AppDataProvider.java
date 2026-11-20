package com.emulator.detector.datalayer;

import android.content.Context;
import android.Manifest;
import android.content.ContentResolver;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用数据提供者
 * 用于采集应用相关的数据
 */
public class AppDataProvider implements DataProvider {
    private Context context;
    
    @Override
    public void initialize(Context context) {
        this.context = context;
    }
    
    @Override
    public void collectData(DataModel model) {
        // 检查已安装应用
        collectInstalledApps(model);
        
        // 检查用户数据
        collectUserData(model);
    }
    
    @Override
    public boolean checkPermission(Context context) {
        // 检查是否有必要的权限
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED ||
               ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED ||
               ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * 采集已安装应用数据
     * @param model 数据模型
     */
    private void collectInstalledApps(DataModel model) {
        try {
            PackageManager pm = context.getPackageManager();
            List<ApplicationInfo> installedApps = pm.getInstalledApplications(0);
            
            if (installedApps == null || installedApps.isEmpty()) {
                model.setData("app.installed.count", "0", DataCollectionStatus.SUCCESS);
                return;
            }
            
            model.setData("app.installed.count", String.valueOf(installedApps.size()), DataCollectionStatus.SUCCESS);
            
            // 检查模拟器特有应用
            String[] emulatorAppPackages = {
                "com.bluestacks", "com.bignox.app", "com.genymotion.gmplayer", 
                "com.microvirt.launcher2", "com.android.emu", "com.qemu.hardware",
                "com.noxplayer", "com.kongyun.appstore", "com.mumu.store"
            };
            
            int emulatorAppCount = 0;
            List<String> emulatorApps = new ArrayList<>();
            
            for (ApplicationInfo app : installedApps) {
                String packageName = app.packageName;
                if (packageName == null) {
                    continue;
                }
                
                for (String emulatorPackage : emulatorAppPackages) {
                    if (packageName.toLowerCase().contains(emulatorPackage.toLowerCase())) {
                        emulatorApps.add(packageName);
                        emulatorAppCount++;
                        break;
                    }
                }
            }
            
            model.setData("app.emulator.count", String.valueOf(emulatorAppCount), DataCollectionStatus.SUCCESS);
            model.setData("app.emulator.list", String.join(",", emulatorApps), DataCollectionStatus.SUCCESS);
            
            // 检查是否缺少真实设备常见应用
            boolean missingCommonApps = isMissingCommonApps(installedApps, pm);
            model.setData("app.common.missing", String.valueOf(missingCommonApps), DataCollectionStatus.SUCCESS);
            
        } catch (Exception e) {
            model.setData("app.installed.count", null, DataCollectionStatus.ERROR);
        }
    }
    
    /**
     * 采集用户数据
     * @param model 数据模型
     */
    private void collectUserData(DataModel model) {
        // 检查联系人数量
        int contactCount = queryContactCount(context);
        if (contactCount == -1) {
            model.setData("user.contacts.count", null, DataCollectionStatus.PERMISSION_DENIED);
        } else {
            model.setData("user.contacts.count", String.valueOf(contactCount), DataCollectionStatus.SUCCESS);
        }
        
        // 检查短信数量
        int smsCount = querySmsCount(context);
        if (smsCount == -1) {
            model.setData("user.sms.count", null, DataCollectionStatus.PERMISSION_DENIED);
        } else {
            model.setData("user.sms.count", String.valueOf(smsCount), DataCollectionStatus.SUCCESS);
        }
        
        // 检查通话记录数量
        int callCount = queryCallLogCount(context);
        if (callCount == -1) {
            model.setData("user.calls.count", null, DataCollectionStatus.PERMISSION_DENIED);
        } else {
            model.setData("user.calls.count", String.valueOf(callCount), DataCollectionStatus.SUCCESS);
        }
    }
    
    /**
     * 检查是否缺少真实设备常见应用
     * @param installedApps 已安装应用列表
     * @param pm PackageManager实例
     * @return true表示缺少常见应用
     */
    private boolean isMissingCommonApps(List<ApplicationInfo> installedApps, PackageManager pm) {
        // 真实设备常见的应用
        String[] commonApps = {
            "com.google.android.gsf",        // Google Services Framework
            "com.google.android.gms",        // Google Play Services
            "com.android.vending",           // Google Play Store
            "com.google.android.apps.photos", // Google Photos
            "com.android.chrome",             // Chrome
            "com.facebook.katana",                // Facebook 主应用
            "com.google.android.youtube",          // YouTube
            "com.whatsapp",                        // WhatsApp
            "com.instagram.android",                // Instagram
            "com.zhiliaoapp.musically",             // TikTok (国际版)
            "com.tencent.mm",                       // 微信 WeChat
            "com.facebook.orca",                    // Messenger
            "org.telegram.messenger",                // Telegram
            "com.ss.android.ugc.aweme",              // 抖音 (中国版)
            "com.tencent.mobileqq"                   // QQ
        };
        
        int foundCount = 0;
        
        for (String app : commonApps) {
            try {
                pm.getPackageInfo(app, 0);
                foundCount++;
            } catch (PackageManager.NameNotFoundException e) {
                // 应用不存在
            }
        }
        
        // 如果以上的常见应用少于2个，则可能是模拟器
        return foundCount < 1;
    }
    
    /**
     * 查询联系人数量
     * @param context 上下文
     * @return 联系人数量，-1表示无权限
     */
    private int queryContactCount(Context context) {
        try {
            if (!checkContactPermission(context)) {
                return -1;
            }
            
            ContentResolver resolver = context.getContentResolver();
            Uri uri = android.provider.ContactsContract.Contacts.CONTENT_URI;
            
            try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                if (cursor != null) {
                    return cursor.getCount();
                }
            }
            return 0;
            
        } catch (Exception e) {
            return -1;
        }
    }
    
    /**
     * 查询短信数量
     * @param context 上下文
     * @return 短信数量，-1表示无权限
     */
    private int querySmsCount(Context context) {
        try {
            if (!checkSmsPermission(context)) {
                return -1;
            }
            
            ContentResolver resolver = context.getContentResolver();
            Uri uri = Uri.parse("content://sms");
            
            try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                if (cursor != null) {
                    return cursor.getCount();
                }
            }
            return 0;
            
        } catch (Exception e) {
            return -1;
        }
    }
    
    /**
     * 查询通话记录数量
     * @param context 上下文
     * @return 通话记录数量，-1表示无权限
     */
    private int queryCallLogCount(Context context) {
        try {
            if (!checkCallLogPermission(context)) {
                return -1;
            }
            
            ContentResolver resolver = context.getContentResolver();
            Uri uri = Uri.parse("content://call_log/calls");
            
            try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                if (cursor != null) {
                    return cursor.getCount();
                }
            }
            return 0;
            
        } catch (Exception e) {
            return -1;
        }
    }
    
    /**
     * 检查联系人权限
     * @param context 上下文
     * @return 是否有权限
     */
    private boolean checkContactPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * 检查短信权限
     * @param context 上下文
     * @return 是否有权限
     */
    private boolean checkSmsPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * 检查通话记录权限
     * @param context 上下文
     * @return 是否有权限
     */
    private boolean checkCallLogPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED;
    }
}
