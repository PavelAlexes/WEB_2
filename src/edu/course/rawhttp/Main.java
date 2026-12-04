package edu.course.rawhttp;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        new HttpServer(8585).start();
    }
}