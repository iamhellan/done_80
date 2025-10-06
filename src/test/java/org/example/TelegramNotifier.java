package org.example;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Properties;

public class TelegramNotifier {
    private final String botToken;
    private final String chatId;

    // Конструктор №1 — через properties-файл
    public TelegramNotifier(Properties props) {
        this.botToken = props.getProperty("telegram.bot.token");
        this.chatId = props.getProperty("telegram.chat.id");
    }

    // Конструктор №2 — напрямую из аргументов
    public TelegramNotifier(String tgToken, String tgChat) {
        this.botToken = tgToken;
        this.chatId = tgChat;
    }

    public void sendMessage(String message) {
        try {
            String urlString = String.format(
                    "https://api.telegram.org/bot%s/sendMessage?chat_id=%s&text=%s&parse_mode=Markdown",
                    botToken, chatId, java.net.URLEncoder.encode(message, "UTF-8"));
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.getInputStream().close();
            System.out.println("📨 Сообщение отправлено в Telegram");
        } catch (Exception e) {
            System.out.println("Ошибка отправки сообщения в Telegram: " + e.getMessage());
        }
    }

    public void sendPhoto(String filePath, String caption) {
        String boundary = "----WebKitFormBoundary" + System.currentTimeMillis();
        try {
            URL url = new URL("https://api.telegram.org/bot" + botToken + "/sendPhoto");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setDoOutput(true);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

            try (DataOutputStream out = new DataOutputStream(conn.getOutputStream())) {
                out.writeBytes("--" + boundary + "\r\n");
                out.writeBytes("Content-Disposition: form-data; name=\"chat_id\"\r\n\r\n");
                out.writeBytes(chatId + "\r\n");

                if (caption != null && !caption.isEmpty()) {
                    out.writeBytes("--" + boundary + "\r\n");
                    out.writeBytes("Content-Disposition: form-data; name=\"caption\"\r\n\r\n");
                    out.writeBytes(caption + "\r\n");
                }

                out.writeBytes("--" + boundary + "\r\n");
                out.writeBytes("Content-Disposition: form-data; name=\"photo\"; filename=\"" + filePath + "\"\r\n");
                out.writeBytes("Content-Type: image/png\r\n\r\n");

                try (FileInputStream fis = new FileInputStream(filePath)) {
                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = fis.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                }
                out.writeBytes("\r\n");
                out.writeBytes("--" + boundary + "--\r\n");
            }

            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                System.out.println("📸 Скриншот купона отправлен в Telegram");
            } else {
                System.out.println("Ошибка отправки фото: " + responseCode);
            }
            conn.disconnect();
        } catch (Exception e) {
            System.out.println("Ошибка отправки скриншота в Telegram: " + e.getMessage());
        }
    }
}
