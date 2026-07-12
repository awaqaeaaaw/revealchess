package com.revealchess.server;

import java.util.HashMap;
import java.util.Map;

import org.glassfish.tyrus.server.Server;

import com.revealchess.server.match.MatchManager;
import com.revealchess.server.websocket.GameWebSocketHandler;

/**
 * 揭棋服务器启动类
 * 使用 Tyrus (JSR 356) 作为 WebSocket 服务器
 */
public class RevealChessServer {

    private Server server;
    private final int port;

    public RevealChessServer(int port) {
        this.port = port;
    }

    public void start() throws Exception {
        // 初始化匹配管理器
        MatchManager matchManager = new MatchManager();
        GameWebSocketHandler.setMatchManager(matchManager);

        // 配置服务器参数
        Map<String, Object> properties = new HashMap<>();
        properties.put("org.glassfish.tyrus.incomingBufferSize", 8192);

        // 创建 Tyrus Server，传入 Endpoint 类（@ServerEndpoint 注解会自动被识别）
        // 绑定 0.0.0.0 表示监听所有网络接口，局域网内其他电脑可通过本机 IP 连接
        server = new Server("0.0.0.0", port, "/", properties, GameWebSocketHandler.class);
        server.start();

        System.out.println("============================================");
        System.out.println("  揭棋服务器启动成功！");
        System.out.println("  WebSocket 端口: " + port);
        System.out.println("  本机连接: ws://localhost:" + port + "/game");
        System.out.println("  局域网连接: ws://<本机IP>:" + port + "/game");
        System.out.println("============================================");
    }

    public void stop() {
        if (server != null) {
            server.stop();
            System.out.println("服务器已停止");
        }
    }

    public static void main(String[] args) {
        int port = 8080;
        if (args.length > 0) {
            try { port = Integer.parseInt(args[0]); }
            catch (NumberFormatException e) { /* 使用默认端口 */ }
        }

        RevealChessServer server = new RevealChessServer(port);
        try {
            server.start();
            // 保持服务器运行
            System.out.println("按 Enter 键停止服务器...");
            System.in.read();
            server.stop();
        } catch (Exception e) {
            System.err.println("服务器启动失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
