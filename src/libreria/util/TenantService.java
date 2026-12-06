package libreria.util;

import libreria.dao.AdministradorDAO;
import libreria.dao.TenantDAO;
import libreria.models.Administrador;
import libreria.models.Tenant;
import libreria.servlets.AltaTiendaDTO;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * TenantService - LibaaS
 * Servicio de lógica de negocio para validación y alta atómica de nuevas tiendas (tenants).
 */
public class TenantService {

    private static final Pattern SLUG_PATTERN = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    public static final Set<String> RESERVED_SLUGS = Set.of(
            "css", "js", "images", "assets", "favicon.ico", "static",
            "web-inf", "meta-inf", "health", "salud", "api", "404.jsp",
            "uploads", "registro-tienda", "superadmin", "login", "registro",
            "carrito", "reportes", "admin", "clientes", "productos", "pedidos", "plataformaservlet"
    );

    private final TenantDAO tenantDAO;

    public TenantService() {
        this(new TenantDAO(), new AdministradorDAO());
    }

    public TenantService(TenantDAO tenantDAO, AdministradorDAO adminDAO) {
        this.tenantDAO = tenantDAO;
    }

    public static boolean esSlugReservado(String slug) {
        if (slug == null) return true;
        return RESERVED_SLUGS.contains(slug.trim().toLowerCase());
    }

    public static boolean esSlugValido(String slug) {
        if (slug == null) return false;
        String s = slug.trim().toLowerCase();
        if (esSlugReservado(s)) return false;
        return SLUG_PATTERN.matcher(s).matches();
    }

    public ResultadoAlta registrarTienda(AltaTiendaDTO dto) {
        if (dto == null) {
            return ResultadoAlta.fallo("Los datos de registro son obligatorios");
        }

        // 1. Validar campos requeridos
        if (dto.getSlug() == null || dto.getSlug().isBlank()) {
            return ResultadoAlta.fallo("El slug de la tienda es obligatorio");
        }
        if (dto.getNombreTienda() == null || dto.getNombreTienda().isBlank()) {
            return ResultadoAlta.fallo("El nombre comercial de la tienda es obligatorio");
        }
        if (dto.getNombreAdmin() == null || dto.getNombreAdmin().isBlank()) {
            return ResultadoAlta.fallo("El nombre del propietario es obligatorio");
        }
        if (dto.getEmailAdmin() == null || dto.getEmailAdmin().isBlank()) {
            return ResultadoAlta.fallo("El correo del propietario es obligatorio");
        }
        if (dto.getPasswordAdmin() == null || dto.getPasswordAdmin().length() < 6) {
            return ResultadoAlta.fallo("La contraseña debe tener al menos 6 caracteres");
        }

        String slug = dto.getSlug().trim().toLowerCase();

        // 2. Validar formato de slug
        if (esSlugReservado(slug)) {
            return ResultadoAlta.fallo("El slug '" + slug + "' es un identificador reservado del sistema");
        }
        if (!SLUG_PATTERN.matcher(slug).matches()) {
            return ResultadoAlta.fallo("El slug solo puede contener letras minúsculas, números y guiones sencillos");
        }

        // 3. Validar si ya existe el slug
        Tenant existente = tenantDAO.buscarPorSlug(slug);
        if (existente != null) {
            return ResultadoAlta.fallo("El slug '" + slug + "' ya está en uso. Por favor elige otro");
        }

        // 4. Preparar objetos para alta atómica
        Tenant nuevoTenant = new Tenant();
        nuevoTenant.setSlug(slug);
        nuevoTenant.setNombre(dto.getNombreTienda().trim());
        nuevoTenant.setDireccion(dto.getDireccion() != null ? dto.getDireccion().trim() : null);
        nuevoTenant.setTelefono(dto.getTelefono() != null ? dto.getTelefono().trim() : null);
        nuevoTenant.setEmailContacto(dto.getEmailContacto() != null ? dto.getEmailContacto().trim() : dto.getEmailAdmin().trim());
        nuevoTenant.setPlan(dto.getPlan() != null ? dto.getPlan().trim().toUpperCase() : "BASICO");
        nuevoTenant.setDeliveryActivo(false);
        nuevoTenant.setActivo(true);

        Administrador nuevoAdmin = new Administrador();
        nuevoAdmin.setNombre(dto.getNombreAdmin().trim());
        nuevoAdmin.setEmail(dto.getEmailAdmin().trim().toLowerCase());
        nuevoAdmin.setRol("ADMIN");
        String codEmpleado = dto.getCodigoEmpleado() != null && !dto.getCodigoEmpleado().isBlank() ?
                dto.getCodigoEmpleado().trim() : "EMP-001";
        nuevoAdmin.setCodigoEmpleado(codEmpleado);

        try {
            boolean exito = tenantDAO.crearTenantConAdmin(nuevoTenant, nuevoAdmin, dto.getPasswordAdmin());
            if (!exito) {
                return ResultadoAlta.fallo("No se pudo completar la creación de la tienda. Inténtelo nuevamente");
            }
            return ResultadoAlta.exito("Tienda creada exitosamente", nuevoTenant, nuevoAdmin);
        } catch (IllegalStateException e) {
            return ResultadoAlta.fallo(e.getMessage());
        } catch (Exception e) {
            return ResultadoAlta.fallo("Error durante el registro: " + e.getMessage());
        }
    }

    public static class ResultadoAlta {
        private final boolean exito;
        private final String mensaje;
        private final Tenant tenant;
        private final Administrador admin;

        private ResultadoAlta(boolean exito, String mensaje, Tenant tenant, Administrador admin) {
            this.exito = exito;
            this.mensaje = mensaje;
            this.tenant = tenant;
            this.admin = admin;
        }

        public static ResultadoAlta exito(String mensaje, Tenant tenant, Administrador admin) {
            return new ResultadoAlta(true, mensaje, tenant, admin);
        }

        public static ResultadoAlta fallo(String mensaje) {
            return new ResultadoAlta(false, mensaje, null, null);
        }

        public boolean isExito() { return exito; }
        public String getMensaje() { return mensaje; }
        public Tenant getTenant() { return tenant; }
        public Administrador getAdmin() { return admin; }
    }
}
