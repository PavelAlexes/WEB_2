package edu.course.rawhttp;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class ConnectionHandler {

    private static final String SESSION_COOKIE = "SESSION_ID";
    private static final int COOKIE_MAX_AGE_SECONDS = 30 * 60;

    private final Socket socket;
    private final SessionStore sessionStore;

    public ConnectionHandler(Socket socket, SessionStore sessionStore) {
        this.socket = socket;
        this.sessionStore = sessionStore;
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


            Map<String, String> cookies = readHeadersAndCookies(reader);
            String requestedSessionId = cookies.get(SESSION_COOKIE);
            SessionStore.SessionHandle session =
                    sessionStore.findOrCreate(requestedSessionId);

            String[] parts = startLine.split(" ");
            if (parts.length != 3) {
                sendHtml(output, 400, "Bad Request",
                        "<h1>400</h1><p>Некорректная стартовая строка запроса.</p>", "");
                return;
            }

            String method = parts[0];
            String requestTarget = parts[1];
            String path = requestTarget.split("\\?", 2)[0];

            if (method.equals("POST") && path.equals("/preferences/dark")) {
                session.data().changeTheme("dark");
                sendSessionPage(output, session, "Тёмная тема включена");
            } else if (method.equals("POST") && path.equals("/preferences/light")) {
                session.data().changeTheme("light");
                sendSessionPage(output, session, "Светлая тема включена");
            } else if (method.equals("POST") && path.equals("/session/reset")) {
                sessionStore.invalidate(session.id());
                sendHtml(output, 200, "OK",
                        "<h1>Сессия завершена</h1><p>Обновите главную страницу.</p>",
                        expiredSessionCookie());
            } else if (method.equals("GET") && path.equals("/")) {
                sendSessionPage(output, session, "Состояние текущей сессии");
            } else if (!method.equals("GET") && !method.equals("POST")) {
                sendHtml(output, 405, "Method Not Allowed",
                        "<h1>405</h1><p>Разрешены GET и POST.</p>",
                        "Allow: GET, POST\r\n");
            } else {
                sendHtml(output, 404, "Not Found",
                        "<h1>404</h1><p>Страница не найдена.</p>", "");
            }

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

    private Map<String, String> readHeadersAndCookies(
            BufferedReader reader
    ) throws IOException {
        Map<String, String> cookies = new HashMap<>();
        String line;

        while ((line = reader.readLine()) != null && !line.isEmpty()) {
            System.out.println("> " + line);

            int colonIndex = line.indexOf(':');
            if (colonIndex < 0) {
                continue;
            }

            String name = line.substring(0, colonIndex).trim();
            String value = line.substring(colonIndex + 1).trim();
            if (name.equalsIgnoreCase("Cookie")) {
                for (String rawCookie : value.split(";")) {
                    String[] pair = rawCookie.trim().split("=", 2);
                    if (pair.length == 2) {
                        cookies.put(pair[0], pair[1]);
                    }
                }
            }
        }
        return cookies;
    }

    private void sendSessionPage(
            OutputStream output,
            SessionStore.SessionHandle session,
            String message
    ) throws IOException {
        String theme = session.data().theme();
        String content = """
            <h1>%s</h1>
            <p>Тема: %s</p>
            <p>Запросов в этой серверной сессии: %d</p>
            <form method="post" action="/preferences/dark">
              <button type="submit">Тёмная тема</button>
            </form>
            <form method="post" action="/preferences/light">
              <button type="submit">Светлая тема</button>
            </form>
            <form method="post" action="/session/reset">
              <button type="submit">Завершить сессию</button>
            </form>
            """.formatted(message, theme, session.data().requestCount());

        String cookieHeader = session.newlyCreated()
                ? activeSessionCookie(session.id())
                : "";
        sendHtml(output, 200, "OK", content, cookieHeader);
    }

    private String activeSessionCookie(String sessionId) {
        return "Set-Cookie: " + SESSION_COOKIE + "=" + sessionId
                + "; Path=/; Max-Age=" + COOKIE_MAX_AGE_SECONDS
                + "; HttpOnly; SameSite=Lax\r\n";
    }

    private String expiredSessionCookie() {
        return "Set-Cookie: " + SESSION_COOKIE
                + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax\r\n";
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