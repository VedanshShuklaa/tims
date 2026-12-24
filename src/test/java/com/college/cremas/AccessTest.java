package com.college.cremas;

import com.college.cremas.config.JwtService;
import com.college.cremas.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Who may call what: every endpoint against anonymous, student, teacher and admin. */
class AccessTest extends ApiTest {

    /** method, path pattern as declared in the controller, the only role allowed (PUBLIC = anyone). */
    static final String[][] ENDPOINTS = {
        {"POST", "/api/auth/login", "PUBLIC"},
        {"POST", "/api/admin/teachers", "ADMIN"},
        {"POST", "/api/admin/students", "ADMIN"},
        {"POST", "/api/admin/students/import", "ADMIN"},
        {"POST", "/api/admin/classrooms", "ADMIN"},
        {"DELETE", "/api/admin/users/{id}", "ADMIN"},
        {"GET", "/api/admin/teachers", "ADMIN"},
        {"GET", "/api/admin/students", "ADMIN"},
        {"GET", "/api/admin/classrooms", "ADMIN"},
        {"GET", "/api/admin/audit", "ADMIN"},
        {"POST", "/api/teacher/{teacherId}/schedule", "TEACHER"},
        {"PUT", "/api/teacher/schedule/{scheduleId}/cancel", "TEACHER"},
        {"GET", "/api/teacher/{teacherId}/schedule", "TEACHER"},
        {"GET", "/api/teacher/classroom/{roomNumber}/availability", "TEACHER"},
        {"GET", "/api/teacher/free-rooms", "TEACHER"},
        {"GET", "/api/student/classroom/{roomNumber}/schedule", "STUDENT"},
        {"GET", "/api/student/teacher/{teacherId}/schedule", "STUDENT"},
        {"GET", "/api/student/teachers", "STUDENT"},
    };

    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    static Stream<Arguments4> matrix() {
        return Arrays.stream(ENDPOINTS).flatMap(e -> Stream.of("ANONYMOUS", "STUDENT", "TEACHER", "ADMIN")
            .map(caller -> new Arguments4(e[0], e[1], e[2], caller)));
    }

    record Arguments4(String method, String path, String allowed, String caller) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("matrix")
    void onlyTheRightRoleGetsIn(Arguments4 a) {
        String path = a.path.replace("{teacherId}", "" + teacherId).replace("{roomNumber}", "A-1")
            .replace("{scheduleId}", "999999").replace("{id}", "999999");
        String token = switch (a.caller) {
            case "STUDENT" -> student;
            case "TEACHER" -> teacher;
            case "ADMIN" -> admin;
            default -> null;
        };
        int status = send(a.method, path, token, null).status();
        if (a.allowed.equals("PUBLIC") || a.allowed.equals(a.caller)) {
            // Let through. The empty request may still be refused as invalid (400), unsupported (415) or not found (404).
            assertThat(status).isIn(200, 400, 404, 415);
        } else {
            assertThat(status).isEqualTo(a.caller.equals("ANONYMOUS") ? 401 : 403);
        }
    }

    @Test
    void theListAboveCoversEveryEndpoint() {
        Set<String> declared = mappings.getHandlerMethods().keySet().stream()
            .flatMap(m -> m.getPatternValues().stream().filter(p -> p.startsWith("/api"))
                .flatMap(p -> m.getMethodsCondition().getMethods().stream().map(method -> method + " " + p)))
            .collect(Collectors.toCollection(TreeSet::new));
        Set<String> listed = Arrays.stream(ENDPOINTS).map(e -> e[0] + " " + e[1]).collect(Collectors.toCollection(TreeSet::new));
        assertThat(listed).isEqualTo(declared);
    }

    @ParameterizedTest
    @CsvSource({"POST,/api/auth/setup-admin", "GET,/api/auth/verify-admin", "GET,/anything-else"})
    void removedAndUnknownPathsAreClosed(String method, String path) {
        assertThat(send(method, path, null, null).status()).isEqualTo(401);
        assertThat(send(method, path, admin, null).status()).isEqualTo(403);
    }

    @ParameterizedTest
    @CsvSource({"/", "/index.html", "/admin.html", "/teacher.html", "/student.html", "/js/common.js", "/css/style.css"})
    void pagesLoadWithoutLogin(String path) {
        assertThat(get(path, null).status()).isEqualTo(200);
    }

    @ParameterizedTest
    @CsvSource({"admin1,ADMIN,/api/admin/students", "teacher1,TEACHER,/api/teacher/classroom/A-1/availability?weekStart=2031-01-06", "student1,STUDENT,/api/student/teachers"})
    void loginReturnsAWorkingToken(String username, String role, String path) {
        Reply r = send("POST", "/api/auth/login", null, Map.of("username", username, "password", PASSWORD));
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().get("role").asText()).isEqualTo(role);
        assertThat(get(path, r.body().get("token").asText()).status()).isEqualTo(200);
    }

    @ParameterizedTest
    @CsvSource({"teacher1,wrong-password", "nobody,test-password"})
    void badLoginIsRefused(String username, String password) {
        assertThat(send("POST", "/api/auth/login", null, Map.of("username", username, "password", password)).status()).isEqualTo(401);
    }

    @Test
    void forgedAndExpiredTokensAreRefused() {
        User u = new User();
        u.setId(adminId);
        u.setUsername("admin1");
        u.setRole(User.Role.ADMIN);
        String otherKey = new JwtService("another-secret-another-secret-another", 60).issue(u);
        String expired = new JwtService("test-only-secret-test-only-secret-0000", -1).issue(u);
        String[] parts = student.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1])).replace("STUDENT", "ADMIN");
        String promoted = parts[0] + "." + b64(payload) + "." + parts[2];
        String unsigned = b64("{\"alg\":\"none\"}") + "." + b64(payload) + ".";
        for (String bad : new String[]{otherKey, expired, promoted, unsigned, "garbage"}) {
            assertThat(get("/api/admin/students", bad).status()).isEqualTo(401);
        }
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
