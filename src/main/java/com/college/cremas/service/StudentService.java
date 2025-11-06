package com.college.cremas.service;

import com.college.cremas.model.*;
import com.college.cremas.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class StudentService {
    
    @Autowired
    private StudentRepository studentRepository;
    
    @Autowired
    private ScheduleRepository scheduleRepository;
    
    @Autowired
    private ClassroomRepository classroomRepository;
    
    public Student findById(Long id) {
        return studentRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Student not found"));
    }
    
    public Optional<Student> findByBtId(String btId) {
        return studentRepository.findByBtId(btId);
    }
    
    public List<Student> getAllStudents() {
        return studentRepository.findAll();
    }
    
    public Student updateStudent(Long id, Student studentDetails) {
        Student student = studentRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Student not found"));
        student.setName(studentDetails.getName());
        student.setEmail(studentDetails.getEmail());
        student.setBranch(studentDetails.getBranch());
        student.setSemester(studentDetails.getSemester());
        return studentRepository.save(student);
    }
    
    public List<Schedule> getClassroomSchedule(String roomNumber) {
        Classroom classroom = classroomRepository.findByRoomNumber(roomNumber)
            .orElseThrow(() -> new RuntimeException("Classroom not found"));
        return scheduleRepository.findByClassroom(classroom);
    }
}
