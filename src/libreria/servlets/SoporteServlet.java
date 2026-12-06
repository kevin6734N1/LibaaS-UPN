package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.SoporteDAO;
import libreria.models.PermisoSoporte;
import libreria.util.TenantContext;

import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * SoporteServlet - LibaaS (Semana 3B)
 * Gestión de concesión, consulta, auditoría y revocación de soporte técnico autorizado.
 *
 * Reglas de seguridad:
 * - Solo el ADMIN propietario de la tienda puede autorizar o revocar soporte para su tenant.
 * - El SuperAdmin NO puede auto-autorizarse (HTTP 403 Forbidden).
 * - El Vendedor no tiene acceso a soporte (HTTP 403 Forbidden).
 * - Cada concesión dura exactamente 1 hora y puede ser revocada de inmediato.
 * - Las solicitudes o tiendas con plan MAX son identificadas con etiqueta VIP.
 */
@WebServlet(name = "SoporteServlet", urlPatterns = {"/soporte", "/SoporteServlet"})
public class SoporteServlet extends HttpServlet {

    private final SoporteDAO soporteDAO;

    public SoporteServlet() {
        this(new SoporteDAO());
    }

    public SoporteServlet(SoporteDAO soporteDAO) {
        this.soporteDAO = soporteDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Sesión requerida.\"}");
            return;
        }

        String rol = (String) session.getAttribute("rol");
        if (rol == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Rol no asignado.\"}");
            return;
        }

        if ("VENDEDOR".equalsIgnoreCase(rol)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"ok\":false,\"error\":\"El rol Vendedor no tiene acceso a soporte técnico.\"}");
            return;
        }

        String accion = request.getParameter("accion");
        if (accion == null) accion = "estado";

        if ("SUPERADMIN".equalsIgnoreCase(rol)) {
            if ("listarSolicitudes".equalsIgnoreCase(accion) || "listar".equalsIgnoreCase(accion)) {
                listarSolicitudesSuperAdmin(request, response);
                return;
            }
        }

        // Flujo del Admin de tienda
        if ("ADMIN".equalsIgnoreCase(rol)) {
            consultarEstadoTenant(request, response);
            return;
        }

        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        out.print("{\"ok\":false,\"error\":\"Acción no soportada.\"}");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        PrintWriter out = response.getWriter();

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Sesión requerida.\"}");
            return;
        }

        String rol = (String) session.getAttribute("rol");
        if ("SUPERADMIN".equalsIgnoreCase(rol)) {
            // El SuperAdmin no puede auto-autorizarse bajo ninguna circunstancia
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"ok\":false,\"error\":\"El SuperAdmin no puede auto-autorizarse. El soporte debe ser concedido explícitamente por el dueño de la tienda.\"}");
            return;
        }

        if (!"ADMIN".equalsIgnoreCase(rol)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"ok\":false,\"error\":\"Solo el administrador de la tienda puede autorizar o revocar soporte.\"}");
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

        String accion = request.getParameter("accion");
        if ("autorizar".equalsIgnoreCase(accion)) {
            autorizarSoporte(request, response, tenantId);
        } else if ("revocar".equalsIgnoreCase(accion)) {
            revocarSoporte(request, response, tenantId);
        } else {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"Acción no soportada.\"}");
        }
    }

    private void consultarEstadoTenant(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        HttpSession session = request.getSession(false);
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

        PermisoSoporte activo = soporteDAO.obtenerPermisoActivoCualquiera(tenantId);
        List<Map<String, Object>> superadmins = soporteDAO.listarSuperAdminsDisponibles();
        List<PermisoSoporte> historial = soporteDAO.listarPermisosPorTenant(tenantId);

        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"ok\":true,");
        sb.append("\"tienePermisoActivo\":").append(activo != null).append(",");

        if (activo != null) {
            sb.append("\"permisoId\":").append(activo.getId()).append(",");
            sb.append("\"superadminId\":").append(activo.getSuperadminId()).append(",");
            sb.append("\"superadminNombre\":\"").append(escapar(activo.getSuperadminNombre())).append("\",");
            sb.append("\"fechaInicio\":\"").append(fmt.format(activo.getFechaInicio())).append("\",");
            sb.append("\"fechaFin\":\"").append(fmt.format(activo.getFechaFin())).append("\",");
            sb.append("\"alcance\":\"").append(escapar(activo.getAlcance())).append("\",");
            sb.append("\"motivo\":\"").append(escapar(activo.getMotivo())).append("\",");
            sb.append("\"minutosRestantes\":").append(activo.getMinutosRestantes()).append(",");
        }

        sb.append("\"superadminsDisponibles\":[");
        for (int i = 0; i < superadmins.size(); i++) {
            if (i > 0) sb.append(",");
            Map<String, Object> sa = superadmins.get(i);
            sb.append("{\"id\":").append(sa.get("id")).append(",")
              .append("\"nombre\":\"").append(escapar(String.valueOf(sa.get("nombre")))).append("\",")
              .append("\"email\":\"").append(escapar(String.valueOf(sa.get("email")))).append("\"}");
        }
        sb.append("],");

        sb.append("\"historial\":[");
        for (int i = 0; i < historial.size(); i++) {
            if (i > 0) sb.append(",");
            PermisoSoporte p = historial.get(i);
            sb.append("{\"id\":").append(p.getId()).append(",")
              .append("\"superadminNombre\":\"").append(escapar(p.getSuperadminNombre())).append("\",")
              .append("\"fechaInicio\":\"").append(fmt.format(p.getFechaInicio())).append("\",")
              .append("\"fechaFin\":\"").append(fmt.format(p.getFechaFin())).append("\",")
              .append("\"alcance\":\"").append(escapar(p.getAlcance())).append("\",")
              .append("\"motivo\":\"").append(escapar(p.getMotivo())).append("\",")
              .append("\"revocado\":").append(p.isRevocado()).append(",")
              .append("\"vigente\":").append(p.isVigente()).append("}");
        }
        sb.append("]}");

        out.print(sb.toString());
    }

    private void listarSolicitudesSuperAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        List<Map<String, Object>> lista = soporteDAO.listarSolicitudesSoporteSuperAdmin();
        Integer adminId = (Integer) request.getSession(false).getAttribute("adminId");
        lista = lista.stream().filter(m -> Boolean.TRUE.equals(m.get("tienePermisoActivo"))
            && Objects.equals(adminId, m.get("superadminId"))).toList();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < lista.size(); i++) {
            if (i > 0) sb.append(",");
            Map<String, Object> m = lista.get(i);
            sb.append("{")
              .append("\"tenantId\":").append(m.get("tenantId")).append(",")
              .append("\"slug\":\"").append(escapar((String) m.get("slug"))).append("\",")
              .append("\"nombre\":\"").append(escapar((String) m.get("nombre"))).append("\",")
              .append("\"plan\":\"").append(escapar((String) m.get("plan"))).append("\",")
              .append("\"esPrioridadVIP\":").append(m.get("esPrioridadVIP")).append(",")
              .append("\"tienePermisoActivo\":").append(m.get("tienePermisoActivo"));

            if (Boolean.TRUE.equals(m.get("tienePermisoActivo"))) {
                sb.append(",")
                  .append("\"permisoId\":").append(m.get("permisoId")).append(",")
                  .append("\"superadminId\":").append(m.get("superadminId")).append(",")
                  .append("\"superadminNombre\":\"").append(escapar((String) m.get("superadminNombre"))).append("\",")
                  .append("\"alcance\":\"").append(escapar((String) m.get("alcance"))).append("\",")
                  .append("\"motivo\":\"").append(escapar((String) m.get("motivo"))).append("\",")
                  .append("\"minutosRestantes\":").append(m.get("minutosRestantes"));

                Date fin = (Date) m.get("fechaFin");
                if (fin != null) {
                    sb.append(",\"fechaFin\":\"").append(fmt.format(fin)).append("\"");
                }
            }
            sb.append("}");
        }
        sb.append("]");
        out.print(sb.toString());
    }

    private void autorizarSoporte(HttpServletRequest request, HttpServletResponse response, int tenantId) throws IOException {
        PrintWriter out = response.getWriter();

        String superadminIdStr = request.getParameter("superadmin_id");
        if (superadminIdStr == null || superadminIdStr.isBlank()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"superadmin_id requerido.\"}");
            return;
        }

        int superadminId;
        try {
            superadminId = Integer.parseInt(superadminIdStr.trim());
        } catch (NumberFormatException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"superadmin_id inválido.\"}");
            return;
        }

        String alcance = request.getParameter("alcance");
        if (alcance == null || alcance.isBlank()) {
            alcance = PermisoSoporte.ALCANCE_DIAGNOSTICO;
        }
        String motivo = request.getParameter("motivo");
        if (motivo == null || motivo.isBlank()) {
            motivo = "Soporte técnico solicitado por el administrador";
        }

        try {
            // Revocar permisos anteriores activos para que solo exista uno vigente a la vez
            soporteDAO.revocarPermisosActivos(tenantId);

            PermisoSoporte permiso = soporteDAO.concederPermiso(tenantId, superadminId, alcance, motivo);
            if (permiso != null) {
                soporteDAO.registrarAuditoria(permiso.getId(), tenantId, superadminId, "AUTORIZAR_SOPORTE", "Alcance: " + alcance + " | Motivo: " + motivo);
                out.print("{\"ok\":true,\"mensaje\":\"Soporte técnico autorizado exitosamente por 1 hora.\",\"permisoId\":" + permiso.getId() + "}");
            } else {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                out.print("{\"ok\":false,\"error\":\"No se pudo registrar la autorización en base de datos.\"}");
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"ok\":false,\"error\":\"Error de base de datos al autorizar soporte.\"}");
        }
    }

    private void revocarSoporte(HttpServletRequest request, HttpServletResponse response, int tenantId) throws IOException {
        PrintWriter out = response.getWriter();
        PermisoSoporte anterior = soporteDAO.obtenerPermisoActivoCualquiera(tenantId);
        String permisoIdStr = request.getParameter("permiso_id");
        boolean ok = false;

        if (permisoIdStr != null && !permisoIdStr.isBlank()) {
            try {
                int permisoId = Integer.parseInt(permisoIdStr.trim());
                ok = soporteDAO.revocarPermiso(tenantId, permisoId);
            } catch (NumberFormatException ignored) {}
        }

        if (!ok) {
            // Revocar cualquier permiso activo del tenant
            ok = soporteDAO.revocarPermisosActivos(tenantId);
        }

        if (ok) {
            Integer ownerId = (Integer) request.getSession(false).getAttribute("adminId");
            if (anterior != null || ownerId != null) {
                soporteDAO.registrarAuditoria(null, tenantId, anterior != null ? anterior.getSuperadminId() : ownerId,
                    "REVOCAR_SOPORTE", "Acceso revocado por el dueño #" + ownerId);
            }
            out.print("{\"ok\":true,\"mensaje\":\"El acceso de soporte técnico ha sido revocado de forma inmediata.\"}");
        } else {
            out.print("{\"ok\":true,\"mensaje\":\"No había permisos de soporte activos que revocar.\"}");
        }
    }

    private String escapar(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
