<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/jspf/superadmin-guard.jspf" %>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Librerías del sistema | LibaaS</title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <link rel="stylesheet" href="css/admin.css"><link rel="stylesheet" href="css/plataforma.css?v=20261012">
</head>
<body>
<div class="admin-layout">
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>
  <main class="admin-main plataforma" data-page="librerias">
    <header class="pl-topbar"><div><span class="pl-eyebrow">ADMINISTRACIÓN · SUPERADMIN</span><h1>Librerías del sistema</h1><p>Gestiona las tiendas registradas en LibaaS.</p></div>
      <a class="pl-button" href="<%= request.getContextPath() %>/registro-tienda.jsp">+ Crear librería</a>
    </header>
    <section class="pl-panel pl-toolbar" aria-label="Buscar librerías">
      <div class="pl-search"><label for="buscar">Buscar por nombre o dirección web</label><input id="buscar" type="search" placeholder="Ej. Horizonte o demo-a"></div>
      <div><label for="estado">Estado</label><select id="estado"><option value="todos">Todas</option><option value="activas">Activas</option><option value="inactivas">Desactivadas</option></select></div>
      <div><label for="plan">Plan</label><select id="plan"><option value="todos">Todos</option><option value="BASICO">Básico</option><option value="PLUS">Plus</option><option value="MAX">Max</option></select></div>
      <button class="pl-button secondary" id="actualizar" type="button">Actualizar</button>
    </section>
    <p id="librerias-aviso" class="pl-notice" role="status" aria-live="polite">Cargando librerías…</p>
    <section class="pl-panel"><div class="pl-section-title"><h2>Tiendas registradas</h2><span id="cantidad" class="pl-badge">—</span></div>
      <div class="admin-table-wrap"><table class="pl-table"><thead><tr><th>Librería</th><th>Plan</th><th>Estado</th><th>Registro</th><th>Acciones</th></tr></thead><tbody id="librerias-body"></tbody></table></div>
    </section>
    <p class="pl-footnote">Desactivar retira la tienda del acceso público y conserva sus datos. Cancela su cierre programado y revoca los permisos de soporte vigentes. Reactivar conserva el plan y su fecha de vencimiento.</p>
    <dialog id="estado-dialog" class="pl-dialog" aria-labelledby="dialog-title">
      <form id="estado-form">
        <h2 id="dialog-title">Cambiar estado</h2><p id="dialog-explicacion"></p>
        <p>Para confirmar, escribe el nombre exacto:</p><strong id="dialog-nombre"></strong>
        <label for="confirmar-nombre">Nombre de la librería</label><input id="confirmar-nombre" autocomplete="off" required>
        <p id="dialog-error" class="pl-error" role="alert"></p>
        <div class="pl-actions"><button type="button" class="pl-button secondary" id="cancelar">Cancelar</button><button type="submit" class="pl-button" id="confirmar" disabled>Confirmar</button></div>
      </form>
    </dialog>
  </main>
</div>
<script src="js/plataforma.js?v=20261012"></script>
<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body></html>
