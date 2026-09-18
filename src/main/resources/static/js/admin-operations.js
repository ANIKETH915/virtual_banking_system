/**
 * VirtualBank Admin Portal — Shared App Shell and Data Engine.
 * Integrates directly with the unified VirtualBank Customer Design System.
 * Endpoints: GET /api/admin/users and GET /api/admin/transactions.
 */

function injectOpsShell(active) {
    const user = (typeof getAuthUser === 'function' && getAuthUser()) || {};
    const username = (user.username || (typeof getUsername === 'function' && getUsername()) || 'admin').replace(/&/g, '&amp;').replace(/</g, '&lt;');
    const fullName = (user.fullName || (typeof getFullName === 'function' && getFullName()) || 'System Administrator').replace(/&/g, '&amp;').replace(/</g, '&lt;');
    const avatarInitials = (fullName.split(' ').map(n => n[0]).join('').substring(0, 2) || 'AD').toUpperCase();

    const titles = {
        brief: 'Admin Console',
        admin: 'Admin Console',
        directory: 'Customer Directory',
        accounts: 'Customer Accounts',
        transactions: 'Transactions Ledger',
        audit: 'System Ledger & Statement',
        system: 'Account Status Overview',
        identity: 'Admin Profile'
    };
    const pageTitle = titles[active] || 'Administration';

    const headerHtml = `
        <a class="skip-link" href="#main-content">Skip to content</a>
        <header class="topbar bk-topbar" id="topbar">
            <div class="topbar-left bk-topbar-left">
                <button type="button" class="hamburger-btn bk-hamburger-btn" id="sidebarToggleBtn" aria-label="Open navigation menu" aria-expanded="false" onclick="toggleSidebar()">
                    <svg class="hamburger-icon-svg" width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round">
                        <line x1="4" y1="6" x2="20" y2="6"></line>
                        <line x1="4" y1="12" x2="20" y2="12"></line>
                        <line x1="4" y1="18" x2="20" y2="18"></line>
                    </svg>
                </button>
                <div class="topbar-heading">
                    <h1 class="topbar-page-title bk-page-title">${pageTitle}</h1>
                    <span class="vb-sim-chip">Educational Simulation</span>
                </div>
            </div>

            <div class="topbar-center bk-topbar-center">
                <div class="search-wrap bk-search-wrap" style="position:relative;">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2">
                        <circle cx="11" cy="11" r="8"></circle>
                        <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
                    </svg>
                    <input type="text" id="topbar-search-input" class="search-input bk-search-input" placeholder="Search accounts, customers, transactions…" aria-label="Search" autocomplete="off" oninput="handleOpsGlobalSearch(this.value)">
                </div>
            </div>

            <div class="topbar-right bk-topbar-right">
                <div class="secure-badge bk-secure-pill" style="display:inline-flex; align-items:center; gap:6px; background:rgba(37,99,235,0.08); border:1px solid rgba(37,99,235,0.2); color:var(--primary, #2563EB); font-size:0.74rem; font-weight:700; padding:4px 10px; border-radius:100px;">
                    <span style="width:6px; height:6px; border-radius:50%; background:currentColor; display:inline-block;"></span>
                    <span>Staff Operations</span>
                </div>

                <!-- Admin Profile Menu with Dropdown -->
                <div class="profile-menu bk-profile-menu user-menu-wrapper" id="topbar-user-menu" style="position:relative;">
                    <button type="button" class="profile-avatar-wrap bk-avatar-wrap" onclick="toggleUserDropdown(event)" aria-expanded="false" aria-haspopup="true" aria-label="Admin menu" style="border:none; background:transparent; cursor:pointer; display:flex; align-items:center; gap:10px;">
                        <div class="profile-avatar bk-avatar" style="width:40px; height:40px; border-radius:12px; background:linear-gradient(135deg, #2563EB, #1D4ED8); color:#fff; display:flex; align-items:center; justify-content:center; font-weight:800; font-size:0.88rem; box-shadow:0 3px 10px rgba(37,99,235,0.25);">${avatarInitials}</div>
                        <div class="profile-info bk-profile-details" style="text-align:left;">
                            <span class="profile-name bk-profile-name" style="display:block; font-weight:700; font-size:0.86rem; color:var(--text, #0F172A);">${username}</span>
                            <span class="profile-role bk-profile-role" style="display:block; font-size:0.72rem; color:var(--muted, #64748B);">Administrator</span>
                        </div>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                            <polyline points="6 9 12 15 18 9"></polyline>
                        </svg>
                    </button>

                    <div id="user-dropdown-card" class="user-dropdown-card hidden" style="position:absolute; right:0; top:calc(100% + 10px); width:260px; background:var(--surface, #FFFFFF); border:1px solid var(--border, #E2E8F0); border-radius:16px; box-shadow:0 14px 36px rgba(15,23,42,0.14); padding:8px 0; z-index:1100;">
                        <div class="user-dropdown-header" style="padding:10px 16px; border-bottom:1px solid var(--border-light, #F1F5F9);">
                            <div style="font-weight:700; color:var(--text, #0F172A); font-size:14px;">${fullName}</div>
                            <div style="font-size:12px; color:var(--muted, #64748B);">@${username} · System Administrator</div>
                        </div>
                        <a href="admin-identity.html" class="user-dropdown-item" style="display:flex; align-items:center; gap:10px; padding:10px 16px; color:var(--text, #0F172A); text-decoration:none; font-size:13px; font-weight:600;">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path><circle cx="12" cy="7" r="4"></circle></svg>
                            <span>Admin Profile</span>
                        </a>
                        <button type="button" class="user-dropdown-item" onclick="toggleTheme()" style="width:100%; display:flex; align-items:center; gap:10px; padding:10px 16px; background:none; border:none; text-align:left; color:var(--text, #0F172A); font-size:13px; font-weight:600; cursor:pointer;">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" id="theme-toggle-icon"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path></svg>
                            <span id="theme-toggle-text">Dark Mode</span>
                        </button>
                        <div style="height:1px; background:var(--border-light, #F1F5F9); margin:4px 0;"></div>
                        <button type="button" class="user-dropdown-item" style="width:100%; display:flex; align-items:center; gap:10px; padding:10px 16px; background:none; border:none; text-align:left; color:var(--danger, #EF4444); font-size:13px; font-weight:600; cursor:pointer;" onclick="handleLogout()">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path><polyline points="16 17 21 12 16 7"></polyline><line x1="21" y1="12" x2="9" y2="12"></line></svg>
                            <span>Sign Out</span>
                        </button>
                    </div>
                </div>
            </div>
        </header>
    `;

    const sidebarHtml = `
        <div id="sidebar-backdrop" class="sidebar-backdrop bk-sidebar-backdrop" hidden onclick="closeNavDrawer()"></div>
        <aside id="sidebar" class="sidebar bk-sidebar" aria-label="Administration navigation">
            <!-- Sidebar Brand Header -->
            <div class="sidebar-brand bk-sidebar-brand">
                <a href="admin.html" target="_self" class="brand-link bk-brand-link" onclick="closeNavDrawer()">
                    <div class="brand-icon bk-brand-icon">
                        <svg width="22" height="22" viewBox="0 0 36 36" fill="none">
                            <path d="M7 9L14 27L21 9" stroke="#FFFFFF" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/>
                            <path d="M14 27C17 27 26 27 26 21.5C26 17 20 17 14.5 17" stroke="#FFFFFF" stroke-width="2.8" stroke-linecap="round"/>
                            <path d="M14.5 17C18.5 17 24.5 17 24.5 13C24.5 9 19.5 9 14 9" stroke="#FFFFFF" stroke-width="2.8" stroke-linecap="round"/>
                            <circle cx="26" cy="9" r="2.2" fill="#10B981"/>
                        </svg>
                    </div>
                    <div class="brand-text bk-brand-text">
                        <span class="brand-title bk-brand-title">VirtualBank</span>
                        <span class="brand-tagline bk-brand-tagline">Full-Stack Banking System</span>
                    </div>
                </a>
                <button type="button" class="sidebar-close-btn bk-sidebar-close" onclick="closeNavDrawer()" aria-label="Close navigation menu">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round">
                        <line x1="18" y1="6" x2="6" y2="18"></line>
                        <line x1="6" y1="6" x2="18" y2="18"></line>
                    </svg>
                </button>
            </div>

            <!-- Navigation Links -->
            <nav class="sidebar-nav bk-sidebar-nav">
                <div class="nav-section bk-nav-section">
                    <span class="nav-section-title bk-nav-section-title">OVERVIEW</span>
                    
                    <a href="admin.html" target="_self" class="nav-item bk-nav-item ${active === 'brief' || active === 'admin' ? 'is-active' : ''}" title="Dashboard" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="3" y="3" width="7" height="7" rx="1.5"></rect><rect x="14" y="3" width="7" height="7" rx="1.5"></rect><rect x="14" y="14" width="7" height="7" rx="1.5"></rect><rect x="3" y="14" width="7" height="7" rx="1.5"></rect></svg>
                        <span class="nav-label bk-nav-label">Dashboard</span>
                        ${active === 'brief' || active === 'admin' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>
                </div>

                <div class="nav-section bk-nav-section" style="margin-top:14px;">
                    <span class="nav-section-title bk-nav-section-title">CUSTOMERS &amp; ACCOUNTS</span>

                    <a href="admin-directory.html" target="_self" class="nav-item bk-nav-item ${active === 'directory' ? 'is-active' : ''}" title="Customers" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path><circle cx="9" cy="7" r="4"></circle><path d="M23 21v-2a4 4 0 0 0-3-3.87"></path><path d="M16 3.13a4 4 0 0 1 0 7.75"></path></svg>
                        <span class="nav-label bk-nav-label">Customers</span>
                        ${active === 'directory' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="admin-accounts.html" target="_self" class="nav-item bk-nav-item ${active === 'accounts' ? 'is-active' : ''}" title="Accounts" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M3 21h18M3 10h18M5 10v11M19 10v11M9 10v11M15 10v11M12 3l9 7H3l9-7z"></path></svg>
                        <span class="nav-label bk-nav-label">Accounts</span>
                        ${active === 'accounts' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>
                </div>

                <div class="nav-section bk-nav-section" style="margin-top:14px;">
                    <span class="nav-section-title bk-nav-section-title">OPERATIONS &amp; AUDIT</span>

                    <a href="admin-transactions.html" target="_self" class="nav-item bk-nav-item ${active === 'transactions' ? 'is-active' : ''}" title="Transactions Ledger" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="m17 2 4 4-4 4"></path><path d="M3 6h18"></path><path d="m7 22-4-4 4-4"></path><path d="M21 18H3"></path></svg>
                        <span class="nav-label bk-nav-label">Transactions</span>
                        ${active === 'transactions' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="admin-audit.html" target="_self" class="nav-item bk-nav-item ${active === 'audit' ? 'is-active' : ''}" title="System Ledger" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line></svg>
                        <span class="nav-label bk-nav-label">System Ledger</span>
                        ${active === 'audit' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="admin-system.html" target="_self" class="nav-item bk-nav-item ${active === 'system' ? 'is-active' : ''}" title="Account Status" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path><polyline points="22 4 12 14.01 9 11.01"></polyline></svg>
                        <span class="nav-label bk-nav-label">Account Status</span>
                        ${active === 'system' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>
                </div>
            </nav>

            <!-- Bottom Profile & Logout -->
            <div class="sidebar-bottom bk-sidebar-bottom">
                <a href="admin-identity.html" target="_self" class="nav-item bk-nav-item ${active === 'identity' ? 'is-active' : ''}" title="Admin Profile" onclick="closeNavDrawer()">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path><circle cx="12" cy="7" r="4"></circle></svg>
                    <span class="nav-label bk-nav-label">Admin Profile</span>
                </a>

                <button type="button" class="logout-btn" onclick="handleLogout()" title="Sign Out">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path><polyline points="16 17 21 12 16 7"></polyline><line x1="21" y1="12" x2="9" y2="12"></line></svg>
                    <span class="nav-label bk-nav-label">Sign Out</span>
                </button>
            </div>
        </aside>
    `;

    // DOM Normalization for layout shell
    let shell = document.querySelector('.dashboard-shell');
    const header = document.getElementById('shell-header') || document.getElementById('ops-header');
    const sidebar = document.getElementById('shell-sidebar') || document.getElementById('ops-sidebar');
    const main = document.getElementById('main-content') || document.getElementById('main');

    if (!shell && sidebar && header && main) {
        shell = document.createElement('div');
        shell.className = 'dashboard-shell';
        sidebar.parentNode.insertBefore(shell, sidebar);
        shell.appendChild(sidebar);

        const body = document.createElement('div');
        body.className = 'dashboard-body bk-app-layout';
        body.appendChild(header);
        body.appendChild(main);
        shell.appendChild(body);
    }

    if (header) header.innerHTML = headerHtml;
    if (sidebar) sidebar.innerHTML = sidebarHtml;

    // Ensure theme UI is synced
    if (typeof initTheme === 'function') {
        initTheme();
    }
    if (typeof enforceInternalLinkTargets === 'function') {
        enforceInternalLinkTargets();
    }
}

function handleOpsGlobalSearch(query) {
    const q = (query || '').trim().toLowerCase();
    // Dispatch custom event for active page to respond if it has an in-page search
    const activeSearch = document.getElementById('dir-search') || document.getElementById('acc-search') || document.getElementById('tx-search') || document.getElementById('led-search') || document.getElementById('search-input');
    if (activeSearch) {
        activeSearch.value = query;
        activeSearch.dispatchEvent(new Event('input', { bubbles: true }));
        activeSearch.dispatchEvent(new Event('keyup', { bubbles: true }));
    }
}

// Drawer and dropdown controls
function toggleSidebar() {
    const drawer = document.getElementById('sidebar');
    if (!drawer) return;
    if (drawer.classList.contains('is-open')) {
        closeNavDrawer();
    } else {
        openNavDrawer();
    }
}

function openNavDrawer() {
    const drawer = document.getElementById('sidebar');
    const backdrop = document.getElementById('sidebar-backdrop');
    const btn = document.getElementById('sidebarToggleBtn');
    if (!drawer) return;
    drawer.classList.add('is-open');
    if (backdrop) {
        backdrop.hidden = false;
        void backdrop.offsetWidth;
        backdrop.classList.add('is-visible');
    }
    if (btn) btn.setAttribute('aria-expanded', 'true');
    document.body.classList.add('drawer-open');
}

function closeNavDrawer() {
    const drawer = document.getElementById('sidebar');
    const backdrop = document.getElementById('sidebar-backdrop');
    const btn = document.getElementById('sidebarToggleBtn');
    if (drawer) drawer.classList.remove('is-open');
    if (backdrop) {
        backdrop.classList.remove('is-visible');
        setTimeout(() => {
            if (!drawer || !drawer.classList.contains('is-open')) {
                backdrop.hidden = true;
            }
        }, 250);
    }
    if (btn) btn.setAttribute('aria-expanded', 'false');
    document.body.classList.remove('drawer-open');
}

function toggleUserDropdown(event) {
    if (event) {
        event.preventDefault();
        event.stopPropagation();
    }
    const card = document.getElementById('user-dropdown-card');
    if (card) {
        card.classList.toggle('hidden');
    }
}

// Global click-away and ESC key dismissal
document.addEventListener('click', (e) => {
    const menu = document.getElementById('topbar-user-menu');
    const card = document.getElementById('user-dropdown-card');
    if (card && !card.classList.contains('hidden')) {
        if (!menu || !menu.contains(e.target)) {
            card.classList.add('hidden');
        }
    }
});

document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
        closeNavDrawer();
        const card = document.getElementById('user-dropdown-card');
        if (card) card.classList.add('hidden');
    }
});

/* ==========================================================================
   Data Helpers & Fetchers
   ========================================================================== */

function opsEscape(value) {
    return String(value ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function opsHello() {
    const hour = new Date().getHours();
    if (hour < 12) return 'Good morning';
    if (hour < 17) return 'Good afternoon';
    return 'Good evening';
}

function opsHelloName() {
    const raw = (typeof getUsername === 'function' && getUsername()) || 'Admin';
    if (!raw || raw.toLowerCase() === 'admin') return 'Admin';
    return raw;
}

function opsInitials(name) {
    const s = String(name || '').trim();
    if (!s) return 'VB';
    const parts = s.split(/\s+/);
    if (parts.length > 1) return (parts[0][0] + parts[1][0]).toUpperCase();
    return s.slice(0, 2).toUpperCase();
}

function opsDate(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return '—';
    return d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
}

function opsTime(iso) {
    if (!iso) return '—';
    const d = new Date(iso);
    if (Number.isNaN(d.getTime())) return '—';
    return d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
}

function opsAccount(num) {
    if (typeof formatAccountGrouped === 'function') return formatAccountGrouped(num);
    return num || '—';
}

function opsAccountPlain(num) {
    if (!num || num === 'N/A') return '';
    return String(num).replace(/\s/g, '');
}

function opsHasAccount(user) {
    return !!(user && user.accountNumber && user.accountNumber !== 'N/A');
}

function opsRole(user) {
    return user && user.role === 'ROLE_ADMIN' ? 'Administrator' : 'Customer';
}

async function fetchOpsUsers(minBalance, maxBalance) {
    let endpoint = '/admin/users';
    const q = [];
    if (minBalance) q.push('minBalance=' + encodeURIComponent(minBalance));
    if (maxBalance) q.push('maxBalance=' + encodeURIComponent(maxBalance));
    if (q.length) endpoint += '?' + q.join('&');
    const res = await apiFetch(endpoint);
    if (!res || !Array.isArray(res.data)) {
        throw new Error('Unable to load records');
    }
    return res.data;
}

async function fetchOpsTransactions() {
    const res = await apiFetch('/admin/transactions');
    if (!res || !Array.isArray(res.data)) {
        throw new Error('Unable to load transactions');
    }
    return res.data;
}

function opsSkeletonRows(n = 6) {
    return Array.from({ length: n }, () => '<div class="skeleton" style="height:48px; border-radius:12px; margin-bottom:10px; width:100%;"></div>').join('');
}

function opsEmpty(title, copy) {
    return `
        <div class="empty-state-card" style="padding:48px 24px; text-align:center;">
            <div class="empty-state-icon" style="margin:0 auto 16px; width:44px; height:44px; border-radius:12px; background:rgba(100,116,139,0.08); color:var(--muted, #64748B); display:inline-flex; align-items:center; justify-content:center;">
                <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path>
                    <polyline points="14 2 14 8 20 8"></polyline>
                    <line x1="16" y1="13" x2="8" y2="13"></line>
                    <line x1="16" y1="17" x2="8" y2="17"></line>
                </svg>
            </div>
            <h3 class="empty-state-title" style="font-size:1.1rem; font-weight:700; color:var(--text, #0F172A); margin-bottom:6px;">${opsEscape(title)}</h3>
            <p class="empty-state-desc" style="color:var(--muted, #64748B); font-size:0.88rem; max-width:420px; margin:0 auto;">${opsEscape(copy)}</p>
        </div>`;
}

function opsError(title, copy) {
    return `
        <div class="empty-state-card" style="padding:48px 24px; text-align:center;">
            <div class="empty-state-icon" style="margin:0 auto 16px; background:#FEE2E2; color:#DC2626;">
                <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <circle cx="12" cy="12" r="10"></circle>
                    <line x1="15" y1="9" x2="9" y2="15"></line>
                    <line x1="9" y1="9" x2="15" y2="15"></line>
                </svg>
            </div>
            <h3 class="empty-state-title" style="font-size:1.15rem; font-weight:700; color:var(--text, #0F172A); margin-bottom:6px;">${opsEscape(title)}</h3>
            <p class="empty-state-desc" style="color:var(--muted, #64748B); font-size:0.9rem; max-width:420px; margin:0 auto 16px;">${opsEscape(copy)}</p>
            <button type="button" class="btn-primary" id="ops-retry" style="margin:0 auto;">Retry</button>
        </div>`;
}

function opsIsCustomer(user) {
    const role = String(user && user.role ? user.role : '').toUpperCase();
    return role !== 'ROLE_ADMIN' && role !== 'ADMIN';
}

function opsStatus(user) {
    if (user && user.status) return String(user.status).toUpperCase();
    return opsHasAccount(user) ? 'ACTIVE' : 'INACTIVE';
}

function opsStatusLabel(userOrStatus) {
    const raw = typeof userOrStatus === 'object'
        ? opsStatus(userOrStatus)
        : String(userOrStatus || '').toUpperCase();
    if (raw === 'ACTIVE' || raw === 'ISSUED') return 'ACTIVE';
    if (raw === 'FROZEN') return 'FROZEN';
    if (raw === 'BLOCKED') return 'BLOCKED';
    return 'INACTIVE';
}

function opsStatusBadge(userOrStatus) {
    const label = opsStatusLabel(userOrStatus);
    if (label === 'ACTIVE' || label === 'ISSUED') {
        return `<span class="status-pill status-active"><span class="status-dot"></span>Active</span>`;
    }
    if (label === 'FROZEN') {
        let freezeText = 'Frozen';
        if (typeof userOrStatus === 'object' && userOrStatus && userOrStatus.freezeSource) {
            const fs = String(userOrStatus.freezeSource).toUpperCase();
            if (fs === 'ADMIN') freezeText = 'Frozen (Admin)';
            else if (fs === 'CUSTOMER') freezeText = 'Frozen (Customer)';
        }
        return `<span class="status-pill" style="background:rgba(245,158,11,0.12); color:#D97706; border:1px solid rgba(245,158,11,0.3); font-weight:700;"><span class="status-dot" style="background:#F59E0B;"></span>${freezeText}</span>`;
    }
    if (label === 'COMPLETED') {
        return `<span class="status-pill status-completed"><span class="status-dot"></span>Completed</span>`;
    }
    if (label === 'BLOCKED' || label === 'FAILED') {
        return `<span class="status-pill status-blocked"><span class="status-dot"></span>${label === 'BLOCKED' ? 'Blocked' : 'Failed'}</span>`;
    }
    return `<span class="status-pill status-inactive"><span class="status-dot"></span>Inactive</span>`;
}

function opsStatusClass(status) {
    const s = opsStatusLabel(status);
    if (s === 'ACTIVE') return '';
    if (s === 'BLOCKED') return 'is-blocked';
    return 'is-off';
}

function opsIsActiveAccount(user) {
    if (!opsHasAccount(user)) return false;
    return opsStatusLabel(user) === 'ACTIVE';
}

function opsTxKind(tx) {
    const type = String(tx && tx.type ? tx.type : '').toUpperCase();
    if (type === 'DEPOSIT') return 'DEPOSIT';
    if (type === 'WITHDRAWAL') return 'WITHDRAWAL';
    if (type.includes('TRANSFER')) return 'TRANSFER';
    return type || '—';
}

function opsTxKindLabel(tx) {
    const kind = opsTxKind(tx);
    if (kind === 'DEPOSIT') return 'Deposit';
    if (kind === 'WITHDRAWAL') return 'Withdrawal';
    if (kind === 'TRANSFER') return 'Transfer';
    return kind;
}

function opsTxBadge(tx) {
    const kind = opsTxKind(tx);
    if (kind === 'DEPOSIT') {
        return `<span class="tx-type-pill tx-type-deposit"><svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" style="margin-right:4px;"><line x1="12" y1="5" x2="12" y2="19"></line><line x1="5" y1="12" x2="19" y2="12"></line></svg>Deposit</span>`;
    }
    if (kind === 'WITHDRAWAL') {
        return `<span class="tx-type-pill tx-type-withdrawal"><svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" style="margin-right:4px;"><line x1="7" y1="17" x2="17" y2="7"></line><polyline points="7 7 17 7 17 17"></polyline></svg>Withdrawal</span>`;
    }
    return `<span class="tx-type-pill tx-type-transfer"><svg width="11" height="11" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" style="margin-right:4px;"><path d="m17 2 4 4-4 4"></path><path d="M3 6h18"></path><path d="m7 22-4-4 4-4"></path><path d="M21 18H3"></path></svg>Transfer</span>`;
}

function opsTxAmtClass(tx) {
    const kind = opsTxKind(tx);
    if (kind === 'DEPOSIT') return 'is-credit';
    if (kind === 'WITHDRAWAL') return 'is-debit';
    if (kind === 'TRANSFER') return 'is-xfer';
    const amt = Number(tx && tx.amount || 0);
    if (amt < 0) return 'is-debit';
    if (amt > 0) return 'is-credit';
    return '';
}

function opsTxFormattedAmount(tx) {
    const kind = opsTxKind(tx);
    const amt = Number(tx && tx.amount || 0);
    const abs = Math.abs(amt).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    if (kind === 'DEPOSIT') return `+₹${abs}`;
    if (kind === 'WITHDRAWAL') return `−₹${abs}`;
    if (String(tx && tx.type).toUpperCase() === 'TRANSFER_SENT') return `−₹${abs}`;
    if (String(tx && tx.type).toUpperCase() === 'TRANSFER_RECEIVED') return `+₹${abs}`;
    return `₹${abs}`;
}
const opsTxAmtFormatted = opsTxFormattedAmount;

function opsTxParties(tx) {
    const kind = opsTxKind(tx);
    const who = tx && tx.username ? tx.username : '—';
    const desc = String(tx && tx.description ? tx.description : '');
    if (kind === 'DEPOSIT') return { from: 'Cash Deposit', to: who, line: who };
    if (kind === 'WITHDRAWAL') return { from: who, to: 'Cash Withdrawal', line: who };
    if (String(tx.type).toUpperCase() === 'TRANSFER_SENT') {
        const m = desc.match(/Transfer to ([^\s(]+)/i);
        const to = m ? m[1] : '—';
        return { from: who, to, line: who + ' → ' + to };
    }
    if (String(tx.type).toUpperCase() === 'TRANSFER_RECEIVED') {
        const m = desc.match(/Transfer from ([^\s(]+)/i);
        const from = m ? m[1] : '—';
        return { from, to: who, line: from + ' → ' + who };
    }
    return { from: who, to: '—', line: who };
}

function opsCopyBtn(text, label) {
    const value = opsAccountPlain(text) || text;
    if (!value) return '';
    return `<button type="button" class="btn-copy-inline" data-copy="${opsEscape(value)}" data-copy-label="${opsEscape(label || 'Account number')}" title="Copy ${opsEscape(label || 'Account number')}" style="border:none; background:transparent; cursor:pointer; color:var(--primary, #2563EB); display:inline-flex; align-items:center; vertical-align:middle; padding:2px 4px; margin-left:4px;">
        <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path></svg>
    </button>`;
}

function bindOpsCopies(root) {
    const scope = root || document;
    scope.querySelectorAll('[data-copy]').forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            if (typeof copyToClipboard === 'function') {
                copyToClipboard(btn.getAttribute('data-copy'), btn.getAttribute('data-copy-label') || 'Value');
            }
        });
    });
}

function opsTxRow(tx) {
    const parties = opsTxParties(tx);
    return `
        <tr>
            <td style="white-space:nowrap;">
                <div class="cell-date">
                    <span class="date-main">${opsEscape(opsDate(tx.createdAt))}</span>
                    <span class="date-time">${opsEscape(opsTime(tx.createdAt))}</span>
                </div>
            </td>
            <td>
                <span class="tx-ref-badge">${opsEscape(tx.transactionRef || '—')}</span>
            </td>
            <td>
                <div class="cust-cell">
                    <div class="cust-avatar-sm">${opsEscape(opsInitials(tx.username))}</div>
                    <div class="cust-info-block">
                        <span class="cust-name-main">${opsEscape(tx.username || '—')}</span>
                        <span class="cust-id-sub">${opsEscape(parties.line)}</span>
                    </div>
                </div>
            </td>
            <td>${opsTxBadge(tx)}</td>
            <td class="amt font-amount ${opsTxAmtClass(tx)}">${opsTxFormattedAmount(tx)}</td>
            <td>
                <span class="status-pill status-completed">
                    <span class="status-dot"></span>Completed
                </span>
            </td>
        </tr>`;
}

function opsTxCard(tx) {
    const parties = opsTxParties(tx);
    return `
        <article class="tx-card-mobile" style="background:var(--surface, #FFFFFF); border:1px solid var(--border, #E2E8F0); border-radius:14px; padding:18px; margin-bottom:12px;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
                <div class="cell-date">
                    <span class="date-main">${opsEscape(opsDate(tx.createdAt))}</span>
                    <span class="date-time">${opsEscape(opsTime(tx.createdAt))}</span>
                </div>
                ${opsTxBadge(tx)}
            </div>
            <div class="cust-cell" style="margin-bottom:10px;">
                <div class="cust-avatar-sm">${opsEscape(opsInitials(tx.username))}</div>
                <div class="cust-info-block">
                    <span class="cust-name-main">${opsEscape(tx.username || '—')}</span>
                    <span class="cust-id-sub">${opsEscape(parties.line)}</span>
                </div>
            </div>
            <div style="margin-bottom:12px;">
                <span class="tx-ref-badge">${opsEscape(tx.transactionRef || '—')}</span>
            </div>
            <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid var(--border-light, #F1F5F9); padding-top:10px;">
                <span class="font-amount ${opsTxAmtClass(tx)}" style="font-size:1.15rem; font-weight:800;">${opsTxFormattedAmount(tx)}</span>
                <span class="status-pill status-completed">
                    <span class="status-dot"></span>Completed
                </span>
            </div>
        </article>`;
}

function opsLedgerRow(tx) {
    const amt = Number(tx.amount || 0);
    const debit = amt < 0 ? `₹${Math.abs(amt).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}` : '';
    const credit = amt > 0 ? `₹${amt.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}` : '';
    return `
        <tr>
            <td style="white-space:nowrap;">
                <div class="cell-date">
                    <span class="date-main">${opsEscape(opsDate(tx.createdAt))}</span>
                    <span class="date-time">${opsEscape(opsTime(tx.createdAt))}</span>
                </div>
            </td>
            <td>
                <span class="tx-ref-badge">${opsEscape(tx.transactionRef || '—')}</span>
            </td>
            <td>
                <div class="cust-cell">
                    <div class="cust-avatar-sm">${opsEscape(opsInitials(tx.username))}</div>
                    <div class="cust-info-block">
                        <span class="cust-name-main">${opsEscape(tx.username || '—')}</span>
                        <span class="cust-id-sub">Customer</span>
                    </div>
                </div>
            </td>
            <td style="color:var(--text-muted, #64748B); max-width:240px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;">${opsEscape(tx.description || '—')}</td>
            <td>${opsTxBadge(tx)}</td>
            <td class="amt font-amount" style="color:${debit ? '#DC2626' : 'var(--muted, #94A3B8)'};">${debit || '—'}</td>
            <td class="amt font-amount" style="color:${credit ? '#059669' : 'var(--muted, #94A3B8)'};">${credit || '—'}</td>
            <td class="amt font-amount" style="color:var(--text, #0F172A); font-weight:800;">${tx.balance != null ? formatINR(tx.balance) : '—'}</td>
        </tr>`;
}

function opsLedgerCard(tx) {
    const amt = Number(tx.amount || 0);
    return `
        <article class="tx-card-mobile" style="background:var(--surface, #FFFFFF); border:1px solid var(--border, #E2E8F0); border-radius:14px; padding:18px; margin-bottom:12px;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:10px;">
                <div class="cell-date">
                    <span class="date-main">${opsEscape(opsDate(tx.createdAt))}</span>
                    <span class="date-time">${opsEscape(opsTime(tx.createdAt))}</span>
                </div>
                ${opsTxBadge(tx)}
            </div>
            <div class="cust-cell" style="margin-bottom:8px;">
                <div class="cust-avatar-sm">${opsEscape(opsInitials(tx.username))}</div>
                <div class="cust-info-block">
                    <span class="cust-name-main">${opsEscape(tx.username || '—')}</span>
                    <span class="cust-id-sub">${opsEscape(tx.description || 'General Ledger')}</span>
                </div>
            </div>
            <div style="margin-bottom:10px;">
                <span class="tx-ref-badge">${opsEscape(tx.transactionRef || '—')}</span>
            </div>
            <div style="display:flex; justify-content:space-between; align-items:center; border-top:1px solid var(--border-light, #F1F5F9); padding-top:10px;">
                <span class="font-amount ${opsTxAmtClass(tx)}" style="font-size:1.15rem; font-weight:800;">${opsTxFormattedAmount(tx)}</span>
                <span style="font-size:0.85rem; color:var(--muted, #64748B); font-weight:700; font-family:'JetBrains Mono', monospace;">Bal: ${tx.balance != null ? formatINR(tx.balance) : '—'}</span>
            </div>
        </article>`;
}

// Window Exports
window.injectOpsShell = injectOpsShell;
window.injectAdminShell = injectOpsShell;
window.toggleSidebar = toggleSidebar;
window.openNavDrawer = openNavDrawer;
window.closeNavDrawer = closeNavDrawer;
window.toggleUserDropdown = toggleUserDropdown;
window.opsEscape = opsEscape;
window.opsHello = opsHello;
window.opsHelloName = opsHelloName;
window.opsInitials = opsInitials;
window.opsDate = opsDate;
window.opsTime = opsTime;
window.opsAccount = opsAccount;
window.opsAccountPlain = opsAccountPlain;
window.opsHasAccount = opsHasAccount;
window.opsRole = opsRole;
window.fetchOpsUsers = fetchOpsUsers;
window.fetchOpsTransactions = fetchOpsTransactions;
window.opsSkeletonRows = opsSkeletonRows;
window.opsEmpty = opsEmpty;
window.opsError = opsError;
window.opsIsCustomer = opsIsCustomer;
window.opsStatus = opsStatus;
window.opsStatusLabel = opsStatusLabel;
window.opsStatusBadge = opsStatusBadge;
window.opsStatusClass = opsStatusClass;
window.opsIsActiveAccount = opsIsActiveAccount;
window.opsTxKind = opsTxKind;
window.opsTxKindLabel = opsTxKindLabel;
window.opsTxBadge = opsTxBadge;
window.opsTxAmtClass = opsTxAmtClass;
window.opsTxFormattedAmount = opsTxFormattedAmount;
window.opsTxAmtFormatted = opsTxAmtFormatted;
window.opsTxParties = opsTxParties;
window.opsCopyBtn = opsCopyBtn;
window.bindOpsCopies = bindOpsCopies;
window.opsTxRow = opsTxRow;
window.opsTxCard = opsTxCard;
window.opsLedgerRow = opsLedgerRow;
window.opsLedgerCard = opsLedgerCard;
