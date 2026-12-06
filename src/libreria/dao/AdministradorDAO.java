package libreria.dao;

import libreria.models.Administrador;
import libreria.util.ConexionBD;
import libreria.util.PasswordUtil;
import libreria.util.TenantContext;

import java.sql.*;

/**
 * AdministradorDAO - LibaaS
 * Acceso a datos para la tabla "administradores" con soporte multi-tenant y roles.
 */
public class AdministradorDAO {

    /** Valida login de empleado (Admin o Vendedor) para un tenant especifico. */
    public Administrador validarLogin(Integer tenantId, String email, String password, String codigoEmpleado) {
        String sql;
        if (tenantId != null) {
            sql = "SELECT * FROM administradores WHERE tenant_id = ? AND email = ? AND codigo_empleado = ?";
        } else {
            sql = "SELECT * FROM administradores WHERE tenant_id IS NULL AND email = ? AND codigo_empleado = ?";
        }

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            int idx = 1;
            if (tenantId != null) {
                ps.setInt(idx++, tenantId);
            }
            ps.setString(idx++, email);
            ps.setString(idx, codigoEmpleado);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && PasswordUtil.verificar(password, rs.getString("password_hash"))) {
                    Administrador a = mapear(rs);
                    if (a.isActivo()) {
                        return a;
                    }
                    return null; // Cuenta inactiva/suspendida
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Sobrecarga para compatibilidad: busca en el tenant actual o superadmin. */
    public Administrador validarLogin(String email, String password, String codigoEmpleado) {
        Administrador admin = validarLogin(TenantContext.getCurrentTenantId(), email, password, codigoEmpleado);
        if (admin != null) return admin;
        // Intento como SuperAdmin (tenant_id IS NULL)
        return validarLogin(null, email, password, codigoEmpleado);
    }

    /** Busca un administrador por tenant y email. */
    public Administrador buscarPorEmail(Integer tenantId, String email) {
        String sql = tenantId != null ?
                "SELECT * FROM administradores WHERE tenant_id = ? AND email = ?" :
                "SELECT * FROM administradores WHERE tenant_id IS NULL AND email = ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            if (tenantId != null) {
                ps.setInt(1, tenantId);
                ps.setString(2, email);
            } else {
                ps.setString(1, email);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapear(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Administrador buscarPorEmail(String email) {
        Administrador a = buscarPorEmail(TenantContext.getCurrentTenantId(), email);
        if (a != null) return a;
        return buscarPorEmail((Integer) null, email);
    }

    /** Lista todos los vendedores de una tienda específica. */
    public java.util.List<Administrador> listarVendedores(int tenantId) {
        java.util.List<Administrador> lista = new java.util.ArrayList<>();
        String sql = "SELECT * FROM administradores WHERE tenant_id = ? AND rol = 'VENDEDOR' ORDER BY id ASC";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    /** Cuenta los vendedores activos de una tienda para validar cupos. */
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

    /**
     * Crea un nuevo vendedor validando previamente los cupos del plan del tenant.
     */
    public boolean crearVendedor(Administrador vendedor, String rawPassword) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, vendedor.getTenantId() != null ? vendedor.getTenantId() : 0)) {
        if (vendedor.getTenantId() == null) {
            throw new IllegalArgumentException("El vendedor debe pertenecer a un tenant");
        }
        int tenantId = vendedor.getTenantId();

        TenantDAO tenantDAO = new TenantDAO();
        libreria.models.Tenant tenant = tenantDAO.buscarPorId(con, tenantId);
        String plan = tenant != null ? tenant.getPlan() : "BASICO";

        int activos = contarVendedoresActivos(con, tenantId);
        if (!libreria.models.PlanLimits.puedeAgregarVendedor(plan, activos)) {
            throw new IllegalStateException("Se ha alcanzado el límite de vendedores permitidos para el plan " + plan);
        }

        String sql = "INSERT INTO administradores (tenant_id, rol, nombre, email, password_hash, codigo_empleado, activo) " +
                "VALUES (?, 'VENDEDOR', ?, ?, ?, ?, 1)";

        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tenantId);
            ps.setString(2, vendedor.getNombre());
            ps.setString(3, vendedor.getEmail().trim().toLowerCase());
            ps.setString(4, PasswordUtil.hash(rawPassword));
            ps.setString(5, vendedor.getCodigoEmpleado() != null ? vendedor.getCodigoEmpleado() : "VEN-" + System.currentTimeMillis() % 10000);

            int filas = ps.executeUpdate();
            if (filas == 1) {
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        vendedor.setId(keys.getInt(1));
                    }
                }
                return true;
            }
        }
        return false;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Alterna el estado activo de un vendedor asegurando cupos al reactivar.
     */
    public boolean toggleActivo(int tenantId, int vendedorId) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {
            String checkSql = "SELECT activo FROM administradores WHERE id = ? AND tenant_id = ? AND rol = 'VENDEDOR'";
            try (PreparedStatement psCheck = con.prepareStatement(checkSql)) {

                psCheck.setInt(1, vendedorId);
                psCheck.setInt(2, tenantId);
                boolean actualmenteActivo = false;
                try (ResultSet rs = psCheck.executeQuery()) {
                    if (rs.next()) {
                        actualmenteActivo = rs.getBoolean("activo");
                    } else {
                        return false;
                    }
                }

                // Si se desea reactivar, verificar que no supere los cupos
                if (!actualmenteActivo) {
                    TenantDAO tenantDAO = new TenantDAO();
                    libreria.models.Tenant tenant = tenantDAO.buscarPorId(con, tenantId);
                    String plan = tenant != null ? tenant.getPlan() : "BASICO";
                    int activos = contarVendedoresActivos(con, tenantId);
                    if (!libreria.models.PlanLimits.puedeAgregarVendedor(plan, activos)) {
                        throw new IllegalStateException("No se puede reactivar el vendedor: cupo máximo alcanzado para el plan " + plan);
                    }
                }

                String updateSql = "UPDATE administradores SET activo = NOT activo WHERE id = ? AND tenant_id = ? AND rol = 'VENDEDOR'";
                try (PreparedStatement psUpdate = con.prepareStatement(updateSql)) {
                    psUpdate.setInt(1, vendedorId);
                    psUpdate.setInt(2, tenantId);
                    return psUpdate.executeUpdate() == 1;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private Administrador mapear(ResultSet rs) throws SQLException {
        Administrador a = new Administrador();
        a.setId(rs.getInt("id"));
        int tId = rs.getInt("tenant_id");
        a.setTenantId(rs.wasNull() ? null : tId);
        try {
            a.setRol(rs.getString("rol"));
        } catch (SQLException ignored) {}
        a.setNombre(rs.getString("nombre"));
        a.setEmail(rs.getString("email"));
        a.setCodigoEmpleado(rs.getString("codigo_empleado"));
        a.setFechaRegistro(rs.getTimestamp("fecha_registro"));
        try {
            a.setActivo(rs.getBoolean("activo"));
        } catch (SQLException ignored) {}
        return a;
    }
}
