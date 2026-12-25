'use strict';
const el = id => document.getElementById(id);
const form = el('product');
let state = '', key = '', items = [], editing = null, previewUrl = '';

async function request(path = '', options = {}, resource = 'products') {
  let response;
  try {
    response = await fetch('./api/admin/' + resource + path, {
    ...options, headers: {Authorization: 'Bearer ' + key}
    });
  } catch {
    throw new Error('连接失败，请检查网络后重试');
  }
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const fallback = response.status === 403
      ? '服务器拒绝了请求（403），请检查管理页地址和反向代理配置。'
      : '操作失败（HTTP ' + response.status + '）';
    throw new Error(body.message || fallback);
  }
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
      img.src = '.' + p.cover;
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
    const gallery = document.createElement('button');
    gallery.textContent = '附图';
    gallery.onclick = () => openGallery(p);
    actions.append(edit, gallery, toggle);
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
  const hint = el('stockHint');
  hint.textContent = p ? '正在核对回补容量…' : '最多一亿件';
  if (p) request('/' + p.id + '/capacity').then(limit => {
    if (editing !== p) return;
    form.elements.stock.max = String(Math.max(p.stock, limit));
    hint.textContent = p.stock > limit ? '当前仅可保留或下调库存'
      : '可再补 ' + (limit - p.stock).toLocaleString() + ' 件，库存上限 ' + limit.toLocaleString();
  }).catch(() => {
    if (editing === p) hint.textContent = '容量暂时不可用，保存时由服务器校验';
  });
  form.reset();
  // 允许维护历史超限商品，切换到其他商品或新增时恢复正常上限。
  form.elements.stock.max = String(Math.max(100000000, p?.stock ?? 0));
  el('error').textContent = '';
  el('title').textContent = p ? '编辑商品' : '新增商品';
  if (p) {
    for (const field of ['name','category','price','originalPrice','description','stock','published'])
      form.elements[field].value = String(p[field]);
  }
  preview(p?.cover.startsWith('/api/covers/') ? '.' + p.cover : '');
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
    if (editing) data.set('expectedStock', editing.stock);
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

let orders = [];
function renderOrders() {
  const term = el('orderSearch').value.trim().toLowerCase();
  const state = el('orderState').value;
  const list = orders.filter(o => (!state || o.status === state) &&
    (o.orderNo + ' ' + o.receiver).toLowerCase().includes(term));
  el('orderCount').textContent = list.length ? '共 ' + list.length + ' 笔' : '暂无匹配订单';
  const rows = el('orderRows');
  rows.replaceChildren();
  for (const order of list) {
    const row = rows.insertRow();
    const main = row.insertCell();
    main.textContent = order.orderNo;
    const time = document.createElement('small');
    time.textContent = order.createdAt.slice(0, 19).replace('T', ' ');
    main.append(time);
    row.insertCell().textContent = order.receiver;
    row.insertCell().textContent = '¥' + Number(order.total).toFixed(2);
    row.insertCell().textContent = order.status;
    const action = row.insertCell();
    if (order.status === '退款审核中') {
      const reason = document.createElement('small');
      reason.textContent = '原因 · ' + order.refundReason;
      main.append(reason);
      for (const approve of [true, false]) {
        const audit = document.createElement('button');
        audit.textContent = approve ? '同意退款' : '驳回';
        audit.onclick = async () => {
          if (!confirm(audit.textContent + '？订单 ' + order.orderNo + '，实付 ¥' + order.total.toFixed(2)
              + (approve ? '。将退回整单库存及优惠券。' : '。将恢复申请前的订单状态。'))) return;
          action.querySelectorAll('button').forEach(b => b.disabled = true);
          try {
            await request('/' + order.id + '/refund?approve=' + approve, {method:'POST'}, 'orders');
            notice('处理成功');
          } catch (error) { notice(error.message); }
          await loadOrders();
        };
        action.append(audit);
      }
      continue;
    }
    if (order.status !== '待发货') continue;
    const button = document.createElement('button');
    button.className = 'primary';
    button.textContent = '模拟发货';
    button.onclick = async () => {
      if (!confirm('确认模拟发货？\n订单号 ' + order.orderNo + '\n收货人 ' + order.receiver + '\n不会创建真实物流单。')) return;
      button.disabled = true;
      try {
        await request('/' + order.id + '/ship', {method: 'POST'}, 'orders');
        notice('模拟发货成功');
      } catch (error) {
        notice(error.message);
      }
      await loadOrders();
    };
    action.append(button);
  }
}

let orderVersion = 0;
async function loadOrders() {
  const version = ++orderVersion;
  orders = [];
  el('orderRows').replaceChildren();
  el('orderCount').textContent = '正在加载…';
  try {
    const data = await request('', {}, 'orders');
    if (version !== orderVersion) return;
    orders = data;
    renderOrders();
  } catch (error) {
    if (version === orderVersion) el('orderCount').textContent = error.message;
  }
}

function selectPanel(showOrders, carousel = false) {
  el('carouselPanel').hidden = !carousel;
  el('showCarousel').classList.toggle('primary', carousel);
  el('productPanel').hidden = showOrders || carousel;
  if (carousel) loadCarousel();
  else clearTimeout(scheduleTimer);
  el('orderPanel').hidden = !showOrders;
  el('showProducts').classList.toggle('primary', !showOrders && !carousel);
  el('showOrders').classList.toggle('primary', showOrders);
  if (showOrders) loadOrders();
}
el('showProducts').onclick = () => selectPanel(false);
el('showOrders').onclick = () => selectPanel(true);
el('reloadOrders').onclick = loadOrders;
el('orderSearch').oninput = renderOrders;
el('orderState').onchange = renderOrders;

el('couponOpen').onclick = () => {
  el('couponError').textContent = '';
  el('couponDialog').showModal();
};
el('couponClose').onclick = () => el('couponDialog').close();
el('couponForm').onsubmit = async event => {
  event.preventDefault();
  const button = event.currentTarget.querySelector('.primary');
  if (button.disabled) return;
  button.disabled = true;
  try {
    await request('', {method:'POST', body:new FormData(event.currentTarget)}, 'coupons');
    el('couponDialog').close();
    notice('优惠券已发布');
  } catch (error) { el('couponError').textContent = error.message; }
  finally { button.disabled = false; }
};

function openGallery(product) {
  const dialog = el('galleryDialog'), file = el('galleryFile'), clear = el('clearGallery');
  const label = el('galleryStatus');
  el('galleryName').textContent = product.name;
  const show = () => {
    const urls = product.gallery ? product.gallery.split(',') : [];
    el('galleryList').replaceChildren(...urls.map(path => {
      const image = new Image();
      image.src = '.' + path;
      image.alt = product.name;
      return image;
    }));
    clear.disabled = !urls.length;
    file.disabled = urls.length >= 5;
    label.textContent = '已添加 ' + urls.length + ' / 5';
  };
  const update = async files => {
    if (files && files.length + (product.gallery ? product.gallery.split(',').length : 0) > 5) {
      label.textContent = '附图不能超过 5 张';
      file.value = '';
      return;
    }
    file.disabled = clear.disabled = el('galleryClose').disabled = true;
    dialog.oncancel = e => e.preventDefault();
    label.textContent = '正在保存…';
    try {
      for (const image of files || [null]) {
        const data = new FormData();
        if (image) data.append('image', image);
        else data.append('clear', 'true');
        Object.assign(product, await request('/' + product.id + '/gallery', {method:'POST', body:data}));
      }
      show();
    } catch (error) { show(); label.textContent = error.message; }
    finally { file.value = ''; el('galleryClose').disabled = false; dialog.oncancel = null; }
  };
  file.onchange = () => { if (file.files.length) update(Array.from(file.files)); };
  clear.onclick = () => { if (confirm('确认清空全部附图？主图将保留。')) update(null); };
  el('galleryClose').onclick = () => dialog.close();
  show();
  dialog.showModal();
}

const carouselForm = el('carouselForm');
const fields = carouselForm.elements;
const carouselDialog = el('carouselDialog');
const carouselRequest = (path = '', options = {}) => request(path, options, 'home/carousel');
let carousel, choices = [], currentEntry, carouselBusy = false, carouselVersion = 0;

function beijing(value) {
  if (!value) return '';
  return new Date(Date.parse(value) + 8 * 3600000).toISOString().slice(0, -1);
}

function carouselCover(product) {
  if (!product?.cover?.startsWith('/api/covers/')) {
    const blank = document.createElement('div');
    blank.className = 'placeholder';
    blank.textContent = '无封面';
    return blank;
  }
  const img = document.createElement('img');
  img.alt = '商品封面';
  img.src = '.' + product.cover;
  return img;
}

function goodsLabel(product) {
  return product.name + ' · ¥' + product.price.toFixed(2) + (product.stock ? '' : ' · 售罄');
}

function renderCarousel() {
  const {enabled, preview, items: rows} = carousel;
  el('carouselToggle').textContent = enabled ? '关闭轮播位' : '开启轮播位';
  const area = el('carouselPreview');
  area.replaceChildren();
  if (preview.mode === 'OFF') area.textContent = '轮播位已关闭，配置已保留。';
  if (preview.mode === 'AUTO') area.textContent = '自动推荐 · 客户端根据浏览偏好和可售商品选择，最多四张。';
  for (const id of preview.productIds) {
    const product = rows.find(row => row.productId === id).product;
    const slide = document.createElement('div');
    slide.className = 'slide';
    const copy = document.createElement('div');
    const badge = document.createElement('span');
    badge.textContent = '今日精选  ·  ' + product.category;
    const title = document.createElement('strong');
    title.textContent = product.name;
    const price = document.createElement('b');
    price.textContent = '¥' + product.price.toFixed(2) + '  ›';
    copy.append(badge, title, price);
    slide.append(copy, carouselCover(product));
    area.append(slide);
  }
  el('carouselEmpty').hidden = rows.length > 0;
  el('carouselRows').replaceChildren();
  for (const row of rows) {
    const tr = el('carouselRows').insertRow();
    tr.insertCell().textContent = row.sortOrder;
    const goods = document.createElement('div');
    goods.className = 'carouselGoods';
    const name = row.product?.name || '商品 #' + row.productId;
    goods.append(carouselCover(row.product), row.product ? goodsLabel(row.product) : name);
    tr.insertCell().append(goods);
    tr.insertCell().textContent = (!row.enabled && row.status !== '已停用' ? '已停用 · ' : '') + row.status;
    const time = value => value ? beijing(value).replace('T',' ').replace(/\.000$/, '') : '不限';
    tr.insertCell().textContent = '起 ' + time(row.startsAt) + '\n止 ' + time(row.endsAt);
    const actions = tr.insertCell();
    const action = (label, run) => {
      const button = document.createElement('button');
      button.textContent = label;
      button.onclick = run;
      actions.append(button);
    };
    action('编辑', () => editCarousel(row));
    const path = '/items/' + row.id;
    action(row.enabled ? '停用' : '启用', () => {
      const body = new FormData();
      body.set('productId', row.productId);
      body.set('sortOrder', row.sortOrder);
      body.set('revision', row.revision);
      body.set('enabled', !row.enabled);
      for (const key of ['startsAt','endsAt']) if (row[key]) body.set(key, row[key]);
      changeCarousel(path, {method:'POST', body});
    });
    action('删除', () => {
      if (confirm('确认移除「' + name + '」的轮播条目？原商品将保留。'))
        changeCarousel(path + '?revision=' + row.revision, {method:'DELETE'});
    });
  }
}

let scheduleTimer;
function schedulePreview(config, elapsed) {
  clearTimeout(scheduleTimer);
  let delay = 60000;
  for (const row of config.items) {
    for (const time of [row.startsAt, row.endsAt]) {
      const remaining = Date.parse(time) - config.serverTime;
      if (remaining > 0) delay = Math.min(delay, Math.max(250, remaining - elapsed + 100));
    }
  }
  scheduleTimer = setTimeout(refreshPreview, delay);
}

async function refreshPreview() {
  clearTimeout(scheduleTimer);
  if (document.hidden || el('carouselPanel').hidden || !key) return;
  if (carouselBusy || carouselDialog.open || !carousel) {
    scheduleTimer = setTimeout(refreshPreview, 2000);
    return;
  }
  const version = ++carouselVersion;
  const start = performance.now();
  try {
    const config = await carouselRequest();
    if (version !== carouselVersion || el('carouselPanel').hidden) return;
    if (carouselBusy || carouselDialog.open) {
      scheduleTimer = setTimeout(refreshPreview, 2000);
      return;
    }
    carousel = config;
    renderCarousel();
    schedulePreview(config, performance.now() - start);
  } catch (error) {
    if (version !== carouselVersion) return;
    el('carouselPreview').textContent = '预览更新失败，将自动重试';
    scheduleTimer = setTimeout(refreshPreview, 15000);
  }
}
document.addEventListener('visibilitychange', refreshPreview);

async function loadCarousel() {
  clearTimeout(scheduleTimer);
  const start = performance.now();
  const version = ++carouselVersion;
  carousel = null;
  el('carouselToggle').textContent = '轮播位开关';
  el('carouselToggle').disabled = el('carouselAdd').disabled = true;
  el('carouselRows').replaceChildren();
  el('carouselEmpty').hidden = true;
  el('carouselPreview').textContent = '正在获取生效配置…';
  try {
    const [config, catalog] = await Promise.all([carouselRequest(), request()]);
    if (version !== carouselVersion) return;
    carousel = config;
    choices = catalog.filter(p => p.published);
    renderCarousel();
    schedulePreview(config, performance.now() - start);
    el('carouselToggle').disabled = el('carouselAdd').disabled = false;
  } catch (e) {
    if (version === carouselVersion) el('carouselPreview').textContent = e.message + '，请刷新重试';
  }
}

function showSelection() {
  const id = Number(fields.productId.value);
  const product = choices.find(p => p.id === id) || (currentEntry?.productId === id && currentEntry.product);
  el('carouselProduct').replaceChildren();
  if (product) el('carouselProduct').append(carouselCover(product), goodsLabel(product));
}

function filterChoices() {
  const term = el('carouselSearch').value.trim().toLowerCase();
  const selected = fields.productId.value;
  const matches = choices.filter(p => (p.name + ' ' + p.category).toLowerCase().includes(term));
  fields.productId.replaceChildren(new Option(matches.length ? '请选择商品' : '没有匹配的已上架商品', ''));
  if (currentEntry && !currentEntry.product?.published && !term)
    fields.productId.add(new Option((currentEntry.product?.name || '商品不存在') + '（不可用）', currentEntry.productId));
  for (const p of matches) fields.productId.add(new Option(goodsLabel(p), p.id));
  fields.productId.value = selected;
  if (fields.productId.selectedIndex < 0) fields.productId.selectedIndex = 0;
  showSelection();
}

function editCarousel(row) {
  currentEntry = row;
  carouselForm.reset();
  el('carouselTitle').textContent = row ? '编辑轮播' : '新增轮播';
  el('carouselError').textContent = '';
  filterChoices();
  fields.productId.value = row?.productId ?? '';
  fields.sortOrder.value = row?.sortOrder ?? 0;
  fields.enabled.value = String(row?.enabled ?? true);
  for (const key of ['startsAt','endsAt']) fields[key].value = beijing(row?.[key]);
  showSelection();
  carouselDialog.showModal();
}

async function changeCarousel(path, options) {
  if (carouselBusy) return;
  carouselBusy = true;
  const buttons = document.querySelectorAll('#carouselPanel button,#carouselForm button');
  buttons.forEach(b => b.disabled = true);
  try {
    await carouselRequest(path, options);
    carouselDialog.close();
    notice('轮播配置已更新');
    await loadCarousel();
  } catch (e) {
    if (carouselDialog.open) el('carouselError').textContent = e.message;
    else notice(e.message);
  } finally {
    buttons.forEach(b => b.disabled = false);
    if (!carousel) el('carouselToggle').disabled = el('carouselAdd').disabled = true;
    carouselBusy = false;
  }
}

el('showCarousel').onclick = () => selectPanel(false, true);
el('carouselReload').onclick = loadCarousel;
el('carouselAdd').onclick = () => editCarousel(null);
el('carouselToggle').onclick = () => changeCarousel('?enabled=' + !carousel.enabled, {method:'PATCH'});
el('carouselSearch').oninput = filterChoices;
fields.productId.onchange = showSelection;
el('carouselCancel').onclick = () => carouselDialog.close();
carouselDialog.oncancel = event => { if (carouselBusy) event.preventDefault(); };
carouselForm.onsubmit = event => {
  event.preventDefault();
  const body = new FormData(carouselForm);
  if (currentEntry) body.set('revision', currentEntry.revision);
  for (const key of ['startsAt','endsAt']) {
    if (body.get(key)) body.set(key, body.get(key) + '+08:00');
    else body.delete(key);
  }
  changeCarousel('/items' + (currentEntry ? '/' + currentEntry.id : ''), {method:'POST', body});
};
