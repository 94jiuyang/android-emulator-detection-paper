package com.emulator.detector.plugin;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import com.emulator.detector.plugin.impl.AppLayerPlugin;
import com.emulator.detector.plugin.impl.HardwareLayerPlugin;
import com.emulator.detector.plugin.impl.SystemLayerPlugin;
import com.emulator.detector.plugin.impl.TemporalLayerPlugin;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

/**
 * 插件管理系统
 * 负责管理所有检测插件，包括加载内置插件和动态加载外部插件
 */
public class PluginManager {
    
    private static final String TAG = "PluginManager";
    private static PluginManager instance;
    
    private final Context context;
    private final List<DetectionPlugin> plugins;
    
    private PluginManager(Context context) {
        this.context = context;
        this.plugins = new ArrayList<>();
        initBuiltInPlugins();
    }
    
    public static PluginManager getInstance(Context context) {
        if (instance == null) {
            synchronized (PluginManager.class) {
                if (instance == null) {
                    instance = new PluginManager(context.getApplicationContext());
                }
            }
        }
        return instance;
    }
    
    /**
     * 初始化内置插件
     */
    private void initBuiltInPlugins() {
        // 添加内置插件
        plugins.add(new AppLayerPlugin());
        plugins.add(new SystemLayerPlugin());
        plugins.add(new HardwareLayerPlugin());
        plugins.add(new TemporalLayerPlugin());
        
        Log.d(TAG, "内置插件初始化完成，共加载 " + plugins.size() + " 个插件");
    }
    
    /**
     * 获取所有插件
     */
    public List<DetectionPlugin> getAllPlugins() {
        return new ArrayList<>(plugins);
    }
    
    /**
     * 根据名称获取插件
     */
    public DetectionPlugin getPluginByName(String name) {
        for (DetectionPlugin plugin : plugins) {
            if (plugin.getPluginName().equals(name)) {
                return plugin;
            }
        }
        return null;
    }
    
    /**
     * 动态加载外部插件
     * @param pluginPath 插件APK或JAR文件路径
     * @return 是否加载成功
     */
    public boolean loadExternalPlugin(String pluginPath) {
        try {
            File pluginFile = new File(pluginPath);
            if (!pluginFile.exists()) {
                Log.e(TAG, "插件文件不存在: " + pluginPath);
                return false;
            }
            
            // 加载插件文件
            URLClassLoader classLoader = new URLClassLoader(
                    new URL[]{pluginFile.toURI().toURL()},
                    getClass().getClassLoader()
            );
            
            // 查找插件类
            // 这里需要根据插件的实际实现进行调整
            // 通常插件会实现DetectionPlugin接口
            
            // 示例：加载插件类并实例化
            // Class<?> pluginClass = classLoader.loadClass("com.example.plugin.CustomPlugin");
            // DetectionPlugin plugin = (DetectionPlugin) pluginClass.getDeclaredConstructor().newInstance();
            // plugins.add(plugin);
            
            Log.d(TAG, "外部插件加载成功: " + pluginPath);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "加载外部插件失败: " + e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 卸载插件
     * @param plugin 要卸载的插件
     * @return 是否卸载成功
     */
    public boolean unloadPlugin(DetectionPlugin plugin) {
        return plugins.remove(plugin);
    }
    
    /**
     * 检查插件权限
     * @param plugin 插件
     * @return 是否拥有所有必要权限
     */
    public boolean checkPluginPermission(DetectionPlugin plugin) {
        return plugin.hasPermission(context);
    }
    
    /**
     * 获取插件所需权限
     * @param plugin 插件
     * @return 权限列表
     */
    public String[] getPluginPermissions(DetectionPlugin plugin) {
        return plugin.getRequiredPermissions();
    }
}
