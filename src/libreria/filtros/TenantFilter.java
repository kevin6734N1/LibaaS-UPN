package libreria.filtros;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.dao.TenantDAO;
import libreria.models.Tenant;
import libreria.util.TenantContext;

import java.io.IOException;
import java.util.Set;

/**
 * TenantFilter - LibaaS
 * Enrutador de contexto multi-tenant.
 * Captura URLs con formato /{slug}/... y mapea el tenant correspondiente,
 * configurando TenantContext y reenviando internamente a los JSPs o Servlets comunes.
 */
@WebFilter(urlPatterns = "/*")
public class TenantFilter implements Filter {

    private static final Set<String> RESERVED_PREFIXES = Set.of(
            "css", "js", "images", "assets", "favicon.ico", "static",
            "web-inf", "meta-inf", "health", "salud", "api", "404.jsp",
            "registro-tienda", "registro-tienda.jsp", "altatiendaservlet",
            "uploads", "empleadoservlet", "accesibilidadservlet",
            "login.jsp", "loginservlet", "logoutservlet", "superadmin.jsp", "admin-cupones.jsp",
            "reporteservlet", "reporte", "soporteservlet", "soporte", "cuponservlet", "cupon",
            "superadmin-reportes.jsp", "superadmin-librerias.jsp", "plataformaservlet"
    );

    private final TenantDAO tenantDAO;

    public TenantFilter() {
        this(new TenantDAO());
    }

    public TenantFilter(TenantDAO tenantDAO) {
        this.tenantDAO = tenantDAO;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = uri.substring(contextPath.length());

        // 1. Si la ruta está vacía o es la raíz, redirigir a la tienda por defecto (/demo-a/)
        if (path.isEmpty() || path.equals("/") || path.equals("/index.jsp")) {
            String slug = request.getParameter("tenant");
            if (slug == null || slug.isBlank()) slug = "demo-a";
            Tenant home = tenantDAO.buscarPorSlug(slug);
            response.sendRedirect(contextPath + (home != null ? "/" + home.getSlug() + "/" : "/registro-tienda.jsp"));
            return;
        }

        // 2. Extraer primer segmento de ruta
        String trimmed = path.startsWith("/") ? path.substring(1) : path;
        int slashIdx = trimmed.indexOf('/');
        String firstSegment = (slashIdx != -1) ? trimmed.substring(0, slashIdx) : trimmed;
        String restOfPath = (slashIdx != -1) ? trimmed.substring(slashIdx) : "/";

        // 3. Si el primer segmento es una ruta reservada, dejar pasar directamente
        if (RESERVED_PREFIXES.contains(firstSegment.toLowerCase())) {
            chain.doFilter(req, res);
            return;
        }

        // 4. El primer segmento es el slug del tenant
        String slug = firstSegment.toLowerCase();
        Tenant tenant = tenantDAO.buscarPorSlug(slug);

        if (tenant == null || !tenant.isActivo()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Tienda no encontrada: " + slug);
            return;
        }

        try {
            TenantContext.setCurrentTenant(tenant);
            request.setAttribute("currentTenant", tenant);
            request.setAttribute("tenant", tenant);
            request.setAttribute("tenantSlug", tenant.getSlug());

            // 5. Determinar destino del forward interno
            String target;
            if (restOfPath.equals("/") || restOfPath.isEmpty()) {
                target = "/index.jsp";
            } else if (restOfPath.startsWith("/css/") || restOfPath.startsWith("/js/")
                    || restOfPath.startsWith("/images/") || restOfPath.equals("/favicon.ico")) {
                target = restOfPath;
            } else {
                target = restOfPath.startsWith("/") ? restOfPath : "/" + restOfPath;
            }

            RequestDispatcher dispatcher = request.getRequestDispatcher(target);
            if (dispatcher != null) {
                dispatcher.forward(new libreria.util.TenantRequest(request, tenant.getId()), response);
            } else {
                chain.doFilter(req, res);
            }

        } finally {
            TenantContext.clear();
        }
    }
}
