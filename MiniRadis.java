import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MiniRedis {
    record Entry(String value, long expiresAt) {}
    static final Map<String, Entry> data = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        if (args.length > 0) client(); else server();
    }

    static void server() throws IOException {
        try (var socket = new ServerSocket(6380, 50, InetAddress.getLoopbackAddress());
             var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            System.out.println("Server running on port 6380");
            while (true) {
                Socket s = socket.accept();
                pool.submit(() -> serve(s));
            }
        }
    }

    static void serve(Socket s) {
        try (s;
             var in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             var out = new PrintWriter(s.getOutputStream(), true)) {
            for (String line; (line = in.readLine()) != null; ) {
                out.println(execute(line.trim().split(" ")));
            }
        } catch (IOException e) {
            System.out.println("Client disconnected");
        }
    }

    // SET key value [seconds] | GET key | DEL key
    static String execute(String[] p) {
        if (p.length < 2) return "ERROR unknown command";
        switch (p[0].toUpperCase()) {
            case "SET" -> {
                if (p.length < 3 || p.length > 3 && !p[3].matches("\\d{1,9}"))
                    return "ERROR use: SET key value [seconds]";
                long expires = p.length > 3
                        ? System.currentTimeMillis() + Long.parseLong(p[3]) * 1000
                        : Long.MAX_VALUE;
                data.put(p[1], new Entry(p[2], expires));
                return "OK";
            }
            case "GET" -> {
                Entry e = data.computeIfPresent(p[1], (k, v) ->
                        v.expiresAt() > System.currentTimeMillis() ? v : null);
                return e == null ? "(nil)" : e.value();
            }
            case "DEL" -> {
                return data.remove(p[1]) == null ? "0" : "1";
            }
            default -> {
                return "ERROR unknown command";
            }
        }
    }

    static void client() throws IOException {
        try (var s = new Socket("localhost", 6380);
             var in = new BufferedReader(new InputStreamReader(s.getInputStream()));
             var out = new PrintWriter(s.getOutputStream(), true);
             var keyboard = new Scanner(System.in)) {
            while (keyboard.hasNextLine()) {
                out.println(keyboard.nextLine());
                System.out.println(in.readLine());
            }
        }
    }
}