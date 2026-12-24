package com.college.cremas.service;

import com.college.cremas.config.JwtService.AuthUser;
import com.college.cremas.dto.Requests.Booking;
import com.college.cremas.dto.Views.AvailabilitySlot;
import com.college.cremas.dto.Views.ScheduleView;
import com.college.cremas.model.BookingAudit;
import com.college.cremas.model.Classroom;
import com.college.cremas.model.Schedule;
import com.college.cremas.model.Schedule.DayOfWeek;
import com.college.cremas.model.Teacher;
import com.college.cremas.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ScheduleService {

    private static final LocalDate FOREVER = LocalDate.of(9999, 12, 31);

    private final ScheduleRepository schedules;
    private final ClassroomRepository classrooms;
    private final TeacherRepository teachers;
    private final BookingAuditRepository audit;

    public ScheduleService(ScheduleRepository schedules, ClassroomRepository classrooms,
                           TeacherRepository teachers, BookingAuditRepository audit) {
        this.schedules = schedules;
        this.classrooms = classrooms;
        this.teachers = teachers;
        this.audit = audit;
    }

    /**
     * Books a slot if both the room and the teacher are free.
     *
     * The row locks make "check, then insert" safe: a second request for the same room or teacher waits here until
     * the first one has committed, and then sees its booking. Every booking locks the room first and the teacher
     * second, so two bookings can never each hold what the other needs (no deadlock). READ_COMMITTED makes the
     * checks after the lock read the latest committed rows rather than an older snapshot.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ScheduleView book(AuthUser user, Booking request) {
        Classroom room = classrooms.findForBooking(request.classroomNumber()).orElseThrow(() -> notFound("Classroom not found"));
        Teacher teacher = teachers.findForBooking(user.id()).orElseThrow(() -> notFound("Teacher not found"));

        // A one-week booking matters on one date. A weekly one must not hit any booking from today onwards.
        DayOfWeek day = request.dayOfWeek();
        LocalDate from = request.isRecurring() ? LocalDate.now() : dateOf(day, request.weekStartDate());
        LocalDate to = request.isRecurring() ? FOREVER : from;
        if (schedules.countRoomConflicts(room.getId(), day, request.startTime(), request.endTime(), from, to) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Classroom is already booked at that time");
        }
        if (schedules.countTeacherConflicts(teacher.getId(), day, request.startTime(), request.endTime(), from, to) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have a class at that time");
        }

        Schedule s = new Schedule();
        s.setTeacher(teacher);
        s.setClassroom(room);
        s.setDayOfWeek(day);
        s.setStartTime(request.startTime());
        s.setEndTime(request.endTime());
        s.setSubject(request.subject());
        s.setIsRecurring(request.isRecurring());
        s.setIsCancelled(false);
        if (!request.isRecurring()) {
            s.setWeekStartDate(request.weekStartDate());
            s.setWeekEndDate(request.weekStartDate().plusDays(6));
        }
        schedules.save(s);
        audit.save(new BookingAudit(s.getId(), "BOOKED", user.username(), describe(s)));
        return ScheduleView.of(s);
    }

    @Transactional
    public void cancel(AuthUser user, Long scheduleId) {
        Schedule s = schedules.findById(scheduleId).orElseThrow(() -> notFound("Schedule not found"));
        if (s.getTeacher().getId() != user.id()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only cancel your own bookings");
        }
        if (s.getIsCancelled()) return;
        s.setIsCancelled(true);
        audit.save(new BookingAudit(s.getId(), "CANCELLED", user.username(), describe(s)));
    }

    /** One query for the whole week; the original ran one per day plus one per teacher found. */
    public List<AvailabilitySlot> availability(String roomNumber, LocalDate weekStart) {
        Map<DayOfWeek, List<ScheduleView>> byDay = orCheckRoom(roomNumber, schedules.findForRoom(roomNumber, weekStart, weekStart.plusDays(6)))
            .stream().collect(Collectors.groupingBy(ScheduleView::dayOfWeek));
        List<AvailabilitySlot> slots = new ArrayList<>();
        for (DayOfWeek day : DayOfWeek.values()) {
            List<ScheduleView> booked = byDay.getOrDefault(day, List.of());
            if (booked.isEmpty()) slots.add(new AvailabilitySlot(day, "09:00", "17:00", true, null, null));
            booked.stream().sorted(Comparator.comparing(ScheduleView::startTime)).forEach(s -> slots.add(new AvailabilitySlot(
                day, s.startTime().toString(), s.endTime().toString(), false, s.teacher().name(), s.subject())));
        }
        return slots;
    }

    public List<ScheduleView> roomSchedule(String roomNumber) {
        return orCheckRoom(roomNumber, schedules.findForRoom(roomNumber));
    }

    public List<ScheduleView> teacherWeek(Long teacherId, LocalDate weekStart) {
        List<ScheduleView> found = schedules.findForTeacher(teacherId, weekStart, weekStart.plusDays(6));
        if (found.isEmpty() && !teachers.existsById(teacherId)) throw notFound("Teacher not found");
        return found;
    }

    public Page<Classroom> freeRooms(LocalDate date, LocalTime start, LocalTime end, int minCapacity, Pageable page) {
        if (date.getDayOfWeek() == java.time.DayOfWeek.SUNDAY || !start.isBefore(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose Monday to Saturday, with start before end");
        }
        return classrooms.findFree(date, DayOfWeek.valueOf(date.getDayOfWeek().name()), start, end, minCapacity, page);
    }

    /** The first `day` on or after weekStart. Same rule as the occurs_on column in the V2 migration. */
    static LocalDate dateOf(DayOfWeek day, LocalDate weekStart) {
        return weekStart.plusDays(Math.floorMod(day.ordinal() - weekStart.getDayOfWeek().ordinal(), 7));
    }

    /** An empty result usually means "no bookings"; only then is it worth a query to see if the room exists. */
    private List<ScheduleView> orCheckRoom(String roomNumber, List<ScheduleView> found) {
        if (found.isEmpty() && !classrooms.existsByRoomNumber(roomNumber)) throw notFound("Classroom not found");
        return found;
    }

    private static String describe(Schedule s) {
        return s.getClassroom().getRoomNumber() + " " + s.getDayOfWeek() + " " + s.getStartTime() + "-" + s.getEndTime()
            + (s.getIsRecurring() ? " weekly" : " week of " + s.getWeekStartDate());
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
