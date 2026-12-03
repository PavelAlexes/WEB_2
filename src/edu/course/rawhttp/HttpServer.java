package edu.course.rawhttp;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public final class HttpServer {

    private final int port;

    public HttpServer(int port) {
        this.port = port;
    }

    public void start() {
        SessionStore sessionStore = new SessionStore();

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Сервер принимает запросы: http://localhost:" + port);

            while (true) {
                Socket clientSocket = serverSocket.accept();
                new ConnectionHandler(clientSocket, sessionStore).handle();
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Не удалось запустить HTTP-сервер на порту " + port,
                    exception
            );
        }
    }
}