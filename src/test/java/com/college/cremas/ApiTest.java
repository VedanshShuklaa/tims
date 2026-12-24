package com.college.cremas;

import com.college.cremas.config.JwtService;
import com.college.cremas.model.User;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

/** Starts the real application on a random port against a real MySQL. See application.properties in src/test/resources. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class ApiTest {

    static final String PASSWORD = "test-password";
    static final String MONDAY = "2031-01-06";
    static final HttpClient HTTP = HttpClient.newHttpClient();
    static String passwordHash;

    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    @Autowired JwtService jwt;
    @Autowired PasswordEncoder encoder;

    String admin, teacher, otherTeacher, student;
    long teacherId, otherTeacherId, studentId, adminId;

    @BeforeEach
    void resetData() {
        if (passwordHash == null) passwordHash = encoder.encode(PASSWORD);
        for (String table : new String[]{"booking_audit", "schedules", "students", "teachers", "users", "classrooms"}) db.update("DELETE FROM " + table);
        adminId = addUser("admin1", User.Role.ADMIN);
        teacherId = addTeacher("teacher1");
        otherTeacherId = addTeacher("teacher2");
        studentId = addUser("student1", User.Role.STUDENT);
        db.update("INSERT INTO students(id, bt_id, branch, semester) VALUES (?, 'BT1', 'CSE', 5)", studentId);
        db.update("INSERT INTO classrooms(room_number, building, capacity, type) VALUES ('A-1','Block A',60,'CLASSROOM'), ('A-2','Block A',120,'LAB')");
        admin = token(adminId, "admin1", User.Role.ADMIN);
        teacher = token(teacherId, "teacher1", User.Role.TEACHER);
        otherTeacher = token(otherTeacherId, "teacher2", User.Role.TEACHER);
        student = token(studentId, "student1", User.Role.STUDENT);
    }

    long addUser(String username, User.Role role) {
        db.update("INSERT INTO users(username, password, role, name, email) VALUES (?,?,?,?,?)", username, passwordHash, role.name(), "Name " + username, username + "@example.edu");
        return db.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
    }

    long addTeacher(String username) {
        long id = addUser(username, User.Role.TEACHER);
        db.update("INSERT INTO teachers(id, department, designation) VALUES (?, 'CSE', 'Professor')", id);
        return id;
    }

    String token(long id, String username, User.Role role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRole(role);
        return jwt.issue(u);
    }

    record Reply(int status, String text, JsonNode body) {}

    Reply send(String method, String path, String token, Object body) {
        return send(method, path, token, "application/json", body == null ? "" : body instanceof String s ? s : write(body));
    }

    Reply send(String method, String path, String token, String contentType, String body) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).header("Content-Type", contentType)
            .method(method, body.isEmpty() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) b.header("Authorization", "Bearer " + token);
        try {
            HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
            boolean isJson = r.headers().firstValue("Content-Type").orElse("").contains("json");
            return new Reply(r.statusCode(), r.body(), isJson ? json.readTree(r.body()) : null);
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    Reply get(String path, String token) {
        return send("GET", path, token, null);
    }

    static Map<String, Object> weekly(String room, String day, String start, String end) {
        return Map.of("classroomNumber", room, "dayOfWeek", day, "startTime", start, "endTime", end, "subject", "Maths", "isRecurring", true);
    }

    static Map<String, Object> once(String room, String day, String start, String end, String weekStart) {
        return Map.of("classroomNumber", room, "dayOfWeek", day, "startTime", start, "endTime", end, "subject", "Maths",
            "isRecurring", false, "weekStartDate", weekStart);
    }

    Reply book(Map<String, Object> request) {
        return send("POST", "/api/teacher/" + teacherId + "/schedule", teacher, request);
    }

    Reply bookAsOther(Map<String, Object> request) {
        return send("POST", "/api/teacher/" + otherTeacherId + "/schedule", otherTeacher, request);
    }
}
