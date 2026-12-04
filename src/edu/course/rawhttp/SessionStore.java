package edu.course.rawhttp;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class SessionStore {

    private final ConcurrentMap<String, SessionData> sessions =
            new ConcurrentHashMap<>();

    public SessionHandle findOrCreate(String requestedId) {
        if (requestedId != null) {
            SessionData existing = sessions.get(requestedId);
            if (existing != null) {
                existing.registerRequest();
                return new SessionHandle(requestedId, existing, false);
            }
        }

        String newId = UUID.randomUUID().toString();
        SessionData created = new SessionData();
        created.registerRequest();
        sessions.put(newId, created);
        return new SessionHandle(newId, created, true);
    }

    public void invalidate(String id) {
        if (id != null) {
            sessions.remove(id);
        }
    }

    public record SessionHandle(
            String id,
            SessionData data,
            boolean newlyCreated
    ) {
    }

    public static final class SessionData {
        private int requestCount;
        private String theme = "light";

        public synchronized void registerRequest() {
            requestCount++;
        }

        public synchronized void changeTheme(String newTheme) {
            if (!newTheme.equals("light") && !newTheme.equals("dark")) {
                throw new IllegalArgumentException("Неизвестная тема");
            }
            theme = newTheme;
        }

        public synchronized int requestCount() {
            return requestCount;
        }

        public synchronized String theme() {
            return theme;
        }
    }
}
