package libreria.servlets;

import com.lowagie.text.DocumentException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.ComprobanteDAO;
import libreria.dao.PedidoDAO;
import libreria.dao.TenantDAO;
import libreria.models.Comprobante;
import libreria.models.Pedido;
import libreria.models.Tenant;
import libreria.util.ReciboPdfService;
import libreria.util.TenantContext;

import java.io.IOException;

/**
 * ReciboServlet - LibaaS
 * Descarga y visualización de recibos internos de compra en formato PDF.
 * Reglas de seguridad:
 * - Requiere sesión activa (cliente o admin/vendedor de la tienda).
 * - El recibo únicamente se encuentra disponible a partir del estado CONFIRMADO.
 * - Validación estricta de propiedad: un cliente solo puede descargar recibos de sus propios pedidos.
 * - Validación de tienda: un administrador/vendedor solo descarga pedidos de su propio tenant.
 */
@WebServlet(name = "ReciboServlet", urlPatterns = {"/recibo", "/ReciboServlet", "/recibo/*"})
public class ReciboServlet extends HttpServlet {

    private final PedidoDAO pedidoDAO;
    private final ComprobanteDAO comprobanteDAO;
    private final TenantDAO tenantDAO;

    public ReciboServlet() {
        this(new PedidoDAO(), new ComprobanteDAO(), new TenantDAO());
    }

    public ReciboServlet(PedidoDAO pedidoDAO, ComprobanteDAO comprobanteDAO, TenantDAO tenantDAO) {
        this.pedidoDAO = pedidoDAO;
        this.comprobanteDAO = comprobanteDAO;
        this.tenantDAO = tenantDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String idPedido = request.getParameter("idPedido");
        if (idPedido == null || idPedido.isBlank()) {
            String pathInfo = request.getPathInfo();
            if (pathInfo != null && pathInfo.length() > 1) {
                idPedido = pathInfo.substring(1);
            }
        }

        if (idPedido == null || idPedido.isBlank()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"idPedido requerido\"}");
            return;
        }

        Integer tenantId = TenantContext.resolverTenant(request);
        if (tenantId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Indica una tienda válida (contexto o sesión).\"}");
            return;
        }
        Pedido pedido = pedidoDAO.buscarPorId(tenantId, idPedido);
        if (pedido == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().print("{\"ok\":false,\"error\":\"Pedido no encontrado\"}");
            return;
        }

        // Control de acceso multi-tenant y propiedad
        String rol = (String) session.getAttribute("rol");
        Integer adminTenantId = (Integer) session.getAttribute("tenant_id");
        Integer clienteId = (Integer) session.getAttribute("clienteId");

        boolean esPersonalTienda = rol != null && ("ADMIN".equalsIgnoreCase(rol) || "VENDEDOR".equalsIgnoreCase(rol))
                && adminTenantId != null && adminTenantId == tenantId;

        boolean esCompradorDuenio = false;
        if (clienteId != null) {
            Integer duenioId = pedidoDAO.obtenerClienteId(tenantId, idPedido);
            esCompradorDuenio = (duenioId != null && duenioId.equals(clienteId));
        }

        if (!esPersonalTienda && !esCompradorDuenio) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().print("{\"ok\":false,\"error\":\"No tiene permiso para descargar este recibo\"}");
            return;
        }

        // Autorizar primero para no revelar el estado de pedidos ajenos.
        if (pedido.getEstado() == Pedido.Estado.PENDIENTE || pedido.getEstado() == Pedido.Estado.CANCELADO) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"El recibo de compra solo se emite para pedidos confirmados\"}");
            return;
        }

        Comprobante comprobante = comprobanteDAO.buscarPorPedido(tenantId, idPedido);
        Tenant tenant = tenantDAO.buscarPorId(tenantId);
        if (pedido.getTiendaHistorica()!=null) tenant=pedido.getTiendaHistorica();

        String numRecibo = comprobante != null ? comprobante.getNumeroCompleto() : (tenant != null ? tenant.getSerie() : "A001") + "-000000";

        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=\"recibo_" + numRecibo + ".pdf\"");

        try {
            ReciboPdfService.generarReciboPdf(tenant, pedido, comprobante, response.getOutputStream());
            response.getOutputStream().flush();
        } catch (DocumentException e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            e.printStackTrace();
        }
    }
}
