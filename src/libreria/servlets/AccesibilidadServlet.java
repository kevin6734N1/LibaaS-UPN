package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.PreferenciasAccesibilidadDAO;
import libreria.models.PreferenciaAccesibilidad;
import libreria.util.TenantContext;

import java.io.IOException;
import java.util.Set;
import java.util.Locale;

/**
 * AccesibilidadServlet - LibaaS
 * Gestión del sistema universal de daltonismo (ODS10) compartido por todas las tiendas.
 * Permite cambiar y consultar modos de daltonismo para visitantes (sesión/cookie)
 * y compradores autenticados (persistencia en base de datos).
 */
@WebServlet(name = "AccesibilidadServlet", urlPatterns = {"/api/accesibilidad", "/AccesibilidadServlet"})
public class AccesibilidadServlet extends HttpServlet {

    public static final Set<String> MODOS_PERMITIDOS = Set.of(
            "ninguno", "protanopia", "deuteranopia", "tritanopia"
    );

    private final PreferenciasAccesibilidadDAO dao;

    public AccesibilidadServlet() {
        this(new PreferenciasAccesibilidadDAO());
    }

    public AccesibilidadServlet(PreferenciasAccesibilidadDAO dao) {
        this.dao = dao;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        int tenantId = obtenerTenantId(request);

        HttpSession session = request.getSession(false);
        Integer clienteId = null;
        if (session != null) {
            Object cid = session.getAttribute("clienteId");
            if (cid instanceof Integer) {
                clienteId = (Integer) cid;
            }
        }

        String modo = null;
        String origen = "defecto";

        // 1. Si está autenticado, intentar cargar de la BD
        if (clienteId != null && clienteId > 0 && tenantId > 0) {
            PreferenciaAccesibilidad pref = dao.obtenerPorCliente(tenantId, clienteId);
            if (pref != null && pref.getTipoDaltonismo() != null) {
                modo = pref.getTipoDaltonismo();
                origen = "cuenta";
            }
        }

        // 2. Si no, consultar atributo de sesión
        if (modo == null && session != null) {
            modo = (String) session.getAttribute("modo_daltonismo");
            if (modo != null) origen = "sesion";
        }

        // 3. Si no, consultar cookie del navegador
        if (modo == null) {
            Cookie[] cookies = request.getCookies();
            if (cookies != null) {
                for (Cookie c : cookies) {
                    if ("modo_daltonismo".equals(c.getName())) {
                        modo = c.getValue();
                        origen = "cookie";
                        break;
                    }
                }
            }
        }

        modo = modo != null ? modo.trim().toLowerCase(Locale.ROOT) : null;
        if (modo == null || !MODOS_PERMITIDOS.contains(modo)) {
            modo = "ninguno";
            origen = "defecto";
        }

        response.getWriter().print(String.format(
                "{\"ok\":true,\"modo\":\"%s\",\"origen\":\"%s\",\"opciones\":[\"ninguno\",\"protanopia\",\"deuteranopia\",\"tritanopia\"]}",
                escapar(modo), origen
        ));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        request.setCharacterEncoding("UTF-8");

        String modo = request.getParameter("modo");
        if (modo == null || !MODOS_PERMITIDOS.contains(modo.trim().toLowerCase(Locale.ROOT))) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Modo de daltonismo inválido. Opciones permitidas: ninguno, protanopia, deuteranopia, tritanopia\"}");
            return;
        }

        String modoNormalizado = modo.trim().toLowerCase(Locale.ROOT);

        // 1. Guardar en sesión
        HttpSession session = request.getSession();
        session.setAttribute("modo_daltonismo", modoNormalizado);

        // 2. Guardar en Cookie de 30 días para persistencia en visitas posteriores
        Cookie cookie = new Cookie("modo_daltonismo", modoNormalizado);
        cookie.setPath("/");
        cookie.setMaxAge(30 * 24 * 3600);
        response.addCookie(cookie);

        // 3. Si hay comprador autenticado, persistir en BD para su cuenta
        Integer clienteId = null;
        Object cid = session.getAttribute("clienteId");
        if (cid instanceof Integer) {
            clienteId = (Integer) cid;
        }

        int tenantId = obtenerTenantId(request);
        if (clienteId != null && clienteId > 0 && tenantId > 0) {
            dao.guardarOActualizar(tenantId, clienteId, modoNormalizado);
        }

        response.getWriter().print(String.format(
                "{\"ok\":true,\"modo\":\"%s\",\"mensaje\":\"Preferencia de daltonismo guardada exitosamente\"}",
                escapar(modoNormalizado)
        ));
    }

    private int obtenerTenantId(HttpServletRequest request) {
        // C3: resolución explícita (contexto → sesión → parámetro); nunca tienda 1.
        Integer tenantId = TenantContext.resolverTenant(request);
        return tenantId != null ? tenantId : -1; // Sin tienda: el DAO/receptor devolverá lista vacía o rechazará
    }

    private String escapar(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
