package com.college.cremas;

import com.college.cremas.config.FirstAdmin;
import com.college.cremas.model.User;
import com.college.cremas.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminTest extends ApiTest {

    @Autowired UserRepository users;
    @Value("${spring.datasource.url}") String url;
    @Value("${spring.datasource.username}") String dbUser;
    @Value("${spring.datasource.password}") String dbPassword;

    static Map<String, Object> newStudent(String username, String btId) {
        return Map.of("name", "Asha", "btId", btId, "username", username, "password", "long-enough", "email", "a@example.edu", "branch", "CSE", "semester", 3);
    }

    @Test
    void createsPeopleAndRoomsWithoutReturningPasswords() {
        Reply s = send("POST", "/api/admin/students", admin, newStudent("asha", "BT2"));
        assertThat(s.status()).isEqualTo(200);
        assertThat(s.text()).doesNotContain("password").doesNotContain("$2a$");
        assertThat(send("POST", "/api/auth/login", null, Map.of("username", "asha", "password", "long-enough")).status()).isEqualTo(200);
        assertThat(send("POST", "/api/admin/teachers", admin, Map.of("name", "T", "username", "newt", "password", "long-enough", "department", "ECE")).status()).isEqualTo(200);
        assertThat(send("POST", "/api/admin/classrooms", admin, Map.of("roomNumber", "B-1", "capacity", 40, "type", "LAB")).status()).isEqualTo(200);
    }

    @Test
    void duplicatesAndBadValuesAreRefused() {
        assertThat(send("POST", "/api/admin/students", admin, newStudent("student1", "BT2")).status()).isEqualTo(409);
        assertThat(send("POST", "/api/admin/classrooms", admin, Map.of("roomNumber", "A-1", "capacity", 40, "type", "LAB")).status()).isEqualTo(409);
        assertThat(send("POST", "/api/admin/teachers", admin, Map.of("name", "T", "username", "x", "password", "short")).status()).isEqualTo(400);
    }

    @Test
    void callerCannotChooseIdOrRole() {
        // With the original code, sending an existing id here overwrote that user.
        String body = "{\"id\":" + adminId + ",\"role\":\"ADMIN\",\"name\":\"X\",\"username\":\"sneaky\",\"password\":\"long-enough\"}";
        send("POST", "/api/admin/teachers", admin, body);
        assertThat(db.queryForObject("SELECT username FROM users WHERE id = ?", String.class, adminId)).isEqualTo("admin1");
        assertThat(db.queryForList("SELECT role FROM users WHERE username = 'sneaky'", String.class)).isEqualTo(List.of("TEACHER"));
    }

    @Test
    void deleteRules() {
        assertThat(send("DELETE", "/api/admin/users/" + studentId, admin, null).status()).isEqualTo(200);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM students", Integer.class)).isZero();
        assertThat(send("DELETE", "/api/admin/users/" + studentId, admin, null).status()).isEqualTo(404);
        assertThat(send("DELETE", "/api/admin/users/" + adminId, admin, null).status()).isEqualTo(409);
        book(weekly("A-1", "MONDAY", "10:00", "11:00"));
        assertThat(send("DELETE", "/api/admin/users/" + teacherId, admin, null).status()).isEqualTo(409);
    }

    @Test
    void listsArePagedAndSearchable() {
        for (int i = 0; i < 25; i++) send("POST", "/api/admin/classrooms", admin, Map.of("roomNumber", "C-" + i, "capacity", 40, "type", "LAB"));
        JsonNode page = get("/api/admin/classrooms?page=1&size=20", admin).body();
        assertThat(page.get("items")).hasSize(7);
        assertThat(page.get("total").asInt()).isEqualTo(27);
        assertThat(get("/api/admin/classrooms?size=100000", admin).body().get("size").asInt()).isEqualTo(100);
        assertThat(get("/api/admin/students?q=bt1", admin).body().get("total").asInt()).isEqualTo(1);
        assertThat(get("/api/admin/students", admin).body().get("total").asInt()).isEqualTo(1);
        assertThat(get("/api/admin/teachers?q=teacher2", admin).body().at("/items/0/id").asLong()).isEqualTo(otherTeacherId);
        assertThat(get("/api/student/teachers?q=%25", student).body().get("total").asInt()).isZero(); // % is literal, not a wildcard
        for (String room : List.of("X_1", "XY1", "X!1")) send("POST", "/api/admin/classrooms", admin, Map.of("roomNumber", room, "capacity", 40, "type", "LAB"));
        assertThat(get("/api/admin/classrooms?q=X_", admin).body().get("total").asInt()).isEqualTo(1);
        assertThat(get("/api/admin/classrooms?q=X!", admin).body().get("total").asInt()).isEqualTo(1);
    }

    @Test
    void csvImportSavesGoodRowsAndExplainsBadOnes() {
        String csv = """
            name,btId,username,password,email,branch,semester
            "Rao, Kiran",BT10,kiran,long-enough,k@example.edu,CSE,3
            Mina,BT11,mina,short,m@example.edu,CSE,3
            Omar,BT12,omar,long-enough,o@example.edu,CSE,three
            Copy,BT1,copy,long-enough,c@example.edu,CSE,3
            Too,few
            Lena,BT13,lena,long-enough,l@example.edu,ECE,4
            """;
        Reply r = send("POST", "/api/admin/students/import", admin, "text/csv", csv);
        assertThat(r.body().get("imported").asInt()).isEqualTo(2);
        assertThat(r.body().get("errors")).extracting(e -> e.get("row").asInt()).containsExactly(3, 4, 5, 6);
        assertThat(db.queryForObject("SELECT name FROM users WHERE username = 'kiran'", String.class)).isEqualTo("Rao, Kiran");
        assertThat(send("POST", "/api/admin/students/import", admin, "text/csv", "wrong,header\n").status()).isEqualTo(400);
    }

    @Test
    void firstAdminIsCreatedOnceAndNeverReset() {
        db.update("DELETE FROM users WHERE id = ?", adminId);
        assertThatThrownBy(() -> new FirstAdmin(users, encoder, "root", "short").run(null)).isInstanceOf(IllegalStateException.class);
        new FirstAdmin(users, encoder, "", "").run(null);
        assertThat(users.existsByRole(User.Role.ADMIN)).isFalse();
        new FirstAdmin(users, encoder, "root", "first-long-password").run(null);
        new FirstAdmin(users, encoder, "root", "second-long-password").run(null);
        assertThat(encoder.matches("first-long-password", users.findByUsername("root").orElseThrow().getPassword())).isTrue();
    }

    /** A database made by the original version must upgrade in place without losing rows. */
    @Test
    void originalDatabaseUpgrades() {
        db.execute("DROP DATABASE IF EXISTS cremas_test_legacy");
        db.execute("CREATE DATABASE cremas_test_legacy");
        try {
            DriverManagerDataSource legacy = new DriverManagerDataSource(url.replaceFirst("/cremas_test", "/cremas_test_legacy"), dbUser, dbPassword);
            Flyway.configure().dataSource(legacy).target("1").load().migrate(); // V1 is the original schema
            JdbcTemplate old = new JdbcTemplate(legacy);
            old.execute("DROP TABLE flyway_schema_history"); // the original version had no Flyway
            old.update("INSERT INTO users(id, username, password, role) VALUES (1, 't', 'x', 'TEACHER')");
            old.update("INSERT INTO teachers(id) VALUES (1)");
            old.update("INSERT INTO classrooms(id, room_number) VALUES (1, 'A-1')");
            old.update("INSERT INTO schedules(teacher_id, classroom_id, day_of_week, is_recurring, is_cancelled, week_start_date) VALUES (1,1,'WEDNESDAY',0,0,'2031-01-06'), (1,1,'MONDAY',1,0,NULL)");

            Flyway.configure().dataSource(legacy).baselineOnMigrate(true).baselineVersion("1").load().migrate();
            assertThat(old.queryForList("SELECT occurs_on FROM schedules ORDER BY id", LocalDate.class)).containsExactly(LocalDate.of(2031, 1, 8), null);
        } finally {
            db.execute("DROP DATABASE cremas_test_legacy");
        }
    }
}
