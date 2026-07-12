package com.revealchess.client.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import com.google.gson.JsonObject;
import com.revealchess.client.websocket.GameClient;
import com.revealchess.common.model.Board;
import com.revealchess.common.model.Piece;
import com.revealchess.common.util.JsonUtil;

/**
 * 揭棋主窗口
 * 包含登录、匹配、游戏界面，使用 Swing 实现
 */
public class MainFrame extends JFrame {

    // 状态枚举
    private enum AppState { LOGIN, MATCHING, PLAYING }

    private AppState state = AppState.LOGIN;

    // UI 组件
    private JPanel loginPanel;
    private JPanel matchingPanel;
    private JPanel gamePanel;
    private ChessBoardPanel boardPanel;
    private JLabel statusLabel;
    private JLabel turnLabel;
    private JLabel myColorLabel;
    private JLabel opponentLabel;
    private JLabel timerLabel;
    private JButton matchButton;
    private JButton cancelButton;
    private JButton resignButton;
    private JTextField nicknameField;

    // 倒计时
    private javax.swing.Timer countdownTimer;
    private int remainingSeconds;

    // 游戏状态
    private GameClient gameClient;
    private Board board;
    private String myColor;
    private String myNickname;
    private String opponentNickname;
    private String selectedCoord;
    private List<String> validMoves;
    private boolean myTurn;

    // 服务器地址
    private static final String SERVER_URL = "ws://localhost:8080/game";

    public MainFrame() {
        setTitle("揭棋 - Reveal Chess");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        initComponents();
        switchToLogin();

        pack();
        setLocationRelativeTo(null);
    }

    private void initComponents() {
        setLayout(new BorderLayout());

        // 登录面板
        loginPanel = createLoginPanel();

        // 匹配面板
        matchingPanel = createMatchingPanel();

        // 游戏面板
        gamePanel = createGamePanel();

        add(loginPanel, BorderLayout.CENTER);
    }

    // ========== 登录界面 ==========

    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(230, 220, 210));
        panel.setPreferredSize(new Dimension(500, 400));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);

        // 标题
        JLabel titleLabel = new JLabel("揭 棋");
        titleLabel.setFont(new Font("楷体", Font.BOLD, 48));
        titleLabel.setForeground(new Color(80, 40, 20));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        panel.add(titleLabel, gbc);

        // 副标题
        JLabel subtitleLabel = new JLabel("Reveal Chess");
        subtitleLabel.setFont(new Font("Arial", Font.PLAIN, 16));
        subtitleLabel.setForeground(new Color(120, 80, 50));
        gbc.gridy = 1;
        panel.add(subtitleLabel, gbc);

        // 昵称输入
        JLabel nickLabel = new JLabel("昵称：");
        nickLabel.setFont(new Font("微软雅黑", Font.PLAIN, 18));
        gbc.gridy = 2;
        gbc.gridwidth = 1;
        gbc.anchor = GridBagConstraints.EAST;
        panel.add(nickLabel, gbc);

        nicknameField = new JTextField(15);
        nicknameField.setFont(new Font("微软雅黑", Font.PLAIN, 18));
        nicknameField.setText("玩家" + (int)(Math.random() * 1000));
        gbc.gridx = 1;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(nicknameField, gbc);

        // 进入游戏按钮
        matchButton = new JButton("进入游戏");
        matchButton.setFont(new Font("微软雅黑", Font.BOLD, 20));
        matchButton.setBackground(new Color(180, 120, 60));
        matchButton.setForeground(Color.WHITE);
        matchButton.setFocusPainted(false);
        matchButton.addActionListener(e -> startMatching());
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(20, 10, 10, 10);
        panel.add(matchButton, gbc);

        return panel;
    }

    // ========== 匹配界面 ==========

    private JPanel createMatchingPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(230, 220, 210));
        panel.setPreferredSize(new Dimension(500, 400));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);

        JLabel waitingLabel = new JLabel("正在匹配对手...");
        waitingLabel.setFont(new Font("楷体", Font.BOLD, 32));
        waitingLabel.setForeground(new Color(80, 40, 20));
        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(waitingLabel, gbc);

        JLabel hintLabel = new JLabel("请稍候，系统正在为您寻找合适的对手");
        hintLabel.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        hintLabel.setForeground(new Color(120, 80, 50));
        gbc.gridy = 1;
        panel.add(hintLabel, gbc);

        cancelButton = new JButton("取消匹配");
        cancelButton.setFont(new Font("微软雅黑", Font.BOLD, 18));
        cancelButton.setBackground(new Color(180, 80, 80));
        cancelButton.setForeground(Color.WHITE);
        cancelButton.setFocusPainted(false);
        cancelButton.addActionListener(e -> cancelMatching());
        gbc.gridy = 2;
        gbc.insets = new Insets(30, 10, 10, 10);
        panel.add(cancelButton, gbc);

        return panel;
    }

    // ========== 游戏界面 ==========

    private JPanel createGamePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(230, 220, 210));

        // 顶部信息栏
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
        topPanel.setBackground(new Color(200, 180, 150));
        topPanel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        myColorLabel = new JLabel("我方：");
        myColorLabel.setFont(new Font("微软雅黑", Font.BOLD, 16));

        opponentLabel = new JLabel("对手：");
        opponentLabel.setFont(new Font("微软雅黑", Font.PLAIN, 16));

        turnLabel = new JLabel("等待开始...");
        turnLabel.setFont(new Font("微软雅黑", Font.BOLD, 18));
        turnLabel.setForeground(new Color(180, 50, 50));

        // 倒计时标签
        timerLabel = new JLabel("");
        timerLabel.setFont(new Font("微软雅黑", Font.BOLD, 20));
        timerLabel.setForeground(new Color(180, 50, 50));

        topPanel.add(myColorLabel);
        topPanel.add(opponentLabel);
        topPanel.add(turnLabel);
        topPanel.add(timerLabel);

        // 棋盘
        boardPanel = new ChessBoardPanel();
        boardPanel.setOnCellClickListener(coord -> handleCellClick(coord));

        // 底部按钮栏
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
        bottomPanel.setBackground(new Color(200, 180, 150));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        resignButton = new JButton("认输");
        resignButton.setFont(new Font("微软雅黑", Font.BOLD, 16));
        resignButton.setBackground(new Color(180, 80, 80));
        resignButton.setForeground(Color.WHITE);
        resignButton.setFocusPainted(false);
        resignButton.addActionListener(e -> resign());

        statusLabel = new JLabel("");
        statusLabel.setFont(new Font("微软雅黑", Font.PLAIN, 14));

        bottomPanel.add(resignButton);
        bottomPanel.add(statusLabel);

        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(boardPanel, BorderLayout.CENTER);
        panel.add(bottomPanel, BorderLayout.SOUTH);

        return panel;
    }

    // ========== 界面切换 ==========

    private void switchToLogin() {
        state = AppState.LOGIN;
        getContentPane().removeAll();
        add(loginPanel, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void switchToMatching() {
        state = AppState.MATCHING;
        getContentPane().removeAll();
        add(matchingPanel, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private void switchToGame() {
        state = AppState.PLAYING;
        getContentPane().removeAll();
        add(gamePanel, BorderLayout.CENTER);
        pack();
        setLocationRelativeTo(null);
        revalidate();
        repaint();
    }

    // ========== 匹配逻辑 ==========

    private void startMatching() {
        myNickname = nicknameField.getText().trim();
        if (myNickname.isEmpty()) {
            myNickname = "玩家" + (int)(Math.random() * 1000);
        }

        // 连接 WebSocket
        gameClient = new GameClient(SERVER_URL);
        gameClient.setNickname(myNickname);
        gameClient.setOnOpenCallback(() -> {
            System.out.println("已连接，发送匹配请求");
            gameClient.sendMatchRequest();
        });
        gameClient.setOnMessageCallback(this::handleMessage);
        gameClient.setOnCloseCallback(() -> {
            if (state == AppState.PLAYING) {
                JOptionPane.showMessageDialog(this, "连接已断开", "提示", JOptionPane.WARNING_MESSAGE);
            }
        });
        gameClient.connect();

        switchToMatching();
    }

    private void cancelMatching() {
        if (gameClient != null) {
            gameClient.sendCancelMatch();
            gameClient.disconnect();
        }
        switchToLogin();
    }

    // ========== 消息处理（设计文档协议）==========

    private void handleMessage(String message) {
        JsonObject json = JsonUtil.parse(message);
        String type = json.get("messageType").getAsString();

        SwingUtilities.invokeLater(() -> {
            switch (type) {
                case "matchSuccess":
                    handleMatchSuccess(json);
                    break;

                case "gameStart":
                    handleGameStart(json);
                    break;

                case "moveResult":
                    handleMoveResult(json);
                    break;

                case "gameOver":
                    handleGameOver(json);
                    break;

                case "timeout":
                    handleTimeout(json);
                    break;

                case "roomInfo":
                    handleRoomInfo(json);
                    break;

                case "pong":
                    // 心跳回复，无需处理
                    break;

                case "error":
                    String errorMsg = json.get("message").getAsString();
                    int code = json.has("code") ? json.get("code").getAsInt() : 0;
                    statusLabel.setText("错误: " + errorMsg);
                    if (code == 3002) {
                        // 匹配超时，返回登录界面
                        if (gameClient != null) {
                            gameClient.disconnect();
                        }
                        switchToLogin();
                    } else {
                        JOptionPane.showMessageDialog(this, errorMsg, "错误", JOptionPane.ERROR_MESSAGE);
                    }
                    break;

            }
        });
    }

    /** 处理 matchSuccess - 匹配成功 */
    private void handleMatchSuccess(JsonObject json) {
        opponentNickname = json.get("opponentNickname").getAsString();
        opponentLabel.setText("对手：" + opponentNickname);

        // 发送 Ready 准备就绪
        gameClient.sendReady();
    }

    /** 处理 gameStart - 游戏开始 */
    private void handleGameStart(JsonObject json) {
        myColor = json.get("yourColor").getAsString();
        String firstHand = json.get("firstHand").getAsString();

        // 初始化棋盘
        board = new Board();
        board.initPieces();

        myTurn = myColor.equals("RED");
        boardPanel.setBoard(board);
        boardPanel.setRedSide(myColor.equals("RED"));
        boardPanel.setMyTurn(myTurn);
        boardPanel.setSelectedCoord(null);
        boardPanel.setValidMoves(null);

        myColorLabel.setText("我方：" + (myColor.equals("RED") ? "红方" : "黑方"));
        updateTurnLabel();

        switchToGame();
    }

    /** 处理 moveResult - 走子结果 */
    private void handleMoveResult(JsonObject json) {
        boolean success = json.get("success").getAsBoolean();
        boolean valid = json.get("valid").getAsBoolean();

        if (!success || !valid) {
            String errMsg = json.has("message") ? json.get("message").getAsString() : "非法走子";
            statusLabel.setText("错误: " + errMsg);
            return;
        }

        // 解析 move 对象
        JsonObject moveObj = json.getAsJsonObject("move");
        String source = moveObj.get("source").getAsString();
        String destination = moveObj.get("destination").getAsString();

        // 更新棋盘
        int[] src = Board.parseCoord(source);
        int[] dst = Board.parseCoord(destination);

        Piece piece = board.getPiece(src[0], src[1]);
        if (piece != null) {
            // 如果有翻子
            if (moveObj.has("type")) {
                int flipType = moveObj.get("type").getAsInt();
                piece.flip(com.revealchess.common.model.PieceType.fromCode(flipType));
            }
            board.setPiece(dst[0], dst[1], piece);
            board.removePiece(src[0], src[1]);
        }

        // 更新回合（走子后切换回合）
        myTurn = !myTurn;
        boardPanel.setMyTurn(myTurn);
        boardPanel.setBoard(board);
        boardPanel.setSelectedCoord(null);
        boardPanel.setValidMoves(null);
        selectedCoord = null;
        validMoves = null;

        updateTurnLabel();
    }

    /** 处理 gameOver - 游戏结束 */
    private void handleGameOver(JsonObject json) {
        stopCountdown();
        String winner = json.get("winner").getAsString();
        String reason = json.get("reason").getAsString();

        String result;
        if (winner.equals(myColor)) {
            result = "你赢了！";
        } else {
            result = "你输了...";
        }

        String reasonText;
        switch (reason) {
            case "checkmate": reasonText = "将死"; break;
            case "captureKing": reasonText = "吃将"; break;
            case "resign": reasonText = "对方认输"; break;
            case "draw": reasonText = "和棋"; break;
            default: reasonText = reason;
        }

        JOptionPane.showMessageDialog(this,
                result + "\n原因：" + reasonText,
                "游戏结束",
                JOptionPane.INFORMATION_MESSAGE);

        // 返回登录界面
        if (gameClient != null) {
            gameClient.disconnect();
        }
        switchToLogin();
    }

    /** 处理 timeout - 超时判负 */
    private void handleTimeout(JsonObject json) {
        stopCountdown();
        String loserId = json.get("loserId").getAsString();
        String winnerId = json.get("winnerId").getAsString();
        String reason = json.get("reason").getAsString();

        String result;
        if (loserId.equals(gameClient.toString())) {
            result = "你超时了，输了...";
        } else {
            result = "对方超时，你赢了！";
        }

        JOptionPane.showMessageDialog(this,
                result + "\n原因：" + reason,
                "游戏结束",
                JOptionPane.INFORMATION_MESSAGE);

        if (gameClient != null) {
            gameClient.disconnect();
        }
        switchToLogin();
    }

    /** 处理 roomInfo - 房间状态 */
    private void handleRoomInfo(JsonObject json) {
        if (json.has("opponentReady") && json.get("opponentReady").getAsBoolean()) {
            statusLabel.setText("对手已准备就绪");
        }
    }

    // ========== 游戏操作 ==========

    private void handleCellClick(String coord) {
        if (!myTurn || board == null) return;

        int[] pos = Board.parseCoord(coord);
        Piece piece = board.getPiece(pos[0], pos[1]);

        if (selectedCoord == null) {
            // 没有选中任何棋子 - 尝试选中
            if (piece != null && piece.getColor().name().equals(myColor)) {
                selectedCoord = coord;
                boardPanel.setSelectedCoord(selectedCoord);
                // 计算可移动位置（客户端简单提示，实际验证在服务端）
                validMoves = calculateValidMoves(coord);
                boardPanel.setValidMoves(validMoves);
                boardPanel.repaint();
            }
        } else {
            // 已经选中了棋子
            if (coord.equals(selectedCoord)) {
                // 点击同一个位置 - 取消选中
                selectedCoord = null;
                validMoves = null;
                boardPanel.setSelectedCoord(null);
                boardPanel.setValidMoves(null);
                boardPanel.repaint();
            } else if (piece != null && piece.getColor().name().equals(myColor)) {
                // 点击己方另一个棋子 - 切换选中
                selectedCoord = coord;
                boardPanel.setSelectedCoord(selectedCoord);
                validMoves = calculateValidMoves(coord);
                boardPanel.setValidMoves(validMoves);
                boardPanel.repaint();
            } else {
                // 尝试走子（设计文档：fromX/fromY/toX/toY/isFlip）
                int[] srcPos = Board.parseCoord(selectedCoord);
                int[] dstPos = Board.parseCoord(coord);

                // 判断是否原地翻子：只有起点和终点相同时才翻子
                boolean isFlip = coord.equals(selectedCoord);

                gameClient.sendMove(srcPos[0], srcPos[1], dstPos[0], dstPos[1], isFlip);
                selectedCoord = null;
                validMoves = null;
                boardPanel.setSelectedCoord(null);
                boardPanel.setValidMoves(null);
            }
        }
    }

    /** 计算可移动位置（使用 RuleValidator 逻辑，仅用于客户端提示） */
    private List<String> calculateValidMoves(String coord) {
        List<String> moves = new ArrayList<>();
        int[] pos = Board.parseCoord(coord);
        Piece piece = board.getPiece(pos[0], pos[1]);

        if (piece == null) return moves;

        // 如果是暗子，可以原地翻子
        if (!piece.isVisible()) {
            moves.add(coord); // 原地翻子也算一个"可操作"
        }

        // 使用 RuleValidator 获取该棋子的所有合法走法
        java.util.List<int[]> validMovesList = com.revealchess.server.rule.RuleValidator.getValidMoves(board, pos[0], pos[1]);
        for (int[] move : validMovesList) {
            moves.add(Board.getCoord(move[0], move[1]));
        }
        return moves;
    }

    private void resign() {
        int result = JOptionPane.showConfirmDialog(this,
                "确定要认输吗？", "认输",
                JOptionPane.YES_NO_OPTION);
        if (result == JOptionPane.YES_OPTION) {
            gameClient.sendResign();
        }
    }

    private void updateTurnLabel() {
        if (myTurn) {
            turnLabel.setText("轮到你走棋");
            turnLabel.setForeground(new Color(180, 50, 50));
            startCountdown();
        } else {
            turnLabel.setText("等待对手走棋...");
            turnLabel.setForeground(new Color(80, 80, 80));
            stopCountdown();
        }
    }

    // ========== 倒计时 ==========

    /** 启动倒计时（默认 60 秒） */
    private void startCountdown() {
        startCountdown(60);
    }

    /** 启动倒计时 */
    private void startCountdown(int seconds) {
        stopCountdown();
        remainingSeconds = seconds;
        updateTimerDisplay();
        countdownTimer = new javax.swing.Timer(1000, e -> {
            remainingSeconds--;
            updateTimerDisplay();
            if (remainingSeconds <= 0) {
                stopCountdown();
                timerLabel.setText("超时！");
                timerLabel.setForeground(new Color(200, 0, 0));
            }
        });
        countdownTimer.start();
    }

    /** 停止倒计时 */
    private void stopCountdown() {
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }
        timerLabel.setText("");
    }

    /** 更新倒计时显示 */
    private void updateTimerDisplay() {
        if (remainingSeconds > 10) {
            timerLabel.setText("⏱ " + remainingSeconds + "s");
            timerLabel.setForeground(new Color(180, 50, 50));
        } else if (remainingSeconds > 0) {
            timerLabel.setText("⏱ " + remainingSeconds + "s");
            timerLabel.setForeground(new Color(200, 0, 0));
        } else {
            timerLabel.setText("⏱ 0s");
            timerLabel.setForeground(new Color(200, 0, 0));
        }
    }
}
