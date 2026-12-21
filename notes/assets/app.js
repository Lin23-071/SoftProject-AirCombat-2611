/* ================================================================
   笔记站运行时
   PAGES / MEMBERS / READBASE 由 build.mjs 注入（inline），本文件不声明。
   全部内容是内联的：没有 fetch、没有网络请求，file:// 双击即用。
   ================================================================ */
(function () {
  'use strict';

  var $ = function (s) { return document.querySelector(s); };
  var sidebar = $('#sidebar');
  var article = $('#article');
  var nav = $('#nav');
  var crumb = $('#crumb');
  var res = $('#res');
  var q = $('#q');
  var tocrail = $('#tocrail');

  var sections = {};
  Array.prototype.forEach.call(article.querySelectorAll('.page'), function (el) {
    sections[el.dataset.slug] = el;
  });

  var HOME = (function () {
    for (var i = 0; i < PAGES.length; i++) if (PAGES[i].h) return PAGES[i].s;
    return PAGES[0].s;
  })();

  var current = HOME;

  /* ------------------------------------------------ 路由 */
  function readHash() {
    var raw = '';
    try { raw = decodeURIComponent((location.hash || '').replace(/^#\/?/, '')); }
    catch (e) { raw = ''; }
    return Object.prototype.hasOwnProperty.call(sections, raw) ? raw : HOME;
  }

  function indexOf(slug) {
    for (var i = 0; i < PAGES.length; i++) if (PAGES[i].s === slug) return i;
    return -1;
  }

  function buildPagenav(slug) {
    var i = indexOf(slug);
    var prev = PAGES[i - 1];
    var next = PAGES[i + 1];
    var link = function (p, cls, arrow) {
      if (!p) return '<span></span>';
      return '<a class="' + cls + '" href="#/' + encodeURIComponent(p.s) + '">' + arrow + ' ' + p.t + '</a>';
    };
    $('#pagenav').innerHTML = link(prev, 'prev', '←') + link(next, 'next', '→');
  }

  function go(slug, opts) {
    opts = opts || {};
    var i = indexOf(slug);
    if (i < 0) slug = HOME;
    current = slug;
    var page = PAGES[i];
    for (var k in sections) {
      if (Object.prototype.hasOwnProperty.call(sections, k)) sections[k].hidden = (k !== slug);
    }
    Array.prototype.forEach.call(nav.querySelectorAll('a'), function (a) {
      if (a.dataset.slug === slug) a.classList.add('is-active');
      else a.classList.remove('is-active');
    });
    if (!opts.silent) location.hash = '#/' + encodeURIComponent(slug);
    crumb.innerHTML = '<b>' + (page.g || '笔记') + '</b> / ' + page.t;
    document.title = page.t + ' · 软件构造实践笔记';
    buildPagenav(slug);
    buildToc(page);
    sidebar.classList.remove('open');
    if (!opts.keep) window.scrollTo(0, 0);
  }

  window.addEventListener('hashchange', function () {
    var slug = readHash();
    if (!sections[slug] || sections[slug].hidden === false) return;
    go(slug, { silent: true, keep: true });
  });

  /* 站内链接：-[[]]- 生成的 href 走 #/ 路由；标题锚点走滚动 */
  document.addEventListener('click', function (e) {
    var a = e.target.closest ? e.target.closest('a') : null;
    if (!a) return;
    var href = a.getAttribute('href') || '';
    if (href.indexOf('#/') === 0) {
      e.preventDefault();
      var slug;
      try { slug = decodeURIComponent(href.slice(2)); } catch (err) { slug = href.slice(2); }
      go(slug);
    } else if (a.dataset.anchor) {
      e.preventDefault();
      var el = document.getElementById(a.dataset.anchor);
      if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  });

  /* ------------------------------------------------ 待办勾选持久化 */
  var LS_TODO = 'gc-notes-todo';

  function loadTodo() {
    try { return JSON.parse(localStorage.getItem(LS_TODO) || '{}'); } catch (e) { return {}; }
  }

  function saveTodo(o) {
    try { localStorage.setItem(LS_TODO, JSON.stringify(o)); } catch (e) { /* 隐身模式容错 */ }
  }

  function refreshProgress() {
    var seen = {};
    var done = 0;
    var total = 0;
    Array.prototype.forEach.call(document.querySelectorAll('input.task'), function (b) {
      if (Object.prototype.hasOwnProperty.call(seen, b.dataset.key)) return;
      seen[b.dataset.key] = b.checked;
      total++;
      if (b.checked) done++;
    });
    var pct = total ? Math.round((done / total) * 100) : 0;
    var bar = $('#sideBar');
    if (bar) bar.style.width = pct + '%';
    var num = $('#sideNum');
    if (num) num.textContent = done + '/' + total;
  }

  document.addEventListener('change', function (e) {
    if (!e.target || !e.target.classList || !e.target.classList.contains('task')) return;
    var box = e.target;
    var store = loadTodo();
    store[box.dataset.key] = box.checked;
    saveTodo(store);
    // 同一任务在看板页和原文页各有一个实例 —— 状态要同步过去
    Array.prototype.forEach.call(
      document.querySelectorAll('input.task[data-key="' + box.dataset.key + '"]'),
      function (b) { b.checked = box.checked; }
    );
    refreshProgress();
    refreshReadUI();
  });

  (function restore() {
    var store = loadTodo();
    Array.prototype.forEach.call(document.querySelectorAll('input.task'), function (b) {
      if (Object.prototype.hasOwnProperty.call(store, b.dataset.key)) b.checked = !!store[b.dataset.key];
    });
    refreshProgress();
  })();

  /* ------------------------------------------------ 已阅追踪
     优先级：本机 localStorage 覆盖 团队基线 READBASE（来自可提交的 read-state.json）。
     勾选即时生效且只属于本机；想同步给队友：导出 → 提交 → 重建。 */
  var LS_READ = 'gc-notes-read';
  var LS_ME = 'gc-notes-me';

  var ME = null;
  try { ME = localStorage.getItem(LS_ME); } catch (e) { /* 忽略 */ }
  var meKnown = false;
  for (var mi = 0; mi < MEMBERS.length; mi++) if (MEMBERS[mi].n === ME) meKnown = true;
  if (!meKnown) ME = MEMBERS.length ? MEMBERS[0].n : null;

  function loadRead() {
    try { return JSON.parse(localStorage.getItem(LS_READ) || '{}'); } catch (e) { return {}; }
  }
  function saveRead(o) {
    try { localStorage.setItem(LS_READ, JSON.stringify(o)); } catch (e) { /* 忽略 */ }
  }
  function isRead(slug, name) {
    var local = loadRead();
    if (local[slug] && Object.prototype.hasOwnProperty.call(local[slug], name)) return !!local[slug][name];
    return !!(READBASE[slug] && READBASE[slug][name] === true);
  }
  function setRead(slug, name, val) {
    var local = loadRead();
    if (!local[slug]) local[slug] = {};
    local[slug][name] = val;
    saveRead(local);
    refreshReadUI();
  }

  /* 页内阅读确认条：构建后注入一次；自己的芯片可点，别人的只做展示 */
  (function injectReadWidgets() {
    PAGES.forEach(function (p) {
      if (p.s === '__board') return;
      var sec = sections[p.s];
      if (!sec) return;
      var w = document.createElement('div');
      w.className = 'readmark';
      w.dataset.slug = p.s;
      var chips = MEMBERS.map(function (m) {
        return '<button type="button" class="mk' + (m.n === ME ? ' mine' : '') + '"'
          + ' data-m="' + m.n + '" style="--mc:' + m.c + '"'
          + (m.n === ME ? '' : ' tabindex="-1"')
          + '> ' + m.n + '</button>';
      }).join('');
      w.innerHTML = '<span class="rm-t">阅读确认</span>' + chips
        + '<span class="rm-hint">点自己的名字勾「已阅」（存本机浏览器）；'
        + '同步给队友：侧栏「导出已阅」→ 粘进 notes/read-state.json → 提交并重建。</span>';
      sec.appendChild(w);
    });
  })();

  document.addEventListener('click', function (e) {
    var btn = e.target.closest ? e.target.closest('.readmark .mk') : null;
    if (!btn || !btn.classList.contains('mine')) return;
    var slug = btn.closest('.readmark').dataset.slug;
    setRead(slug, btn.dataset.m, !isRead(slug, btn.dataset.m));
  });

  /* 侧栏身份切换 */
  var mebox = $('#mebox');
  if (mebox) {
    mebox.addEventListener('click', function (e) {
      var b = e.target.closest ? e.target.closest('.me') : null;
      if (!b) return;
      ME = b.dataset.m;
      try { localStorage.setItem(LS_ME, ME); } catch (err) { /* 忽略 */ }
      // 页内芯片的「谁可点」随身份变
      Array.prototype.forEach.call(document.querySelectorAll('.readmark .mk'), function (c) {
        c.classList.toggle('mine', c.dataset.m === ME);
      });
      refreshReadUI();
    });
  }

  /* 导出已阅：基线与本机状态合并成完整 read-state.json 内容，复制到剪贴板 */
  function mergedReadState() {
    var local = loadRead();
    var out = {};
    PAGES.forEach(function (p) {
      MEMBERS.forEach(function (m) {
        var base = !!(READBASE[p.s] && READBASE[p.s][m.n] === true);
        var v = null;
        if (local[p.s] && Object.prototype.hasOwnProperty.call(local[p.s], m.n)) v = !!local[p.s][m.n];
        if (v === null) v = base;
        if (!v) return;
        if (!out[p.s]) out[p.s] = {};
        out[p.s][m.n] = true;
      });
    });
    return out;
  }

  var exportBtn = $('#exportRead');
  if (exportBtn) {
    exportBtn.addEventListener('click', function () {
      var text = JSON.stringify(mergedReadState(), null, 2);
      var ok = function () {
        exportBtn.textContent = '已复制，去粘贴并提交';
        setTimeout(function () { exportBtn.textContent = '导出已阅 → read-state.json'; }, 1800);
      };
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(ok, fallback);
      } else fallback();
      function fallback() {
        var ta = document.createElement('textarea');
        ta.value = text;
        ta.style.position = 'fixed';
        ta.style.left = '-9999px';
        document.body.appendChild(ta);
        ta.select();
        try { document.execCommand('copy'); ok(); } catch (err) { /* 忽略 */ }
        document.body.removeChild(ta);
      }
    });
  }

  /* 某页未完成的待办数（board 页与原文页共享同一 data-key，按 key 去重） */
  function openCount(slug) {
    var seen = {};
    var n = 0;
    Array.prototype.forEach.call(document.querySelectorAll('input.task'), function (b) {
      if (String(b.dataset.key).indexOf(slug + '::') !== 0) return;
      if (Object.prototype.hasOwnProperty.call(seen, b.dataset.key)) return;
      seen[b.dataset.key] = 1;
      if (!b.checked) n++;
    });
    return n;
  }

  /* 刷新所有已阅相关 UI：导航圆点 / 待办角标 / 侧栏进度 / 页内芯片 / 身份选择器 */
  function refreshReadUI() {
    Array.prototype.forEach.call(nav.querySelectorAll('a[data-slug]'), function (a) {
      var slug = a.dataset.slug;
      if (slug === '__board') return;
      var dots = a.querySelector('.rd');
      if (!dots) {
        dots = document.createElement('span');
        dots.className = 'rd';
        a.appendChild(dots);
      }
      dots.innerHTML = MEMBERS.map(function (m) {
        var on = isRead(slug, m.n);
        return '<i class="' + (on ? 'on' : '') + '" style="--mc:' + m.c + '" title="'
          + m.n + (on ? ' 已阅' : ' 未读') + '"></i>';
      }).join('');

      var n = openCount(slug);
      var badge = a.querySelector('.nt');
      if (n > 0) {
        if (!badge) {
          badge = document.createElement('span');
          badge.className = 'nt';
          a.appendChild(badge);
        }
        badge.textContent = n;
        badge.title = n + ' 项待办未完成';
      } else if (badge) {
        badge.parentNode.removeChild(badge);
      }
    });

    var total = 0, done = 0;
    PAGES.forEach(function (p) {
      if (p.s === '__board') return;
      total++;
      if (isRead(p.s, ME)) done++;
    });
    var bar = $('#readBar');
    if (bar) bar.style.width = (total ? Math.round(done / total * 100) : 0) + '%';
    var num = $('#readNum');
    if (num) num.textContent = done + '/' + total;

    Array.prototype.forEach.call(document.querySelectorAll('.readmark'), function (w) {
      var slug = w.dataset.slug;
      Array.prototype.forEach.call(w.querySelectorAll('.mk'), function (b) {
        b.classList.toggle('on', isRead(slug, b.dataset.m));
      });
    });

    if (mebox) {
      mebox.innerHTML = MEMBERS.map(function (m) {
        return '<button type="button" class="me' + (m.n === ME ? ' on' : '') + '" data-m="'
          + m.n + '" style="--mc:' + m.c + '" title="切换身份">' + m.n + '</button>';
      }).join('');
    }
  }

  /* ------------------------------------------------ 本页目录（宽屏右侧，滚动高亮） */
  function buildToc(page) {
    if (!tocrail) return;
    var items = (page.toc || []).filter(function (h) { return h.lv <= 3; });
    if (items.length < 2) { tocrail.classList.remove('on'); tocrail.innerHTML = ''; return; }
    var html = '<div class="tt">本页目录</div>';
    items.forEach(function (h) {
      html += '<a href="#" data-anchor="' + h.id + '" class="lv' + h.lv + '">'
        + escapeHtml(h.text) + '</a>';
    });
    tocrail.innerHTML = html;
    tocrail.classList.add('on');
    spyToc();
  }

  var spyTick = false;
  window.addEventListener('scroll', function () {
    if (spyTick) return;
    spyTick = true;
    requestAnimationFrame(function () {
      spyTick = false;
      spyToc();
    });
  }, { passive: true });

  function spyToc() {
    if (!tocrail || !tocrail.classList.contains('on')) return;
    var links = tocrail.querySelectorAll('a');
    var cur = -1;
    for (var i = 0; i < links.length; i++) {
      var el = document.getElementById(links[i].dataset.anchor);
      if (!el) continue;
      if (el.getBoundingClientRect().top <= 100) cur = i;
    }
    Array.prototype.forEach.call(links, function (a, i) {
      a.classList.toggle('on', i === cur);
    });
  }

  /* ------------------------------------------------ 搜索 */
  function escapeHtml(s) {
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  function search(term) {
    var t = term.trim().toLowerCase();
    if (!t) { res.classList.remove('on'); res.innerHTML = ''; return; }
    var hits = [];
    for (var i = 0; i < PAGES.length && hits.length < 24; i++) {
      var p = PAGES[i];
      if (!p.text && !p.su) continue;
      var hay = (p.t + ' ' + p.text).toLowerCase();
      var idx = hay.indexOf(t);
      if (idx < 0) continue;
      var start = idx > 30 ? idx - 30 : 0;
      hits.push({ p: p, snip: (start > 0 ? '…' : '') + (p.text.slice(start, start + 88) || '') });
    }
    if (!hits.length) {
      res.innerHTML = '<div class="empty">没有命中「' + escapeHtml(term) + '」</div>';
    } else {
      var html = '';
      for (var j = 0; j < hits.length; j++) {
        html += '<a href="#/' + encodeURIComponent(hits[j].p.s) + '">'
          + '<div class="rt">' + escapeHtml(hits[j].p.t) + '</div>'
          + '<div class="rx">' + escapeHtml(hits[j].snip) + '</div></a>';
      }
      res.innerHTML = html;
    }
    res.classList.add('on');
  }

  q.addEventListener('input', function () { search(q.value); });

  /* ------------------------------------------------ 键盘：/ 搜索 · ←→ 翻页 · Esc 清空 */
  document.addEventListener('keydown', function (e) {
    var tag = document.activeElement ? document.activeElement.tagName : '';
    var typing = tag === 'INPUT' || tag === 'TEXTAREA';
    if (e.key === '/' && !typing) { e.preventDefault(); q.focus(); return; }
    if (e.key === 'Escape' && document.activeElement === q) { q.value = ''; search(''); q.blur(); }
    if (typing || e.altKey || e.ctrlKey || e.metaKey) return;
    if (e.key === 'ArrowRight' && PAGES[indexOf(current) + 1]) go(PAGES[indexOf(current) + 1].s);
    if (e.key === 'ArrowLeft' && PAGES[indexOf(current) - 1]) go(PAGES[indexOf(current) - 1].s);
  });

  /* ------------------------------------------------ 代码复制 */
  document.addEventListener('click', function (e) {
    var btn = e.target.closest ? e.target.closest('.copy') : null;
    if (!btn) return;
    var wrap = btn.closest('.code');
    if (!wrap) return;
    var codeEl = wrap.querySelector('code');
    if (!codeEl) return;
    var text = codeEl.textContent;
    var ok = function () {
      btn.textContent = '已复制';
      btn.classList.add('done');
      setTimeout(function () { btn.textContent = '复制'; btn.classList.remove('done'); }, 1400);
    };
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(ok, function () { fallback(); });
    } else {
      fallback();
    }
    function fallback() {
      var ta = document.createElement('textarea');
      ta.value = text;
      ta.style.position = 'fixed';
      ta.style.left = '-9999px';
      document.body.appendChild(ta);
      ta.select();
      try { document.execCommand('copy'); ok(); } catch (err) { /* 忽略 */ }
      document.body.removeChild(ta);
    }
  });

  /* ------------------------------------------------ 主题 */
  var TH_KEY = 'gc-notes-theme';

  function syncThemeBtn() {
    var light = document.documentElement.classList.contains('light');
    var txt = $('#themeTxt');
    if (txt) txt.textContent = light ? '深色' : '浅色';
  }

  $('#themeBtn').addEventListener('click', function () {
    var light = document.documentElement.classList.toggle('light');
    try { localStorage.setItem(TH_KEY, light ? 'light' : 'dark'); } catch (e) { /* 忽略 */ }
    syncThemeBtn();
  });
  syncThemeBtn();

  /* ------------------------------------------------ 移动端抽屉 / 回顶 */
  $('#menuBtn').addEventListener('click', function () { sidebar.classList.add('open'); });
  sidebar.addEventListener('click', function (e) {
    if (window.innerWidth <= 900 && e.target.tagName === 'A') sidebar.classList.remove('open');
  });

  var backtop = $('#backtop');
  window.addEventListener('scroll', function () {
    if (window.scrollY > 420) backtop.classList.add('on');
    else backtop.classList.remove('on');
  });
  backtop.addEventListener('click', function () { window.scrollTo({ top: 0, behavior: 'smooth' }); });

  /* 任务书：本机草稿 + 可提交的 JSON 基线 */
  (function () {
    var host = document.getElementById('assignment-form');
    if (!host) return;
    var fields = [
      ['overview', '一、项目概述', '简要描述项目内容，并说明实施意义。'],
      ['choice', '二、原有功能迁移分析', '1. 选择迁移哪位小组成员的代码，为什么？'],
      ['reuse', '2. 可复用模块及依据', '说明可复用的部分及原因。'],
      ['rebuild', '3. 需重新开发的模块及依据', '说明需适配安卓平台的功能及原因。'],
      ['network', '三、新增网络功能设计', '至少规划 2 项，分别说明功能内容、设计原因及简要技术实现思路。'],
      ['work', '四、小组成员分工及依据', '列出班级、学号和姓名，并说明各成员分工及依据。'],
      ['outcome', '五、预期结果', '描述预期实现的功能和成果。']
    ];
    var key = 'aircombat-assignment-draft-v1';
    var base = JSON.stringify(ASSIGNMENT);
    var saved = null;
    try { saved = JSON.parse(localStorage.getItem(key) || 'null'); } catch (e) {}
    var values = saved && saved.values ? saved.values : ASSIGNMENT;
    var warning = saved && saved.base !== base;
    var notice = document.createElement('p');
    notice.className = 'assignment-status';
    notice.setAttribute('role', 'status');
    host.appendChild(notice);
    var controls = document.createElement('div');
    controls.className = 'assignment-controls';
    controls.innerHTML = '<button type="button" class="tbtn" data-action="export">导出共享文件</button> <button type="button" class="tbtn" data-action="reset">放弃本机草稿，载入仓库版本</button>';
    host.appendChild(controls);
    var inputs = {};
    fields.forEach(function (f) {
      var wrap = document.createElement('div'); wrap.className = 'assignment-field';
      var label = document.createElement('label'); label.htmlFor = 'assignment-' + f[0]; label.textContent = f[1];
      var hint = document.createElement('p'); hint.className = 'assignment-hint'; hint.textContent = f[2];
      var input = document.createElement('textarea'); input.id = label.htmlFor; input.rows = 5;
      input.value = typeof values[f[0]] === 'string' ? values[f[0]] : ASSIGNMENT[f[0]];
      inputs[f[0]] = input;
      wrap.appendChild(label); wrap.appendChild(hint); wrap.appendChild(input); host.appendChild(wrap);
      input.addEventListener('input', save);
    });
    function showStatus(message) { notice.textContent = message; }
    function save() {
      var out = {}; fields.forEach(function (f) { out[f[0]] = inputs[f[0]].value; });
      try {
        localStorage.setItem(key, JSON.stringify({base: saved && warning ? saved.base : base, values: out}));
        showStatus(warning ? '仓库版本已变化，本机草稿已保留。导出前请先与队友核对并合并。' : '已保存在本机浏览器；导出并通过 Git 同步后队友才能看到。');
      } catch (e) { showStatus('本机保存失败，请立即导出共享文件以免丢失。'); }
    }
    controls.addEventListener('click', function (e) {
      var action = e.target.dataset.action;
      if (action === 'export') {
        if (warning && !confirm('仓库版本已变化。请先核对并合并队友的内容，确定继续导出本机草稿吗？')) return;
        var out = {}; fields.forEach(function (f) { out[f[0]] = inputs[f[0]].value; });
        var url = URL.createObjectURL(new Blob([JSON.stringify(out, null, 2) + '\n'], {type: 'application/json'}));
        var a = document.createElement('a'); a.href = url; a.download = 'assignment.json'; a.click();
        setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
        showStatus('已导出：请将下载的 assignment.json 替换 notes/assignment.json，重建站点并提交推送。');
      } else if (action === 'reset' && confirm('将丢弃本机任务书草稿，载入仓库版本。是否继续？')) {
        try { localStorage.removeItem(key); } catch (err) {}
        saved = null; warning = false;
        fields.forEach(function (f) { inputs[f[0]].value = ASSIGNMENT[f[0]]; });
        showStatus('已载入仓库版本。');
      }
    });
    showStatus(warning ? '仓库版本已变化，本机草稿已保留；请先核对队友修改。' : '编辑自动保存在本机浏览器；导出并通过 Git 同步后队友才能看到。');
  })();

  /* 结项报告：仓库JSON基线 + 本机逐节草稿，不冒充实时协同。 */
  (function () {
    var toolbar = document.getElementById('final-report-controls');
    if (!toolbar || typeof FINAL_REPORT === 'undefined') return;
    var key = 'aircombat-final-report-draft-v1';
    var base = JSON.stringify(FINAL_REPORT);
    var saved = null;
    try { saved = JSON.parse(localStorage.getItem(key) || 'null'); } catch (e) {}
    var warning = !!(saved && saved.base !== base);
    var values = {};
    var previews = {};
    var originals = {};
    var inputs = {};
    var status = document.createElement('p'); status.setAttribute('role', 'status');
    toolbar.appendChild(status);
    function notice(text) { status.textContent = text; }
    function download(name, text, mime) {
      var url = URL.createObjectURL(new Blob([text], { type: mime }));
      var a = document.createElement('a'); a.href = url; a.download = name; a.click();
      setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
    }
    function button(parent, label, handler) {
      var b = document.createElement('button'); b.type = 'button'; b.className = 'tbtn';
      b.textContent = label; b.addEventListener('click', handler); parent.appendChild(b); return b;
    }
    function persist() {
      try {
        localStorage.setItem(key, JSON.stringify({ base: warning ? saved.base : base, values: values }));
        notice(warning ? '仓库报告已变化，本机草稿仍保留；导出前请核对差异。' : '已保存本机草稿；导出JSON、重建站点并提交Git后，队友才能看到修改。');
      } catch (e) { notice('浏览器保存失败，请立即导出JSON。'); }
    }
    function show(field) {
      var box = previews[field.id];
      if (values[field.id] === field.answer) box.innerHTML = originals[field.id];
      else {
        var text = document.createElement('div'); text.className = 'report-draft-text';
        text.textContent = values[field.id]; box.replaceChildren(text);
      }
    }
    function copy(text) {
      function fallback() {
        var ta = document.createElement('textarea'); ta.value = text;
        ta.style.position = 'fixed'; ta.style.left = '-9999px'; document.body.appendChild(ta);
        ta.select(); var ok = false;
        try { ok = document.execCommand('copy'); } catch (e) {}
        ta.remove(); notice(ok ? '已复制本节填写稿。' : '复制失败，请点击编辑后手动选择文字复制。');
      }
      if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).then(function () { notice('已复制本节填写稿。'); }, fallback);
      else fallback();
    }
    FINAL_REPORT.sections.forEach(function (field) {
      var section = document.querySelector('.report-answer[data-report-field="' + field.id + '"]');
      if (!section) return;
      var box = section.querySelector('.report-answer-preview');
      previews[field.id] = box; originals[field.id] = box.innerHTML;
      values[field.id] = saved && saved.values && typeof saved.values[field.id] === 'string' ? saved.values[field.id] : field.answer;
      var input = document.createElement('textarea'); input.hidden = true; input.rows = 12;
      input.className = 'report-answer-input'; input.setAttribute('aria-label', field.title + '填写稿');
      input.value = values[field.id]; inputs[field.id] = input; section.insertBefore(input, box);
      var edit = button(section.querySelector('.report-answer-buttons'), '编辑本节', function () {
        input.hidden = !input.hidden; box.hidden = !input.hidden;
        edit.textContent = input.hidden ? '编辑本节' : '完成编辑';
        if (!input.hidden) input.focus(); else show(field);
      });
      button(section.querySelector('.report-answer-buttons'), '复制本节', function () { copy(values[field.id]); });
      input.addEventListener('input', function () { values[field.id] = input.value; persist(); });
      show(field);
    });
    button(toolbar, '导出共享JSON', function () {
      if (warning && !confirm('仓库版本已变化，请先核对队友修改。确定导出本机草稿吗？')) return;
      var out = JSON.parse(base);
      out.sections.forEach(function (field) { field.answer = values[field.id]; });
      download('final-report.json', JSON.stringify(out, null, 2) + '\n', 'application/json');
      notice('请用导出的文件替换notes/final-report.json，运行node notes/build.mjs，再提交Git同步。');
    });
    button(toolbar, '导出完整Markdown', function () {
      var text = '# ' + FINAL_REPORT.title + '\n\n组长：' + FINAL_REPORT.leader + '\n\n';
      FINAL_REPORT.sections.forEach(function (field) { text += '## ' + field.title + '\n\n' + values[field.id] + '\n\n'; });
      download('2024311452_结项报告.md', text, 'text/markdown;charset=utf-8');
    });
    button(toolbar, '载入仓库填写稿', function () {
      if (!confirm('这会替换本机结项报告草稿，是否继续？')) return;
      try { localStorage.removeItem(key); } catch (e) {}
      saved = null; warning = false;
      FINAL_REPORT.sections.forEach(function (field) { values[field.id] = field.answer; inputs[field.id].value = field.answer; show(field); });
      notice('已载入仓库填写稿。');
    });
    notice(warning ? '仓库报告已变化，本机草稿已保留，请先核对。' : '可逐节编辑、复制或导出。浏览器草稿只在本机；共享修改需导出JSON、重建并提交Git。');
  })();

  /* ------------------------------------------------ 启动 */
  refreshReadUI();
  go(readHash(), { silent: true });
})();
