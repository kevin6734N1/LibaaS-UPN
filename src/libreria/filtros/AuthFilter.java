package libreria.filtros;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.models.Tenant;
import libreria.util.TenantContext;

/**
 * AuthFilter - LibaaS
 * Control de acceso para panel administrativo con soporte multi-tenant y roles:
 * - ADMIN: acceso total a su tienda (productos, pedidos, clientes, reportes).
 * - VENDEDOR: acceso a productos, pedidos y clientes de su tienda; bloqueado en reportes (403).
 * - SUPERADMIN: plataforma global; sin acceso indiscriminado a datos privados de tiendas.
 * - Cross-tenant: rechaza con 403 Forbidden intentos de acceso a otra tienda.
 */
@WebFilter(dispatcherTypes = {jakarta.servlet.DispatcherType.REQUEST, jakarta.servlet.DispatcherType.FORWARD}, urlPatterns = {
        "/superadmin.jsp", "/superadmin-reportes.jsp", "/superadmin-librerias.jsp", "/PlataformaServlet",
        "/admin.jsp",
        "/admin-pedidos.jsp",
        "/clientes.jsp",
        "/reportes.jsp",
        "/productos.jsp",
        "/admin-empleados.jsp",
        "/configuracion.jsp",
        "/ClienteServlet",
        "/ReporteServlet",
        "/ProductoServlet",
        "/PedidoServlet",
        "/EmpleadoServlet",
        "/ConfiguracionServlet", "/PlanServlet", "/plan", "/admin-plan.jsp",
        "/SoporteServlet", "/soporte", "/CuponServlet", "/cupon", "/admin-cupones.jsp", "/reporte"
})
public class AuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request   = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String path = request.getServletPath();
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI().substring(request.getContextPath().length());
        }
        // Si la ruta contiene el prefijo del slug de tienda, extraer la subruta interna
        if (path.matches("^/[^/]+/.+")) {
            int secondSlash = path.indexOf('/', 1);
            path = path.substring(secondSlash);
        }

        if (!requiereAdmin(path, request)) {
            chain.doFilter(req, res);
            return;
        }

        HttpSession session = request.getSession(false);
        String rol = session != null ? (String) session.getAttribute("rol") : null;
        Integer sessionTenantId = session != null ? (Integer) session.getAttribute("tenant_id") : null;
        Tenant currentTenant = TenantContext.getCurrentTenant();

        // 1. Sin sesión o rol administrativo -> no pasa
        if (session == null || rol == null) {
            if (path.endsWith(".jsp")) {
                response.sendRedirect(request.getContextPath() + (currentTenant != null ? "/" + currentTenant.getSlug() : "") + "/login.jsp?error=sesion");
            } else {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().print("{\"ok\":false,\"error\":\"No autorizado. Inicia sesion como administrador.\"}");
            }
            return;
        }

        if (esRecursoPlataforma(path)) {
            if ("SUPERADMIN".equalsIgnoreCase(rol) && session.getAttribute("adminId") != null && currentTenant == null) {
                chain.doFilter(req, res);
            } else {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Recurso exclusivo de SuperAdmin global");
            }
            return;
        }

        // 2. Control de aislamiento cross-tenant
        if (currentTenant != null && !"SUPERADMIN".equalsIgnoreCase(rol)) {
            if (sessionTenantId == null || sessionTenantId != currentTenant.getId()) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().print("{\"ok\":false,\"error\":\"Acceso prohibido (403): La cuenta pertenece a otra tienda.\"}");
                return;
            }
        }

        // 3. Control de permisos basado en roles
        boolean esAdmin = "ADMIN".equalsIgnoreCase(rol) || "admin".equalsIgnoreCase(rol);
        boolean esVendedor = "VENDEDOR".equalsIgnoreCase(rol);
        boolean esSuperAdmin = "SUPERADMIN".equalsIgnoreCase(rol);

        if (esVendedor) {
            // El Vendedor NO tiene permiso para reportes, empleados ni configuración de tienda
            if (path.equals("/reportes.jsp") || path.equals("/ReporteServlet")
                    || path.equals("/EmpleadoServlet") || path.equals("/admin-empleados.jsp")
                    || path.equals("/ConfiguracionServlet") || path.equals("/configuracion.jsp")
                    || path.equals("/PlanServlet") || path.equals("/plan") || path.equals("/admin-plan.jsp")
                    || path.equals("/SoporteServlet") || path.equals("/soporte")
                    || path.equals("/CuponServlet") || path.equals("/cupon") || path.equals("/admin-cupones.jsp")
                    || path.equals("/reporte")) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().print("{\"ok\":false,\"error\":\"Acceso prohibido (403): El rol Vendedor no tiene permisos para este recurso.\"}");
                return;
            }
            // Vendedor sí puede gestionar productos, pedidos y clientes de su tienda
            chain.doFilter(req, res);
            return;
        }

        if (esSuperAdmin) {
            if (path.equals("/ClienteServlet") && "GET".equalsIgnoreCase(request.getMethod()) && currentTenant != null) {
                var soporte = new libreria.dao.SoporteDAO();
                Integer adminId = (Integer) session.getAttribute("adminId");
                var permiso = adminId == null ? null : soporte.obtenerPermisoActivo(currentTenant.getId(), adminId);
                if (permiso != null && permiso.isVigente()) {
                    soporte.registrarAuditoria(permiso.getId(), currentTenant.getId(), adminId,
                        "CONSULTAR_CLIENTES_TIENDA", "Consulta de clientes autorizada por el dueño");
                    chain.doFilter(req, res);
                } else {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "Se requiere autorización vigente del dueño");
                }
                return;
            }
            if ((path.equals("/ReporteServlet") || path.equals("/reporte")
                    || path.equals("/SoporteServlet") || path.equals("/soporte")
                    || path.equals("/CuponServlet") || path.equals("/cupon")
                    || path.equals("/admin-cupones.jsp"))
                    && "GET".equalsIgnoreCase(request.getMethod())) {
                chain.doFilter(req, res);
            } else {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().print("{\"ok\":false,\"error\":\"Acceso de plataforma restringido a consultas autorizadas\"}");
            }
            return;
        }
        if (esAdmin) {
            chain.doFilter(req, res);
            return;
        }

        // Rol no reconocido o comprador intentando acceder al panel administrativo
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().print("{\"ok\":false,\"error\":\"Acceso prohibido (403): Rol no autorizado para este recurso.\"}");
    }

    /** Decide si la ruta (y accion) exige sesion administrativa. */
    private boolean requiereAdmin(String path, HttpServletRequest request) {
        if (esRecursoPlataforma(path)) return true;
        if (path.equals("/PlanServlet") || path.equals("/plan") || path.equals("/admin-plan.jsp")
                || path.equals("/SoporteServlet") || path.equals("/soporte") || path.equals("/reporte")
                || path.equals("/admin-cupones.jsp")) return true;
        if (path.equals("/CuponServlet") || path.equals("/cupon")) {
            return !"GET".equalsIgnoreCase(request.getMethod()) || !"validar".equalsIgnoreCase(request.getParameter("accion"));
        }
        if (path.equals("/admin.jsp") || path.equals("/admin-pedidos.jsp")
                || path.equals("/clientes.jsp") || path.equals("/reportes.jsp")
                || path.equals("/productos.jsp") || path.equals("/admin-empleados.jsp")
                || path.equals("/configuracion.jsp")) {
            return true;
        }

        if (path.equals("/ClienteServlet") || path.equals("/ReporteServlet")
                || path.equals("/EmpleadoServlet") || path.equals("/ConfiguracionServlet")) {
            return true;
        }

        if (path.equals("/ProductoServlet")) {
            return "POST".equalsIgnoreCase(request.getMethod())
                || request.getParameter("pagina") != null;
        }

        if (path.equals("/PedidoServlet")) {
            return "cambiarEstado".equals(request.getParameter("accion"));
        }

        return false;
    }

    private boolean esRecursoPlataforma(String path) {
        return path.equals("/superadmin.jsp") || path.equals("/superadmin-reportes.jsp")
            || path.equals("/superadmin-librerias.jsp") || path.equals("/PlataformaServlet");
    }
}
