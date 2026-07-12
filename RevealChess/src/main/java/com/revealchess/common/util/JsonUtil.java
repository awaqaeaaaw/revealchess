package com.revealchess.common.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * JSON 工具类
 * 封装 Gson 的常用操作
 */
public class JsonUtil {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final JsonParser PARSER = new JsonParser();

    /** 对象转 JSON 字符串 */
    public static String toJson(Object obj) {
        return GSON.toJson(obj);
    }

    /** JSON 字符串转对象 */
    public static <T> T fromJson(String json, Class<T> clazz) {
        return GSON.fromJson(json, clazz);
    }

    /** 解析 JSON 字符串 */
    public static JsonObject parse(String json) {
        return PARSER.parse(json).getAsJsonObject();
    }

    /** 创建空 JsonObject */
    public static JsonObject createObject() {
        return new JsonObject();
    }

    /** 快速创建一条消息（带 messageType 字段） */
    public static JsonObject createMessage(String messageType) {
        JsonObject message = new JsonObject();
        message.addProperty("messageType", messageType);
        return message;
    }
}
