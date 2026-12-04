package edu.course.rawhttp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public final class ConnectionHandler {

    private final Socket socket;

    public ConnectionHandler(Socket socket) {
        this.socket = socket;
    }

    public void handle() {
        try (socket;
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
             OutputStream output = socket.getOutputStream()) {

            String startLine = reader.readLine();
            if (startLine == null || startLine.isBlank()) {
                return;
            }

            System.out.println("> " + startLine);
            readAndPrintHeaders(reader);

            String[] parts = startLine.split(" ");
            if (parts.length != 3) {
                sendHtml(output, 400, "Bad Request",
                        "<h1>400</h1><p>Некорректная стартовая строка запроса.</p>", "");
                return;
            }

            String method = parts[0];
            String requestTarget = parts[1];
            String path = requestTarget.split("\\?", 2)[0];

            if (!method.equals("GET")) {
                sendHtml(output, 405, "Method Not Allowed",
                        "<h1>405</h1><p>Сервер поддерживает только метод GET.</p>",
                        "Allow: GET\r\n");
                return;
            }

            switch (path) {
                case "/" -> sendHtml(output, 200, "OK",
                        "<h1>Система управления компаниями</h1>"
                                + "<p><a href=\"/companies\">Открыть компании</a></p>", "");
                case "/companies" -> sendHtml(output, 200, "OK",
                        "<h1>Компании</h1>"
                                + "<ul><li>Orbit Systems</li><li>Northwind Labs</li></ul>"
                                + "<p><a href=\"/\">На главную</a></p>", "");
                default -> sendHtml(output, 404, "Not Found",
                        "<h1>404</h1><p>Страница не найдена.</p>"
                                + "<p><a href=\"/\">На главную</a></p>", "");
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Ошибка обмена с HTTP-клиентом", exception);
        }
    }

    private void readAndPrintHeaders(BufferedReader reader) throws IOException {
        String line;
        while ((line = reader.readLine()) != null && !line.isEmpty()) {
            System.out.println("> " + line);
        }
        System.out.println();
    }

    private void sendHtml(
            OutputStream output,
            int statusCode,
            String reasonPhrase,
            String content,
            String additionalHeaders
    ) throws IOException {
        String document = "<!doctype html>"
                + "<html lang=\"ru\"><head><meta charset=\"UTF-8\">"
                + "<title>Учебный HTTP-сервер</title></head>"
                + "<body>" + content + "</body></html>";
        byte[] body = document.getBytes(StandardCharsets.UTF_8);

        String headers = "HTTP/1.1 " + statusCode + " " + reasonPhrase + "\r\n"
                + "Content-Type: text/html; charset=UTF-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + additionalHeaders
                + "Connection: close\r\n"
                + "\r\n";

        output.write(headers.getBytes(StandardCharsets.US_ASCII));
        output.write(body);
        output.flush();
    }
}