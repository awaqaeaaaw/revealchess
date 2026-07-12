package com.revealchess.client;

import javax.swing.SwingUtilities;

import com.revealchess.client.ui.MainFrame;

/**
 * 客户端启动类
 * 启动 Swing 界面，连接到揭棋服务器
 */
public class ClientMain {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }
}
