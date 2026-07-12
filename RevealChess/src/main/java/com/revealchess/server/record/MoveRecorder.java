package com.revealchess.server.record;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.revealchess.common.model.Move;

/**
 * 棋谱记录器
 * 每局游戏结束后，将棋谱保存为 JSON 文件
 * 存储位置：./records/
 */
public class MoveRecorder {

    private static final String RECORDS_DIR = "records";

    static {
        File dir = new File(RECORDS_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /**
     * 保存棋谱
     * @param gameId 游戏ID
     * @param redPlayer 红方玩家ID
     * @param blackPlayer 黑方玩家ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param winner 胜者（"red"/"black"/"draw"）
     * @param reason 结束原因
     * @param moves 走棋记录列表
     */
    public static void saveRecord(String gameId, String redPlayer, String blackPlayer,
                                   long startTime, long endTime,
                                   String winner, String reason,
                                   List<Move> moves) {
        JsonObject record = new JsonObject();
        record.addProperty("gameId", gameId);
        record.addProperty("redPlayer", redPlayer);
        record.addProperty("blackPlayer", blackPlayer);
        record.addProperty("startTime", startTime);
        record.addProperty("endTime", endTime);
        record.addProperty("winner", winner);
        record.addProperty("reason", reason);

        JsonArray movesArray = new JsonArray();
        for (Move move : moves) {
            movesArray.add(move.toJson());
        }
        record.add("moves", movesArray);

        String fileName = RECORDS_DIR + File.separator + gameId + ".json";
        try (FileWriter writer = new FileWriter(fileName)) {
            writer.write(record.toString());
            System.out.println("棋谱已保存: " + fileName);
        } catch (IOException e) {
            System.err.println("保存棋谱失败: " + e.getMessage());
        }
    }
}
