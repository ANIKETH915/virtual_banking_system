/**
 * VirtualBank — Centralized API & Client Engine
 */
const API_BASE_URL = window.ENV_API_URL || (
    (window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1' || window.location.protocol === 'file:')
        ? 'http://localhost:8080/api'
        : 'https://virtual-banking-system-1-cccq.onrender.com/api'
);

const AUTH_KEYS = ['vbs_token', 'vbs_username', 'vbs_role', 'vbs_account_number', 'vbs_fullname'];

function getAuthItem(key) {
    return localStorage.getItem(key) || sessionStorage.getItem(key);
}

function getToken() {
    return getAuthItem('vbs_token');
}

function getUsername() {
    return getAuthItem('vbs_username') || '';
}

function getRole() {
    return getAuthItem('vbs_role') || '';
}

function getAccountNumber() {
    return getAuthItem('vbs_account_number') || '';
}

function getFullName() {
    return getAuthItem('vbs_fullname') || '';
}

function getAuthUser() {
    const u = getUsername();
    return {
        token: getToken() || '',
        username: u,
        fullName: getFullName() || u,
        role: getRole(),
        accountNumber: getAccountNumber()
    };
}

function setAuth(data, remember = true) {
    const store = remember ? localStorage : sessionStorage;
    const other = remember ? sessionStorage : localStorage;
    AUTH_KEYS.forEach((key) => other.removeItem(key));
    store.setItem('vbs_token', data.token);
    store.setItem('vbs_username', data.username);
    store.setItem('vbs_role', data.role);
    store.setItem('vbs_account_number', data.accountNumber);
    if (data.fullName) {
        store.setItem('vbs_fullname', data.fullName);
    }
    const role = String(data.role || '').trim().toUpperCase();
    const admin = role === 'ROLE_ADMIN' || role === 'ADMIN';
    rememberPinSet(admin ? true : !!data.pinSet);
    clearPendingMoneyTx();
    clearTxResult();
}

function updateStoredUsername(username) {
    if (localStorage.getItem('vbs_token')) {
        localStorage.setItem('vbs_username', username);
    }
    if (sessionStorage.getItem('vbs_token')) {
        sessionStorage.setItem('vbs_username', username);
    }
}

function clearAuth() {
    AUTH_KEYS.forEach((key) => {
        localStorage.removeItem(key);
        sessionStorage.removeItem(key);
    });
    sessionStorage.removeItem('vbs_pin_set');
    sessionStorage.removeItem('vbs_account_status');
    currentAccountCache = null;
    clearPendingMoneyTx();
    clearTxResult();
}

function isAuthenticated() {
    return !!getToken();
}

function isAdminRole() {
    const role = String(getRole() || '').trim().toUpperCase();
    return role === 'ROLE_ADMIN' || role === 'ADMIN';
}

function homeForRole() {
    if (isAdminRole()) return 'admin.html';
    if (sessionStorage.getItem('vbs_pin_set') === '0') return 'pin-setup.html';
    return 'dashboard.html';
}

function rememberPinSet(pinSet) {
    sessionStorage.setItem('vbs_pin_set', pinSet ? '1' : '0');
}

const PENDING_TX_KEY = 'vbs_pending_tx';
const TX_RESULT_KEY = 'vbs_tx_result';

async function beginMoneyAuthorization(pending) {
    try {
        const acc = await fetchCurrentAccount(true);
        const card = await fetchCurrentCard(true);
        applyAccountTransactionRestrictions(acc, card);
        if (!guardFinancialAction()) return;
    } catch (_) {
        if (isFinancialTransactionBlocked()) {
            showToast('Card is frozen. Transactions are not permitted.', 'error');
        } else {
            showFrozenAccountToast();
        }
        return;
    }
    const action = pending && pending.action;
    if (!action || !['deposit', 'withdraw', 'transfer'].includes(action)) {
        showToast('Unable to start authorization.', 'error');
        return;
    }
    sessionStorage.setItem(PENDING_TX_KEY, JSON.stringify(pending));
    window.location.href = 'pin-authorize.html';
}

function getPendingMoneyTx() {
    try {
        const raw = sessionStorage.getItem(PENDING_TX_KEY);
        if (!raw) return null;
        const pending = JSON.parse(raw);
        if (!pending || !['deposit', 'withdraw', 'transfer'].includes(pending.action)) return null;
        if (pending.amount == null || Number(pending.amount) <= 0) return null;
        if (pending.action === 'transfer' && !pending.recipient) return null;
        return pending;
    } catch (_) {
        return null;
    }
}

function clearPendingMoneyTx() {
    sessionStorage.removeItem(PENDING_TX_KEY);
}

function stashTxResult(result) {
    sessionStorage.setItem(TX_RESULT_KEY, JSON.stringify(result));
}

function takeTxResult() {
    try {
        const raw = sessionStorage.getItem(TX_RESULT_KEY);
        sessionStorage.removeItem(TX_RESULT_KEY);
        return raw ? JSON.parse(raw) : null;
    } catch (_) {
        sessionStorage.removeItem(TX_RESULT_KEY);
        return null;
    }
}

function clearTxResult() {
    sessionStorage.removeItem(TX_RESULT_KEY);
}

function requireAuth() {
    if (!isAuthenticated()) {
        window.location.replace('login.html');
        throw new Error('redirect');
    }
}

function requireAdmin() {
    requireAuth();
    if (!isAdminRole()) {
        window.location.replace(homeForRole());
        throw new Error('redirect');
    }
}

function requireCustomer(options) {
    requireAuth();
    if (isAdminRole()) {
        window.location.replace('admin.html');
        throw new Error('redirect');
    }
    const skipPinSetup = options && options.skipPinSetup;
    if (skipPinSetup) return;

    const flag = sessionStorage.getItem('vbs_pin_set');
    if (flag === '0') {
        window.location.replace('pin-setup.html');
        throw new Error('redirect');
    }
    if (flag !== '1') {
        apiFetch('/auth/pin/status').then((res) => {
            const set = !!(res.data && res.data.pinSet);
            rememberPinSet(set);
            if (!set && !/pin-setup\.html$/.test(window.location.pathname)) {
                window.location.replace('pin-setup.html');
            }
        }).catch(() => { /* keep the page; APIs still require auth */ });
    }
}

function formatINR(value) {
    const n = Number(value || 0);
    return '₹' + n.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function formatINRSigned(value) {
    const n = Number(value || 0);
    const abs = Math.abs(n).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    if (n > 0) return '+₹' + abs;
    if (n < 0) return '−₹' + abs;
    return '₹' + abs;
}

function formatAccountGrouped(num) {
    if (!num || num === 'N/A') return 'VB··········';
    const clean = compactBankRef(num);
    const match = clean.match(/^(VB)(\d+)$/i);
    if (match) {
        const chunks = match[2].match(/.{1,4}/g) || [];
        return match[1].toUpperCase() + ' ' + chunks.join(' ');
    }
    return clean;
}

function compactBankRef(value) {
    return String(value || '').trim().replace(/[\s-]/g, '');
}

function amountClass(type, amount) {
    if (type === 'DEPOSIT' || Number(amount) > 0 && type !== 'TRANSFER_SENT') {
        if (type === 'TRANSFER_RECEIVED' || type === 'DEPOSIT') return 'amt-credit';
    }
    if (type === 'WITHDRAWAL' || type === 'TRANSFER_SENT' || Number(amount) < 0) {
        if (String(type).includes('TRANSFER')) return 'amt-transfer';
        return 'amt-debit';
    }
    if (String(type).includes('TRANSFER')) return 'amt-transfer';
    return Number(amount) >= 0 ? 'amt-credit' : 'amt-debit';
}

function typeLabel(type) {
    const map = {
        DEPOSIT: 'Deposit',
        WITHDRAWAL: 'Withdrawal',
        TRANSFER_SENT: 'Transfer sent',
        TRANSFER_RECEIVED: 'Transfer received'
    };
    return map[type] || type || '—';
}

function initialsOf(name) {
    const s = (name || 'U').trim();
    return s.substring(0, 2).toUpperCase();
}

function copyToClipboard(text, label = 'Account number') {
    if (!text) {
        showToast('Nothing to copy.', 'error');
        return;
    }
    if (navigator.clipboard) {
        navigator.clipboard.writeText(text).then(() => {
            showToast(`${label} copied.`, 'success');
        }).catch(() => {
            showToast(`Unable to copy ${label.toLowerCase()}.`, 'error');
        });
    } else {
        const input = document.createElement('input');
        input.value = text;
        document.body.appendChild(input);
        input.select();
        document.execCommand('copy');
        document.body.removeChild(input);
        showToast(`${label} copied.`, 'success');
    }
}

function showToast(message, type = 'success') {
    let container = document.getElementById('toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'toast-container';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.className = `vb-toast ${type === 'error' ? 'error' : (type === 'info' ? 'info' : 'success')}`;
    toast.setAttribute('role', 'status');
    toast.innerHTML = `
        <div>${message}</div>
        <button type="button" aria-label="Dismiss">×</button>
    `;
    toast.querySelector('button').addEventListener('click', () => toast.remove());
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transition = 'opacity 0.25s ease';
        setTimeout(() => toast.remove(), 250);
    }, 4500);
}

function showProgress() {
    let bar = document.getElementById('vb-progress');
    if (!bar) {
        bar = document.createElement('div');
        bar.id = 'vb-progress';
        bar.className = 'vb-progress';
        document.body.appendChild(bar);
    }
    bar.classList.remove('done');
    bar.classList.add('active');
}

function hideProgress() {
    const bar = document.getElementById('vb-progress');
    if (!bar) return;
    bar.classList.add('done');
    bar.classList.remove('active');
    setTimeout(() => {
        bar.classList.remove('done');
        bar.style.width = '';
    }, 400);
}

function normalizeApiEndpoint(endpoint) {
    let cleanEndpoint = String(endpoint || '');
    if (cleanEndpoint.startsWith('/api/')) {
        cleanEndpoint = cleanEndpoint.substring(4);
    } else if (cleanEndpoint.startsWith('api/')) {
        cleanEndpoint = cleanEndpoint.substring(3);
    }
    if (!cleanEndpoint.startsWith('/')) {
        cleanEndpoint = '/' + cleanEndpoint;
    }
    const q = cleanEndpoint.indexOf('?');
    if (q >= 0) {
        cleanEndpoint = cleanEndpoint.substring(0, q);
    }
    if (cleanEndpoint.length > 1 && cleanEndpoint.endsWith('/')) {
        cleanEndpoint = cleanEndpoint.slice(0, -1);
    }
    return cleanEndpoint;
}

function isFinancialMutatingEndpoint(method, endpoint) {
    const reqMethod = String(method || 'GET').toUpperCase();
    if (reqMethod !== 'POST' && reqMethod !== 'PUT' && reqMethod !== 'PATCH') {
        return false;
    }
    const cleanEndpoint = normalizeApiEndpoint(endpoint);
    return cleanEndpoint === '/accounts/deposit'
        || cleanEndpoint === '/accounts/withdraw'
        || cleanEndpoint === '/transfers'
        || cleanEndpoint === '/cards/pay'
        || cleanEndpoint === '/cards/payment'
        || cleanEndpoint === '/cards/controls'
        || cleanEndpoint === '/cards/freeze';
}

async function apiFetch(endpoint, options = {}) {
    const token = getToken();
    const skipFreezeGuard = options.skipFreezeGuard === true;
    const restOptions = { ...options };
    delete restOptions.skipFreezeGuard;

    const headers = {
        'Content-Type': 'application/json',
        ...restOptions.headers
    };

    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }

    showProgress();
    try {
        let response;
        try {
            const cleanEndpoint = normalizeApiEndpoint(endpoint);
            const reqMethod = (restOptions.method || 'GET').toUpperCase();

            if (isFinancialMutatingEndpoint(reqMethod, cleanEndpoint) && !skipFreezeGuard) {
                const acc = await fetchCurrentAccount(true);
                if (!isAccountTransactable(acc)) {
                    applyAccountTransactionRestrictions(acc, currentCardCache);
                    hideProgress();
                    const msg = isAccountFrozen(acc)
                        ? 'Account is frozen. Transactions are not permitted.'
                        : (isAccountClosed(acc)
                            ? 'This account has been closed. Financial transactions are not permitted.'
                            : 'Account is frozen. Transactions are not permitted.');
                    showToast(msg, 'error');
                    throw new Error(msg);
                }
                const card = await fetchCurrentCard(true);
                applyAccountTransactionRestrictions(acc, card);
                if (cleanEndpoint !== '/cards/freeze' && (isFinancialTransactionBlocked(card) || getCardStatus(card) !== 'ACTIVE')) {
                    hideProgress();
                    const msg = 'Card is frozen. Transactions are not permitted.';
                    showToast(msg, 'error');
                    throw new Error(msg);
                }
            }

            response = await fetch(`${API_BASE_URL}${cleanEndpoint}${String(endpoint || '').includes('?') ? String(endpoint).slice(String(endpoint).indexOf('?')) : ''}`, {
                ...restOptions,
                headers,
                cache: restOptions.cache || 'no-store'
            });
        } catch (networkErr) {
            if (networkErr && (
                networkErr.message === 'Account is frozen. Transactions are not permitted.'
                || networkErr.message === 'This account has been closed. Financial transactions are not permitted.'
                || networkErr.message === 'Card is frozen. This operation is not permitted.'
                || networkErr.message === 'Card is frozen. Transactions are not permitted.'
            )) {
                throw networkErr;
            }
            throw new Error('Unable to reach VirtualBank. Please try again.');
        }

        let data = null;
        try {
            data = await response.json();
            const reqMethod = (restOptions.method || 'GET').toUpperCase();
            const parsedEndpoint = normalizeApiEndpoint(endpoint);

            if (parsedEndpoint === '/accounts' && reqMethod === 'GET' && data && data.data) {
                currentAccountCache = data.data;
                if (data.data.status) {
                    sessionStorage.setItem('vbs_account_status', String(data.data.status).toUpperCase());
                }
            }
            if ((parsedEndpoint === '/cards' && reqMethod === 'GET' && data && data.data)
                || (parsedEndpoint === '/cards/freeze' && data && data.data)
                || (parsedEndpoint === '/cards/controls' && data && data.data)) {
                currentCardCache = data.data;
            }
        } catch (e) {
            if (data === null) {
                data = { success: false, message: 'Request failed' };
            }
        }

        const publicAuth = endpoint === '/auth/login' || endpoint === '/auth/register';
        if (response.status === 401 && !publicAuth) {
            clearAuth();
            window.location.href = 'login.html';
            throw new Error((data && data.message) || 'Please sign in again.');
        }

        if (response.status >= 500) {
            throw new Error('Something went wrong while processing your request. Please try again.');
        }

        if (!response.ok || (data && data.success === false)) {
            let msg = (data && data.message) || 'Request failed';
            if (msg === 'Validation failed' && data.data && typeof data.data === 'object') {
                const first = Object.values(data.data).find((v) => typeof v === 'string' && v);
                if (first) msg = first;
            }
            throw new Error(msg);
        }

        return data;
    } finally {
        hideProgress();
    }
}

function injectAppShell(activePage) {
    const user = getAuthUser() || {};
    const username = (user.username || getUsername() || 'Aniketh').replace(/&/g,'&amp;').replace(/</g,'&lt;');
    const fullName = (user.fullName || getFullName() || username).replace(/&/g,'&amp;').replace(/</g,'&lt;');
    const avatarInitials = (fullName.split(' ').map(n => n[0]).join('').substring(0, 2) || 'VB').toUpperCase();

    const PAGE_TITLES = {
        'dashboard': 'Dashboard',
        'account': 'Accounts',
        'deposit': 'Deposit & Withdraw',
        'withdraw': 'Deposit & Withdraw',
        'transfer': 'Send Money',
        'passbook': 'Transaction History',
        'cards': 'Virtual Cards',
        'security': 'Security Center',
        'profile': 'Settings & Profile'
    };
    const pageTitle = PAGE_TITLES[activePage] || 'VirtualBank';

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
                    <input type="text" id="topbar-search-input" class="search-input bk-search-input" placeholder="Search transactions, accounts, cards…" aria-label="Search" autocomplete="off" oninput="handleGlobalSearchInput(this.value)">
                    <div id="topbar-search-dropdown" class="user-dropdown-card hidden" style="position:absolute; top:calc(100% + 8px); left:0; width:100%; min-width:340px; max-height:360px; overflow-y:auto; z-index:1100; box-shadow:0 12px 32px rgba(0,0,0,0.18);">
                        <div id="topbar-search-results"></div>
                    </div>
                </div>
            </div>

            <div class="topbar-right bk-topbar-right">
                <!-- Notifications Button with Dropdown -->
                <div class="user-menu-wrapper" style="position:relative;" id="topbar-notif-menu">
                    <button type="button" id="notif-bell-btn" class="icon-btn bk-icon-btn" aria-label="Notifications" onclick="toggleNotificationsMenu(event)" style="position:relative;">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                            <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path>
                            <path d="M13.73 21a2 2 0 0 1-3.46 0"></path>
                        </svg>
                        <span id="notif-count-badge" class="notif-dot bk-notif-dot hidden" style="font-size:10px; font-weight:800; display:none; align-items:center; justify-content:center; width:18px; height:18px; border-radius:50%; background:#EF4444; color:#fff; position:absolute; top:-4px; right:-4px;">0</span>
                    </button>
                    <div id="notifications-popover" class="user-dropdown-card hidden" style="position:absolute; right:0; top:calc(100% + 10px); width:350px; max-height:420px; display:flex; flex-direction:column; z-index:1100; box-shadow:0 12px 32px rgba(0,0,0,0.2);">
                        <div style="display:flex; justify-content:space-between; align-items:center; padding:12px 16px; border-bottom:1px solid var(--vb-border-light);">
                            <strong style="font-size:14px; color:var(--vb-text-navy);">Notifications</strong>
                            <button type="button" onclick="markAllNotificationsRead()" style="background:none; border:none; color:var(--vb-primary); font-size:12px; font-weight:600; cursor:pointer;">Mark all read</button>
                        </div>
                        <div id="notifications-list-container" style="overflow-y:auto; max-height:340px;">
                            <div style="padding:20px; text-align:center; color:var(--vb-text-muted); font-size:13px;">No notifications yet.</div>
                        </div>
                    </div>
                </div>

                <!-- Profile Menu with Dropdown -->
                <div class="profile-menu bk-profile-menu user-menu-wrapper" id="topbar-user-menu">
                    <button type="button" class="profile-avatar-wrap bk-avatar-wrap" onclick="toggleUserDropdown(event)" aria-expanded="false" aria-haspopup="true" aria-label="User account menu" style="border:none; background:transparent; cursor:pointer;">
                        <div class="profile-avatar bk-avatar">${avatarInitials}</div>
                        <div class="profile-info bk-profile-details" style="text-align:left;">
                            <span class="profile-name bk-profile-name">${username}</span>
                            <span class="profile-role bk-profile-role">Customer</span>
                        </div>
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                            <polyline points="6 9 12 15 18 9"></polyline>
                        </svg>
                    </button>

                    <div id="user-dropdown-card" class="user-dropdown-card hidden">
                        <div class="user-dropdown-header">
                            <div style="font-weight:700; color:var(--vb-text-navy); font-size:14px;">${fullName}</div>
                            <div style="font-size:12px; color:var(--vb-text-muted);">@${username}</div>
                        </div>
                        <a href="profile.html" target="_self" class="user-dropdown-item">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"></path><circle cx="12" cy="7" r="4"></circle></svg>
                            <span>Profile</span>
                        </a>
                        <a href="profile.html#preferences" target="_self" class="user-dropdown-item">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"></circle><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l-.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"></path></svg>
                            <span>Account Settings</span>
                        </a>
                        <a href="security.html" target="_self" class="user-dropdown-item">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"></rect><path d="M7 11V7a5 5 0 0 1 10 0v4"></path></svg>
                            <span>Security Center</span>
                        </a>
                        <button type="button" class="user-dropdown-item" onclick="toggleTheme()">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" id="theme-toggle-icon"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path></svg>
                            <span id="theme-toggle-text">Dark Mode</span>
                        </button>
                        <div style="height:1px; background:var(--vb-border-light); margin:4px 0;"></div>
                        <button type="button" class="user-dropdown-item" style="color:#DC2626;" onclick="handleLogout()">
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
        <aside id="sidebar" class="sidebar bk-sidebar" aria-label="Customer navigation">
            <!-- Sidebar Brand Header -->
            <div class="sidebar-brand bk-sidebar-brand">
                <a href="dashboard.html" target="_self" class="brand-link bk-brand-link" onclick="closeNavDrawer()">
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
                    <span class="nav-section-title bk-nav-section-title">MENU</span>
                    
                    <a href="dashboard.html" target="_self" class="nav-item bk-nav-item ${activePage === 'dashboard' ? 'is-active' : ''}" title="Dashboard" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="3" y="3" width="7" height="7" rx="1.5"></rect><rect x="14" y="3" width="7" height="7" rx="1.5"></rect><rect x="14" y="14" width="7" height="7" rx="1.5"></rect><rect x="3" y="14" width="7" height="7" rx="1.5"></rect></svg>
                        <span class="nav-label bk-nav-label">Dashboard</span>
                        ${activePage === 'dashboard' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="account.html" target="_self" class="nav-item bk-nav-item ${activePage === 'account' ? 'is-active' : ''}" title="Accounts" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M3 21h18M3 10h18M5 10v11M19 10v11M9 10v11M15 10v11M12 3l9 7H3l9-7z"></path></svg>
                        <span class="nav-label bk-nav-label">Accounts</span>
                        ${activePage === 'account' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="deposit.html" target="_self" class="nav-item bk-nav-item ${activePage === 'deposit' || activePage === 'withdraw' ? 'is-active' : ''}" title="Deposit & Withdraw" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M17 3v18M7 21V3M21 7l-4-4-4 4M3 17l4 4 4-4"></path></svg>
                        <span class="nav-label bk-nav-label">Deposit &amp; Withdraw</span>
                        ${activePage === 'deposit' || activePage === 'withdraw' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="transfer.html" target="_self" class="nav-item bk-nav-item ${activePage === 'transfer' ? 'is-active' : ''}" title="Send Money" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><line x1="22" y1="2" x2="11" y2="13"></line><polygon points="22 2 15 22 11 13 2 9 22 2"></polygon></svg>
                        <span class="nav-label bk-nav-label">Send Money</span>
                        ${activePage === 'transfer' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="passbook.html" target="_self" class="nav-item bk-nav-item ${activePage === 'passbook' ? 'is-active' : ''}" title="Transaction History" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line></svg>
                        <span class="nav-label bk-nav-label">Transaction History</span>
                        ${activePage === 'passbook' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="cards.html" target="_self" class="nav-item bk-nav-item ${activePage === 'cards' ? 'is-active' : ''}" title="Cards" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"></rect><line x1="1" y1="10" x2="23" y2="10"></line></svg>
                        <span class="nav-label bk-nav-label">Cards</span>
                        ${activePage === 'cards' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>

                    <a href="security.html" target="_self" class="nav-item bk-nav-item ${activePage === 'security' ? 'is-active' : ''}" title="Security" onclick="closeNavDrawer()">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"></rect><path d="M7 11V7a5 5 0 0 1 10 0v4"></path></svg>
                        <span class="nav-label bk-nav-label">Security</span>
                        ${activePage === 'security' ? '<span class="active-pill bk-active-pill"></span>' : ''}
                    </a>
                </div>
            </nav>

            <!-- Bottom Support & Logout -->
            <div class="sidebar-bottom bk-sidebar-bottom">
                <a href="mailto:support@virtualbank.com" target="_self" class="nav-item bk-nav-item" title="Help & Support" onclick="closeNavDrawer()">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="10"></circle><path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path><line x1="12" y1="17" x2="12.01" y2="17"></line></svg>
                    <span class="nav-label bk-nav-label">Help &amp; Support</span>
                </a>

                <a href="profile.html" target="_self" class="nav-item bk-nav-item ${activePage === 'profile' ? 'is-active' : ''}" title="Settings" onclick="closeNavDrawer()">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><circle cx="12" cy="12" r="3"></circle><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l-.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"></path></svg>
                    <span class="nav-label bk-nav-label">Settings</span>
                </a>

                <button type="button" class="logout-btn" onclick="handleLogout()" title="Logout">
                    <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"></path><polyline points="16 17 21 12 16 7"></polyline><line x1="21" y1="12" x2="9" y2="12"></line></svg>
                    <span class="nav-label bk-nav-label">Logout</span>
                </button>
            </div>
        </aside>
    `;

    // DOM Normalization: Ensure .dashboard-shell and .dashboard-body exist
    let shell = document.querySelector('.dashboard-shell');
    const header = document.getElementById('shell-header');
    const sidebar = document.getElementById('shell-sidebar');
    const main = document.getElementById('main-content');

    if (!shell && sidebar && header && main) {
        shell = document.createElement('div');
        shell.className = 'dashboard-shell';
        sidebar.parentNode.insertBefore(shell, sidebar);
        shell.appendChild(sidebar);
        
        const body = document.createElement('div');
        body.className = 'dashboard-body';
        body.appendChild(header);
        body.appendChild(main);
        shell.appendChild(body);
    }

    const headerContainer = document.getElementById('shell-header');
    if (headerContainer) headerContainer.innerHTML = headerHtml;

    const sidebarContainer = document.getElementById('shell-sidebar');
    if (sidebarContainer) sidebarContainer.innerHTML = sidebarHtml;

    // Load unread notifications badge
    updateNotificationBadge();
}

function toggleSidebar() {
    const drawer = document.getElementById('sidebar');
    if (!drawer) return;
    const isOpen = drawer.classList.contains('is-open');
    if (isOpen) {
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
        // Trigger reflow for transition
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
        }, 280);
    }
    if (btn) btn.setAttribute('aria-expanded', 'false');
    document.body.classList.remove('drawer-open');
}

function handleLogout() {
    closeNavDrawer();
    clearAuth();
    showToast('You have been signed out.', 'info');
    setTimeout(() => { window.location.href = 'index.html'; }, 400);
}

document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
        closeNavDrawer();
        const dropdown = document.getElementById('user-dropdown-card');
        if (dropdown) dropdown.classList.add('hidden');
    }
});

// Theme Management Engine
function initTheme() {
    const saved = localStorage.getItem('vb_theme') || 'light';
    applyTheme(saved);

    // Watch OS color-scheme changes if 'system' theme is chosen
    if (window.matchMedia) {
        window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => {
            if (localStorage.getItem('vb_theme') === 'system') {
                applyTheme('system');
            }
        });
    }
}

function applyTheme(theme) {
    let effective = theme;
    if (theme === 'system') {
        effective = (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'dark' : 'light';
    }
    const isDark = effective === 'dark';
    if (isDark) {
        document.documentElement.classList.add('theme-dark');
        document.body.classList.add('theme-dark');
    } else {
        document.documentElement.classList.remove('theme-dark');
        document.body.classList.remove('theme-dark');
    }
    localStorage.setItem('vb_theme', theme);
    updateThemeUI(isDark, theme);
    window.dispatchEvent(new CustomEvent('themeChanged', { detail: { theme, effective, isDark } }));
}

function toggleTheme() {
    const current = localStorage.getItem('vb_theme') || 'light';
    let next;
    if (current === 'light') next = 'dark';
    else if (current === 'dark') next = 'light';
    else next = (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'light' : 'dark';
    applyTheme(next);
}

function updateThemeUI(isDark, theme) {
    const icon = document.getElementById('theme-toggle-icon');
    const text = document.getElementById('theme-toggle-text');
    if (icon) {
        icon.innerHTML = isDark 
            ? '<circle cx="12" cy="12" r="5"></circle><line x1="12" y1="1" x2="12" y2="3"></line><line x1="12" y1="21" x2="12" y2="23"></line><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line><line x1="1" y1="12" x2="3" y2="12"></line><line x1="21" y1="12" x2="23" y2="12"></line><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line>'
            : '<path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path>';
    }
    if (text) {
        text.textContent = isDark ? 'Light Mode' : 'Dark Mode';
    }

    // Also sync appearance cards if present on profile.html
    const selectedMode = theme || (isDark ? 'dark' : 'light');
    document.querySelectorAll('#section-appearance .payment-method-card').forEach(c => c.classList.remove('is-active'));
    const activeCard = document.getElementById('theme-card-' + selectedMode);
    if (activeCard) activeCard.classList.add('is-active');
}

function toggleUserDropdown(e) {
    if (e) e.stopPropagation();
    const dropdown = document.getElementById('user-dropdown-card');
    if (dropdown) {
        dropdown.classList.toggle('hidden');
    }
    const notifPop = document.getElementById('notifications-popover');
    if (notifPop) notifPop.classList.add('hidden');
}

// Global Search Engine
let searchDebounceTimer = null;
function handleGlobalSearchInput(query) {
    clearTimeout(searchDebounceTimer);
    const dropdown = document.getElementById('topbar-search-dropdown');
    const resultsContainer = document.getElementById('topbar-search-results');
    if (!query || query.trim().length < 2) {
        if (dropdown) dropdown.classList.add('hidden');
        return;
    }

    searchDebounceTimer = setTimeout(async () => {
        try {
            if (resultsContainer) {
                resultsContainer.innerHTML = '<div style="padding:16px; text-align:center; font-size:13px; color:var(--vb-text-muted);">Searching banking records…</div>';
            }
            if (dropdown) dropdown.classList.remove('hidden');

            const res = await apiFetch('/search?q=' + encodeURIComponent(query.trim()));
            if (!res.success || !res.data) {
                if (resultsContainer) resultsContainer.innerHTML = '<div style="padding:16px; text-align:center; font-size:13px; color:var(--vb-text-muted);">No records found.</div>';
                return;
            }

            const data = res.data;
            const hasTx = data.transactions && data.transactions.length > 0;
            const hasAcc = data.account != null;
            const hasCards = data.cards && data.cards.length > 0;

            if (!hasTx && !hasAcc && !hasCards) {
                if (resultsContainer) resultsContainer.innerHTML = '<div style="padding:16px; text-align:center; font-size:13px; color:var(--vb-text-muted);">No matching transactions, accounts or cards found.</div>';
                return;
            }

            let html = '';

            // Account section
            if (hasAcc) {
                html += `
                    <div style="padding:8px 12px 4px 12px; font-size:11px; font-weight:700; color:var(--vb-text-muted); text-transform:uppercase; letter-spacing:0.5px;">Account</div>
                    <a href="account.html" target="_self" class="user-dropdown-item" style="display:flex; justify-content:space-between; align-items:center;">
                        <div>
                            <div style="font-weight:700; color:var(--vb-text-navy); font-size:13px;">${data.account.accountNumber}</div>
                            <span style="font-size:11px; color:var(--vb-text-muted);">Savings · Status: ${data.account.status}</span>
                        </div>
                        <div style="font-weight:700; color:var(--vb-text-navy); font-size:13px;">₹${Number(data.account.balance || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</div>
                    </a>
                `;
            }

            // Cards section
            if (hasCards) {
                html += `
                    <div style="padding:8px 12px 4px 12px; font-size:11px; font-weight:700; color:var(--vb-text-muted); text-transform:uppercase; letter-spacing:0.5px;">Cards</div>
                `;
                data.cards.forEach(c => {
                    html += `
                        <a href="cards.html" target="_self" class="user-dropdown-item" style="display:flex; justify-content:space-between; align-items:center;">
                            <div>
                                <div style="font-weight:700; color:var(--vb-text-navy); font-size:13px;">${c.maskedCardNumber}</div>
                                <span style="font-size:11px; color:var(--vb-text-muted);">${c.cardHolderName} · ${c.isFrozen ? 'BLOCKED' : 'ACTIVE'}</span>
                            </div>
                            <span class="active-badge-pill" style="font-size:10px; padding:2px 8px;">${c.isFrozen ? 'Frozen' : 'Active'}</span>
                        </a>
                    `;
                });
            }

            // Transactions section
            if (hasTx) {
                html += `
                    <div style="padding:8px 12px 4px 12px; font-size:11px; font-weight:700; color:var(--vb-text-muted); text-transform:uppercase; letter-spacing:0.5px;">Transactions</div>
                `;
                data.transactions.forEach(t => {
                    const isCredit = Number(t.amount) > 0;
                    const sign = isCredit ? '+' : '-';
                    const color = isCredit ? 'var(--vb-success)' : 'var(--vb-text-navy)';
                    html += `
                        <a href="passbook.html" target="_self" class="user-dropdown-item" style="display:flex; justify-content:space-between; align-items:center;">
                            <div>
                                <div style="font-weight:600; color:var(--vb-text-navy); font-size:13px;">${t.description || t.type}</div>
                                <span style="font-size:11px; color:var(--vb-text-muted);">${t.transactionRef} · ${new Date(t.createdAt).toLocaleDateString('en-IN', { day: '2-digit', month: 'short' })}</span>
                            </div>
                            <div style="font-weight:700; color:${color}; font-size:13px;">${sign}₹${Math.abs(t.amount).toLocaleString('en-IN', { minimumFractionDigits: 2 })}</div>
                        </a>
                    `;
                });
            }

            if (resultsContainer) resultsContainer.innerHTML = html;
        } catch (err) {
            if (resultsContainer) resultsContainer.innerHTML = '<div style="padding:16px; text-align:center; font-size:13px; color:var(--vb-danger);">Search unavailable.</div>';
        }
    }, 280);
}

// Notifications Engine
async function updateNotificationBadge() {
    try {
        const res = await apiFetch('/notifications/unread-count');
        if (res.success && res.data) {
            const count = res.data.unreadCount || 0;
            const badge = document.getElementById('notif-count-badge');
            if (badge) {
                if (count > 0) {
                    badge.textContent = count > 99 ? '99+' : count;
                    badge.style.display = 'inline-flex';
                    badge.classList.remove('hidden');
                } else {
                    badge.style.display = 'none';
                    badge.classList.add('hidden');
                }
            }
        }
    } catch (_) {}
}

async function toggleNotificationsMenu(e) {
    if (e) e.stopPropagation();
    const popover = document.getElementById('notifications-popover');
    if (!popover) return;

    const isHidden = popover.classList.contains('hidden');
    // close other dropdowns
    const userDropdown = document.getElementById('user-dropdown-card');
    if (userDropdown) userDropdown.classList.add('hidden');
    const searchDropdown = document.getElementById('topbar-search-dropdown');
    if (searchDropdown) searchDropdown.classList.add('hidden');

    if (isHidden) {
        popover.classList.remove('hidden');
        loadNotificationsList();
    } else {
        popover.classList.add('hidden');
    }
}

async function loadNotificationsList() {
    const listContainer = document.getElementById('notifications-list-container');
    if (!listContainer) return;
    listContainer.innerHTML = '<div style="padding:20px; text-align:center; font-size:13px; color:var(--vb-text-muted);">Loading alerts…</div>';

    try {
        const res = await apiFetch('/notifications');
        if (res.success && res.data && Array.isArray(res.data.notifications)) {
            const list = res.data.notifications;
            if (list.length === 0) {
                listContainer.innerHTML = '<div style="padding:24px 16px; text-align:center; font-size:13px; color:var(--vb-text-muted);">You are completely up to date. No new alerts.</div>';
                return;
            }

            listContainer.innerHTML = list.map(n => {
                const dateStr = new Date(n.createdAt).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' });
                const unreadBg = !n.isRead ? 'background:rgba(37, 99, 235, 0.05);' : '';
                const unreadDot = !n.isRead ? '<span style="display:inline-block; width:6px; height:6px; border-radius:50%; background:#2563EB; margin-left:6px;"></span>' : '';
                const safeTitle = (n.title || '').replace(/'/g, "\\'");
                const safeMsg = (n.message || '').replace(/'/g, "\\'");
                return `
                    <div onclick="handleNotificationItemClick(${n.id}, '${safeTitle}', '${safeMsg}')" style="padding:12px 16px; border-bottom:1px solid var(--vb-border-light); cursor:pointer; transition:background-color 0.15s; ${unreadBg}">
                        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:4px;">
                            <strong style="font-size:13px; color:var(--vb-text-navy);">${n.title}${unreadDot}</strong>
                            <span style="font-size:11px; color:var(--vb-text-muted);">${dateStr}</span>
                        </div>
                        <p style="font-size:12px; color:var(--vb-text-muted); margin:0; line-height:1.4;">${n.message}</p>
                    </div>
                `;
            }).join('');
        }
    } catch (_) {
        listContainer.innerHTML = '<div style="padding:20px; text-align:center; font-size:13px; color:var(--vb-danger);">Failed to load notifications.</div>';
    }
}

async function handleNotificationItemClick(id, title, message) {
    try {
        await apiFetch(`/notifications/${id}/read`, { method: 'PUT' });
        updateNotificationBadge();
    } catch (_) {}

    const text = ((title || '') + ' ' + (message || '')).toLowerCase();
    if (text.includes('card') || text.includes('cvv') || text.includes('limit')) {
        window.location.href = 'cards.html';
    } else if (text.includes('security') || text.includes('pin') || text.includes('password')) {
        window.location.href = 'security.html';
    } else if (text.includes('account')) {
        window.location.href = 'account.html';
    } else {
        window.location.href = 'passbook.html';
    }
}

async function markNotificationSingle(id) {
    try {
        await apiFetch(`/notifications/${id}/read`, { method: 'PUT' });
        updateNotificationBadge();
        loadNotificationsList();
    } catch (_) {}
}

async function markAllNotificationsRead() {
    try {
        await apiFetch('/notifications/read-all', { method: 'PUT' });
        updateNotificationBadge();
        loadNotificationsList();
        showToast('All notifications marked as read.', 'success');
    } catch (_) {}
}

document.addEventListener('click', (e) => {
    const menu = document.getElementById('topbar-user-menu');
    const dropdown = document.getElementById('user-dropdown-card');
    if (dropdown && !dropdown.classList.contains('hidden')) {
        if (!menu || !menu.contains(e.target)) {
            dropdown.classList.add('hidden');
        }
    }

    const notifMenu = document.getElementById('topbar-notif-menu');
    const notifPop = document.getElementById('notifications-popover');
    if (notifPop && !notifPop.classList.contains('hidden')) {
        if (!notifMenu || !notifMenu.contains(e.target)) {
            notifPop.classList.add('hidden');
        }
    }

    const searchWrap = document.querySelector('.search-wrap');
    const searchDropdown = document.getElementById('topbar-search-dropdown');
    if (searchDropdown && !searchDropdown.classList.contains('hidden')) {
        if (!searchWrap || !searchWrap.contains(e.target)) {
            searchDropdown.classList.add('hidden');
        }
    }
});

// -----------------------------------------------------------------------------
// Strict Same-Tab Navigation Enforcer & Global Link Guard
// -----------------------------------------------------------------------------
function neutralizeBaseTarget() {
    const baseEls = document.querySelectorAll('base[target]');
    baseEls.forEach(b => {
        if (b.getAttribute('target') !== '_self') {
            b.setAttribute('target', '_self');
        }
    });
}

function enforceInternalLinkTargets() {
    neutralizeBaseTarget();
    document.querySelectorAll('a[href]').forEach(a => {
        const href = a.getAttribute('href');
        if (!href || href.startsWith('#') || href.startsWith('javascript:') || href.startsWith('mailto:') || href.startsWith('tel:')) {
            return;
        }
        const isExternal = (href.startsWith('http://') || href.startsWith('https://')) && !href.startsWith(window.location.origin);
        if (!isExternal) {
            if (!a.getAttribute('target') || a.getAttribute('target') === '_blank') {
                a.setAttribute('target', '_self');
            }
        }
    });
}

// -----------------------------------------------------------------------------
// Centralized Account Status & Transaction Restrictions Engine
// Source of truth: GET /api/accounts → data.status  (accounts.status in PostgreSQL)
// Never use card.isFrozen / card.status as the account freeze condition.
// -----------------------------------------------------------------------------
let currentAccountCache = null;
let currentCardCache = null;

function resolveAccountObject(payload) {
    if (!payload || typeof payload !== 'object') return null;
    if (payload.status && (payload.accountNumber != null || payload.balance != null || payload.username != null)) {
        return payload;
    }
    if (payload.data && payload.data.status && (payload.data.accountNumber != null || payload.data.balance != null)) {
        return payload.data;
    }
    if (payload.account && payload.account.status) {
        return payload.account;
    }
    if (payload.data && payload.data.account && payload.data.account.status) {
        return payload.data.account;
    }
    if (payload.data && typeof payload.data === 'object') {
        return payload.data;
    }
    return payload;
}

async function fetchCurrentAccount(forceRefresh = false) {
    if (!forceRefresh && currentAccountCache && currentAccountCache.status) {
        return currentAccountCache;
    }
    const res = await apiFetch('/accounts', { cache: 'no-store', skipFreezeGuard: true });
    const acc = resolveAccountObject(res);
    if (!acc) {
        throw new Error('Account details unavailable');
    }
    currentAccountCache = acc;
    if (acc.status) {
        sessionStorage.setItem('vbs_account_status', String(acc.status).toUpperCase());
    }
    return acc;
}

function getAccountStatus(account) {
    const src = resolveAccountObject(account) || currentAccountCache;
    if (src && src.status) {
        return String(src.status).trim().toUpperCase();
    }
    const stored = sessionStorage.getItem('vbs_account_status');
    if (stored) {
        return String(stored).trim().toUpperCase();
    }
    return '';
}

function isAccountFrozen(account) {
    return getAccountStatus(account) === 'FROZEN';
}

function isAccountClosed(account) {
    return getAccountStatus(account) === 'CLOSED';
}

function isAccountTransactable(account) {
    return getAccountStatus(account) === 'ACTIVE';
}

function getAccountFreezeSource(account) {
    const src = resolveAccountObject(account) || currentAccountCache;
    if (src && src.freezeSource) {
        return String(src.freezeSource).trim().toUpperCase();
    }
    return '';
}

function isAccountAdminFrozen(account) {
    return isAccountFrozen(account) && getAccountFreezeSource(account) === 'ADMIN';
}

function getCardStatus(card) {
    const src = card || currentCardCache;
    if (!src || typeof src !== 'object') return '';
    if (src.status) return String(src.status).trim().toUpperCase();
    if (src.isFrozen !== undefined && src.isFrozen !== null) return src.isFrozen ? 'FROZEN' : 'ACTIVE';
    if (src.frozen !== undefined && src.frozen !== null) return src.frozen ? 'FROZEN' : 'ACTIVE';
    return '';
}

function isFinancialTransactionBlocked(card) {
    return isCardFrozen(card);
}

function isFinancialTxAllowed(account, card) {
    const c = card || currentCardCache;
    if (isCardFrozen(c)) return false;
    const a = account || currentAccountCache;
    return isAccountTransactable(a);
}

function isCardFrozen(card) {
    const src = card || currentCardCache;
    if (!src || typeof src !== 'object') return false;
    const raw = (src.isFrozen !== undefined && src.isFrozen !== null) ? src.isFrozen : src.frozen;
    if (raw === true || raw === 1 || raw === '1') return true;
    if (typeof raw === 'string' && raw.toLowerCase() === 'true') return true;
    return String(src.status || '').toUpperCase() === 'FROZEN';
}

function isCardPaymentAllowed(account, card) {
    if (isCardFrozen(card)) return false;
    if (isAccountFrozen(account) || !isAccountTransactable(account)) return false;
    return true;
}

async function fetchCurrentCard(forceRefresh = false) {
    if (!forceRefresh && currentCardCache) {
        return currentCardCache;
    }
    const res = await apiFetch('/cards', { cache: 'no-store', skipFreezeGuard: true });
    if (res && res.data) {
        currentCardCache = res.data;
        return currentCardCache;
    }
    throw new Error('Card details unavailable');
}

function applyCardPaymentRestrictions(card) {
    if (card) {
        currentCardCache = card;
    }
    const payBtn = document.getElementById('btn-card-pay');
    const payAmt = document.getElementById('card-pay-amount');
    const payMerch = document.getElementById('card-pay-merchant');
    if (!payBtn && !payAmt && !payMerch) {
        return;
    }

    const cardFrozen = isCardFrozen(currentCardCache);
    const payBlocked = currentCardCache == null || cardFrozen || isAccountFrozen() || !isFinancialTxAllowed();

    if (payBtn) {
        setControlDisabled(payBtn, payBlocked);
        if (!payBlocked) {
            payBtn.disabled = false;
            payBtn.removeAttribute('disabled');
        }
    }
    [payAmt, payMerch].forEach((el) => {
        if (!el) return;
        el.disabled = payBlocked;
        el.readOnly = payBlocked;
        el.style.cursor = payBlocked ? 'not-allowed' : '';
        if (payBlocked) el.setAttribute('disabled', 'true');
        else el.removeAttribute('disabled');
    });

    const disableTxControls = cardFrozen || !isFinancialTxAllowed();
    ['switch-online', 'switch-contactless', 'switch-intl', 'switch-atm', 'input-daily-limit'].forEach((id) => {
        const el = document.getElementById(id);
        if (!el) return;
        el.disabled = disableTxControls;
        if (disableTxControls) {
            el.setAttribute('disabled', 'true');
            const sw = el.closest('.vb-switch');
            if (sw) {
                sw.style.opacity = '0.5';
                sw.style.cursor = 'not-allowed';
            }
        } else {
            el.removeAttribute('disabled');
            const sw = el.closest('.vb-switch');
            if (sw) {
                sw.style.opacity = '';
                sw.style.cursor = '';
            }
        }
    });
}

function showFrozenCardToast() {
    showToast('Card is frozen. Transactions are not permitted.', 'error');
}

function showFrozenAccountToast() {
    showToast('Account is frozen. Transactions are not permitted.', 'error');
}

function guardFinancialAction() {
    if (getCardStatus() !== 'ACTIVE') {
        showFrozenCardToast();
        return false;
    }
    if (isAccountTransactable()) return true;
    if (isAccountClosed()) {
        showToast('This account has been closed. Financial transactions are not permitted.', 'error');
    } else {
        showFrozenAccountToast();
    }
    return false;
}

function setControlDisabled(el, restricted) {
    if (!el) return;
    const formControl = el.tagName === 'BUTTON' || el.tagName === 'INPUT' || el.tagName === 'SELECT' || el.tagName === 'TEXTAREA';
    el.disabled = !!restricted;
    if (restricted) {
        el.setAttribute('disabled', 'true');
        el.setAttribute('aria-disabled', 'true');
        el.dataset.frozenAction = 'true';
    } else {
        if (formControl) {
            el.disabled = false;
        }
        el.removeAttribute('disabled');
        el.removeAttribute('aria-disabled');
        delete el.dataset.frozenAction;
    }
}

const FINANCIAL_BUTTON_IDS = [
    'hero-deposit-btn', 'hero-send-btn',
    'qa-deposit-btn', 'qa-withdraw-btn', 'qa-transfer-btn', 'qa-pay-btn', 'qa-deposit-empty-btn',
    'btn-deposit-submit', 'btn-withdraw-submit',
    'btn-review-transfer', 'modal-confirm-btn', 'btn-modal-submit', 'modal-submit-btn',
    'btn-card-pay', 'card-pay-submit', 'pay-submit-btn', 'btn-pay', 'payment-submit-btn'
];

const FINANCIAL_INPUT_IDS = [
    'dep-amount', 'wd-amount', 'dep-note',
    'recipient', 'amount', 'description',
    'pay-amount', 'merchant', 'payment-amount', 'card-pay-amount', 'card-pay-merchant'
];

/**
 * Called on every customer page load.
 * Fetches current card.status from GET /api/cards (not JWT / localStorage).
 */
async function autoApplyFreezeRestrictions() {
    if (!isAuthenticated() || isAdminRole()) return;
    applyAccountTransactionRestrictions(currentAccountCache || { status: '' }, currentCardCache);
    try {
        const acc = await fetchCurrentAccount(true);
        let card = currentCardCache;
        try {
            card = await fetchCurrentCard(true);
        } catch (_) { /* keep fail-closed if card cannot be loaded */ }
        applyAccountTransactionRestrictions(acc, card);
    } catch (e) {
        applyAccountTransactionRestrictions(currentAccountCache || { status: '' }, currentCardCache);
    }
}

function applyAccountTransactionRestrictions(account, card) {
    const resolved = resolveAccountObject(account) || account;
    if (resolved && resolved.status) {
        currentAccountCache = resolved;
        sessionStorage.setItem('vbs_account_status', String(resolved.status).toUpperCase());
    }
    if (card && typeof card === 'object') {
        currentCardCache = card;
    }

    const status = getAccountStatus(resolved);
    const frozen = status === 'FROZEN';
    const closed = status === 'CLOSED';
    const adminFrozen = frozen && getAccountFreezeSource(resolved) === 'ADMIN';
    const accountRestricted = status !== 'ACTIVE';
    const cardBlocked = isCardFrozen(currentCardCache);
    const restricted = accountRestricted || cardBlocked;
    const toastMessage = frozen
        ? (adminFrozen
            ? 'Account frozen by administrator. Contact support to unfreeze.'
            : 'Account is frozen. Transactions are not permitted.')
        : (closed
            ? 'This account has been closed. Financial transactions are not permitted.'
            : (cardBlocked
                ? 'Card is frozen. Transactions are not permitted.'
                : 'Account is frozen. Transactions are not permitted.'));

    const bannerMsg = frozen
        ? (adminFrozen
            ? 'Your account has been frozen by an administrator. Please contact support to unfreeze.'
            : 'Account is frozen. Transactions are not permitted.')
        : (closed
            ? 'This account has been closed. Financial transactions are not permitted.'
            : 'Card is frozen. Transactions are not permitted.');
    const bannerTitle = frozen ? (adminFrozen ? 'Account Frozen by Administrator' : 'Account Frozen') : (closed ? 'Account Closed' : 'Card Frozen');
    const statusLabelText = frozen ? (adminFrozen ? 'FROZEN (ADMIN)' : 'FROZEN ACCOUNT') : (closed ? 'CLOSED ACCOUNT' : (status === 'ACTIVE' ? 'ACTIVE ACCOUNT' : 'ACCOUNT'));

    const statusLabel = document.getElementById('account-status-text');
    if (statusLabel && status) {
        statusLabel.textContent = statusLabelText;
    }
    const statusDot = document.getElementById('account-status-dot');
    if (statusDot && status) {
        statusDot.style.background = frozen ? '#F59E0B' : (closed ? '#EF4444' : '#10B981');
    }
    const statusPill = document.getElementById('account-status-pill');
    if (statusPill && status) {
        if (frozen) {
            statusPill.style.background = 'rgba(245,158,11,0.12)';
            statusPill.style.color = '#D97706';
            statusPill.style.borderColor = 'rgba(245,158,11,0.3)';
        } else if (closed) {
            statusPill.style.background = '#FEF2F2';
            statusPill.style.color = '#B91C1C';
            statusPill.style.borderColor = '#FCA5A5';
        } else {
            statusPill.style.background = '';
            statusPill.style.color = '';
            statusPill.style.borderColor = '';
        }
    }

    const alertBanner = document.getElementById('closed-alert-banner');
    if (alertBanner) {
        if (frozen || closed || cardBlocked) {
            alertBanner.classList.remove('hidden');
            alertBanner.style.background = frozen ? '#FFFBEB' : '#FEF2F2';
            alertBanner.style.borderColor = frozen ? '#FCD34D' : '#FCA5A5';
            const bannerIcon = alertBanner.querySelector('div:first-child');
            if (bannerIcon) bannerIcon.textContent = (frozen || cardBlocked) ? '❄️' : '⛔';
            const titleEl = document.getElementById('closed-banner-title');
            if (titleEl) {
                titleEl.textContent = bannerTitle;
                titleEl.style.color = frozen ? '#92400E' : '#991B1B';
            }
            const msgEl = document.getElementById('closed-banner-msg');
            if (msgEl) {
                msgEl.textContent = frozen
                    ? 'Account is frozen. Transactions are not permitted.'
                    : (closed
                        ? 'This account has been closed. Financial transactions are not permitted.'
                        : 'Card is frozen. Transactions are not permitted.');
                msgEl.style.color = frozen ? '#B45309' : '#B91C1C';
            }
        } else {
            alertBanner.classList.add('hidden');
        }
    }

    const pageOwnedEnable = ['btn-review-transfer', 'btn-modal-submit', 'modal-confirm-btn', 'modal-submit-btn', 'btn-card-pay'];
    FINANCIAL_BUTTON_IDS.forEach((id) => {
        const el = document.getElementById(id);
        if (!el) return;
        if (restricted) {
            setControlDisabled(el, true);
        } else if (!pageOwnedEnable.includes(id)) {
            setControlDisabled(el, false);
        } else {
            el.removeAttribute('aria-disabled');
            delete el.dataset.frozenAction;
        }
    });

    document.querySelectorAll('[data-financial="true"], [data-financial-href]').forEach((el) => {
        setControlDisabled(el, restricted);
    });

    document.querySelectorAll('.quick-action-card').forEach((card) => {
        const href = (card.getAttribute('href') || card.getAttribute('data-financial-href') || '').toLowerCase();
        const isFinancial = card.getAttribute('data-financial') === 'true'
            || href.includes('deposit.html')
            || href.includes('transfer.html');
        if (!isFinancial) return;
        setControlDisabled(card, restricted);
        if (restricted) {
            card.style.opacity = '0.45';
            card.style.cursor = 'not-allowed';
        } else {
            card.style.opacity = '';
            card.style.cursor = '';
        }
    });

    FINANCIAL_INPUT_IDS.forEach((id) => {
        const el = document.getElementById(id);
        if (!el) return;
        el.disabled = restricted;
        el.readOnly = restricted;
        el.style.cursor = restricted ? 'not-allowed' : '';
        if (restricted) el.setAttribute('disabled', 'true');
        else el.removeAttribute('disabled');
    });

    document.querySelectorAll('#deposit-form .chip-btn, #withdraw-form .chip-btn, .quick-chip-group .chip-btn').forEach((b) => {
        b.disabled = restricted;
        b.style.opacity = restricted ? '0.5' : '';
        b.style.cursor = restricted ? 'not-allowed' : '';
    });

    document.querySelectorAll('#mode-deposit .payment-method-card').forEach((card) => {
        card.style.pointerEvents = restricted ? 'none' : '';
        card.style.opacity = restricted ? '0.5' : '';
    });

    ['switch-online', 'switch-contactless', 'switch-intl', 'switch-atm', 'input-daily-limit'].forEach((id) => {
        const el = document.getElementById(id);
        if (!el) return;
        el.disabled = restricted;
        if (restricted) {
            el.setAttribute('disabled', 'true');
            const sw = el.closest('.vb-switch');
            if (sw) {
                sw.style.opacity = '0.5';
                sw.style.cursor = 'not-allowed';
            }
        } else {
            el.removeAttribute('disabled');
            const sw = el.closest('.vb-switch');
            if (sw) {
                sw.style.opacity = '';
                sw.style.cursor = '';
            }
        }
    });

    const updateLimitBtn = document.querySelector('button[onclick="saveCardLimit()"]');
    if (updateLimitBtn) {
        setControlDisabled(updateLimitBtn, restricted);
    }

    const freezeCardBtn = document.getElementById('freeze-card-btn');
    if (freezeCardBtn && accountRestricted) {
        setControlDisabled(freezeCardBtn, true);
    } else if (freezeCardBtn && !accountRestricted) {
        freezeCardBtn.removeAttribute('disabled');
        freezeCardBtn.removeAttribute('aria-disabled');
        freezeCardBtn.disabled = false;
        delete freezeCardBtn.dataset.frozenAction;
    }

    applyCardPaymentRestrictions(currentCardCache);
}

function applyTransactionRestrictions(account) {
    applyAccountTransactionRestrictions(account, currentCardCache);
}

function isNavLink(el) {
    return el && (el.classList.contains('nav-item') || el.classList.contains('bk-nav-item'));
}

document.addEventListener('click', function(e) {
    const financialEl = e.target.closest('[data-financial="true"], [data-financial-href], #hero-deposit-btn, #hero-send-btn, #qa-deposit-btn, #qa-withdraw-btn, #qa-transfer-btn, #btn-deposit-submit, #btn-withdraw-submit, #btn-review-transfer, #modal-confirm-btn, #btn-card-pay, #btn-modal-submit');
    if (financialEl && !isNavLink(financialEl)) {
        if (financialEl.disabled || financialEl.getAttribute('aria-disabled') === 'true' || financialEl.dataset.frozenAction === 'true' || !isFinancialTxAllowed()) {
            e.preventDefault();
            e.stopImmediatePropagation();
            guardFinancialAction();
            return;
        }
        const href = financialEl.getAttribute('data-financial-href');
        if (href && financialEl.tagName === 'BUTTON' && !e.ctrlKey && !e.metaKey && !e.shiftKey && e.button === 0) {
            e.preventDefault();
            window.location.href = href;
            return;
        }
    }

    const anchor = e.target.closest('a');
    if (!anchor) return;

    const href = anchor.getAttribute('href');
    if (!href || href.startsWith('#') || href.startsWith('javascript:') || href.startsWith('mailto:') || href.startsWith('tel:')) {
        return;
    }

    const isExternal = (href.startsWith('http://') || href.startsWith('https://')) && !href.startsWith(window.location.origin);
    if (isExternal) {
        return;
    }

    if (anchor.dataset.frozenAction === 'true' || anchor.getAttribute('aria-disabled') === 'true') {
        e.preventDefault();
        e.stopImmediatePropagation();
        guardFinancialAction();
        return;
    }

    if (anchor.target && anchor.target !== '_self') {
        anchor.target = '_self';
    }

    if (!e.ctrlKey && !e.metaKey && !e.shiftKey && e.button === 0) {
        e.preventDefault();
        window.location.href = anchor.href;
    }
}, { capture: true });

document.addEventListener('submit', function(e) {
    const form = e.target;
    if (!form || !form.id) return;
    const financialForms = ['deposit-form', 'withdraw-form', 'transfer-form', 'payment-form', 'card-pay-form'];
    if (!financialForms.includes(form.id)) return;
    if (isFinancialTxAllowed()) return;
    e.preventDefault();
    e.stopImmediatePropagation();
    guardFinancialAction();
}, true);

// Run theme and link target enforcement on DOM ready
if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => {
        initTheme();
        enforceInternalLinkTargets();
    });
} else {
    initTheme();
    enforceInternalLinkTargets();
}

// Window Exports
window.toggleSidebar = toggleSidebar;
window.openNavDrawer = openNavDrawer;
window.closeNavDrawer = closeNavDrawer;
window.handleLogout = handleLogout;
window.injectAppShell = injectAppShell;
window.toggleTheme = toggleTheme;
window.applyTheme = applyTheme;
window.toggleUserDropdown = toggleUserDropdown;
window.getAuthUser = getAuthUser;
window.getFullName = getFullName;
window.getUsername = getUsername;
window.getAccountNumber = getAccountNumber;
window.getToken = getToken;
window.getRole = getRole;
window.isAuthenticated = isAuthenticated;
window.isAdminRole = isAdminRole;
window.handleGlobalSearchInput = handleGlobalSearchInput;
window.toggleNotificationsMenu = toggleNotificationsMenu;
window.markAllNotificationsRead = markAllNotificationsRead;
window.markNotificationSingle = markNotificationSingle;
window.handleNotificationItemClick = handleNotificationItemClick;
window.updateNotificationBadge = updateNotificationBadge;
window.enforceInternalLinkTargets = enforceInternalLinkTargets;
window.beginMoneyAuthorization = beginMoneyAuthorization;
window.fetchCurrentAccount = fetchCurrentAccount;
window.getAccountStatus = getAccountStatus;
window.isAccountFrozen = isAccountFrozen;
window.isAccountClosed = isAccountClosed;
window.isFinancialTxAllowed = isFinancialTxAllowed;
window.isAccountTransactable = isAccountTransactable;
window.getAccountFreezeSource = getAccountFreezeSource;
window.isAccountAdminFrozen = isAccountAdminFrozen;
window.getCardStatus = getCardStatus;
window.isFinancialTransactionBlocked = isFinancialTransactionBlocked;
window.isCardFrozen = isCardFrozen;
window.isCardPaymentAllowed = isCardPaymentAllowed;
window.fetchCurrentCard = fetchCurrentCard;
window.applyCardPaymentRestrictions = applyCardPaymentRestrictions;
window.guardFinancialAction = guardFinancialAction;
window.showFrozenAccountToast = showFrozenAccountToast;
window.showFrozenCardToast = showFrozenCardToast;
window.applyAccountTransactionRestrictions = applyAccountTransactionRestrictions;
window.applyTransactionRestrictions = applyTransactionRestrictions;
window.autoApplyFreezeRestrictions = autoApplyFreezeRestrictions;
window.togglePasswordVisibility = togglePasswordVisibility;

function togglePasswordVisibility(inputId, iconId) {
    const input = document.getElementById(inputId);
    const icon = document.getElementById(iconId);
    if (!input) return;
    if (input.type === 'password') {
        input.type = 'text';
        if (icon) {
            icon.innerHTML = '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.543-7a9.97 9.97 0 011.563-3.029m5.858.908a3 3 0 114.243 4.243M9.878 9.878l4.242 4.242M9.88 9.88l-3.29-3.29m7.532 7.532l3.29 3.29M3 3l3.59 3.59m0 0A9.953 9.953 0 0112 5c4.478 0 8.268 2.943 9.543 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21"/>';
        }
    } else {
        input.type = 'password';
        if (icon) {
            icon.innerHTML = '<path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3" stroke-width="2"/>';
        }
    }
}


