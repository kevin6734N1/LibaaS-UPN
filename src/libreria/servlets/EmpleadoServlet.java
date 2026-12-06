package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.dao.AdministradorDAO;
import libreria.dao.TenantDAO;
import libreria.models.Administrador;
import libreria.models.PlanLimits;
import libreria.models.Tenant;
import libreria.util.TenantContext;

import java.io.IOException;
import java.util.List;

/**
 * EmpleadoServlet - LibaaS
 * Gestión de empleados (vendedores) por parte del Administrador de la tienda.
 * Controla cupos operativos según el plan suscrito.
 */
@WebServlet(name = "EmpleadoServlet", urlPatterns = {"/EmpleadoServlet"})
public class EmpleadoServlet extends HttpServlet {

    private final AdministradorDAO adminDAO;
    private final TenantDAO tenantDAO;

    public EmpleadoServlet() {
        this(new AdministradorDAO(), new TenantDAO());
    }

    public EmpleadoServlet(AdministradorDAO adminDAO, TenantDAO tenantDAO) {
        this.adminDAO = adminDAO;
        this.tenantDAO = tenantDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        int tenantId = obtenerTenantId(request);

        if (tenantId <= 0) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Contexto de tienda no válido\"}");
            return;
        }

        List<Administrador> vendedores = adminDAO.listarVendedores(tenantId);
        StringBuilder sb = new StringBuilder();
        sb.append("{\"ok\":true,\"vendedores\":[");
        for (int i = 0; i < vendedores.size(); i++) {
            Administrador v = vendedores.get(i);
            if (i > 0) sb.append(",");
            sb.append(String.format("{\"id\":%d,\"nombre\":\"%s\",\"email\":\"%s\",\"codigoEmpleado\":\"%s\",\"activo\":%b}",
                    v.getId(), escaparJson(v.getNombre()), escaparJson(v.getEmail()),
                    escaparJson(v.getCodigoEmpleado()), v.isActivo()));
        }
        sb.append("]}");
        response.getWriter().print(sb.toString());
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        request.setCharacterEncoding("UTF-8");

        int tenantId = obtenerTenantId(request);
        if (tenantId <= 0) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Contexto de tienda no válido\"}");
            return;
        }

        String accion = request.getParameter("accion");
        if (accion == null) accion = "crear";

        if ("toggle".equalsIgnoreCase(accion)) {
            try {
                int id = Integer.parseInt(request.getParameter("id"));
                boolean ok = adminDAO.toggleActivo(tenantId, id);
                if (ok) {
                    response.getWriter().print("{\"ok\":true,\"mensaje\":\"Estado de vendedor actualizado exitosamente\"}");
                } else {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().print("{\"ok\":false,\"error\":\"No se pudo actualizar el estado del empleado\"}");
                }
            } catch (IllegalStateException e) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().print(String.format("{\"ok\":false,\"error\":\"%s\"}", escaparJson(e.getMessage())));
            } catch (Exception e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print(String.format("{\"ok\":false,\"error\":\"%s\"}", escaparJson(e.getMessage())));
            }
            return;
        }

        // Accion crear vendedor
        String nombre = request.getParameter("nombre");
        String email = request.getParameter("email");
        String password = request.getParameter("password");
        String codigo = request.getParameter("codigoEmpleado");

        if (nombre == null || nombre.isBlank() || email == null || email.isBlank() || password == null || password.isBlank()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Todos los campos obligatorios deben completarse\"}");
            return;
        }

        Tenant tenant = TenantContext.getCurrentTenant();
        if (tenant == null) {
            tenant = tenantDAO.buscarPorId(tenantId);
        }
        String plan = tenant != null ? tenant.getPlan() : "BASICO";

        int activosActuales = adminDAO.contarVendedoresActivos(tenantId);
        if (!PlanLimits.puedeAgregarVendedor(plan, activosActuales)) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().print(String.format(
                    "{\"ok\":false,\"error\":\"Límite de vendedores activos alcanzado (máximo %d para el plan %s). Actualice su plan o desactive empleados inactivos.\"}",
                    PlanLimits.getMaxVendedores(plan), plan
            ));
            return;
        }

        Administrador nuevoVendedor = new Administrador();
        nuevoVendedor.setTenantId(tenantId);
        nuevoVendedor.setNombre(nombre.trim());
        nuevoVendedor.setEmail(email.trim().toLowerCase());
        nuevoVendedor.setCodigoEmpleado(codigo != null && !codigo.isBlank() ? codigo.trim() : null);
        nuevoVendedor.setRol("VENDEDOR");
        nuevoVendedor.setActivo(true);

        try {
            boolean creado = adminDAO.crearVendedor(nuevoVendedor, password);
            if (creado) {
                response.getWriter().print("{\"ok\":true,\"mensaje\":\"Vendedor registrado exitosamente\"}");
            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print("{\"ok\":false,\"error\":\"No se pudo registrar el vendedor\"}");
            }
        } catch (IllegalStateException e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().print(String.format("{\"ok\":false,\"error\":\"%s\"}", escaparJson(e.getMessage())));
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print(String.format("{\"ok\":false,\"error\":\"%s\"}", escaparJson(e.getMessage())));
        }
    }

    private int obtenerTenantId(HttpServletRequest request) {
        // C3: resolución explícita (contexto → sesión → parámetro); nunca tienda 1.
        Integer tenantId = TenantContext.resolverTenant(request);
        return tenantId != null ? tenantId : -1; // Sin tienda: el DAO devolverá lista vacía o rechazará
    }

    private String escaparJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
