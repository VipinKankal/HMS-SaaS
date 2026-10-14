package com.hms.common.redis;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Tiny in-process Redis server speaking RESP for protocol tests. Every connection is
 * served on its own daemon thread; a {@link Function} transforms each parsed command
 * into the raw reply bytes sent back to the client.
 */
final class FakeRedisServer implements AutoCloseable {

    record Command(String name, List<String> args) {
    }

    private final ServerSocket serverSocket;
    private final Thread acceptor;
    private volatile boolean closed;
    private volatile Throwable failure;

    FakeRedisServer(Function<Command, String> handler) throws IOException {
        serverSocket = new ServerSocket();
        serverSocket.bind(new InetSocketAddress("127.0.0.1", 0));
        acceptor = new Thread(() -> {
            try {
                serve(handler);
            } catch (Throwable throwable) {
                if (!closed) {
                    failure = throwable;
                }
            }
        });
        acceptor.setDaemon(true);
        acceptor.start();
    }

    int port() {
        return serverSocket.getLocalPort();
    }

    void assertNoFailure() {
        if (failure != null) {
            throw new AssertionError("fake redis failed", failure);
        }
    }

    private void serve(Function<Command, String> handler) throws IOException {
        while (!closed) {
            // Ownership transfers to serveConnection(), which closes the socket.
            Socket client = serverSocket.accept();
            Thread worker = new Thread(() -> serveConnection(client, handler));
            worker.setDaemon(true);
            try {
                worker.start();
            } catch (RuntimeException | Error exception) {
                try {
                    client.close();
                } catch (IOException closeException) {
                    exception.addSuppressed(closeException);
                }
                throw exception;
            }
        }
    }

    private void serveConnection(Socket client, Function<Command, String> handler) {
        try (client;
             BufferedInputStream in = new BufferedInputStream(client.getInputStream());
             BufferedOutputStream out = new BufferedOutputStream(client.getOutputStream())) {
            Command command;
            while ((command = readCommand(in)) != null) {
                String reply = handler.apply(command);
                out.write(reply.getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (IOException ignored) {
            // A client closing its socket is normal during tests.
        }
    }

    private static Command readCommand(BufferedInputStream in) throws IOException {
        String line = readLine(in);
        if (line == null) {
            return null;
        }
        if (line.isEmpty() || line.charAt(0) != '*') {
            throw new IOException("malformed command " + line);
        }
        int count = Integer.parseInt(line.substring(1));
        List<String> args = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String lengthLine = readLine(in);
            if (lengthLine == null || lengthLine.charAt(0) != '$') {
                throw new IOException("malformed argument header " + lengthLine);
            }
            int length = Integer.parseInt(lengthLine.substring(1));
            byte[] value = new byte[length];
            int read = 0;
            while (read < length) {
                int current = in.read(value, read, length - read);
                if (current == -1) {
                    throw new IOException("connection closed mid-argument");
                }
                read += current;
            }
            if (in.read() != '\r' || in.read() != '\n') {
                throw new IOException("argument not terminated");
            }
            args.add(new String(value, StandardCharsets.UTF_8));
        }
        return new Command(args.get(0).toUpperCase(), args.subList(1, args.size()));
    }

    private static String readLine(BufferedInputStream in) throws IOException {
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
        return builder.length() == 0 ? null : builder.toString();
    }

    @Override
    public void close() throws IOException {
        closed = true;
        serverSocket.close();
    }
}
