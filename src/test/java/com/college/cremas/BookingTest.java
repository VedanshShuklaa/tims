package com.college.cremas;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

class BookingTest extends ApiTest {

    // ---- overlap rules ----

    @ParameterizedTest(name = "10:00-11:00 is taken; {0}-{1} gives {2}")
    @CsvSource({"10:00,11:00,409", "10:30,11:30,409", "09:30,10:01,409", "10:15,10:45,409", "09:00,12:00,409", "09:00,10:00,200", "11:00,12:00,200"})
    void roomOverlapByTime(String start, String end, int expected) {
        assertThat(book(once("A-1", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(200);
        assertThat(bookAsOther(once("A-1", "MONDAY", start, end, MONDAY)).status()).isEqualTo(expected);
    }

    @Test
    void teacherCannotBeInTwoRooms() {
        assertThat(book(once("A-1", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(200);
        assertThat(book(once("A-2", "MONDAY", "10:30", "11:30", MONDAY)).status()).isEqualTo(409);
        assertThat(book(once("A-2", "TUESDAY", "10:30", "11:30", MONDAY)).status()).isEqualTo(200);
    }

    @Test
    void weeklyBookingBlocksEveryFutureWeek() {
        assertThat(book(weekly("A-1", "MONDAY", "10:00", "11:00")).status()).isEqualTo(200);
        assertThat(bookAsOther(once("A-1", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(409);
        assertThat(bookAsOther(weekly("A-1", "MONDAY", "10:00", "11:00")).status()).isEqualTo(409);
        assertThat(bookAsOther(weekly("A-1", "TUESDAY", "10:00", "11:00")).status()).isEqualTo(200);
    }

    @Test
    void weeklyBookingIsRefusedByAFutureOneOffButNotByAPastOne() {
        assertThat(book(once("A-1", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(200);
        assertThat(bookAsOther(weekly("A-1", "MONDAY", "10:00", "11:00")).status()).isEqualTo(409);
        assertThat(book(once("A-1", "TUESDAY", "10:00", "11:00", "2020-01-06")).status()).isEqualTo(200);
        assertThat(bookAsOther(weekly("A-1", "TUESDAY", "10:00", "11:00")).status()).isEqualTo(200);
    }

    @Test
    void differentWeeksDoNotClash() {
        assertThat(book(once("A-1", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(200);
        assertThat(bookAsOther(once("A-1", "MONDAY", "10:00", "11:00", "2031-01-13")).status()).isEqualTo(200);
    }

    @Test
    void weekStartingMidWeekIsComparedByRealDate() {
        // The week starting Wednesday 8 Jan contains Monday 13 Jan, not Monday 6 Jan.
        assertThat(book(once("A-1", "MONDAY", "10:00", "11:00", "2031-01-08")).status()).isEqualTo(200);
        assertThat(bookAsOther(once("A-1", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(200);
        assertThat(bookAsOther(once("A-1", "MONDAY", "10:00", "11:00", "2031-01-13")).status()).isEqualTo(409);
    }

    @Test
    void cancelledBookingFreesTheSlot() {
        long id = book(weekly("A-1", "MONDAY", "10:00", "11:00")).body().get("id").asLong();
        assertThat(send("PUT", "/api/teacher/schedule/" + id + "/cancel", teacher, null).status()).isEqualTo(200);
        assertThat(bookAsOther(weekly("A-1", "MONDAY", "10:00", "11:00")).status()).isEqualTo(200);
    }

    @Test
    void sqlDateColumnAgreesWithTheJavaRule() {
        for (int offset = 0; offset < 7; offset++) {
            LocalDate start = LocalDate.parse(MONDAY).plusDays(offset);
            for (String day : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")) {
                assertThat(book(once("A-1", day, "10:00", "11:00", start.toString())).status()).isIn(200, 409);
                LocalDate stored = db.queryForObject("SELECT occurs_on FROM schedules ORDER BY id DESC LIMIT 1", LocalDate.class);
                assertThat(stored.getDayOfWeek().name()).isEqualTo(day);
                assertThat(stored).isBetween(start, start.plusDays(6));
                db.update("DELETE FROM schedules");
            }
        }
    }

    // ---- races ----

    @Test
    void fiftySimultaneousRequestsForOneRoomGiveOneBooking() throws Exception {
        List<String> tokens = new ArrayList<>();
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            ids.add(addTeacher("racer" + i));
            tokens.add(token(ids.get(i), "racer" + i, com.college.cremas.model.User.Role.TEACHER));
        }
        assertOneWinner(i -> send("POST", "/api/teacher/" + ids.get(i) + "/schedule", tokens.get(i), once("A-1", "MONDAY", "10:00", "11:00", MONDAY)));
    }

    @Test
    void fiftySimultaneousRequestsByOneTeacherGiveOneBooking() throws Exception {
        for (int i = 0; i < 50; i++) db.update("INSERT INTO classrooms(room_number, building, capacity, type) VALUES (?, 'R', 30, 'LAB')", "R-" + i);
        assertOneWinner(i -> book(i % 2 == 0 ? once("R-" + i, "MONDAY", "10:00", "11:00", MONDAY) : weekly("R-" + i, "MONDAY", "10:30", "11:30")));
    }

    private void assertOneWinner(IntFunction<Reply> request) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(50);
        try {
            List<CompletableFuture<Integer>> all = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                int n = i;
                all.add(CompletableFuture.supplyAsync(() -> request.apply(n).status(), pool));
            }
            List<Integer> codes = all.stream().map(CompletableFuture::join).toList();
            assertThat(codes).containsOnly(200, 409);
            assertThat(codes.stream().filter(c -> c == 200)).hasSize(1);
            assertThat(db.queryForObject("SELECT COUNT(*) FROM schedules", Integer.class)).isEqualTo(1);
        } finally {
            pool.shutdown();
        }
    }

    // ---- ownership and validation ----

    @Test
    void teacherCannotTouchAnotherTeachersBookings() {
        long id = book(weekly("A-1", "MONDAY", "10:00", "11:00")).body().get("id").asLong();
        assertThat(send("PUT", "/api/teacher/schedule/" + id + "/cancel", otherTeacher, null).status()).isEqualTo(403);
        assertThat(send("POST", "/api/teacher/" + teacherId + "/schedule", otherTeacher, weekly("A-2", "MONDAY", "12:00", "13:00")).status()).isEqualTo(403);
        assertThat(get("/api/teacher/" + teacherId + "/schedule?weekStart=" + MONDAY, otherTeacher).status()).isEqualTo(403);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM schedules WHERE is_cancelled = 0", Integer.class)).isEqualTo(1);
    }

    @Test
    void invalidBookingsAreExplained() {
        assertThat(book(once("A-1", "MONDAY", "11:00", "10:00", MONDAY)).body().get("message").asText()).isEqualTo("startTime must be before endTime");
        assertThat(book(once("NOPE", "MONDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(404);
        assertThat(book(once("A-1", "SUNDAY", "10:00", "11:00", MONDAY)).status()).isEqualTo(400);
        Map<String, Object> noWeek = new HashMap<>(once("A-1", "MONDAY", "10:00", "11:00", MONDAY));
        noWeek.remove("weekStartDate");
        assertThat(book(noWeek).body().get("message").asText()).isEqualTo("weekStartDate is required for a one-week booking");
    }

    // ---- reading schedules ----

    @Test
    void schedulesShowActiveBookingsInTheShapeThePagesUse() {
        book(weekly("A-1", "MONDAY", "10:00", "11:00"));
        book(once("A-1", "TUESDAY", "10:00", "11:00", MONDAY));
        long cancelled = book(once("A-1", "FRIDAY", "10:00", "11:00", MONDAY)).body().get("id").asLong();
        send("PUT", "/api/teacher/schedule/" + cancelled + "/cancel", teacher, null);

        Reply room = get("/api/student/classroom/A-1/schedule", student);
        assertThat(room.body()).hasSize(2);
        JsonNode first = room.body().get(0);
        assertThat(first.at("/teacher/name").asText()).isEqualTo("Name teacher1");
        assertThat(first.at("/classroom/roomNumber").asText()).isEqualTo("A-1");
        assertThat(first.get("isRecurring").asBoolean()).isTrue();
        assertThat(room.text()).doesNotContain("password").doesNotContain("$2a$");

        assertThat(get("/api/student/teacher/" + teacherId + "/schedule?weekStart=" + MONDAY, student).body()).hasSize(2);
        assertThat(get("/api/student/teacher/" + teacherId + "/schedule?weekStart=2031-01-13", student).body()).hasSize(1);
        assertThat(get("/api/student/classroom/NOPE/schedule", student).status()).isEqualTo(404);
        assertThat(get("/api/student/teacher/999999/schedule?weekStart=" + MONDAY, student).status()).isEqualTo(404);
    }

    @Test
    void availabilityListsBookedSlotsAndFreeDays() {
        book(once("A-1", "TUESDAY", "10:00", "11:00", MONDAY));
        JsonNode slots = get("/api/teacher/classroom/A-1/availability?weekStart=" + MONDAY, teacher).body();
        assertThat(slots).hasSize(6);
        assertThat(slots.get(0).get("isAvailable").asBoolean()).isTrue();
        assertThat(slots.get(1).get("isAvailable").asBoolean()).isFalse();
        assertThat(slots.get(1).get("teacherName").asText()).isEqualTo("Name teacher1");
        // Asking from a Wednesday still finds the Tuesday inside those seven days.
        assertThat(get("/api/teacher/classroom/A-1/availability?weekStart=2031-01-01", teacher).body().get(1).get("isAvailable").asBoolean()).isFalse();
    }

    @Test
    void freeRoomsRespectBookingsAndCapacity() {
        book(weekly("A-1", "MONDAY", "10:00", "11:00"));
        String at = "/api/teacher/free-rooms?date=" + MONDAY;
        assertThat(get(at + "&start=10:30&end=11:30", teacher).body().at("/items/0/roomNumber").asText()).isEqualTo("A-2");
        assertThat(get(at + "&start=11:00&end=12:00", teacher).body().get("total").asInt()).isEqualTo(2);
        assertThat(get(at + "&start=11:00&end=12:00&minCapacity=100", teacher).body().get("total").asInt()).isEqualTo(1);
        assertThat(get(at + "&start=12:00&end=11:00", teacher).status()).isEqualTo(400);
    }

    @Test
    void everyChangeIsInTheAuditTrailAndRefusedOnesAreNot() {
        long id = book(weekly("A-1", "MONDAY", "10:00", "11:00")).body().get("id").asLong();
        bookAsOther(weekly("A-1", "MONDAY", "10:00", "11:00"));
        send("PUT", "/api/teacher/schedule/" + id + "/cancel", teacher, null);
        JsonNode items = get("/api/admin/audit", admin).body().get("items");
        assertThat(items).hasSize(2);
        assertThat(items.get(0).get("action").asText()).isEqualTo("CANCELLED");
        assertThat(items.get(1).get("action").asText()).isEqualTo("BOOKED");
        assertThat(items.get(1).get("actor").asText()).isEqualTo("teacher1");
    }
}
