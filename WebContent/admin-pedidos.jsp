<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.*, libreria.dao.PedidoDAO, libreria.dao.ComprobanteDAO, libreria.models.Comprobante" %>
<%
  PedidoDAO pedidoDAO = new PedidoDAO();
  int limite = 20;
  int paginaActual = 1;

  try {
      paginaActual = Integer.parseInt(request.getParameter("pagina"));
  } catch (NumberFormatException e) {
      paginaActual = 1;
  }

  int totalPedidos = pedidoDAO.contarTotal();
  int totalPaginas = Math.max(1, (int) Math.ceil((double) totalPedidos / limite));

  paginaActual = Math.max(1, Math.min(paginaActual, totalPaginas));

  List<Map<String, Object>> pedidos =
      pedidoDAO.listarPaginado(paginaActual, limite);

  ComprobanteDAO comprobanteDAO = new ComprobanteDAO();
%>
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Pedidos | Panel Admin | <%= libreria.util.Html.escape(libreria.util.TenantContext.getCurrentTenant() != null ? libreria.util.TenantContext.getCurrentTenant().getNombre() : "LibaaS") %></title>
  <link rel="stylesheet" href="css/style.css">
  <style>
    .icon-img { width: 24px; height: 24px; vertical-align: middle; margin-right: 8px; }
    .form-estado { display: flex; gap: 6px; align-items: center; }
    .form-estado select {
      padding: 5px 8px; border-radius: 6px; border: 1.5px solid #ddd;
      font-family: 'Lato', sans-serif; font-size: 0.82rem;
    }
    .form-estado button {
      background: #1259C3; color: white; border: none; padding: 6px 12px;
      border-radius: 6px; font-size: 0.8rem; font-weight: 700; cursor: pointer;
      font-family: 'Lato', sans-serif;
    }
    .form-estado button:hover { background: #0d47a1; }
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

    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:24px;">
      <h2 style="font-family:'Nunito',sans-serif;font-weight:900;font-size:1.4rem;">
        Pedidos (<%= totalPedidos %>)
      </h2>
      <div style="display:flex;align-items:center;gap:10px;font-size:0.88rem;color:#555;">
        <span><img src="images/usuario.png" style="width:18px;height:18px;vertical-align:middle;margin-right:4px;" alt=""> <%= libreria.util.Html.escape(String.valueOf(session.getAttribute("adminNombre") != null ? session.getAttribute("adminNombre") : "Admin")) %></span>
        <span style="background:#1259C3;color:white;padding:4px 10px;border-radius:20px;font-size:0.75rem;font-weight:700;"><%= "VENDEDOR".equalsIgnoreCase((String) session.getAttribute("rol")) ? "VENDEDOR" : "ADMIN" %></span>
      </div>
    </div>

    <div class="admin-table-wrap">
      <table>
        <thead>
          <tr>
            <th>N° Pedido</th>
            <th>Cliente</th>
            <th>Fecha</th>
            <th>Dirección</th>
            <th>Pago</th>
            <th>Total</th>
            <th>Estado</th>
            <th>Comprobante</th>
            <th>Cambiar estado</th>
          </tr>
        </thead>
        <tbody>
          <% if (pedidos.isEmpty()) { %>
            <tr><td colspan="9" style="text-align:center;color:#888;padding:30px;">Todavía no hay pedidos registrados.</td></tr>
          <% } %>
          <% for (Map<String, Object> p : pedidos) {
               String estadoActual = String.valueOf(p.get("estado")); // PENDIENTE, CONFIRMADO, etc (mayusculas, como en la DB)
               String claseCss = estadoActual.toLowerCase();
               Comprobante comp = comprobanteDAO.buscarPorPedido(String.valueOf(p.get("id")));
          %>
          <tr>
            <td><strong><%= p.get("id") %></strong></td>
            <td><%= libreria.util.Html.escape(String.valueOf(p.get("cliente"))) %></td>
            <td><%= p.get("fecha") %></td>
            <td><%= libreria.util.Html.escape(String.valueOf(p.get("direccion"))) %></td>
            <td><%= libreria.util.Html.escape(String.valueOf(p.get("pago") != null ? p.get("pago") : "-")) %></td>
            <td>S/ <%= String.format("%.2f", (Double) p.get("total")) %></td>
            <td><span class="badge-estado estado-<%= claseCss %>"><%= estadoActual %></span></td>
            <td>
              <% if (comp != null) { %>
                <span style="font-size:0.78rem;color:#1259C3;font-weight:700;" title="Emitido por <%= libreria.util.Html.escape(comp.getAdministradorNombre() != null ? comp.getAdministradorNombre() : "—") %>">
                  <a href="ReciboServlet?idPedido=<%= p.get("id") %>" target="_blank"><%= comp.getNumeroCompleto() %> · PDF</a>
                </span>
              <% } else { %>
                <span style="font-size:0.78rem;color:#aaa;">— sin emitir —</span>
              <% } %>
            </td>
            <td>
              <form class="form-estado" method="post" action="PedidoServlet">
                <input type="hidden" name="accion" value="cambiarEstado">
                <input type="hidden" name="pagina" value="<%= paginaActual %>">
                <input type="hidden" name="idPedido" value="<%= p.get("id") %>">
                <input type="hidden" name="csrf" value="<%= libreria.util.Html.escape(libreria.util.Csrf.token(session)) %>">
                <select name="estado">
                  <option value="<%= estadoActual %>" selected><%= estadoActual %></option>
                  <% if (estadoActual.equals("PENDIENTE")) { %>
                  <option value="CONFIRMADO">Confirmar pago</option><option value="CANCELADO">Cancelar y devolver stock</option>
                  <% } else if (estadoActual.equals("CONFIRMADO")) { %>
                  <option value="ENVIADO">Enviado</option>
                  <% } else if (estadoActual.equals("ENVIADO")) { %>
                  <option value="ENTREGADO">Entregado</option>
                  <% } %>
                </select>
                <button type="submit">Guardar</button>
              </form>
            </td>
          </tr>
          <% } %>
        </tbody>
      </table>
    </div>

    <nav aria-label="Paginación de pedidos"
         style="display:flex;justify-content:center;align-items:center;gap:16px;margin-top:24px;flex-wrap:wrap;">

      <% if (paginaActual > 1) { %>
        <a href="admin-pedidos.jsp?pagina=<%= paginaActual - 1 %>"
           style="background:#1259C3;color:white;padding:8px 16px;border-radius:6px;text-decoration:none;">
          Anterior
        </a>
      <% } %>

      <span style="font-size:0.88rem;color:#555;">
        Página <%= paginaActual %> de <%= totalPaginas %>
        | <%= totalPedidos %> pedidos
      </span>

      <% if (paginaActual < totalPaginas) { %>
        <a href="admin-pedidos.jsp?pagina=<%= paginaActual + 1 %>"
           style="background:#1259C3;color:white;padding:8px 16px;border-radius:6px;text-decoration:none;">
          Siguiente
        </a>
      <% } %>

    </nav>

  </main>
</div>

<%@ include file="/WEB-INF/jspf/accesibilidad-script.jspf" %>
</body>
</html>
