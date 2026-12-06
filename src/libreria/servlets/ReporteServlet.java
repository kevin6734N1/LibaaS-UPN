package libreria.servlets;

import com.lowagie.text.DocumentException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.PedidoDAO;
import libreria.dao.SoporteDAO;
import libreria.dao.TenantDAO;
import libreria.models.PermisoSoporte;
import libreria.models.Tenant;
import libreria.util.ReportePdfService;

import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * ReporteServlet - LibaaS (Semana 3B)
 * Manejo de reportes de tienda (JSON y PDF) y reporte global consolidado para SuperAdmin.
 *
 * Endpoints:
 * - GET /ReporteServlet?periodo=semana|mes|trimestre|anio[&accion=pdf]
 * - GET /ReporteServlet?accion=global|pdf_global (SuperAdmin)
 * - GET /ReporteServlet?accion=tienda&tenant_id=X (SuperAdmin con permiso de soporte activo)
 */
@WebServlet(urlPatterns = {"/ReporteServlet", "/reporte"})
public class ReporteServlet extends HttpServlet {

    private final PedidoDAO pedidoDAO;
    private final TenantDAO tenantDAO;
    private final SoporteDAO soporteDAO;

    public ReporteServlet() {
        this(new PedidoDAO(), new TenantDAO(), new SoporteDAO());
    }

    public ReporteServlet(PedidoDAO pedidoDAO, TenantDAO tenantDAO, SoporteDAO soporteDAO) {
        this.pedidoDAO = pedidoDAO;
        this.tenantDAO = tenantDAO;
        this.soporteDAO = soporteDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("rol") == null) {
            enviarError(response, HttpServletResponse.SC_UNAUTHORIZED, "No autenticado");
            return;
        }

        String rol = (String) session.getAttribute("rol");
        if ("VENDEDOR".equalsIgnoreCase(rol)) {
            enviarError(response, HttpServletResponse.SC_FORBIDDEN, "Acceso denegado a reportes");
            return;
        }

        String accion = request.getParameter("accion");
        String periodo = request.getParameter("periodo");

        if (!"ADMIN".equalsIgnoreCase(rol) && !"SUPERADMIN".equalsIgnoreCase(rol)) {
            enviarError(response, HttpServletResponse.SC_FORBIDDEN, "Solo el dueño puede consultar reportes");
            return;
        }

        periodo = periodo == null || periodo.isBlank() ? "mes" : periodo.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("semana", "mes", "trimestre", "anio").contains(periodo)) {
            enviarError(response, HttpServletResponse.SC_BAD_REQUEST, "Período inválido: usa semana, mes, trimestre o anio");
            return;
        }
        String fechaInicio = calcularFechaInicio(periodo);

        // Caso 1: SUPERADMIN
        if ("SUPERADMIN".equalsIgnoreCase(rol)) {
            if ("global".equalsIgnoreCase(accion)) {
                double ingresos = pedidoDAO.obtenerIngresosGlobales(fechaInicio, null);
                int totalVentas = pedidoDAO.contarVentasConfirmadasGlobales(fechaInicio, null);
                int clientesActivos = pedidoDAO.contarCuentasClientesActivasGlobales();

                response.setContentType("application/json;charset=UTF-8");
                String json = String.format(Locale.US,
                        "{\"ok\":true,\"periodo\":\"%s\",\"fechaInicio\":\"%s\",\"ingresosPorVentas\":%.2f,\"totalVentasConfirmadas\":%d,\"cuentasClientesActivas\":%d}",
                        periodo, fechaInicio, ingresos, totalVentas, clientesActivos);
                try (PrintWriter out = response.getWriter()) {
                    out.print(json);
                }
                return;
            }

            if ("pdf_global".equalsIgnoreCase(accion)) {
                double ingresos = pedidoDAO.obtenerIngresosGlobales(fechaInicio, null);
                int totalVentas = pedidoDAO.contarVentasConfirmadasGlobales(fechaInicio, null);
                int clientesActivos = pedidoDAO.contarCuentasClientesActivasGlobales();

                response.setContentType("application/pdf");
                response.setHeader("Content-Disposition", "inline; filename=\"reporte_global_superadmin.pdf\"");
                try {
                    ReportePdfService.generarReporteGlobalSuperAdminPdf(periodo, fechaInicio, null,
                            ingresos, totalVentas, clientesActivos, response.getOutputStream());
                } catch (DocumentException e) {
                    throw new ServletException("Error generando reporte global PDF", e);
                }
                return;
            }

            // Consultar tienda específica requiere permiso de soporte
            String tenantParam = request.getParameter("tenant_id");
            if (tenantParam != null && !tenantParam.isBlank()) {
                int tenantId;
                try {
                    tenantId = Integer.parseInt(tenantParam);
                } catch (NumberFormatException e) {
                    enviarError(response, HttpServletResponse.SC_BAD_REQUEST, "ID de tienda inválido");
                    return;
                }

                Integer adminId = (Integer) session.getAttribute("adminId");
                int superAdminId = adminId != null ? adminId : 0;
                PermisoSoporte permiso = soporteDAO.obtenerPermisoActivo(tenantId, superAdminId);

                if (permiso == null || !permiso.isVigente()) {
                    enviarError(response, HttpServletResponse.SC_FORBIDDEN,
                            "Acceso restringido: requiere autorización activa de soporte técnico otorgada por el administrador de la tienda.");
                    return;
                }

                soporteDAO.registrarAuditoria(permiso.getId(), tenantId, superAdminId,
                        "CONSULTAR_REPORTES_TIENDA", "Consulta de métricas autorizada bajo permiso de soporte #" + permiso.getId());

                Tenant tenant = tenantDAO.obtenerPorId(tenantId);
                if ("pdf".equalsIgnoreCase(accion)) {
                    generarPdfTienda(response, tenant, tenantId, periodo, fechaInicio);
                } else {
                    generarJsonTienda(response, tenantId, fechaInicio);
                }
                return;
            }

            // Si es SuperAdmin pero no especificó acción, enviar reporte global por defecto
            double ingresos = pedidoDAO.obtenerIngresosGlobales(fechaInicio, null);
            int totalVentas = pedidoDAO.contarVentasConfirmadasGlobales(fechaInicio, null);
            int clientesActivos = pedidoDAO.contarCuentasClientesActivasGlobales();

            response.setContentType("application/json;charset=UTF-8");
            String json = String.format(Locale.US,
                    "{\"ok\":true,\"periodo\":\"%s\",\"fechaInicio\":\"%s\",\"ingresosPorVentas\":%.2f,\"totalVentasConfirmadas\":%d,\"cuentasClientesActivas\":%d}",
                    periodo, fechaInicio, ingresos, totalVentas, clientesActivos);
            try (PrintWriter out = response.getWriter()) {
                out.print(json);
            }
            return;
        }

        // Caso 2: ADMIN de tienda
        Integer adminTenantId = (Integer) session.getAttribute("tenant_id");
        if (adminTenantId == null) {
            enviarError(response, HttpServletResponse.SC_FORBIDDEN, "Sesión sin tienda");
            return;
        }
        int tenantId = adminTenantId;
        Tenant tenant = tenantDAO.obtenerPorId(tenantId);

        if ("pdf".equalsIgnoreCase(accion)) {
            generarPdfTienda(response, tenant, tenantId, periodo, fechaInicio);
        } else {
            generarJsonTienda(response, tenantId, fechaInicio);
        }
    }

    private void generarJsonTienda(HttpServletResponse response, int tenantId, String fechaInicio) throws IOException {
        response.setContentType("application/json;charset=UTF-8");

        Map<String, Object> stats        = pedidoDAO.obtenerStats(tenantId, fechaInicio);
        List<Map<String,Object>> ventas  = pedidoDAO.ventasPorDia(tenantId, fechaInicio);
        List<Map<String,Object>> estados = pedidoDAO.pedidosPorEstado(tenantId);
        List<Map<String,Object>> cats    = pedidoDAO.ventasPorCategoria(tenantId);
        List<Map<String,Object>> topProd = pedidoDAO.topProductos(tenantId, 5);
        List<Map<String,Object>> topCli  = pedidoDAO.topClientes(tenantId, 5);
        List<Map<String,Object>> clisMes = pedidoDAO.clientesNuevosPorMes(tenantId);

        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"stats\":").append(mapAJson(stats != null ? stats : Collections.emptyMap())).append(",");
        json.append("\"ventasPorDia\":").append(listaAJsonArray(ventas, "dia", "total")).append(",");
        json.append("\"pedidosPorEstado\":").append(listaAJsonArray(estados, "estado", "cantidad")).append(",");
        json.append("\"ventasPorCategoria\":").append(listaAJsonArray(cats, "categoria", "ingresos")).append(",");
        json.append("\"topProductos\":").append(topProductosAJson(topProd)).append(",");
        json.append("\"topClientes\":").append(topClientesAJson(topCli)).append(",");
        json.append("\"clientesNuevosPorMes\":").append(listaAJsonArray(clisMes, "mes", "cantidad"));
        json.append("}");

        try (PrintWriter out = response.getWriter()) {
            out.print(json.toString());
        }
    }

    private void generarPdfTienda(HttpServletResponse response, Tenant tenant, int tenantId, String periodo, String fechaInicio)
            throws ServletException, IOException {
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "inline; filename=\"reporte_tienda_" + tenantId + ".pdf\"");

        Map<String, Object> stats = pedidoDAO.obtenerStats(tenantId, fechaInicio);
        List<Map<String, Object>> ventas = pedidoDAO.ventasPorDia(tenantId, fechaInicio);
        List<Map<String, Object>> topProd = pedidoDAO.topProductos(tenantId, 5);

        try {
            ReportePdfService.generarReporteTiendaPdf(tenant, periodo, fechaInicio, null,
                    stats, ventas, topProd, response.getOutputStream());
        } catch (DocumentException e) {
            throw new ServletException("Error generando reporte de tienda PDF", e);
        }
    }

    private void enviarError(HttpServletResponse response, int statusCode, String mensaje) throws IOException {
        response.setStatus(statusCode);
        response.setContentType("application/json;charset=UTF-8");
        try (PrintWriter out = response.getWriter()) {
            out.print("{\"ok\":false,\"mensaje\":\"" + escapar(mensaje) + "\"}");
        }
    }

    /** Calcula la fecha de inicio segun el periodo seleccionado (formato yyyy-MM-dd). */
    private String calcularFechaInicio(String periodo) {
        Calendar cal = Calendar.getInstance();
        switch (periodo) {
            case "semana":     cal.add(Calendar.DAY_OF_MONTH, -7); break;
            case "trimestre":  cal.add(Calendar.MONTH, -3);        break;
            case "anio":       cal.add(Calendar.YEAR, -1);         break;
            case "mes":
            default:           cal.add(Calendar.MONTH, -1);        break;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
        return fmt.format(cal.getTime());
    }

    // =================================================================
    //  HELPERS DE SERIALIZACION JSON (manual, sin dependencias)
    // =================================================================

    private String mapAJson(Map<String, Object> m) {
        StringBuilder sb = new StringBuilder("{");
        int i = 0;
        for (Map.Entry<String, Object> e : m.entrySet()) {
            if (i++ > 0) sb.append(",");
            sb.append("\"").append(escapar(e.getKey())).append("\":").append(valorAJson(e.getValue()));
        }
        sb.append("}");
        return sb.toString();
    }

    private String listaAJsonArray(List<Map<String, Object>> lista, String campoLabel, String campoValor) {
        if (lista == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lista.size(); i++) {
            if (i > 0) sb.append(",");
            Map<String, Object> m = lista.get(i);
            sb.append("{\"label\":\"").append(escapar(String.valueOf(m.get(campoLabel)))).append("\",")
              .append("\"valor\":").append(valorAJson(m.get(campoValor))).append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String topProductosAJson(List<Map<String, Object>> lista) {
        if (lista == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lista.size(); i++) {
            if (i > 0) sb.append(",");
            Map<String, Object> m = lista.get(i);
            sb.append("{\"nombre\":\"").append(escapar(String.valueOf(m.get("nombre")))).append("\",")
              .append("\"unidades\":").append(valorAJson(m.get("unidades"))).append(",")
              .append("\"ingresos\":").append(valorAJson(m.get("ingresos"))).append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String topClientesAJson(List<Map<String, Object>> lista) {
        if (lista == null) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lista.size(); i++) {
            if (i > 0) sb.append(",");
            Map<String, Object> m = lista.get(i);
            sb.append("{\"nombre\":\"").append(escapar(String.valueOf(m.get("nombre")))).append("\",")
              .append("\"pedidos\":").append(valorAJson(m.get("pedidos"))).append(",")
              .append("\"gastado\":").append(valorAJson(m.get("total"))).append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String valorAJson(Object v) {
        if (v == null) return "0";
        if (v instanceof Number) return String.valueOf(v);
        return "\"" + escapar(String.valueOf(v)) + "\"";
    }

    private String escapar(String s) {
        if (s == null) return "";
        StringBuilder escaped = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': escaped.append("\\\\"); break;
                case '"': escaped.append("\\\""); break;
                case '\n': escaped.append("\\n"); break;
                case '\r': escaped.append("\\r"); break;
                case '\t': escaped.append("\\t"); break;
                case '\b': escaped.append("\\b"); break;
                case '\f': escaped.append("\\f"); break;
                default:
                    if (c < 0x20) {
                        escaped.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        escaped.append(c);
                    }
            }
        }
        return escaped.toString();
    }
}
