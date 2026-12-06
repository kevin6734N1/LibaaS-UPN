package libreria.filtros;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.util.Csrf;

/**
 * CsrfFilter - LibaaS (F5/C2)
 * Bloquea los POST mutantes del panel administrativo y de SuperAdmin que no
 * presenten el token sincronizador de la sesión (cabecera "X-CSRF-Token" de
 * los fetch o campo "csrf" de los formularios). Solo valida los servlets del
 * panel y, en PedidoServlet, únicamente la acción cambiarEstado: el resto de
 * POSTs son del comprador, ya cubiertos por SameSite=Lax. Corre detrás de
 * TenantFilter también en los forwards internos de slug de tienda y no
 * sustituye a AuthFilter (precedencia y aislamiento cross-tenant intactos).
 */
@WebFilter(dispatcherTypes = {DispatcherType.REQUEST, DispatcherType.FORWARD}, urlPatterns = {
        "/ClienteServlet", "/ProductoServlet", "/PedidoServlet", "/EmpleadoServlet",
        "/ConfiguracionServlet", "/PlanServlet", "/plan", "/SoporteServlet", "/soporte",
        "/CuponServlet", "/api/cupones", "/PlataformaServlet"})
public class CsrfFilter implements Filter {

    private static final Set<String> RUTAS_SERVLETS_PANEL = Set.of(
            "/ClienteServlet", "/ProductoServlet", "/PedidoServlet", "/EmpleadoServlet",
            "/ConfiguracionServlet", "/PlanServlet", "/plan", "/SoporteServlet", "/soporte",
            "/CuponServlet", "/api/cupones", "/PlataformaServlet");

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        if (esPostMutanteDelPanel(request) && !Csrf.valida(request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json;charset=UTF-8");
            String mensaje = "La sesión de confirmación venció. Actualiza la página.";
            response.getWriter().print("{\"ok\":false,\"error\":\"" + mensaje
                    + "\",\"mensaje\":\"" + mensaje + "\"}");
            return;
        }
        chain.doFilter(req, res);
    }

    /** Un POST del panel solo muta si cae en un servlet administrativo. */
    private boolean esPostMutanteDelPanel(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return false;
        String ruta = request.getServletPath();
        if (ruta == null || !RUTAS_SERVLETS_PANEL.contains(ruta)) return false;
        return !"/PedidoServlet".equals(ruta) || "cambiarEstado".equals(request.getParameter("accion"));
    }
}
