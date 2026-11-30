/* ============================================================
   管理后台：侧边栏折叠 / 多级导航 / 无刷新路由切换
   ============================================================ */
(function () {
    'use strict';

    var nav = document.querySelector('.admin-nav');
    var main = document.querySelector('.admin-main');
    if (!nav || !main) {
        return;
    }

    var body = document.body;
    var toggle = document.querySelector('[data-admin-nav-toggle]');
    var mobileQuery = window.matchMedia('(max-width: 1024px)');
    var storageKey = 'hs.admin.nav.collapsed';
    var requestToken = 0;

    /* ---------- 侧边栏折叠 / 移动端抽屉 ---------- */
    var backdrop = document.createElement('div');
    backdrop.className = 'admin-nav-backdrop';
    document.body.appendChild(backdrop);

    function isMobile() {
        return mobileQuery.matches;
    }

    function readCollapsed() {
        try {
            return window.localStorage.getItem(storageKey) === '1';
        } catch (e) {
            return false;
        }
    }

    function saveCollapsed(collapsed) {
        try {
            window.localStorage.setItem(storageKey, collapsed ? '1' : '0');
        } catch (e) {
            /* 忽略隐私模式下的存储异常 */
        }
    }

    function syncToggle() {
        if (!toggle) {
            return;
        }
        var expanded = isMobile()
                ? body.classList.contains('admin-nav-open')
                : !body.classList.contains('admin-nav-collapsed');
        toggle.setAttribute('aria-expanded', expanded ? 'true' : 'false');
        var text = toggle.querySelector('.admin-nav-toggle-text');
        if (text) {
            text.textContent = expanded ? '收起' : '导航';
        }
    }

    function closeMobileNav() {
        body.classList.remove('admin-nav-open');
        syncToggle();
    }

    if (toggle) {
        toggle.addEventListener('click', function () {
            if (isMobile()) {
                body.classList.toggle('admin-nav-open');
            } else {
                saveCollapsed(body.classList.toggle('admin-nav-collapsed'));
            }
            syncToggle();
        });
    }

    backdrop.addEventListener('click', closeMobileNav);

    if (!isMobile() && readCollapsed()) {
        body.classList.add('admin-nav-collapsed');
    }
    syncToggle();

    function onViewportChange() {
        body.classList.remove('admin-nav-open');
        syncToggle();
    }

    if (mobileQuery.addEventListener) {
        mobileQuery.addEventListener('change', onViewportChange);
    } else if (mobileQuery.addListener) {
        mobileQuery.addListener(onViewportChange);
    }

    /* ---------- 导航激活态同步 ---------- */
    function navKeyFor(urlStr) {
        var url = new URL(urlStr, location.origin);
        var path = url.pathname.replace(/\/+$/, '') || '/';

        if (path === '/admin') {
            return 'adminHome';
        }
        if (path === '/admin/applications') {
            var status = url.searchParams.get('status') || '';
            if (status === '待审核') {
                return 'appsPending';
            }
            if (status === '已通过') {
                return 'appsApproved';
            }
            if (status === '已驳回') {
                return 'appsRejected';
            }
            return 'appsAll';
        }
        if (path.indexOf('/admin/applications/') === 0) {
            return 'appsAll';
        }
        if (path === '/admin/logs') {
            return 'logs';
        }
        return '';
    }

    function syncActive(urlStr) {
        var key = navKeyFor(urlStr);
        var activeLink = null;

        nav.querySelectorAll('.admin-nav-link').forEach(function (link) {
            var active = link.getAttribute('data-nav') === key;
            link.classList.toggle('is-active', active);
            if (active) {
                link.setAttribute('aria-current', 'page');
                activeLink = link;
            } else {
                link.removeAttribute('aria-current');
            }
        });

        nav.querySelectorAll('.admin-nav-group, .admin-nav-sub').forEach(function (group) {
            group.classList.remove('has-active');
        });

        if (!activeLink) {
            return;
        }

        var node = activeLink.parentElement;
        while (node && node !== nav) {
            if (node.tagName === 'DETAILS') {
                node.open = true;
            }
            if (node.classList && (node.classList.contains('admin-nav-group')
                    || node.classList.contains('admin-nav-sub'))) {
                node.classList.add('has-active');
            }
            node = node.parentElement;
        }
    }

    /* ---------- 无刷新路由切换 ---------- */
    function isAdminUrl(href) {
        try {
            var url = new URL(href, location.origin);
            return url.origin === location.origin
                    && (url.pathname === '/admin' || url.pathname.indexOf('/admin/') === 0);
        } catch (e) {
            return false;
        }
    }

    function load(url, mode) {
        var token = ++requestToken;
        main.classList.add('is-loading');

        fetch(url, {
            credentials: 'same-origin',
            headers: { 'X-Requested-With': 'XMLHttpRequest' }
        }).then(function (response) {
            if (response.redirected && !isAdminUrl(response.url)) {
                window.location.href = response.url;
                return null;
            }
            if (!response.ok) {
                window.location.href = url;
                return null;
            }
            return response.text();
        }).then(function (html) {
            if (html === null || token !== requestToken) {
                return;
            }
            var doc = new DOMParser().parseFromString(html, 'text/html');
            var nextMain = doc.querySelector('.admin-main');
            if (!nextMain) {
                window.location.href = url;
                return;
            }

            main.replaceWith(document.importNode(nextMain, true));
            main = document.querySelector('.admin-main');
            document.title = doc.title || document.title;

            if (mode === 'push') {
                history.pushState({ hsAdmin: true }, '', url);
            } else if (mode === 'replace') {
                history.replaceState({ hsAdmin: true }, '', url);
            }

            syncActive(new URL(url, location.origin).href);
            closeMobileNav();
            if (window.HS && window.HS.initContent) {
                window.HS.initContent(document);
            }
            window.scrollTo(0, 0);
        }).catch(function () {
            if (token === requestToken) {
                window.location.href = url;
            }
        }).finally(function () {
            if (token === requestToken && main) {
                main.classList.remove('is-loading');
            }
        });
    }

    document.addEventListener('click', function (event) {
        if (event.defaultPrevented || event.button !== 0
                || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
            return;
        }
        var link = event.target.closest ? event.target.closest('a[href]') : null;
        if (!link || link.hasAttribute('download') || link.hasAttribute('data-full-reload')) {
            return;
        }
        if (link.target && link.target !== '_self') {
            return;
        }
        var href = link.getAttribute('href');
        if (!href || href.charAt(0) === '#' || href.indexOf('javascript:') === 0) {
            return;
        }
        if (!isAdminUrl(link.href)) {
            return;
        }
        event.preventDefault();
        var target = new URL(link.href);
        var nextUrl = target.pathname + target.search;
        if (nextUrl === location.pathname + location.search) {
            closeMobileNav();
            return;
        }
        load(nextUrl, 'push');
    });

    /* 筛选表单等 GET 请求同样走无刷新切换 */
    document.addEventListener('submit', function (event) {
        var form = event.target;
        if (!form || form.method !== 'get' || !form.closest('.admin-main')) {
            return;
        }
        var action = form.getAttribute('action') || location.pathname;
        if (!isAdminUrl(action)) {
            return;
        }
        event.preventDefault();

        var cleaned = new URLSearchParams();
        new FormData(form).forEach(function (value, key) {
            if (value !== '') {
                cleaned.append(key, value);
            }
        });
        var query = cleaned.toString();
        var target = new URL(action, location.origin);
        load(target.pathname + (query ? '?' + query : ''), 'push');
    });

    window.addEventListener('popstate', function (event) {
        if (!event.state || !event.state.hsAdmin) {
            window.location.reload();
            return;
        }
        load(location.pathname + location.search, 'none');
    });

    history.replaceState({ hsAdmin: true }, '', location.pathname + location.search);
    syncActive(location.href);
})();
