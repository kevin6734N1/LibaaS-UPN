package libreria.dao;

import libreria.models.Tenant;
import libreria.util.ConexionBD;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * TenantDAO - LibaaS
 * Acceso a datos para la tabla 'tenants'.
 * Gestiona tiendas, asignacion de serie (A001-Z001) y correlativos independientes.
 */
public class TenantDAO {

    public Tenant buscarPorSlug(String slug) {
        if (slug == null || slug.isBlank()) return null;
        String sql = "SELECT * FROM tenants WHERE slug = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, slug.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearTenant(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Tenant buscarPorId(int id) {
        try (Connection con = ConexionBD.getConexion()) {
            return buscarPorId(con, id);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Lectura reutilizable sobre una conexión ya abierta (una escritura, una conexión). */
    public Tenant buscarPorId(Connection con, int id) {
        String sql = "SELECT * FROM tenants WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearTenant(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Tenant obtenerPorId(int id) {
        return buscarPorId(id);
    }

    public List<Tenant> listar() {
        List<Tenant> lista = new ArrayList<>();
        String sql = "SELECT * FROM tenants ORDER BY id ASC";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapearTenant(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public boolean guardar(Tenant tenant) {
        String sql = "INSERT INTO tenants (slug, nombre, direccion, telefono, email_contacto, " +
                     "logo_url, color_primario, color_secundario, delivery_activo, activo, " +
                     "plan, serie, ultimo_correlativo, fecha_vencimiento_plan) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, DATE_ADD(NOW(),INTERVAL 30 DAY))";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, tenant.getSlug().toLowerCase().trim());
            ps.setString(2, tenant.getNombre());
            ps.setString(3, tenant.getDireccion());
            ps.setString(4, tenant.getTelefono());
            ps.setString(5, tenant.getEmailContacto());
            ps.setString(6, tenant.getLogoUrl());
            ps.setString(7, tenant.getColorPrimario() != null ? tenant.getColorPrimario() : "#0d6efd");
            ps.setString(8, tenant.getColorSecundario() != null ? tenant.getColorSecundario() : "#6c757d");
            ps.setBoolean(9, tenant.isDeliveryActivo());
            ps.setBoolean(10, tenant.isActivo());
            ps.setString(11, tenant.getPlan() != null ? tenant.getPlan() : "BASICO");
            ps.setString(12, tenant.getSerie());
            ps.setInt(13, tenant.getUltimoCorrelativo());

            int filas = ps.executeUpdate();
            if (filas == 1) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        tenant.setId(keys.getInt(1));
                    }
                }
                return true;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /**
     * Obtiene la siguiente serie disponible entre A001 y Z001.
     * Maximo 26 librerias por especificacion de diseno.
     * No reutiliza series ni permite mas de Z001.
     */
    public synchronized String obtenerSiguienteSerie() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            return obtenerSiguienteSerie(con);
        }
    }

    public synchronized String obtenerSiguienteSerie(Connection con) throws SQLException {
        String sql = "SELECT MAX(SUBSTRING(serie,1,1)) AS max_letra FROM (SELECT CONVERT(serie USING utf8mb4) COLLATE utf8mb4_unicode_ci AS serie FROM tenants UNION SELECT CONVERT(serie USING utf8mb4) COLLATE utf8mb4_unicode_ci FROM series_historial) AS usadas";
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                String maxLetra = rs.getString("max_letra");
                if (maxLetra == null || maxLetra.isBlank()) {
                    return "A001";
                }
                char letra = maxLetra.toUpperCase().charAt(0);
                if (letra >= 'Z') {
                    throw new IllegalStateException("Se ha alcanzado el límite máximo de 26 tiendas (series A001 a Z001 agotadas)");
                }
                char siguienteLetra = (char) (letra + 1);
                return siguienteLetra + "001";
            }
        }
        return "A001";
    }

    /**
     * Registra atómicamente una nueva tienda, su administrador propietario y su categoría base.
     * En caso de cualquier error se realiza rollback total.
     */
    public boolean crearTenantConAdmin(Tenant tenant, libreria.models.Administrador admin, String rawPassword) throws SQLException {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, 0)) {
        String sqlTenant = "INSERT INTO tenants (slug, nombre, direccion, telefono, email_contacto, " +
                "logo_url, color_primario, color_secundario, delivery_activo, activo, " +
                "plan, serie, ultimo_correlativo, fecha_vencimiento_plan) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, DATE_ADD(NOW(),INTERVAL 30 DAY))";

        String sqlAdmin = "INSERT INTO administradores (tenant_id, rol, nombre, email, password_hash, codigo_empleado, activo) " +
                "VALUES (?, 'ADMIN', ?, ?, ?, ?, 1)";

        String sqlCategoria = "INSERT INTO categorias (tenant_id, nombre, icono) VALUES (?, 'General', 'images/productos.png')";

        con.setAutoCommit(false);
            try {
                // 1. Obtener siguiente serie dentro de la transacción
                String serie = obtenerSiguienteSerie(con);
                tenant.setSerie(serie);

                // 2. Insertar Tenant
                try (PreparedStatement ps = con.prepareStatement(sqlTenant, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, tenant.getSlug().toLowerCase().trim());
                    ps.setString(2, tenant.getNombre());
                    ps.setString(3, tenant.getDireccion());
                    ps.setString(4, tenant.getTelefono());
                    ps.setString(5, tenant.getEmailContacto());
                    ps.setString(6, tenant.getLogoUrl());
                    ps.setString(7, tenant.getColorPrimario() != null ? tenant.getColorPrimario() : "#0d6efd");
                    ps.setString(8, tenant.getColorSecundario() != null ? tenant.getColorSecundario() : "#6c757d");
                    ps.setBoolean(9, tenant.isDeliveryActivo());
                    ps.setBoolean(10, tenant.isActivo());
                    ps.setString(11, tenant.getPlan() != null ? tenant.getPlan() : "BASICO");
                    ps.setString(12, tenant.getSerie());

                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            tenant.setId(keys.getInt(1));
                        } else {
                            throw new SQLException("No se pudo obtener el ID del tenant creado");
                        }
                    }
                }

                // 3. Insertar Administrador Propietario
                try (var ps=con.prepareStatement("INSERT INTO series_historial(serie) VALUES (?)")) {
                    ps.setString(1,serie); ps.executeUpdate();
                }
                try (PreparedStatement psAdmin = con.prepareStatement(sqlAdmin, Statement.RETURN_GENERATED_KEYS)) {
                    psAdmin.setInt(1, tenant.getId());
                    psAdmin.setString(2, admin.getNombre());
                    psAdmin.setString(3, admin.getEmail());
                    psAdmin.setString(4, libreria.util.PasswordUtil.hash(rawPassword));
                    psAdmin.setString(5, admin.getCodigoEmpleado() != null ? admin.getCodigoEmpleado() : "EMP-001");

                    psAdmin.executeUpdate();
                    try (ResultSet keys = psAdmin.getGeneratedKeys()) {
                        if (keys.next()) {
                            admin.setId(keys.getInt(1));
                            admin.setTenantId(tenant.getId());
                        }
                    }
                }

                // 4. Insertar categoría por defecto
                try (PreparedStatement psCat = con.prepareStatement(sqlCategoria)) {
                    psCat.setInt(1, tenant.getId());
                    psCat.executeUpdate();
                }

                con.commit();
                return true;
            } catch (Exception ex) {
                con.rollback();
                if (ex instanceof IllegalStateException) {
                    throw (IllegalStateException) ex;
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new SQLException("Error al crear tienda de forma atómica: " + ex.getMessage(), ex);
            } finally {
                con.setAutoCommit(true);
            }

        }
    }

    /**
     * Actualiza la configuración visual y comercial del tenant.
     */
    public boolean actualizarConfiguracion(Tenant tenant) {
        String sql = "UPDATE tenants SET nombre = ?, direccion = ?, telefono = ?, email_contacto = ?, " +
                "logo_url = ?, color_primario = ?, color_secundario = ?, delivery_activo = ?, cupones_activos = ? " +
                "WHERE id = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, tenant.getNombre());
            ps.setString(2, tenant.getDireccion());
            ps.setString(3, tenant.getTelefono());
            ps.setString(4, tenant.getEmailContacto());
            ps.setString(5, tenant.getLogoUrl());
            ps.setString(6, tenant.getColorPrimario() != null ? tenant.getColorPrimario() : "#0d6efd");
            ps.setString(7, tenant.getColorSecundario() != null ? tenant.getColorSecundario() : "#6c757d");
            ps.setBoolean(8, tenant.isDeliveryActivo());
            ps.setBoolean(9, tenant.isCuponesActivos());
            ps.setInt(10, tenant.getId());

            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Incrementa atómicamente el correlativo dentro de la transacción proporcionada
     * usando SELECT ... FOR UPDATE para evitar duplicidad de numeración bajo concurrencia.
     */
    public int incrementarYObtenerCorrelativo(Connection con, int tenantId) throws SQLException {
        String lockSql = "SELECT ultimo_correlativo FROM tenants WHERE id = ? FOR UPDATE";
        int correlativoActual = 0;
        try (PreparedStatement psLock = con.prepareStatement(lockSql)) {
            psLock.setInt(1, tenantId);
            try (ResultSet rs = psLock.executeQuery()) {
                if (rs.next()) {
                    correlativoActual = rs.getInt("ultimo_correlativo");
                } else {
                    throw new SQLException("Tenant con ID " + tenantId + " no encontrado para correlativo");
                }
            }
        }

        // Medida defensiva: asegurar que el correlativo sea estrictamente mayor que cualquier comprobante existente
        String maxCompSql = "SELECT COALESCE(MAX(correlativo), 0) FROM comprobantes WHERE tenant_id = ?";
        try (PreparedStatement psMax = con.prepareStatement(maxCompSql)) {
            psMax.setInt(1, tenantId);
            try (ResultSet rsMax = psMax.executeQuery()) {
                if (rsMax.next()) {
                    int maxComp = rsMax.getInt(1);
                    if (maxComp > correlativoActual) {
                        correlativoActual = maxComp;
                    }
                }
            }
        }

        int nuevoCorrelativo = correlativoActual + 1;
        String updateSql = "UPDATE tenants SET ultimo_correlativo = ? WHERE id = ?";
        try (PreparedStatement psUpdate = con.prepareStatement(updateSql)) {
            psUpdate.setInt(1, nuevoCorrelativo);
            psUpdate.setInt(2, tenantId);
            psUpdate.executeUpdate();
        }

        return nuevoCorrelativo;
    }

    private Tenant mapearTenant(ResultSet rs) throws SQLException {
        Tenant t = new Tenant();
        t.setId(rs.getInt("id"));
        t.setSlug(rs.getString("slug"));
        t.setNombre(rs.getString("nombre"));
        t.setDireccion(rs.getString("direccion"));
        t.setTelefono(rs.getString("telefono"));
        t.setEmailContacto(rs.getString("email_contacto"));
        t.setLogoUrl(rs.getString("logo_url"));
        t.setColorPrimario(rs.getString("color_primario"));
        t.setColorSecundario(rs.getString("color_secundario"));
        t.setDeliveryActivo(rs.getBoolean("delivery_activo"));
        try {
            t.setCuponesActivos(rs.getBoolean("cupones_activos"));
        } catch (SQLException ignored) {
            t.setCuponesActivos(false);
        }
        try {
            t.setFechaVencimientoPlan(rs.getTimestamp("fecha_vencimiento_plan"));
            String est = rs.getString("estado_suscripcion");
            if (est != null) t.setEstadoSuscripcion(est);
            t.setFechaCierreProgramado(rs.getTimestamp("fecha_cierre_programado"));
        } catch (SQLException ignored) {}
        t.setActivo(rs.getBoolean("activo"));
        t.setPlan(rs.getString("plan"));
        t.setSerie(rs.getString("serie"));
        t.setUltimoCorrelativo(rs.getInt("ultimo_correlativo"));
        t.setFechaCreacion(rs.getTimestamp("fecha_creacion"));
        return t;
    }

    public boolean actualizarPlan(int tenantId, String nuevoPlan) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {
        String error = libreria.models.PlanLimits.validarDowngrade(nuevoPlan,contarProductosActivos(con,tenantId),contarVendedoresActivos(con,tenantId));
        if (error != null) throw new IllegalStateException(error);
        String sql = "UPDATE tenants SET plan = ? WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nuevoPlan.toUpperCase().trim());
            ps.setInt(2, tenantId);
            return ps.executeUpdate() > 0;
        }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean renovarPlan(int tenantId, java.util.Date nuevaFechaVencimiento) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {
        String sql = "UPDATE tenants SET fecha_vencimiento_plan = ?, estado_suscripcion = 'VIGENTE', fecha_cierre_programado = NULL WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setTimestamp(1, new java.sql.Timestamp(nuevaFechaVencimiento.getTime()));
            ps.setInt(2, tenantId);
            return ps.executeUpdate() > 0;
        }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean programarCierre(int tenantId, java.util.Date fechaCierre) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {
        String sql = "UPDATE tenants SET fecha_cierre_programado = ?, estado_suscripcion = 'VENCIDA' WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setTimestamp(1, new java.sql.Timestamp(fechaCierre.getTime()));
            ps.setInt(2, tenantId);
            return ps.executeUpdate() > 0;
        }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean cancelarCierre(int tenantId) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {
        String sql = "UPDATE tenants SET fecha_cierre_programado = NULL WHERE id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            return ps.executeUpdate() > 0;
        }

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public int contarProductosActivos(int tenantId) {
        try (Connection con = ConexionBD.getConexion()) {
            return contarProductosActivos(con, tenantId);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    /** Conteo reutilizable sobre una conexión ya abierta (una escritura, una conexión). */
    public int contarProductosActivos(Connection con, int tenantId) {
        String sql = "SELECT COUNT(*) FROM productos WHERE tenant_id = ? AND activo = 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public int contarVendedoresActivos(int tenantId) {
        try (Connection con = ConexionBD.getConexion()) {
            return contarVendedoresActivos(con, tenantId);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    /** Conteo reutilizable sobre una conexión ya abierta (una escritura, una conexión). */
    public int contarVendedoresActivos(Connection con, int tenantId) {
        String sql = "SELECT COUNT(*) FROM administradores WHERE tenant_id = ? AND rol = 'VENDEDOR' AND activo = 1";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }
}
