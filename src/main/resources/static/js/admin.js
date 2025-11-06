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
    if (currentUser.role !== 'ADMIN') {
        alert('Unauthorized access');
        window.location.href = 'index.html';
        return;
    }
    
    document.getElementById('userInfo').innerHTML = `
        <strong>${currentUser.name}</strong><br>
        <small>${currentUser.username}</small>
    `;
    
    loadTeachers();
    loadStudents();
    loadClassrooms();
};

function logout() {
    sessionStorage.removeItem('user');
    window.location.href = 'index.html';
}

function showSection(section) {
    document.querySelectorAll('.section').forEach(s => s.style.display = 'none');
    document.getElementById(section + '-section').style.display = 'block';
}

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
        const response = await fetch(`${API_URL}/admin/teachers`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(teacher)
        });
        
        if (response.ok) {
            alert('Teacher added successfully');
            hideAddTeacherForm();
            loadTeachers();
        } else {
            alert('Failed to add teacher');
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

async function loadTeachers() {
    try {
        const response = await fetch(`${API_URL}/admin/teachers`);
        const teachers = await response.json();
        
        let html = '<table><thead><tr><th>Name</th><th>Username</th><th>Email</th><th>Department</th><th>Designation</th><th>Action</th></tr></thead><tbody>';
        
        teachers.forEach(teacher => {
            html += `
                <tr>
                    <td>${teacher.name}</td>
                    <td>${teacher.username}</td>
                    <td>${teacher.email}</td>
                    <td>${teacher.department}</td>
                    <td>${teacher.designation}</td>
                    <td><button class="delete-btn" onclick="deleteUser(${teacher.id})">Delete</button></td>
                </tr>
            `;
        });
        
        html += '</tbody></table>';
        document.getElementById('teachersList').innerHTML = html;
    } catch (error) {
        console.error('Error loading teachers:', error);
    }
}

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
        const response = await fetch(`${API_URL}/admin/students`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(student)
        });
        
        if (response.ok) {
            alert('Student added successfully');
            hideAddStudentForm();
            loadStudents();
        } else {
            alert('Failed to add student');
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

async function loadStudents() {
    try {
        const response = await fetch(`${API_URL}/admin/students`);
        const students = await response.json();
        
        let html = '<table><thead><tr><th>Name</th><th>BT ID</th><th>Username</th><th>Email</th><th>Branch</th><th>Semester</th><th>Action</th></tr></thead><tbody>';
        
        students.forEach(student => {
            html += `
                <tr>
                    <td>${student.name}</td>
                    <td>${student.btId}</td>
                    <td>${student.username}</td>
                    <td>${student.email}</td>
                    <td>${student.branch}</td>
                    <td>${student.semester}</td>
                    <td><button class="delete-btn" onclick="deleteUser(${student.id})">Delete</button></td>
                </tr>
            `;
        });
        
        html += '</tbody></table>';
        document.getElementById('studentsList').innerHTML = html;
    } catch (error) {
        console.error('Error loading students:', error);
    }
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
        const response = await fetch(`${API_URL}/admin/classrooms`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(classroom)
        });
        
        if (response.ok) {
            alert('Classroom added successfully');
            hideAddClassroomForm();
            loadClassrooms();
        } else {
            alert('Failed to add classroom');
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
});

async function loadClassrooms() {
    try {
        const response = await fetch(`${API_URL}/admin/classrooms`);
        const classrooms = await response.json();
        
        let html = '<table><thead><tr><th>Room Number</th><th>Building</th><th>Capacity</th><th>Type</th></tr></thead><tbody>';
        
        classrooms.forEach(classroom => {
            html += `
                <tr>
                    <td>${classroom.roomNumber}</td>
                    <td>${classroom.building}</td>
                    <td>${classroom.capacity}</td>
                    <td>${classroom.type}</td>
                </tr>
            `;
        });
        
        html += '</tbody></table>';
        document.getElementById('classroomsList').innerHTML = html;
    } catch (error) {
        console.error('Error loading classrooms:', error);
    }
}

async function deleteUser(userId) {
    if (!confirm('Are you sure you want to delete this user?')) return;
    
    try {
        const response = await fetch(`${API_URL}/admin/users/${userId}`, {
            method: 'DELETE'
        });
        
        if (response.ok) {
            alert('User deleted successfully');
            loadTeachers();
            loadStudents();
        } else {
            alert('Failed to delete user');
        }
    } catch (error) {
        alert('Error: ' + error.message);
    }
}