package libreria.dao;

import libreria.models.Cupon;
import libreria.util.ConexionBD;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * CuponDAO - LibaaS
 * Gestión de cupones de descuento por tenant y control de uso único por cliente.
 */
public class CuponDAO {

    public Cupon buscarPorCodigo(int tenantId, String codigo) {
        if (codigo == null || codigo.isBlank()) return null;
        String sql = "SELECT tenant_id, codigo, tipo, valor, activo, fecha_expiracion, fecha_creacion " +
                     "FROM codigos_promo WHERE tenant_id = ? AND codigo = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, codigo.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapear(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public List<Cupon> listarPorTenant(int tenantId) {
        List<Cupon> lista = new ArrayList<>();
        String sql = "SELECT tenant_id, codigo, tipo, valor, activo, fecha_expiracion, fecha_creacion " +
                     "FROM codigos_promo WHERE tenant_id = ? ORDER BY fecha_creacion DESC";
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

    /**
     * Lectura de definiciones por tienda para SuperAdmin.
     * Solo retorna definiciones de cupones, sin datos de compradores ni usos.
     */
    public List<Cupon> listarTodosSuperAdmin() {
        List<Cupon> lista = new ArrayList<>();
        String sql = "SELECT tenant_id, codigo, tipo, valor, activo, fecha_expiracion, fecha_creacion " +
                     "FROM codigos_promo ORDER BY tenant_id ASC, fecha_creacion DESC";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public boolean crear(Cupon cupon) {
        if (cupon == null || cupon.getCodigo() == null || cupon.getCodigo().isBlank()) return false;
        if (cupon.getValor() <= 0) return false;
        if ("PORCENTAJE".equalsIgnoreCase(cupon.getTipo()) && cupon.getValor() > 100.0) return false;

        String sql = "INSERT INTO codigos_promo (tenant_id, codigo, tipo, valor, activo, fecha_expiracion, fecha_creacion) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cupon.getTenantId());
            ps.setString(2, cupon.getCodigo().trim().toUpperCase());
            ps.setString(3, cupon.getTipo().trim().toUpperCase());
            ps.setDouble(4, cupon.getValor());
            ps.setBoolean(5, cupon.isActivo());
            if (cupon.getFechaExpiracion() != null) {
                ps.setDate(6, new java.sql.Date(cupon.getFechaExpiracion().getTime()));
            } else {
                ps.setNull(6, Types.DATE);
            }
            ps.setTimestamp(7, new Timestamp(cupon.getFechaCreacion() != null ? cupon.getFechaCreacion().getTime() : System.currentTimeMillis()));
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean toggleActivo(int tenantId, String codigo, boolean activo) {
        String sql = "UPDATE codigos_promo SET activo = ? WHERE tenant_id = ? AND codigo = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setInt(2, tenantId);
            ps.setString(3, codigo.trim().toUpperCase());
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean haSidoUsadoPorCliente(Connection con, int tenantId, String codigo, int clienteId) throws SQLException {
        String sql = "SELECT 1 FROM codigos_promo_usos WHERE tenant_id = ? AND codigo = ? AND cliente_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, codigo.trim().toUpperCase());
            ps.setInt(3, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean haSidoUsadoPorCliente(int tenantId, String codigo, int clienteId) {
        try (Connection con = ConexionBD.getConexion()) {
            return haSidoUsadoPorCliente(con, tenantId, codigo, clienteId);
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean registrarUso(Connection con, int tenantId, String codigo, int clienteId, String pedidoId) throws SQLException {
        String sql = "INSERT INTO codigos_promo_usos (tenant_id, codigo, cliente_id, pedido_id, fecha_uso) " +
                     "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, codigo.trim().toUpperCase());
            ps.setInt(3, clienteId);
            ps.setString(4, pedidoId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean liberarUsoPorPedido(Connection con, int tenantId, String pedidoId) throws SQLException {
        String sql = "DELETE FROM codigos_promo_usos WHERE tenant_id = ? AND pedido_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, pedidoId);
            return ps.executeUpdate() > 0;
        }
    }

    private Cupon mapear(ResultSet rs) throws SQLException {
        Cupon c = new Cupon();
        c.setTenantId(rs.getInt("tenant_id"));
        c.setCodigo(rs.getString("codigo"));
        c.setTipo(rs.getString("tipo"));
        c.setValor(rs.getDouble("valor"));
        c.setActivo(rs.getBoolean("activo"));
        Date exp = rs.getDate("fecha_expiracion");
        if (exp != null) c.setFechaExpiracion(new java.util.Date(exp.getTime()));
        Timestamp cre = rs.getTimestamp("fecha_creacion");
        if (cre != null) c.setFechaCreacion(new java.util.Date(cre.getTime()));
        return c;
    }
}
