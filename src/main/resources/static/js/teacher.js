window.onload = function() {
    if (!requireRole('TEACHER')) return;
    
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

// Load teacher's schedule
async function loadMySchedule() {
    const weekStart = document.getElementById('weekStartDate').value;
    if (!weekStart) return;
    
    try {
        const response = await api(`/teacher/${currentUser.userId}/schedule?weekStart=${weekStart}`);
        if (!response.ok) throw new Error(await errorMessage(response));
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
                                <h4>${esc(schedule.subject)}</h4>
                                <p><strong>Classroom:</strong> ${esc(schedule.classroom.roomNumber)}</p>
                                <p><strong>Time:</strong> ${esc(schedule.startTime)} - ${esc(schedule.endTime)}</p>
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
        const response = await api(`/teacher/${currentUser.userId}/schedule`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(scheduleData)
        });
        
        if (response.ok) {
            alert('Schedule added successfully');
            document.getElementById('scheduleForm').reset();
            document.getElementById('weekStartSchedule').value = document.getElementById('weekStartDate').value;
            document.getElementById('weekDateContainer').style.display = 'block';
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
        const response = await api(`/teacher/schedule/${scheduleId}/cancel`, {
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
        const response = await api(`/teacher/classroom/${encodeURIComponent(roomNumber)}/availability?weekStart=${weekStart}`);
        
        if (!response.ok) {
            throw new Error('Classroom not found');
        }
        
        const availability = await response.json();
        
        let html = `<h3>Availability for Classroom ${esc(roomNumber)}</h3>`;
        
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
                                <p><strong>Time:</strong> ${esc(slot.startTime)} - ${esc(slot.endTime)}</p>
                                <p><strong>Status:</strong> ${slot.isAvailable ? 'Available' : 'Occupied'}</p>
                                ${!slot.isAvailable ? `<p><strong>Teacher:</strong> ${esc(slot.teacherName)}</p>` : ''}
                                ${!slot.isAvailable ? `<p><strong>Subject:</strong> ${esc(slot.subject)}</p>` : ''}
                            </div>
                        `;
                    });
                }
            });
        }
        
        document.getElementById('availabilityResults').innerHTML = html;
    } catch (error) {
        document.getElementById('availabilityResults').innerHTML = `<p class="error">Error: ${esc(error.message)}</p>`;
    }
}

// Find a free room by date, time and capacity
async function findFreeRooms() {
    const value = id => document.getElementById(id).value;
    const query = new URLSearchParams({ date: value('freeDate'), start: value('freeStart'), end: value('freeEnd'), minCapacity: value('freeCapacity') || 0, size: 50 });
    const response = await api(`/teacher/free-rooms?${query}`);
    const box = document.getElementById('freeRoomResults');
    if (!response.ok) {
        box.innerHTML = `<p class="error">${esc(await errorMessage(response))}</p>`;
        return;
    }
    const { items, total } = await response.json();
    box.innerHTML = `<p>${total} rooms free${total > items.length ? `, first ${items.length} shown` : ''}</p>`
        + items.map(r => `<div class="availability-card"><strong>${esc(r.roomNumber)}</strong> ${esc(r.building)}, ${esc(r.capacity)} seats, ${esc(r.type)}</div>`).join('');
}
