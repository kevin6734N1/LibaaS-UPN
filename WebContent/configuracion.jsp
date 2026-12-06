<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="libreria.models.Tenant, libreria.util.TenantContext, libreria.dao.TenantDAO" %>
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
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Configuración de Tienda | LibaaS</title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; margin-right: 8px; }
    .config-card {
      background: #ffffff;
      border-radius: 8px;
      padding: 24px 32px;
      box-shadow: 0 2px 8px rgba(0,0,0,0.06);
      max-width: 800px;
    }
    .form-group { margin-bottom: 18px; }
    .form-group label { display: block; font-weight: 600; font-size: 0.9rem; margin-bottom: 6px; color: #333; }
    .form-group input[type="text"], .form-group input[type="email"] {
      width: 100%; padding: 10px 12px; border: 1px solid #ced4da; border-radius: 6px; box-sizing: border-box;
    }
    .color-picker-wrap {
      display: flex;
      align-items: center;
      gap: 12px;
    }
    .color-picker-wrap input[type="color"] {
      width: 44px; height: 44px; border: 1px solid #ced4da; border-radius: 6px; padding: 2px; cursor: pointer;
    }
    .color-picker-wrap input[type="text"] {
      width: 120px; font-family: monospace; font-weight: bold;
    }
    .dropzone {
      border: 2px dashed #0d6efd;
      border-radius: 8px;
      padding: 24px;
      text-align: center;
      background: #f8fbff;
      cursor: pointer;
      transition: background 0.2s;
    }
    .dropzone.dragover { background: #e2f0ff; }
    .btn-save {
      background: #1259C3; color: white; border: none; padding: 12px 24px; border-radius: 6px;
      font-weight: 700; font-size: 1rem; cursor: pointer; margin-top: 10px;
    }
    .btn-save:hover { background: #0c4399; }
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
      <h2 style="font-family:'Nunito',sans-serif; font-weight:900; font-size:1.4rem; margin:0;">Personalización y Configuración de Tienda</h2>
      <div class="accesibilidad-bar">
        <label for="select-daltonismo">Accesibilidad:</label>
        <select id="select-daltonismo">
          <option value="ninguno">Normal</option>
          <option value="protanopia">Protanopia</option>
          <option value="deuteranopia">Deuteranopia</option>
          <option value="tritanopia">Tritanopia</option>
        </select>
      </div>
    </div>

    <div id="alerta" style="display:none; padding:12px 16px; border-radius:6px; margin-bottom:16px;"></div>

    <div class="config-card">
      <form id="form-config" enctype="multipart/form-data" onsubmit="guardarConfig(event)">

        <div class="form-group">
          <label for="nombre">Nombre Comercial de la Tienda *</label>
          <input type="text" id="nombre" name="nombre" required>
        </div>

        <div style="display:grid; grid-template-columns: 1fr 1fr; gap:16px;">
          <div class="form-group">
            <label for="telefono">Teléfono / WhatsApp</label>
            <input type="text" id="telefono" name="telefono">
          </div>
          <div class="form-group">
            <label for="emailContacto">Correo de Contacto</label>
            <input type="email" id="emailContacto" name="emailContacto">
          </div>
        </div>

        <div class="form-group">
          <label for="direccion">Dirección del Local Físico</label>
          <input type="text" id="direccion" name="direccion">
        </div>

        <div class="form-group">
          <label>Colores Básicos de la Tienda (Validación Hexadecimal Estricta)</label>
          <div style="display:grid; grid-template-columns: 1fr 1fr; gap:16px; margin-top:8px;">
            <div>
              <span style="font-size:0.8rem; color:#666;">Color Primario:</span>
              <div class="color-picker-wrap">
                <input type="color" id="colorPickerPrimario" oninput="sincronizarColor('colorPrimario', this.value)">
                <input type="text" id="colorPrimario" name="colorPrimario" oninput="sincronizarPicker('colorPickerPrimario', this.value)" pattern="^#[A-Fa-f0-9]{6}$">
              </div>
            </div>
            <div>
              <span style="font-size:0.8rem; color:#666;">Color Secundario:</span>
              <div class="color-picker-wrap">
                <input type="color" id="colorPickerSecundario" oninput="sincronizarColor('colorSecundario', this.value)">
                <input type="text" id="colorSecundario" name="colorSecundario" oninput="sincronizarPicker('colorPickerSecundario', this.value)" pattern="^#[A-Fa-f0-9]{6}$">
              </div>
            </div>
          </div>
        </div>

        <div class="form-group">
          <label>Logo de la Tienda (PNG / JPG, máx 5 MB, almacenamiento desacoplado)</label>
          <div class="dropzone" id="dropzone" onclick="document.getElementById('logoFile').click()">
            <img id="previewLogo" src="images/libro-logo.png" style="max-height:80px; margin-bottom:8px; display:block; margin-left:auto; margin-right:auto;" alt="Preview">
            <span style="font-size:0.9rem; color:#555;">Arrastra una imagen aquí o <strong>haz clic para seleccionar</strong></span>
            <input type="file" id="logoFile" name="logo" accept="image/png, image/jpeg" style="display:none;" onchange="previsualizarArchivo(this)">
          </div>
        </div>

        <div class="form-group" style="display:flex; align-items:center; gap:8px;">
          <input type="checkbox" id="deliveryActivo" name="deliveryActivo" style="width:18px; height:18px;">
          <label for="deliveryActivo" style="margin:0; cursor:pointer;">Habilitar servicio de Delivery a domicilio en la tienda</label>
        </div>

        <div class="form-group" style="display:flex; align-items:center; gap:8px;">
          <input type="checkbox" id="cuponesActivos" name="cuponesActivos" style="width:18px; height:18px;">
          <label for="cuponesActivos" style="margin:0; cursor:pointer;">Habilitar función de Cupones de descuento en la tienda</label>
        </div>

        <button type="submit" class="btn-save">Guardar Cambios</button>
      </form>
    </div>
  </main>
</div>

<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
<script>
  function sincronizarColor(idTexto, valor) {
    document.getElementById(idTexto).value = valor;
  }

  function sincronizarPicker(idPicker, valor) {
    if (/^#[A-Fa-f0-9]{6}$/.test(valor)) {
      document.getElementById(idPicker).value = valor;
    }
  }

  function previsualizarArchivo(input) {
    if (input.files && input.files[0]) {
      const file = input.files[0];
      if (file.size > 5 * 1024 * 1024) {
        mostrarAlerta('El archivo supera los 5 MB permitidos', 'error');
        input.value = '';
        return;
      }
      const reader = new FileReader();
      reader.onload = e => {
        document.getElementById('previewLogo').src = e.target.result;
      };
      reader.readAsDataURL(file);
    }
  }

  function cargarDatosConfig() {
    fetch('ConfiguracionServlet')
      .then(r => r.json())
      .then(data => {
        if (!data.ok) return;
        document.getElementById('nombre').value = data.nombre || '';
        document.getElementById('telefono').value = data.telefono || '';
        document.getElementById('emailContacto').value = data.emailContacto || '';
        document.getElementById('direccion').value = data.direccion || '';
        document.getElementById('deliveryActivo').checked = !!data.deliveryActivo;
        document.getElementById('cuponesActivos').checked = !!data.cuponesActivos;

        const c1 = data.colorPrimario || '#0d6efd';
        const c2 = data.colorSecundario || '#6c757d';
        document.getElementById('colorPrimario').value = c1;
        document.getElementById('colorPickerPrimario').value = c1;
        document.getElementById('colorSecundario').value = c2;
        document.getElementById('colorPickerSecundario').value = c2;

        if (data.logoUrl) {
          document.getElementById('previewLogo').src = '<%= request.getContextPath() %>/' + data.logoUrl;
        }
      })
      .catch(() => mostrarAlerta('Error al cargar configuración', 'error'));
  }

  function guardarConfig(e) {
    e.preventDefault();
    const formData = new FormData(document.getElementById('form-config'));
    if (!document.getElementById('deliveryActivo').checked) {
      formData.set('deliveryActivo', 'false');
    }
    if (!document.getElementById('cuponesActivos').checked) {
      formData.set('cuponesActivos', 'false');
    }

    fetch('ConfiguracionServlet', {
      method: 'POST',
      body: formData
    })
    .then(r => r.json())
    .then(res => {
      if (res.ok) {
        mostrarAlerta(res.mensaje, 'success');
      } else {
        mostrarAlerta(res.error || 'No se pudo guardar la configuración', 'error');
      }
    })
    .catch(() => mostrarAlerta('Error de comunicación con el servidor', 'error'));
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

  // Soporte Drag and Drop
  const dropzone = document.getElementById('dropzone');
  ['dragenter', 'dragover'].forEach(ev => {
    dropzone.addEventListener(ev, e => { e.preventDefault(); dropzone.classList.add('dragover'); });
  });
  ['dragleave', 'drop'].forEach(ev => {
    dropzone.addEventListener(ev, e => { e.preventDefault(); dropzone.classList.remove('dragover'); });
  });
  dropzone.addEventListener('drop', e => {
    const dt = e.dataTransfer;
    if (dt.files && dt.files[0]) {
      const fileInput = document.getElementById('logoFile');
      fileInput.files = dt.files;
      previsualizarArchivo(fileInput);
    }
  });

  document.addEventListener('DOMContentLoaded', cargarDatosConfig);
</script>
</body>
</html>
