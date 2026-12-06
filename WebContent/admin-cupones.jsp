<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="libreria.models.Tenant, libreria.dao.TenantDAO, libreria.util.TenantContext" %>
<%
    String rol = (String) session.getAttribute("rol");
    if (rol == null || (!"ADMIN".equalsIgnoreCase(rol) && !"SUPERADMIN".equalsIgnoreCase(rol))) {
        response.sendRedirect("login.jsp");
        return;
    }

    boolean esSuperAdmin = "SUPERADMIN".equalsIgnoreCase(rol);
    int currentTenantId = TenantContext.getCurrentTenantId();
    TenantDAO tDAO = new TenantDAO();
    Tenant tenant = esSuperAdmin ? null : tDAO.buscarPorId(currentTenantId);
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Cupones de Descuento | LibaaS</title>
  <link rel="stylesheet" href="css/style.css">
  <style>
    .icon-img { width: 20px; height: 20px; vertical-align: middle; margin-right: 8px; }
    .cupon-card {
      background: white; border-radius: 10px; padding: 24px;
      box-shadow: 0 2px 10px rgba(0,0,0,0.06); margin-bottom: 24px;
    }
    .form-grid {
      display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 16px;
      align-items: flex-end;
    }
    .form-group { display: flex; flex-direction: column; gap: 6px; }
    .form-group label { font-size: 0.85rem; font-weight: 700; color: #444; }
    .form-group input, .form-group select {
      padding: 10px 12px; border: 1.5px solid #ddd; border-radius: 6px;
      font-size: 0.9rem; font-family: inherit;
    }
    .btn-create {
      background: #198754; color: white; border: none; padding: 11px 20px;
      border-radius: 6px; font-weight: 700; cursor: pointer; height: 42px;
    }
    .btn-create:hover { background: #157347; }
    .tabla-cupones { width: 100%; border-collapse: collapse; margin-top: 10px; }
    .tabla-cupones th { background: #f8f9fa; padding: 12px 16px; text-align: left; font-size: 0.85rem; border-bottom: 2px solid #dee2e6; }
    .tabla-cupones td { padding: 12px 16px; border-bottom: 1px solid #eee; font-size: 0.9rem; }
    .badge-tipo { padding: 4px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 700; }
    .tipo-porcentaje { background: #e0f2fe; color: #0369a1; }
    .tipo-fijo { background: #fef3c7; color: #92400e; }
    .badge-activo { background: #dcfce7; color: #15803d; padding: 4px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 700; }
    .badge-inactivo { background: #fee2e2; color: #b91c1c; padding: 4px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 700; }
    .btn-toggle { background: none; border: 1px solid #ccc; padding: 4px 10px; border-radius: 4px; cursor: pointer; font-size: 0.8rem; }
    .btn-toggle:hover { background: #f3f4f6; }
  </style>
  <link rel="stylesheet" href="css/admin.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
</head>
<body>

<div class="admin-layout">

  <!-- SIDEBAR -->
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>

  <!-- MAIN -->
  <main class="admin-main">
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:24px;">
      <h2 style="font-family:'Nunito',sans-serif; font-weight:900; font-size:1.4rem; margin:0;">
        <img src="images/ventas.png" class="icon-img" alt=""> 
        <%= esSuperAdmin ? "Definiciones de Cupones (Sólo Lectura SuperAdmin)" : "Cupones de Descuento de la Tienda" %>
      </h2>
    </div>

    <div id="alerta" style="display:none; padding:12px 16px; border-radius:6px; margin-bottom:16px;"></div>

    <% if (esSuperAdmin) { %>
      <div style="background:#e0f2fe; color:#0369a1; padding:14px 18px; border-radius:8px; border:1px solid #bae6fd; margin-bottom:20px; font-size:0.9rem;">
        <strong>Información de Privacidad de Plataforma:</strong> El SuperAdmin solo cuenta con autorización de lectura sobre las definiciones técnicas de cupones por tienda. No se incluyen nombres de compradores, pedidos individuales ni historial de canje por cliente. Las acciones de creación y modificación están bloqueadas por servidor.
      </div>
    <% } else { %>
      <!-- FORMULARIO CREAR CUPÓN (SOLO ADMIN DE TIENDA) -->
      <div class="cupon-card">
        <h3 style="font-size:1.1rem; margin-bottom:16px;">Crear Nuevo Cupón de Descuento</h3>
        <form id="form-crear-cupon" onsubmit="crearCupon(event)">
          <div class="form-grid">
            <div class="form-group">
              <label for="codigo">Código del Cupón (Opcional)</label>
              <input type="text" id="codigo" name="codigo" placeholder="Ej: VERANO2026 (auto si vacío)" style="text-transform:uppercase;">
            </div>
            <div class="form-group">
              <label for="tipo">Tipo de Beneficio</label>
              <select id="tipo" name="tipo" onchange="ajustarInputValor()">
                <option value="PORCENTAJE">Porcentaje (%)</option>
                <option value="MONTO_FIJO">Monto Fijo (S/.)</option>
              </select>
            </div>
            <div class="form-group">
              <label for="valor" id="label-valor">Valor (% entre 1 y 100)</label>
              <input type="number" id="valor" name="valor" step="0.01" min="0.01" max="100" required>
            </div>
            <div class="form-group">
              <label for="fechaExpiracion">Vencimiento (Opcional)</label>
              <input type="date" id="fechaExpiracion" name="fechaExpiracion">
            </div>
            <div>
              <button type="submit" class="btn-create">+ Crear Cupón</button>
            </div>
          </div>
        </form>
      </div>
    <% } %>

    <!-- LISTADO DE CUPONES -->
    <div class="cupon-card">
      <h3 style="font-size:1.1rem; margin-bottom:16px;">
        <%= esSuperAdmin ? "Catálogo Global de Cupones" : "Cupones Guardados" %>
      </h3>
      <table class="tabla-cupones">
        <thead>
          <tr>
            <% if (esSuperAdmin) { %><th>Tienda (Tenant)</th><% } %>
            <th>Código</th>
            <th>Tipo</th>
            <th>Valor</th>
            <th>Vencimiento</th>
            <th>Estado</th>
            <% if (!esSuperAdmin) { %><th>Acciones</th><% } %>
          </tr>
        </thead>
        <tbody id="tbody-cupones">
          <tr><td colspan="<%= esSuperAdmin ? 6 : 6 %>" style="text-align:center; padding:30px; color:#888;">Cargando cupones...</td></tr>
        </tbody>
      </table>
    </div>

  </main>
</div>

<script>
  const esSuperAdmin = <%= esSuperAdmin %>;

  function ajustarInputValor() {
    const tipo = document.getElementById('tipo').value;
    const label = document.getElementById('label-valor');
    const input = document.getElementById('valor');
    if (tipo === 'PORCENTAJE') {
      label.textContent = 'Valor (% entre 1 y 100)';
      input.max = '100';
    } else {
      label.textContent = 'Valor en Soles (S/.)';
      input.removeAttribute('max');
    }
  }

  function cargarCupones() {
    fetch('CuponServlet?accion=listar')
      .then(r => r.json())
      .then(data => {
        const tbody = document.getElementById('tbody-cupones');
        if (!data.ok || !data.cupones || data.cupones.length === 0) {
          tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:30px; color:#888;">No hay cupones registrados.</td></tr>';
          return;
        }

        let html = '';
        data.cupones.forEach(c => {
          const tipoBadge = c.tipo === 'PORCENTAJE' 
            ? '<span class="badge-tipo tipo-porcentaje">' + c.valor.toFixed(2) + '%</span>'
            : '<span class="badge-tipo tipo-fijo">S/ ' + c.valor.toFixed(2) + '</span>';

          const estadoBadge = c.activo 
            ? '<span class="badge-activo">Activo</span>'
            : '<span class="badge-inactivo">Inactivo</span>';

          const venc = c.fechaExpiracion || 'Sin vencimiento';

          html += '<tr>';
          if (esSuperAdmin) {
            html += '<td><strong>Tienda #' + c.tenantId + '</strong></td>';
          }
          html += '<td><strong>' + c.codigo + '</strong></td>';
          html += '<td>' + c.tipo + '</td>';
          html += '<td>' + tipoBadge + '</td>';
          html += '<td>' + venc + '</td>';
          html += '<td>' + estadoBadge + '</td>';
          if (!esSuperAdmin) {
            const toggleTexto = c.activo ? 'Desactivar' : 'Activar';
            html += '<td><button class="btn-toggle" onclick="toggleCupon(\'' + c.codigo + '\', ' + (!c.activo) + ')">' + toggleTexto + '</button></td>';
          }
          html += '</tr>';
        });

        tbody.innerHTML = html;
      })
      .catch(e => {
        console.error(e);
        document.getElementById('tbody-cupones').innerHTML = '<tr><td colspan="7" style="text-align:center; color:red; padding:20px;">Error al cargar cupones</td></tr>';
      });
  }

  function crearCupon(e) {
    e.preventDefault();
    const codigo = document.getElementById('codigo').value.trim();
    const tipo = document.getElementById('tipo').value;
    const valor = document.getElementById('valor').value;
    const fechaExpiracion = document.getElementById('fechaExpiracion').value;

    const params = new URLSearchParams();
    params.append('accion', 'crear');
    params.append('codigo', codigo);
    params.append('tipo', tipo);
    params.append('valor', valor);
    params.append('fechaExpiracion', fechaExpiracion);

    fetch('CuponServlet', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: params.toString()
    })
    .then(r => r.json())
    .then(res => {
      if (res.ok) {
        mostrarAlerta('Cupón creado exitosamente: ' + res.codigo, 'success');
        document.getElementById('form-crear-cupon').reset();
        ajustarInputValor();
        cargarCupones();
      } else {
        mostrarAlerta(res.error || 'Error al crear cupón', 'error');
      }
    })
    .catch(() => mostrarAlerta('Error de conexión', 'error'));
  }

  function toggleCupon(codigo, nuevoEstado) {
    const params = new URLSearchParams();
    params.append('accion', 'toggle');
    params.append('codigo', codigo);
    params.append('activo', nuevoEstado);

    fetch('CuponServlet', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: params.toString()
    })
    .then(r => r.json())
    .then(res => {
      if (res.ok) {
        cargarCupones();
      } else {
        mostrarAlerta(res.error || 'No se pudo actualizar el cupón', 'error');
      }
    })
    .catch(() => mostrarAlerta('Error de conexión', 'error'));
  }

  function mostrarAlerta(msg, tipo) {
    const el = document.getElementById('alerta');
    el.textContent = msg;
    el.style.display = 'block';
    if (tipo === 'success') {
      el.style.background = '#d1e7dd';
      el.style.color = '#0f5132';
      el.style.border = '1px solid #badbcc';
    } else {
      el.style.background = '#f8d7da';
      el.style.color = '#842029';
      el.style.border = '1px solid #f5c2c7';
    }
    setTimeout(() => { el.style.display = 'none'; }, 6000);
  }

  document.addEventListener('DOMContentLoaded', cargarCupones);
</script>
<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
