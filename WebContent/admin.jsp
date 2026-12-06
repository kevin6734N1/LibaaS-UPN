<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.*, libreria.dao.PedidoDAO, libreria.dao.ClienteDAO" %>
<%
    PedidoDAO pedidoDAO = new PedidoDAO();
    ClienteDAO clienteDAO = new ClienteDAO();

    // Stats: pedidos de hoy y del mes, ventas del dia, clientes totales
    String hoy = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
    String inicioMes = hoy.substring(0, 8) + "01";

    Map<String, Object> statsHoy  = pedidoDAO.obtenerStats(hoy);
    Map<String, Object> statsMes  = pedidoDAO.obtenerStats(inicioMes);

    int pedidosHoy      = statsHoy.get("pedidos")  != null ? ((Number) statsHoy.get("pedidos")).intValue()   : 0;
    double ventasHoy    = statsHoy.get("ingresos") != null ? ((Number) statsHoy.get("ingresos")).doubleValue() : 0;
    int totalClientes   = clienteDAO.listarTodos().size();

    // Contar pedidos pendientes de todos los tiempos
    List<Map<String, Object>> estadosPedido = pedidoDAO.pedidosPorEstado();
    int pedidosPendientes = 0;
    for (Map<String, Object> ep : estadosPedido) {
        if ("PENDIENTE".equals(ep.get("estado"))) {
            pedidosPendientes = ((Number) ep.get("cantidad")).intValue();
            break;
        }
    }

    // Ultimos 5 pedidos mediante paginacion
    List<Map<String, Object>> recientes = pedidoDAO.listarPaginado(1, 5);
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Panel Admin | <%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %></title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img      { width: 24px; height: 24px; vertical-align: middle; margin-right: 8px; }
    .stat-icon-img { width: 48px; height: 48px; margin-bottom: 8px; }
  </style>
  <link rel="stylesheet" href="css/admin.css">
</head>
<body>

<div class="admin-layout">

  <!-- SIDEBAR -->
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>

  <!-- MAIN -->
  <main class="admin-main">

    <!-- TOP BAR -->
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:24px;">
      <h2 style="font-family:'Nunito',sans-serif;font-weight:900;font-size:1.4rem;">Dashboard</h2>
      <div style="display:flex;align-items:center;gap:12px;font-size:0.88rem;color:#555;">
        <% if (!"VENDEDOR".equalsIgnoreCase((String) session.getAttribute("rol"))) { %>
        <button id="btn-top-soporte" onclick="abrirModalSoporteAdmin()" style="background:#e0f2fe;color:#0284c7;border:1px solid #bae6fd;padding:6px 12px;border-radius:20px;font-size:0.78rem;font-weight:700;cursor:pointer;">
          &#128736; Soporte Técnico
        </button>
        <% } %>
        <div class="accesibilidad-bar">
          <label for="select-daltonismo">Accesibilidad:</label>
          <select id="select-daltonismo">
            <option value="ninguno">Normal</option>
            <option value="protanopia">Protanopia</option>
            <option value="deuteranopia">Deuteranopia</option>
            <option value="tritanopia">Tritanopia</option>
          </select>
        </div>
        <img src="images/usuario.png" style="width:28px;height:28px;" alt="">
        <span><%= libreria.util.Html.escape(String.valueOf(session.getAttribute("adminNombre") != null ? session.getAttribute("adminNombre") : "Admin")) %></span>
        <span style="background:#1259C3;color:white;padding:4px 10px;border-radius:20px;font-size:0.75rem;font-weight:700;"><%= libreria.util.Html.escape(String.valueOf(session.getAttribute("rol") != null ? session.getAttribute("rol") : "ADMIN")) %></span>      </div>
    </div>

    <!-- BANNER DINAMICO SUSCRIPCION / SOPORTE -->
    <div id="banner-suscripcion-admin" style="display:none;padding:12px 18px;border-radius:8px;margin-bottom:20px;"></div>
    <div id="banner-soporte-admin" style="display:none;background:#e0f2fe;border-left:5px solid #0284c7;padding:12px 18px;border-radius:8px;margin-bottom:20px;display:flex;justify-content:space-between;align-items:center;">
      <span id="txt-soporte-admin-info" style="color:#0369a1;font-size:0.88rem;font-weight:700;"></span>
      <button onclick="revocarSoporteAdmin()" style="background:#dc2626;color:white;border:none;padding:6px 12px;border-radius:6px;font-weight:700;font-size:0.8rem;cursor:pointer;">Revocar ahora</button>
    </div>

    <!-- STATS desde la BD -->
    <div class="stats-grid">
      <div class="stat-card">
        <img src="images/pedidos.png" class="stat-icon-img" alt="Pedidos">
        <div class="stat-num"><%= pedidosHoy %></div>
        <div class="stat-label">Pedidos hoy</div>
      </div>
      <div class="stat-card">
        <img src="images/pendiente.png" class="stat-icon-img" alt="Pendientes">
        <div class="stat-num" style="color:#856404;"><%= pedidosPendientes %></div>
        <div class="stat-label">Pedidos pendientes</div>
      </div>
      <div class="stat-card">
        <img src="images/ventas.png" class="stat-icon-img" alt="Ventas">
        <div class="stat-num" style="color:#00A650;">S/<%= String.format("%,.2f", ventasHoy) %></div>
        <div class="stat-label">Ventas del dia</div>
      </div>
      <div class="stat-card">
        <img src="images/clientes.png" class="stat-icon-img" alt="Clientes">
        <div class="stat-num"><%= totalClientes %></div>
        <div class="stat-label">Clientes registrados</div>
      </div>
    </div>

    <!-- PEDIDOS RECIENTES desde la BD -->
    <h3 style="font-family:'Nunito',sans-serif;font-weight:800;margin-bottom:12px;">Pedidos recientes</h3>
    <div class="admin-table-wrap">
      <table>
        <thead>
          <tr>
            <th>N Pedido</th>
            <th>Cliente</th>
            <th>Fecha</th>
            <th>Total</th>
            <th>Estado</th>
            <th>Acciones</th>
          </tr>
        </thead>
        <tbody>
          <% if (recientes.isEmpty()) { %>
            <tr>
              <td colspan="6" style="text-align:center;padding:30px;color:#999;">
                No hay pedidos registrados aun.
              </td>
            </tr>
          <% } else {
              for (Map<String, Object> p : recientes) {
                String estado    = String.valueOf(p.get("estado"));
                String estadoCss = estado.toLowerCase();
                String cliente   = p.get("cliente") != null ? String.valueOf(p.get("cliente")) : "-";
                String fecha     = p.get("fecha")   != null ? String.valueOf(p.get("fecha")).substring(0, 10) : "-";
                String idPed     = String.valueOf(p.get("id"));
                double total     = p.get("total") != null ? ((Number) p.get("total")).doubleValue() : 0;

                // Capitalizar estado para mostrar (PENDIENTE -> Pendiente)
                String estadoDisplay = estado.length() > 0
                    ? estado.charAt(0) + estado.substring(1).toLowerCase()
                    : estado;
          %>
            <tr>
              <td><strong><%= idPed %></strong></td>
              <td><%= libreria.util.Html.escape(cliente) %></td>
              <td><%= fecha %></td>
              <td>S/ <%= String.format("%.2f", total) %></td>
              <td>
                <span class="badge-estado estado-<%= estadoCss %>">
                  <%= estadoDisplay %>
                </span>
              </td>
              <td>
                <a href="admin-pedidos.jsp"
                   style="background:none;border:1px solid #1259C3;color:#1259C3;padding:4px 10px;
                          border-radius:6px;font-size:0.8rem;font-family:Lato,sans-serif;
                          font-weight:700;text-decoration:none;">
                  Ver pedidos
                </a>
              </td>
            </tr>
          <% } } %>
        </tbody>
      </table>
    </div>

  </main>
</div>

<!-- MODAL SOPORTE TECNICO -->
<div id="modal-soporte-admin" style="display:none;position:fixed;z-index:1000;left:0;top:0;width:100%;height:100%;background:rgba(0,0,0,0.5);align-items:center;justify-content:center;">
  <div style="background:white;padding:26px;border-radius:12px;max-width:480px;width:90%;box-shadow:0 10px 25px rgba(0,0,0,0.2);">
    <h3 style="margin-top:0;font-family:'Nunito',sans-serif;color:#1e293b;">Autorizar Soporte Técnico (1 Hora)</h3>
    <p style="font-size:0.88rem;color:#475569;">
      Otorga acceso temporal de solo lectura o diagnóstico a un SuperAdmin para ayudarte a resolver dudas técnicas.
    </p>
    <div style="margin-bottom:12px;">
      <label style="display:block;font-size:0.85rem;font-weight:700;margin-bottom:4px;">SuperAdmin:</label>
      <select id="modal-select-superadmin" style="width:100%;padding:8px;border:1px solid #cbd5e1;border-radius:6px;"></select>
    </div>
    <div style="margin-bottom:12px;">
      <label style="display:block;font-size:0.85rem;font-weight:700;margin-bottom:4px;">Alcance:</label>
      <select id="modal-select-alcance" style="width:100%;padding:8px;border:1px solid #cbd5e1;border-radius:6px;">
        <option value="DIAGNOSTICO_LECTURA">Diagnóstico de solo lectura</option>
        <option value="CONFIGURACION_COMPLETA">Configuración y asistencia completa</option>
      </select>
    </div>
    <div style="margin-bottom:16px;">
      <label style="display:block;font-size:0.85rem;font-weight:700;margin-bottom:4px;">Motivo o consulta:</label>
      <input type="text" id="modal-input-motivo" placeholder="Ej: Revisión de configuración" style="width:100%;padding:8px;border:1px solid #cbd5e1;border-radius:6px;box-sizing:border-box;">
    </div>
    <div style="display:flex;justify-content:flex-end;gap:10px;">
      <button onclick="cerrarModalSoporteAdmin()" style="background:white;border:1.5px solid #cbd5e1;color:#334155;padding:8px 16px;border-radius:6px;font-weight:700;cursor:pointer;">Cancelar</button>
      <button onclick="confirmarAutorizarSoporte()" style="background:#1259c3;color:white;border:none;padding:8px 16px;border-radius:6px;font-weight:700;cursor:pointer;">Autorizar 1 Hora</button>
    </div>
  </div>
</div>

  <%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
  <script>
    let permisoSoporteActivoId = null;

    async function verificarEstadoAdmin() {
      try {
        // Verificar Plan y Vencimiento
        const resPlan = await fetch('PlanServlet');
        const dataPlan = await resPlan.json();
        const bannerPlan = document.getElementById('banner-suscripcion-admin');
        if (dataPlan.cierreProgramado) {
          bannerPlan.style.display = 'block';
          bannerPlan.style.background = '#fee2e2';
          bannerPlan.style.borderLeft = '5px solid #dc2626';
          bannerPlan.style.color = '#991b1b';
          bannerPlan.innerHTML = `<strong>&#9888; Cierre definitivo programado en \${dataPlan.diasRestantesCierre} días.</strong> <a href="admin-plan.jsp" style="color:#b91c1c;font-weight:bold;margin-left:8px;">Reactivar tienda aquí &rarr;</a>`;
        } else if (dataPlan.isVencido) {
          bannerPlan.style.display = 'block';
          bannerPlan.style.background = '#fef3c7';
          bannerPlan.style.borderLeft = '5px solid #d97706';
          bannerPlan.style.color = '#92400e';
          bannerPlan.innerHTML = `<strong>&#9888; Suscripción de 30 días cumplida.</strong> ¿Deseas continuar con tu plan? <a href="admin-plan.jsp" style="color:#b45309;font-weight:bold;margin-left:8px;">Gestionar renovación &rarr;</a>`;
        }

        // Verificar Soporte
        const resSoporte = await fetch('SoporteServlet?accion=estado');
        const dataSoporte = await resSoporte.json();
        const bannerSoporte = document.getElementById('banner-soporte-admin');
        if (dataSoporte.permisoActivo && dataSoporte.permisoActivo.vigente) {
          permisoSoporteActivoId = dataSoporte.permisoActivo.id;
          bannerSoporte.style.display = 'flex';
          document.getElementById('txt-soporte-admin-info').innerText =
            `\u{1F6E0} Soporte técnico activo: \${dataSoporte.permisoActivo.superadminNombre} (\${dataSoporte.permisoActivo.minutosRestantes} min restantes)`;
        } else {
          permisoSoporteActivoId = null;
          bannerSoporte.style.display = 'none';
        }

        // Cargar superadmins en el select
        const sel = document.getElementById('modal-select-superadmin');
        if (sel) {
          sel.innerHTML = '';
          if (dataSoporte.superadmins && dataSoporte.superadmins.length > 0) {
            dataSoporte.superadmins.forEach(sa => {
              const opt = document.createElement('option');
              opt.value = sa.id;
              opt.innerText = sa.nombre + ' (' + sa.email + ')';
              sel.appendChild(opt);
            });
          }
        }
      } catch (e) {
        console.error('Error cargando estado admin', e);
      }
    }

    function abrirModalSoporteAdmin() {
      document.getElementById('modal-soporte-admin').style.display = 'flex';
    }
    function cerrarModalSoporteAdmin() {
      document.getElementById('modal-soporte-admin').style.display = 'none';
    }

    async function confirmarAutorizarSoporte() {
      const superadminId = document.getElementById('modal-select-superadmin').value;
      const alcance = document.getElementById('modal-select-alcance').value;
      const motivo = document.getElementById('modal-input-motivo').value;

      try {
        const res = await fetch('SoporteServlet', {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: `accion=autorizar&superadmin_id=\${encodeURIComponent(superadminId)}&alcance=\${encodeURIComponent(alcance)}&motivo=\${encodeURIComponent(motivo)}`
        });
        const data = await res.json();
        alert(data.mensaje);
        cerrarModalSoporteAdmin();
        verificarEstadoAdmin();
      } catch (e) {
        alert('Error autorizando soporte');
      }
    }

    async function revocarSoporteAdmin() {
      if (!permisoSoporteActivoId) return;
      if (!confirm('¿Deseas revocar el acceso de soporte técnico de inmediato?')) return;
      try {
        const res = await fetch('SoporteServlet', {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: `accion=revocar&permiso_id=\${permisoSoporteActivoId}`
        });
        const data = await res.json();
        alert(data.mensaje);
        verificarEstadoAdmin();
      } catch (e) {
        alert('Error revocando soporte');
      }
    }

    document.addEventListener('DOMContentLoaded', verificarEstadoAdmin);
  </script>
</body>
</html>
