window.onload = function() {
    if (!requireRole('STUDENT')) return;
    
    // Set default week start date to today
    const today = new Date().toISOString().split('T')[0];
    document.getElementById('weekStart').value = today;
    
    // Load teachers for dropdown
    loadTeachers();
};

// Load teachers for dropdown
async function loadTeachers() {
    const query = document.getElementById('teacherSearch').value;
    const response = await api(`/student/teachers?size=50&q=${encodeURIComponent(query)}`);
    if (!response.ok) return;
    const { items, total } = await response.json();
    const select = document.getElementById('teacherSelect');
    select.innerHTML = `<option value="">Select Teacher (${items.length} of ${total} shown)</option>`;
    items.forEach(teacher => {
        const option = document.createElement('option');
        option.value = teacher.id;
        option.textContent = `${teacher.name} (${teacher.department})`;
        select.appendChild(option);
    });
}

// Query classroom schedule
async function queryClassroom() {
    const roomNumber = document.getElementById('roomNumber').value;
    
    if (!roomNumber) {
        alert('Please enter a classroom number');
        return;
    }
    
    try {
        const response = await api(`/student/classroom/${encodeURIComponent(roomNumber)}/schedule`);
        
        if (!response.ok) {
            throw new Error('Classroom not found or no schedules available');
        }
        
        const schedules = await response.json();
        
        let html = `<h3>Schedule for Classroom ${esc(roomNumber)}</h3>`;
        
        if (schedules.length === 0) {
            html += '<p>No schedules found for this classroom.</p>';
        } else {
            // Group schedules by day
            const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
            const schedulesByDay = {};
            
            days.forEach(day => {
                schedulesByDay[day] = schedules.filter(s => s.dayOfWeek === day && !s.isCancelled);
            });
            
            days.forEach(day => {
                const daySchedules = schedulesByDay[day];
                if (daySchedules.length > 0) {
                    html += `<h4>${day}</h4>`;
                    daySchedules.forEach(schedule => {
                        html += `
                            <div class="schedule-card">
                                <h4>${esc(schedule.subject)}</h4>
                                <p><strong>Teacher:</strong> ${esc(schedule.teacher.name)}</p>
                                <p><strong>Department:</strong> ${esc(schedule.teacher.department)}</p>
                                <p><strong>Time:</strong> ${esc(schedule.startTime)} - ${esc(schedule.endTime)}</p>
                                <p><strong>Type:</strong> ${schedule.isRecurring ? 'Recurring' : 'One-week booking'}</p>
                                ${!schedule.isRecurring ? `<p><strong>Week:</strong> ${esc(schedule.weekStartDate)} to ${esc(schedule.weekEndDate)}</p>` : ''}
                            </div>
                        `;
                    });
                }
            });
            
            // Show if no active schedules
            if (html === `<h3>Schedule for Classroom ${esc(roomNumber)}</h3>`) {
                html += '<p>No active schedules found for this classroom.</p>';
            }
        }
        
        document.getElementById('classroomSchedule').innerHTML = html;
    } catch (error) {
        document.getElementById('classroomSchedule').innerHTML = `<p class="error">Error: ${esc(error.message)}</p>`;
    }
}

// Query teacher schedule
async function queryTeacher() {
    const teacherId = document.getElementById('teacherSelect').value;
    const weekStart = document.getElementById('weekStart').value;
    
    if (!teacherId) {
        alert('Please select a teacher');
        return;
    }
    
    if (!weekStart) {
        alert('Please select a week start date');
        return;
    }
    
    try {
        const response = await api(`/student/teacher/${teacherId}/schedule?weekStart=${weekStart}`);
        
        if (!response.ok) {
            throw new Error('Failed to fetch teacher schedule');
        }
        
        const schedules = await response.json();
        
        // Get teacher name from select
        const teacherSelect = document.getElementById('teacherSelect');
        const teacherName = teacherSelect.options[teacherSelect.selectedIndex].text;
        
        let html = `<h3>Schedule for ${esc(teacherName)}</h3>`;
        html += `<p><strong>Week starting:</strong> ${weekStart}</p>`;
        
        if (schedules.length === 0) {
            html += '<p>No schedules found for this teacher this week.</p>';
        } else {
            // Group schedules by day
            const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
            const schedulesByDay = {};
            
            days.forEach(day => {
                schedulesByDay[day] = schedules.filter(s => s.dayOfWeek === day && !s.isCancelled);
            });
            
            days.forEach(day => {
                const daySchedules = schedulesByDay[day];
                if (daySchedules.length > 0) {
                    html += `<h4>${day}</h4>`;
                    daySchedules.forEach(schedule => {
                        html += `
                            <div class="schedule-card">
                                <h4>${esc(schedule.subject)}</h4>
                                <p><strong>Classroom:</strong> ${esc(schedule.classroom.roomNumber)}</p>
                                <p><strong>Building:</strong> ${esc(schedule.classroom.building)}</p>
                                <p><strong>Time:</strong> ${esc(schedule.startTime)} - ${esc(schedule.endTime)}</p>
                                <p><strong>Type:</strong> ${schedule.isRecurring ? 'Recurring' : 'One-week booking'}</p>
                            </div>
                        `;
                    });
                }
            });
            
            // Show if no active schedules
            if (html === `<h3>Schedule for ${esc(teacherName)}</h3><p><strong>Week starting:</strong> ${weekStart}</p>`) {
                html += '<p>No active schedules found for this teacher this week.</p>';
            }
        }
        
        document.getElementById('teacherSchedule').innerHTML = html;
    } catch (error) {
        document.getElementById('teacherSchedule').innerHTML = `<p class="error">Error: ${esc(error.message)}</p>`;
    }
}
