package libreria.dao;

import libreria.models.Comprobante;
import libreria.util.ConexionBD;
import libreria.util.TenantContext;

import java.sql.*;

/**
 * ComprobanteDAO - LibaaS
 * Emision y consulta de comprobantes con aislamiento multi-tenant y correlativos secuenciales.
 */
public class ComprobanteDAO {

    public boolean existeParaPedido(Connection con, int tenantId, String pedidoId) throws SQLException {
        String sql = "SELECT 1 FROM comprobantes WHERE tenant_id = ? AND pedido_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, pedidoId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existeParaPedido(Connection con, String pedidoId) throws SQLException {
        return existeParaPedido(con, TenantContext.getCurrentTenantId(), pedidoId);
    }

    /**
     * Emite comprobante con serie y correlativo asignados para el tenant.
     */
    public Comprobante emitir(Connection con, int tenantId, String pedidoId, String serie, int correlativo, double monto, Integer administradorId)
            throws SQLException {

        String sql = "INSERT INTO comprobantes (tenant_id, pedido_id, tipo_comprobante, serie, correlativo, monto, administrador_id) " +
                     "VALUES (?, ?, 'BOLETA', ?, ?, ?, ?)";

        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tenantId);
            ps.setString(2, pedidoId);
            ps.setString(3, serie);
            ps.setInt(4, correlativo);
            ps.setDouble(5, monto);
            if (administradorId != null) {
                ps.setInt(6, administradorId);
            } else {
                ps.setNull(6, Types.INTEGER);
            }
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    Comprobante c = new Comprobante();
                    c.setId(keys.getInt(1));
                    c.setTenantId(tenantId);
                    c.setPedidoId(pedidoId);
                    c.setTipoComprobante("BOLETA");
                    c.setSerie(serie);
                    c.setCorrelativo(correlativo);
                    c.setMonto(monto);
                    c.setAdministradorId(administradorId);
                    return c;
                }
            }
        }
        return null;
    }

    public Comprobante emitir(Connection con, String pedidoId, double monto, Integer administradorId) throws SQLException {
        int tenantId = TenantContext.getCurrentTenantId();
        TenantDAO tenantDAO = new TenantDAO();
        var tenant = tenantDAO.buscarPorId(tenantId);
        String serie = tenant != null ? tenant.getSerie() : "A001";
        int correlativo = tenantDAO.incrementarYObtenerCorrelativo(con, tenantId);
        return emitir(con, tenantId, pedidoId, serie, correlativo, monto, administradorId);
    }

    public Comprobante buscarPorPedido(int tenantId, String pedidoId) {
        String sql = "SELECT c.*, a.nombre AS admin_nombre FROM comprobantes c " +
                     "LEFT JOIN administradores a ON a.id = c.administrador_id " +
                     "WHERE c.tenant_id = ? AND c.pedido_id = ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setString(2, pedidoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapear(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Comprobante buscarPorPedido(String pedidoId) {
        return buscarPorPedido(TenantContext.getCurrentTenantId(), pedidoId);
    }

    private Comprobante mapear(ResultSet rs) throws SQLException {
        Comprobante c = new Comprobante();
        c.setId(rs.getInt("id"));
        try {
            c.setTenantId(rs.getInt("tenant_id"));
            c.setCorrelativo(rs.getInt("correlativo"));
        } catch (SQLException ignored) {}
        c.setPedidoId(rs.getString("pedido_id"));
        c.setTipoComprobante(rs.getString("tipo_comprobante"));
        c.setSerie(rs.getString("serie"));
        c.setMonto(rs.getDouble("monto"));
        c.setFechaEmision(rs.getTimestamp("fecha_emision"));
        int adminId = rs.getInt("administrador_id");
        c.setAdministradorId(rs.wasNull() ? null : adminId);
        c.setAdministradorNombre(rs.getString("admin_nombre"));
        return c;
    }
}
