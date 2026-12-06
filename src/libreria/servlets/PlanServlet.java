package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.TenantDAO;
import libreria.models.PlanLimits;
import libreria.models.Tenant;
import libreria.util.TenantContext;

import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * PlanServlet - LibaaS (Semana 3B)
 * Gestión del ciclo de suscripción de 30 días, cupos de catálogo y personal,
 * renovaciones y programación de borrado a 7 días.
 *
 * Reglas de autorización:
 * - ADMIN de la tienda: consulta y gestiona el plan de su propio tenant.
 * - VENDEDOR: bloqueado con HTTP 403 Forbidden.
 * - SUPERADMIN: administración global de tiendas.
 */
@WebServlet(name = "PlanServlet", urlPatterns = {"/plan", "/PlanServlet"})
public class PlanServlet extends HttpServlet {

    private final TenantDAO tenantDAO;

    public PlanServlet() {
        this(new TenantDAO());
    }

    public PlanServlet(TenantDAO tenantDAO) {
        this.tenantDAO = tenantDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Debe iniciar sesión como administrador.\"}");
            return;
        }

        String rol = (String) session.getAttribute("rol");
        if (rol == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Sesión sin rol asignado.\"}");
            return;
        }

        if ("VENDEDOR".equalsIgnoreCase(rol)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"ok\":false,\"error\":\"El rol Vendedor no tiene permiso para consultar o gestionar el plan.\"}");
            return;
        }

        Integer tenantId = TenantContext.resolverTenant(request);
        if (tenantId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Indica una tienda válida (contexto o sesión).\"}");
            return;
        }
        Integer adminTenantId = (Integer) session.getAttribute("tenant_id");
        if (adminTenantId != null) {
            tenantId = adminTenantId;
        }

        Tenant tenant = tenantDAO.buscarPorId(tenantId);
        if (tenant == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            out.print("{\"ok\":false,\"error\":\"Tienda no encontrada.\"}");
            return;
        }

        int prodActivos = tenantDAO.contarProductosActivos(tenantId);
        int vendActivos = tenantDAO.contarVendedoresActivos(tenantId);

        String plan = tenant.getPlan();
        int maxProd = PlanLimits.getMaxProductos(plan);
        int maxVend = PlanLimits.getMaxVendedores(plan);
        double precioUsd = PlanLimits.getPrecioMensual(plan);
        String soporteTipo = PlanLimits.getSoporteTipo(plan);
        boolean esVip = PlanLimits.isPrioridadVIP(plan);

        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        String fechaVencStr = tenant.getFechaVencimientoPlan() != null ? fmt.format(tenant.getFechaVencimientoPlan()) : "";
        String fechaCierreStr = tenant.getFechaCierreProgramado() != null ? fmt.format(tenant.getFechaCierreProgramado()) : "";

        out.print(String.format(
            Locale.US,
            "{\"ok\":true," +
            "\"tenantId\":%d," +
            "\"nombre\":\"%s\"," +
            "\"plan\":\"%s\"," +
            "\"precioMensual\":%.1f," +
            "\"soporteTipo\":\"%s\"," +
            "\"esPrioridadVIP\":%b," +
            "\"productosActivos\":%d," +
            "\"maxProductos\":%d," +
            "\"vendedoresActivos\":%d," +
            "\"maxVendedores\":%d," +
            "\"estadoSuscripcion\":\"%s\"," +
            "\"fechaVencimiento\":\"%s\"," +
            "\"diasRestantesPlan\":%d," +
            "\"isPlanVencido\":%b," +
            "\"isCierreProgramado\":%b," +
            "\"fechaCierreProgramado\":\"%s\"," +
            "\"diasRestantesCierre\":%d}",
            tenant.getId(),
            escapar(tenant.getNombre()),
            escapar(plan),
            precioUsd,
            escapar(soporteTipo),
            esVip,
            prodActivos,
            maxProd,
            vendActivos,
            maxVend,
            escapar(tenant.getEstadoSuscripcion()),
            escapar(fechaVencStr),
            tenant.getDiasRestantesPlan(),
            tenant.isPlanVencido(),
            tenant.isCierreProgramado(),
            escapar(fechaCierreStr),
            tenant.getDiasRestantesCierre()
        ));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Debe iniciar sesión como administrador.\"}");
            return;
        }

        String rol = (String) session.getAttribute("rol");
        if (!"ADMIN".equalsIgnoreCase(rol) && !"SUPERADMIN".equalsIgnoreCase(rol)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"ok\":false,\"error\":\"No tiene permiso para gestionar el plan.\"}");
            return;
        }

        Integer tenantId = TenantContext.resolverTenant(request);
        if (tenantId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Indica una tienda válida (contexto o sesión).\"}");
            return;
        }
        Integer adminTenantId = (Integer) session.getAttribute("tenant_id");
        if (adminTenantId != null) {
            tenantId = adminTenantId;
        }

        Tenant tenant = tenantDAO.buscarPorId(tenantId);
        if (tenant == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            out.print("{\"ok\":false,\"error\":\"Tienda no encontrada.\"}");
            return;
        }

        String accion = request.getParameter("accion");
        if (accion == null || accion.isBlank()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"Parámetro accion requerido.\"}");
            return;
        }

        if ("cambiarPlan".equalsIgnoreCase(accion)) {
            cambiarPlan(request, response, tenant);
        } else if ("renovar".equalsIgnoreCase(accion)) {
            renovarPlan(request, response, tenant);
        } else if ("rechazarRenovacion".equalsIgnoreCase(accion)) {
            rechazarRenovacion(request, response, tenant);
        } else if ("cancelarCierre".equalsIgnoreCase(accion)) {
            cancelarCierre(request, response, tenant);
        } else {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"Acción no soportada.\"}");
        }
    }

    private void cambiarPlan(HttpServletRequest request, HttpServletResponse response, Tenant tenant) throws IOException {
        PrintWriter out = response.getWriter();
        String nuevoPlan = request.getParameter("nuevoPlan");
        if (nuevoPlan == null || !PlanLimits.esPlanValido(nuevoPlan)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"Plan no válido. Opciones: BASICO, PLUS, MAX.\"}");
            return;
        }

        nuevoPlan = nuevoPlan.trim().toUpperCase();
        int prodActivos = tenantDAO.contarProductosActivos(tenant.getId());
        int vendActivos = tenantDAO.contarVendedoresActivos(tenant.getId());

        String errorDowngrade = PlanLimits.validarDowngrade(nuevoPlan, prodActivos, vendActivos);
        if (errorDowngrade != null) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            out.print("{\"ok\":false,\"error\":\"" + escapar(errorDowngrade) + "\"}");
            return;
        }

        boolean ok;
        try { ok = tenantDAO.actualizarPlan(tenant.getId(), nuevoPlan); }
        catch (IllegalStateException e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            out.print("{\"ok\":false,\"error\":\"" + escapar(e.getMessage()) + "\"}");
            return;
        }
        if (ok) {
            out.print("{\"ok\":true,\"mensaje\":\"Plan actualizado con éxito.\",\"plan\":\"" + nuevoPlan + "\"}");
        } else {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"ok\":false,\"error\":\"No se pudo actualizar el plan en base de datos.\"}");
        }
    }

    private void renovarPlan(HttpServletRequest request, HttpServletResponse response, Tenant tenant) throws IOException {
        PrintWriter out = response.getWriter();
        Date ahora = new Date();
        Date nuevaFecha = PlanLimits.calcularNuevaFechaVencimiento(tenant.getFechaVencimientoPlan(), ahora);

        boolean ok = tenantDAO.renovarPlan(tenant.getId(), nuevaFecha);
        if (ok) {
            SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US);
            out.print("{\"ok\":true,\"mensaje\":\"Suscripción renovada con éxito por 30 días.\",\"nuevaFechaVencimiento\":\"" + fmt.format(nuevaFecha) + "\"}");
        } else {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"ok\":false,\"error\":\"Error al procesar la renovación en base de datos.\"}");
        }
    }

    private void rechazarRenovacion(HttpServletRequest request, HttpServletResponse response, Tenant tenant) throws IOException {
        PrintWriter out = response.getWriter();
        Date ahora = new Date();
        Date fechaCierre = PlanLimits.calcularFechaCierreProgramado(ahora);

        boolean ok = tenantDAO.programarCierre(tenant.getId(), fechaCierre);
        if (ok) {
            SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US);
            out.print("{\"ok\":true,\"mensaje\":\"Has decidido no renovar. Se ha establecido un cierre programado de la tienda para dentro de 7 días.\",\"fechaCierreProgramado\":\"" + fmt.format(fechaCierre) + "\"}");
        } else {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"ok\":false,\"error\":\"Error al registrar el cierre programado.\"}");
        }
    }

    private void cancelarCierre(HttpServletRequest request, HttpServletResponse response, Tenant tenant) throws IOException {
        PrintWriter out = response.getWriter();
        boolean ok = tenantDAO.cancelarCierre(tenant.getId());
        if (ok) {
            out.print("{\"ok\":true,\"mensaje\":\"El cierre programado ha sido cancelado con éxito.\"}");
        } else {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"ok\":false,\"error\":\"No se pudo cancelar el cierre programado.\"}");
        }
    }

    private String escapar(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
