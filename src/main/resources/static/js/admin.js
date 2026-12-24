window.onload = function() {
    if (!requireRole('ADMIN')) return;
    
    loadTeachers = pagedTable('teachersList', '/admin/teachers',
        { Name: 'name', Username: 'username', Email: 'email', Department: 'department', Designation: 'designation' }, deleteButton);
    loadStudents = pagedTable('studentsList', '/admin/students',
        { Name: 'name', 'BT ID': 'btId', Username: 'username', Email: 'email', Branch: 'branch', Semester: 'semester' }, deleteButton);
    loadClassrooms = pagedTable('classroomsList', '/admin/classrooms',
        { 'Room Number': 'roomNumber', Building: 'building', Capacity: 'capacity', Type: 'type' });
    loadAudit = pagedTable('auditList', '/admin/audit', { When: 'createdAt', Who: 'actor', Action: 'action', Booking: 'detail' });
    document.querySelector('#auditList input').hidden = true; // the audit list has no search
};

let loadTeachers, loadStudents, loadClassrooms, loadAudit;
const deleteButton = user => `<button class="delete-btn" onclick="deleteUser(${user.id})">Delete</button>`;

// Teacher Management
function showAddTeacherForm() {
    document.getElementById('addTeacherForm').style.display = 'block';
}

function hideAddTeacherForm() {
    document.getElementById('addTeacherForm').style.display = 'none';
    document.getElementById('teacherForm').reset();
}

document.getElementById('teacherForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    
    const teacher = {
        name: document.getElementById('teacherName').value,
        username: document.getElementById('teacherUsername').value,
        password: document.getElementById('teacherPassword').value,
        email: document.getElementById('teacherEmail').value,
        department: document.getElementById('teacherDept').value,
        designation: document.getElementById('teacherDesignation').value
    };
    
    try {
        const response = await api(`/admin/teachers`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(teacher)
        });
        
        if (response.ok) {
            alert('Teacher added successfully');
            hideAddTeacherForm();
            loadTeachers();
        } else {
            alert('Failed to add teacher: ' + await errorMessage(response));
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

// Student Management
function showAddStudentForm() {
    document.getElementById('addStudentForm').style.display = 'block';
}

function hideAddStudentForm() {
    document.getElementById('addStudentForm').style.display = 'none';
    document.getElementById('studentForm').reset();
}

document.getElementById('studentForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    
    const student = {
        name: document.getElementById('studentName').value,
        btId: document.getElementById('studentBtId').value,
        username: document.getElementById('studentUsername').value,
        password: document.getElementById('studentPassword').value,
        email: document.getElementById('studentEmail').value,
        branch: document.getElementById('studentBranch').value,
        semester: parseInt(document.getElementById('studentSemester').value)
    };
    
    try {
        const response = await api(`/admin/students`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(student)
        });
        
        if (response.ok) {
            alert('Student added successfully');
            hideAddStudentForm();
            loadStudents();
        } else {
            alert('Failed to add student: ' + await errorMessage(response));
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

async function importStudents() {
    const file = document.getElementById('studentCsv').files[0];
    if (!file) return;
    const result = document.getElementById('importResult');
    result.textContent = 'Importing...';
    const response = await api('/admin/students/import', { method: 'POST', headers: { 'Content-Type': 'text/csv' }, body: await file.text() });
    if (!response.ok) {
        result.textContent = await errorMessage(response);
        return;
    }
    const data = await response.json();
    result.innerHTML = `<p>${data.imported} added, ${data.errors.length} rejected</p>`
        + data.errors.map(e => `<p class="error">Line ${e.row}: ${esc(e.message)}</p>`).join('');
    loadStudents();
}

// Classroom Management
function showAddClassroomForm() {
    document.getElementById('addClassroomForm').style.display = 'block';
}

function hideAddClassroomForm() {
    document.getElementById('addClassroomForm').style.display = 'none';
    document.getElementById('classroomForm').reset();
}

document.getElementById('classroomForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    
    const classroom = {
        roomNumber: document.getElementById('roomNumber').value,
        building: document.getElementById('building').value,
        capacity: parseInt(document.getElementById('capacity').value),
        type: document.getElementById('roomType').value
    };
    
    try {
        const response = await api(`/admin/classrooms`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(classroom)
        });
        
        if (response.ok) {
            alert('Classroom added successfully');
            hideAddClassroomForm();
            loadClassrooms();
        } else {
            alert('Failed to add classroom: ' + await errorMessage(response));
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

async function deleteUser(userId) {
    if (!confirm('Are you sure you want to delete this user?')) return;
    
    try {
        const response = await api(`/admin/users/${userId}`, {
            method: 'DELETE'
        });
        
        if (response.ok) {
            alert('User deleted successfully');
            loadTeachers();
            loadStudents();
        } else {
            alert('Failed to delete user: ' + await errorMessage(response));
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
}
