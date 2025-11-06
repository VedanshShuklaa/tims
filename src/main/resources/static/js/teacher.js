const API_URL = 'http://localhost:8080/api';
let currentUser = null;

// Check authentication
window.onload = function() {
    const userStr = sessionStorage.getItem('user');
    if (!userStr) {
        window.location.href = 'index.html';
        return;
    }
    
    currentUser = JSON.parse(userStr);
    if (currentUser.role !== 'TEACHER') {
        alert('Unauthorized access');
        window.location.href = 'index.html';
        return;
    }
    
    document.getElementById('userInfo').innerHTML = `
        <strong>${currentUser.name}</strong><br>
        <small>${currentUser.username}</small>
    `;
    
    // Set default week start date to today
    const today = new Date().toISOString().split('T')[0];
    document.getElementById('weekStartDate').value = today;
    document.getElementById('queryWeekStart').value = today;
    document.getElementById('weekStartSchedule').value = today;
    
    // Toggle week date field based on recurring checkbox
    document.getElementById('isRecurring').addEventListener('change', function() {
        const weekDateContainer = document.getElementById('weekDateContainer');
        weekDateContainer.style.display = this.checked ? 'none' : 'block';
    });
    
    loadMySchedule();
};

function logout() {
    sessionStorage.removeItem('user');
    window.location.href = 'index.html';
}

function showSection(section) {
    document.querySelectorAll('.section').forEach(s => s.style.display = 'none');
    document.getElementById(section + '-section').style.display = 'block';
}

// Load teacher's schedule
async function loadMySchedule() {
    const weekStart = document.getElementById('weekStartDate').value;
    if (!weekStart) return;
    
    try {
        const response = await fetch(`${API_URL}/teacher/${currentUser.userId}/schedule?weekStart=${weekStart}`);
        const schedules = await response.json();
        
        let html = '';
        
        if (schedules.length === 0) {
            html = '<p>No schedules found for this week.</p>';
        } else {
            // Group schedules by day
            const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
            const schedulesByDay = {};
            
            days.forEach(day => {
                schedulesByDay[day] = schedules.filter(s => s.dayOfWeek === day);
            });
            
            days.forEach(day => {
                const daySchedules = schedulesByDay[day];
                if (daySchedules.length > 0) {
                    html += `<h3>${day}</h3>`;
                    daySchedules.forEach(schedule => {
                        html += `
                            <div class="schedule-card">
                                <h4>${schedule.subject}</h4>
                                <p><strong>Classroom:</strong> ${schedule.classroom.roomNumber}</p>
                                <p><strong>Time:</strong> ${schedule.startTime} - ${schedule.endTime}</p>
                                <p><strong>Type:</strong> ${schedule.isRecurring ? 'Recurring' : 'One-week booking'}</p>
                                ${schedule.isCancelled ? '<p style="color: red;"><strong>CANCELLED</strong></p>' : ''}
                                ${!schedule.isCancelled ? `<button class="cancel-btn" onclick="cancelSchedule(${schedule.id})">Cancel</button>` : ''}
                            </div>
                        `;
                    });
                }
            });
        }
        
        document.getElementById('mySchedule').innerHTML = html;
    } catch (error) {
        console.error('Error loading schedule:', error);
        document.getElementById('mySchedule').innerHTML = '<p class="error">Failed to load schedule.</p>';
    }
}

// Add schedule form submission
document.getElementById('scheduleForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    
    const isRecurring = document.getElementById('isRecurring').checked;
    const scheduleData = {
        classroomNumber: document.getElementById('classroomNumber').value,
        dayOfWeek: document.getElementById('dayOfWeek').value,
        startTime: document.getElementById('startTime').value,
        endTime: document.getElementById('endTime').value,
        subject: document.getElementById('subject').value,
        isRecurring: isRecurring
    };
    
    if (!isRecurring) {
        scheduleData.weekStartDate = document.getElementById('weekStartSchedule').value;
    }
    
    try {
        const response = await fetch(`${API_URL}/teacher/${currentUser.userId}/schedule`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(scheduleData)
        });
        
        if (response.ok) {
            alert('Schedule added successfully');
            document.getElementById('scheduleForm').reset();
            document.getElementById('weekDateContainer').style.display = 'none';
            loadMySchedule();
        } else {
            const error = await response.json();
            alert('Failed to add schedule: ' + (error.message || 'Unknown error'));
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

// Cancel schedule
async function cancelSchedule(scheduleId) {
    if (!confirm('Are you sure you want to cancel this schedule?')) return;
    
    try {
        const response = await fetch(`${API_URL}/teacher/schedule/${scheduleId}/cancel`, {
            method: 'PUT'
        });
        
        if (response.ok) {
            alert('Schedule cancelled successfully');
            loadMySchedule();
        } else {
            const error = await response.json();
            alert('Failed to cancel schedule: ' + (error.message || 'Unknown error'));
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
}

// Query classroom availability
async function queryClassroom() {
    const roomNumber = document.getElementById('queryRoomNumber').value;
    const weekStart = document.getElementById('queryWeekStart').value;
    
    if (!roomNumber || !weekStart) {
        alert('Please enter classroom number and week start date');
        return;
    }
    
    try {
        const response = await fetch(`${API_URL}/teacher/classroom/${roomNumber}/availability?weekStart=${weekStart}`);
        
        if (!response.ok) {
            throw new Error('Classroom not found');
        }
        
        const availability = await response.json();
        
        let html = `<h3>Availability for Classroom ${roomNumber}</h3>`;
        
        if (availability.length === 0) {
            html += '<p>No availability data found.</p>';
        } else {
            // Group by day
            const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
            const availByDay = {};
            
            availability.forEach(slot => {
                if (!availByDay[slot.day]) {
                    availByDay[slot.day] = [];
                }
                availByDay[slot.day].push(slot);
            });
            
            days.forEach(day => {
                if (availByDay[day]) {
                    html += `<h4>${day}</h4>`;
                    availByDay[day].forEach(slot => {
                        const cardClass = slot.isAvailable ? 'availability-card' : 'availability-card occupied';
                        html += `
                            <div class="${cardClass}">
                                <p><strong>Time:</strong> ${slot.startTime} - ${slot.endTime}</p>
                                <p><strong>Status:</strong> ${slot.isAvailable ? 'Available' : 'Occupied'}</p>
                                ${!slot.isAvailable ? `<p><strong>Teacher:</strong> ${slot.teacherName}</p>` : ''}
                                ${!slot.isAvailable ? `<p><strong>Subject:</strong> ${slot.subject}</p>` : ''}
                            </div>
                        `;
                    });
                }
            });
        }
        
        document.getElementById('availabilityResults').innerHTML = html;
    } catch (error) {
        document.getElementById('availabilityResults').innerHTML = `<p class="error">Error: ${error.message}</p>`;
    }
}
