/* CoWorkHub frontend: login, role-based navigation and the screens that consume the API. */
const $ = (sel) => document.querySelector(sel);
const money = (n) => new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 }).format(n);
const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmtDate = (iso) => iso.replace('T', ' ').slice(0, 16);

let user = null;       // { usuario, rol, miembroId }
let currentView = null;

// ------------------------------------------------------------------ helpers
function toast(message, isError = false) {
  const el = $('#toast');
  el.textContent = message;
  el.className = 'toast' + (isError ? ' error' : '');
  el.hidden = false;
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => { el.hidden = true; }, 4500);
}

async function guard(fn) {
  try { return await fn(); } catch (e) { toast(e.message, true); }
}

function table(columns, rows, actions) {
  if (!rows.length) return '<p class="empty">Sin registros.</p>';
  const head = columns.map((c) => `<th>${esc(c[0])}</th>`).join('') + (actions ? '<th>Acciones</th>' : '');
  const body = rows.map((r, i) => '<tr>' + columns.map((c) => {
    const v = typeof c[1] === 'function' ? c[1](r) : r[c[1]];
    return `<td>${c[2] === 'raw' ? v : esc(v)}</td>`;
  }).join('') + (actions ? `<td>${actions(r, i)}</td>` : '') + '</tr>').join('');
  return `<div class="table-wrap"><table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table></div>`;
}
const badge = (s) => `<span class="badge ${esc(s)}">${esc(s)}</span>`;

// Generic modal form. fields: [{name,label,type,required,min,step,options,value}]
async function openForm(title, fields, onSubmit) {
  $('#dialogTitle').textContent = title;
  const box = $('#dialogFields');
  box.innerHTML = '';
  for (const f of fields) {
    const label = document.createElement('label');
    label.append(f.label + (f.required ? ' *' : ''));
    let input;
    if (f.type === 'select' || f.type === 'multiselect') {
      input = document.createElement('select');
      if (f.type === 'multiselect') { input.multiple = true; input.size = 4; }
      else if (!f.required) input.add(new Option('— ninguno —', ''));
      const options = typeof f.options === 'function' ? await f.options() : f.options;
      options.forEach((o) => {
        const opt = new Option(o.label, o.value);
        const selected = Array.isArray(f.value) ? f.value.map(String).includes(String(o.value)) : String(f.value ?? '') === String(o.value);
        opt.selected = selected;
        input.add(opt);
      });
    } else if (f.type === 'services') {
      input = document.createElement('div');
      const services = await Api.get('/api/servicios-adicionales');
      services.forEach((s) => {
        const row = document.createElement('div');
        row.className = 'service-row';
        row.innerHTML = `<input type="number" min="0" value="0" data-service="${s.id}"> ${esc(s.name)} (${money(s.unitPrice)})`;
        input.append(row);
      });
    } else {
      input = document.createElement('input');
      input.type = f.type || 'text';
      if (f.type === 'checkbox') input.checked = f.value ?? true;
      else if (f.value !== undefined && f.value !== null) input.value = f.value;
      if (f.min !== undefined) input.min = f.min;
      if (f.step !== undefined) input.step = f.step;
      if (f.max !== undefined) input.max = f.max;
    }
    input.name = f.name;
    if (f.required && f.type !== 'services') input.required = true;
    label.append(input);
    box.append(label);
  }
  const dialog = $('#formDialog');
  const form = $('#dialogForm');
  form.onsubmit = async (ev) => {
    ev.preventDefault();
    if (!form.reportValidity()) return;
    const values = {};
    fields.forEach((f) => {
      const el = form.elements[f.name] || box.querySelector(`[name="${f.name}"]`);
      if (f.type === 'checkbox') values[f.name] = el.checked;
      else if (f.type === 'multiselect') values[f.name] = [...el.selectedOptions].map((o) => Number(o.value));
      else if (f.type === 'services') values[f.name] = [...el.querySelectorAll('input')]
        .filter((i) => Number(i.value) > 0).map((i) => ({ serviceId: Number(i.dataset.service), quantity: Number(i.value) }));
      else if (el.value === '') values[f.name] = null;
      else if (f.type === 'number' || (f.type === 'select' && f.numeric !== false)) values[f.name] = Number(el.value);
      else values[f.name] = el.value;
    });
    try { await onSubmit(values); dialog.close(); } catch (e) { toast(e.message, true); }
  };
  $('#dialogCancel').onclick = () => dialog.close();
  dialog.showModal();
}

const opts = (path, label) => async () => (await Api.get(path)).map((o) => ({ value: o.id, label: label(o) }));
const isStaff = () => user.rol === 'ADMIN' || user.rol === 'RECEPTIONIST';
const isAdmin = () => user.rol === 'ADMIN';

// ------------------------------------------------------------------ catalogs
const roomTypes = [{ value: 'MEETING_ROOM', label: 'Sala de reuniones' }, { value: 'PRIVATE_OFFICE', label: 'Oficina privada' }, { value: 'DESK', label: 'Escritorio' }];
const catalogs = {
  sedes: { title: 'Sedes', path: '/api/sedes',
    columns: [['ID', 'id'], ['Nombre', 'name'], ['Ciudad', 'city'], ['Dirección', 'address'], ['Apertura', (r) => r.openingTime.slice(0, 5)], ['Cierre', (r) => r.closingTime.slice(0, 5)]],
    fields: (r = {}) => [
      { name: 'name', label: 'Nombre', required: true, value: r.name }, { name: 'city', label: 'Ciudad', required: true, value: r.city },
      { name: 'address', label: 'Dirección', required: true, value: r.address },
      { name: 'openingTime', label: 'Hora de apertura', type: 'time', required: true, value: r.openingTime?.slice(0, 5) },
      { name: 'closingTime', label: 'Hora de cierre', type: 'time', required: true, value: r.closingTime?.slice(0, 5) }] },
  salas: { title: 'Salas', path: '/api/salas',
    columns: [['ID', 'id'], ['Nombre', 'name'], ['Sede', 'locationName'], ['Tipo', 'type'], ['Capacidad', 'capacity'], ['Tarifa/h', (r) => money(r.hourlyRate)],
      ['Activa', (r) => (r.active ? 'Sí' : 'No')], ['Equipamiento', (r) => r.equipment.map((e) => e.name).join(', ')]],
    fields: (r = {}) => [
      { name: 'name', label: 'Nombre', required: true, value: r.name },
      { name: 'type', label: 'Tipo', type: 'select', required: true, numeric: false, options: roomTypes, value: r.type },
      { name: 'capacity', label: 'Capacidad', type: 'number', min: 1, required: true, value: r.capacity },
      { name: 'hourlyRate', label: 'Tarifa por hora', type: 'number', min: 0.01, step: 0.01, required: true, value: r.hourlyRate },
      { name: 'locationId', label: 'Sede', type: 'select', required: true, options: opts('/api/sedes', (o) => o.name), value: r.locationId },
      { name: 'equipmentIds', label: 'Equipamiento (Ctrl para varios)', type: 'multiselect', options: opts('/api/equipamientos', (o) => o.name), value: r.equipment?.map((e) => e.id) },
      { name: 'active', label: 'Activa', type: 'checkbox', value: r.active }] },
  equipamientos: { title: 'Equipamiento', path: '/api/equipamientos',
    columns: [['ID', 'id'], ['Nombre', 'name']],
    fields: (r = {}) => [{ name: 'name', label: 'Nombre', required: true, value: r.name }] },
  servicios: { title: 'Servicios adicionales', path: '/api/servicios-adicionales',
    columns: [['ID', 'id'], ['Nombre', 'name'], ['Precio unitario', (r) => money(r.unitPrice)]],
    fields: (r = {}) => [{ name: 'name', label: 'Nombre', required: true, value: r.name },
      { name: 'unitPrice', label: 'Precio unitario', type: 'number', min: 0.01, step: 0.01, required: true, value: r.unitPrice }] },
  planes: { title: 'Planes de membresía', path: '/api/planes',
    columns: [['ID', 'id'], ['Nombre', 'name'], ['Horas/mes', 'includedHoursPerMonth'], ['Descuento excedentes %', 'overageDiscount'], ['Máx. reservas activas', 'maxActiveBookings']],
    fields: (r = {}) => [{ name: 'name', label: 'Nombre', required: true, value: r.name },
      { name: 'includedHoursPerMonth', label: 'Horas incluidas por mes', type: 'number', min: 0, required: true, value: r.includedHoursPerMonth },
      { name: 'overageDiscount', label: 'Descuento de excedentes (%)', type: 'number', min: 0, max: 100, step: 0.01, required: true, value: r.overageDiscount },
      { name: 'maxActiveBookings', label: 'Máximo de reservas activas', type: 'number', min: 1, required: true, value: r.maxActiveBookings }] }
};

async function renderCatalog(key) {
  const cfg = catalogs[key];
  const rows = await Api.get(cfg.path);
  window.__rows = rows;
  const actions = isAdmin() ? (r, i) => `<button class="btn btn-sm" data-act="edit" data-i="${i}">Editar</button><button class="btn btn-sm btn-danger" data-act="del" data-i="${i}">Eliminar</button>` : null;
  $('#content').innerHTML = `<div class="card"><div class="toolbar"><h2 style="margin:0;flex:1">${cfg.title}</h2>${isAdmin() ? '<button class="btn" id="newBtn">Nuevo</button>' : ''}</div>${table(cfg.columns, rows, actions)}</div>`;
  const reload = () => guard(() => renderCatalog(key));
  if (isAdmin()) {
    $('#newBtn').onclick = () => openForm('Nuevo — ' + cfg.title, cfg.fields(), async (v) => { await Api.post(cfg.path, v); toast('Creado correctamente'); reload(); });
    $('#content').onclick = async (ev) => {
      const b = ev.target.closest('button[data-act]');
      if (!b) return;
      const row = window.__rows[Number(b.dataset.i)];
      if (b.dataset.act === 'edit') openForm('Editar — ' + cfg.title, cfg.fields(row), async (v) => { await Api.put(`${cfg.path}/${row.id}`, v); toast('Actualizado correctamente'); reload(); });
      else if (confirm('¿Eliminar el registro?')) guard(async () => { await Api.delete(`${cfg.path}/${row.id}`); toast('Eliminado'); reload(); });
    };
  }
}

// ------------------------------------------------------------------ members (ADMIN, RECEPTIONIST)
async function renderMembers(filters = {}) {
  const q = new URLSearchParams();
  if (filters.nombre) q.set('nombre', filters.nombre);
  if (filters.estado) q.set('estado', filters.estado);
  const rows = await Api.get('/api/miembros' + (q.toString() ? '?' + q : ''));
  window.__rows = rows;
  $('#content').innerHTML = `<div class="card">
    <div class="toolbar"><h2 style="margin:0;flex:1">Miembros</h2><button class="btn" id="newBtn">Registrar miembro</button></div>
    <form class="toolbar" id="filterForm">
      <label>Nombre <input name="nombre" value="${esc(filters.nombre || '')}"></label>
      <label>Estado <select name="estado"><option value="">Todos</option><option ${filters.estado === 'ACTIVE' ? 'selected' : ''}>ACTIVE</option><option ${filters.estado === 'SUSPENDED' ? 'selected' : ''}>SUSPENDED</option></select></label>
      <button class="btn" type="submit">Filtrar</button></form>
    ${table([['ID', 'id'], ['Documento', 'documentNumber'], ['Nombre', 'fullName'], ['Email', 'email'], ['Plan', 'planName'], ['Usuario', (r) => r.username || '—'], ['Estado', (r) => badge(r.status), 'raw']], rows,
      (r, i) => `<button class="btn btn-sm" data-act="edit" data-i="${i}">Editar</button>
        <button class="btn btn-sm btn-ghost" data-act="usage" data-i="${i}">Consumo</button>
        ${r.status === 'ACTIVE' ? `<button class="btn btn-sm btn-ghost" data-act="suspend" data-i="${i}">Suspender</button>` : `<button class="btn btn-sm btn-ghost" data-act="activate" data-i="${i}">Reactivar</button>`}
        <button class="btn btn-sm btn-danger" data-act="del" data-i="${i}">Eliminar</button>`)}</div>`;
  const reload = () => guard(() => renderMembers(filters));
  $('#filterForm').onsubmit = (ev) => { ev.preventDefault(); const f = new FormData(ev.target); guard(() => renderMembers({ nombre: f.get('nombre'), estado: f.get('estado') })); };
  const planOptions = opts('/api/planes', (p) => `${p.name} (${p.includedHoursPerMonth} h)`);
  $('#newBtn').onclick = () => openForm('Registrar miembro', [
    { name: 'documentNumber', label: 'Documento', required: true }, { name: 'fullName', label: 'Nombre completo', required: true },
    { name: 'email', label: 'Email', type: 'email', required: true }, { name: 'planId', label: 'Plan', type: 'select', required: true, options: planOptions },
    { name: 'username', label: 'Usuario', required: true }, { name: 'password', label: 'Contraseña (mín. 6)', type: 'password', required: true }],
    async (v) => { await Api.post('/api/miembros', v); toast('Miembro registrado'); reload(); });
  $('#content').onclick = async (ev) => {
    const b = ev.target.closest('button[data-act]');
    if (!b) return;
    const m = window.__rows[Number(b.dataset.i)];
    const act = b.dataset.act;
    if (act === 'edit') openForm('Editar miembro', [
      { name: 'fullName', label: 'Nombre completo', required: true, value: m.fullName }, { name: 'email', label: 'Email', type: 'email', required: true, value: m.email },
      { name: 'planId', label: 'Plan', type: 'select', required: true, options: planOptions, value: m.planId }],
      async (v) => { await Api.put('/api/miembros/' + m.id, v); toast('Miembro actualizado'); reload(); });
    else if (act === 'usage') guard(() => showConsumption(m.id));
    else if (act === 'suspend') guard(async () => { await Api.patch(`/api/miembros/${m.id}/suspender`); toast('Miembro suspendido'); reload(); });
    else if (act === 'activate') guard(async () => { await Api.patch(`/api/miembros/${m.id}/activar`); toast('Miembro reactivado'); reload(); });
    else if (act === 'del' && confirm('¿Eliminar el miembro?')) guard(async () => { await Api.delete('/api/miembros/' + m.id); toast('Miembro eliminado'); reload(); });
  };
}

// ------------------------------------------------------------------ consumption
async function showConsumption(memberId) {
  const month = new Date().toISOString().slice(0, 7);
  openForm('Consumo mensual', [{ name: 'mes', label: 'Mes', type: 'month', required: true, value: month }], async (v) => {
    const c = await Api.get(`/api/miembros/${memberId}/consumo?mes=${v.mes}`);
    toast(`${c.month}: incluidas ${c.includedHours} h · usadas ${c.usedHours} h · restantes ${c.remainingHours} h · excedentes ${c.overageHours} h`);
  });
}

async function renderMyConsumption(month) {
  month = month || new Date().toISOString().slice(0, 7);
  if (!user.miembroId) { $('#content').innerHTML = '<div class="card"><p class="empty">Tu usuario no está asociado a un miembro.</p></div>'; return; }
  const c = await Api.get(`/api/miembros/${user.miembroId}/consumo?mes=${month}`);
  $('#content').innerHTML = `<div class="card"><div class="toolbar"><h2 style="margin:0;flex:1">Mi consumo</h2>
    <form class="toolbar" id="monthForm"><label>Mes <input type="month" name="mes" value="${month}" required></label><button class="btn" type="submit">Ver</button></form></div>
    <div class="kpis"><div class="kpi">Incluidas<strong>${c.includedHours} h</strong></div><div class="kpi">Usadas<strong>${c.usedHours} h</strong></div>
    <div class="kpi">Restantes<strong>${c.remainingHours} h</strong></div><div class="kpi">Excedentes<strong>${c.overageHours} h</strong></div></div></div>`;
  $('#monthForm').onsubmit = (ev) => { ev.preventDefault(); guard(() => renderMyConsumption(new FormData(ev.target).get('mes'))); };
}

// ------------------------------------------------------------------ availability
async function renderAvailability(prev = {}, results = null) {
  const locations = await Api.get('/api/sedes');
  const equipment = await Api.get('/api/equipamientos');
  $('#content').innerHTML = `<div class="card"><h2 style="margin-top:0">Disponibilidad de salas</h2>
    <form class="toolbar" id="availForm">
      <label>Sede <select name="sedeId" required>${locations.map((l) => `<option value="${l.id}" ${String(prev.sedeId) === String(l.id) ? 'selected' : ''}>${esc(l.name)}</option>`).join('')}</select></label>
      <label>Fecha <input type="date" name="fecha" required value="${prev.fecha || ''}"></label>
      <label>Desde <input type="time" name="horaInicio" required value="${prev.horaInicio || ''}"></label>
      <label>Hasta <input type="time" name="horaFin" required value="${prev.horaFin || ''}"></label>
      <label>Capacidad mínima <input type="number" min="1" name="capacidadMinima" value="${prev.capacidadMinima || ''}"></label>
      <label>Equipamiento <select name="equipamientoIds" multiple size="3">${equipment.map((e) => `<option value="${e.id}">${esc(e.name)}</option>`).join('')}</select></label>
      <button class="btn" type="submit">Buscar</button></form>
    <div id="availResults">${results === null ? '' : table([['Sala', 'name'], ['Tipo', 'type'], ['Capacidad', 'capacity'], ['Tarifa/h', (r) => money(r.hourlyRate)], ['Equipamiento', (r) => r.equipment.map((e) => e.name).join(', ')]], results,
      (r, i) => `<button class="btn btn-sm" data-i="${i}">Reservar</button>`)}</div></div>`;
  $('#availForm').onsubmit = (ev) => {
    ev.preventDefault();
    const f = new FormData(ev.target);
    const q = new URLSearchParams();
    ['sedeId', 'fecha', 'horaInicio', 'horaFin', 'capacidadMinima'].forEach((k) => { if (f.get(k)) q.set(k, f.get(k)); });
    f.getAll('equipamientoIds').forEach((id) => q.append('equipamientoIds', id));
    const state = Object.fromEntries(['sedeId', 'fecha', 'horaInicio', 'horaFin', 'capacidadMinima'].map((k) => [k, f.get(k)]));
    guard(async () => renderAvailability(state, await Api.get('/api/disponibilidad?' + q)));
  };
  window.__avail = { results, prev };
  $('#availResults').onclick = (ev) => {
    const b = ev.target.closest('button[data-i]');
    if (!b) return;
    const room = window.__avail.results[Number(b.dataset.i)];
    openBookingForm({ roomId: room.id, fecha: prev.fecha, inicio: prev.horaInicio, fin: prev.horaFin });
  };
}

// ------------------------------------------------------------------ bookings
async function renderBookings(filters = {}) {
  const q = new URLSearchParams();
  ['miembroId', 'salaId', 'fecha', 'estado'].forEach((k) => { if (filters[k]) q.set(k, filters[k]); });
  const rows = await Api.get('/api/reservas' + (q.toString() ? '?' + q : ''));
  window.__rows = rows;
  const rooms = await Api.get('/api/salas');
  const members = isStaff() ? await Api.get('/api/miembros') : [];
  const sel = (name, list, label) => `<label>${label}<select name="${name}"><option value="">Todos</option>${list.map((o) => `<option value="${o.id}" ${String(filters[name]) === String(o.id) ? 'selected' : ''}>${esc(o.name || o.fullName)}</option>`).join('')}</select></label>`;
  $('#content').innerHTML = `<div class="card"><div class="toolbar"><h2 style="margin:0;flex:1">Reservas</h2><button class="btn" id="newBtn">Nueva reserva</button></div>
    <form class="toolbar" id="filterForm">${isStaff() ? sel('miembroId', members, 'Miembro') : ''}${sel('salaId', rooms, 'Sala')}
      <label>Fecha <input type="date" name="fecha" value="${filters.fecha || ''}"></label>
      <label>Estado <select name="estado"><option value="">Todos</option>${['PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'].map((s) => `<option ${filters.estado === s ? 'selected' : ''}>${s}</option>`).join('')}</select></label>
      <button class="btn" type="submit">Filtrar</button></form>
    ${table([['ID', 'id'], ['Miembro', 'memberName'], ['Sala', 'roomName'], ['Inicio', (r) => fmtDate(r.startTime)], ['Fin', (r) => fmtDate(r.endTime)], ['Asist.', 'attendees'], ['Estado', (r) => badge(r.status), 'raw'],
      ['Servicios', (r) => r.items.map((i) => `${esc(i.serviceName)} x${i.quantity}`).join('<br>') || '—', 'raw'], ['Sala', (r) => money(r.roomCost)], ['Servicios $', (r) => money(r.servicesCost)], ['Total', (r) => money(r.totalCost)], ['Cargo canc.', (r) => money(r.cancellationFee)]], rows,
      (r, i) => {
        const pending = r.status === 'PENDING';
        return (pending ? `<button class="btn btn-sm btn-ghost" data-act="addsvc" data-i="${i}">+ Servicio</button>` : '')
          + (pending && r.items.length ? `<button class="btn btn-sm btn-ghost" data-act="delsvc" data-i="${i}">− Servicio</button>` : '')
          + (isStaff() && pending ? `<button class="btn btn-sm" data-act="confirm" data-i="${i}">Confirmar</button>` : '')
          + (isStaff() && r.status === 'CONFIRMED' ? `<button class="btn btn-sm" data-act="complete" data-i="${i}">Completar</button>` : '')
          + ((pending || r.status === 'CONFIRMED') ? `<button class="btn btn-sm btn-danger" data-act="cancel" data-i="${i}">Cancelar</button>` : '');
      })}</div>`;
  const reload = () => guard(() => renderBookings(filters));
  $('#filterForm').onsubmit = (ev) => { ev.preventDefault(); const f = Object.fromEntries(new FormData(ev.target)); guard(() => renderBookings(f)); };
  $('#newBtn').onclick = () => openBookingForm({});
  $('#content').onclick = (ev) => {
    const b = ev.target.closest('button[data-act]');
    if (!b) return;
    const bk = window.__rows[Number(b.dataset.i)];
    const act = b.dataset.act;
    if (act === 'confirm') guard(async () => { await Api.post(`/api/reservas/${bk.id}/confirmar`); toast('Reserva confirmada'); reload(); });
    else if (act === 'complete') guard(async () => { await Api.post(`/api/reservas/${bk.id}/completar`); toast('Reserva completada'); reload(); });
    else if (act === 'cancel' && confirm('¿Cancelar la reserva?')) guard(async () => {
      const r = await Api.post(`/api/reservas/${bk.id}/cancelar`);
      toast(r.cancellationFee > 0 ? 'Reserva cancelada. Cargo: ' + money(r.cancellationFee) : 'Reserva cancelada sin cargo'); reload();
    });
    else if (act === 'addsvc') openForm('Agregar servicio', [
      { name: 'serviceId', label: 'Servicio', type: 'select', required: true, options: opts('/api/servicios-adicionales', (s) => `${s.name} (${money(s.unitPrice)})`) },
      { name: 'quantity', label: 'Cantidad', type: 'number', min: 1, required: true, value: 1 }],
      async (v) => { await Api.post(`/api/reservas/${bk.id}/servicios`, v); toast('Servicio agregado'); reload(); });
    else if (act === 'delsvc') openForm('Quitar servicio', [
      { name: 'serviceId', label: 'Servicio', type: 'select', required: true, options: bk.items.map((i) => ({ value: i.serviceId, label: i.serviceName })) }],
      async (v) => { await Api.delete(`/api/reservas/${bk.id}/servicios/${v.serviceId}`); toast('Servicio quitado'); reload(); });
  };
}

async function openBookingForm(pre) {
  const fields = [];
  if (isStaff()) fields.push({ name: 'memberId', label: 'Miembro', type: 'select', required: true, options: opts('/api/miembros?estado=ACTIVE', (m) => `${m.fullName} (${m.planName})`) });
  fields.push(
    { name: 'roomId', label: 'Sala', type: 'select', required: true, options: opts('/api/salas', (r) => `${r.name} — ${r.locationName} (cap. ${r.capacity})`), value: pre.roomId },
    { name: 'fecha', label: 'Fecha', type: 'date', required: true, value: pre.fecha },
    { name: 'inicio', label: 'Hora de inicio', type: 'time', step: 1800, required: true, value: pre.inicio },
    { name: 'fin', label: 'Hora de fin', type: 'time', step: 1800, required: true, value: pre.fin },
    { name: 'attendees', label: 'Asistentes', type: 'number', min: 1, required: true },
    { name: 'services', label: 'Servicios adicionales (cantidad)', type: 'services' });
  openForm('Nueva reserva', fields, async (v) => {
    const body = { memberId: v.memberId, roomId: v.roomId, startTime: `${v.fecha}T${v.inicio}:00`, endTime: `${v.fecha}T${v.fin}:00`, attendees: v.attendees, services: v.services };
    const r = await Api.post('/api/reservas', body);
    toast('Reserva creada. Costo total: ' + money(r.totalCost));
    show('reservas');
  });
}

// ------------------------------------------------------------------ navigation
function menu() {
  const m = [];
  ['sedes', 'salas', 'equipamientos', 'servicios', 'planes'].forEach((k) => m.push([k, catalogs[k].title]));
  m.push(['disponibilidad', 'Disponibilidad'], ['reservas', 'Reservas']);
  if (isStaff()) m.push(['miembros', 'Miembros']);
  if (user.rol === 'MEMBER') m.push(['consumo', 'Mi consumo']);
  return m;
}

function show(view) {
  currentView = view;
  document.querySelectorAll('#nav button').forEach((b) => b.classList.toggle('active', b.dataset.view === view));
  $('#content').onclick = null;
  guard(async () => {
    if (catalogs[view]) return renderCatalog(view);
    if (view === 'miembros') return renderMembers();
    if (view === 'disponibilidad') return renderAvailability();
    if (view === 'reservas') return renderBookings();
    if (view === 'consumo') return renderMyConsumption();
  });
}

function showApp() {
  $('#loginView').hidden = true;
  $('#appView').hidden = false;
  $('#userBox').hidden = false;
  $('#userInfo').textContent = `${user.usuario} · ${user.rol}`;
  const nav = $('#nav');
  nav.innerHTML = menu().map(([k, t]) => `<button data-view="${k}">${esc(t)}</button>`).join('');
  nav.onclick = (ev) => { const b = ev.target.closest('button'); if (b) show(b.dataset.view); };
  show(isStaff() || user.rol === 'MEMBER' ? 'reservas' : 'sedes');
}

function showLogin(message) {
  Api.setToken(null);
  user = null;
  $('#appView').hidden = true;
  $('#userBox').hidden = true;
  $('#loginView').hidden = false;
  if (message) toast(message, true);
}

$('#loginForm').onsubmit = async (ev) => {
  ev.preventDefault();
  const f = new FormData(ev.target);
  try {
    const r = await Api.post('/auth/login', { username: f.get('username'), password: f.get('password') });
    Api.setToken(r.token);
    user = await Api.get('/auth/perfil');
    ev.target.reset();
    showApp();
  } catch (e) { toast(e.message, true); }
};
$('#logoutBtn').onclick = () => showLogin();
Api.onUnauthorized = () => showLogin('La sesión venció. Inicia sesión de nuevo.');

(async () => {
  if (Api.token) {
    try { user = await Api.get('/auth/perfil'); showApp(); } catch (e) { showLogin(); }
  }
})();
