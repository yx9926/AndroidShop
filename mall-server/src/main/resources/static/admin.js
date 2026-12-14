'use strict';
const el = id => document.getElementById(id);
const form = el('product');
let state = '', key = '', items = [], editing = null, previewUrl = '';

async function request(path = '', options = {}) {
  let response;
  try {
    response = await fetch('/api/admin/products' + path, {
    ...options, headers: {Authorization: 'Bearer ' + key}
    });
  } catch {
    throw new Error('连接失败，请检查网络后重试');
  }
  const body = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(body.message || '操作失败');
  return body.data;
}

let dismiss;
function notice(text) {
  clearTimeout(dismiss);
  el('notice').textContent = text;
  if (el('login').hidden) dismiss = setTimeout(() => { el('notice').textContent = ''; }, 3200);
}

function render() {
  const term = el('search').value.trim().toLowerCase();
  const live = items.filter(p => p.published).length;
  el('allCount').textContent = items.length;
  el('liveCount').textContent = live;
  el('hiddenCount').textContent = items.length - live;
  el('soldCount').textContent = items.filter(p => p.stock === 0).length;
  for (const button of document.querySelectorAll('[data-filter]'))
    button.setAttribute('aria-pressed', String(button.dataset.filter === state));
  const categories = new Set(items.map(p => p.category));
  const choice = el('category').value;
  el('category').replaceChildren(new Option('全部分类', ''), ...Array.from(categories, v => new Option(v,v)));
  if (categories.has(choice)) el('category').value = choice;
  const visible = items.filter(p => (state === 'empty' ? p.stock === 0 : !state || String(p.published) === state)
    && (!el('category').value || p.category === el('category').value)
    && (p.name + ' ' + p.category).toLowerCase().includes(term));
  el('count').textContent = '共 ' + visible.length + ' 件商品';
  el('empty').hidden = visible.length > 0;
  el('empty').textContent = items.length ? '没有匹配的商品，请修改筛选条件' : '还没有商品，点击「新增商品」发布第一件商品';
  el('rows').replaceChildren();
  el('categories').replaceChildren(...Array.from(categories, v => new Option(v, v)));
  for (const p of visible) {
    const row = el('rows').insertRow();
    const name = row.insertCell();
    if (p.cover.startsWith('/api/covers/')) {
      const img = new Image();
      img.src = p.cover;
      img.alt = '';
      name.append(img);
    } else {
      const placeholder = document.createElement('span');
      placeholder.className = 'placeholder';
      placeholder.textContent = Array.from(p.category)[0];
      name.append(placeholder);
    }
    const title = document.createElement('span');
    title.textContent = p.name;
    name.append(title);
    for (const value of [p.category, '¥' + p.price.toFixed(2), p.stock, p.sales]) row.insertCell().textContent = value;
    if (p.stock === 0) row.cells[3].className = 'sold';
    const tag = document.createElement('span');
    tag.className = p.published ? 'tag live' : 'tag';
    tag.textContent = p.published ? '已上架' : '已下架';
    row.insertCell().append(tag);
    const actions = row.insertCell();
    const edit = document.createElement('button');
    edit.textContent = '编辑';
    edit.onclick = () => openEditor(p);
    const toggle = document.createElement('button');
    toggle.textContent = p.published ? '下架' : '上架';
    toggle.onclick = async () => {
      toggle.disabled = true;
      try {
        const updated = await request('/' + p.id + '/publication?published=' + !p.published, {method:'PATCH'});
        Object.assign(p, updated);
        render();
        notice(p.name + (p.published ? ' 已上架' : ' 已下架'));
      } catch (e) {
        notice(e.message);
        toggle.disabled = false;
      }
    };
    actions.append(edit, toggle);
  }
}

el('login').onsubmit = async event => {
  event.preventDefault();
  if (event.currentTarget.querySelector('button').disabled) return;
  const submit = el('login').querySelector('button');
  submit.disabled = true;
  key = el('key').value;
  try {
    items = await request();
    el('key').value = '';
    el('login').hidden = true;
    el('workspace').hidden = el('logout').hidden = false;
    notice('');
    render();
  } catch (e) {
    key = '';
    notice(e.message);
  } finally {
    submit.disabled = false;
  }
};
el('logout').onclick = () => location.reload();
el('search').oninput = el('category').onchange = render;
for (const button of document.querySelectorAll('[data-filter]')) {
  button.onclick = () => { state = button.dataset.filter; render(); };
}
function clearFilters() {
  state = '';
  el('search').value = el('category').value = '';
  render();
}
el('reset').onclick = clearFilters;
el('refresh').onclick = async () => {
  el('refresh').disabled = true;
  try {
    items = await request();
    render();
    notice('库存与销量已更新');
  } catch (e) {
    notice(e.message);
  } finally {
    el('refresh').disabled = false;
  }
};

function preview(url) {
  if (previewUrl) URL.revokeObjectURL(previewUrl);
  previewUrl = url.startsWith('blob:') ? url : '';
  el('preview').hidden = !url;
  if (url) el('preview').src = url;
  else el('preview').removeAttribute('src');
}

function openEditor(p) {
  editing = p;
  form.reset();
  el('error').textContent = '';
  el('title').textContent = p ? '编辑商品' : '新增商品';
  if (p) {
    for (const field of ['name','category','price','originalPrice','description','stock','published'])
      form.elements[field].value = String(p[field]);
  }
  preview(p?.cover.startsWith('/api/covers/') ? p.cover : '');
  el('editor').showModal();
  el('editor').scrollTop = 0;
}

el('add').onclick = () => openEditor(null);
el('cancel').onclick = () => el('editor').close();
el('editor').oncancel = event => { if (el('save').disabled) event.preventDefault(); };
el('editor').onclose = () => preview('');
form.elements.image.onchange = event => {
  const file = event.target.files[0];
  preview(file ? URL.createObjectURL(file) : '');
};
form.onsubmit = async event => {
  event.preventDefault();
  if (el('save').disabled) return;
  el('save').disabled = el('cancel').disabled = true;
  el('save').textContent = '保存中…';
  try {
    const data = new FormData(form);
    if (data.get('image').size > 3 * 1024 * 1024) throw new Error('封面不能超过 3 MB');
    const saved = await request(editing ? '/' + editing.id : '', {method:'POST', body:data});
    if (editing) Object.assign(editing, saved);
    else items.unshift(saved);
    clearFilters();
    el('editor').close();
    notice(saved.name + ' 已保存');
  } catch (e) {
    el('error').textContent = e.message;
  } finally {
    el('save').disabled = el('cancel').disabled = false;
    el('save').textContent = '保存商品';
  }
};
