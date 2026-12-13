/* DataShelf shared front-end helpers.
   Plain JavaScript + fetch(); no framework. Every page calls boot('/page.html'). */

const app = { user: null };

const api = {
    async request(method, url, options) {
        const opts = options || {};
        const init = { method, credentials: 'same-origin' };
        if (opts.body instanceof FormData) {
            init.body = opts.body; // let the browser set the multipart boundary
        } else if (opts.body !== undefined) {
            init.headers = { 'Content-Type': 'application/json' };
            init.body = JSON.stringify(opts.body);
        }
        const response = await fetch(url, init);
        if (response.status === 204) return null;
        const text = await response.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (e) { data = { message: text }; }
        if (!response.ok) {
            const error = new Error((data && data.message) || ('Request failed (' + response.status + ')'));
            error.status = response.status;
            error.data = data;
            throw error;
        }
        return data;
    },
    get(url) { return this.request('GET', url); },
    post(url, body) { return this.request('POST', url, { body }); },
    put(url, body) { return this.request('PUT', url, { body }); },
    del(url) { return this.request('DELETE', url); },
    upload(url, formData) { return this.request('POST', url, { body: formData }); }
};

const NAV = [
    ['/', 'Home'],
    ['/browse.html', 'Browse'],
    ['/upload.html', 'Upload'],
    ['/my-datasets.html', 'My uploads'],
    ['/bookmarks.html', 'Favourites'],
    ['/compare.html', 'Compare'],
    ['/api-key.html', 'API key']
];

function esc(value) {
    return String(value === null || value === undefined ? '' : value)
        .replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

function formatBytes(bytes) {
    const value = Number(bytes || 0);
    if (value < 1024) return value + ' B';
    if (value < 1024 * 1024) return (value / 1024).toFixed(1) + ' KB';
    return (value / (1024 * 1024)).toFixed(2) + ' MB';
}

function formatNumber(value) {
    return Number(value || 0).toLocaleString('en-IN');
}

function num(value, digits) {
    if (value === null || value === undefined || value === '') return '-';
    const number = Number(value);
    if (!Number.isFinite(number)) return '-';
    return number.toFixed(digits === undefined ? 2 : digits).replace(/\.?0+$/, '') || '0';
}

function stars(avg, count) {
    const rating = Math.round(Number(avg || 0));
    const glyphs = '★★★★★'.slice(0, Math.max(0, rating)) + '☆☆☆☆☆'.slice(0, 5 - Math.max(0, rating));
    const label = Number(count || 0) === 0 ? 'no ratings yet'
        : Number(avg).toFixed(1) + ' (' + count + ')';
    return '<span class="stars" title="' + esc(label) + '">' + glyphs + ' <small>' + esc(label) + '</small></span>';
}

function qualityClass(score) {
    const value = Number(score || 0);
    return value >= 80 ? 'good' : value >= 60 ? 'ok' : 'low';
}

function qualityRing(score) {
    const value = Number(score || 0);
    const color = value >= 80 ? '#10b981' : value >= 60 ? '#f59e0b' : '#ef4444';
    return '<div class="ring" style="--value:' + value + ';--ring-color:' + color + '">'
        + '<div class="ring-inner"><strong>' + value + '</strong><small>quality</small></div></div>';
}

function typeBadge(type) {
    const value = String(type || 'TEXT');
    return '<span class="badge type ' + value.toLowerCase() + '">' + esc(value) + '</span>';
}

function histogramBars(bins) {
    if (!bins || !bins.length) return '<span class="muted">-</span>';
    const max = Math.max.apply(null, bins.map(b => Number(b.count || 0)).concat([1]));
    return '<div class="histogram">' + bins.map(b => {
        const height = Math.max(6, Math.round(Number(b.count || 0) / max * 34));
        const title = num(b.from) + ' to ' + num(b.to) + ': ' + b.count;
        return '<span class="bar" style="height:' + height + 'px" title="' + esc(title) + '"></span>';
    }).join('') + '</div>';
}

function topValues(values) {
    if (!values || !values.length) return '<span class="muted">-</span>';
    return values.map(v => '<span class="pill">' + esc(v.value) + ' <small>' + v.count + '</small></span>').join('');
}

function statusBadge(status) {
    const value = String(status || '').toLowerCase();
    return '<span class="badge ' + value + '">' + esc(status) + '</span>';
}

function datasetCard(ds) {
    const category = ds.category ? ds.category.name : 'Uncategorised';
    return '<a class="card" href="/dataset.html?id=' + ds.id + '">'
        + '<div class="card-head"><span class="badge">' + esc(category) + '</span>'
        + '<span class="quality ' + qualityClass(ds.qualityScore) + '">' + ds.qualityScore + '<small>/100</small></span></div>'
        + '<h3>' + esc(ds.title) + '</h3>'
        + '<p class="muted clamp">' + esc(ds.description || 'No description yet.') + '</p>'
        + '<div class="meta"><span>' + formatNumber(ds.rowCount) + ' rows</span><span>'
        + ds.columnCount + ' cols</span><span>' + formatBytes(ds.fileSize) + '</span></div>'
        + '<div class="card-foot">' + stars(ds.ratingAvg, ds.ratingCount)
        + '<span class="muted">' + formatNumber(ds.downloadCount) + ' downloads</span></div>'
        + '</a>';
}

function toast(message, kind) {
    let wrap = document.querySelector('.toast-wrap');
    if (!wrap) {
        wrap = document.createElement('div');
        wrap.className = 'toast-wrap';
        document.body.appendChild(wrap);
    }
    const node = document.createElement('div');
    node.className = 'toast ' + (kind || '');
    node.textContent = message;
    wrap.appendChild(node);
    setTimeout(() => node.classList.add('show'), 20);
    setTimeout(() => {
        node.classList.remove('show');
        setTimeout(() => node.remove(), 300);
    }, 3800);
}

async function loadUser() {
    try {
        const data = await api.get('/api/auth/me');
        app.user = data && data.user && data.user.id ? data.user : null;
    } catch (e) {
        app.user = null;
    }
    return app.user;
}

function renderShell(active) {
    const topbar = document.getElementById('topbar');
    if (!topbar) return;
    const links = NAV.map(([href, label]) =>
        '<a href="' + href + '" class="' + (active === href ? 'active' : '') + '">' + esc(label) + '</a>'
    ).join('');
    const adminLinks = app.user && app.user.role === 'ADMIN'
        ? '<a href="/admin.html" class="' + (active === '/admin.html' ? 'active' : '') + '">Moderation</a>'
        + '<a href="/analytics.html" class="' + (active === '/analytics.html' ? 'active' : '') + '">Analytics</a>'
        : '';
    const account = app.user
        ? '<span class="chip"><span class="avatar">' + esc(app.user.username.charAt(0).toUpperCase()) + '</span>'
        + esc(app.user.username)
        + (app.user.role === 'ADMIN' ? ' <span class="badge admin">admin</span>' : '')
        + '</span><button class="btn ghost small" id="logoutBtn">Log out</button>'
        : '<a class="btn primary small" href="/login.html">Log in</a>';
    topbar.innerHTML = '<div class="topbar-inner">'
        + '<a class="brand" href="/"><span class="logo">DS</span>DataShelf</a>'
        + '<nav class="nav">' + links + adminLinks + '</nav>'
        + '<div class="account">' + account + '</div>'
        + '</div>';
    const logout = document.getElementById('logoutBtn');
    if (logout) {
        logout.addEventListener('click', async () => {
            await api.post('/api/auth/logout');
            location.href = '/';
        });
    }
}

async function boot(active) {
    await loadUser();
    renderShell(active);
}

function requireLogin() {
    if (!app.user) {
        location.href = '/login.html?next=' + encodeURIComponent(location.pathname + location.search);
        return false;
    }
    return true;
}

function pager(element, page, totalPages, go) {
    if (!element) return;
    if (!totalPages || totalPages <= 1) {
        element.innerHTML = '';
        return;
    }
    element.innerHTML = '<button class="btn ghost small" data-go="' + (page - 1) + '" '
        + (page <= 1 ? 'disabled' : '') + '>Previous</button>'
        + '<span class="muted small">Page ' + page + ' of ' + totalPages + '</span>'
        + '<button class="btn ghost small" data-go="' + (page + 1) + '" '
        + (page >= totalPages ? 'disabled' : '') + '>Next</button>';
    element.querySelectorAll('button[data-go]').forEach(button => {
        button.addEventListener('click', () => go(Number(button.dataset.go)));
    });
}

function query(name) {
    return new URLSearchParams(location.search).get(name);
}

function emptyState(message) {
    return '<div class="empty">' + esc(message) + '</div>';
}
