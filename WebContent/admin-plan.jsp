<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="libreria.models.Tenant, libreria.dao.TenantDAO, libreria.models.PlanLimits" %>
<%
    String rol = (String) session.getAttribute("rol");
    if (session.getAttribute("adminId") == null || !"ADMIN".equalsIgnoreCase(rol)) {
        response.sendRedirect("login.jsp");
        return;
    }

    Integer adminTenantId = (Integer) session.getAttribute("tenant_id");
    int tenantId = adminTenantId != null ? adminTenantId : 1;
    TenantDAO tenantDAO = new TenantDAO();
    Tenant tenant = tenantDAO.obtenerPorId(tenantId);
    if (tenant == null) {
        tenant = new Tenant();
        tenant.setId(tenantId);
        tenant.setNombre("Mi Tienda");
        tenant.setPlan("BASICO");
    }

    String planActual = tenant.getPlan() != null ? tenant.getPlan().toUpperCase() : "BASICO";
    int prodMax = PlanLimits.getMaxProductos(planActual);
    int vendMax = PlanLimits.getMaxVendedores(planActual);
    double precio = PlanLimits.getPrecioMensual(planActual);
    boolean esVip = PlanLimits.isPrioridadVIP(planActual);

    int prodsActivos = tenantDAO.contarProductosActivos(tenantId);
    int vendsActivos = tenantDAO.contarVendedoresActivos(tenantId);
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Mi Plan y Suscripción | <%= libreria.util.Html.escape(tenant.getNombre()) %></title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; margin-right: 8px; }
    .plan-card-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
      gap: 20px;
      margin-top: 20px;
    }
    .plan-card {
      background: white;
      border: 2px solid #e2e8f0;
      border-radius: 12px;
      padding: 24px;
      position: relative;
      display: flex;
      flex-direction: column;
      justify-content: space-between;
      transition: all 0.2s ease;
    }
    .plan-card.actual {
      border-color: #1259c3;
      box-shadow: 0 4px 14px rgba(18, 89, 195, 0.15);
    }
    .badge-actual {
      position: absolute;
      top: -12px;
      right: 20px;
      background: #1259c3;
      color: white;
      font-size: 0.75rem;
      font-weight: 800;
      padding: 4px 12px;
      border-radius: 20px;
    }
    .badge-vip {
      background: #f59e0b;
      color: white;
      font-size: 0.72rem;
      font-weight: 800;
      padding: 2px 8px;
      border-radius: 10px;
      display: inline-block;
      margin-left: 6px;
    }
    .plan-price {
      font-size: 2rem;
      font-weight: 900;
      color: #1e293b;
      margin: 12px 0;
    }
    .plan-features {
      list-style: none;
      padding: 0;
      margin: 16px 0;
      font-size: 0.9rem;
      color: #475569;
    }
    .plan-features li {
      padding: 6px 0;
      display: flex;
      align-items: center;
      gap: 8px;
    }
    .quota-box {
      background: white;
      border-radius: 12px;
      padding: 20px;
      margin-bottom: 24px;
      box-shadow: 0 1px 3px rgba(0,0,0,0.06);
    }
    .progress-bar-bg {
      background: #e2e8f0;
      height: 10px;
      border-radius: 5px;
      overflow: hidden;
      margin-top: 6px;
    }
    .progress-bar-fill {
      height: 100%;
      background: #1259c3;
      border-radius: 5px;
      transition: width 0.3s;
    }
    .alert-banner {
      padding: 16px 20px;
      border-radius: 8px;
      margin-bottom: 20px;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .alert-danger { background: #fee2e2; border-left: 5px solid #dc2626; color: #991b1b; }
    .alert-warning { background: #fef3c7; border-left: 5px solid #d97706; color: #92400e; }
    .alert-info { background: #e0f2fe; border-left: 5px solid #0284c7; color: #075985; }
    .modal {
      display: none;
      position: fixed;
      z-index: 1000;
      left: 0;
      top: 0;
      width: 100%;
      height: 100%;
      background: rgba(0,0,0,0.5);
      align-items: center;
      justify-content: center;
    }
    .modal-content {
      background: white;
      padding: 28px;
      border-radius: 12px;
      max-width: 500px;
      width: 90%;
      box-shadow: 0 10px 25px rgba(0,0,0,0.2);
    }
    .btn-action {
      padding: 8px 16px;
      border-radius: 6px;
      font-weight: 700;
      font-size: 0.88rem;
      cursor: pointer;
      border: none;
      transition: background 0.15s;
    }
    .btn-primary { background: #1259c3; color: white; }
    .btn-primary:hover { background: #0c4396; }
    .btn-danger { background: #dc2626; color: white; }
    .btn-danger:hover { background: #b91c1c; }
    .btn-outline { background: white; border: 1.5px solid #cbd5e1; color: #334155; }
    .btn-outline:hover { background: #f8fafc; }
  </style>
  <link rel="stylesheet" href="css/admin.css">
</head>
<body>

<div class="admin-layout">

  <!-- SIDEBAR -->
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>

  <!-- MAIN -->
  <main class="admin-main">

    <!-- TOPBAR -->
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:24px;">
      <div>
        <h2 style="font-family:'Nunito',sans-serif; font-weight:900; font-size:1.4rem; margin:0;">
          Mi Plan y Suscripción SaaS
        </h2>
        <span style="font-size:0.85rem; color:#64748b;">
          Gestiona los cupos de catálogo, personal y autorizaciones de soporte técnico.
        </span>
      </div>
      <div style="display:flex; align-items:center; gap:12px;">
        <button class="btn-action btn-outline" onclick="abrirModalSoporte()">
          &#128736; Autorizar Soporte Técnico
        </button>
        <span style="background:#1259C3; color:white; padding:4px 10px; border-radius:20px; font-size:0.75rem; font-weight:700;">
          ADMIN
        </span>
      </div>
    </div>

    <!-- BANNER DE CIERRE PROGRAMADO O VENCIMIENTO -->
    <div id="banner-suscripcion" style="display:none;"></div>

    <!-- BANNER DE SOPORTE ACTIVO -->
    <div id="banner-soporte" style="display:none;" class="alert-banner alert-info">
      <div>
        <strong>&#128736; Soporte Técnico Concedido:</strong>
        <span id="soporte-info-texto">Un SuperAdmin tiene acceso autorizado por 1 hora.</span>
      </div>
      <button class="btn-action btn-danger" onclick="revocarSoporte()">Revocar Acceso Ahora</button>
    </div>

    <!-- ESTADO DE CUPOS ACTUALES -->
    <div class="quota-box">
      <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:16px;">
        <h3 style="margin:0; font-size:1.1rem; font-family:'Nunito',sans-serif; font-weight:800;">
  Uso Actual de Cupos — Plan <span id="display-plan-nombre"><%= libreria.util.Html.escape(planActual) %></span>
   <% if (esVip) { %><span class="badge-vip">PRIORIDAD VIP</span><% } %>
        </h3>
        <span style="font-size:0.85rem; color:#64748b;" id="dias-restantes-texto">Calculando vigencia...</span>
      </div>

      <div style="display:grid; grid-template-columns:1fr 1fr; gap:24px;">
        <div>
          <div style="display:flex; justify-content:space-between; font-size:0.9rem;">
            <span>Productos Activos:</span>
            <strong><span id="txt-prod-activos"><%= prodsActivos %></span> / <span id="txt-prod-max"><%= prodMax == Integer.MAX_VALUE ? "Ilimitados" : prodMax %></span></strong>
          </div>
          <div class="progress-bar-bg">
            <div class="progress-bar-fill" id="fill-prod" style="width: <%= prodMax == Integer.MAX_VALUE ? 10 : Math.min(100, (prodsActivos * 100) / prodMax) %>%;"></div>
          </div>
        </div>
        <div>
          <div style="display:flex; justify-content:space-between; font-size:0.9rem;">
            <span>Vendedores Activos:</span>
            <strong><span id="txt-vend-activos"><%= vendsActivos %></span> / <span id="txt-vend-max"><%= vendMax %></span></strong>
          </div>
          <div class="progress-bar-bg">
            <div class="progress-bar-fill" id="fill-vend" style="width: <%= Math.min(100, (vendsActivos * 100) / vendMax) %>%;"></div>
          </div>
        </div>
      </div>
    </div>

    <!-- COMPARATIVA DE PLANES Y CAMBIO DE PLAN -->
    <h3 style="font-family:'Nunito',sans-serif; font-weight:800; margin-bottom:4px;">Planes Disponibles</h3>
    <p style="font-size:0.88rem; color:#64748b; margin-top:0;">
      Cambia de plan en cualquier momento. Nota: Si reduces tu plan (downgrade) y excedes el nuevo cupo, deberás desactivar productos o vendedores excedentes antes de cambiar.
    </p>

    <div class="plan-card-grid">
      <!-- BASICO -->
      <div class="plan-card <%= "BASICO".equals(planActual) ? "actual" : "" %>">
        <% if ("BASICO".equals(planActual)) { %><div class="badge-actual">PLAN ACTUAL</div><% } %>
        <div>
          <h4 style="margin:0; font-size:1.2rem; color:#1e293b;">Básico</h4>
          <div class="plan-price">$10 <span style="font-size:0.9rem; font-weight:normal; color:#64748b;">/ mes</span></div>
          <ul class="plan-features">
            <li>&#10003; Hasta <strong>25 productos</strong> en catálogo</li>
            <li>&#10003; Hasta <strong>2 vendedores</strong> con acceso</li>
            <li>&#10003; Reportes y ventas completas</li>
            <li>&#10003; Soporte estándar</li>
          </ul>
        </div>
        <div>
          <% if ("BASICO".equals(planActual)) { %>
            <button class="btn-action btn-outline" style="width:100%;" disabled>Plan en uso</button>
          <% } else { %>
            <button class="btn-action btn-primary" style="width:100%;" onclick="solicitarCambioPlan('BASICO')">Cambiar a Básico</button>
          <% } %>
        </div>
      </div>

      <!-- PLUS -->
      <div class="plan-card <%= "PLUS".equals(planActual) ? "actual" : "" %>">
        <% if ("PLUS".equals(planActual)) { %><div class="badge-actual">PLAN ACTUAL</div><% } %>
        <div>
          <h4 style="margin:0; font-size:1.2rem; color:#1e293b;">Plus</h4>
          <div class="plan-price">$25 <span style="font-size:0.9rem; font-weight:normal; color:#64748b;">/ mes</span></div>
          <ul class="plan-features">
            <li>&#10003; Hasta <strong>50 productos</strong> en catálogo</li>
            <li>&#10003; Hasta <strong>5 vendedores</strong> con acceso</li>
            <li>&#10003; Cupones de descuento personalizados</li>
            <li>&#10003; Soporte estándar</li>
          </ul>
        </div>
        <div>
          <% if ("PLUS".equals(planActual)) { %>
            <button class="btn-action btn-outline" style="width:100%;" disabled>Plan en uso</button>
          <% } else { %>
            <button class="btn-action btn-primary" style="width:100%;" onclick="solicitarCambioPlan('PLUS')">Cambiar a Plus</button>
          <% } %>
        </div>
      </div>

      <!-- MAX -->
      <div class="plan-card <%= "MAX".equals(planActual) ? "actual" : "" %>">
        <% if ("MAX".equals(planActual)) { %><div class="badge-actual">PLAN ACTUAL</div><% } %>
        <div>
          <div style="display:flex; align-items:center;">
            <h4 style="margin:0; font-size:1.2rem; color:#1e293b;">Max</h4>
            <span class="badge-vip">PRIORIDAD VIP</span>
          </div>
          <div class="plan-price">$60 <span style="font-size:0.9rem; font-weight:normal; color:#64748b;">/ mes</span></div>
          <ul class="plan-features">
            <li>&#10003; <strong>Productos Ilimitados</strong></li>
            <li>&#10003; Hasta <strong>10 vendedores</strong> con acceso</li>
            <li>&#10003; Prioridad VIP en soporte técnico</li>
            <li>&#10003; Acceso a todas las herramientas avanzadas</li>
          </ul>
        </div>
        <div>
          <% if ("MAX".equals(planActual)) { %>
            <button class="btn-action btn-outline" style="width:100%;" disabled>Plan en uso</button>
          <% } else { %>
            <button class="btn-action btn-primary" style="width:100%;" onclick="solicitarCambioPlan('MAX')">Cambiar a Max</button>
          <% } %>
        </div>
      </div>
    </div>

  </main>
</div>

<!-- MODAL: PREGUNTA RENOVACIÓN 30 DÍAS -->
<div id="modal-renovacion" class="modal">
  <div class="modal-content">
    <h3 style="margin-top:0; font-family:'Nunito',sans-serif; color:#1e293b;">¿Deseas continuar con tu plan?</h3>
    <p style="font-size:0.92rem; color:#475569; line-height:1.5;">
      Tu período de 30 días de suscripción ha llegado a su fecha de corte. Puedes renovar ahora por 30 días más para mantener tu tienda operando normalmente.
    </p>
    <div style="background:#f8fafc; border-radius:8px; padding:12px; margin-bottom:16px; font-size:0.85rem; color:#64748b;">
      Si decides <strong>No continuar</strong>, se programará el borrado definitivo de los datos de la tienda en <strong>7 días</strong>. Durante este período de gracia aún podrás arrepentirte y reactivar el servicio.
    </div>
    <div style="display:flex; justify-content:flex-end; gap:12px;">
      <button class="btn-action btn-outline" onclick="rechazarRenovacion()">No, programar cierre en 7 días</button>
      <button class="btn-action btn-primary" onclick="renovarPlan()">Sí, continuar (+30 días)</button>
    </div>
  </div>
</div>

<!-- MODAL: AUTORIZAR SOPORTE TÉCNICO -->
<div id="modal-soporte" class="modal">
  <div class="modal-content">
    <h3 style="margin-top:0; font-family:'Nunito',sans-serif; color:#1e293b;">Autorizar Soporte Técnico</h3>
    <p style="font-size:0.88rem; color:#475569;">
      Por seguridad y privacidad multi-tenant, los SuperAdministradores de la plataforma <strong>no tienen acceso a tus ventas, pedidos ni clientes</strong> por defecto.
      Al otorgar acceso, permites asistencia técnica temporal por exactamente <strong>1 hora</strong>.
    </p>

    <div style="margin-bottom:14px;">
      <label style="display:block; font-size:0.85rem; font-weight:700; margin-bottom:4px;">Selecciona el SuperAdmin de soporte:</label>
      <select id="select-superadmin" style="width:100%; padding:8px; border:1px solid #cbd5e1; border-radius:6px;"></select>
    </div>

    <div style="margin-bottom:14px;">
      <label style="display:block; font-size:0.85rem; font-weight:700; margin-bottom:4px;">Alcance del soporte:</label>
      <select id="select-alcance" style="width:100%; padding:8px; border:1px solid #cbd5e1; border-radius:6px;">
        <option value="DIAGNOSTICO_LECTURA">Diagnóstico de solo lectura (Revisión de reportes y catálogo)</option>
        <option value="CONFIGURACION_COMPLETA">Configuración y resolución de incidencias</option>
      </select>
    </div>

    <div style="margin-bottom:16px;">
      <label style="display:block; font-size:0.85rem; font-weight:700; margin-bottom:4px;">Motivo o ticket de consulta:</label>
      <input type="text" id="input-motivo" placeholder="Ej: Ayuda con configuración de cupones" style="width:100%; padding:8px; border:1px solid #cbd5e1; border-radius:6px; box-sizing:border-box;">
    </div>

    <div style="display:flex; justify-content:flex-end; gap:12px;">
      <button class="btn-action btn-outline" onclick="cerrarModalSoporte()">Cancelar</button>
      <button class="btn-action btn-primary" onclick="concederSoporte()">Conceder Acceso (1 hora)</button>
    </div>
  </div>
</div>

<script>
  let permisoActivoId = null;

  async function cargarEstadoPlan() {
    try {
      const res = await fetch('PlanServlet');
      const data = await res.json();
      if (!data.ok) return;

      document.getElementById('display-plan-nombre').innerText = data.plan;
      document.getElementById('txt-prod-activos').innerText = data.productosActivos;
      document.getElementById('txt-prod-max').innerText = data.maxProductos === 2147483647 ? 'Ilimitados' : data.maxProductos;
      document.getElementById('txt-vend-activos').innerText = data.vendedoresActivos;
      document.getElementById('txt-vend-max').innerText = data.maxVendedores;

      const pFill = data.maxProductos === 2147483647 ? 10 : Math.min(100, (data.productosActivos * 100) / data.maxProductos);
      const vFill = Math.min(100, (data.vendedoresActivos * 100) / data.maxVendedores);
      document.getElementById('fill-prod').style.width = pFill + '%';
      document.getElementById('fill-vend').style.width = vFill + '%';

      const banner = document.getElementById('banner-suscripcion');
      if (data.isCierreProgramado) {
        banner.style.display = 'flex';
        banner.className = 'alert-banner alert-danger';
        banner.innerHTML = `
          <div>
            <strong>&#9888; Cierre definitivo programado:</strong> Quedan <strong>\${data.diasRestantesCierre} días</strong> para el borrado definitivo de la tienda.
          </div>
          <div style="display:flex; gap:8px;">
            <button class="btn-action btn-primary" onclick="cancelarCierre()">Arrepentirme y reactivar tienda</button>
            <button class="btn-action btn-primary" onclick="renovarPlan()">Renovar 30 días</button>
          </div>
        `;
        document.getElementById('dias-restantes-texto').innerText = 'Cierre programado en ' + data.diasRestantesCierre + ' días';
      } else if (data.isPlanVencido) {
        banner.style.display = 'flex';
        banner.className = 'alert-banner alert-warning';
        banner.innerHTML = `
          <div>
            <strong>&#9888; Período de suscripción vencido:</strong> Tu plan de 30 días ha concluido. ¿Deseas continuar con tu plan?
          </div>
          <div style="display:flex; gap:8px;">
            <button class="btn-action btn-outline" onclick="abrirModalRenovacion()">Gestionar</button>
            <button class="btn-action btn-primary" onclick="renovarPlan()">Sí, continuar (+30 días)</button>
          </div>
        `;
        document.getElementById('dias-restantes-texto').innerText = 'Plan Vencido';
      } else {
        banner.style.display = 'none';
        document.getElementById('dias-restantes-texto').innerText = `Vence en \${data.diasRestantesPlan} días (\${data.fechaVencimiento || ''})`;
      }
    } catch (e) {
      console.error('Error cargando estado del plan', e);
    }
  }

  async function cargarEstadoSoporte() {
    try {
      const res = await fetch('SoporteServlet?accion=estado');
      const data = await res.json();
      if (!data.ok) return;

      const banner = document.getElementById('banner-soporte');
      if (data.tienePermisoActivo) {
        permisoActivoId = data.permisoId;
        banner.style.display = 'flex';
        document.getElementById('soporte-info-texto').innerText =
          `Soporte autorizado a \${data.superadminNombre} (\${data.minutosRestantes} min restantes). Alcance: \${data.alcance}.`;
      } else {
        permisoActivoId = null;
        banner.style.display = 'none';
      }

      const select = document.getElementById('select-superadmin');
      select.innerHTML = '';
      if (data.superadminsDisponibles && data.superadminsDisponibles.length > 0) {
        data.superadminsDisponibles.forEach(sa => {
          const opt = document.createElement('option');
          opt.value = sa.id;
          opt.innerText = sa.nombre + ' (' + sa.email + ')';
          select.appendChild(opt);
        });
      } else {
        const opt = document.createElement('option');
        opt.value = '1';
        opt.innerText = 'Equipo de Soporte General';
        select.appendChild(opt);
      }
    } catch (e) {
      console.error('Error cargando estado de soporte', e);
    }
  }

  async function solicitarCambioPlan(nuevoPlan) {
    if (!confirm('¿Confirmas el cambio de plan a ' + nuevoPlan + '?')) return;
    try {
      const res = await fetch('PlanServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'accion=cambiarPlan&nuevoPlan=' + encodeURIComponent(nuevoPlan)
      });
      const data = await res.json();
      if (res.status === 409 || !data.ok) {
        alert('Conflicto al cambiar plan:\n\n' + (data.mensaje || 'No se puede procesar el cambio'));
      } else {
        alert(data.mensaje || 'Plan actualizado exitosamente.');
        window.location.reload();
      }
    } catch (e) {
      alert('Error de conexión al cambiar el plan');
    }
  }

  async function renovarPlan() {
    try {
      const res = await fetch('PlanServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'accion=renovar'
      });
      const data = await res.json();
      if (data.ok) {
        alert(data.mensaje);
        cerrarModalRenovacion();
        window.location.reload();
      } else {
        alert('Error: ' + (data.error || data.mensaje));
      }
    } catch (e) {
      alert('Error renovando plan');
    }
  }

  async function rechazarRenovacion() {
    if (!confirm('¿Estás seguro de que no deseas continuar? Se programará el cierre y borrado definitivo en 7 días.')) return;
    try {
      const res = await fetch('PlanServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'accion=rechazarRenovacion'
      });
      const data = await res.json();
      if (data.ok) {
        alert(data.mensaje);
        cerrarModalRenovacion();
        window.location.reload();
      } else {
        alert('Error: ' + (data.error || data.mensaje));
      }
    } catch (e) {
      alert('Error al programar cierre');
    }
  }

  async function cancelarCierre() {
    try {
      const res = await fetch('PlanServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'accion=cancelarCierre'
      });
      const data = await res.json();
      if (data.ok) {
        alert(data.mensaje);
        window.location.reload();
      } else {
        alert('Error: ' + (data.error || data.mensaje));
      }
    } catch (e) {
      alert('Error al cancelar cierre');
    }
  }

  function abrirModalRenovacion() {
    document.getElementById('modal-renovacion').style.display = 'flex';
  }
  function cerrarModalRenovacion() {
    document.getElementById('modal-renovacion').style.display = 'none';
  }

  function abrirModalSoporte() {
    document.getElementById('modal-soporte').style.display = 'flex';
  }
  function cerrarModalSoporte() {
    document.getElementById('modal-soporte').style.display = 'none';
  }

  async function concederSoporte() {
    const superadminId = document.getElementById('select-superadmin').value;
    const alcance = document.getElementById('select-alcance').value;
    const motivo = document.getElementById('input-motivo').value;

    try {
      const res = await fetch('SoporteServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: `accion=autorizar&superadmin_id=\${encodeURIComponent(superadminId)}&alcance=\${encodeURIComponent(alcance)}&motivo=\${encodeURIComponent(motivo)}`
      });
      const data = await res.json();
      if (data.ok) {
        alert(data.mensaje);
        cerrarModalSoporte();
        cargarEstadoSoporte();
      } else {
        alert('Error: ' + (data.error || data.mensaje));
      }
    } catch (e) {
      alert('Error concediendo autorización');
    }
  }

  async function revocarSoporte() {
    if (!permisoActivoId) return;
    if (!confirm('¿Deseas revocar el acceso de soporte técnico de inmediato?')) return;
    try {
      const res = await fetch('SoporteServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: `accion=revocar&permiso_id=\${permisoActivoId}`
      });
      const data = await res.json();
      if (data.ok) {
        alert(data.mensaje);
        cargarEstadoSoporte();
      } else {
        alert('Error: ' + (data.error || data.mensaje));
      }
    } catch (e) {
      alert('Error revocando soporte');
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    cargarEstadoPlan();
    cargarEstadoSoporte();
  });
</script>
<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
