package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.TenantDAO;
import libreria.models.Tenant;
import libreria.util.TenantContext;
import libreria.util.UploadService;

import java.io.IOException;

/**
 * ConfiguracionServlet - LibaaS
 * Permite al administrador de la tienda actualizar nombre, logo, colores,
 * datos de contacto y disponibilidad de delivery.
 */
@WebServlet(name = "ConfiguracionServlet", urlPatterns = {"/ConfiguracionServlet"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,      // 1 MB en memoria
        maxFileSize = 5 * 1024 * 1024,        // 5 MB máximo por archivo
        maxRequestSize = 10 * 1024 * 1024     // 10 MB total
)
public class ConfiguracionServlet extends HttpServlet {

    private final TenantDAO tenantDAO;

    public ConfiguracionServlet() {
        this(new TenantDAO());
    }

    public ConfiguracionServlet(TenantDAO tenantDAO) {
        this.tenantDAO = tenantDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        Integer tenantId = obtenerTenantId(request);
        if (tenantId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"No hay tienda en la petición\"}");
            return;
        }

        Tenant tenant = tenantDAO.buscarPorId(tenantId);
        if (tenant == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().print("{\"ok\":false,\"error\":\"Tienda no encontrada\"}");
            return;
        }

        response.getWriter().print(String.format(
                "{\"ok\":true,\"id\":%d,\"slug\":\"%s\",\"nombre\":\"%s\",\"direccion\":\"%s\",\"telefono\":\"%s\"," +
                "\"emailContacto\":\"%s\",\"colorPrimario\":\"%s\",\"colorSecundario\":\"%s\",\"deliveryActivo\":%b,\"cuponesActivos\":%b," +
                "\"logoUrl\":\"%s\",\"serie\":\"%s\",\"plan\":\"%s\"}",
                tenant.getId(),
                escapar(tenant.getSlug()),
                escapar(tenant.getNombre()),
                escapar(tenant.getDireccion()),
                escapar(tenant.getTelefono()),
                escapar(tenant.getEmailContacto()),
                escapar(tenant.getColorPrimario()),
                escapar(tenant.getColorSecundario()),
                tenant.isDeliveryActivo(),
                tenant.isCuponesActivos(),
                escapar(tenant.getLogoUrl()),
                escapar(tenant.getSerie()),
                escapar(tenant.getPlan())
        ));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        request.setCharacterEncoding("UTF-8");

        Integer tenantId = obtenerTenantId(request);
        if (tenantId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"No hay tienda en la petición\"}");
            return;
        }
        Tenant tenant = tenantDAO.buscarPorId(tenantId);

        if (tenant == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().print("{\"ok\":false,\"error\":\"Tienda no encontrada\"}");
            return;
        }

        String nombre = request.getParameter("nombre");
        String direccion = request.getParameter("direccion");
        String telefono = request.getParameter("telefono");
        String emailContacto = request.getParameter("emailContacto");
        String colorPrimario = request.getParameter("colorPrimario");
        String colorSecundario = request.getParameter("colorSecundario");
        String deliveryParam = request.getParameter("deliveryActivo");

        if (nombre != null && !nombre.isBlank()) {
            tenant.setNombre(nombre.trim());
        }
        if (direccion != null) {
            tenant.setDireccion(direccion.trim());
        }
        if (telefono != null) {
            tenant.setTelefono(telefono.trim());
        }
        if (emailContacto != null && !emailContacto.isBlank()) {
            tenant.setEmailContacto(emailContacto.trim());
        }

        // Validación estricta de colores hexadecimales para prevenir inyecciones
        if (colorPrimario != null && !colorPrimario.isBlank()) {
            if (!UploadService.esColorHexValido(colorPrimario)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print("{\"ok\":false,\"error\":\"El color primario no tiene un formato hexadecimal válido (#RRGGBB)\"}");
                return;
            }
            tenant.setColorPrimario(colorPrimario.trim());
        }

        if (colorSecundario != null && !colorSecundario.isBlank()) {
            if (!UploadService.esColorHexValido(colorSecundario)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print("{\"ok\":false,\"error\":\"El color secundario no tiene un formato hexadecimal válido (#RRGGBB)\"}");
                return;
            }
            tenant.setColorSecundario(colorSecundario.trim());
        }

        if (deliveryParam != null) {
            tenant.setDeliveryActivo("true".equalsIgnoreCase(deliveryParam) || "1".equals(deliveryParam) || "on".equalsIgnoreCase(deliveryParam));
        }

        String cuponesParam = request.getParameter("cuponesActivos");
        if (cuponesParam != null) {
            tenant.setCuponesActivos("true".equalsIgnoreCase(cuponesParam) || "1".equals(cuponesParam) || "on".equalsIgnoreCase(cuponesParam));
        }

        // Procesar subida opcional de logo
        try {
            Part logoPart = request.getContentType() != null && request.getContentType().startsWith("multipart/")
                ? request.getPart("logo") : null;
            if (logoPart != null && logoPart.getSize() > 0) {
                byte[] bytes = logoPart.getInputStream().readAllBytes();
                String urlGuardada = UploadService.guardarImagen(bytes, logoPart.getSubmittedFileName());
                tenant.setLogoUrl(urlGuardada);
            }
        } catch (ServletException ignored) {
            // No es una petición multipart o no incluye archivo logo
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print(String.format("{\"ok\":false,\"error\":\"%s\"}", escapar(e.getMessage())));
            return;
        }

        boolean actualizado = tenantDAO.actualizarConfiguracion(tenant);
        if (actualizado) {
            response.getWriter().print("{\"ok\":true,\"mensaje\":\"Configuración de tienda actualizada exitosamente\"}");
        } else {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().print("{\"ok\":false,\"error\":\"No se pudo actualizar la configuración\"}");
        }
    }

    private Integer obtenerTenantId(HttpServletRequest request) {
        return TenantContext.resolverTenant(request);
    }

    private String escapar(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
