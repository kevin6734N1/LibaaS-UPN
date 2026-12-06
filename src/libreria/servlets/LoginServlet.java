package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.regex.Pattern;

import libreria.dao.AdministradorDAO;
import libreria.dao.ClienteDAO;
import libreria.models.Administrador;
import libreria.models.Cliente;
import libreria.util.ControlIntentosLogin;
import libreria.util.TenantContext;

/**
 * LoginServlet - Libreria Brenda
 *
 * Antes login.jsp nunca llamaba a este servlet: el "login" era una
 * simulacion 100% en JavaScript contra dos credenciales fijas escritas en
 * el HTML, por eso ningun cliente registrado de verdad podia entrar y la
 * sesion nunca se creaba. Ahora login.jsp hace un fetch real hacia aqui.
 *
 * Responde en JSON (en vez de sendRedirect) porque login.jsp lo consume
 * con fetch(), igual que el resto de servlets del proyecto.
 */
@WebServlet("/LoginServlet")
public class LoginServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    // Validacion basica de formato (no pretende ser 100% RFC 5322, solo
    // filtrar entradas obviamente invalidas antes de tocar la BD).
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final ClienteDAO clienteDAO;
    private final AdministradorDAO administradorDAO;

    public LoginServlet() {
        this(new ClienteDAO(), new AdministradorDAO());
    }

    public LoginServlet(ClienteDAO clienteDAO, AdministradorDAO administradorDAO) {
        this.clienteDAO = clienteDAO;
        this.administradorDAO = administradorDAO;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        String email    = request.getParameter("email");
        String password = request.getParameter("password");
        String rol      = request.getParameter("rol");
        String codigo   = request.getParameter("codigo");

        if (email == null || email.isEmpty() || password == null || password.isEmpty() || rol == null) {
            out.print("{\"ok\":false,\"error\":\"Completa todos los campos.\"}");
            return;
        }

        email = email.trim();

        if (!EMAIL_PATTERN.matcher(email).matches()) {
            out.print("{\"ok\":false,\"error\":\"Ingresa un correo con formato válido.\"}");
            return;
        }

        // Proteccion contra fuerza bruta: si este email ya acumulo demasiados
        // intentos fallidos, se corta aqui, antes de tocar la BD.
        if (ControlIntentosLogin.estaBloqueado(email)) {
            long min = ControlIntentosLogin.minutosRestantes(email);
            out.print("{\"ok\":false,\"error\":\"Demasiados intentos fallidos. Intenta de nuevo en " + min + " minuto(s).\"}");
            return;
        }

        if ("cliente".equals(rol)) {

            Integer tenantIdDeCliente = TenantContext.resolverTenant(request);
            if (tenantIdDeCliente == null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"ok\":false,\"error\":\"Accede desde tu tienda (/nombre-tienda/login.jsp) o indica una tienda válida.\"}");
                return;
            }
            Cliente cliente = this.clienteDAO.validarLogin(tenantIdDeCliente, email, password);

            if (cliente != null) {
                ControlIntentosLogin.registrarExito(email);
                request.getSession();
                request.changeSessionId();
                HttpSession session = request.getSession();
                session.setAttribute("usuario", email);
                session.setAttribute("rol", "cliente");
                session.removeAttribute("adminId");
                session.removeAttribute("adminNombre");
                session.setAttribute("tenant_id", cliente.getTenantId());
                session.setAttribute("clienteEmail", email);
                session.setAttribute("clienteId", cliente.getId());
                session.setAttribute("clienteNombre", cliente.getNombreCompleto());
                out.print("{\"ok\":true,\"redirect\":\"index.jsp\"}");
            } else {
                ControlIntentosLogin.registrarFallo(email);
                out.print("{\"ok\":false,\"error\":\"Correo o contraseña incorrectos.\"}");
            }

        } else if ("admin".equals(rol)) {

            // C3: el empleado/superadmin también resuelve su tienda de forma
            // explícita; sin slug/sesión/parámetro se rechaza en vez de
            // asumir la tienda 1 (evita 500 implícito y busquedas cruzadas).
            Integer tenantIdDeAdmin = TenantContext.resolverTenant(request);
            if (tenantIdDeAdmin == null) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"ok\":false,\"error\":\"Accede desde tu tienda (/nombre-tienda/login.jsp) o indica una tienda válida.\"}");
                return;
            }
            Administrador admin = this.administradorDAO.validarLogin(tenantIdDeAdmin, email, password, codigo);
            if (admin == null) {
                // Intento como SuperAdmin (tenant_id IS NULL); los superadmins
                // son globales por diseño (F6), no pertenecen a ninguna tienda.
                admin = this.administradorDAO.validarLogin(null, email, password, codigo);
            }

            if (admin != null) {
                ControlIntentosLogin.registrarExito(email);
                request.getSession();
                request.changeSessionId();
                HttpSession session = request.getSession();
                if (admin.esSuperAdmin()) session = libreria.util.TenantRequest.globalSession(session);
                session.removeAttribute("clienteId");
                session.removeAttribute("clienteEmail");
                session.setAttribute("usuario", email);
                session.setAttribute("rol", admin.getRol() != null ? admin.getRol() : "ADMIN");
                session.setAttribute("tenant_id", admin.getTenantId());
                session.setAttribute("adminId", admin.getId());
                session.setAttribute("adminNombre", admin.getNombre());
                out.print("{\"ok\":true,\"redirect\":\"" + (admin.esSuperAdmin() ? request.getContextPath() + "/superadmin.jsp" : "admin.jsp") + "\"}");
            } else {
                ControlIntentosLogin.registrarFallo(email);
                out.print("{\"ok\":false,\"error\":\"Credenciales de empleado incorrectas.\"}");
            }

        } else {
            out.print("{\"ok\":false,\"error\":\"Rol no reconocido.\"}");
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect("login.jsp");
    }
}
