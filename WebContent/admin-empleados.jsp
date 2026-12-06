<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="libreria.models.Tenant, libreria.util.TenantContext, libreria.dao.TenantDAO, libreria.models.PlanLimits" %>
<%
    String rolSesion = (String) session.getAttribute("rol");
    if ("VENDEDOR".equalsIgnoreCase(rolSesion)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso no autorizado para el rol VENDEDOR");
        return;
    }
    Tenant tenant = TenantContext.getCurrentTenant();
    if (tenant == null) {
        Integer tId = (Integer) session.getAttribute("tenant_id");
        if (tId != null) {
            tenant = new TenantDAO().buscarPorId(tId);
        }
    }
    String plan = tenant != null ? tenant.getPlan() : "BASICO";
    int maxVendedores = PlanLimits.getMaxVendedores(plan);
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Gestión de Personal | LibaaS</title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; margin-right: 8px; }
    .quota-badge {
      background: #e7f5ff;
      border: 1px solid #74c0fc;
      color: #1864ab;
      padding: 6px 12px;
      border-radius: 20px;
      font-weight: 700;
      font-size: 0.85rem;
    }
    .modal-overlay {
      display: none;
      position: fixed;
      inset: 0;
      background: rgba(0,0,0,0.5);
      z-index: 1000;
      align-items: center;
      justify-content: center;
    }
    .modal-box {
      background: #fff;
      padding: 24px 32px;
      border-radius: 10px;
      max-width: 480px;
      width: 90%;
      box-shadow: 0 8px 24px rgba(0,0,0,0.2);
    }
    .modal-box h3 { margin-top: 0; margin-bottom: 16px; color: #1259C3; }
    .modal-box .form-group { margin-bottom: 14px; }
    .modal-box label { display: block; font-weight: 600; font-size: 0.88rem; margin-bottom: 4px; }
    .modal-box input { width: 100%; padding: 8px 12px; border: 1px solid #ced4da; border-radius: 6px; box-sizing: border-box; }
    .btn-action {
      background: #1259C3; color: white; border: none; padding: 10px 18px; border-radius: 6px;
      font-weight: 700; cursor: pointer;
    }
    .btn-cancel {
      background: #6c757d; color: white; border: none; padding: 10px 18px; border-radius: 6px;
      font-weight: 700; cursor: pointer; margin-right: 8px;
    }
  </style>
  <link rel="stylesheet" href="css/admin.css">
</head>
<body>

<div class="admin-layout">

  <!-- SIDEBAR -->
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>

  <!-- MAIN -->
  <main class="admin-main">
    <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:24px;">
      <div>
        <h2 style="font-family:'Nunito',sans-serif; font-weight:900; font-size:1.4rem; margin:0 0 6px 0;">Personal de Tienda (Vendedores)</h2>
     <span class="quota-badge" id="quota-badge">Cupo Plan <%= libreria.util.Html.escape(plan) %>: Cargando...</span>
     </div>
      <div style="display:flex; align-items:center; gap:12px;">
        <div class="accesibilidad-bar">
          <label for="select-daltonismo">Accesibilidad:</label>
          <select id="select-daltonismo">
            <option value="ninguno">Normal</option>
            <option value="protanopia">Protanopia</option>
            <option value="deuteranopia">Deuteranopia</option>
            <option value="tritanopia">Tritanopia</option>
          </select>
        </div>
        <button class="btn-action" onclick="abrirModalNuevo()">+ Nuevo Vendedor</button>
      </div>
    </div>

    <div id="alerta" style="display:none; padding:12px 16px; border-radius:6px; margin-bottom:16px;"></div>

    <div class="admin-table-wrap">
      <table>
        <thead>
          <tr>
            <th>ID</th>
            <th>Nombre</th>
            <th>Correo Electrónico</th>
            <th>Código</th>
            <th>Estado</th>
            <th>Acciones</th>
          </tr>
        </thead>
        <tbody id="tabla-empleados">
          <tr><td colspan="6" style="text-align:center; padding:20px; color:#666;">Cargando empleados...</td></tr>
        </tbody>
      </table>
    </div>
  </main>
</div>

<!-- Modal Nuevo Vendedor -->
<div class="modal-overlay" id="modal-nuevo" style="display:none;">
  <div class="modal-box">
    <h3>Registrar Nuevo Vendedor</h3>
    <form id="form-nuevo" onsubmit="guardarVendedor(event)">
      <div class="form-group">
        <label for="modal-nombre">Nombre y Apellidos *</label>
        <input type="text" id="modal-nombre" required>
      </div>
      <div class="form-group">
        <label for="modal-email">Correo Electrónico *</label>
        <input type="email" id="modal-email" required>
      </div>
      <div class="form-group">
        <label for="modal-password">Contraseña *</label>
        <input type="password" id="modal-password" required minlength="6">
      </div>
      <div class="form-group">
        <label for="modal-codigo">Código de Empleado</label>
        <input type="text" id="modal-codigo" placeholder="VEN-001">
      </div>
      <div style="display:flex; justify-content:flex-end; margin-top:20px;">
        <button type="button" class="btn-cancel" onclick="cerrarModal()">Cancelar</button>
        <button type="submit" class="btn-action">Guardar Vendedor</button>
      </div>
    </form>
  </div>
</div>

<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
<script>
  let maxCupo = <%= maxVendedores %>;
  let planActual = '<%= libreria.util.Html.escape(plan).replace("\\", "\\\\") %>';

  function cargarVendedores() {
    fetch('EmpleadoServlet?accion=listar')
      .then(r => r.json())
      .then(data => {
        if (!data.ok) return;
        const tbody = document.getElementById('tabla-empleados');
        tbody.innerHTML = '';
        const lista = data.vendedores || [];
        const activos = lista.filter(v => v.activo).length;

        document.getElementById('quota-badge').textContent =
          'Cupo Plan ' + planActual + ': ' + activos + ' / ' + maxCupo +
          ' vendedores activos (Dueño cuenta aparte)';

        if (lista.length === 0) {
          tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding:30px; color:#888;">No hay vendedores registrados aún en esta tienda.</td></tr>';
          return;
        }

        lista.forEach(v => {
          const tr = document.createElement('tr');
          // Crear nodos evita que JSP interprete las interpolaciones de JavaScript
          // y que los datos del vendedor se interpreten como HTML.
          function celda(texto, etiqueta) {
            const td = document.createElement('td');
            const contenido = etiqueta ? document.createElement(etiqueta) : td;
            contenido.textContent = texto == null ? '' : String(texto);
            if (etiqueta) td.appendChild(contenido);
            tr.appendChild(td);
            return contenido;
          }
          celda('#' + v.id);
          celda(v.nombre, 'strong');
          celda(v.email);
          celda(v.codigoEmpleado || '-', 'code');
          const estado = celda(v.activo ? 'Activo' : 'Inactivo', 'span');
          estado.className = 'badge ' + (v.activo ? 'badge-exito' : 'badge-cancelado');
          const boton = celda(v.activo ? 'Desactivar' : 'Reactivar', 'button');
          boton.type = 'button';
          boton.className = 'btn-action';
          boton.style.cssText = 'padding:4px 10px;font-size:0.8rem;background:' +
            (v.activo ? '#dc3545' : '#198754');
          boton.addEventListener('click', () => toggleEstado(v.id));
          tbody.appendChild(tr);
        });
      })
      .catch(err => {
        mostrarAlerta('Error al cargar la lista de vendedores', 'error');
      });
  }

  function toggleEstado(id) {
    const params = new URLSearchParams();
    params.append('accion', 'toggle');
    params.append('id', id);

    fetch('EmpleadoServlet', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: params.toString()
    })
    .then(r => r.json())
    .then(res => {
      if (res.ok) {
        mostrarAlerta(res.mensaje, 'success');
        cargarVendedores();
      } else {
        mostrarAlerta(res.error || 'No se pudo cambiar el estado', 'error');
      }
    })
    .catch(() => mostrarAlerta('Error de red al actualizar estado', 'error'));
  }

  function guardarVendedor(e) {
    e.preventDefault();
    const params = new URLSearchParams();
    params.append('accion', 'crear');
    params.append('nombre', document.getElementById('modal-nombre').value);
    params.append('email', document.getElementById('modal-email').value);
    params.append('password', document.getElementById('modal-password').value);
    params.append('codigoEmpleado', document.getElementById('modal-codigo').value);

    fetch('EmpleadoServlet', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: params.toString()
    })
    .then(r => r.json())
    .then(res => {
      if (res.ok) {
        cerrarModal();
        mostrarAlerta(res.mensaje, 'success');
        cargarVendedores();
      } else {
        mostrarAlerta(res.error || 'No se pudo registrar el vendedor', 'error');
      }
    })
    .catch(() => mostrarAlerta('Error de comunicación con el servidor', 'error'));
  }

  function abrirModalNuevo() {
    document.getElementById('form-nuevo').reset();
    document.getElementById('modal-nuevo').style.display = 'flex';
  }

  function cerrarModal() {
    document.getElementById('modal-nuevo').style.display = 'none';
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

  document.addEventListener('DOMContentLoaded', cargarVendedores);
</script>
</body>
</html>
