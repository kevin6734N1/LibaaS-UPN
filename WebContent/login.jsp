<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Iniciar Sesión | <%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %></title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img {
      width: 24px;
      height: 24px;
      vertical-align: middle;
    }
    .login-icon {
      width: 64px;
      height: 64px;
    }
  </style>
  <%@ include file="/WEB-INF/jspf/tenant-theme.jspf" %>
</head>
<body class="login-page">

  <div style="position:absolute; top:12px; right:16px;">
    <div class="accesibilidad-bar">
      <label for="select-daltonismo">Accesibilidad (ODS10):</label>
      <select id="select-daltonismo">
        <option value="ninguno">Sin adaptación</option>
        <option value="protanopia">Protanopia</option>
        <option value="deuteranopia">Deuteranopia</option>
        <option value="tritanopia">Tritanopia</option>
      </select>
    </div>
  </div>

  <div class="login-box">

    <!-- Logo -->
    <div class="login-logo">
      <img src="<%= libreria.util.TenantBranding.logoUrl(libreria.util.TenantContext.getCurrentTenant(), request.getContextPath()) %>" data-tenant-logo class="login-icon" alt="<%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %>">
      <h2><%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %></h2>
      <p>Inicia sesión para gestionar tus pedidos</p>
    </div>

    <!-- Tabs Cliente / Admin -->
    <div class="login-tabs">
      <button class="tab-btn active" id="tab-cliente" onclick="cambiarTab('cliente')">
        <img src="images/usuario.png" class="icon-img" alt=""> Cliente
      </button>
      <button class="tab-btn" id="tab-admin" onclick="cambiarTab('admin')">
        <img src="images/admin.png" class="icon-img" alt=""> Empleado / Admin
      </button>
    </div>

    <!-- Mensaje de error/éxito -->
    <div id="msg-login" style="display:none" class="alert"></div>

    <!-- Formulario -->
    <div class="form-group">
      <label for="email">Correo electrónico</label>
      <input type="email" id="email" placeholder="tucorreo@email.com" required>
    </div>

    <div class="form-group">
      <label for="password">Contraseña</label>
      <input type="password" id="password" placeholder="••••••••" required>
    </div>

    <!-- Solo admin: campo de código -->
    <div class="form-group" id="campo-codigo" style="display:none">
      <label for="codigo">Código de empleado</label>
      <input type="text" id="codigo" placeholder="EMP-XXXX">
    </div>


    <button class="btn-login" onclick="iniciarSesion()">
      <img src="images/check.png" class="icon-img" alt=""> Ingresar
    </button>

    <div class="login-links">
      ¿No tienes cuenta? <a href="registro.jsp">Regístrate aquí</a>
    </div>

    <div class="login-links" style="margin-top:8px;">
      ¿Quieres tu propia librería? <a href="<%= request.getContextPath() %>/registro-tienda.jsp" style="font-weight:700; color:#0d6efd;">Regístrate aquí</a>
    </div>

    <div style="margin-top:18px; padding-top:16px; border-top:1px solid #e0e0e0; text-align:center;">
      <a href="index.jsp" style="font-size:0.85rem; color:#666; text-decoration:none;">
        ← Volver a la tienda
      </a>
    </div>



  </div>

  <script>
    let rolActual = 'cliente';

    function cambiarTab(rol) {
      rolActual = rol;
      document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
      document.getElementById('tab-' + rol).classList.add('active');
      document.getElementById('campo-codigo').style.display = rol === 'admin' ? '' : 'none';
      document.getElementById('msg-login').style.display = 'none';
    }

    // Mismo patrón simple que valida el servidor: no busca ser 100% RFC 5322,
    // solo rechazar entradas obviamente inválidas antes de golpear el servidor.
    const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

    function iniciarSesion() {
      const email    = document.getElementById('email').value.trim();
      const password = document.getElementById('password').value;

      if (!email || !password) {
        mostrarMsg('Por favor completa todos los campos.', 'error');
        return;
      }

      if (!EMAIL_REGEX.test(email)) {
        mostrarMsg('Ingresa un correo con formato válido.', 'error');
        return;
      }

      const datos = new URLSearchParams();
      datos.append('email', email);
      datos.append('password', password);
      datos.append('rol', rolActual);
      const tenantRender = '<%= (request.getAttribute("tenant") != null) ? String.valueOf(((libreria.models.Tenant) request.getAttribute("tenant")).getId()) : (request.getParameter("tenant") != null && !request.getParameter("tenant").isBlank() ? request.getParameter("tenant") : "") %>';
      if (tenantRender !== '') datos.append('tenant', tenantRender);

      if (rolActual === 'admin') {
        const codigo = document.getElementById('codigo').value.trim();
        if (!codigo) {
          mostrarMsg('Ingresa tu código de empleado.', 'error');
          return;
        }
        datos.append('codigo', codigo);
      }

      fetch('LoginServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: datos.toString()
      })
      .then(r => r.json())
      .then(data => {
        if (data.ok) {
          mostrarMsg('✅ ¡Bienvenido! Redirigiendo...', 'success');
          setTimeout(() => window.location.href = data.redirect, 900);
        } else {
          mostrarMsg('❌ ' + (data.error || 'No se pudo iniciar sesión.'), 'error');
        }
      })
      .catch(err => {
        console.error(err);
        mostrarMsg('Error de conexión con el servidor.', 'error');
      });
    }

    function mostrarMsg(texto, tipo) {
      const msg = document.getElementById('msg-login');
      msg.textContent = texto;
      msg.className   = 'alert alert-' + tipo;
      msg.style.display = '';
    }

    // Enter key
    document.addEventListener('keydown', e => {
      if (e.key === 'Enter') iniciarSesion();
    });

    // Si AuthFilter redirigio para aca por falta de sesion admin, avisar por que.
    if (new URLSearchParams(window.location.search).get('error') === 'sesion') {
      cambiarTab('admin');
      mostrarMsg('Debes iniciar sesión como administrador para ver esa página.', 'error');
    }
  </script>
  <%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
