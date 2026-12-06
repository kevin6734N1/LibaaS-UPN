package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.util.TenantService;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * AltaTiendaServlet - LibaaS
 * Endpoint para alta y registro público de nuevas tiendas (tenants)
 * y creación desde el panel de SuperAdmin.
 */
@WebServlet(name = "AltaTiendaServlet", urlPatterns = {"/registro-tienda", "/AltaTiendaServlet"})
public class AltaTiendaServlet extends HttpServlet {

    private final TenantService tenantService;

    public AltaTiendaServlet() {
        this(new TenantService());
    }

    public AltaTiendaServlet(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.getRequestDispatcher("/registro-tienda.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        AltaTiendaDTO dto = new AltaTiendaDTO();
        dto.setSlug(request.getParameter("slug"));
        dto.setNombreTienda(request.getParameter("nombreTienda"));
        dto.setDireccion(request.getParameter("direccion"));
        dto.setTelefono(request.getParameter("telefono"));
        dto.setEmailContacto(request.getParameter("emailContacto"));
        dto.setPlan(request.getParameter("plan"));
        dto.setMetodoPago(request.getParameter("metodoPago"));
        dto.setNombreAdmin(request.getParameter("nombreAdmin"));
        dto.setEmailAdmin(request.getParameter("emailAdmin"));
        dto.setPasswordAdmin(request.getParameter("passwordAdmin"));
        dto.setCodigoEmpleado(request.getParameter("codigoEmpleado"));

        TenantService.ResultadoAlta resultado = tenantService.registrarTienda(dto);

        boolean esJson = "json".equalsIgnoreCase(request.getParameter("formato")) ||
                (request.getHeader("Accept") != null && request.getHeader("Accept").contains("application/json"));

        if (esJson) {
            response.setContentType("application/json;charset=UTF-8");
            if (resultado.isExito()) {
                response.getWriter().print(String.format(
                        "{\"ok\":true,\"mensaje\":\"%s\",\"slug\":\"%s\",\"serie\":\"%s\"}",
                        escaparJson(resultado.getMensaje()),
                        escaparJson(resultado.getTenant().getSlug()),
                        escaparJson(resultado.getTenant().getSerie())
                ));
            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print(String.format(
                        "{\"ok\":false,\"error\":\"%s\"}",
                        escaparJson(resultado.getMensaje())
                ));
            }
            return;
        }

        // Respuesta para formulario HTML tradicional
        if (resultado.isExito()) {
            String destino = request.getContextPath() + "/" + resultado.getTenant().getSlug() + "/login.jsp?registrado=true";
            var session = request.getSession(false);
            if (session != null && session.getAttribute("adminId") != null
                    && "SUPERADMIN".equalsIgnoreCase(String.valueOf(session.getAttribute("rol")))) {
                destino = request.getContextPath() + "/superadmin-librerias.jsp?creada=" +
                    URLEncoder.encode(resultado.getTenant().getSlug(), StandardCharsets.UTF_8);
            }
            response.sendRedirect(destino);
        } else {
            String errorEncoded = URLEncoder.encode(resultado.getMensaje(), StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + "/registro-tienda.jsp?error=" + errorEncoded);
        }
    }

    private String escaparJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\b", "\\b")
                .replace("\f", "\\f")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
