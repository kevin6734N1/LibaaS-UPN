<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/jspf/superadmin-guard.jspf" %>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Reportes globales | LibaaS</title>
  <link rel="stylesheet" href="css/style.css">
  <%@ include file="/WEB-INF/jspf/accesibilidad-head.jspf" %>
  <link rel="stylesheet" href="css/admin.css"><link rel="stylesheet" href="css/plataforma.css?v=20261012">
</head>
<body>
<div class="admin-layout">
  <%@ include file="/WEB-INF/jspf/admin-sidebar.jspf" %>
  <main class="admin-main plataforma" data-page="reportes">
    <header class="pl-topbar">
      <div><span class="pl-eyebrow">VISTA GLOBAL · SUPERADMIN</span><h1>Reportes de la plataforma</h1><p>Una mirada general a las librerías, sus pedidos y ventas.</p></div>
      <a class="pl-button secondary" href="superadmin-librerias.jsp">Ver librerías</a>
    </header>
    <section class="pl-panel pl-toolbar" aria-label="Filtros del reporte">
      <div><label for="periodo">Período</label><select id="periodo"><option value="semana">Última semana</option><option value="mes" selected>Último mes</option><option value="anio">Último año</option></select></div>
      <div><label for="origen">Datos</label><select id="origen"><option value="real">Datos reales del sistema</option><option value="demo">Demostración para clase</option></select></div>
      <button class="pl-button" id="actualizar" type="button">Actualizar reporte</button>
    </section>
    <p id="reporte-aviso" class="pl-notice" role="status" aria-live="polite">Cargando datos…</p>
    <div id="reporte-contenido" hidden>
      <section class="pl-stats" aria-label="Resumen global">
        <article class="pl-stat"><span>Librerías registradas</span><strong id="stat-librerias">—</strong><small id="stat-activas">—</small></article>
        <article class="pl-stat"><span>Cuentas de clientes activas</span><strong id="stat-clientes">—</strong><small>Una cuenta por cada tienda donde se registró</small></article>
        <article class="pl-stat"><span>Pedidos del período</span><strong id="stat-pedidos">—</strong><small id="stat-ventas">—</small></article>
        <article class="pl-stat"><span>Ventas del período</span><strong id="stat-ingresos">—</strong><small>Pedidos con comprobante, sin cancelados</small></article>
      </section>
      <section class="pl-charts">
        <article class="pl-panel pl-sales"><h2>Ventas por día</h2><p>Importe total vendido en soles.</p><div id="chart-ventas" class="pl-chart"></div></article>
        <article class="pl-panel"><h2>Pedidos por estado</h2><p>Todos los pedidos del período elegido.</p><div id="chart-estados" class="pl-chart"></div></article>
        <article class="pl-panel"><h2>Librerías por plan</h2><p>Distribución actual, incluidas las desactivadas.</p><div id="chart-planes" class="pl-chart"></div></article>
      </section>
      <p class="pl-footnote">El período afecta pedidos y ventas. Las librerías y cuentas representan el estado actual. Los datos reales incluyen el historial de tiendas desactivadas; no se muestran datos personales de compradores.</p>
    </div>
  </main>
</div>
<script src="js/plataforma.js?v=20261012"></script>
<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body></html>
