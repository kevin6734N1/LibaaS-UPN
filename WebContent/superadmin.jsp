<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%
    String rol = (String) session.getAttribute("rol");
    if (session.getAttribute("adminId") == null || !"SUPERADMIN".equalsIgnoreCase(rol)) {
        response.sendRedirect("login.jsp");
        return;
    }
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>SuperAdmin Global | LibaaS Platform</title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; margin-right: 8px; }
    .stat-card-global {
      background: white;
      border-radius: 12px;
      padding: 24px;
      box-shadow: 0 2px 8px rgba(0,0,0,0.08);
      border-top: 4px solid #1259c3;
    }
    .stat-card-global .num {
      font-size: 2.2rem;
      font-weight: 900;
      color: #1259c3;
      margin: 10px 0;
    }
    .badge-vip {
      background: #f59e0b;
      color: white;
      font-size: 0.72rem;
      font-weight: 800;
      padding: 3px 8px;
      border-radius: 6px;
      display: inline-block;
    }
    .badge-vigente {
      background: #10b981;
      color: white;
      font-size: 0.72rem;
      font-weight: 700;
      padding: 3px 8px;
      border-radius: 6px;
    }
    .badge-expirado {
      background: #94a3b8;
      color: white;
      font-size: 0.72rem;
      font-weight: 700;
      padding: 3px 8px;
      border-radius: 6px;
    }
    .btn-action {
      padding: 8px 16px;
      border-radius: 6px;
      font-weight: 700;
      font-size: 0.88rem;
      cursor: pointer;
      border: none;
      text-decoration: none;
      display: inline-block;
    }
    .btn-primary { background: #1259c3; color: white; }
    .btn-primary:hover { background: #0c4396; }
    .btn-outline { background: white; border: 1.5px solid #cbd5e1; color: #334155; }
    .btn-outline:hover { background: #f8fafc; }
    .privacy-box {
      background: #f0f7ff;
      border: 1px solid #bae6fd;
      border-left: 5px solid #0284c7;
      padding: 16px 20px;
      border-radius: 8px;
      margin-bottom: 24px;
      font-size: 0.9rem;
      color: #0369a1;
      line-height: 1.5;
    }
  </style>
  <link rel="stylesheet" href="css/admin.css">
</head>
<body>

<div class="admin-layout">

  <!-- SIDEBAR SUPERADMIN -->
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>

  <!-- MAIN -->
  <main class="admin-main">

    <!-- TOPBAR -->
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:24px;">
      <div>
        <h2 style="font-family:'Nunito',sans-serif; font-weight:900; font-size:1.4rem; margin:0;">
          Consola Global de Plataforma
        </h2>
        <span style="font-size:0.85rem; color:#64748b;">
          Resumen de ventas y autorizaciones temporales de soporte técnico.
        </span>
      </div>
      <div style="display:flex; align-items:center; gap:12px;">
        <a href="superadmin-reportes.jsp" class="btn-action btn-outline">Ver gráficas globales</a>
        <a href="PlataformaServlet?accion=pdf&periodo=mes" target="_blank" rel="noopener" class="btn-action btn-primary">
          &#128196; Descargar Reporte Global PDF
        </a>
        <span style="background:#7c3aed; color:white; padding:4px 10px; border-radius:20px; font-size:0.75rem; font-weight:700;">
          SUPERADMIN
        </span>
      </div>
    </div>

    <!-- CLAUSULA DE AISLAMIENTO Y PRIVACIDAD -->
    <div class="privacy-box">
      <strong>&#128274; Aislamiento Multi-Tenant y Privacidad Estricta:</strong>
      Los reportes muestran cifras agregadas sin exponer pedidos individuales ni datos personales de compradores. El panel Librerías permite gestionar el registro y estado de las tiendas.
      Cualquier acceso técnico a la operación interna de una tienda requiere un <strong>permiso de soporte técnico activo</strong> otorgado explícitamente por el administrador de dicha tienda (duración 1 hora) y queda registrado en la bitácora de auditoría.
    </div>

    <!-- METRICAS AGREGADAS GLOBALES -->
    <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(260px, 1fr)); gap:20px; margin-bottom:28px;">
      <div class="stat-card-global">
        <span style="font-size:0.85rem; font-weight:700; color:#64748b; text-transform:uppercase;">Ingresos Totales por Ventas</span>
        <div class="num" id="txt-ingresos-globales">S/ 0.00</div>
        <span style="font-size:0.8rem; color:#64748b;">Ventas confirmadas con comprobante emitido</span>
      </div>

      <div class="stat-card-global" style="border-top-color:#10b981;">
        <span style="font-size:0.85rem; font-weight:700; color:#64748b; text-transform:uppercase;">Total Ventas Confirmadas</span>
        <div class="num" style="color:#10b981;" id="txt-ventas-globales">0</div>
        <span style="font-size:0.8rem; color:#64748b;">Pedidos completados exitosamente en la plataforma</span>
      </div>

      <div class="stat-card-global" style="border-top-color:#8b5cf6;">
        <span style="font-size:0.85rem; font-weight:700; color:#64748b; text-transform:uppercase;">Cuentas de Clientes Activas</span>
        <div class="num" style="color:#8b5cf6;" id="txt-cuentas-clientes">0</div>
        <span style="font-size:0.8rem; color:#64748b;">Cuentas activas en todas las tiendas registradas</span>
      </div>
    </div>

    <!-- SOLICITUDES Y PERMISOS DE SOPORTE TECNICO -->
    <div style="background:white; border-radius:12px; padding:24px; box-shadow:0 1px 3px rgba(0,0,0,0.06);">
      <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:16px;">
        <div>
          <h3 style="margin:0; font-size:1.15rem; font-family:'Nunito',sans-serif; font-weight:800;">
            Autorizaciones de Soporte Técnico
          </h3>
          <span style="font-size:0.85rem; color:#64748b;">
            Tiendas que han otorgado acceso temporal (1 hora). Las tiendas con Plan Max llevan prioridad VIP.
          </span>
        </div>
        <button class="btn-action btn-outline" onclick="cargarSolicitudesSoporte()">&#8635; Actualizar lista</button>
      </div>

      <div class="admin-table-wrap">
        <table>
          <thead>
            <tr>
              <th>Tienda</th>
              <th>Prioridad</th>
              <th>Alcance</th>
              <th>Motivo / Ticket</th>
              <th>Tiempo Restante</th>
              <th>Estado</th>
            </tr>
          </thead>
          <tbody id="tabla-solicitudes">
            <tr><td colspan="6" style="text-align:center; padding:20px; color:#94a3b8;">Cargando autorizaciones...</td></tr>
          </tbody>
        </table>
      </div>
    </div>

  </main>
</div>

<script>
  function escHTML(value) { const node=document.createElement('span'); node.textContent=value || ''; return node.innerHTML; }
  async function cargarMetricasGlobales() {
    try {
      const res = await fetch('PlataformaServlet?accion=reporte&periodo=mes', {cache:'no-store'});
      const data = await res.json();
      if (data.ok) {
        document.getElementById('txt-ingresos-globales').innerText = 'S/ ' + Number(data.stats.ingresos || 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
        document.getElementById('txt-ventas-globales').innerText = Number(data.stats.ventas || 0).toLocaleString();
        document.getElementById('txt-cuentas-clientes').innerText = Number(data.stats.clientes || 0).toLocaleString();
      } else {
        ['txt-ingresos-globales','txt-ventas-globales','txt-cuentas-clientes'].forEach(id => document.getElementById(id).innerText='No disponible');
      }
    } catch (e) {
      ['txt-ingresos-globales','txt-ventas-globales','txt-cuentas-clientes'].forEach(id => document.getElementById(id).innerText='No disponible');
      console.error('Error cargando métricas globales', e);
    }
  }

  async function cargarSolicitudesSoporte() {
    try {
      const res = await fetch('SoporteServlet?accion=listarSolicitudes');
      const data = await res.json();
      const tbody = document.getElementById('tabla-solicitudes');
      tbody.innerHTML = '';

      if (!Array.isArray(data) || data.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding:30px; color:#94a3b8;">No hay autorizaciones de soporte vigentes en este momento.</td></tr>';
        return;
      }

      data.forEach(s => {
        const tr = document.createElement('tr');
        const vipTag = s.esPrioridadVIP ? '<span class="badge-vip">&#9733; PRIORIDAD VIP (MAX)</span>' : '<span style="color:#64748b; font-size:0.8rem;">Estándar</span>';
        const estadoTag = s.tienePermisoActivo ? '<span class="badge-vigente">ACTIVO (' + s.minutosRestantes + ' min)</span>' : '<span class="badge-expirado">EXPIRADO / REVOCADO</span>';

        tr.innerHTML = `
          <td><strong>\${escHTML(s.nombre)}</strong><br><small style="color:#64748b;">Slug: \${escHTML(s.slug)}</small></td>
          <td>\${vipTag}</td>
          <td><code>\${escHTML(s.alcance)}</code></td>
          <td>\${escHTML(s.motivo || 'Asistencia técnica general')}</td>
          <td>\${s.minutosRestantes} minutos</td>
          <td>\${estadoTag}</td>
        `;
        tbody.appendChild(tr);
      });
    } catch (e) {
      console.error('Error cargando solicitudes de soporte', e);
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    cargarMetricasGlobales();
    cargarSolicitudesSoporte();
  });
</script>
<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
