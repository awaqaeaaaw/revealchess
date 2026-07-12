package com.revealchess.server.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.revealchess.common.model.Board;
import com.revealchess.common.model.Color;
import com.revealchess.common.model.Move;
import com.revealchess.common.model.Piece;
import com.revealchess.common.model.PieceType;
import com.revealchess.server.record.MoveRecorder;
import com.revealchess.server.rule.RuleValidator;
import com.revealchess.server.timer.TimerManager;

/**
 * 游戏房间
 * 管理一局游戏的完整生命周期：
 * - 走子验证（调用 RuleValidator）
 * - 翻子逻辑（从剩余暗子池随机）
 * - 胜负判定（将死/困毙/吃将/认输/超时）
 * - 40回合无吃子和棋
 * - 长将/长捉检测
 * - 计时管理
 * - 棋谱记录
 */
public class GameRoom {

    private final String roomId;
    private final String redPlayerId;
    private final String blackPlayerId;
    private final Board board;
    private final List<Move> moveHistory;
    private Color currentTurn;
    private GameStatus status;
    private final TimerManager timerManager;
    private long startTime;
    private long endTime;

    // 40回合无吃子计数（走子规则：连续40步没有吃子，自动判和）
    // 注意：40步 = 双方各走20步，共40步（每方走一步算1步）
    private int noCaptureCount;

    // 长将/长捉检测：记录最近12步的走子信息（用于检测6回合重复局面）
    // 走子规则：连续6回合重复将军/捉子，判负（兵卒长捉判和）
    // 1回合 = 双方各走1步，6回合 = 12步
    private final List<String> recentMoveHistory;
    // 记录每步是否在将军（用于区分长将/长捉）
    private final List<Boolean> checkHistory;


    // 剩余暗子池：红方和黑方各维护一个
    private final List<PieceType> redPool;
    private final List<PieceType> blackPool;

    public enum GameStatus {
        WAITING, PLAYING, RED_WIN, BLACK_WIN, DRAW
    }

    public GameRoom(String roomId, String redPlayerId, String blackPlayerId) {
        this.roomId = roomId;
        this.redPlayerId = redPlayerId;
        this.blackPlayerId = blackPlayerId;
        this.board = new Board();
        this.moveHistory = new ArrayList<>();
        this.currentTurn = Color.RED;
        this.status = GameStatus.PLAYING;
        this.timerManager = new TimerManager();
        this.startTime = System.currentTimeMillis();
        this.noCaptureCount = 0;
        this.recentMoveHistory = new ArrayList<>();
        this.checkHistory = new ArrayList<>();

        // 初始化暗子池（走子规则：除将/帅外，其余15枚棋子背面朝上）

        this.redPool = initPool();
        this.blackPool = initPool();

        board.initPieces();
        timerManager.startTimer(roomId, redPlayerId);
        System.out.println("游戏开始: room=" + roomId + " 红方=" + redPlayerId + " 黑方=" + blackPlayerId);
    }

    /** 初始化暗子池：每种类型的棋子数量 */
    private List<PieceType> initPool() {
        List<PieceType> pool = new ArrayList<>();
        // 走子规则：将/帅正面朝上，其余15枚暗子随机分配
        // 实际揭棋中，每方有：1将/帅(明)+2车+2马+2象+2士+2炮+5兵=16枚
        // 暗子池包含除将帅外的所有棋子
        pool.add(PieceType.ROOK);
        pool.add(PieceType.ROOK);
        pool.add(PieceType.KNIGHT);
        pool.add(PieceType.KNIGHT);
        pool.add(PieceType.BISHOP);
        pool.add(PieceType.BISHOP);
        pool.add(PieceType.GUARD);
        pool.add(PieceType.GUARD);
        pool.add(PieceType.CANNON);
        pool.add(PieceType.CANNON);
        for (int i = 0; i < 5; i++) pool.add(PieceType.PAWN);
        return pool;
    }

    /**
     * 玩家走棋
     * @param playerId 玩家ID
     * @param source 起点坐标，如 "a0"
     * @param destination 终点坐标，如 "a1"（与source相同表示原地翻子）
     * @return MoveResult 包含是否成功、消息和翻子类型
     */
    public MoveResult makeMove(String playerId, String source, String destination) {
        if (status != GameStatus.PLAYING) {
            return new MoveResult(false, "游戏已结束", null);
        }

        Color playerColor = getPlayerColor(playerId);
        if (playerColor == null) return new MoveResult(false, "你不是这个房间的玩家", null);
        if (playerColor != currentTurn) return new MoveResult(false, "还没轮到你走", null);

        int[] src = Board.parseCoord(source);
        int[] dst = Board.parseCoord(destination);

        Piece piece = board.getPiece(src[0], src[1]);
        if (piece == null) return new MoveResult(false, "起点没有棋子", null);
        if (piece.getColor() != playerColor) return new MoveResult(false, "不能走对方的棋子", null);

        // === 原地翻子 ===
        // 走子规则：玩家可选择不移动棋子，只翻一个暗子
        if (source.equals(destination)) {
            if (piece.isVisible()) {
                return new MoveResult(false, "该棋子已经是明子，无需翻子", null);
            }
            // 翻子
            PieceType realType = drawFromPool(playerColor);
            piece.flip(realType);
            Integer flipType = realType.getCode();

            System.out.println("[" + roomId + "] " + playerColor + " 翻子: " + source + " -> " + PieceType.fromCode(flipType));

            moveHistory.add(new Move(source, destination, flipType, System.currentTimeMillis()));
            currentTurn = currentTurn.opponent();
            timerManager.startTimer(roomId, getPlayerId(currentTurn));

            return new MoveResult(true, "翻子成功", flipType);
        }

        // === 走子（含翻子） ===

        // 1. 规则验证（调用 RuleValidator）
        String error = RuleValidator.validateMove(board, src[0], src[1], dst[0], dst[1], playerColor);
        if (error != null) {
            return new MoveResult(false, error, null);
        }

        // 2. 检查是否吃子（用于40回合无吃子计数）
        Piece targetPiece = board.getPiece(dst[0], dst[1]);
        boolean isCapture = (targetPiece != null);

        // 3. 翻子逻辑
        Integer flipType = null;
        if (!piece.isVisible()) {
            // 走子规则：暗子移动或吃子后，必须立即翻开
            PieceType realType = drawFromPool(playerColor);
            piece.flip(realType);
            flipType = realType.getCode();
        }

        // 4. 移动棋子
        board.setPiece(dst[0], dst[1], piece);
        board.removePiece(src[0], src[1]);

        // 5. 记录走子
        moveHistory.add(new Move(source, destination, flipType, System.currentTimeMillis()));

        // 输出走子日志
        StringBuilder log = new StringBuilder();
        log.append("[").append(roomId).append("] ");
        log.append(playerColor).append(" ").append(source).append(" -> ").append(destination);
        if (flipType != null) {
            log.append(" [翻出:").append(PieceType.fromCode(flipType)).append("]");
        }
        if (isCapture) {
            log.append(" 吃" + (targetPiece.getType() == PieceType.KING ? "将/帅" : "子"));
        }
        System.out.println(log.toString());

        // 6. 更新无吃子计数
        if (isCapture) {
            noCaptureCount = 0;
        } else {
            noCaptureCount++;
        }

        // 7. 检查40回合无吃子和棋
        // 走子规则：连续40步没有吃子，自动判和（40步 = 双方各走20步）
        if (noCaptureCount >= 40) {
            status = GameStatus.DRAW;
            endTime = System.currentTimeMillis();
            timerManager.cancelTimer(roomId);
            saveRecord(null, "40回合无吃子");
            System.out.println("[" + roomId + "] 40回合无吃子，和棋");
            return new MoveResult(true, "40回合无吃子，和棋", flipType);
        }

        // 8. 检查长将/长捉（走子规则：连续6回合重复将军/捉子，判负；兵卒长捉判和）
        Color opponent = currentTurn.opponent();
        boolean isChecking = RuleValidator.isInCheck(board, opponent);
        String repeatResult = checkRepeatedMove(source, destination, isChecking, piece);
        if (repeatResult != null) {
            if (repeatResult.equals("loss")) {
                // 长将/长捉判负
                status = (currentTurn == Color.RED) ? GameStatus.BLACK_WIN : GameStatus.RED_WIN;
                endTime = System.currentTimeMillis();
                timerManager.cancelTimer(roomId);
                Color winner = (currentTurn == Color.RED) ? Color.BLACK : Color.RED;
                saveRecord(winner, "长将/长捉");
                System.out.println("[" + roomId + "] 长将/长捉，" + winner + "方获胜");
                return new MoveResult(true, "长将/长捉，" + winner + "方获胜", flipType);
            } else {
                // 兵卒长捉判和
                status = GameStatus.DRAW;
                endTime = System.currentTimeMillis();
                timerManager.cancelTimer(roomId);
                saveRecord(null, "兵卒长捉");
                System.out.println("[" + roomId + "] 兵卒长捉，和棋");
                return new MoveResult(true, "兵卒长捉，和棋", flipType);
            }
        }


        // 9. 检查胜负（走子规则：将死/困毙）

        boolean isCheckmate = RuleValidator.isCheckmate(board, opponent);
        boolean isStalemate = RuleValidator.isStalemate(board, opponent);

        if (isCheckmate) {
            status = (currentTurn == Color.RED) ? GameStatus.RED_WIN : GameStatus.BLACK_WIN;
            endTime = System.currentTimeMillis();
            timerManager.cancelTimer(roomId);
            saveRecord(currentTurn, "将死");
            System.out.println("[" + roomId + "] 将死！" + currentTurn + "方获胜");
            return new MoveResult(true, "将死！" + currentTurn + "方获胜", flipType);
        }

        if (isStalemate) {
            status = (currentTurn == Color.RED) ? GameStatus.RED_WIN : GameStatus.BLACK_WIN;
            endTime = System.currentTimeMillis();
            timerManager.cancelTimer(roomId);
            saveRecord(currentTurn, "困毙");
            System.out.println("[" + roomId + "] 困毙！" + currentTurn + "方获胜");
            return new MoveResult(true, "困毙！" + currentTurn + "方获胜", flipType);
        }

        // 10. 检查吃将（走子规则：吃掉对方将/帅获胜）
        if (targetPiece != null && targetPiece.getType() == PieceType.KING) {
            status = (currentTurn == Color.RED) ? GameStatus.RED_WIN : GameStatus.BLACK_WIN;
            endTime = System.currentTimeMillis();
            timerManager.cancelTimer(roomId);
            saveRecord(currentTurn, "吃将");
            System.out.println("[" + roomId + "] 吃将！" + currentTurn + "方获胜");
            return new MoveResult(true, "吃将！" + currentTurn + "方获胜", flipType);
        }

        // 11. 切换回合
        currentTurn = opponent;
        timerManager.startTimer(roomId, getPlayerId(currentTurn));

        return new MoveResult(true, "走子成功", flipType);
    }

    /**
     * 检测长将/长捉（走子规则：连续6回合重复将军/捉子，判负；兵卒长捉判和）
     * 6回合 = 12步（双方各走6步），检测同一棋子反复在2个位置间来回移动
     * @return "loss" 判负, "draw" 判和, null 无长将/长捉
     */
    private String checkRepeatedMove(String source, String destination, boolean isChecking, Piece piece) {
        // 记录当前走子信息：起点->终点
        String moveKey = source + "->" + destination;
        recentMoveHistory.add(moveKey);
        checkHistory.add(isChecking);

        // 只保留最近12步
        while (recentMoveHistory.size() > 12) {
            recentMoveHistory.remove(0);
            checkHistory.remove(0);
        }

        // 如果不足12步，不可能构成6回合长将/长捉
        if (recentMoveHistory.size() < 12) {
            return null;
        }

        // 检查最近12步是否构成6次重复：A->B, B->A, A->B, B->A, A->B, B->A, A->B, B->A, A->B, B->A, A->B, B->A
        // 即奇数步(1,3,5,7,9,11)相同，偶数步(2,4,6,8,10,12)相同，且互为反向
        String step1 = recentMoveHistory.get(recentMoveHistory.size() - 12);
        String step2 = recentMoveHistory.get(recentMoveHistory.size() - 11);

        // 检查所有奇数步是否等于step1，所有偶数步是否等于step2
        for (int i = 0; i < 6; i++) {
            String oddStep = recentMoveHistory.get(recentMoveHistory.size() - 12 + i * 2);
            String evenStep = recentMoveHistory.get(recentMoveHistory.size() - 11 + i * 2);
            if (!oddStep.equals(step1) || !evenStep.equals(step2)) {
                return null;
            }
        }

        // 检查step1和step2是否互为反向
        String reverseStep1 = extractReverse(step1);
        if (reverseStep1 == null || !step2.equals(reverseStep1)) {
            return null;
        }

        // 检测到6回合重复！
        // 判断是否为兵卒长捉（兵卒长捉判和）
        if (piece.getType() == PieceType.PAWN) {
            return "draw";
        }

        // 判断是否为长将（连续将军）
        // 检查最近12步中是否有至少6步在将军
        int checkCount = 0;
        for (int i = checkHistory.size() - 12; i < checkHistory.size(); i++) {
            if (checkHistory.get(i)) checkCount++;
        }
        // 如果超过一半的步数在将军，视为长将
        if (checkCount >= 6) {
            return "loss";
        }

        // 长捉（非兵卒）判负
        return "loss";
    }

    /**
     * 提取反向走子：如果 step 是 "a0->a1"，则返回 "a1->a0"
     */
    private String extractReverse(String step) {
        String[] parts = step.split("->");
        if (parts.length != 2) return null;
        return parts[1] + "->" + parts[0];
    }


    /**
     * 从暗子池中随机抽取一个棋子类型
     * 走子规则：翻子时由服务器随机决定真实身份
     */
    private PieceType drawFromPool(Color color) {
        List<PieceType> pool = (color == Color.RED) ? redPool : blackPool;
        if (pool.isEmpty()) {
            // 池为空时兜底（理论上不会发生）
            PieceType[] types = {PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP,
                                 PieceType.GUARD, PieceType.CANNON, PieceType.PAWN};
            return types[new Random().nextInt(types.length)];
        }
        Random random = new Random();
        int index = random.nextInt(pool.size());
        return pool.remove(index);
    }

    /** 处理超时 */
    public void handleTimeout(String playerId) {
        if (status != GameStatus.PLAYING) return;
        Color loser = getPlayerColor(playerId);
        if (loser == Color.RED) {
            status = GameStatus.BLACK_WIN;
        } else {
            status = GameStatus.RED_WIN;
        }
        endTime = System.currentTimeMillis();
        timerManager.cancelTimer(roomId);
        Color winner = (loser == Color.RED) ? Color.BLACK : Color.RED;
        saveRecord(winner, "超时");
        System.out.println("玩家 " + playerId + " 超时，" + winner + "方获胜");
    }

    /** 处理认输 */
    public void handleResign(String playerId) {
        if (status != GameStatus.PLAYING) return;
        Color loser = getPlayerColor(playerId);
        if (loser == Color.RED) {
            status = GameStatus.BLACK_WIN;
        } else {
            status = GameStatus.RED_WIN;
        }
        endTime = System.currentTimeMillis();
        timerManager.cancelTimer(roomId);
        Color winner = (loser == Color.RED) ? Color.BLACK : Color.RED;
        saveRecord(winner, "认输");
        System.out.println("玩家 " + playerId + " 认输，" + winner + "方获胜");
    }

    /** 保存棋谱 */
    private void saveRecord(Color winner, String reason) {
        String winnerStr = winner == null ? "draw" : winner.name().toLowerCase();
        MoveRecorder.saveRecord(roomId, redPlayerId, blackPlayerId,
                startTime, endTime, winnerStr, reason, moveHistory);
    }

    public Color getPlayerColor(String playerId) {
        if (playerId.equals(redPlayerId)) return Color.RED;
        if (playerId.equals(blackPlayerId)) return Color.BLACK;
        return null;
    }

    public String getOpponentId(String playerId) {
        if (playerId.equals(redPlayerId)) return blackPlayerId;
        if (playerId.equals(blackPlayerId)) return redPlayerId;
        return null;
    }

    /** 获取颜色对应的玩家ID */
    public String getPlayerId(Color color) {
        return color == Color.RED ? redPlayerId : blackPlayerId;
    }

    public TimerManager getTimerManager() { return timerManager; }
    public String getRoomId() { return roomId; }
    public String getRedPlayerId() { return redPlayerId; }
    public String getBlackPlayerId() { return blackPlayerId; }
    public Board getBoard() { return board; }
    public List<Move> getMoveHistory() { return moveHistory; }
    public Color getCurrentTurn() { return currentTurn; }
    public GameStatus getStatus() { return status; }
    public void setStatus(GameStatus status) { this.status = status; }

    /** 走棋结果 */
    public static class MoveResult {
        private final boolean success;
        private final String message;
        private final Integer flipType;

        public MoveResult(boolean success, String message, Integer flipType) {
            this.success = success;
            this.message = message;
            this.flipType = flipType;
        }

        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public Integer getFlipType() { return flipType; }
    }
}
