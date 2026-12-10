package com.andrerinas.openheadunit.rig;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/**
 * Reads TruckNav's telemetry WebSocket (ws://PC:30001) on a background thread and hands each
 * JSON text message to the listener. A small RFC 6455 client so the head unit needs no extra
 * library; it reconnects by itself until {@link #stop()}. Pure Java, no Android classes, so it
 * can be tested on a PC.
 */
public final class TruckNavFeed {
    public interface Listener {
        /** Called on the feed's own thread. */
        void onMessage(String json);
        /** Called on the feed's own thread when the link comes up or goes down. */
        void onConnection(boolean connected, String error);
    }

    private static final int MAX_MESSAGE = 4 * 1024 * 1024;

    private final String host;
    private final int port;
    private final Listener listener;
    private final SecureRandom random = new SecureRandom();
    private volatile boolean running;
    private volatile Socket socket;
    private Thread thread;

    public TruckNavFeed(String host, int port, Listener listener) {
        this.host = host;
        this.port = port;
        this.listener = listener;
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "TruckNavFeed");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        Socket s = socket;
        if (s != null) try { s.close(); } catch (IOException ignored) { }
        if (thread != null) thread.interrupt();
    }

    private void loop() {
        while (running) {
            String error;
            try {
                session();
                error = "closed";
            } catch (Exception e) {
                error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            }
            if (!running) return;
            listener.onConnection(false, error);
            try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
        }
    }

    private void session() throws IOException {
        try (Socket s = new Socket()) {
            socket = s;
            s.connect(new InetSocketAddress(host, port), 3000);
            s.setSoTimeout(20000);   // TruckNav sends several times a second; silence means it's gone
            OutputStream out = s.getOutputStream();
            DataInputStream in = new DataInputStream(s.getInputStream());

            byte[] nonce = new byte[16];
            random.nextBytes(nonce);
            String key = base64(nonce);
            String req = "GET / HTTP/1.1\r\nHost: " + host + ":" + port + "\r\nUpgrade: websocket\r\n"
                    + "Connection: Upgrade\r\nSec-WebSocket-Key: " + key + "\r\nSec-WebSocket-Version: 13\r\n\r\n";
            out.write(req.getBytes(StandardCharsets.US_ASCII));
            out.flush();

            String status = readLine(in);
            if (!status.contains(" 101")) throw new IOException("handshake: " + status);
            while (!readLine(in).isEmpty()) { /* skip response headers */ }
            listener.onConnection(true, null);

            ByteArrayOutputStream message = new ByteArrayOutputStream();
            while (running) {
                int b0 = in.readUnsignedByte();
                int b1 = in.readUnsignedByte();
                boolean fin = (b0 & 0x80) != 0;
                int opcode = b0 & 0x0F;
                long len = b1 & 0x7F;
                if (len == 126) len = in.readUnsignedShort();
                else if (len == 127) len = in.readLong();
                byte[] mask = null;
                if ((b1 & 0x80) != 0) { mask = new byte[4]; in.readFully(mask); }
                if (len < 0 || len > MAX_MESSAGE) throw new IOException("frame too large: " + len);
                byte[] payload = new byte[(int) len];
                in.readFully(payload);
                if (mask != null) for (int i = 0; i < payload.length; i++) payload[i] ^= mask[i & 3];

                switch (opcode) {
                    case 0x0:   // continuation
                    case 0x1:   // text
                    case 0x2:   // binary (treated as text JSON)
                        if (message.size() + payload.length > MAX_MESSAGE) throw new IOException("message too large");
                        message.write(payload);
                        if (fin) {
                            listener.onMessage(new String(message.toByteArray(), StandardCharsets.UTF_8));
                            message.reset();
                        }
                        break;
                    case 0x8:   // close
                        sendFrame(out, 0x8, new byte[0]);
                        return;
                    case 0x9:   // ping
                        sendFrame(out, 0xA, payload);
                        break;
                    default:    // pong and anything else: ignore
                        break;
                }
            }
        } finally {
            socket = null;
        }
    }

    /** Client frames must be masked (RFC 6455 5.3). */
    private void sendFrame(OutputStream out, int opcode, byte[] payload) throws IOException {
        if (payload.length > 125) payload = java.util.Arrays.copyOf(payload, 125);
        byte[] mask = new byte[4];
        random.nextBytes(mask);
        byte[] frame = new byte[2 + 4 + payload.length];
        frame[0] = (byte) (0x80 | opcode);
        frame[1] = (byte) (0x80 | payload.length);
        System.arraycopy(mask, 0, frame, 2, 4);
        for (int i = 0; i < payload.length; i++) frame[6 + i] = (byte) (payload[i] ^ mask[i & 3]);
        synchronized (this) { out.write(frame); out.flush(); }
    }

    /** Base64 without java.util.Base64, which needs Android 8. */
    static String base64(byte[] b) {
        final String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int n = (b[i] & 0xFF) << 16 | (i + 1 < b.length ? (b[i + 1] & 0xFF) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 0xFF : 0);
            sb.append(abc.charAt(n >> 18 & 63)).append(abc.charAt(n >> 12 & 63));
            sb.append(i + 1 < b.length ? abc.charAt(n >> 6 & 63) : '=');
            sb.append(i + 2 < b.length ? abc.charAt(n & 63) : '=');
        }
        return sb.toString();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') sb.append((char) c);
            if (sb.length() > 8192) throw new IOException("header too long");
        }
        if (c == -1) throw new IOException("connection closed during handshake");
        return sb.toString();
    }
}
