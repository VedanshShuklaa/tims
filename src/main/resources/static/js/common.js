// Shared by the admin, teacher and student pages.
const API_URL = '/api';
let currentUser = null;

/** Sends the login token with every call. An expired or missing token goes back to the login page. */
async function api(path, options = {}) {
    const headers = { ...(options.headers || {}), Authorization: 'Bearer ' + (currentUser ? currentUser.token : '') };
    const response = await fetch(API_URL + path, { ...options, headers });
    if (response.status === 401) {
        logout();
        throw new Error('Please log in again');
    }
    return response;
}

/** Names and subjects are typed by users, so escape them before they go into innerHTML. */
function esc(value) {
    const div = document.createElement('div');
    div.textContent = value ?? '';
    return div.innerHTML.replace(/"/g, '&quot;');
}

/** The server enforces roles; this check only sends people to the right page. */
function requireRole(role) {
    const user = JSON.parse(sessionStorage.getItem('user') || 'null');
    if (!user || !user.token || user.role !== role) {
        window.location.href = 'index.html';
        return false;
    }
    currentUser = user;
    document.getElementById('userInfo').innerHTML = `
        <strong>${esc(user.name)}</strong><br>
        <small>${esc(user.username)}</small>
    `;
    return true;
}

function logout() {
    sessionStorage.removeItem('user');
    window.location.href = 'index.html';
}

function showSection(section) {
    document.querySelectorAll('.section').forEach(s => s.style.display = 'none');
    document.getElementById(section + '-section').style.display = 'block';
}

async function errorMessage(response) {
    const body = await response.json().catch(() => ({}));
    return body.message || 'Unknown error';
}

/** Search box, table and previous/next buttons for one list endpoint. Returns a function that reloads it. */
function pagedTable(containerId, path, columns, actions) {
    const root = document.getElementById(containerId);
    root.innerHTML = '<div class="query-form"><input type="search" placeholder="Search (start of a name, ID...)"></div><div></div>'
        + '<div><button type="button">Previous</button> <span></span> <button type="button">Next</button></div>';
    const [search, table, footer] = root.children;
    const [previous, label, next] = footer.children;
    const input = search.firstElementChild;
    let page = 0, timer, latest = 0;

    async function load() {
        const mine = ++latest;
        const response = await api(`${path}?page=${page}&size=20&q=${encodeURIComponent(input.value)}`);
        if (mine !== latest) return; // a newer search is already running
        if (!response.ok) {
            table.innerHTML = '<p class="error">Could not load this list.</p>';
            return;
        }
        const data = await response.json();
        const pages = Math.max(1, Math.ceil(data.total / data.size));
        if (page >= pages) {
            page = pages - 1;
            return load();
        }
        table.innerHTML = '<table><thead><tr>' + Object.keys(columns).map(c => `<th>${c}</th>`).join('') + (actions ? '<th>Action</th>' : '')
            + '</tr></thead><tbody>' + data.items.map(item => '<tr>' + Object.values(columns).map(f => `<td>${esc(item[f])}</td>`).join('')
            + (actions ? `<td>${actions(item)}</td>` : '') + '</tr>').join('') + '</tbody></table>';
        label.textContent = `Page ${page + 1} of ${pages} (${data.total} total)`;
        previous.disabled = page === 0;
        next.disabled = page >= pages - 1;
    }

    previous.onclick = () => { page--; load(); };
    next.onclick = () => { page++; load(); };
    input.oninput = () => {
        clearTimeout(timer);
        timer = setTimeout(() => { page = 0; load(); }, 250);
    };
    load();
    return load;
}
