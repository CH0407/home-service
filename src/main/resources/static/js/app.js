/* ============================================================
   家政上门服务平台 - 全局交互脚本
   ============================================================ */
(function () {
    'use strict';

    /* ---------- 提示消息：支持手动关闭 + 自动淡出 ---------- */
    function initAlerts(root) {
        root.querySelectorAll('.alert').forEach(function (alert) {
            if (alert.dataset.alertReady) {
                return;
            }
            alert.dataset.alertReady = '1';

            var close = document.createElement('button');
            close.type = 'button';
            close.className = 'alert-close';
            close.setAttribute('aria-label', '关闭提示');
            close.innerHTML = '&times;';
            close.addEventListener('click', function () {
                alert.remove();
            });
            alert.appendChild(close);

            // 错误提示停留更久，方便阅读
            var delay = alert.classList.contains('alert-error') ? 8000 : 4500;
            window.setTimeout(function () {
                alert.classList.add('alert-fade');
                window.setTimeout(function () {
                    if (alert.parentNode) {
                        alert.parentNode.removeChild(alert);
                    }
                }, 320);
            }, delay);
        });
    }

    /* ---------- 表单提交：显示加载遮罩并防止重复提交 ---------- */
    var mask = null;

    function showLoading() {
        if (mask) {
            return;
        }
        mask = document.createElement('div');
        mask.className = 'loading-mask';
        mask.innerHTML = '<div class="loading-box"><span class="spinner"></span><span>处理中，请稍候…</span></div>';
        document.body.appendChild(mask);
    }

    document.addEventListener('submit', function (event) {
        var form = event.target;
        if (!form || form.method !== 'post' || event.defaultPrevented) {
            return;
        }
        showLoading();
        var buttons = form.querySelectorAll('button[type="submit"], input[type="submit"]');
        window.setTimeout(function () {
            buttons.forEach(function (btn) {
                btn.disabled = true;
                btn.classList.add('is-loading');
                if (btn.tagName === 'BUTTON' && !btn.dataset.originalText) {
                    btn.dataset.originalText = btn.textContent;
                    btn.textContent = '处理中…';
                }
            });
        }, 0);
    });

    /* ---------- 用户菜单：点击外部或按 Esc 关闭 ---------- */
    document.querySelectorAll('details.nav-usermenu').forEach(function (menu) {
        document.addEventListener('click', function (event) {
            if (menu.open && !menu.contains(event.target)) {
                menu.open = false;
            }
        });
        menu.addEventListener('keydown', function (event) {
            if (event.key === 'Escape' && menu.open) {
                menu.open = false;
                var summary = menu.querySelector('summary');
                if (summary) {
                    summary.focus();
                }
            }
        });
    });

    /* ---------- 控制台侧栏：≤1024px 默认折叠，桌面端展开 ---------- */
    var sidebarDrawer = document.querySelector('details.sidebar-drawer');
    if (sidebarDrawer) {
        var sidebarBreakpoint = window.matchMedia('(max-width: 1024px)');
        var syncSidebar = function (event) {
            sidebarDrawer.open = !event.matches;
        };
        syncSidebar(sidebarBreakpoint);
        if (sidebarBreakpoint.addEventListener) {
            sidebarBreakpoint.addEventListener('change', syncSidebar);
        } else if (sidebarBreakpoint.addListener) {
            sidebarBreakpoint.addListener(syncSidebar);
        }
    }

    /* ---------- 批量审核：全选、已选计数与二次确认 ---------- */
    function initBatchForms(root) {
        root.querySelectorAll('form[data-batch-form]').forEach(function (form) {
            if (form.dataset.batchReady) {
                return;
            }
            form.dataset.batchReady = '1';

            var selectAll = form.querySelector('[data-batch-all]');
        var items = Array.prototype.slice.call(form.querySelectorAll('[data-batch-item]:not([disabled])'));
        var counter = form.querySelector('[data-batch-count]');

        function checkedCount() {
            return items.filter(function (item) {
                return item.checked;
            }).length;
        }

        function refreshCount() {
            var count = checkedCount();
            if (counter) {
                counter.textContent = '已选 ' + count + ' 条';
            }
            if (selectAll) {
                selectAll.checked = count === items.length && count > 0;
                selectAll.indeterminate = count > 0 && count < items.length;
            }
        }

        if (selectAll) {
            selectAll.addEventListener('change', function () {
                items.forEach(function (item) {
                    item.checked = selectAll.checked;
                });
                refreshCount();
            });
        }

        items.forEach(function (item) {
            item.addEventListener('change', refreshCount);
        });

        refreshCount();

        form.addEventListener('submit', function (event) {
            var count = checkedCount();
            if (count === 0) {
                event.preventDefault();
                window.alert('请先勾选需要审核的申请');
                return;
            }
            var action = event.submitter ? event.submitter.value : '';
            var note = form.querySelector('input[name="note"]');
            if (action === 'reject' && (!note || !note.value.trim())) {
                event.preventDefault();
                window.alert('批量驳回时必须填写驳回理由');
                return;
            }
            var label = action === 'reject' ? '批量驳回' : '批量通过';
            if (!window.confirm('确认对已选 ' + count + ' 条申请执行「' + label + '」？操作将立即更新状态并通知申请人。')) {
                event.preventDefault();
            }
        });
        });
    }

    initAlerts(document);
    initBatchForms(document);

    // 供无刷新内容切换复用：重新绑定新插入内容中的交互
    window.HS = window.HS || {};
    window.HS.initContent = function (root) {
        initAlerts(root || document);
        initBatchForms(root || document);
    };

    /* ---------- 从浏览器缓存返回时清理遮罩状态 ---------- */
    window.addEventListener('pageshow', function () {
        if (mask && mask.parentNode) {
            mask.parentNode.removeChild(mask);
            mask = null;
        }
        document.querySelectorAll('.is-loading').forEach(function (btn) {
            btn.disabled = false;
            btn.classList.remove('is-loading');
            if (btn.tagName === 'BUTTON' && btn.dataset.originalText) {
                btn.textContent = btn.dataset.originalText;
            }
        });
    });
})();
