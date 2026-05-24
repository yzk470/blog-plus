/* ============================================
   月白 YueBai — SPA Application
   ============================================ */

// ==================== API Service ====================
const API = {
  base: '/api',
  token: localStorage.getItem('token') || null,
  user: JSON.parse(localStorage.getItem('user') || 'null'),

  headers() {
    const h = { 'Content-Type': 'application/json' };
    if (this.token) h['Authorization'] = 'Bearer ' + this.token;
    return h;
  },

  async request(method, path, body) {
    const opts = { method, headers: this.headers() };
    if (body) opts.body = JSON.stringify(body);
    try {
      const res = await fetch(this.base + path, opts);
      const data = await res.json();
      if (data.code === 401) {
        this.logout();
        App.navigate('#/login');
        throw new Error(data.message || '请先登录');
      }
      if (data.code !== 200) throw new Error(data.message || '请求失败');
      return data;
    } catch (e) {
      if (e.message !== '请先登录') throw e;
      throw e;
    }
  },

  async upload(path, formData) {
    const h = {};
    if (this.token) h['Authorization'] = 'Bearer ' + this.token;
    try {
      const res = await fetch(this.base + path, { method: 'POST', headers: h, body: formData });
      const data = await res.json();
      if (data.code === 401) { this.logout(); App.navigate('#/login'); throw new Error(data.message || '请先登录'); }
      if (data.code !== 200) throw new Error(data.message || '上传失败');
      return data;
    } catch (e) { throw e; }
  },

  get(path) { return this.request('GET', path); },
  post(path, body) { return this.request('POST', path, body); },
  put(path, body) { return this.request('PUT', path, body); },
  delete(path) { return this.request('DELETE', path); },

  saveAuth(token, user) {
    this.token = token;
    this.user = user;
    localStorage.setItem('token', token);
    localStorage.setItem('user', JSON.stringify(user));
  },

  logout() {
    this.token = null;
    this.user = null;
    localStorage.removeItem('token');
    localStorage.removeItem('user');
  },

  isLoggedIn() { return !!this.token; },
  isAdmin() { return this.user && this.user.role === 1; }
};

// ==================== Toast ====================
const Toast = {
  show(msg, type = 'info') {
    const container = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = 'toast ' + type;
    const icons = { success: '✓', error: '✗', info: 'ℹ' };
    el.innerHTML = '<span>' + (icons[type] || '') + '</span> ' + msg;
    container.appendChild(el);
    setTimeout(() => { el.classList.add('fade-out'); setTimeout(() => el.remove(), 300); }, 3000);
  }
};

// ==================== Router ====================
const App = {
  currentView: null,

  init() {
    window.addEventListener('hashchange', () => this.route());
    window.addEventListener('scroll', () => this.updateReadingProgress());
    this.route();
    this.renderHeader();
    this.bindGlobalEvents();
  },

  updateReadingProgress() {
    const bar = document.getElementById('reading-progress');
    if (!bar) return;
    const scrollTop = window.scrollY;
    const docHeight = document.documentElement.scrollHeight - window.innerHeight;
    const progress = docHeight > 0 ? Math.min(100, (scrollTop / docHeight) * 100) : 0;
    bar.style.width = progress + '%';
  },

  navigate(hash) {
    window.location.hash = hash;
    document.getElementById('mobile-menu')?.classList.remove('open');
    document.getElementById('hamburger')?.classList.remove('open');
  },

  route() {
    const raw = window.location.hash.slice(1) || '/';
    const hash = raw.split('?')[0];
    const app = document.getElementById('app');
    this.renderHeader();
    document.body.classList.remove('has-comment-bar');
    app.innerHTML = '<div class="loading"><div class="spinner"></div></div>';

    const routes = {
      '/': () => this.renderHome(),
      '/login': () => this.renderAuth('login'),
      '/register': () => this.renderAuth('register'),
      '/profile': () => this.renderProfile(),
      '/editor': () => this.renderEditor(),
      '/admin': () => this.renderAdmin(),
    };

    if (routes[hash]) { routes[hash](); return; }

    if (hash.startsWith('/article/')) { this.renderArticleDetail(hash.split('/')[2]); return; }
    if (hash.startsWith('/editor/')) { this.renderEditor(hash.split('/')[2]); return; }

    app.innerHTML = '<div class="empty-state"><div class="empty-icon">404</div><h3>页面不存在</h3><p>回到<a href="#/" data-link>首页</a></p></div>';
  },

  // ========== Header ==========
  renderHeader() {
    const navAuth = document.getElementById('nav-auth');
    const mobileAuth = document.getElementById('mobile-auth');
    if (!navAuth) return;

    if (API.isLoggedIn()) {
      const name = API.user?.nickname || API.user?.username || '用户';
      const adminLink = API.isAdmin() ? '<a href="#/admin" data-link class="nav-link">管理</a>' : '';
      navAuth.innerHTML = adminLink +
        '<a href="#/profile" data-link class="nav-link">' + S.esc(name) + '</a>' +
        '<button class="btn-sm outline" onclick="App.handleLogout()">退出</button>';
      mobileAuth.innerHTML =
        '<a href="#/profile" data-link>个人中心</a>' +
        (API.isAdmin() ? '<a href="#/admin" data-link>后台管理</a>' : '') +
        '<div class="btn-row"><button class="btn-sm outline" onclick="App.handleLogout()">退出</button></div>';
    } else {
      navAuth.innerHTML =
        '<a href="#/login" data-link class="nav-link">登录</a>' +
        '<a href="#/register" data-link class="btn-sm primary">注册</a>';
      mobileAuth.innerHTML =
        '<div class="btn-row"><a href="#/login" data-link class="btn-sm outline">登录</a><a href="#/register" data-link class="btn-sm primary">注册</a></div>';
    }

    // Highlight active nav
    const hash = (window.location.hash.slice(1) || '/').split('?')[0];
    document.querySelectorAll('.nav-link').forEach(l => {
      const href = l.getAttribute('href');
      l.classList.toggle('active', href === '#' + hash || (hash === '/' && href === '#/'));
    });
  },

  async handleLogout() {
    try { await API.post('/auth/logout'); } catch(e) {}
    API.logout();
    Toast.show('已退出登录');
    this.navigate('#/login');
  },

  // ========== Home ==========
  async renderHome() {
    const app = document.getElementById('app');
    const page = parseInt(new URLSearchParams(window.location.hash.split('?')[1] || '').get('page') || '1');
    const sort = new URLSearchParams(window.location.hash.split('?')[1] || '').get('sort') || 'hot';
    const catId = new URLSearchParams(window.location.hash.split('?')[1] || '').get('categoryId') || '';
    const tagId = new URLSearchParams(window.location.hash.split('?')[1] || '').get('tagId') || '';
    const keyword = new URLSearchParams(window.location.hash.split('?')[1] || '').get('keyword') || '';

    app.innerHTML = '<div class="loading"><div class="spinner"></div></div>';

    try {
      const [articlesRes, catsRes, tagsRes, hotRes] = await Promise.all([
        keyword
          ? API.get('/articles/search?keyword=' + encodeURIComponent(keyword) + '&page=' + page + '&size=5')
          : API.get('/articles?page=' + page + '&size=5&sort=' + sort + (catId ? '&categoryId=' + catId : '') + (tagId ? '&tagId=' + tagId : '')),
        API.get('/categories'),
        API.get('/tags/hot?limit=20'),
        API.get('/articles/hot?limit=8')
      ]);

      const articles = articlesRes.data || [];
      const total = articlesRes.total || 0;
      const pages = Math.ceil(total / 5) || 0;
      const cats = catsRes.data || [];
      const tags = tagsRes.data || [];
      const hotArticles = hotRes.data || [];

      const params = new URLSearchParams();
      if (keyword) params.set('keyword', keyword);
      if (catId) params.set('categoryId', catId);
      if (tagId) params.set('tagId', tagId);
      if (sort && sort !== 'latest') params.set('sort', sort);
      const queryStr = params.toString();

      const activeFilters = [];
      if (keyword) activeFilters.push({label: '搜索: ' + keyword, clear: () => { const p = new URLSearchParams(queryStr); p.delete('keyword'); p.delete('page'); this.navigate('#/?' + p.toString()); }});
      else if (catId) {
        const cat = cats.find(c => c.id == catId);
        if (cat) activeFilters.push({label: '分类: ' + cat.name, clear: () => { const p = new URLSearchParams(queryStr); p.delete('categoryId'); p.delete('page'); this.navigate('#/?' + p.toString()); }});
      } else if (tagId) {
        const tag = tags.find(t => t.id == tagId);
        if (tag) activeFilters.push({label: '标签: ' + tag.name, clear: () => { const p = new URLSearchParams(queryStr); p.delete('tagId'); p.delete('page'); this.navigate('#/?' + p.toString()); }});
      }

      app.innerHTML = `
        <div class="home-layout">
          <main class="article-list" id="article-list">
            <div class="list-header">
              <div class="sort-tabs">
                <button class="sort-tab ${sort==='hot'?'active':''}" onclick="App.setSort('hot')">最热</button>
                <button class="sort-tab ${sort==='latest'?'active':''}" onclick="App.setSort('latest')">最新</button>
              </div>
              ${activeFilters.length ? '<div class="filter-chips">' + activeFilters.map(f => '<span class="filter-chip">' + S.esc(f.label) + ' <button onclick="(' + f.clear.toString() + ')()">×</button></span>').join('') + '</div>' : ''}
            </div>
            ${articles.length === 0 ? '<div class="empty-state"><div class="empty-icon">&#128221;</div><h3>暂无文章</h3><p>还没有人发布文章，快去写一篇吧</p></div>' : articles.map(a => S.articleCard(a)).join('')}
            ${pages > 1 ? S.pagination(page, pages, queryStr) : ''}
          </main>
          <aside class="sidebar">
            <div class="sidebar-card search-card">
              <div class="search-box">
                <svg class="search-icon" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>
                <input type="text" id="search-input" placeholder="搜索文章..." value="${S.esc(keyword)}" onkeydown="if(event.key==='Enter')App.doSearch()">
              </div>
            </div>
            <div class="sidebar-card">
              <h3>分类</h3>
              <div class="cat-list">
                <div class="cat-item ${!catId ? 'active' : ''}" onclick="App.filterCat('')"><span>全部文章</span><span class="count">${cats.reduce((s,c)=>s+c.articleCount,0)}</span></div>
                ${cats.map(c => '<div class="cat-item ' + (catId == c.id ? 'active' : '') + '" onclick="App.filterCat(' + c.id + ')"><span>' + S.esc(c.name) + '</span><span class="count">' + c.articleCount + '</span></div>').join('')}
              </div>
            </div>
            <div class="sidebar-card">
              <h3>热门标签</h3>
              <div class="tag-cloud">
                ${tags.map(t => '<span class="tag-pill ' + (tagId == t.id ? 'active' : '') + '" onclick="App.filterTag(' + t.id + ')">' + S.esc(t.name) + '</span>').join('')}
              </div>
            </div>
            <div class="sidebar-card">
              <h3>热门文章</h3>
              <div class="hot-list">
                ${hotArticles.map((a,i) => '<div class="hot-item" onclick="App.navigate(\'#/article/' + a.id + '\')"><span class="rank ' + (i<3?'top':'' ) + '">' + (i+1).toString().padStart(2,'0') + '</span><div class="hot-info"><span class="hot-title">' + S.esc(a.title) + '</span><span class="hot-views">' + a.viewCount + ' 阅读</span></div></div>').join('')}
              </div>
            </div>
          </aside>
        </div>`;
    } catch(e) {
      app.innerHTML = '<div class="empty-state"><div class="empty-icon">!</div><h3>加载失败</h3><p>' + S.esc(e.message) + '</p></div>';
    }
  },

  setSort(sort) {
    const params = new URLSearchParams(window.location.hash.split('?')[1] || '');
    params.set('sort', sort); params.set('page', '1');
    this.navigate('#/?' + params.toString());
  },

  filterCat(id) {
    const params = new URLSearchParams(window.location.hash.split('?')[1] || '');
    if (id) params.set('categoryId', id); else params.delete('categoryId');
    params.delete('tagId'); params.delete('keyword'); params.set('page','1');
    this.navigate('#/?' + params.toString());
  },

  filterTag(id) {
    const params = new URLSearchParams(window.location.hash.split('?')[1] || '');
    if (id) params.set('tagId', id); else params.delete('tagId');
    params.delete('categoryId'); params.delete('keyword'); params.set('page','1');
    this.navigate('#/?' + params.toString());
  },

  doSearch() {
    const kw = document.getElementById('search-input')?.value?.trim();
    if (!kw) return;
    const params = new URLSearchParams();
    params.set('keyword', kw); params.set('page', '1');
    this.navigate('#/?' + params.toString());
  },

  // ========== Article Detail ==========
  async renderArticleDetail(id) {
    const app = document.getElementById('app');
    app.innerHTML = '<div class="loading"><div class="spinner"></div></div>';
    try {
      const [res, commentsRes] = await Promise.all([
        API.get('/articles/' + id + '/detail'),
        API.get('/comments/article/' + id)
      ]);
      const a = res.data;
      const comments = commentsRes.data || [];
      let liked = false;
      if (API.isLoggedIn()) {
        try { const lr = await API.get('/articles/' + id + '/liked'); liked = lr.data; } catch(e){}
      }

      const isAuthor = API.user && (API.user.id === a.userId || API.isAdmin());
      const readingTime = Math.max(1, Math.ceil((a.content || '').length / 400));
      app.innerHTML = `
        <div class="reading-progress" id="reading-progress"></div>
        <article class="article-detail">
          <a href="#/" data-link class="back-link">&larr; 返回首页</a>
          ${a.cover ? `<div class="article-cover"><img src="${S.esc(a.cover)}" alt="cover"></div>` : ''}
          <header class="article-header">
            <span class="detail-cat">${S.esc(a.categoryName || '未分类')}</span>
            <h1>${S.esc(a.title)}</h1>
            <div class="detail-meta">
              <div class="author-avatar"${a.avatar ? ` style="--avatar:url(${S.esc(a.avatar)})"` : ''}>${a.avatar ? '' : S.esc((a.nickname || '?')[0])}</div>
              <div class="detail-meta-text">
                <span class="detail-author-name">${S.esc(a.nickname || '未知')}</span>
                <div class="detail-meta-sub">
                  <span>${S.formatDate(a.createTime)}</span>
                  <span class="meta-dot">&middot;</span>
                  <span>${readingTime} 分钟阅读</span>
                  <span class="meta-dot">&middot;</span>
                  <span>${a.viewCount || 0} 次阅读</span>
                </div>
              </div>
            </div>
            ${(a.tags||[]).length ? '<div class="detail-tags">' + a.tags.map(t => '<a href="#/?tagId=' + encodeURIComponent(t) + '" data-link class="tag-pill">' + S.esc(t) + '</a>').join('') + '</div>' : ''}
          </header>
          <div class="article-content">${S.md2html(a.content || '')}</div>
          <div class="article-footer">
            <div class="article-actions">
              <button class="${liked?'liked':''}" onclick="App.toggleLike(${a.id})" id="like-btn">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="${liked?'currentColor':'none'}" stroke="currentColor" stroke-width="2"><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/></svg>
                <span id="like-count">${a.likeCount||0}</span> 赞
              </button>
              <button onclick="App.focusCommentBar()">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
                <span>${a.commentCount||0}</span> 评论
              </button>
              ${isAuthor ? `
                <a href="#/editor/${a.id}" data-link class="btn-icon" title="编辑">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                </a>
                <button class="btn-icon danger" onclick="App.deleteArticle(${a.id})" title="删除">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                </button>
              ` : ''}
            </div>
          </div>
          <section class="comments-section">
            <div class="comments-header">
              <h3>评论 (${comments.length})</h3>
              <select id="comment-sort" onchange="App.sortComments()" class="comment-sort-select">
                <option value="newest">最新</option>
                <option value="oldest">最早</option>
                <option value="hot">最热</option>
              </select>
            </div>
            ${API.isLoggedIn() ? '' : '<p class="comment-login-hint">请<a href="#/login" data-link>登录</a>后发表评论</p>'}
            <div id="comments-list">
              ${comments.length === 0 ? '<div class="comments-empty"><div class="empty-icon-wrap">💬</div><p>还没有评论，来写第一条吧</p></div>' : comments.map(c => S.renderComment(c, 0, a.userId)).join('')}
            </div>
          </section>
        </article>
        ${API.isLoggedIn() ? `
        <div class="comment-bar" id="comment-bar">
          <div class="comment-bar-inner">
            <div class="comment-bar-reply hidden" id="comment-bar-reply">
              <span>↩ 回复 <strong id="comment-bar-target"></strong></span>
              <button onclick="App.cancelReply()">取消</button>
            </div>
            <div class="comment-bar-input-row">
              <textarea id="comment-bar-textarea" placeholder="写下你的想法...（Enter发送，Shift+Enter换行）" rows="1" onfocus="App.expandCommentBar()" onblur="setTimeout(() => App.collapseCommentBar(), 200)" onkeydown="if(event.key==='Enter'&&!event.shiftKey){event.preventDefault();App.submitCommentBar(${a.id})}"></textarea>
              <button onclick="App.submitCommentBar(${a.id})" class="comment-bar-submit">发布</button>
            </div>
          </div>
        </div>` : ''}`;
      if (API.isLoggedIn()) document.body.classList.add('has-comment-bar');
    } catch(e) {
      app.innerHTML = '<div class="empty-state"><div class="empty-icon">!</div><h3>加载失败</h3><p>' + S.esc(e.message) + '</p><a href="#/" data-link>返回首页</a></div>';
    }
  },

  replyTo: null,

  focusCommentBar() {
    const bar = document.getElementById('comment-bar-textarea');
    if (bar) { bar.focus(); this.expandCommentBar(); }
  },

  expandCommentBar() {
    const bar = document.getElementById('comment-bar');
    const textarea = document.getElementById('comment-bar-textarea');
    if (bar) bar.classList.add('expanded');
    if (textarea) textarea.rows = 3;
  },

  collapseCommentBar() {
    const bar = document.getElementById('comment-bar');
    const textarea = document.getElementById('comment-bar-textarea');
    if (bar) bar.classList.remove('expanded');
    if (textarea && !this.replyTo) { textarea.rows = 1; textarea.value = ''; }
  },

  setReply(commentId, username) {
    this.replyTo = commentId;
    const hint = document.getElementById('comment-bar-reply');
    if (hint) hint.classList.remove('hidden');
    const target = document.getElementById('comment-bar-target');
    if (target) target.textContent = username;
    this.focusCommentBar();
  },

  cancelReply() {
    this.replyTo = null;
    const hint = document.getElementById('comment-bar-reply');
    if (hint) hint.classList.add('hidden');
    this.collapseCommentBar();
  },

  async submitCommentBar(articleId) {
    const textarea = document.getElementById('comment-bar-textarea');
    const content = textarea.value.trim();
    if (!content) { Toast.show('请输入评论内容', 'error'); return; }
    try {
      const body = { articleId, content };
      if (this.replyTo) body.parentId = this.replyTo;
      await API.post('/comments', body);
      Toast.show('评论发布成功', 'success');
      this.cancelReply();
      textarea.value = '';
      textarea.rows = 1;
      document.getElementById('comment-bar').classList.remove('expanded');
      this.renderArticleDetail(articleId);
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  async toggleLike(articleId) {
    if (!API.isLoggedIn()) { this.navigate('#/login'); return; }
    const btn = document.getElementById('like-btn');
    const countEl = document.getElementById('like-count');
    if (!btn || !countEl) return;
    try {
      const svg = btn.querySelector('svg');
      const isLiked = btn.classList.contains('liked');
      if (isLiked) {
        await API.delete('/articles/' + articleId + '/like');
        btn.classList.remove('liked');
        if (svg) svg.setAttribute('fill', 'none');
        countEl.textContent = Math.max(0, parseInt(countEl.textContent) - 1);
      } else {
        await API.post('/articles/' + articleId + '/like');
        btn.classList.add('liked');
        if (svg) svg.setAttribute('fill', 'currentColor');
        countEl.textContent = parseInt(countEl.textContent) + 1;
      }
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  async likeComment(commentId) {
    try {
      await API.post('/comments/' + commentId + '/like');
      Toast.show('已点赞');
      document.querySelectorAll(`button[onclick*="likeComment(${commentId})"]`).forEach(b => {
        const svg = b.querySelector('svg');
        if (svg) svg.setAttribute('fill', 'currentColor');
        b.childNodes.forEach(n => { if (n.nodeType === 3 && /\d/.test(n.textContent)) n.textContent = ' ' + (parseInt(n.textContent) + 1); });
      });
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  sortComments() {
    const articleId = window.location.hash.split('/').pop();
    this.renderArticleDetail(articleId);
  },

  async deleteComment(commentId) {
    if (!confirm('确定要删除这条评论吗？')) return;
    try {
      await API.delete('/comments/' + commentId);
      Toast.show('评论已删除', 'success');
      const articleId = window.location.hash.split('/').pop();
      this.renderArticleDetail(articleId);
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  // ========== Auth ==========
  renderAuth(mode) {
    const isLogin = mode === 'login';
    const app = document.getElementById('app');
    app.innerHTML = `
      <div class="auth-page">
        <div class="auth-card">
          <h2>${isLogin ? '欢迎回来' : '加入月白'}</h2>
          <p class="auth-subtitle">${isLogin ? '登录你的账号继续写作' : '注册一个账号开始写作之旅'}</p>
          <form onsubmit="App.handleAuth(event, '${mode}')">
            <div class="form-group"><label>账号</label><input type="text" id="auth-username" required placeholder="请输入账号" autocomplete="username"></div>
            <div class="form-group"><label>密码</label><input type="password" id="auth-password" required placeholder="请输入密码" minlength="6" autocomplete="${isLogin?'current-password':'new-password'}"></div>
            ${!isLogin ? '<div class="form-group"><label>昵称</label><input type="text" id="auth-nickname" required placeholder="给自己起个名字"></div><div class="form-group"><label>邮箱</label><input type="email" id="auth-email" placeholder="可选"></div>' : ''}
            <button type="submit" class="btn-full">${isLogin ? '登录' : '注册'}</button>
          </form>
          <p class="auth-switch">${isLogin ? '还没有账号？<a onclick="App.navigate(\'#/register\')">去注册</a>' : '已有账号？<a onclick="App.navigate(\'#/login\')">去登录</a>'}</p>
        </div>
      </div>`;
  },

  async handleAuth(e, mode) {
    e.preventDefault();
    const isLogin = mode === 'login';
    const body = {
      username: document.getElementById('auth-username').value.trim(),
      password: document.getElementById('auth-password').value
    };
    if (!isLogin) {
      body.nickname = document.getElementById('auth-nickname').value.trim();
      body.email = document.getElementById('auth-email').value.trim() || undefined;
    }
    try {
      const res = await API.post(isLogin ? '/auth/login' : '/auth/register', body);
      if (isLogin) {
        API.saveAuth(res.data.token, res.data.user);
        Toast.show('登录成功', 'success');
        this.navigate('#/');
      } else {
        Toast.show('注册成功，请登录', 'success');
        this.navigate('#/login');
      }
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  // ========== Profile ==========
  async renderProfile() {
    if (!API.isLoggedIn()) { this.navigate('#/login'); return; }
    const app = document.getElementById('app');
    app.innerHTML = '<div class="loading"><div class="spinner"></div></div>';
    try {
      const res = await API.get('/user/info');
      const u = res.data;
      const initial = (u.nickname || u.username || '?')[0].toUpperCase();
      const avatarSrc = u.avatar ? S.esc(u.avatar) : '';
      const avatarHtml = avatarSrc
        ? `<img src="${avatarSrc}" alt="avatar" class="profile-avatar-img" id="profile-avatar-img">`
        : `<div class="profile-avatar-placeholder" id="profile-avatar-img">${initial}</div>`;
      app.innerHTML = `
        <div class="profile-page">
          <div class="profile-hero">
            <div class="profile-hero-avatar" onclick="document.getElementById('avatar-file-input').click()" title="点击更换头像">
              ${avatarHtml}
              <div class="profile-avatar-overlay"><span>更换头像</span></div>
            </div>
            <input type="file" id="avatar-file-input" accept="image/*" style="display:none" onchange="App.uploadAvatar(event)">
            <div class="profile-hero-info">
              <h2>${S.esc(u.nickname || u.username)}</h2>
              <p class="profile-hero-username">@${S.esc(u.username)}${u.role===1 ? ' <span class="badge admin">管理员</span>' : ''}</p>
              ${u.bio ? '<p class="profile-hero-bio">'+S.esc(u.bio)+'</p>' : ''}
              <div class="profile-hero-meta">
                <span>📧 ${S.esc(u.email || '未设置邮箱')}</span>
                <span>🕐 ${S.formatDate(u.createTime)} 加入</span>
              </div>
            </div>
          </div>
          <div class="profile-cols">
            <div class="profile-card">
              <h3>编辑资料</h3>
              <form onsubmit="App.updateProfile(event)">
                <div class="form-group"><label>头像URL</label><div class="avatar-url-row"><input type="text" id="prof-avatar" value="${avatarSrc}" placeholder="上传头像或输入图片链接"><button type="button" class="btn-upload" onclick="document.getElementById('avatar-file-input').click()" title="本地上传">📁</button></div></div>
                <div class="form-group"><label>昵称</label><input type="text" id="prof-nickname" value="${S.esc(u.nickname||'')}" required></div>
                <div class="form-group"><label>简介</label><textarea id="prof-bio" rows="3" placeholder="介绍一下自己...">${S.esc(u.bio||'')}</textarea></div>
                <button type="submit" class="btn-primary">保存修改</button>
              </form>
            </div>
            <div class="profile-card">
              <h3>修改密码</h3>
              <form onsubmit="App.changePassword(event)">
                <div class="form-group"><label>当前密码</label><input type="password" id="pw-old" required placeholder="输入当前密码"></div>
                <div class="form-group"><label>新密码</label><input type="password" id="pw-new" required minlength="6" placeholder="至少6位字符"></div>
                <button type="submit" class="btn-primary">更新密码</button>
              </form>
            </div>
          </div>
        </div>`;
    } catch(e) { app.innerHTML = '<div class="empty-state"><h3>加载失败</h3><p>' + S.esc(e.message) + '</p></div>'; }
  },

  async updateProfile(e) {
    e.preventDefault();
    try {
      await API.put('/user/info', {
        nickname: document.getElementById('prof-nickname').value.trim(),
        bio: document.getElementById('prof-bio').value.trim(),
        avatar: document.getElementById('prof-avatar').value.trim()
      });
      if (API.user) { API.user.nickname = document.getElementById('prof-nickname').value.trim(); API.user.bio = document.getElementById('prof-bio').value.trim(); API.user.avatar = document.getElementById('prof-avatar').value.trim(); localStorage.setItem('user', JSON.stringify(API.user)); }
      Toast.show('信息已更新', 'success');
      this.renderHeader();
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  async uploadAvatar(e) {
    const file = e.target.files[0];
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) { Toast.show('图片大小不能超过5MB', 'error'); return; }
    const formData = new FormData();
    formData.append('file', file);
    try {
      Toast.show('正在上传头像...', 'info');
      const res = await API.upload('/upload/avatar', formData);
      const url = res.data;
      document.getElementById('prof-avatar').value = url;
      const avatarEl = document.getElementById('profile-avatar-img');
      if (avatarEl) {
        if (avatarEl.tagName === 'IMG') {
          avatarEl.src = url;
        } else {
          const img = document.createElement('img');
          img.src = url; img.alt = 'avatar'; img.className = 'profile-avatar-img'; img.id = 'profile-avatar-img';
          avatarEl.parentNode.replaceChild(img, avatarEl);
        }
      }
      if (API.user) { API.user.avatar = url; localStorage.setItem('user', JSON.stringify(API.user)); }
      Toast.show('头像上传成功，记得保存修改', 'success');
    } catch(err) { Toast.show(err.message, 'error'); }
    e.target.value = '';
  },

  async changePassword(e) {
    e.preventDefault();
    try {
      await API.put('/user/password', {
        oldPassword: document.getElementById('pw-old').value,
        newPassword: document.getElementById('pw-new').value
      });
      Toast.show('密码已修改，请重新登录', 'success');
      API.logout();
      setTimeout(() => this.navigate('#/login'), 1000);
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  // ========== Editor ==========
  async renderEditor(editId) {
    if (!API.isLoggedIn()) { this.navigate('#/login'); return; }
    const app = document.getElementById('app');
    app.innerHTML = '<div class="loading"><div class="spinner"></div></div>';
    let article = null;
    try {
      const [catsRes, tagsRes] = await Promise.all([API.get('/categories'), API.get('/tags')]);
      const cats = catsRes.data || [];
      const tags = tagsRes.data || [];
      if (editId) {
        const res = await API.get('/articles/' + editId + '/detail');
        article = res.data;
      }

      app.innerHTML = `
        <div class="editor-page">
          <h2>${editId ? '编辑文章' : '写文章'}</h2>
          <form onsubmit="App.saveArticle(event, ${editId||0})">
            <div class="form-group"><label>标题</label><input type="text" id="editor-title" value="${S.esc(article?.title||'')}" required placeholder="请输入文章标题"></div>
            <div class="editor-row">
              <div class="form-group"><label>分类</label><select id="editor-cat">${cats.map(c => '<option value="'+c.id+'"'+(article&&article.categoryId===c.id?' selected':'')+'>'+S.esc(c.name)+'</option>').join('')}</select></div>
              <div class="form-group"><label>状态</label><select id="editor-status"><option value="1"${!article||article.status===1?' selected':''}>发布</option><option value="0"${article&&article.status===0?' selected':''}>草稿</option></select></div>
            </div>
            <div class="form-group"><label>摘要</label><input type="text" id="editor-summary" value="${S.esc(article?.summary||'')}" placeholder="简短描述这篇文章"></div>
            <div class="form-group"><label>标签</label><div class="tag-checkboxes">${tags.map(t => '<label><input type="checkbox" value="'+t.id+'"'+(article&&(article.tags||[]).includes(t.name)?' checked':'')+'>'+S.esc(t.name)+'</label>').join('')}</div></div>
            <div class="form-group"><label>内容 (支持Markdown)</label><textarea id="editor-content" required placeholder="开始写作...">${S.esc(article?.content||'')}</textarea></div>
            <div class="editor-actions">
              ${editId ? '<button type="button" class="btn btn-danger" onclick="App.deleteArticle('+editId+')">删除</button>' : ''}
              <a href="#/" data-link class="btn btn-outline">取消</a>
              <button type="submit" class="btn btn-primary">${editId ? '保存修改' : '发布文章'}</button>
            </div>
          </form>
        </div>`;
    } catch(e) { app.innerHTML = '<div class="empty-state"><h3>加载失败</h3><p>' + S.esc(e.message) + '</p></div>'; }
  },

  async saveArticle(e, editId) {
    e.preventDefault();
    const tagIds = Array.from(document.querySelectorAll('.tag-checkboxes input:checked')).map(cb => parseInt(cb.value));
    const body = {
      title: document.getElementById('editor-title').value.trim(),
      content: document.getElementById('editor-content').value,
      summary: document.getElementById('editor-summary').value.trim(),
      categoryId: parseInt(document.getElementById('editor-cat').value),
      tagIds: tagIds,
      status: parseInt(document.getElementById('editor-status').value)
    };
    try {
      if (editId) {
        await API.put('/articles/' + editId, body);
        Toast.show('文章已更新', 'success');
      } else {
        const res = await API.post('/articles', body);
        Toast.show('文章发布成功', 'success');
        editId = res.data.id;
      }
      this.navigate('#/article/' + editId);
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  async deleteArticle(id) {
    if (!confirm('确定要删除这篇文章吗？')) return;
    try { await API.delete('/articles/' + id); Toast.show('文章已删除', 'success'); if (window.location.hash.startsWith('#/admin')) { this.renderAdmin(); } else { this.navigate('#/'); } }
    catch(e) { Toast.show(e.message, 'error'); }
  },

  // ========== Admin ==========
  async renderAdmin() {
    if (!API.isAdmin()) { Toast.show('无管理员权限', 'error'); this.navigate('#/'); return; }
    const app = document.getElementById('app');
    app.innerHTML = '<div class="loading"><div class="spinner"></div></div>';
    try {
      const [db, usersRes, articlesRes] = await Promise.all([
        API.get('/admin/dashboard'),
        API.get('/admin/users?page=1&size=50'),
        API.get('/admin/articles?page=1&size=50')
      ]);
      const d = db.data; const users = usersRes.data||[]; const articles = articlesRes.data||[];
      app.innerHTML = `
        <div class="admin-page">
          <h2>后台管理</h2>
          <div class="stats-grid">
            <div class="stat-card"><div class="stat-value">${d.articleCount||0}</div><div class="stat-label">文章总数</div></div>
            <div class="stat-card"><div class="stat-value">${d.commentCount||0}</div><div class="stat-label">评论总数</div></div>
            <div class="stat-card"><div class="stat-value">${d.userCount||0}</div><div class="stat-label">用户总数</div></div>
            <div class="stat-card"><div class="stat-value">${d.totalViewCount||0}</div><div class="stat-label">总阅读量</div></div>
          </div>
          <div class="profile-card">
            <h3>用户管理</h3>
            <table class="data-table">
              <thead><tr><th>ID</th><th>昵称</th><th>账号</th><th>邮箱</th><th>角色</th><th>状态</th><th>操作</th></tr></thead>
              <tbody>${users.map(u => '<tr><td>'+u.id+'</td><td>'+S.esc(u.nickname||'')+'</td><td>'+S.esc(u.username)+'</td><td>'+S.esc(u.email||'-')+'</td><td><span class="badge '+(u.role===1?'admin':'user')+'">'+(u.role===1?'管理员':'用户')+'</span></td><td><span class="badge '+(u.status===1?'active':'disabled')+'">'+(u.status===1?'正常':'禁用')+'</span></td><td><button class="btn-sm '+(u.status===1?'outline':'primary')+'" onclick="App.toggleUserStatus('+u.id+','+u.status+')">'+(u.status===1?'禁用':'启用')+'</button></td></tr>').join('')}</tbody>
            </table>
          </div>
          <div class="profile-card" style="margin-top:24px;">
            <h3>文章管理</h3>
            <table class="data-table">
              <thead><tr><th>ID</th><th>标题</th><th>作者</th><th>阅读</th><th>点赞</th><th>评论</th><th>状态</th><th>操作</th></tr></thead>
              <tbody>${articles.map(a => '<tr><td>'+a.id+'</td><td><a href="#/article/'+a.id+'" data-link>'+S.esc(a.title)+'</a></td><td>'+S.esc(a.nickname||'')+'</td><td>'+a.viewCount+'</td><td>'+a.likeCount+'</td><td>'+a.commentCount+'</td><td><span class="badge '+(a.status===1?'active':'disabled')+'">'+(a.status===1?'已发布':'草稿')+'</span></td><td><a href="#/editor/'+a.id+'" data-link class="btn-sm primary">编辑</a> <button class="btn-sm danger" onclick="App.deleteArticle('+a.id+')">删除</button></td></tr>').join('')}</tbody>
            </table>
          </div>
        </div>`;
    } catch(e) { app.innerHTML = '<div class="empty-state"><h3>加载失败</h3><p>' + S.esc(e.message) + '</p></div>'; }
  },

  async toggleUserStatus(id, currentStatus) {
    try {
      await API.put('/admin/users/' + id + '/status', { status: currentStatus === 1 ? 0 : 1 });
      Toast.show('用户状态已更新', 'success');
      this.renderAdmin();
    } catch(e) { Toast.show(e.message, 'error'); }
  },

  // ========== Global Events ==========
  bindGlobalEvents() {
    document.addEventListener('click', (e) => {
      const link = e.target.closest('[data-link]');
      if (link) {
        e.preventDefault();
        const href = link.getAttribute('href');
        if (href && href.startsWith('#')) this.navigate(href);
      }
    });

    document.getElementById('hamburger')?.addEventListener('click', () => {
      document.getElementById('hamburger').classList.toggle('open');
      document.getElementById('mobile-menu').classList.toggle('open');
    });
  }
};

// ==================== Helpers ====================
const S = {
  esc(str) {
    if (!str) return '';
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
  },

  formatDate(d) {
    if (!d) return '';
    const date = new Date(d);
    if (isNaN(date.getTime())) return d;
    const now = new Date();
    const diff = now - date;
    if (diff < 60000) return '刚刚';
    if (diff < 3600000) return Math.floor(diff/60000) + ' 分钟前';
    if (diff < 86400000) return Math.floor(diff/3600000) + ' 小时前';
    if (diff < 604800000) return Math.floor(diff/86400000) + ' 天前';
    return date.getFullYear() + '-' + String(date.getMonth()+1).padStart(2,'0') + '-' + String(date.getDate()).padStart(2,'0');
  },

  articleCard(a) {
    const coverHtml = a.cover
      ? '<div class="card-cover"><img src="' + this.esc(a.cover) + '" alt="" loading="lazy"></div>'
      : '';
    const readingTime = Math.max(1, Math.ceil((a.content || a.summary || '').length / 400));
    return '<article class="article-card' + (a.cover ? ' has-cover' : '') + '" onclick="App.navigate(\'#/article/' + a.id + '\')">' +
      coverHtml +
      '<div class="card-body">' +
        '<span class="card-cat">' + this.esc(a.categoryName || '未分类') + '</span>' +
        '<h2>' + this.esc(a.title) + '</h2>' +
        (a.summary ? '<p class="card-summary">' + this.esc(a.summary) + '</p>' : '') +
        ((a.tags||[]).length ? '<div class="card-tags">' + a.tags.slice(0,3).map(t => '<span class="tag">' + this.esc(t) + '</span>').join('') + '</div>' : '') +
        '<div class="card-meta">' +
          '<span class="meta-author">' + this.esc(a.nickname||'未知') + '</span>' +
          '<span class="meta-dot">&middot;</span>' +
          '<span>' + this.formatDate(a.createTime) + '</span>' +
          '<span class="meta-dot">&middot;</span>' +
          '<span>' + readingTime + ' 分钟阅读</span>' +
          '<span class="meta-dot">&middot;</span>' +
          '<span>' + (a.likeCount||0) + ' 赞</span>' +
        '</div>' +
      '</div>' +
      '</article>';
  },

  renderComment(c, depth, articleAuthorId) {
    const replies = c.replies || [];
    const isMyComment = API.user && API.user.id === c.userId;
    const isArticleAuthor = c.userId === articleAuthorId;
    const isAdmin = c.userRole === 1;
    return '<div class="comment-item' + (depth > 0 ? ' comment-nested' : '') + '">' +
      '<div class="comment-user">' +
        '<div class="comment-avatar' + (isArticleAuthor ? ' comment-avatar-admin' : '') + '"' + (c.avatar ? ' style="--avatar:url(' + this.esc(c.avatar) + ')"' : '') + '>' + (c.avatar ? '' : this.esc((c.nickname||'?')[0]).toUpperCase()) + '</div>' +
        '<div class="comment-user-info">' +
          '<span class="comment-name">' + this.esc(c.nickname||'') + (isArticleAuthor ? ' <span class="badge admin" style="margin-left:4px;">作者</span>' : '') + '</span>' +
        '</div>' +
      '</div>' +
      (c.replyToNickname ? '<div class="comment-reply-to">↩ 回复 <strong>' + this.esc(c.replyToNickname) + '</strong></div>' : '') +
      '<div class="comment-body">' + this.esc(c.content) + '</div>' +
      '<div class="comment-actions">' +
        '<span class="comment-time">' + this.relativeTime(c.createTime) + '</span>' +
        '<button onclick="App.likeComment(' + c.id + ')">' +
          '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/></svg>' +
          (c.likeCount || 0) +
        '</button>' +
        (API.isLoggedIn() ? '<button onclick="App.setReply(' + c.id + ',\'' + this.esc(c.nickname||'') + '\')">↩ 回复</button>' : '') +
        (isMyComment || API.isAdmin() ? '<button onclick="App.deleteComment(' + c.id + ')" class="comment-delete-btn">删除</button>' : '') +
      '</div>' +
      (replies.length ? '<div class="comment-replies">' + replies.map(r => this.renderComment(r, depth+1, articleAuthorId)).join('') + '</div>' : '') +
      '</div>';
  },

  relativeTime(dateStr) {
    if (!dateStr) return '';
    const now = Date.now();
    const date = new Date(dateStr).getTime();
    const diff = now - date;
    const seconds = Math.floor(diff / 1000);
    const minutes = Math.floor(seconds / 60);
    const hours = Math.floor(minutes / 60);
    const days = Math.floor(hours / 24);
    if (seconds < 60) return '刚刚';
    if (minutes < 60) return minutes + ' 分钟前';
    if (hours < 24) return hours + ' 小时前';
    if (days < 30) return days + ' 天前';
    return this.formatDate(dateStr);
  },

  pagination(page, total, queryStr) {
    if (total <= 1) return '';
    let html = '<div class="pagination">';
    const baseParams = new URLSearchParams(queryStr);
    baseParams.delete('page');

    html += '<button ' + (page <= 1 ? 'disabled' : '') + ' onclick="App.goPage(' + (page-1) + ',\'' + baseParams.toString() + '\')">上一页</button>';
    const start = Math.max(1, page - 2);
    const end = Math.min(total, page + 2);
    for (let i = start; i <= end; i++) {
      html += '<button class="' + (i === page ? 'active' : '') + '" onclick="App.goPage(' + i + ',\'' + baseParams.toString() + '\')">' + i + '</button>';
    }
    html += '<button ' + (page >= total ? 'disabled' : '') + ' onclick="App.goPage(' + (page+1) + ',\'' + baseParams.toString() + '\')">下一页</button>';
    html += '</div>';
    return html;
  },

  md2html(md) {
    if (!md) return '';
    // Simple Markdown to HTML
    let html = this.esc(md);
    // Code blocks
    html = html.replace(/```(\w*)\n([\s\S]*?)```/g, '<pre><code>$2</code></pre>');
    // Inline code
    html = html.replace(/`([^`]+)`/g, '<code>$1</code>');
    // Headers
    html = html.replace(/^### (.+)$/gm, '<h3>$1</h3>');
    html = html.replace(/^## (.+)$/gm, '<h2>$1</h2>');
    html = html.replace(/^# (.+)$/gm, '<h2>$1</h2>');
    // Bold/Italic
    html = html.replace(/\*\*\*(.+?)\*\*\*/g, '<strong><em>$1</em></strong>');
    html = html.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
    html = html.replace(/\*(.+?)\*/g, '<em>$1</em>');
    // Blockquote
    html = html.replace(/^&gt; (.+)$/gm, '<blockquote>$1</blockquote>');
    // Images
    html = html.replace(/!\[([^\]]*)\]\(([^)]+)\)/g, '<img src="$2" alt="$1">');
    // Links
    html = html.replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2" target="_blank">$1</a>');
    // Horizontal rule
    html = html.replace(/^---$/gm, '<hr>');
    // Paragraphs (double newline)
    html = '<p>' + html.split(/\n\n+/).join('</p><p>') + '</p>';
    // Single newlines within paragraphs
    html = html.replace(/\n/g, '<br>');
    // Clean up empty paragraphs
    html = html.replace(/<p><\/p>/g, '');
    return html;
  }
};

// Pagination helper
App.goPage = function(page, queryStr) {
  const params = new URLSearchParams(queryStr);
  params.set('page', page);
  this.navigate('#/?' + params.toString());
};

// ==================== Boot ====================
document.addEventListener('DOMContentLoaded', () => App.init());
