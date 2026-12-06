<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%
  int tenantIdActual = libreria.util.TenantContext.getCurrentTenantId();
  libreria.dao.TenantDAO tenantDao = new libreria.dao.TenantDAO();
  libreria.models.Tenant tenantActual = tenantDao.buscarPorId(tenantIdActual);
  boolean deliveryHabilitado = (tenantActual != null && tenantActual.isDeliveryActivo());
  boolean cuponesHabilitados = (tenantActual != null && tenantActual.isCuponesActivos());
  String nombreTienda = (tenantActual != null && tenantActual.getNombre() != null) ? tenantActual.getNombre() : "LibaaS";
  String direccionTienda = (tenantActual != null && tenantActual.getDireccion() != null && !tenantActual.getDireccion().isBlank())
                           ? tenantActual.getDireccion() : "Local principal de la tienda";
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Mi Carrito | <%= libreria.util.Html.escape(nombreTienda) %></title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; }
    .cuenta-dropdown { position: relative; display: inline-block; }
    .cuenta-dropdown-btn {
      background: none;
      border: none;
      cursor: pointer;
      font-family: inherit;
      color: var(--azul-dark);
      font-weight: 700;
      font-size: 0.88rem;
      padding: 7px 14px;
      border-radius: 6px;
      transition: background 0.2s;
      display: inline-flex;
      align-items: center;
      gap: 4px;
    }
    .cuenta-dropdown-btn:hover { background: rgba(0,0,0,0.1); }
    .cuenta-dropdown-menu {
      display: none;
      position: absolute;
      right: 0;
      top: 100%;
      margin-top: 4px;
      background: #fff;
      border: 1px solid #e0e0e0;
      border-radius: 8px;
      box-shadow: 0 6px 16px rgba(0,0,0,0.12);
      min-width: 170px;
      z-index: 200;
      overflow: hidden;
    }
    .cuenta-dropdown-menu.show { display: block; }
    .cuenta-dropdown-menu a {
      display: block;
      padding: 10px 16px;
      color: #333;
      text-decoration: none;
      font-size: 0.88rem;
      font-weight: 600;
    }
    .cuenta-dropdown-menu a:hover { background: #f2f5fb; }
    .pago-metodos {
      display: grid;
      grid-template-columns: repeat(3, 1fr);
      gap: 8px;
    }
    .pago-card {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 6px;
      border: 1.5px solid #ddd;
      border-radius: 8px;
      padding: 10px 6px;
      cursor: pointer;
      text-align: center;
      transition: border-color 0.15s, background 0.15s;
    }
    .pago-card:hover { border-color: #1259C3; background: #f5f9ff; }
    .pago-card.selected { border-color: #1259C3; background: #E3F2FD; box-shadow: 0 0 0 2px rgba(18,89,195,0.25); }
    .pago-card img { width: 28px; height: 28px; object-fit: contain; }
    .pago-card span { font-size: 0.72rem; font-weight: 700; color: #444; }
  </style>
  <%@ include file="/WEB-INF/jspf/tenant-theme.jspf" %>
</head>
<body>

  <!-- NAVBAR -->
  <nav class="navbar">
    <a href="index.jsp" class="logo">
      <img src="<%= libreria.util.TenantBranding.logoUrl(tenantActual, request.getContextPath()) %>" data-tenant-logo class="icon-img" style="width:32px;height:32px;" alt="Logo">
      <%= libreria.util.Html.escape(nombreTienda) %>
    </a>
    <div class="search-bar">
      <input type="text" placeholder="Buscar productos...">
      <button>&#128269;</button>
    </div>
    <div class="navbar-links">
      <a href="index.jsp"><img src="images/inicio.png" class="icon-img" alt=""> Inicio</a>
      <%
        String rolSesion = (String) session.getAttribute("rol");
        String nombreCliente = (String) session.getAttribute("clienteNombre");
      %>
      <% if ("cliente".equals(rolSesion) && nombreCliente != null) { %>
        <div class="cuenta-dropdown">
          <button class="cuenta-dropdown-btn" onclick="toggleCuentaMenu(event)">
            <img src="images/usuario.png" class="icon-img" alt=""> Hola, <%= libreria.util.Html.escape(nombreCliente.split(" ")[0]) %> ▾
          </button>
          <div class="cuenta-dropdown-menu" id="cuenta-dropdown-menu">
            <a href="pedidos.jsp">Mis Pedidos</a>
            <a href="LogoutServlet">Cerrar sesión</a>
          </div>
        </div>
      <% } else { %>
        <a href="login.jsp"><img src="images/usuario.png" class="icon-img" alt=""> Mi cuenta</a>
      <% } %>
      <a href="carrito.jsp" class="btn-carrito" style="position:relative">
        <img src="images/carrito.png" class="icon-img" alt="Carrito">
        Carrito
        <span class="badge" id="carrito-badge">0</span>
      </a>
    </div>
  </nav>

  <!-- BREADCRUMB -->
  <div style="padding:12px 20px; font-size:0.85rem; color:#666; background:white; border-bottom:1px solid #e0e0e0;">
    <a href="index.jsp" style="color:#1259C3; text-decoration:none;">Inicio</a>
    &nbsp;›&nbsp; Mi Carrito
  </div>

  <div class="carrito-container">

    <!-- Lista de ítems -->
    <div class="carrito-items">
      <h2 style="font-family:'Nunito',sans-serif; font-weight:800; margin-bottom:20px; font-size:1.3rem;">
        <img src="images/carrito.png" class="icon-img" style="width:32px;height:32px;" alt="Carrito">
        Mi Carrito de Compras
      </h2>
      <div id="carrito-lista">
        <!-- JS carga los productos -->
      </div>
    </div>

    <!-- Resumen de pago -->
    <div class="carrito-resumen">
      <h3>Resumen del pedido</h3>

      <div class="resumen-fila">
        <span>Subtotal</span>
        <span id="resumen-items">S/ 0.00</span>
      </div>
      <div class="resumen-fila" id="fila-descuento-cupon" style="display:none; color:#28a745; font-weight:700;">
        <span>Descuento cupón (<span id="resumen-cupon-codigo"></span>)</span>
        <span id="resumen-cupon-monto">-S/ 0.00</span>
      </div>
      <div class="resumen-fila">
        <span>Envío</span>
        <span id="resumen-envio" style="color:#00A650; font-weight:700;">¡Gratis!</span>
      </div>
      <div class="resumen-fila total">
        <span>Total</span>
        <span id="resumen-total">S/ 0.00</span>
      </div>

      <% if (cuponesHabilitados) { %>
      <!-- === CUPÓN DE DESCUENTO === -->
      <div class="cupon-box" style="margin: 16px 0; padding: 12px; background: #F8F9FA; border: 1.5px dashed #1259C3; border-radius: 8px;">
        <label for="input-cupon" style="display:block; font-size:0.82rem; font-weight:700; color:#333; margin-bottom:6px;">
          🎟️ ¿Tienes un cupón de descuento?
        </label>
        <div style="display:flex; gap:6px;">
          <input type="text" id="input-cupon" placeholder="CÓDIGO" style="text-transform:uppercase; flex:1; padding:8px 10px; border:1px solid #ccc; border-radius:6px; font-weight:700; font-size:0.85rem;">
          <button type="button" id="btn-aplicar-cupon" onclick="aplicarCupon()" style="background:#1259C3; color:white; border:none; padding:8px 14px; border-radius:6px; font-weight:700; cursor:pointer; font-size:0.82rem;">Aplicar</button>
          <button type="button" id="btn-quitar-cupon" onclick="quitarCupon()" style="display:none; background:#dc3545; color:white; border:none; padding:8px 12px; border-radius:6px; font-weight:700; cursor:pointer; font-size:0.82rem;">Quitar</button>
        </div>
        <div id="cupon-mensaje" style="font-size:0.78rem; margin-top:6px; font-weight:600; display:none;"></div>
      </div>
      <% } %>

      <!-- === DATOS DE ENTREGA === -->
      <div class="datos-entrega-box" style="margin:20px 0;">
        <h4 style="font-family:'Nunito',sans-serif; font-weight:800; font-size:1rem; margin-bottom:12px;">
          <img src="images/ubicacion.png" class="icon-img" alt=""> Modalidad de entrega
        </h4>

        <div style="display:flex; flex-direction:column; gap:8px; margin-bottom:14px;">
          <% if (deliveryHabilitado) { %>
            <label style="display:flex; align-items:center; gap:8px; cursor:pointer; font-size:0.85rem; font-weight:600; padding:8px 12px; border:1.5px solid #1259C3; border-radius:8px; background:#f5f9ff;">
              <input type="radio" name="radioModalidad" value="delivery" checked onchange="cambiarModalidadEntrega('delivery')">
              <span>🚚 Delivery a domicilio <small style="color:#666;">(S/ 10 o ¡Gratis! en compras ≥ S/ 40)</small></span>
            </label>
            <label style="display:flex; align-items:center; gap:8px; cursor:pointer; font-size:0.85rem; font-weight:600; padding:8px 12px; border:1.5px solid #ddd; border-radius:8px;">
              <input type="radio" name="radioModalidad" value="recojo" onchange="cambiarModalidadEntrega('recojo')">
              <span>🏬 Recojo en tienda <strong style="color:#00A650;">(¡Siempre gratis!)</strong></span>
            </label>
          <% } else { %>
            <div style="padding:8px 12px; background:#fff3cd; color:#856404; border:1px solid #ffeeba; border-radius:6px; font-size:0.82rem;">
              ℹ️ Esta tienda actualmente no realiza envíos a domicilio. Solo está habilitado el recojo en tienda.
            </div>
            <label style="display:flex; align-items:center; gap:8px; cursor:pointer; font-size:0.85rem; font-weight:600; padding:8px 12px; border:1.5px solid #1259C3; border-radius:8px; background:#f5f9ff;">
              <input type="radio" name="radioModalidad" value="recojo" checked disabled onchange="cambiarModalidadEntrega('recojo')">
              <span>🏬 Recojo en tienda <strong style="color:#00A650;">(¡Siempre gratis!)</strong></span>
            </label>
          <% } %>
        </div>

        <div id="contenedor-direccion" style="<%= deliveryHabilitado ? "" : "display:none;" %>">
          <label for="input-direccion" style="display:block; font-size:0.82rem; font-weight:700; color:#444; margin-bottom:5px;">
            Dirección de entrega
          </label>
          <input type="text" id="input-direccion" placeholder="Ej: Av. Arequipa 1234, Miraflores"
            style="width:100%; box-sizing:border-box; padding:10px 12px; border:1.5px solid #ddd; border-radius:8px; font-family:'Lato',sans-serif; font-size:0.9rem; margin-bottom:14px;">
        </div>

        <div id="aviso-recojo" style="<%= deliveryHabilitado ? "display:none;" : "" %> padding:10px 12px; background:#e8f4fd; border-radius:8px; font-size:0.82rem; color:#0b4d8c; margin-bottom:14px;">
          📍 <strong>Punto de recojo:</strong> <%= libreria.util.Html.escape(direccionTienda) %>
        </div>

        <label style="display:block; font-size:0.82rem; font-weight:700; color:#444; margin-bottom:8px;">
          Método de pago (simulado)
        </label>
        <input type="hidden" id="input-pago" value="">
        <div class="pago-metodos" id="pago-metodos">
          <div class="pago-card" data-valor="Tarjeta Visa" onclick="seleccionarPago(this)">
            <img src="images/visa.png" alt="Visa"><span>Visa</span>
          </div>
          <div class="pago-card" data-valor="Tarjeta Mastercard" onclick="seleccionarPago(this)">
            <img src="images/mastercard.png" alt="Mastercard"><span>Mastercard</span>
          </div>
          <div class="pago-card" data-valor="Yape" onclick="seleccionarPago(this)">
            <img src="images/yape.png" alt="Yape"><span>Yape</span>
          </div>
          <div class="pago-card" data-valor="Plin" onclick="seleccionarPago(this)">
            <img src="images/plin.png" alt="Plin"><span>Plin</span>
          </div>
          <div class="pago-card" data-valor="Transferencia BCP" onclick="seleccionarPago(this)">
            <img src="images/bcp.png" alt="BCP"><span>Transferencia BCP</span>
          </div>
          <div class="pago-card" data-valor="Efectivo contra entrega" onclick="seleccionarPago(this)">
            <img src="images/efectivo.png" alt="Efectivo"><span>Efectivo</span>
          </div>
        </div>
      </div>

      <button class="btn-comprar" onclick="realizarPedido()">
        <img src="images/check.png" class="icon-img" alt="Confirmar">
        Realizar pedido
      </button>

      <a href="index.jsp" style="display:block;text-align:center;margin-top:12px;color:#1259C3;font-size:0.88rem;font-weight:700;text-decoration:none;">
        ← Seguir comprando
      </a>
    </div>

  </div>

  <!-- FOOTER -->
  <footer class="footer">
    <p><strong><%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %></strong> | Lima, Perú &nbsp;|&nbsp; © 2026
      <br><small>Comprometidos con la diversidad y la reducción de desigualdades</small>
    </p>
  </footer>

  <script src="js/carrito.js"></script>
  <script>
    // Inicializar modalidad según configuración de tienda
    const DELIVERY_HABILITADO = <%= deliveryHabilitado %>;
    if (!DELIVERY_HABILITADO) {
      modalidadEntrega = 'recojo';
    }

    // ================================================================
    //  MENÚ DE CUENTA (dropdown "Hola, {nombre}")
    // ================================================================
    function toggleCuentaMenu(e) {
      e.stopPropagation();
      var menu = document.getElementById('cuenta-dropdown-menu');
      if (menu) menu.classList.toggle('show');
    }
    document.addEventListener('click', function() {
      var menu = document.getElementById('cuenta-dropdown-menu');
      if (menu) menu.classList.remove('show');
    });

    function seleccionarPago(el) {
      document.querySelectorAll('.pago-card').forEach(c => c.classList.remove('selected'));
      el.classList.add('selected');
      document.getElementById('input-pago').value = el.dataset.valor;
    }

    function realizarPedido() {
      const carrito = JSON.parse(localStorage.getItem(window.carritoStorageKey) || '[]');
      if (carrito.length === 0) {
        alert('Tu carrito está vacío.');
        return;
      }

      const inputDir = document.getElementById('input-direccion');
      const direccion = inputDir ? inputDir.value.trim() : '';
      const pago = document.getElementById('input-pago').value;

      if (modalidadEntrega === 'delivery' && !direccion) {
        alert('Por favor ingresa una dirección de entrega para el delivery.');
        if (inputDir) inputDir.focus();
        return;
      }
      if (!pago) {
        alert('Por favor selecciona un método de pago.');
        document.getElementById('pago-metodos').scrollIntoView({ behavior: 'smooth', block: 'center' });
        return;
      }

      // Totales calculados según reglas Semana 3A
      const totales = calcularTotales();

      const btn = document.querySelector('.btn-comprar');
      const btnHtmlOriginal = btn ? btn.innerHTML : null;
      if (btn) { btn.disabled = true; btn.innerHTML = 'Procesando...'; }

      // El pedido solo se confirma si el servidor lo guarda de verdad (verifica stock, tienda, cupón)
      guardarPedidoEnDB(carrito, direccion, pago, totales)
        .then(data => {
          if (data.ok) {
            localStorage.removeItem(window.carritoStorageKey);
            localStorage.removeItem(window.carritoStorageKey + ':solicitud');
            alert('¡Pedido realizado con éxito!\n\nNúmero: ' + data.id);
            window.location.href = 'pedidos.jsp';
          } else {
            if (data.error && data.error.toLowerCase().includes('iniciar sesión')) {
              alert(data.error);
              window.location.href = 'login.jsp';
              return;
            }
            alert('No se pudo completar el pedido:\n' + (data.error || 'Error desconocido.'));
            if (btn) { btn.disabled = false; btn.innerHTML = btnHtmlOriginal; }
          }
        })
        .catch(err => {
          console.error(err);
          alert('No se pudo conectar con el servidor. Verifica tu conexión e intenta de nuevo.');
          if (btn) { btn.disabled = false; btn.innerHTML = btnHtmlOriginal; }
        });
    }

    // Envía el carrito al servidor para registrar el pedido.
    // El servidor es autoritativo: consulta el precio real en BD e ignora precios del cliente.
    function guardarPedidoEnDB(carrito, direccion, pago, totales) {
      const params = new URLSearchParams();
      params.append('accion', 'guardarDB');
      const fingerprint = JSON.stringify([carrito.map(i => [i.id, i.qty]), modalidadEntrega, direccion, pago, cuponAplicado?.codigo || '']);
      let solicitud = JSON.parse(localStorage.getItem(window.carritoStorageKey + ':solicitud') || 'null');
      if (!solicitud || solicitud.fingerprint !== fingerprint) {
        solicitud = { id: crypto.randomUUID(), fingerprint };
        localStorage.setItem(window.carritoStorageKey + ':solicitud', JSON.stringify(solicitud));
      }
      params.append('solicitudId', solicitud.id);
      params.append('direccion', modalidadEntrega === 'recojo' ? '' : direccion);
      params.append('pago', pago || '');
      params.append('tipoEntrega', modalidadEntrega);
      if (cuponAplicado && cuponAplicado.codigo) {
        params.append('codigoPromo', cuponAplicado.codigo);
      }
      carrito.forEach(it => {
        if (!it.id) return;
        params.append('item_id', it.id);
        params.append('item_qty', it.qty);
      });

      return fetch('PedidoServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: params.toString()
      }).then(r => r.json());
    }
  </script>
  <%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
