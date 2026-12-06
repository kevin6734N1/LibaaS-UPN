<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Crea tu Propia Librería | LibaaS Platform</title>
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .registro-container {
      max-width: 760px;
      margin: 40px auto;
      background: #ffffff;
      padding: 32px 40px;
      border-radius: 12px;
      box-shadow: 0 4px 16px rgba(0,0,0,0.08);
    }
    .registro-header {
      text-align: center;
      margin-bottom: 24px;
    }
    .registro-header h1 {
      font-size: 1.8rem;
      color: #0d6efd;
      margin-bottom: 8px;
    }
    .registro-header p {
      color: #666;
      font-size: 0.95rem;
    }
    .seccion-titulo {
      font-size: 1.1rem;
      font-weight: 700;
      color: #333;
      margin: 24px 0 12px 0;
      padding-bottom: 6px;
      border-bottom: 2px solid #e9ecef;
    }
    .form-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 16px;
    }
    .form-grid.full {
      grid-template-columns: 1fr;
    }
    .form-group {
      margin-bottom: 14px;
    }
    .form-group label {
      display: block;
      font-weight: 600;
      font-size: 0.88rem;
      margin-bottom: 5px;
      color: #444;
    }
    .form-group input, .form-group select {
      width: 100%;
      padding: 10px 12px;
      border: 1px solid #ced4da;
      border-radius: 6px;
      font-size: 0.92rem;
      box-sizing: border-box;
    }
    .form-group input:focus {
      border-color: #0d6efd;
      outline: none;
    }
    .slug-preview {
      font-size: 0.8rem;
      color: #0d6efd;
      margin-top: 4px;
    }
    .plan-card {
      border: 2px solid #ced4da;
      border-radius: 8px;
      padding: 12px;
      cursor: pointer;
      transition: all 0.2s ease;
    }
    .plan-card:hover, .plan-card.selected {
      border-color: #0d6efd;
      background: #f0f7ff;
    }
    .plan-nombre {
      font-weight: 700;
      font-size: 1rem;
      color: #111;
    }
    .plan-precio {
      font-size: 0.9rem;
      color: #0d6efd;
      font-weight: 600;
    }
    .plan-desc {
      font-size: 0.8rem;
      color: #666;
      margin-top: 4px;
    }
    .btn-crear {
      width: 100%;
      background: #0d6efd;
      color: #fff;
      border: none;
      padding: 14px;
      font-size: 1.05rem;
      font-weight: 700;
      border-radius: 8px;
      cursor: pointer;
      margin-top: 20px;
    }
    .btn-crear:hover {
      background: #0b5ed7;
    }
    .aviso-simulado {
      background: #e7f5ff;
      border-left: 4px solid #0d6efd;
      padding: 12px;
      border-radius: 4px;
      font-size: 0.85rem;
      color: #084298;
      margin-top: 14px;
    }
  </style>
</head>
<body style="background:#f4f6f9; font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Oxygen,Ubuntu,Cantarell,sans-serif;">

  <div style="display:flex; justify-content:flex-end; padding:12px 24px;">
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

  <div class="registro-container">
    <% if (session.getAttribute("adminId") != null && "SUPERADMIN".equalsIgnoreCase(String.valueOf(session.getAttribute("rol")))) { %>
      <p><a href="<%= request.getContextPath() %>/superadmin-librerias.jsp">← Volver a las librerías del sistema</a></p>
    <% } %>
    <div class="registro-header">
      <img src="<%= request.getContextPath() %>/images/libro-logo.png" style="width:54px; height:54px;" alt="LibaaS">
      <h1>Crea tu Propia Librería</h1>
      <p>Comienza a vender libros y útiles escolares por internet en tu propia tienda independiente</p>
    </div>

    <% String error = request.getParameter("error");
       if (error != null && !error.isBlank()) { %>
      <div style="background:#f8d7da; color:#842029; border:1px solid #f5c2c7; padding:12px 16px; border-radius:6px; margin-bottom:18px;">
        <strong>Error en el registro:</strong> <%= error %>
      </div>
    <% } %>

    <form action="<%= request.getContextPath() %>/registro-tienda" method="POST" id="form-alta">
      
      <div class="seccion-titulo">1. Datos de tu Tienda</div>
      
      <div class="form-grid">
        <div class="form-group">
          <label for="nombreTienda">Nombre comercial *</label>
          <input type="text" id="nombreTienda" name="nombreTienda" placeholder="Ej. Librería San Martín" required>
        </div>

        <div class="form-group">
          <label for="slug">URL de tu tienda (Slug único) *</label>
          <input type="text" id="slug" name="slug" placeholder="san-martin" pattern="[a-z0-9\-]+" required>
          <div class="slug-preview" id="slug-preview">Tu tienda estará en: /LibaaS/<span id="slug-text">tu-tienda</span>/</div>
        </div>
      </div>

      <div class="form-grid">
        <div class="form-group">
          <label for="telefono">Teléfono / WhatsApp</label>
          <input type="text" id="telefono" name="telefono" placeholder="987654321">
        </div>

        <div class="form-group">
          <label for="emailContacto">Correo de contacto comercial</label>
          <input type="email" id="emailContacto" name="emailContacto" placeholder="contacto@tutenda.pe">
        </div>
      </div>

      <div class="form-group">
        <label for="direccion">Dirección del local físico</label>
        <input type="text" id="direccion" name="direccion" placeholder="Av. Central 123, Lima">
      </div>

      <div class="seccion-titulo">2. Plan Suscrito (30 días de prueba)</div>
      
      <div style="display:grid; grid-template-columns: repeat(3, 1fr); gap:12px; margin-bottom:12px;">
        <label class="plan-card selected" id="card-basico">
          <input type="radio" name="plan" value="BASICO" checked style="display:none;">
          <div class="plan-nombre">Básico</div>
          <div class="plan-precio">US$ 10 / mes</div>
          <div class="plan-desc">Hasta 25 productos y 2 vendedores.</div>
        </label>

        <label class="plan-card" id="card-plus">
          <input type="radio" name="plan" value="PLUS" style="display:none;">
          <div class="plan-nombre">Plus</div>
          <div class="plan-precio">US$ 25 / mes</div>
          <div class="plan-desc">Hasta 50 productos y 5 vendedores.</div>
        </label>

        <label class="plan-card" id="card-max">
          <input type="radio" name="plan" value="MAX" style="display:none;">
          <div class="plan-nombre">Max</div>
          <div class="plan-precio">US$ 60 / mes</div>
          <div class="plan-desc">Productos ilimitados, 10 vendedores, soporte VIP.</div>
        </label>
      </div>

      <div class="seccion-titulo">3. Cuenta del Propietario (Administrador)</div>
      
      <div class="form-grid">
        <div class="form-group">
          <label for="nombreAdmin">Nombre y Apellidos *</label>
          <input type="text" id="nombreAdmin" name="nombreAdmin" placeholder="Juan Pérez" required>
        </div>

        <div class="form-group">
          <label for="emailAdmin">Correo electrónico de acceso *</label>
          <input type="email" id="emailAdmin" name="emailAdmin" placeholder="juan@gmail.com" required>
        </div>
      </div>

      <div class="form-grid">
        <div class="form-group">
          <label for="passwordAdmin">Contraseña de acceso *</label>
          <input type="password" id="passwordAdmin" name="passwordAdmin" placeholder="Mínimo 6 caracteres" minlength="6" required>
        </div>

        <div class="form-group">
          <label for="codigoEmpleado">Código de empleado</label>
          <input type="text" id="codigoEmpleado" name="codigoEmpleado" value="ADM-001">
        </div>
      </div>

      <div class="aviso-simulado">
        <strong>Método de pago simulado:</strong> La plataforma LibaaS es un prototipo académico. No se solicitan datos de tarjetas reales ni cobros bancarios para la activación de la tienda.
      </div>

      <input type="hidden" name="metodoPago" value="SIMULADO_PROTOTIPO">

      <button type="submit" class="btn-crear">Crear mi Tienda Ahora</button>
    </form>

    <div style="text-align:center; margin-top:16px;">
      <a href="<%= request.getContextPath() %>/login.jsp" style="font-size:0.9rem; color:#666; text-decoration:none;">
        ← ¿Ya tienes una tienda? Inicia sesión
      </a>
    </div>
  </div>

  <%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
  <script>
    // Vista previa dinámica del slug
    const slugInput = document.getElementById('slug');
    const slugText = document.getElementById('slug-text');
    const nombreTiendaInput = document.getElementById('nombreTienda');

    slugInput.addEventListener('input', function() {
      const val = this.value.toLowerCase().replace(/[^a-z0-9\-]/g, '-').replace(/-+/g, '-');
      this.value = val;
      slugText.textContent = val || 'tu-tienda';
    });

    nombreTiendaInput.addEventListener('blur', function() {
      if (!slugInput.value) {
        const sugerido = this.value.toLowerCase()
          .normalize("NFD").replace(/[\u0300-\u036f]/g, "")
          .replace(/[^a-z0-9]+/g, '-')
          .replace(/^-+|-+$/g, '');
        slugInput.value = sugerido;
        slugText.textContent = sugerido || 'tu-tienda';
      }
    });

    // Selector visual de tarjetas de planes
    document.querySelectorAll('.plan-card').forEach(card => {
      card.addEventListener('click', function() {
        document.querySelectorAll('.plan-card').forEach(c => c.classList.remove('selected'));
        this.classList.add('selected');
        const radio = this.querySelector('input[type="radio"]');
        if (radio) radio.checked = true;
      });
    });
  </script>
</body>
</html>
