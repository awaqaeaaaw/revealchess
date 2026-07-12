package com.revealchess.common.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * 配置工具类
 * 从 application.properties 加载配置
 */
public class ConfigUtil {

    private static final Properties props = new Properties();
    private static boolean loaded = false;

    /**
     * 加载配置文件
     */
    public static synchronized void load() {
        if (loaded) return;
        try (InputStream is = ConfigUtil.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (is != null) {
                props.load(is);
            }
            loaded = true;
        } catch (IOException e) {
            System.err.println("加载配置文件失败: " + e.getMessage());
        }
    }

    /**
     * 获取整型配置项
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public static int getInt(String key, int defaultValue) {
        load();
        String value = props.getProperty(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 获取字符串配置项
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public static String getString(String key, String defaultValue) {
        load();
        return props.getProperty(key, defaultValue);
    }
}
