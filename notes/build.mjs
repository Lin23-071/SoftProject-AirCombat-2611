#!/usr/bin/env node
/**
 * 笔记站生成器（零依赖）—— 软件构造实践 2026秋
 * ======================
 *   node notes/build.mjs
 *
 * 把 notes/md/ 下的 Markdown 编成一个单文件 notes/site/index.html：
 * 内联全部 CSS / JS / 正文，双击即可用 file:// 打开，断网可读。
 *
 * 骨架复用自行程沙盘的笔记站（f:/压力测试1.02/notes），本课程版改动：
 *   1) 活数据占位符精简为通用的 {{date}} / {{now}} / {{env.node}} 等
 *   2) 新增「作者讨论块」语法  > [!FROM @名字] —— 用于协同笔记时标注
 *      某段内容出自谁手。颜色由构建时按名字散列分配，同一个名字永远是
 *      同一种颜色；正文不加色，作者归属以 git 提交记录为准（见 23-协同工作流）。
 *   3) 其余机制不变：[[互链]] / callout 提示块 / 全局进度看板 / 勾选持久化
 */

import { readdirSync, readFileSync, writeFileSync, mkdirSync, existsSync, statSync } from 'node:fs';
import { join, dirname, resolve, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const NL = String.fromCharCode(10);
const CR = String.fromCharCode(13);

const HERE = dirname(fileURLToPath(import.meta.url));
const ROOT = resolve(HERE, '..');
const MD_DIR = join(HERE, 'md');
const ASSETS = join(HERE, 'assets');
const OUT_DIR = join(HERE, 'site');
const OUT_FILE = join(OUT_DIR, 'index.html');

const SITE_TITLE = '软件构造实践 · 课程与工程笔记';

// 小组成员名单：「已阅」追踪按这份名单渲染，颜色按名字散列固定分配。
// 改名 / 加人只改这一行，重建即生效。
const MEMBERS = ['Q', '卷'];
const FINAL_REPORT = JSON.parse(readFileSync(join(HERE, 'final-report.json'), 'utf8'));

// 团队共享的已阅基线（可提交到 git）：notes/read-state.json
// 格式 { "页面slug": { "成员名": true } }。本机 localStorage 的勾选优先于基线，
// 想把「我读完了」同步给队友：站内侧栏「导出已阅」→ 粘贴进本文件 → 提交并重建。
const READ_FILE = join(HERE, 'read-state.json');
function readBaseState() {
  let raw;
  try { raw = JSON.parse(readFileSync(READ_FILE, 'utf8')); } catch (e) { return {}; }
  const out = {};
  for (const slug of Object.keys(raw || {})) {
    if (!raw[slug] || typeof raw[slug] !== 'object') continue;
    const entry = {};
    for (const name of Object.keys(raw[slug])) {
      if (MEMBERS.indexOf(name) >= 0 && raw[slug][name] === true) entry[name] = true;
    }
    if (Object.keys(entry).length) out[slug] = entry;
  }
  return out;
}

// ============================================================ 活数据源

const now = new Date();
const pad = (n) => String(n).padStart(2, '0');
const SNAP = {
  'date': now.getFullYear() + '-' + pad(now.getMonth() + 1) + '-' + pad(now.getDate()),
  'now': now.getFullYear() + '-' + pad(now.getMonth() + 1) + '-' + pad(now.getDate())
    + ' ' + pad(now.getHours()) + ':' + pad(now.getMinutes()),
  'env.node': process.version,
  'env.platform': process.platform + ' / ' + process.arch,
  'term': '2026 秋 · 哈尔滨工业大学（深圳）',
};

// 行内代码的占位哨兵。用不可能出现在正文里的字符组合，
// 避免 `code` 里的星号与方括号被后面的规则吃掉。
const SENTINEL = '\u0001';
// 被转义掉的占位符（写 \{{k}} 表示"字面输出，别替换"）
const SENTINEL_ESC = '\u0002';

function applyVars(text) {
  const escaped = [];
  let out = String(text).replace(/\\\{\{([\w.]+)\}\}/g, (_m, k) => {
    escaped.push(k);
    return SENTINEL_ESC + (escaped.length - 1) + SENTINEL_ESC;
  });
  out = out.replace(/\{\{\s*([\w.]+)\s*\}\}/g, (m, key) =>
    Object.prototype.hasOwnProperty.call(SNAP, key) ? String(SNAP[key]) : m);
  if (escaped.length) {
    const back = new RegExp(SENTINEL_ESC + '(\\d+)' + SENTINEL_ESC, 'g');
    out = out.replace(back, (_m, d) => '{{' + escaped[Number(d)] + '}}');
  }
  return out;
}

// ============================================================ 作者色
// 同一个名字散列到固定色板 —— 不需要注册，谁先写谁就有一个稳定的颜色。

const AUTHOR_PALETTE = [
  '#4d92e4', '#6ef2cc', '#f5c451', '#ec8f5d',
  '#c58af9', '#38c3df', '#8bd450', '#f27ba0',
];
function authorColor(name) {
  let h = 0;
  const s = String(name);
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0;
  return AUTHOR_PALETTE[h % AUTHOR_PALETTE.length];
}

// ============================================================ Front-matter

function splitFrontMatter(raw) {
  if (!raw.startsWith('---')) return { meta: {}, body: raw };
  const end = raw.indexOf(NL + '---', 3);
  if (end < 0) return { meta: {}, body: raw };
  const block = raw.slice(3, end).trim();
  let body = raw.slice(end + 4);
  if (body.startsWith(NL)) body = body.slice(1);
  const meta = {};
  for (const line of block.split(NL)) {
    const i = line.indexOf(':');
    if (i < 0) continue;
    const k = line.slice(0, i).trim();
    let v = line.slice(i + 1).trim();
    if (v.startsWith('[') && v.endsWith(']')) {
      v = v.slice(1, -1).split(',').map((s) => s.trim()).filter(Boolean);
    } else {
      v = v.replace(/^['"]|['"]$/g, '');
    }
    meta[k] = v;
  }
  return { meta, body };
}

// ============================================================ Markdown

const esc = (s) => String(s)
  .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

const CALLOUT = {
  NOTE: { cls: 'note', tag: '说明' },
  BASIS: { cls: 'basis', tag: '依据' },
  WARN: { cls: 'warn', tag: '陷阱' },
  TODO: { cls: 'todo', tag: '待办' },
  WHY: { cls: 'why', tag: '为什么' },
};

/**
 * 行内语法。顺序就是正确性：先摘出行内代码保护起来，最后再放回去。
 */
function inline(src, ctx) {
  const codes = [];
  let s = esc(src).replace(/`([^`]+)`/g, (_m, p) => {
    codes.push(p);
    return SENTINEL + (codes.length - 1) + SENTINEL;
  });

  // [[slug]] 或 [[slug|别名]] —— 站内互链
  s = s.replace(/\[\[([^\]]+)\]\]/g, (_m, body) => {
    const parts = body.split('|').map((x) => x.trim());
    const target = parts[0];
    const label = parts[1] || target;
    const hit = ctx.resolve(target);
    if (!hit) {
      return '<span class="wikix" title="未找到页面：' + esc(target) + '">' + esc(label) + '</span>';
    }
    return '<a class="wikilink" href="#/' + encodeURIComponent(hit) + '">' + esc(label) + '</a>';
  });

  s = s.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (_m, label, href) =>
    /^https?:/i.test(href)
      ? '<a href="' + href + '" target="_blank" rel="noreferrer">' + label + '</a>'
      : '<a href="' + href + '">' + label + '</a>');

  s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
  s = s.replace(/(^|[^*])\*([^*]{1,300})\*/g, '$1<em>$2</em>');
  s = s.replace(/~~([^~]+)~~/g, '<del>$1</del>');
  s = s.replace(/==([^=]+)==/g, '<mark>$1</mark>');

  const back = new RegExp(SENTINEL + '(\\d+)' + SENTINEL, 'g');
  s = s.replace(back, (_m, d) => '<code>' + esc(codes[Number(d)]) + '</code>');
  return s;
}

function headingId(text, ctx) {
  const base = String(text).toLowerCase()
    .replace(/[^\w一-龥]+/g, '-').replace(/^-+|-+$/g, '') || 'sec';
  const n = (ctx.ids[base] = (ctx.ids[base] || 0) + 1);
  return n > 1 ? base + '-' + n : base;
}

function makeCtx(pageList) {
  const bySlug = new Map(pageList.map((p) => [p.slug, p]));
  return {
    ids: {},
    tasks: [],
    resolve(target) {
      const t = String(target).trim();
      if (bySlug.has(t)) return t;
      for (const slug of bySlug.keys()) if (slug.split('/').pop() === t) return slug;
      return null;
    },
  };
}

/**
 * 原生 HTML 直通块里的行内语法：不做转义（块本身就是要原样输出的 HTML），
 * 只把 [[互链]] 与 [文字](链接) 换成真链接 —— 否则首页卡片里的
 * 互链会以 [[xxx]] 原样露出来。
 */
function rawInline(src, ctx) {
  return String(src)
    .replace(/\[\[([^\]]+)\]\]/g, (_m, body) => {
      const parts = body.split('|').map((x) => x.trim());
      const hit = ctx.resolve(parts[0]);
      const label = parts[1] || parts[0];
      if (!hit) {
        return '<span class="wikix" title="未找到页面：' + esc(parts[0]) + '">' + esc(label) + '</span>';
      }
      return '<a class="wikilink" href="#/' + encodeURIComponent(hit) + '">' + esc(label) + '</a>';
    })
    .replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, (_m, label, href) =>
      /^https?:/i.test(href)
        ? '<a href="' + href + '" target="_blank" rel="noreferrer">' + esc(label) + '</a>'
        : '<a href="' + href + '">' + esc(label) + '</a>');
}

const LIST_RE = /^(\s*)([-*+]|\d+[.)])\s+(.*)$/;

function renderFinalReport(ctx, page) {
  let group = '';
  let html = '<div id="final-report-controls" class="report-tools"></div>';
  for (const field of FINAL_REPORT.sections) {
    if (field.group !== group) {
      group = field.group;
      const id = headingId(group, ctx);
      page.toc.push({ lv: 2, text: group, id });
      html += '<h2 id="' + id + '">' + esc(group) + '</h2>';
    }
    const id = headingId(field.title, ctx);
    html += '<section class="report-answer" data-report-field="' + esc(field.id) + '">';
    if (field.title !== group) {
      page.toc.push({ lv: 3, text: field.title, id });
      html += '<h3 id="' + id + '">' + esc(field.title) + '</h3>';
    }
    const answer = field.answer.replace(/src="\.\.\/assets\/(final-report\/[a-zA-Z0-9_.-]+\.png)"/g,
      (_match, asset) => 'src="data:image/png;base64,' + readFileSync(join(ASSETS, asset)).toString('base64') + '"');
    html += '<blockquote class="report-requirement"><strong>填写要求</strong><p>'
      + esc(field.requirement) + '</p></blockquote><div class="report-answer-buttons"></div>'
      + '<div class="report-answer-preview">' + mdToHtml(answer, ctx, page) + '</div></section>';
  }
  return html;
}

function mdToHtml(src, ctx, page) {
  const lines = applyVars(src).split(CR).join('').split(NL);
  const out = [];
  let i = 0;

  const emitTask = (checked, label) => {
    const key = page.slug + '::' + ctx.tasks.length;
    ctx.tasks.push({ key, page: page.slug, label, checked });
    return '<input type="checkbox" class="task" data-key="' + esc(key) + '"'
      + (checked ? ' checked' : '') + '><span class="tl">' + inline(label, ctx) + '</span>';
  };

  /** 收集同一缩进层级的列表，更深的一层递归下去 */
  function collectList(start, indentLen) {
    const head = LIST_RE.exec(lines[start]);
    const isOrdered = /\d/.test(head[2]);
    const tag = isOrdered ? 'ol' : 'ul';
    let items = '';
    let k = start;
    while (k < lines.length) {
      const m = LIST_RE.exec(lines[k]);
      if (!m) break;
      if (m[1].length < indentLen) break;
      if (m[1].length > indentLen) {
        const sub = collectList(k, m[1].length);
        items = items ? items.replace(/<\/li>$/, sub.html + '</li>') : '<li>' + sub.html + '</li>';
        k = sub.end;
        continue;
      }
      if (/\d/.test(m[2]) !== isOrdered) break;
      const t = /^\[([ xX])\]\s*(.*)$/.exec(m[3]);
      items += '<li>' + (t ? emitTask(t[1] !== ' ', t[2]) : inline(m[3], ctx)) + '</li>';
      k++;
    }
    return { html: '<' + tag + '>' + items + '</' + tag + '>', end: k };
  }

  while (i < lines.length) {
    const line = lines[i];

    // 围栏代码块
    if (/^```/.test(line)) {
      const lang = line.slice(3).trim();
      const buf = [];
      i++;
      while (i < lines.length && !/^```/.test(lines[i])) buf.push(lines[i++]);
      i++;
      out.push('<div class="code"><div class="code-bar"><span>' + esc(lang || 'text') + '</span>'
        + '<button class="copy" type="button">复制</button></div>'
        + '<pre><code>' + esc(buf.join(NL)) + '</code></pre></div>');
      continue;
    }

    if (!line.trim()) { i++; continue; }
    if (line.trim() === '{{final-report-form}}') {
      out.push(renderFinalReport(ctx, page)); i++; continue;
    }

    // 原生 HTML 直通块
    const open = /^<(div|section|figure|details|table)\b/.exec(line);
    if (open) {
      const tagName = open[1];
      const openRe = new RegExp('<' + tagName + '\\b', 'g');
      const closeRe = new RegExp('</' + tagName + '>', 'g');
      let depth = (line.match(openRe) || []).length - (line.match(closeRe) || []).length;
      const buf = [line];
      i++;
      while (i < lines.length && depth > 0) {
        const cur = lines[i++];
        buf.push(cur);
        depth += (cur.match(openRe) || []).length;
        depth -= (cur.match(closeRe) || []).length;
      }
      out.push(rawInline(buf.join(NL), ctx));
      continue;
    }

    // 标题
    const h = /^(#{1,4})\s+(.*)$/.exec(line);
    if (h) {
      const lv = h[1].length;
      const text = h[2].replace(/\s+#+$/, '');
      const id = headingId(text, ctx);
      page.toc.push({ lv, text, id });
      out.push('<h' + lv + ' id="' + id + '">' + inline(text, ctx)
        + '<a class="anchor" href="#" data-anchor="' + id + '">#</a></h' + lv + '>');
      i++;
      continue;
    }

    if (/^\s*([-*_])\s*\1\s*\1[\s\-*_]*$/.test(line)) { out.push('<hr>'); i++; continue; }

    // 引用 / Callout
    // [!TYPE] 走固定样式；[!TYPE @名字] 或 [!FROM @名字] 渲染为作者讨论块。
    if (/^>\s?/.test(line)) {
      const buf = [];
      while (i < lines.length && /^>\s?/.test(lines[i])) buf.push(lines[i++].replace(/^>\s?/, ''));
      const joined = buf.join(NL);
      const co = /^\s*\[!(\w+)(?:\s+@([^\]\n]+?))?\]\s*([\s\S]*)$/.exec(joined);
      const known = co && CALLOUT[co[1].toUpperCase()];
      if (co && (known || co[2])) {
        const c = known || { cls: 'from', tag: '讨论' };
        if (co[2]) {
          // 作者讨论块：颜色随名字固定，正文不加色
          out.push('<div class="callout from" style="--ac:' + authorColor(co[2]) + '">'
            + '<div class="co-tag">@' + esc(co[2]) + '</div>'
            + '<div class="co-body">' + mdToHtml(co[3], ctx, page) + '</div></div>');
        } else {
          out.push('<div class="callout ' + c.cls + '"><div class="co-tag">' + c.tag + '</div>'
            + '<div class="co-body">' + mdToHtml(co[3], ctx, page) + '</div></div>');
        }
      } else {
        out.push('<blockquote>' + mdToHtml(joined, ctx, page) + '</blockquote>');
      }
      continue;
    }

    // 表格
    if (/\|/.test(line) && i + 1 < lines.length && /^\s*\|?[\s:|-]+\|[\s:|-]*$/.test(lines[i + 1])) {
      const cells = (l) => {
        const c = l.split('|').map((s) => s.trim());
        if (c[0] === '') c.shift();
        if (c[c.length - 1] === '') c.pop();
        return c;
      };
      const head = cells(line);
      i += 2;
      const rows = [];
      while (i < lines.length && /\|/.test(lines[i]) && lines[i].trim()) rows.push(cells(lines[i++]));
      out.push('<div class="tablewrap"><table><thead><tr>'
        + head.map((c) => '<th>' + inline(c, ctx) + '</th>').join('')
        + '</tr></thead><tbody>'
        + rows.map((r) => '<tr>' + r.map((c) => '<td>' + inline(c, ctx) + '</td>').join('') + '</tr>').join('')
        + '</tbody></table></div>');
      continue;
    }

    // 列表
    if (LIST_RE.test(line)) {
      const r = collectList(i, (/^(\s*)/.exec(line)[1]).length);
      out.push(r.html);
      i = r.end;
      continue;
    }

    // 段落
    const buf = [];
    while (i < lines.length && lines[i].trim()
      && !/^(#{1,4}\s|```|>|\s*([-*+]|\d+[.)])\s)/.test(lines[i])
      && !/^---/.test(lines[i])) {
      buf.push(lines[i++]);
    }
    if (buf.length) out.push('<p>' + inline(buf.join(NL), ctx) + '</p>');
    else i++;
  }

  return out.join(NL);
}

// ============================================================ 收集与构建

function collectFiles(dir, base = '') {
  const out = [];
  for (const name of readdirSync(dir).sort((a, b) => a.localeCompare(b, 'zh'))) {
    const p = join(dir, name);
    const rel = base ? base + '/' + name : name;
    if (statSync(p).isDirectory()) out.push(...collectFiles(p, rel));
    else if (name.toLowerCase().endsWith('.md')) out.push({ path: p, rel });
  }
  return out;
}

const stripOrder = (s) => s.replace(/^\d+[-_]/, '');

function titleOf(meta, filename, body) {
  if (meta.title) return meta.title;
  const first = /^#\s+(.*)$/m.exec(body);
  if (first) return first[1].replace(/\s+#+$/, '');
  return stripOrder(filename.replace(/\.md$/i, ''));
}

function summaryOf(meta, body) {
  if (meta.summary) return meta.summary;
  const first = body.split(NL).find((l) => l.trim() && !l.startsWith('#') && !l.startsWith('---'));
  return (first || '').replace(/[>#*`\[\]]/g, '').slice(0, 100);
}

function plainOf(html) {
  return html.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
}

function buildBoard(ctx, pages) {
  const byPage = new Map();
  for (const t of ctx.tasks) {
    if (!byPage.has(t.page)) byPage.set(t.page, []);
    byPage.get(t.page).push(t);
  }
  const sectionsHtml = [...byPage.entries()].map((entry) => {
    const slug = entry[0];
    const items = entry[1];
    const pg = pages.find((p) => p.slug === slug);
    const rows = items.map((t) => '<li><input type="checkbox" class="task" data-key="' + esc(t.key) + '"'
      + (t.checked ? ' checked' : '') + '><span class="tl">' + inline(t.label, ctx) + '</span></li>').join('');
    return '<h3><a class="wikilink" href="#/' + encodeURIComponent(slug) + '">'
      + esc(pg ? pg.title : slug) + '</a></h3><ul class="tasks">' + rows + '</ul>';
  }).join(NL);

  const total = ctx.tasks.length;
  const done = ctx.tasks.filter((t) => t.checked).length;
  const pct = total ? Math.round((done / total) * 100) : 0;

  const html = '<div class="board-head">'
    + '<div class="bignum">' + pct + '%</div>'
    + '<div class="board-meta"><div class="bt">全局任务完成度</div>'
    + '<div class="bs">' + done + ' / ' + total + ' 项已完成 · 散落在 '
    + byPage.size + ' 篇笔记里，此处自动聚合</div>'
    + '<div class="bar-track"><span class="bar-fill" style="width:' + pct + '%"></span></div></div>'
    + '</div>'
    + '<p class="hint">勾选状态存在浏览器 localStorage，关掉页面也记得 —— 双击本地 html 照样能打勾。'
    + '真正的进度确认以 git 提交为准，看板只是视角。</p>'
    + (sectionsHtml || '<p class="hint">还没有任务。在任何一篇 md 里写待办项，它就会出现在这里。</p>');

  return {
    slug: '__board', title: '进度看板', group: '进度',
    summary: '全部笔记里的待办 · 共 ' + total + ' 项',
    tags: [], updated: SNAP.date, isHome: false,
    html, toc: [], text: '',
  };
}

function render(groups, pages, done, total) {
  const shell = readFileSync(join(ASSETS, 'shell.html'), 'utf8');
  const css = readFileSync(join(ASSETS, 'site.css'), 'utf8');
  const js = readFileSync(join(ASSETS, 'app.js'), 'utf8');

  const nav = groups.map((g) => '<div class="navgroup">'
    + '<div class="navlabel">' + esc(g.name) + '</div><ul>'
    + g.items.map((p) => {
      const dot = p.slug === '__board' ? ' is-board' : '';
      return '<li><a class="' + dot.trim() + '" href="#/' + encodeURIComponent(p.slug) + '"'
        + ' data-slug="' + esc(p.slug) + '" title="' + esc(p.title) + '">' + esc(p.title) + '</a></li>';
    }).join('')
    + '</ul></div>').join(NL);

  const payload = JSON.stringify(pages.map((p) => ({
    s: p.slug, t: p.title, g: p.group, su: p.summary, tg: p.tags, u: p.updated,
    h: p.isHome, html: p.html, toc: p.toc, text: p.text, nt: p.nt || 0,
  }))).replace(/<\/script/gi, '<\\/script').replace(/<!--/g, '<\\!--');

  const pct = total ? Math.round((done / total) * 100) : 0;

  return shell
    .replaceAll('/*__CSS__*/', () => css)
    .replaceAll('/*__JS__*/', () => 'PAGES=' + payload + ';'
      + 'MEMBERS=' + JSON.stringify(MEMBERS.map((n) => ({ n, c: authorColor(n) }))) + ';'
      + 'READBASE=' + JSON.stringify(readBaseState()) + ';'
      + 'FINAL_REPORT=' + JSON.stringify(FINAL_REPORT).replace(/</g, '\\u003c') + ';'
      + 'ASSIGNMENT=' + JSON.stringify(JSON.parse(readFileSync(join(HERE, 'assignment.json'), 'utf8'))).replace(/</g, '\\u003c') + ';' + NL + js)
    .replaceAll('<!--__NAV__-->', () => nav)
    .replaceAll('<!--__PAGES__-->', () => pages.map((p) => '<section class="page" data-slug="' + esc(p.slug) + '" hidden>' + p.html + '</section>').join(NL))
    .replaceAll('__TITLE__', () => SITE_TITLE)
    .replaceAll('__DONE__', () => String(done))
    .replaceAll('__TOTAL__', () => String(total))
    .replaceAll('__PCT__', () => String(pct))
    .replaceAll('__BUILT__', () => SNAP.now);
}

function build() {
  if (!existsSync(MD_DIR)) {
    console.error('找不到 md 目录：' + MD_DIR);
    process.exit(1);
  }

  const rawList = collectFiles(MD_DIR).map((e) => {
    const raw = readFileSync(e.path, 'utf8');
    const fm = splitFrontMatter(raw);
    const parts = e.rel.split('/');
    const file = parts.pop();
    const dir = parts.pop() || '';
    const slug = [...parts, dir, file.replace(/\.md$/i, '')].filter(Boolean).map(stripOrder).join('/');
    return {
      slug,
      group: fm.meta.group || (dir ? stripOrder(dir) : ''),
      groupKey: parts.concat(dir ? [dir] : []).join('/'),
      meta: fm.meta,
      body: fm.body,
      title: applyVars(titleOf(fm.meta, file, fm.body)),
      summary: applyVars(summaryOf(fm.meta, fm.body)),
      tags: Array.isArray(fm.meta.tags) ? fm.meta.tags : (fm.meta.tags ? [fm.meta.tags] : []),
      updated: fm.meta.updated || '',
      order: Number((/^(\d+)/.exec(file) || [])[1] ?? 999),
    };
  }).sort((a, b) => a.groupKey.localeCompare(b.groupKey, 'zh') || a.order - b.order);

  const ctx = makeCtx([{ slug: '__board' }, ...rawList]);

  const pages = rawList.map((p) => {
    const holder = { slug: p.slug, toc: [] };
    const html = mdToHtml(p.body, ctx, holder);
    return {
      slug: p.slug, title: p.title, summary: p.summary, group: p.group,
      tags: p.tags, updated: p.updated, isHome: p.meta.home === 'true',
      html, toc: holder.toc, text: plainOf(html),
    };
  });

  // 每页未完成待办数：注入导航角标用（看板页不需要）
  const openByPage = {};
  for (const t of ctx.tasks) {
    if (t.checked) continue;
    openByPage[t.page] = (openByPage[t.page] || 0) + 1;
  }
  for (const p of pages) p.nt = openByPage[p.slug] || 0;

  const board = buildBoard(ctx, pages);
  const all = [board, ...pages];

  const groups = [];
  for (const p of all) {
    const g = p.group || '笔记';
    let found = groups.find((x) => x.name === g);
    if (!found) { found = { name: g, items: [] }; groups.push(found); }
    found.items.push(p);
  }

  const out = render(groups, all, ctx.tasks.filter((t) => t.checked).length, ctx.tasks.length);
  mkdirSync(OUT_DIR, { recursive: true });
  writeFileSync(OUT_FILE, out, 'utf8');

  const kb = (Buffer.byteLength(out) / 1024).toFixed(1);
  console.log('已生成 ' + relative(ROOT, OUT_FILE));
  console.log('  ' + kb + ' KB · ' + all.length + ' 页 · ' + ctx.tasks.length + ' 项待办');
  console.log('  双击打开：' + OUT_FILE);
}

build();
