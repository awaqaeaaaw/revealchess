package com.revealchess.common.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * 走棋记录
 * 记录一次走棋的起点、终点、翻子类型和时间
 */
public class Move {

    private String source;      // 起点坐标，如 "a0"
    private String destination; // 终点坐标，如 "a1"
    private Integer type;       // 翻子类型（如果是翻子操作）
    private long timestamp;     // 时间戳

    public Move() {}

    public Move(String source, String destination, Integer type, long timestamp) {
        this.source = source;
        this.destination = destination;
        this.type = type;
        this.timestamp = timestamp;
    }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }
    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    /** 转为 JSON */
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("source", source);
        json.addProperty("destination", destination);
        if (type != null) json.addProperty("type", type);
        json.addProperty("timestamp", timestamp);
        return json;
    }

    /** 从 JSON 字符串解析 */
    public static Move fromJson(String jsonStr) {
        return fromJsonObject(JsonParser.parseString(jsonStr).getAsJsonObject());
    }

    /** 从 JsonObject 解析 */
    public static Move fromJsonObject(JsonObject json) {
        Move move = new Move();
        move.setSource(json.get("source").getAsString());
        move.setDestination(json.get("destination").getAsString());
        if (json.has("type") && !json.get("type").isJsonNull()) {
            move.setType(json.get("type").getAsInt());
        }
        move.setTimestamp(json.get("timestamp").getAsLong());
        return move;
    }

    @Override
    public String toString() {
        return "Move{source='" + source + "', destination='" + destination + "', type=" + type + "}";
    }
}
