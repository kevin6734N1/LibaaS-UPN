package libreria.dao;

import libreria.models.PreferenciaAccesibilidad;
import libreria.util.ConexionBD;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * PreferenciasAccesibilidadDAO - LibaaS
 * Gestión de preferencias de daltonismo y accesibilidad universal por tienda y cliente.
 */
public class PreferenciasAccesibilidadDAO {

    public PreferenciaAccesibilidad obtenerPorCliente(int tenantId, int clienteId) {
        String sql = "SELECT * FROM preferencias_accesibilidad WHERE tenant_id = ? AND cliente_id = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, clienteId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    PreferenciaAccesibilidad p = new PreferenciaAccesibilidad();
                    p.setClienteId(rs.getInt("cliente_id"));
                    try { p.setTenantId(rs.getInt("tenant_id")); } catch (SQLException ignored) {}
                    p.setTipoDaltonismo(rs.getString("tipo_daltonismo"));
                    p.setLecturaVozActiva(rs.getBoolean("lectura_voz_activa"));
                    p.setFechaActualizacion(rs.getTimestamp("fecha_actualizacion"));
                    return p;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean guardarOActualizar(int tenantId, int clienteId, String tipoDaltonismo) {
        if (tipoDaltonismo == null || tipoDaltonismo.isBlank()) {
            tipoDaltonismo = "ninguno";
        }
        String sql = "INSERT INTO preferencias_accesibilidad (tenant_id, cliente_id, tipo_daltonismo) " +
                     "VALUES (?, ?, ?) " +
                     "ON DUPLICATE KEY UPDATE tipo_daltonismo = VALUES(tipo_daltonismo), tenant_id = VALUES(tenant_id)";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, clienteId);
            ps.setString(3, tipoDaltonismo.trim().toLowerCase());

            return ps.executeUpdate() >= 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}
