<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Productos | <%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %> Admin</title>
  <link rel="stylesheet" href="css/style.css">
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; margin-right: 6px; }

    /* ===== LAYOUT ADMIN ===== */
    /* ===== TOPBAR ===== */
    .topbar {
      display: flex; justify-content: space-between; align-items: center;
      margin-bottom: 24px;
    }
    .topbar h2 { font-family: 'Nunito', sans-serif; font-weight: 900; font-size: 1.4rem; }
    .topbar-right { display: flex; align-items: center; gap: 10px; font-size: 0.88rem; color: #555; }
    .badge-admin {
      background: #1259C3; color: white; padding: 4px 10px;
      border-radius: 20px; font-size: 0.75rem; font-weight: 700;
    }

    /* ===== STATS ===== */
    .stats-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(160px,1fr)); gap: 14px; margin-bottom: 24px; }
    .stat-card  { background: white; border-radius: 8px; padding: 18px 20px; box-shadow: 0 2px 8px rgba(0,0,0,0.10); }
    .stat-card img { width: 40px; height: 40px; margin-bottom: 8px; }
    .stat-num   { font-family: 'Nunito', sans-serif; font-size: 1.9rem; font-weight: 900; color: #1259C3; }
    .stat-label { font-size: 0.80rem; color: #666; margin-top: 2px; }

    /* ===== BARRA DE HERRAMIENTAS ===== */
    .toolbar {
      display: flex; gap: 10px; align-items: center; flex-wrap: wrap;
      background: white; border-radius: 8px; padding: 14px 18px;
      box-shadow: 0 2px 8px rgba(0,0,0,0.08); margin-bottom: 18px;
    }
    .toolbar input[type=text] {
      flex: 1; min-width: 180px; padding: 9px 14px; border: 1.5px solid #e0e0e0;
      border-radius: 8px; font-family: 'Lato', sans-serif; font-size: 0.9rem; outline: none;
    }
    .toolbar input[type=text]:focus { border-color: #1259C3; }
    .toolbar select {
      padding: 9px 14px; border: 1.5px solid #e0e0e0; border-radius: 8px;
      font-family: 'Lato', sans-serif; font-size: 0.88rem; outline: none; background: white;
    }
    .btn-nuevo {
      background: #1259C3; color: white; border: none; padding: 10px 20px;
      border-radius: 8px; font-weight: 700; cursor: pointer;
      font-family: 'Lato', sans-serif; font-size: 0.9rem; white-space: nowrap;
      transition: background 0.18s; display: flex; align-items: center; gap: 6px;
    }
    .btn-nuevo:hover { background: #0a3e8f; }

    /* ===== TABLA ===== */
    .admin-table-wrap { background: white; border-radius: 8px; box-shadow: 0 2px 8px rgba(0,0,0,0.08); overflow: hidden; }
    .admin-table-wrap table { width: 100%; border-collapse: collapse; }
    .admin-table-wrap th {
      background: #F5F5F5; padding: 12px 16px; text-align: left;
      font-size: 0.78rem; font-weight: 700; text-transform: uppercase;
      letter-spacing: 0.5px; color: #666; white-space: nowrap;
    }
    .admin-table-wrap td { padding: 12px 16px; font-size: 0.88rem; border-bottom: 1px solid #F0F0F0; vertical-align: middle; }
    .admin-table-wrap tr:last-child td { border-bottom: none; }
    .admin-table-wrap tr:hover td { background: rgba(18,89,195,0.03); }

    .prod-thumb { width: 48px; height: 48px; object-fit: contain; border-radius: 6px; background: #F5F5F5; padding: 3px; }
    .prod-nombre { font-weight: 700; font-size: 0.9rem; }
    .prod-desc   { font-size: 0.78rem; color: #888; margin-top: 2px; }

    .badge-cat {
      padding: 3px 10px; border-radius: 12px; font-size: 0.75rem; font-weight: 700;
      background: #EEF2FF; color: #1259C3;
    }
    .badge-activo    { background: #D4EDDA; color: #155724; padding: 3px 10px; border-radius: 12px; font-size: 0.75rem; font-weight: 700; }
    .badge-inactivo  { background: #F8D7DA; color: #721c24; padding: 3px 10px; border-radius: 12px; font-size: 0.75rem; font-weight: 700; }
    .badge-stock-ok  { color: #00A650; font-weight: 700; }
    .badge-stock-low { color: #FFC107; font-weight: 700; }
    .badge-stock-out { color: #dc3545; font-weight: 700; }

    .btn-accion {
      border: none; padding: 5px 12px; border-radius: 6px; cursor: pointer;
      font-size: 0.78rem; font-weight: 700; font-family: 'Lato', sans-serif; transition: all 0.15s;
    }
    .btn-editar  { background: #EEF2FF; color: #1259C3; border: 1px solid #1259C3; }
    .btn-editar:hover  { background: #1259C3; color: white; }
    .btn-toggle  { background: #FFF3CD; color: #856404; border: 1px solid #FFC107; }
    .btn-toggle:hover  { background: #FFC107; color: white; }
    .btn-eliminar-tbl { background: #F8D7DA; color: #721c24; border: 1px solid #dc3545; }
    .btn-eliminar-tbl:hover { background: #dc3545; color: white; }

    .sin-resultados {
      text-align: center; padding: 50px 20px; color: #999;
      font-size: 0.9rem;
    }
    .sin-resultados img { width: 60px; opacity: 0.4; margin-bottom: 10px; display: block; margin-left: auto; margin-right: auto; }

    /* ===== MODAL ===== */
    .modal-overlay {
      display: none; position: fixed; inset: 0;
      background: rgba(0,0,0,0.5); z-index: 999;
      align-items: center; justify-content: center;
    }
    .modal-overlay.open { display: flex; }
    .modal-box {
      background: white; border-radius: 12px; padding: 28px;
      width: 90%; max-width: 560px; max-height: 90vh; overflow-y: auto;
      box-shadow: 0 10px 40px rgba(0,0,0,0.25); animation: fadeUp 0.2s ease;
    }
    @keyframes fadeUp {
      from { opacity:0; transform:translateY(20px); }
      to   { opacity:1; transform:translateY(0); }
    }
    .modal-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 22px; }
    .modal-header h3 { font-family: 'Nunito', sans-serif; font-weight: 900; font-size: 1.2rem; }
    .btn-cerrar { background: none; border: none; font-size: 1.4rem; cursor: pointer; color: #666; line-height: 1; }

    .form-group { margin-bottom: 16px; }
    .form-group label { display: block; font-size: 0.83rem; font-weight: 700; margin-bottom: 6px; color: #444; }
    .form-group input, .form-group select, .form-group textarea {
      width: 100%; padding: 10px 14px; border: 1.5px solid #e0e0e0; border-radius: 8px;
      font-family: 'Lato', sans-serif; font-size: 0.9rem; outline: none;
      transition: border-color 0.18s; box-sizing: border-box;
    }
    .form-group input:focus, .form-group select:focus, .form-group textarea:focus { border-color: #1259C3; }
    .form-group textarea { resize: vertical; min-height: 70px; }
    .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }

    .preview-img {
      width: 80px; height: 80px; object-fit: contain;
      border-radius: 8px; background: #F5F5F5; padding: 6px;
      border: 1.5px dashed #e0e0e0; display: block; margin-bottom: 8px;
    }

    .modal-footer { display: flex; justify-content: flex-end; gap: 10px; margin-top: 24px; padding-top: 18px; border-top: 1px solid #e0e0e0; }
    .btn-guardar {
      background: #1259C3; color: white; border: none; padding: 11px 26px;
      border-radius: 8px; font-weight: 700; cursor: pointer; font-family: 'Lato', sans-serif; font-size: 0.9rem;
    }
    .btn-guardar:hover { background: #0a3e8f; }
    .btn-cancelar-modal {
      background: none; border: 1.5px solid #e0e0e0; color: #555; padding: 11px 20px;
      border-radius: 8px; font-weight: 700; cursor: pointer; font-family: 'Lato', sans-serif; font-size: 0.9rem;
    }
    .btn-cancelar-modal:hover { border-color: #999; }

    .alert-toast {
      position: fixed; bottom: 24px; right: 24px; padding: 14px 22px;
      border-radius: 10px; font-weight: 700; font-size: 0.9rem; z-index: 9999;
      box-shadow: 0 4px 16px rgba(0,0,0,0.2); opacity: 0; transition: opacity 0.3s;
      pointer-events: none;
    }
    .alert-toast.show { opacity: 1; }
    .toast-ok  { background: #D4EDDA; color: #155724; }
    .toast-err { background: #F8D7DA; color: #721c24; }

    .contador-tabla { font-size: 0.82rem; color: #666; margin-left: auto; }

    @media (max-width: 768px) {
      .form-row { grid-template-columns: 1fr; }
    }
  </style>
  <link rel="stylesheet" href="css/admin.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
</head>
<body>
<div class="admin-layout">

  <!-- ===== SIDEBAR ===== -->
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>

  <!-- ===== MAIN ===== -->
  <main class="admin-main">

    <!-- Topbar -->
    <div class="topbar">
      <h2>
        <img src="images/productos.png" style="width:28px;height:28px;vertical-align:middle;margin-right:8px;" alt="">
        Catalogo de Productos
      </h2>
      <div class="topbar-right">
        <img src="images/usuario.png" style="width:28px;height:28px;" alt="">
        <span><%= libreria.util.Html.escape(String.valueOf(session.getAttribute("adminNombre") != null ? session.getAttribute("adminNombre") : "Admin")) %></span>
        <span class="badge-admin"><%= "VENDEDOR".equalsIgnoreCase((String) session.getAttribute("rol")) ? "VENDEDOR" : "ADMIN" %></span>
      </div>
    </div>

    <!-- Stats -->
    <div class="stats-grid">
      <div class="stat-card">
        <img src="images/productos.png" alt="">
        <div class="stat-num" id="stat-total">10</div>
        <div class="stat-label">Total productos</div>
      </div>
      <div class="stat-card">
        <img src="images/check.png" alt="">
        <div class="stat-num" id="stat-activos" style="color:#00A650;">9</div>
        <div class="stat-label">Productos activos</div>
      </div>
      <div class="stat-card">
        <img src="images/pendiente.png" alt="">
        <div class="stat-num" id="stat-stock-bajo" style="color:#FFC107;">2</div>
        <div class="stat-label">Stock bajo (menos de 5)</div>
      </div>
      <div class="stat-card">
        <img src="images/ventas.png" alt="">
        <div class="stat-num" id="stat-categorias" style="color:#1259C3;">6</div>
        <div class="stat-label">Categorias</div>
      </div>
    </div>

    <!-- Toolbar -->
    <div class="toolbar">
      <input type="text" id="buscador"
             placeholder="Buscar producto por nombre..."
             oninput="aplicarFiltros()">

      <select id="filtro-cat" onchange="aplicarFiltros()">
        <option value="">Todas las categorias</option>
        <option value="Libros">Libros</option>
        <option value="Cuadernos">Cuadernos</option>
        <option value="Lapiceros">Lapiceros</option>
        <option value="Mochilas">Mochilas</option>
        <option value="Arte">Arte</option>
        <option value="Oficina">Oficina</option>
      </select>

      <select id="filtro-estado" onchange="aplicarFiltros()">
        <option value="">Todos los estados</option>
        <option value="activo">Activo</option>
        <option value="inactivo">Inactivo</option>
      </select>

      <span class="contador-tabla" id="contador-tabla"></span>

      <button class="btn-nuevo" onclick="abrirModalNuevo()">
        &#43; Nuevo producto
      </button>
    </div>

    <!-- Tabla -->
    <div class="admin-table-wrap">
      <table>
        <thead>
          <tr>
            <th style="width:56px;">Imagen</th>
            <th>Producto</th>
            <th>Categoria</th>
            <th>Precio</th>
            <th>Stock</th>
            <th>Estado</th>
            <th style="width:180px;">Acciones</th>
          </tr>
        </thead>
        <tbody id="tbody-productos">
          <tr><td colspan="7" style="text-align:center;padding:30px;color:#999;">Cargando...</td></tr>
        </tbody>
      </table>
    </div>

    <!-- Paginacion de productos -->
    <nav aria-label="Paginacion de productos"
         style="display:flex;justify-content:center;align-items:center;gap:15px;margin:20px 0;flex-wrap:wrap;">

      <button type="button" id="btn-anterior"
              class="btn-accion btn-editar"
              onclick="cambiarPagina(-1)" disabled>
        Anterior
      </button>

      <span id="info-pagina" aria-live="polite">
        Cargando...
      </span>

      <button type="button" id="btn-siguiente"
              class="btn-accion btn-editar"
              onclick="cambiarPagina(1)" disabled>
        Siguiente
      </button>

    </nav>

  </main>
</div>

<!-- ===== MODAL AGREGAR / EDITAR ===== -->
<div class="modal-overlay" id="modal-prod" onclick="cerrarModalClick(event)">
  <div class="modal-box">
    <div class="modal-header">
      <h3 id="modal-titulo">Nuevo Producto</h3>
      <button class="btn-cerrar" onclick="cerrarModal()">&#10005;</button>
    </div>

    <!-- Preview imagen -->
    <div style="text-align:center;margin-bottom:16px;">
      <img id="preview-img" class="preview-img" src="images/productos.png" alt="Preview">
      <div style="font-size:0.78rem;color:#888;">Vista previa de imagen</div>
    </div>

    <!-- Formulario -->
    <div class="form-group">
      <label>Nombre del producto *</label>
      <input type="text" id="f-nombre" placeholder="Ej: Pack Libros Escolares 2026" oninput="validarCampo('f-nombre')">
    </div>
    <div class="form-group">
      <label>Descripcion</label>
      <textarea id="f-descripcion" placeholder="Descripcion breve del producto..."></textarea>
    </div>
    <div class="form-row">
      <div class="form-group">
        <label>Categoria *</label>
        <select id="f-categoria" onchange="validarCampo('f-categoria')">
          <option value="">-- Seleccionar --</option>
          <option value="Libros">Libros</option>
          <option value="Cuadernos">Cuadernos</option>
          <option value="Lapiceros">Lapiceros</option>
          <option value="Mochilas">Mochilas</option>
          <option value="Arte">Arte</option>
          <option value="Oficina">Oficina</option>
        </select>
      </div>
      <div class="form-group">
        <label>Precio (S/) *</label>
        <input type="number" id="f-precio" placeholder="0.00" min="0" step="0.10" oninput="validarCampo('f-precio')">
      </div>
    </div>
    <div class="form-row">
      <div class="form-group">
        <label>Stock inicial *</label>
        <input type="number" id="f-stock" placeholder="0" min="0" oninput="validarCampo('f-stock')">
      </div>
      <div class="form-group">
        <label for="f-archivo-imagen">Imagen del producto (JPG, PNG, WebP o AVIF; hasta 5 MB)</label>
        <input type="file" id="f-archivo-imagen" accept="image/png,image/jpeg,image/webp,image/avif,.png,.jpg,.jpeg,.webp,.avif" onchange="previewArchivo(this.files[0])">
        <div id="drop-imagen" style="border:2px dashed #a8b7ca;padding:12px;border-radius:8px;margin:8px 0;color:#556;">Arrastra una imagen aquí</div>
        <div id="estado-imagen" role="status" style="font-size:0.8rem;color:#556;margin-bottom:8px;">WebP y AVIF se convierten automáticamente a PNG.</div>
        <label for="f-imagen">Imagen actual</label>
        <input type="text" id="f-imagen" placeholder="images/productos/nombre.png" oninput="actualizarPreview()">
      </div>
    </div>
    <div class="form-group">
      <label>Etiqueta especial</label>
      <select id="f-etiqueta">
        <option value="">Sin etiqueta</option>
        <option value="NUEVO">NUEVO</option>
        <option value="OFERTA">OFERTA</option>
        <option value="HOT">HOT</option>
        <option value="30% OFF">30% OFF</option>
        <option value="15% OFF">15% OFF</option>
      </select>
    </div>

    <div id="msg-modal" style="display:none;padding:10px 14px;border-radius:8px;font-size:0.85rem;font-weight:600;margin-bottom:8px;"></div>

    <div class="modal-footer">
      <button class="btn-cancelar-modal" onclick="cerrarModal()">Cancelar</button>
      <button class="btn-guardar" id="btn-guardar-producto" onclick="guardarProducto()">
        <img src="images/check.png" style="width:16px;height:16px;vertical-align:middle;filter:brightness(10);margin-right:4px;" alt="">
        Guardar producto
      </button>
    </div>
  </div>
</div>

<!-- Toast notificacion -->
<div class="alert-toast" id="toast"></div>

<script src="js/imagen-producto.js"></script>
<script>
  function escHTML(value) { const node=document.createElement('span'); node.textContent=value || ''; return node.innerHTML; }
  // ================================================================
  //  DATOS DEMO — reemplazar por fetch a ProductoServlet cuando
  //  este conectado a MySQL
  //  Estructura compatible con Producto.java:
  //  { id, nombre, descripcion, precio, stock, categoria, imagen, activo, etiqueta }
  // ================================================================
  var productos = [];
  var nextId = 11;
  var editandoId = null;

  var paginaActual = 1;
  var totalPaginas = 1;
  var totalFiltrados = 0;
  var limitePagina = 20;

  var solicitudActual = 0;
  var temporizadorBusqueda = null;
  var cargandoProductos = false;

  var estadisticas = {
    total: 0,
    activos: 0,
    stockBajo: 0,
    categorias: 0
  };

  // ================================================================
  //  STATS GLOBALES
  // ================================================================
  function actualizarStats() {
    document.getElementById('stat-total').textContent =
      estadisticas.total;

    document.getElementById('stat-activos').textContent =
      estadisticas.activos;

    document.getElementById('stat-stock-bajo').textContent =
      estadisticas.stockBajo;

    document.getElementById('stat-categorias').textContent =
      estadisticas.categorias;
  }

  // ================================================================
  //  PAGINACION
  // ================================================================
  function actualizarPaginacion() {
    document.getElementById('info-pagina').textContent =
      'Pagina ' + paginaActual + ' de ' + totalPaginas;

    document.getElementById('btn-anterior').disabled =
      cargandoProductos || paginaActual <= 1;

    document.getElementById('btn-siguiente').disabled =
      cargandoProductos || paginaActual >= totalPaginas;
  }

  function cambiarPagina(direccion) {
    if (cargandoProductos) return;

    var nuevaPagina = paginaActual + direccion;

    if (nuevaPagina >= 1 && nuevaPagina <= totalPaginas) {
      recargarProductos(nuevaPagina);
    }
  }

  function aplicarFiltros() {
    clearTimeout(temporizadorBusqueda);

    solicitudActual++;
    cargandoProductos = true;
    actualizarPaginacion();

    temporizadorBusqueda = setTimeout(function() {
      recargarProductos(1);
    }, 300);
  }

  // ================================================================
  //  RENDER TABLA
  // ================================================================
  function renderTabla() {
    var tbody = document.getElementById('tbody-productos');
    var contador = document.getElementById('contador-tabla');

    var lista = productos.slice();

    var inicio = lista.length === 0
      ? 0
      : (paginaActual - 1) * limitePagina + 1;

    var fin = lista.length === 0
      ? 0
      : inicio + lista.length - 1;

    contador.textContent =
      'Mostrando ' + inicio + '-' + fin +
      ' de ' + totalFiltrados + ' productos';

    if (lista.length === 0) {
      tbody.innerHTML = '<tr><td colspan="7"><div class="sin-resultados">' +
        '<img src="images/empty.png" alt=""><br>No se encontraron productos</div></td></tr>';
      return;
    }

    var html = '';
    for (var i = 0; i < lista.length; i++) {
      var p = lista[i];

      var stockHtml = '';
      if (p.stock === 0)    stockHtml = '<span class="badge-stock-out">Sin stock</span>';
      else if (p.stock < 5) stockHtml = '<span class="badge-stock-low">&#9888; ' + p.stock + ' unid.</span>';
      else                  stockHtml = '<span class="badge-stock-ok">&#10003; ' + p.stock + ' unid.</span>';

      var estadoHtml = p.activo
        ? '<span class="badge-activo">Activo</span>'
        : '<span class="badge-inactivo">Inactivo</span>';

      var toggleTxt = p.activo ? 'Desactivar' : 'Activar';

      html +=
        '<tr>' +
          '<td><img src="' + p.imagen + '" class="prod-thumb" alt="' + p.nombre + '" onerror="this.src=\'images/productos.png\'"></td>' +
          '<td>' +
            '<div class="prod-nombre">' + escHTML(p.nombre) + '</div>' +
            '<div class="prod-desc">' + escHTML(p.descripcion || '') + '</div>' +
            (p.etiqueta ? '<span style="background:#FFE600;color:#333;padding:2px 8px;border-radius:10px;font-size:0.7rem;font-weight:700;margin-top:4px;display:inline-block;">' + escHTML(p.etiqueta) + '</span>' : '') +
          '</td>' +
          '<td><span class="badge-cat">' + p.categoria + '</span></td>' +
          '<td><strong style="font-family:Nunito,sans-serif;font-size:1rem;">S/ ' + p.precio.toFixed(2) + '</strong></td>' +
          '<td>' + stockHtml + '</td>' +
          '<td>' + estadoHtml + '</td>' +
          '<td>' +
            '<div style="display:flex;gap:5px;flex-wrap:wrap;">' +
              '<button class="btn-accion btn-editar" onclick="abrirModalEditar(' + p.id + ')">&#9998; Editar</button>' +
              '<button class="btn-accion btn-toggle" onclick="toggleActivo(' + p.id + ')">' + toggleTxt + '</button>' +
              '<button class="btn-accion btn-eliminar-tbl" onclick="eliminarProducto(' + p.id + ')">&#128465;</button>' +
            '</div>' +
          '</td>' +
        '</tr>';
    }
    tbody.innerHTML = html;
  }

  // ================================================================
  //  MODAL — NUEVO
  // ================================================================
  function abrirModalNuevo() {
    editandoId = null;
    document.getElementById('modal-titulo').textContent = 'Nuevo Producto';
    limpiarFormulario();
    document.getElementById('modal-prod').classList.add('open');
  }

  // ================================================================
  //  MODAL — EDITAR
  // ================================================================
  function abrirModalEditar(id) {
    var p = buscarPorId(id);
    if (!p) return;
    editandoId = id;
    limpiarArchivoImagen();
    document.getElementById('modal-titulo').textContent = 'Editar Producto';
    document.getElementById('f-nombre').value      = p.nombre;
    document.getElementById('f-descripcion').value = p.descripcion || '';
    document.getElementById('f-categoria').value   = p.categoria;
    document.getElementById('f-precio').value      = p.precio;
    document.getElementById('f-stock').value       = p.stock;
    document.getElementById('f-imagen').value      = p.imagen;
    document.getElementById('f-etiqueta').value    = p.etiqueta || '';
    document.getElementById('preview-img').src     = p.imagen || 'images/productos.png';
    document.getElementById('msg-modal').style.display = 'none';
    document.getElementById('modal-prod').classList.add('open');
  }

  // ================================================================
  //  GUARDAR (nuevo o editar)
  // ================================================================
  var guardandoProducto = false;
  async function guardarProducto() {
    if (guardandoProducto) return;
    var nombre    = document.getElementById('f-nombre').value.trim();
    var desc      = document.getElementById('f-descripcion').value.trim();
    var categoria = document.getElementById('f-categoria').value;
    var precio    = parseFloat(document.getElementById('f-precio').value);
    var stock     = parseInt(document.getElementById('f-stock').value);
    var imagen    = document.getElementById('f-imagen').value.trim() || 'images/productos.png';
    var etiqueta  = document.getElementById('f-etiqueta').value;

    if (!nombre)                      { mostrarMsgModal('El nombre es obligatorio.', 'error'); return; }
    if (!categoria)                   { mostrarMsgModal('Selecciona una categoria.', 'error'); return; }
    if (isNaN(precio) || precio < 0)  { mostrarMsgModal('Precio invalido.', 'error'); return; }
    if (isNaN(stock)  || stock < 0)   { mostrarMsgModal('Stock invalido.', 'error'); return; }

    var accion = (editandoId !== null) ? 'editar' : 'crear';
    var cuerpo = 'accion=' + accion
               + '&nombre='      + encodeURIComponent(nombre)
               + '&descripcion=' + encodeURIComponent(desc)
               + '&categoria='   + encodeURIComponent(categoria)
               + '&precio='      + precio
               + '&stock='       + stock
               + '&imagen='      + encodeURIComponent(imagen)
               + '&etiqueta='    + encodeURIComponent(etiqueta);

    if (editandoId !== null) {
      cuerpo += '&id=' + editandoId;
    }

    guardandoProducto = true;
    document.getElementById('btn-guardar-producto').disabled = true;
    try {
        const file = await imagenPreparacion;
        if (document.getElementById('f-archivo-imagen').files.length && !file) {
          mostrarMsgModal(imagenError || 'Selecciona una imagen válida.', 'error');
          return;
        }
        const formData = new FormData();
        new URLSearchParams(cuerpo).forEach((v,k) => formData.append(k,v));
        if (file) formData.append('archivoImagen', file);
        const response = await fetch('ProductoServlet', {method: 'POST', body: formData});
        const data = await response.json();
        if (!data.ok) {
          mostrarMsgModal(data.error || 'No se pudo guardar el producto.', 'error');
          return;
        }
        cerrarModal();
        mostrarToast(accion === 'crear' ? 'Producto agregado correctamente' : 'Producto actualizado correctamente', 'ok');
        recargarProductos();
    } catch (_) {
        mostrarMsgModal('Error de conexion con el servidor.', 'error');
    } finally {
        guardandoProducto = false;
        document.getElementById('btn-guardar-producto').disabled = false;
    }
  }

  // ================================================================
  //  TOGGLE ACTIVO / INACTIVO
  // ================================================================
  function toggleActivo(id) {
    fetch('ProductoServlet', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: 'accion=toggleActivo&id=' + id
    })
      .then(function(r) { return r.json(); })
      .then(function(data) {
        if (data.ok) {
          recargarProductos();
        } else {
          mostrarToast('No se pudo cambiar el estado.', 'err');
        }
      })
      .catch(function() { mostrarToast('Error de conexion.', 'err'); });
  }

  // ================================================================
  //  ELIMINAR
  // ================================================================
  function eliminarProducto(id) {
    var p = buscarPorId(id);
    if (!p) return;
    if (!confirm('Eliminar "' + p.nombre + '"? Esta accion no se puede deshacer.')) return;

    fetch('ProductoServlet', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: 'accion=eliminar&id=' + id
    })
      .then(function(r) { return r.json(); })
      .then(function(data) {
        if (data.ok) {
          mostrarToast('Producto eliminado', 'ok');
          recargarProductos();
        } else {
          mostrarToast('No se pudo eliminar el producto.', 'err');
        }
      })
      .catch(function() { mostrarToast('Error de conexion.', 'err'); });
  }

  // ================================================================
  //  RECARGAR DESDE BD
  // ================================================================
  function recargarProductos(pagina) {

    clearTimeout(temporizadorBusqueda);

    var paginaSolicitada =
      typeof pagina === 'number' ? pagina : paginaActual;

    var numeroSolicitud = ++solicitudActual;

    cargandoProductos = true;
    actualizarPaginacion();

    var parametros = new URLSearchParams();

    parametros.set('pagina', paginaSolicitada);
    parametros.set(
      'busqueda',
      document.getElementById('buscador').value.trim()
    );
    parametros.set(
      'categoria',
      document.getElementById('filtro-cat').value
    );
    parametros.set(
      'estado',
      document.getElementById('filtro-estado').value
    );

    fetch('ProductoServlet?' + parametros.toString(), {
      cache: 'no-store'
    })
      .then(function(r) {
        if (!r.ok) {
          throw new Error('Error HTTP ' + r.status);
        }
        return r.json();
      })
      .then(function(data) {

        if (numeroSolicitud !== solicitudActual) return;

        if (!Array.isArray(data.productos)) {
          throw new Error('Respuesta de productos invalida');
        }

        productos = data.productos;
        paginaActual = data.pagina;
        totalPaginas = data.totalPaginas;
        totalFiltrados = data.totalFiltrados;
        limitePagina = data.limite;
        estadisticas = data.estadisticas;

        for (var i = 0; i < productos.length; i++) {
          if (!productos[i].etiqueta) {
            productos[i].etiqueta = '';
          }

          if (!productos[i].descripcion) {
            productos[i].descripcion = '';
          }

          if (!productos[i].imagen) {
            productos[i].imagen = 'images/productos.png';
          }
        }

        renderTabla();
        actualizarStats();

      })
      .catch(function(e) {

        if (numeroSolicitud !== solicitudActual) return;

        console.error('Error recargando productos:', e);

        productos = [];
        totalFiltrados = 0;
        paginaActual = 1;
        totalPaginas = 1;

        document.getElementById('tbody-productos').innerHTML =
          '<tr><td colspan="7" style="text-align:center;padding:30px;">' +
          'No se pudieron cargar los productos. Intenta nuevamente.' +
          '</td></tr>';

        document.getElementById('contador-tabla').textContent =
          'Error de carga';

        mostrarToast('No se pudieron cargar los productos.', 'err');

      })
      .finally(function() {

        if (numeroSolicitud === solicitudActual) {
          cargandoProductos = false;
          actualizarPaginacion();
        }

      });
  }

  // ================================================================
  //  HELPERS
  // ================================================================
  function buscarPorId(id) {
    for (var i = 0; i < productos.length; i++) {
      if (productos[i].id === id) return productos[i];
    }
    return null;
  }

  function limpiarFormulario() {
    limpiarArchivoImagen();
    document.getElementById('f-nombre').value      = '';
    document.getElementById('f-descripcion').value = '';
    document.getElementById('f-categoria').value   = '';
    document.getElementById('f-precio').value      = '';
    document.getElementById('f-stock').value       = '';
    document.getElementById('f-imagen').value      = '';
    document.getElementById('f-etiqueta').value    = '';
    document.getElementById('preview-img').src     = 'images/productos.png';
    document.getElementById('msg-modal').style.display = 'none';
  }

  function actualizarPreview() {
    var ruta = document.getElementById('f-imagen').value.trim();
    document.getElementById('preview-img').src = ruta || 'images/productos.png';
  }

  function validarCampo(id) {
    var el = document.getElementById(id);
    el.style.borderColor = el.value.trim() ? '#00A650' : '#dc3545';
  }

  function mostrarMsgModal(txt, tipo) {
    var m = document.getElementById('msg-modal');
    m.textContent = txt;
    m.style.display = '';
    m.style.background = tipo === 'error' ? '#F8D7DA' : '#D4EDDA';
    m.style.color      = tipo === 'error' ? '#721c24' : '#155724';
  }

  function cerrarModal() {
    document.getElementById('modal-prod').classList.remove('open');
  }
  function cerrarModalClick(e) {
    if (e.target.id === 'modal-prod') cerrarModal();
  }

  function mostrarToast(txt, tipo) {
    var t = document.getElementById('toast');
    t.textContent = txt;
    t.className = 'alert-toast show ' + (tipo === 'ok' ? 'toast-ok' : 'toast-err');
    clearTimeout(window._toastTimer);
    window._toastTimer = setTimeout(function(){ t.className = 'alert-toast'; }, 3000);
  }

//================================================================
//INIT - CARGAR DESDE MYSQL
//================================================================

recargarProductos(1);
</script>
<script>
  function escHTML(value) { const node=document.createElement('span'); node.textContent=value || ''; return node.innerHTML; }
let imagenPreparacion = Promise.resolve(null);
let imagenError = null;
let imagenVersion = 0;
let imagenPreviewUrl = null;
function limpiarArchivoImagen() {
  imagenVersion++;
  imagenPreparacion = Promise.resolve(null);
  imagenError = null;
  document.getElementById('f-archivo-imagen').value = '';
  document.getElementById('estado-imagen').textContent = 'WebP y AVIF se convierten automáticamente a PNG.';
  if (imagenPreviewUrl) URL.revokeObjectURL(imagenPreviewUrl);
  imagenPreviewUrl = null;
}
function previewArchivo(file) {
  const version = ++imagenVersion;
  imagenError = null;
  if (imagenPreviewUrl) URL.revokeObjectURL(imagenPreviewUrl);
  imagenPreviewUrl = null;
  document.getElementById('msg-modal').style.display = 'none';
  document.getElementById('estado-imagen').textContent = file ? 'Preparando imagen...' : 'WebP y AVIF se convierten automáticamente a PNG.';
  imagenPreparacion = file ? ImagenProducto.preparar(file).then(resultado => {
    if (version !== imagenVersion) return null;
    imagenPreviewUrl = URL.createObjectURL(resultado.archivo);
    document.getElementById('preview-img').src = imagenPreviewUrl;
    document.getElementById('estado-imagen').textContent = resultado.convertido
      ? 'Imagen ' + resultado.formatoOriginal.toUpperCase() + ' convertida a PNG. Lista para guardar.'
      : 'Imagen lista para guardar.';
    return resultado.archivo;
  }).catch(error => {
    if (version !== imagenVersion) return null;
    imagenError = error.message;
    document.getElementById('estado-imagen').textContent = 'No se pudo preparar la imagen.';
    document.getElementById('preview-img').src = document.getElementById('f-imagen').value.trim() || 'images/productos.png';
    mostrarMsgModal(imagenError, 'error');
    return null;
  }) : Promise.resolve(null);
}
const dropImagen=document.getElementById('drop-imagen');
dropImagen.addEventListener('dragover',e=>e.preventDefault());
dropImagen.addEventListener('drop',e=>{
  e.preventDefault();
  if (e.dataTransfer.files.length !== 1) { mostrarMsgModal('Arrastra una sola imagen.', 'error'); return; }
  const input=document.getElementById('f-archivo-imagen');
  input.files=e.dataTransfer.files;
  previewArchivo(input.files[0]);
});
</script>
<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
