package libreria.filtros;

import java.io.IOException;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletResponse;

/**
 * NoCacheFilter - LibaaS (O2, #18)
 * Evita que el navegador o un proxy guarden copias de respuestas con datos
 * de clientes (correos, teléfonos) y de reportes/recibos.
 * Incluye FORWARD porque TenantFilter reenvía /{slug}/... hacia estos servlets.
 */
@WebFilter(
        dispatcherTypes = {DispatcherType.REQUEST, DispatcherType.FORWARD},
        urlPatterns = {
                "/ClienteServlet", "/PedidoServlet",
                "/ReporteServlet", "/reporte",
                "/ReciboServlet", "/recibo", "/recibo/*",
                "/ConfiguracionServlet", "/EmpleadoServlet"
            })
public class NoCacheFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (res instanceof HttpServletResponse response) {
            response.setHeader("Cache-Control", "no-store");
        }
        chain.doFilter(req, res);
    }
}