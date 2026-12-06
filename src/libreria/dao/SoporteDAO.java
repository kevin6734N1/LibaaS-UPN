package libreria.dao;

import libreria.models.PermisoSoporte;
import libreria.util.ConexionBD;

import java.sql.*;
import java.util.*;

/**
 * SoporteDAO - LibaaS (Semana 3B)
 * Gestión y persistencia de autorizaciones de soporte técnico temporal y auditoría.
 */
public class SoporteDAO {

    public PermisoSoporte concederPermiso(int tenantId, int superadminId, String alcance, String motivo) throws SQLException {
        // Duración exacta: 1 hora
        // DATETIME has second precision; truncate rather than letting MySQL round
        // the start into the next second and temporarily reject a new grant.
        long ahoraMillis = (System.currentTimeMillis() / 1000L) * 1000L;
        Timestamp inicio = new Timestamp(ahoraMillis);
        Timestamp fin = new Timestamp(ahoraMillis + (60L * 60L * 1000L));

        String sql = "INSERT INTO permisos_soporte (tenant_id, superadmin_id, fecha_inicio, fecha_fin, alcance, motivo) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, superadminId);
            ps.setTimestamp(3, inicio);
            ps.setTimestamp(4, fin);
            ps.setString(5, (alcance != null && !alcance.isBlank()) ? alcance : PermisoSoporte.ALCANCE_DIAGNOSTICO);
            ps.setString(6, motivo);

            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    PermisoSoporte p = new PermisoSoporte(tenantId, superadminId, inicio, fin, alcance, motivo);
                    p.setId(rs.getInt(1));
                    return p;
                }
            }
        }
        return null;
    }

    public boolean revocarPermiso(int tenantId, int permisoId) {
        String sql = "UPDATE permisos_soporte SET revocado_at = NOW() WHERE tenant_id = ? AND id = ? AND revocado_at IS NULL";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setInt(2, permisoId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean revocarPermisosActivos(int tenantId) {
        String sql = "UPDATE permisos_soporte SET revocado_at = NOW() WHERE tenant_id = ? AND revocado_at IS NULL AND fecha_fin > NOW()";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public PermisoSoporte obtenerPermisoActivo(int tenantId, int superadminId) {
        String sql = "SELECT p.*, a.nombre AS superadmin_nombre FROM permisos_soporte p " +
                     "INNER JOIN administradores a ON p.superadmin_id = a.id " +
                     "WHERE p.tenant_id = ? AND p.superadmin_id = ? AND p.revocado_at IS NULL AND p.fecha_fin > NOW() " +
                     "ORDER BY p.id DESC LIMIT 1";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setInt(2, superadminId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearPermiso(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public PermisoSoporte obtenerPermisoActivoCualquiera(int tenantId) {
        String sql = "SELECT p.*, a.nombre AS superadmin_nombre FROM permisos_soporte p " +
                     "INNER JOIN administradores a ON p.superadmin_id = a.id " +
                     "WHERE p.tenant_id = ? AND p.revocado_at IS NULL AND p.fecha_fin > NOW() " +
                     "ORDER BY p.id DESC LIMIT 1";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearPermiso(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public List<PermisoSoporte> listarPermisosPorTenant(int tenantId) {
        List<PermisoSoporte> lista = new ArrayList<>();
        String sql = "SELECT p.*, a.nombre AS superadmin_nombre FROM permisos_soporte p " +
                     "INNER JOIN administradores a ON p.superadmin_id = a.id " +
                     "WHERE p.tenant_id = ? ORDER BY p.id DESC LIMIT 20";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearPermiso(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> listarSuperAdminsDisponibles() {
        List<Map<String, Object>> lista = new ArrayList<>();
        String sql = "SELECT id, nombre, email FROM administradores WHERE rol = 'SUPERADMIN' AND activo = 1 ORDER BY nombre ASC";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> sa = new LinkedHashMap<>();
                sa.put("id", rs.getInt("id"));
                sa.put("nombre", rs.getString("nombre"));
                sa.put("email", rs.getString("email"));
                lista.add(sa);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> listarSolicitudesSoporteSuperAdmin() {
        List<Map<String, Object>> lista = new ArrayList<>();
        // Consulta las tiendas con su plan y si tienen un permiso de soporte activo
        String sql = "SELECT t.id AS tenant_id, t.slug, t.nombre, t.plan, " +
                     "       p.id AS permiso_id, p.superadmin_id, p.fecha_inicio, p.fecha_fin, p.alcance, p.motivo, " +
                     "       a.nombre AS superadmin_nombre " +
                     "FROM tenants t " +
                     "LEFT JOIN permisos_soporte p ON (p.tenant_id = t.id AND p.revocado_at IS NULL AND p.fecha_fin > NOW()) " +
                     "LEFT JOIN administradores a ON p.superadmin_id = a.id " +
                     "WHERE t.activo = 1 " +
                     "ORDER BY (t.plan = 'MAX') DESC, (p.id IS NOT NULL) DESC, t.nombre ASC";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("tenantId", rs.getInt("tenant_id"));
                m.put("slug", rs.getString("slug"));
                m.put("nombre", rs.getString("nombre"));
                String plan = rs.getString("plan");
                m.put("plan", plan);
                m.put("esPrioridadVIP", "MAX".equalsIgnoreCase(plan));

                int permisoId = rs.getInt("permiso_id");
                boolean tienePermisoActivo = !rs.wasNull() && permisoId > 0;
                m.put("tienePermisoActivo", tienePermisoActivo);

                if (tienePermisoActivo) {
                    m.put("permisoId", permisoId);
                    m.put("superadminId", rs.getInt("superadmin_id"));
                    m.put("superadminNombre", rs.getString("superadmin_nombre"));
                    m.put("fechaInicio", rs.getTimestamp("fecha_inicio"));
                    m.put("fechaFin", rs.getTimestamp("fecha_fin"));
                    m.put("alcance", rs.getString("alcance"));
                    m.put("motivo", rs.getString("motivo"));

                    long diff = rs.getTimestamp("fecha_fin").getTime() - System.currentTimeMillis();
                    int minutos = diff > 0 ? (int) Math.ceil(diff / (1000.0 * 60)) : 0;
                    m.put("minutosRestantes", minutos);
                }
                lista.add(m);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public void registrarAuditoria(Integer permisoId, int tenantId, int superadminId, String accion, String detalle) {
        String sql = "INSERT INTO auditoria_soporte (permiso_soporte_id, tenant_id, superadmin_id, accion, detalle) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (permisoId != null) {
                ps.setInt(1, permisoId);
            } else {
                ps.setNull(1, Types.INTEGER);
            }
            ps.setInt(2, tenantId);
            ps.setInt(3, superadminId);
            ps.setString(4, accion);
            ps.setString(5, detalle);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private PermisoSoporte mapearPermiso(ResultSet rs) throws SQLException {
        PermisoSoporte p = new PermisoSoporte();
        p.setId(rs.getInt("id"));
        p.setTenantId(rs.getInt("tenant_id"));
        p.setSuperadminId(rs.getInt("superadmin_id"));
        try {
            p.setSuperadminNombre(rs.getString("superadmin_nombre"));
        } catch (SQLException ignored) {}
        p.setFechaInicio(rs.getTimestamp("fecha_inicio"));
        p.setFechaFin(rs.getTimestamp("fecha_fin"));
        p.setAlcance(rs.getString("alcance"));
        p.setRevocadoAt(rs.getTimestamp("revocado_at"));
        p.setMotivo(rs.getString("motivo"));
        p.setCreatedAt(rs.getTimestamp("created_at"));
        return p;
    }
}
