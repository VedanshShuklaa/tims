package com.college.cremas.controller;

import com.college.cremas.config.JwtService.AuthUser;
import com.college.cremas.dto.Requests.*;
import com.college.cremas.dto.Views.*;
import com.college.cremas.model.BookingAudit;
import com.college.cremas.model.Classroom;
import com.college.cremas.repository.*;
import com.college.cremas.service.StudentImportService;
import com.college.cremas.service.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserService users;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final ClassroomRepository classrooms;
    private final BookingAuditRepository audit;
    private final StudentImportService studentImport;

    public AdminController(UserService users, TeacherRepository teachers, StudentRepository students,
                           ClassroomRepository classrooms, BookingAuditRepository audit, StudentImportService studentImport) {
        this.users = users;
        this.teachers = teachers;
        this.students = students;
        this.classrooms = classrooms;
        this.audit = audit;
        this.studentImport = studentImport;
    }

    @PostMapping("/teachers")
    public TeacherView addTeacher(@Valid @RequestBody NewTeacher teacher) {
        return users.createTeacher(teacher);
    }

    @PostMapping("/students")
    public StudentView addStudent(@Valid @RequestBody NewStudent student) {
        return users.createStudent(student);
    }

    @PostMapping(value = "/students/import", consumes = "text/csv")
    public ImportResult importStudents(@RequestBody String csv) {
        return studentImport.run(csv);
    }

    @DeleteMapping("/users/{id}")
    public Map<String, String> deleteUser(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        users.deleteUser(me, id);
        return Map.of("message", "User deleted successfully");
    }

    @GetMapping("/teachers")
    public PageResponse<TeacherView> teachers(@RequestParam(defaultValue = "") String q,
                                              @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(teachers.search(Lists.prefix(q), Lists.page(page, size)));
    }

    @GetMapping("/students")
    public PageResponse<StudentView> students(@RequestParam(defaultValue = "") String q,
                                              @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        Pageable p = Lists.page(page, size);
        return PageResponse.of(q.isBlank() ? students.findPage(p) : students.search(Lists.prefix(q), p));
    }

    @PostMapping("/classrooms")
    public Classroom addClassroom(@Valid @RequestBody NewClassroom r) {
        Classroom c = new Classroom();
        c.setRoomNumber(r.roomNumber());
        c.setBuilding(r.building());
        c.setCapacity(r.capacity());
        c.setType(r.type());
        return classrooms.save(c);
    }

    @GetMapping("/classrooms")
    public PageResponse<Classroom> classrooms(@RequestParam(defaultValue = "") String q,
                                              @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(classrooms.search(Lists.prefix(q), Lists.page(page, size)));
    }

    @GetMapping("/audit")
    public PageResponse<BookingAudit> audit(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        Pageable p = Lists.page(page, size);
        return PageResponse.of(audit.findAll(PageRequest.of(p.getPageNumber(), p.getPageSize(), Sort.by("id").descending())));
    }
}
