(function (root) {
  'use strict';
  const money = value => 'S/ ' + Number(value || 0).toLocaleString('es-PE', {minimumFractionDigits: 2, maximumFractionDigits: 2});
  const number = value => Number(value || 0).toLocaleString('es-PE');
  const active = row => row.activo === true || Number(row.activo) === 1;
  const normalize = value => String(value || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  const iso = day => `${day.getFullYear()}-${String(day.getMonth()+1).padStart(2,'0')}-${String(day.getDate()).padStart(2,'0')}`;
  function dateRange(period, today = new Date()) {
    const end = new Date(today.getFullYear(), today.getMonth(), today.getDate());
    const start = new Date(end);
    if (period === 'semana') start.setDate(start.getDate()-6);
    else {
      const targetMonth = start.getMonth() - (period === 'anio' ? 12 : 1);
      const originalDay = start.getDate(); start.setDate(1); start.setMonth(targetMonth);
      const lastDay = new Date(start.getFullYear(), start.getMonth()+1, 0).getDate();
      start.setDate(Math.min(originalDay, lastDay)); start.setDate(start.getDate()+1);
    }
    const days = [];
    for (const day = new Date(start); day <= end; day.setDate(day.getDate()+1)) days.push(iso(day));
    return days;
  }
  function demoReport(period, today = new Date()) {
    const days = dateRange(period, today);
    const states = {PENDIENTE:0, CONFIRMADO:0, ENVIADO:0, ENTREGADO:0, CANCELADO:0};
    let sales = 0, revenue = 0;
    const ventasPorDia = days.map((day, i) => {
      const confirmed = 2 + i % 3;
      const total = confirmed * (24 + (i % 7) * 5);
      states.PENDIENTE += i % 2; states.CANCELADO += i % 5 === 0 ? 1 : 0;
      states.CONFIRMADO += 1; states.ENVIADO += 1; states.ENTREGADO += confirmed - 2;
      sales += confirmed; revenue += total;
      return {label:day, valor:total};
    });
    return {origen:'demo', desde:days[0], hasta:days[days.length-1],
      stats:{librerias:12, libreriasActivas:10, clientes:148, ventas:sales, ingresos:revenue, pedidos:Object.values(states).reduce((a,b)=>a+b,0)},
      ventasPorDia, pedidosPorEstado:Object.entries(states).map(([label,valor])=>({label,valor})),
      libreriasPorPlan:[{label:'BASICO',valor:6},{label:'PLUS',valor:4},{label:'MAX',valor:2}]};
  }
  function filterLibraries(rows, query, state, plan) {
    const search = normalize(query).trim();
    return rows.filter(row => normalize(`${row.nombre} ${row.slug}`).includes(search)
      && (state === 'todos' || active(row) === (state === 'activas'))
      && (plan === 'todos' || row.plan === plan));
  }
  const api = {demoReport, dateRange, filterLibraries, active};
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  if (!root.document) return;
  const document = root.document;
  const $ = id => document.getElementById(id);
  function element(tag, text, className) {
    const node = document.createElement(tag);
    if (text !== undefined) node.textContent = text;
    if (className) node.className = className;
    return node;
  }
  async function request(url, options) {
    const response = await root.fetch(url, {cache:'no-store', ...options});
    if (response.status === 401) throw new Error('Tu sesión venció. Inicia sesión nuevamente.');
    if (response.status === 403) throw new Error('Acceso denegado. Revisa tu sesión de SuperAdmin o actualiza la página.');
    const data = await response.json();
    if (!response.ok || !data.ok) throw new Error(data.mensaje || 'No se pudieron cargar los datos.');
    return data;
  }
  function notice(id, text, type = '') { $(id).textContent=text; $(id).className='pl-notice '+type; }
  function valuesTable(container, rows, isMoney) {
    const details=element('details',undefined,'pl-chart-table');
    details.append(element('summary','Ver valores de la gráfica'));
    const table=element('table'), head=element('thead'), hr=element('tr'), body=element('tbody');
    hr.append(element('th','Categoría / fecha'),element('th',isMoney?'Importe':'Cantidad'));head.append(hr);
    rows.forEach(row=>{const tr=element('tr');tr.append(element('td',row.label),element('td',isMoney?money(row.valor):number(row.valor)));body.append(tr);});
    table.append(head,body);details.append(table);container.append(details);
  }
  function bars(id, rows) {
    const container=$(id);container.replaceChildren();
    if (!rows.length || rows.every(row=>Number(row.valor)===0)) {container.append(element('p','Sin datos para esta gráfica.'));return;}
    const max=Math.max(...rows.map(row=>Number(row.valor))), chart=element('div',undefined,'pl-bars');
    rows.forEach(row=>{
      const block=element('div'), header=element('div',undefined,'pl-bar-header');
      header.append(element('span',row.label),element('strong',number(row.valor)));
      const track=element('div',undefined,'pl-bar-track'), fill=element('div',undefined,'pl-bar-fill');
      fill.style.width=(Number(row.valor)/max*100)+'%';track.setAttribute('aria-hidden','true');track.append(fill);block.append(header,track);chart.append(block);
    });container.append(chart);valuesTable(container,rows,false);
  }
  function lineChart(rows, desde, hasta) {
    const container=$('chart-ventas');container.replaceChildren();
    const byDay=new Map(rows.map(row=>[String(row.label).slice(0,10),Number(row.valor)]));
    const filled=[];
    const end=new Date(hasta+'T12:00:00');
    for(const d=new Date(desde+'T12:00:00');d<=end;d.setDate(d.getDate()+1)) filled.push({label:iso(d),valor:byDay.get(iso(d))||0});
    if (!filled.length || filled.every(row=>row.valor===0)) {container.append(element('p','Aún no hay ventas con comprobante en este período.'));return;}
    const ns='http://www.w3.org/2000/svg';
    function svgElement(tag, attributes, text) {const node=document.createElementNS(ns,tag);Object.entries(attributes).forEach(([k,v])=>node.setAttribute(k,v));if(text)node.textContent=text;return node;}
    const svg=svgElement('svg',{viewBox:'0 0 900 260',role:'img','aria-label':'Ventas diarias en soles. Los valores completos están debajo.'});
    const max=Math.max(...filled.map(row=>row.valor))*1.1;
    for(let i=0;i<5;i++) {
      const y=220-i*45;svg.append(svgElement('line',{x1:100,x2:875,y1:y,y2:y,class:'grid'}));
      svg.append(svgElement('text',{x:90,y:y+4,'text-anchor':'end'},money(max*i/4)));
    }
    const points=filled.map((row,i)=>[100+i/Math.max(1,filled.length-1)*775,220-row.valor/max*180]);
    svg.append(svgElement('polyline',{points:points.map(point=>point.join(',')).join(' '),class:'plot'}));
    if(filled.length<=31) points.forEach((point,i)=>{const dot=svgElement('circle',{cx:point[0],cy:point[1],r:3});dot.append(svgElement('title',{},`${filled[i].label}: ${money(filled[i].valor)}`));svg.append(dot);});
    [...new Set([0,Math.floor((filled.length-1)/2),filled.length-1])].forEach(i=>svg.append(svgElement('text',{x:points[i][0],y:246,'text-anchor':i===0?'start':i===filled.length-1?'end':'middle'},filled[i].label)));
    container.append(svg);valuesTable(container,filled,true);
  }
  async function initReports() {
    let revision=0;
    async function load() {
      const current=++revision, period=$('periodo').value, demo=$('origen').value==='demo';
      $('reporte-contenido').hidden=true;notice('reporte-aviso','Cargando reporte…');
      try {
        const data=demo?demoReport(period):await request('PlataformaServlet?accion=reporte&periodo='+encodeURIComponent(period));
        if(current!==revision)return;
        const s=data.stats;
        $('stat-librerias').textContent=number(s.librerias);$('stat-activas').textContent=number(s.libreriasActivas)+' activas';
        $('stat-clientes').textContent=number(s.clientes);$('stat-pedidos').textContent=number(s.pedidos);
        $('stat-ventas').textContent=number(s.ventas)+' con comprobante, sin cancelados';$('stat-ingresos').textContent=money(s.ingresos);
        lineChart(data.ventasPorDia,data.desde,data.hasta);bars('chart-estados',data.pedidosPorEstado);bars('chart-planes',data.libreriasPorPlan);
        notice('reporte-aviso',demo?'DEMOSTRACIÓN · Datos ficticios para clase. No modifican la base de datos. Período: '+data.desde+' al '+data.hasta:
          'DATOS REALES · Todas las librerías registradas. Período: '+data.desde+' al '+data.hasta,demo?'demo':'');
        $('reporte-contenido').hidden=false;
      } catch(error) {if(current===revision)notice('reporte-aviso',error.message,'error');}
    }
    $('periodo').addEventListener('change',load);$('origen').addEventListener('change',load);$('actualizar').addEventListener('click',load);load();
  }
  function initLibraries() {
    let rows=[],token='',selected=null,busy=false,revision=0;
    const dialog=$('estado-dialog');
    function render() {
      const filtered=filterLibraries(rows,$('buscar').value,$('estado').value,$('plan').value), tbody=$('librerias-body');
      tbody.replaceChildren();$('cantidad').textContent=filtered.length+' de '+rows.length;
      if(!filtered.length) {const tr=element('tr'),td=element('td','No hay librerías que coincidan con los filtros.');td.colSpan=5;tr.append(td);tbody.append(tr);}
      filtered.forEach(row=>{
        const tr=element('tr'), name=element('td'), state=element('td'), plan=element('td'), actions=element('td'), group=element('div',undefined,'pl-actions');
        name.append(element('strong',row.nombre),element('small','/'+row.slug+'/ · Serie '+row.serie));
        plan.append(element('span',row.plan,'pl-badge'),element('small','Suscripción: '+row.suscripcion));
        state.append(element('span',active(row)?'Activa':'Desactivada','pl-badge '+(active(row)?'active':'inactive')));
        if(row.cierreProgramado)state.append(element('small','Cierre: '+String(row.cierreProgramado).slice(0,10)));
        if(active(row)) {const link=element('a','Ver tienda','pl-button secondary');link.href=encodeURIComponent(row.slug)+'/';group.append(link);}
        const button=element('button',active(row)?'Desactivar':'Reactivar','pl-button '+(active(row)?'danger':''));button.type='button';button.disabled=busy;
        button.addEventListener('click',()=>open(row));group.append(button);actions.append(group);
        tr.append(name,plan,state,element('td',String(row.fechaCreacion||'').slice(0,10)),actions);tbody.append(tr);
      });
    }
    async function load(message) {
      const current=++revision;notice('librerias-aviso','Cargando librerías…');$('actualizar').disabled=true;
      try {
        const data=await request('PlataformaServlet?accion=librerias');if(current!==revision)return;
        rows=data.librerias;token=data.csrf;render();
        notice('librerias-aviso',message||rows.length+' librerías registradas · '+rows.filter(active).length+' activas.');
      } catch(error) {if(current===revision){rows=[];token='';render();notice('librerias-aviso',error.message,'error');}}
      finally {if(current===revision)$('actualizar').disabled=false;}
    }
    function open(row) {
      if(busy)return;selected=row;const isActive=active(row);
      $('dialog-title').textContent=(isActive?'Desactivar':'Reactivar')+' librería';$('dialog-nombre').textContent=row.nombre;
      $('dialog-explicacion').textContent=isActive?'La tienda dejará de estar disponible. Se conservarán productos, cuentas, pedidos y comprobantes. Se cancelará su cierre programado y se revocarán permisos de soporte.':
        'La tienda volverá a estar disponible. Su plan y vencimiento no se renovarán; los permisos de soporte revocados no se restaurarán.';
      $('confirmar-nombre').value='';$('dialog-error').textContent='';$('confirmar').textContent=isActive?'Desactivar':'Reactivar';$('confirmar').className='pl-button '+(isActive?'danger':'');$('confirmar').disabled=true;
      dialog.showModal();$('confirmar-nombre').focus();
    }
    $('confirmar-nombre').addEventListener('input',()=>{$('confirmar').disabled=busy||!selected||$('confirmar-nombre').value!==selected.nombre;});
    $('cancelar').addEventListener('click',()=>{if(!busy)dialog.close();});dialog.addEventListener('cancel',event=>{if(busy)event.preventDefault();});
    $('estado-form').addEventListener('submit',async event=>{
      event.preventDefault();if(busy||!selected||$('confirmar-nombre').value!==selected.nombre)return;
      busy=true;$('confirmar').disabled=true;$('cancelar').disabled=true;$('dialog-error').textContent='Guardando…';
      try {
        const body=new URLSearchParams({accion:active(selected)?'desactivar':'reactivar',id:selected.id,nombre:$('confirmar-nombre').value});
        const data=await request('PlataformaServlet',{method:'POST',headers:{'X-CSRF-Token':token,'Content-Type':'application/x-www-form-urlencoded;charset=UTF-8'},body});
        dialog.close();busy=false;await load(data.mensaje);
      } catch(error) {$('dialog-error').textContent=error.message;}
      finally {busy=false;$('cancelar').disabled=false;$('confirmar').disabled=!selected||$('confirmar-nombre').value!==selected.nombre;}
    });
    ['buscar','estado','plan'].forEach(id=>$(id).addEventListener(id==='buscar'?'input':'change',render));$('actualizar').addEventListener('click',()=>load());
    const created=new URLSearchParams(root.location.search).get('creada');
    load(created?'Librería '+created+' creada. Ya puedes verla en la lista.':undefined);
  }
  const main=document.querySelector('[data-page]');
  if(main?.dataset.page==='reportes')initReports();
  if(main?.dataset.page==='librerias')initLibraries();
})(typeof window !== 'undefined' ? window : globalThis);
