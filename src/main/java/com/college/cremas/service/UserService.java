package com.college.cremas.service;

import com.college.cremas.config.JwtService.AuthUser;
import com.college.cremas.dto.Requests.NewStudent;
import com.college.cremas.dto.Requests.NewTeacher;
import com.college.cremas.dto.Views.StudentView;
import com.college.cremas.dto.Views.TeacherView;
import com.college.cremas.model.Student;
import com.college.cremas.model.Teacher;
import com.college.cremas.model.User;
import com.college.cremas.repository.StudentRepository;
import com.college.cremas.repository.TeacherRepository;
import com.college.cremas.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Service
public class UserService {

    private final UserRepository users;
    private final TeacherRepository teachers;
    private final StudentRepository students;
    private final PasswordEncoder encoder;
    /** Checked when the username is unknown, so both kinds of failed login take the same time. */
    private final String dummyHash;

    public UserService(UserRepository users, TeacherRepository teachers, StudentRepository students, PasswordEncoder encoder) {
        this.users = users;
        this.teachers = teachers;
        this.students = students;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("no such user");
    }

    public Optional<User> authenticate(String username, String password) {
        Optional<User> user = users.findByUsername(username);
        boolean matches = encoder.matches(password, user.map(User::getPassword).orElse(dummyHash));
        return user.filter(u -> matches);
    }

    public TeacherView createTeacher(NewTeacher r) {
        Teacher t = fill(new Teacher(), r.name(), r.username(), r.password(), r.email(), User.Role.TEACHER);
        t.setDepartment(r.department());
        t.setDesignation(r.designation());
        teachers.save(t);
        return new TeacherView(t.getId(), t.getName(), t.getUsername(), t.getEmail(), t.getDepartment(), t.getDesignation());
    }

    public StudentView createStudent(NewStudent r) {
        Student s = fill(new Student(), r.name(), r.username(), r.password(), r.email(), User.Role.STUDENT);
        s.setBtId(r.btId());
        s.setBranch(r.branch());
        s.setSemester(r.semester());
        students.save(s);
        return new StudentView(s.getId(), s.getName(), s.getBtId(), s.getUsername(), s.getEmail(), s.getBranch(), s.getSemester());
    }

    public void deleteUser(AuthUser admin, Long id) {
        if (admin.id() == id) throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot delete your own account");
        if (!users.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        users.deleteById(id);
    }

    private <T extends User> T fill(T user, String name, String username, String password, String email, User.Role role) {
        user.setName(name);
        user.setUsername(username);
        user.setPassword(encoder.encode(password));
        user.setEmail(email);
        user.setRole(role);
        return user;
    }
}
