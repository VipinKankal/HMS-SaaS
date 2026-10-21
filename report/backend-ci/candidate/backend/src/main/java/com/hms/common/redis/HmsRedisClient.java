package com.hms.common.redis;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Minimal dependency-free Redis client speaking the RESP protocol (§57).
 *
 * <p>Only the commands required by the temporary/rate-limit scope are exposed:
 * PING, AUTH, GET, SETEX, INCR, EXPIRE, TTL and DEL. One guarded connection is reused;
 * after an I/O failure the connection is re-established once before a request fails
 * (fail closed via {@link RedisConnectionException}). A rate-limit increment retried
 * after a reconnect may over-count by one — acceptable for fixed-window counters.
 *
 * <p>Production deployments should prefer the standard Lettuce/spring-data-redis
 * stack once offline constraints permit; this client exists so the Redis path remains
 * compilable and testable without adding dependencies.</p>
 */
public final class HmsRedisClient implements AutoCloseable {

    private final String host;
    private final int port;
    private final String password;
    private final int timeoutMillis;

    private Socket socket;
    private BufferedInputStream in;
    private BufferedOutputStream out;

    public HmsRedisClient(String host, int port, String password, int timeoutMillis) {
        this.host = host;
        this.port = port;
        this.password = password;
        this.timeoutMillis = timeoutMillis;
    }

    public HmsRedisClient(RedisProperties properties) {
        this(properties.getHost(), properties.getPort(), properties.getPassword(), properties.getTimeoutMillis());
    }

    public String ping() {
        return execute("PING");
    }

    public String get(String key) {
        return execute("GET", key);
    }

    public String set(String key, String value, long ttlSeconds) {
        return execute("SETEX", key, String.valueOf(ttlSeconds), value);
    }

    public long incr(String key) {
        return parseLong(execute("INCR", key));
    }

    public long expire(String key, long seconds) {
        return parseLong(execute("EXPIRE", key, String.valueOf(seconds)));
    }

    public long ttl(String key) {
        return parseLong(execute("TTL", key));
    }

    public long del(String key) {
        return parseLong(execute("DEL", key));
    }

    /** Runs the counter increment and expiry together, including recovery of stale counters. */
    public long acquireWindow(String key, int limit, int seconds) {
        String script = "local n = redis.call('INCR', KEYS[1]); "
                + "local t = redis.call('TTL', KEYS[1]); "
                + "if t < 0 then redis.call('EXPIRE', KEYS[1], ARGV[2]); t = tonumber(ARGV[2]); end; "
                + "if n > tonumber(ARGV[1]) then return math.max(1, t); end; return 0;";
        return parseLong(execute("EVAL", script, "1", key,
                Integer.toString(limit), Integer.toString(seconds)));
    }

    @Override
    public synchronized void close() {
        closeQuietly();
    }

    private synchronized String execute(String... command) {
        IOException lastFailure = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                ensureConnected();
                writeCommand(command);
                return readReply();
            } catch (IOException exception) {
                lastFailure = exception;
                closeQuietly();
            }
        }
        if (lastFailure == null) {
            throw new RedisConnectionException(
                    "Redis unavailable at " + host + ":" + port + " (" + command[0] + ")");
        }
        throw new RedisConnectionException(
                "Redis unavailable at " + host + ":" + port + " (" + command[0] + "): " + lastFailure.getMessage(), lastFailure);
    }

    private void ensureConnected() throws IOException {
        if (socket != null && socket.isConnected() && !socket.isClosed()) {
            return;
        }
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), timeoutMillis);
        socket.setSoTimeout(timeoutMillis);
        in = new BufferedInputStream(socket.getInputStream());
        out = new BufferedOutputStream(socket.getOutputStream());
        if (password != null && !password.isEmpty()) {
            writeCommandRaw("AUTH", password);
            out.flush();
            readReply();
        }
    }

    private void writeCommand(String... command) throws IOException {
        writeCommandRaw(command);
        out.flush();
    }

    private void writeCommandRaw(String... command) throws IOException {
        StringBuilder header = new StringBuilder();
        header.append('*').append(command.length).append("\r\n");
        out.write(header.toString().getBytes(StandardCharsets.UTF_8));
        for (String argument : command) {
            byte[] bytes = argument.getBytes(StandardCharsets.UTF_8);
            out.write(('$' + String.valueOf(bytes.length) + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
    }

    private String readReply() throws IOException {
        int marker = in.read();
        if (marker == -1) {
            throw new IOException("connection closed by server");
        }
        switch (marker) {
            case '+' -> {
                return readLine();
            }
            case '-' -> {
                throw new IOException("redis error: " + readLine());
            }
            case ':' -> {
                return readLine();
            }
            case '$' -> {
                return readBulk();
            }
            case '*' -> {
                throw new IOException("unexpected array reply");
            }
            default -> throw new IOException("malformed RESP reply (marker " + marker + ")");
        }
    }

    private String readLine() throws IOException {
        StringBuilder builder = new StringBuilder();
        int previous = -1;
        int current;
        while ((current = in.read()) != -1) {
            if (previous == '\r' && current == '\n') {
                builder.setLength(builder.length() - 1);
                return builder.toString();
            }
            builder.append((char) current);
            previous = current;
        }
        throw new IOException("unterminated RESP line");
    }

    private String readBulk() throws IOException {
        String lengthLine = readLine();
        long length;
        try {
            length = Long.parseLong(lengthLine);
        } catch (NumberFormatException exception) {
            throw new IOException("malformed bulk length: " + lengthLine);
        }
        if (length == -1) {
            return null;
        }
        if (length < 0) {
            throw new IOException("malformed bulk length: " + lengthLine);
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream((int) Math.min(length, 1024 * 1024));
        long remaining = length;
        byte[] chunk = new byte[8192];
        while (remaining > 0) {
            int read = in.read(chunk, 0, (int) Math.min(chunk.length, remaining));
            if (read == -1) {
                throw new IOException("connection closed mid-bulk");
            }
            buffer.write(chunk, 0, read);
            remaining -= read;
        }
        if (in.read() != '\r' || in.read() != '\n') {
            throw new IOException("bulk terminated improperly");
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static long parseLong(String value) {
        if (value == null) {
            throw new RedisConnectionException("unexpected null integer reply");
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new RedisConnectionException("unexpected integer reply: " + value, exception);
        }
    }

    private void closeQuietly() {
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
            // best effort
        }
        try {
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {
            // best effort
        }
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
            // best effort
        }
        in = null;
        out = null;
        socket = null;
    }
}
