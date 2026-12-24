import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Seeder and load generator for CREMAS. Plain Java 21, no build step:
 *
 *   java -cp mysql-connector.jar bench/CremasBench.java MODE --variant old|new [options]
 *
 * MODE is one of
 *   seed       fill the database (fixed random seed, so old and new get identical rows)
 *   queries    SQL statements and response bytes per request, one request at a time
 *   endpoints  latency and throughput of each endpoint, fixed number of busy clients
 *   mixed      simulated users with think time, at rising user counts
 *   race       many simultaneous bookings for one slot; counts how many were accepted
 *
 * All users are simulated on one laptop. Nothing here measures real users.
 */
public class CremasBench {

    // ---- dataset ----
    static final int STUDENTS = 20_000, TEACHERS = 1_000, ROOMS = 500, RECURRING = 12_000, ONE_OFF = 48_000;
    static final int WEEKS = 40;
    static final long SEED = 42;
    static final LocalDate FIRST_MONDAY = LocalDate.of(2026, 9, 7);
    static final String[] DAYS = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"};
    static final String[] DEPTS = {"CSE", "ECE", "MECH", "CIVIL", "EEE", "IT", "PHYSICS", "MATHS"};
    // Throwaway password shared by every seeded account, hashed once with BCrypt strength 10.
    static final String BENCH_PASSWORD = "bench-password";
    static final String BENCH_HASH = "$2a$10$diVJq2z3PXAn5N4aa1rvjuXDmneA0vF9e393CjA6Z5NqX9z4pLCZO";

    static Map<String, String> opts = new HashMap<>();
    static String variant, base;
    static HttpClient http;
    static final AtomicInteger bookingCounter = new AtomicInteger();
    static String[] teacherTokens, studentTokens;
    static String adminToken;
    static final int TOKEN_POOL = 50;
    static long firstTeacherId, firstStudentId;

    public static void main(String[] args) throws Exception {
        for (int i = 1; i + 1 < args.length; i += 2) opts.put(args[i].substring(2), args[i + 1]);
        variant = opts.getOrDefault("variant", "new");
        base = opts.getOrDefault("base", "http://localhost:" + (variant.equals("old") ? 8081 : 8082));
        http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(10)).build();
        if (args[0].equals("seed")) {
            seed();
            return;
        }
        loadIds();
        prepareTokens();
        String json = switch (args[0]) {
            case "queries" -> queries();
            case "endpoints" -> endpoints();
            case "mixed" -> mixed();
            case "race" -> race();
            default -> throw new IllegalArgumentException("unknown mode " + args[0]);
        };
        write(args, json);
        System.exit(0); // HttpClient keeps non-daemon threads alive
    }

    static Connection db() throws Exception {
        return DriverManager.getConnection(opts.getOrDefault("db", "jdbc:mysql://127.0.0.1:3307/cremas_" + variant)
                + "?rewriteBatchedStatements=true&useSSL=false&allowPublicKeyRetrieval=true",
                System.getenv().getOrDefault("BENCH_DB_USER", "root"), System.getenv("BENCH_DB_PASSWORD"));
    }

    // ---------------------------------------------------------------- seeding

    static void seed() throws Exception {
        Random r = new Random(SEED);
        String[] first = {"Aarav", "Diya", "Kabir", "Ananya", "Rohan", "Isha", "Vikram", "Meera", "Arjun", "Sara",
                "Nikhil", "Pooja", "Karan", "Tara", "Imran", "Neha", "Rahul", "Zoya", "Dev", "Lakshmi"};
        String[] last = {"Sharma", "Patel", "Iyer", "Khan", "Reddy", "Das", "Mehta", "Nair", "Singh", "Joshi",
                "Bose", "Kulkarni", "Fernandes", "Gupta", "Pillai", "Verma"};
        String hash = BENCH_HASH;
        try (Connection c = db()) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.execute("SET FOREIGN_KEY_CHECKS=0");
                for (String t : new String[]{"schedules", "students", "teachers", "users", "classrooms"}) s.execute("TRUNCATE " + t);
                s.execute("SET FOREIGN_KEY_CHECKS=1");
            }
            try (PreparedStatement u = c.prepareStatement("INSERT INTO users(id,username,password,role,name,email) VALUES(?,?,?,?,?,?)");
                 PreparedStatement t = c.prepareStatement("INSERT INTO teachers(id,department,designation) VALUES(?,?,?)");
                 PreparedStatement st = c.prepareStatement("INSERT INTO students(id,bt_id,branch,semester) VALUES(?,?,?,?)");
                 PreparedStatement room = c.prepareStatement("INSERT INTO classrooms(id,room_number,building,capacity,type) VALUES(?,?,?,?,?)")) {
                user(u, 1, "benchadmin", hash, "ADMIN", "Bench Admin");
                for (int i = 1; i <= TEACHERS; i++) {
                    user(u, 1 + i, "t%04d".formatted(i), hash, "TEACHER", first[r.nextInt(first.length)] + " " + last[r.nextInt(last.length)]);
                    t.setLong(1, 1 + i);
                    t.setString(2, DEPTS[r.nextInt(DEPTS.length)]);
                    t.setString(3, r.nextInt(4) == 0 ? "Professor" : "Assistant Professor");
                    t.addBatch();
                }
                for (int i = 1; i <= STUDENTS; i++) {
                    long id = 1 + TEACHERS + i;
                    user(u, id, "s%05d".formatted(i), hash, "STUDENT", first[r.nextInt(first.length)] + " " + last[r.nextInt(last.length)]);
                    st.setLong(1, id);
                    st.setString(2, "BT%06d".formatted(i));
                    st.setString(3, DEPTS[r.nextInt(6)]);
                    st.setInt(4, 1 + r.nextInt(8));
                    st.addBatch();
                }
                for (int i = 1; i <= ROOMS; i++) {
                    room.setLong(1, i);
                    room.setString(2, roomNumber(i));
                    room.setString(3, "Block " + (char) ('A' + (i - 1) / 100));
                    room.setInt(4, 30 + 10 * r.nextInt(12));
                    room.setString(5, r.nextInt(4) == 0 ? "LAB" : "CLASSROOM");
                    room.addBatch();
                }
                u.executeBatch();
                t.executeBatch();
                st.executeBatch();
                room.executeBatch();
            }
            seedSchedules(c, r);
            c.commit();
            try (Statement s = c.createStatement()) {
                s.execute("ANALYZE TABLE users, teachers, students, classrooms, schedules");
            }
        }
        System.out.println("seeded " + variant + ": " + dataset());
    }

    static void user(PreparedStatement u, long id, String username, String hash, String role, String name) throws Exception {
        u.setLong(1, id);
        u.setString(2, username);
        u.setString(3, hash);
        u.setString(4, role);
        u.setString(5, name);
        u.setString(6, username + "@example.edu");
        u.addBatch();
    }

    /** One-hour slots from 09:00 to 17:00, no overlaps, about 8% cancelled. */
    static void seedSchedules(Connection c, Random r) throws Exception {
        int slots = DAYS.length * 8;
        boolean[][] roomWeekly = new boolean[ROOMS + 1][slots], teacherWeekly = new boolean[TEACHERS + 1][slots];
        boolean[][][] roomOnce = new boolean[WEEKS][ROOMS + 1][slots], teacherOnce = new boolean[WEEKS][TEACHERS + 1][slots];
        try (PreparedStatement p = c.prepareStatement("INSERT INTO schedules(id,teacher_id,classroom_id,day_of_week,start_time,end_time,"
                + "week_start_date,week_end_date,is_recurring,is_cancelled,subject) VALUES(?,?,?,?,?,?,?,?,?,?,?)")) {
            int id = 0;
            while (id < RECURRING + ONE_OFF) {
                boolean weekly = id < RECURRING;
                int room = 1 + r.nextInt(ROOMS), teacher = 1 + r.nextInt(TEACHERS), slot = r.nextInt(slots), week = r.nextInt(WEEKS);
                if (roomWeekly[room][slot] || teacherWeekly[teacher][slot]) continue;
                if (!weekly && (roomOnce[week][room][slot] || teacherOnce[week][teacher][slot])) continue;
                boolean cancelled = r.nextInt(100) < 8;
                if (!cancelled) {
                    if (weekly) roomWeekly[room][slot] = teacherWeekly[teacher][slot] = true;
                    else roomOnce[week][room][slot] = teacherOnce[week][teacher][slot] = true;
                }
                id++;
                int hour = 9 + slot % 8;
                p.setInt(1, id);
                p.setLong(2, 1 + teacher);
                p.setLong(3, room);
                p.setString(4, DAYS[slot / 8]);
                p.setString(5, "%02d:00:00".formatted(hour));
                p.setString(6, "%02d:00:00".formatted(hour + 1));
                p.setDate(7, weekly ? null : Date.valueOf(FIRST_MONDAY.plusWeeks(week)));
                p.setDate(8, weekly ? null : Date.valueOf(FIRST_MONDAY.plusWeeks(week).plusDays(6)));
                p.setBoolean(9, weekly);
                p.setBoolean(10, cancelled);
                p.setString(11, DEPTS[r.nextInt(DEPTS.length)] + " " + (100 + r.nextInt(300)));
                p.addBatch();
                if (id % 5000 == 0) p.executeBatch();
            }
            p.executeBatch();
        }
    }

    static String roomNumber(int i) {
        return (char) ('A' + (i - 1) / 100) + "-" + (100 + (i - 1) % 100);
    }

    static String dataset() {
        return "{\"students\":" + STUDENTS + ",\"teachers\":" + TEACHERS + ",\"classrooms\":" + ROOMS
                + ",\"schedules\":" + (RECURRING + ONE_OFF) + ",\"randomSeed\":" + SEED + "}";
    }

    // ---------------------------------------------------------------- requests

    static void loadIds() throws Exception {
        try (Connection c = db(); Statement s = c.createStatement()) {
            firstTeacherId = one(s, "SELECT MIN(id) FROM teachers");
            firstStudentId = one(s, "SELECT MIN(id) FROM students");
        }
        resetBookings();
    }

    static long one(Statement s, String sql) throws Exception {
        try (ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getLong(1);
        }
    }

    /** Remove rows added by earlier runs so every run starts from the same 60,000. */
    static void resetBookings() throws Exception {
        try (Connection c = db(); Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM schedules WHERE id > " + (RECURRING + ONE_OFF));
            if (variant.equals("new")) s.executeUpdate("DELETE FROM booking_audit");
        }
    }

    /** The old code has no tokens. The new code needs one per simulated identity; they are fetched before timing starts. */
    static void prepareTokens() throws Exception {
        teacherTokens = new String[TOKEN_POOL];
        studentTokens = new String[TOKEN_POOL];
        if (variant.equals("old")) return;
        for (int i = 0; i < TOKEN_POOL; i++) {
            teacherTokens[i] = login("t%04d".formatted(i + 1));
            studentTokens[i] = login("s%05d".formatted(i + 1));
        }
        adminToken = login("benchadmin");
    }

    static String login(String username) throws Exception {
        String body = http.send(loginRequest(username), HttpResponse.BodyHandlers.ofString()).body();
        Matcher m = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
        if (!m.find()) throw new IllegalStateException("login failed for " + username + ": " + body);
        return m.group(1);
    }

    static HttpRequest loginRequest(String username) {
        return req("/api/auth/login", null)
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"" + username + "\",\"password\":\"" + BENCH_PASSWORD + "\"}")).build();
    }

    static HttpRequest.Builder req(String path, String token) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        return b;
    }

    /** What each page asks the server for. List pages: the old page loads every row, the new page loads one page of 20. */
    static HttpRequest build(String op) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String room = roomNumber(1 + r.nextInt(ROOMS));
        LocalDate week = FIRST_MONDAY.plusWeeks(r.nextInt(WEEKS));
        int who = r.nextInt(TOKEN_POOL);
        boolean old = variant.equals("old");
        return switch (op) {
            case "availability" -> req("/api/teacher/classroom/" + room + "/availability?weekStart=" + week, teacherTokens[who]).build();
            case "teacherWeek" -> req("/api/student/teacher/" + (firstTeacherId + r.nextInt(TEACHERS)) + "/schedule?weekStart=" + week, studentTokens[who]).build();
            case "roomSchedule" -> req("/api/student/classroom/" + room + "/schedule", studentTokens[who]).build();
            case "teacherList" -> req("/api/student/teachers" + (old ? "" : "?page=" + r.nextInt(TEACHERS / 20) + "&size=20"), studentTokens[who]).build();
            case "studentList" -> req("/api/admin/students" + (old ? "" : "?page=" + r.nextInt(STUDENTS / 20) + "&size=20"), adminToken).build();
            case "login" -> loginRequest("s%05d".formatted(1 + r.nextInt(STUDENTS)));
            case "book" -> bookRequest();
            default -> throw new IllegalArgumentException(op);
        };
    }

    /** Every call gets a slot nobody else has (17:00 to 21:00, which the seeder leaves empty), so all bookings should succeed. */
    static HttpRequest bookRequest() {
        int n = bookingCounter.getAndIncrement();
        int slot = n / TOKEN_POOL, hour = 17 + slot % 4;
        LocalDate week = LocalDate.of(2028, 1, 3).plusWeeks(slot / 24);
        return booking(n % TOKEN_POOL, roomNumber(1 + n % ROOMS), DAYS[slot / 4 % 6], hour, week);
    }

    static HttpRequest booking(int teacher, String room, String day, int hour, LocalDate week) {
        String body = "{\"classroomNumber\":\"" + room + "\",\"dayOfWeek\":\"" + day + "\",\"startTime\":\"" + hour + ":00\",\"endTime\":\""
                + (hour + 1) + ":00\",\"subject\":\"Bench\",\"isRecurring\":false,\"weekStartDate\":\"" + week + "\"}";
        return req("/api/teacher/" + (firstTeacherId + teacher) + "/schedule", teacherTokens[teacher])
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    // ---------------------------------------------------------------- load

    static class Recorder {
        long[] micros = new long[1 << 16];
        int n;
        int errors;

        synchronized void add(long us, boolean ok) {
            if (n == micros.length) micros = Arrays.copyOf(micros, n * 2);
            micros[n++] = us;
            if (!ok) errors++;
        }
    }

    record Stats(double p50, double p95, double p99, double rps, double errorPct, int count) {
        String json() {
            return "{\"p50ms\":%.1f,\"p95ms\":%.1f,\"p99ms\":%.1f,\"rps\":%.1f,\"errorPct\":%.3f,\"requests\":%d}"
                    .formatted(p50, p95, p99, rps, errorPct, count);
        }
    }

    static Stats stats(Recorder rec, double seconds) {
        synchronized (rec) {
            long[] a = Arrays.copyOf(rec.micros, rec.n);
            Arrays.sort(a);
            return new Stats(pct(a, 50), pct(a, 95), pct(a, 99), a.length / seconds,
                    a.length == 0 ? 100 : 100.0 * rec.errors / a.length, a.length);
        }
    }

    static double pct(long[] a, double p) {
        return a.length == 0 ? 0 : a[(int) Math.min(a.length - 1, Math.ceil(p / 100 * a.length) - 1)] / 1000.0;
    }

    /** Runs `users` virtual threads. Latency is taken from just before send until the whole body has arrived. */
    static Stats run(int users, double seconds, long thinkMs, String[] mix) throws Exception {
        Recorder rec = new Recorder();
        long start = System.nanoTime(), end = start + (long) (seconds * 1e9);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < users; i++) {
            threads.add(Thread.ofVirtual().start(() -> {
                ThreadLocalRandom r = ThreadLocalRandom.current();
                sleep(thinkMs == 0 ? 0 : r.nextLong(thinkMs)); // spread arrivals
                while (System.nanoTime() < end) {
                    HttpRequest q = build(mix[r.nextInt(mix.length)]);
                    long t0 = System.nanoTime();
                    boolean ok;
                    try {
                        ok = http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
                    } catch (IOException | InterruptedException e) {
                        ok = false;
                    }
                    rec.add((System.nanoTime() - t0) / 1000, ok);
                    if (thinkMs > 0) sleep(thinkMs / 2 + r.nextLong(thinkMs)); // mean = thinkMs
                }
            }));
        }
        for (Thread t : threads) t.join();
        return stats(rec, (System.nanoTime() - start) / 1e9);
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Three runs after a warm-up. The headline is the median of each metric; every run is kept. */
    static String repeat(String label, int users, double warm, double seconds, long think, String[] mix) throws Exception {
        run(users, warm, think, mix);
        List<Stats> runs = new ArrayList<>();
        for (int i = 0; i < 3; i++) runs.add(run(users, seconds, think, mix));
        resetBookings();
        Stats m = new Stats(med(runs, 0), med(runs, 1), med(runs, 2), med(runs, 3), med(runs, 4), (int) med(runs, 5));
        System.out.println(variant + " " + label + " users=" + users + " " + m.json());
        StringBuilder sb = new StringBuilder("{\"case\":\"" + label + "\",\"users\":" + users + ",\"thinkMs\":" + think
                + ",\"warmupSec\":" + warm + ",\"runSec\":" + seconds + ",\"median\":" + m.json() + ",\"runs\":[");
        for (int i = 0; i < 3; i++) sb.append(i > 0 ? "," : "").append(runs.get(i).json());
        return sb.append("]}").toString();
    }

    static double med(List<Stats> runs, int f) {
        return runs.stream().mapToDouble(s -> switch (f) {
            case 0 -> s.p50;
            case 1 -> s.p95;
            case 2 -> s.p99;
            case 3 -> s.rps;
            case 4 -> s.errorPct;
            default -> s.count;
        }).sorted().toArray()[1];
    }

    static String endpoints() throws Exception {
        List<String> out = new ArrayList<>();
        for (String op : opts.getOrDefault("ops", "availability,teacherWeek,roomSchedule,teacherList,studentList,book,login").split(",")) {
            // The old student list builds 20,000 objects per call, so both variants get 2 clients there to stay inside the heap.
            out.add(repeat(op, op.equals("studentList") ? 2 : 20, 5, 8, 0, new String[]{op}));
        }
        return "[" + String.join(",", out) + "]";
    }

    /** core: only endpoints that return the same information in both versions. pages: core plus the two list pages. */
    static String[] mix(String name) {
        Map<String, Integer> w = new LinkedHashMap<>();
        boolean pages = name.equals("pages");
        w.put("availability", pages ? 35 : 40);
        w.put("teacherWeek", pages ? 25 : 30);
        w.put("roomSchedule", pages ? 18 : 20);
        w.put("book", 8);
        w.put("login", 2);
        if (pages) {
            w.put("teacherList", 10);
            w.put("studentList", 2);
        }
        List<String> l = new ArrayList<>();
        w.forEach((k, v) -> {
            for (int i = 0; i < v; i++) l.add(k);
        });
        return l.toArray(String[]::new);
    }

    static String mixed() throws Exception {
        List<String> out = new ArrayList<>();
        String name = opts.getOrDefault("mix", "core");
        for (String u : opts.getOrDefault("users", "50,100,200,500").split(",")) {
            out.add(repeat("mixed-" + name, Integer.parseInt(u), 10, 15, 1000, mix(name)));
        }
        return "[" + String.join(",", out) + "]";
    }

    static String queries() throws Exception {
        List<String> out = new ArrayList<>();
        try (Connection c = db(); Statement s = c.createStatement()) {
            for (String op : "availability,teacherWeek,roomSchedule,teacherList,studentList,book,login".split(",")) {
                int n = op.equals("studentList") ? 5 : 50;
                http.send(build(op), HttpResponse.BodyHandlers.discarding());
                long before = statements(s), bytes = 0;
                for (int i = 0; i < n; i++) {
                    HttpResponse<byte[]> r = http.send(build(op), HttpResponse.BodyHandlers.ofByteArray());
                    if (r.statusCode() != 200) throw new IllegalStateException(op + " returned " + r.statusCode() + " " + new String(r.body()));
                    bytes += r.body().length;
                }
                String line = "{\"case\":\"%s\",\"requests\":%d,\"sqlPerRequest\":%.1f,\"bytesPerResponse\":%d}"
                        .formatted(op, n, (statements(s) - before) / (double) n, bytes / n);
                System.out.println(variant + " " + line);
                out.add(line);
            }
        }
        resetBookings();
        return "[" + String.join(",", out) + "]";
    }

    /** SELECT, INSERT, UPDATE and DELETE statements the MySQL server has executed so far. */
    static long statements(Statement s) throws Exception {
        long sum = 0;
        try (ResultSet r = s.executeQuery("SHOW GLOBAL STATUS WHERE Variable_name IN ('Com_select','Com_insert','Com_update','Com_delete')")) {
            while (r.next()) sum += r.getLong(2);
        }
        return sum;
    }

    /** 50 simultaneous bookings per round. room: same room, 50 teachers. teacher: same teacher, 50 rooms. Correct answer: 1 accepted. */
    static String race() throws Exception {
        List<String> out = new ArrayList<>();
        for (String kind : new String[]{"room", "teacher"}) {
            int rounds = 20, parallel = TOKEN_POOL;
            long accepted = 0, rejected = 0, other = 0;
            int worst = 0;
            resetBookings();
            for (int round = 0; round < rounds; round++) {
                AtomicLong ok = new AtomicLong(), conflict = new AtomicLong(), bad = new AtomicLong();
                CountDownLatch go = new CountDownLatch(1);
                List<Thread> threads = new ArrayList<>();
                LocalDate week = LocalDate.of(2030, 1, 7).plusWeeks(round);
                for (int i = 0; i < parallel; i++) {
                    HttpRequest q = kind.equals("room") ? booking(i, roomNumber(round + 1), "TUESDAY", 18, week)
                            : booking(round, roomNumber(i + 1), "TUESDAY", 18, week);
                    threads.add(Thread.ofVirtual().start(() -> {
                        try {
                            go.await();
                            int code = http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode();
                            (code == 200 ? ok : code == 409 ? conflict : bad).incrementAndGet();
                        } catch (Exception e) {
                            bad.incrementAndGet();
                        }
                    }));
                }
                go.countDown();
                for (Thread t : threads) t.join();
                accepted += ok.get();
                rejected += conflict.get();
                other += bad.get();
                worst = Math.max(worst, ok.intValue());
            }
            long stored;
            try (Connection c = db(); Statement s = c.createStatement()) {
                stored = one(s, "SELECT COUNT(*) FROM schedules WHERE id > " + (RECURRING + ONE_OFF));
            }
            String line = ("{\"case\":\"race-%s\",\"rounds\":%d,\"parallelRequests\":%d,\"shouldAccept\":%d,\"accepted\":%d,"
                    + "\"rowsStored\":%d,\"doubleBookings\":%d,\"rejected409\":%d,\"otherErrors\":%d,\"mostAcceptedInOneRound\":%d}")
                    .formatted(kind, rounds, parallel, rounds, accepted, stored, stored - rounds, rejected, other, worst);
            System.out.println(variant + " " + line);
            out.add(line);
        }
        resetBookings();
        return "[" + String.join(",", out) + "]";
    }

    // ---------------------------------------------------------------- output

    static void write(String[] args, String results) throws Exception {
        String cpu = Files.readAllLines(Path.of("/proc/cpuinfo")).stream().filter(l -> l.startsWith("model name"))
                .findFirst().map(l -> l.substring(l.indexOf(':') + 2)).orElse("unknown");
        String mem = Files.readAllLines(Path.of("/proc/meminfo")).get(0).replaceAll("\\s+", " ");
        String label = opts.getOrDefault("label", variant);
        String json = "{\n\"variant\":\"" + label + "\",\n\"commit\":\"" + opts.getOrDefault("commit", "unknown")
                + "\",\n\"finishedAt\":\"" + Instant.now() + "\",\n\"note\":\"Simulated users on one laptop; app, MySQL and load tool share the CPU\","
                + "\n\"hardware\":\"" + cpu + ", " + Runtime.getRuntime().availableProcessors() + " threads, " + mem + "\",\n\"dataset\":" + dataset()
                + ",\n\"appSettings\":\"" + opts.getOrDefault("app", "-Xmx512m, Hikari pool 10, Tomcat 200 threads, SQL and DEBUG logging off")
                + "\",\n\"command\":\"java bench/CremasBench.java " + String.join(" ", args)
                + "\",\n\"results\":" + results.replace("{\"case\"", "\n{\"case\"") + "\n}\n";
        Path out = Path.of(opts.getOrDefault("out", "bench/results/" + label + "-" + args[0] + ".json"));
        Files.createDirectories(out.getParent());
        Files.writeString(out, json);
        System.out.println("wrote " + out);
    }
}
