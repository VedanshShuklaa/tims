package com.college.cremas.service;

import com.college.cremas.model.*;
import com.college.cremas.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class TeacherService {
    
    @Autowired
    private TeacherRepository teacherRepository;
    
    @Autowired
    private ScheduleRepository scheduleRepository;
    
    public Teacher findById(Long id) {
        return teacherRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Teacher not found"));
    }
    
    public List<Teacher> getAllTeachers() {
        return teacherRepository.findAll();
    }
    
    public List<Schedule> getTeacherSchedules(Long teacherId) {
        Teacher teacher = findById(teacherId);
        return scheduleRepository.findByTeacher(teacher);
    }
    
    public Teacher updateTeacher(Long id, Teacher teacherDetails) {
        Teacher teacher = teacherRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Teacher not found"));
        teacher.setName(teacherDetails.getName());
        teacher.setEmail(teacherDetails.getEmail());
        teacher.setDepartment(teacherDetails.getDepartment());
        teacher.setDesignation(teacherDetails.getDesignation());
        return teacherRepository.save(teacher);
    }
}
