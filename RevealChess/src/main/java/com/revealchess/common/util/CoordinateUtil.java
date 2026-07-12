package com.revealchess.common.util;

/**
 * 坐标工具类
 * 提供棋盘坐标的转换和判断方法
 * 列用中文数字 一二三四五六七八九 表示
 */
public class CoordinateUtil {

    private static final String COLS = "一二三四五六七八九";

    /** 数字坐标转字符串坐标，如 (0,0) -> "一0" */
    public static String toCoord(int col, int row) {
        return String.valueOf(COLS.charAt(col)) + row;
    }

    /** 字符串坐标转数字坐标，如 "一0" -> [0,0] */
    public static int[] parseCoord(String coord) {
        return new int[]{COLS.indexOf(coord.charAt(0)), Integer.parseInt(coord.substring(1))};
    }

    /** 判断坐标是否在棋盘范围内 */
    public static boolean isValid(int x, int y) {
        return x >= 0 && x < 9 && y >= 0 && y < 10;
    }

    /** 判断是否红方区域（行 0~4） */
    public static boolean isRedSide(int row) {
        return row >= 0 && row <= 4;
    }

    /** 判断是否黑方区域（行 5~9） */
    public static boolean isBlackSide(int row) {
        return row >= 5 && row <= 9;
    }

    /** 判断是否过河 */
    public static boolean hasCrossedRiver(int row, boolean isRed) {
        return isRed ? row >= 5 : row <= 4;
    }
}
