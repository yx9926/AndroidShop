'use strict';
const el = id => document.getElementById(id);
const form = el('product');
let key = '', items = [], editing = null, previewUrl = '';

async function request(path = '', options = {}) {
  const response = await fetch('/api/admin/products' + path, {
    ...options, headers: {Authorization: 'Bearer ' + key}
  });
  const body = await response.json();
  if (!response.ok) throw new Error(body.message || '操作失败');
  return body.data;
}

function render() {
  const term = el('search').value.trim().toLowerCase();
  const state = el('state').value;
  const visible = items.filter(p => (!state || String(p.published) === state)
    && (p.name + ' ' + p.category).toLowerCase().includes(term));
  el('count').textContent = '共 ' + visible.length + ' 件商品';
  el('empty').hidden = visible.length > 0;
  el('empty').textContent = items.length ? '没有匹配的商品，请修改筛选条件' : '还没有商品，点击「新增商品」发布第一件商品';
  el('rows').replaceChildren();
  el('categories').replaceChildren(...Array.from(new Set(items.map(p => p.category)), v => new Option(v, v)));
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
      placeholder.textContent = '无图';
      name.append(placeholder);
    }
    name.append(p.name);
    for (const value of [p.category, '¥' + p.price.toFixed(2), p.stock]) row.insertCell().textContent = value;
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
        el('notice').textContent = p.name + (p.published ? ' 已上架' : ' 已下架');
      } catch (e) {
        el('notice').textContent = e.message;
        toggle.disabled = false;
      }
    };
    actions.append(edit, toggle);
  }
}

el('login').onsubmit = async event => {
  event.preventDefault();
  key = el('key').value;
  try {
    items = await request();
    el('key').value = '';
    el('login').hidden = true;
    el('workspace').hidden = el('logout').hidden = false;
    el('notice').textContent = '';
    render();
  } catch (e) {
    key = '';
    el('notice').textContent = e.message;
  }
};
el('logout').onclick = () => location.reload();
el('search').oninput = el('state').onchange = render;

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
}

el('add').onclick = () => openEditor(null);
el('cancel').onclick = () => el('editor').close();
el('editor').onclose = () => preview('');
form.elements.image.onchange = event => {
  const file = event.target.files[0];
  preview(file ? URL.createObjectURL(file) : '');
};
form.onsubmit = async event => {
  event.preventDefault();
  el('save').disabled = true;
  try {
    const data = new FormData(form);
    if (data.get('image').size > 3 * 1024 * 1024) throw new Error('封面不能超过 3 MB');
    const saved = await request(editing ? '/' + editing.id : '', {method:'POST', body:data});
    if (editing) Object.assign(editing, saved);
    else items.unshift(saved);
    el('search').value = el('state').value = '';
    render();
    el('editor').close();
    el('notice').textContent = saved.name + ' 已保存';
  } catch (e) {
    el('error').textContent = e.message;
  } finally {
    el('save').disabled = false;
  }
};
