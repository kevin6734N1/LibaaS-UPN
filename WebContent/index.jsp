<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="libreria.models.Tenant, libreria.util.TenantContext" %>
<%
  Tenant currentTenant = (Tenant) request.getAttribute("currentTenant");
  if (currentTenant == null) {
    currentTenant = TenantContext.getCurrentTenant();
  }
  String nombreTienda = (currentTenant != null) ? currentTenant.getNombre() : "Librería Brenda";
  String logoTienda = libreria.util.TenantBranding.logoUrl(currentTenant, request.getContextPath());
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title><%= libreria.util.Html.escape(nombreTienda) %> | Tienda Online</title>
  <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.0.2/dist/css/bootstrap.min.css" rel="stylesheet" integrity="sha384-EVSTQN3/azprG1Anm3QDgpJLIm9Nao0Yz1ztcQTwFspd3yD65VohhpuuCOmLASjC" crossorigin="anonymous">
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <style>
    .icon-img {
      width: 24px;
      height: 24px;
      vertical-align: middle;
    }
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
  </style>
  <%@ include file="/WEB-INF/jspf/tenant-theme.jspf" %>
</head>
<body>

  <!-- ===== NAVBAR ===== -->
  <nav class="navbar">
    <a href="index.jsp" class="logo">
      <img src="<%= logoTienda %>" data-tenant-logo class="icon-img" style="width:32px; height:32px; object-fit:contain;" alt="Logo">
      <%= libreria.util.Html.escape(nombreTienda) %>
    </a>

    <div class="search-bar">
      <input type="text" id="busqueda" placeholder="Buscar libros, cuadernos, útiles...">
      <button onclick="buscarProductos()">🔍</button>
    </div>

    <div class="accesibilidad-bar" style="margin-right:8px;">
      <label for="select-daltonismo" title="Accesibilidad universal ODS10">👁️ Daltonismo:</label>
      <select id="select-daltonismo" aria-label="Selector de adaptación para daltonismo">
        <option value="ninguno">Normal</option>
        <option value="protanopia">Protanopia</option>
        <option value="deuteranopia">Deuteranopia</option>
        <option value="tritanopia">Tritanopia</option>
      </select>
    </div>

    <div class="navbar-links">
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
        <a href="login.jsp">
          <img src="images/usuario.png" class="icon-img" alt="Cuenta"> Ingresar
        </a>
        <a href="registro.jsp">Registrarse</a>
      <% } %>
      <a href="carrito.jsp" class="btn-carrito" style="position:relative">
        <img src="images/carrito.png" class="icon-img" alt="Carrito">
        Carrito
        <span class="badge" id="carrito-badge">0</span>
      </a>
    </div>
  </nav>

  <!-- ===== CATEGORÍAS ===== -->
  <div class="categorias-bar">
    <a href="#" class="active" onclick="filtrar('todos')">
      <img src="images/todos.png" class="icon-img" alt=""> Todos
    </a>
    <a href="#" onclick="filtrar('libros')">
      <img src="images/libro-logo.png" class="icon-img" alt=""> Libros
    </a>
    <a href="#" onclick="filtrar('cuadernos')">
      <img src="images/productos.png" class="icon-img" alt=""> Cuadernos
    </a>
    <a href="#" onclick="filtrar('lapiceros')">
      <img src="images/tienda.png" class="icon-img" alt=""> Lapiceros
    </a>
    <a href="#" onclick="filtrar('mochilas')">
      <img src="images/mochila-silueta.png" class="icon-img" alt=""> Mochilas
    </a>
    <a href="#" onclick="filtrar('arte')">
      <img src="images/acuarelas.png" class="icon-img" alt=""> Arte
    </a>
    <a href="#" onclick="filtrar('oficina')">
      <img src="images/dashboard.png" class="icon-img" alt=""> Oficina
    </a>
  </div>

  <!-- ===== BANNER ===== -->
  <div class="banner">
    <div>
      <h1>¡Bienvenido a <%= libreria.util.Html.escape(nombreTienda) %>!</h1>
      <p>Encuentra todo para tus estudios y oficina con los mejores precios</p>
      <a href="#productos" class="btn-banner">Ver catálogo</a>
    </div>
  </div>

  <!-- ===== OFERTAS ===== -->
  <h2 class="seccion-titulo">🔥 Ofertas del día</h2>
  <div class="productos-grid" id="productos">
    <p id="productos-cargando" style="padding:40px;text-align:center;color:#666;grid-column:1/-1">
      Cargando productos...
    </p>
  </div>

  <!-- ===== FOOTER ===== -->
  <footer class="footer">
    <p><strong><%= libreria.util.Html.escape(nombreTienda) %></strong> | Lima, Perú &nbsp;|&nbsp; © 2026 Todos los derechos reservados</p>
    <p style="margin-top:6px; font-size:0.8rem;">Proyecto académico - IHC G2 | ISC</p>
  </footer>

  <script src="js/carrito.js"></script>
  <script>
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

    // ================================================================
    //  PRODUCTOS — cargados desde MySQL vía ProductoServlet
    //  (antes eran 10 tarjetas fijas escritas a mano en el HTML)
    // ================================================================
    function crearTarjetaProducto(p) {
      const card=document.createElement('div');card.className='producto-card';card.dataset.categoria=(p.categoria || '').toLowerCase();
      const wrap=document.createElement('div');wrap.className='img-wrap';
      const img=document.createElement('img');img.src=p.imagen || 'images/productos.png';img.alt=p.nombre;wrap.appendChild(img);card.appendChild(wrap);
      const info=document.createElement('div');info.className='info';card.appendChild(info);
      if(p.etiqueta) {const badge=document.createElement('span');badge.className='badge-oferta';badge.textContent=p.etiqueta;info.appendChild(badge);}
      const name=document.createElement('p');name.className='nombre';name.textContent=p.nombre;info.appendChild(name);
      const price=document.createElement('p');price.className='precio';price.textContent='S/ '+Number(p.precio).toFixed(2);info.appendChild(price);
      const shipping=document.createElement('p');shipping.className='envio';shipping.textContent='<%= currentTenant != null && currentTenant.isDeliveryActivo() ? "Delivery S/ 10; gratis desde S/ 40" : "Recojo en tienda gratis" %>';info.appendChild(shipping);
      const button=document.createElement('button');button.className='btn-agregar';button.textContent=p.stock>0?'+ Agregar al carrito':'Sin stock';button.disabled=p.stock<=0;
      button.addEventListener('click',()=>agregarCarrito(p.id,p.nombre,p.precio));info.appendChild(button);
      return card;
    }
    function cargarProductos() {
      var grid = document.getElementById('productos');

      fetch('ProductoServlet')
        .then(function(r) { return r.json(); })
        .then(function(data) {
          var activos = data.filter(function(p) { return p.activo; });

          grid.innerHTML = '';

          if (activos.length === 0) {
            grid.innerHTML = '<p style="padding:40px;text-align:center;color:#666;grid-column:1/-1">No hay productos disponibles por el momento.</p>';
            return;
          }

          activos.forEach(function(p) {
            grid.appendChild(crearTarjetaProducto(p));
          });
        })
        .catch(function(e) {
          console.error('Error cargando productos:', e);
          grid.innerHTML = '<p style="padding:40px;text-align:center;color:#c0392b;grid-column:1/-1">No se pudieron cargar los productos. Intenta recargar la página.</p>';
        });
    }

    document.addEventListener('DOMContentLoaded', cargarProductos);

    function filtrar(cat) {
      const cards = document.querySelectorAll('.producto-card');
      cards.forEach(c => {
        c.style.display = (cat === 'todos' || c.dataset.categoria === cat) ? '' : 'none';
      });
      document.querySelectorAll('.categorias-bar a').forEach(a => a.classList.remove('active'));
      event.target.classList.add('active');
    }

    function buscarProductos() {
      const q = document.getElementById('busqueda').value.toLowerCase();
      document.querySelectorAll('.producto-card').forEach(c => {
        const nombre = c.querySelector('.nombre').textContent.toLowerCase();
        c.style.display = nombre.includes(q) ? '' : 'none';
      });
    }

    document.getElementById('busqueda').addEventListener('keydown', e => {
      if (e.key === 'Enter') buscarProductos();
    });
  </script>
  <%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
