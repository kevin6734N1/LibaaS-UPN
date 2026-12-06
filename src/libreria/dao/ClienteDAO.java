package libreria.dao;

import libreria.models.Cliente;
import libreria.util.ConexionBD;
import libreria.util.PasswordUtil;
import libreria.util.TenantContext;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * ClienteDAO - LibaaS
 * Acceso a datos para la tabla "clientes" con soporte multi-tenant.
 */
public class ClienteDAO {

    /** Inserta un nuevo cliente en el tenant especificado. */
    public boolean registrar(Cliente c) {
        int tenantId = c.getTenantId() > 0 ? c.getTenantId() : TenantContext.getCurrentTenantId();
        String sql = "INSERT INTO clientes (tenant_id, nombres, apellidos, dni, email, telefono, direccion, password_hash) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tenantId);
            ps.setString(2, c.getNombres());
            ps.setString(3, c.getApellidos());
            ps.setString(4, c.getDni());
            ps.setString(5, c.getEmail());
            ps.setString(6, c.getTelefono() == null ? "" : c.getTelefono());
            ps.setString(7, c.getDireccion() == null ? "" : c.getDireccion());
            ps.setString(8, PasswordUtil.hash(c.getPasswordHash()));

            if (ps.executeUpdate() != 1) return false;
            try (var keys=ps.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No se obtuvo el ID del comprador");
                c.setId(keys.getInt(1));
            }
            return true;

        } catch (SQLIntegrityConstraintViolationException dupe) {
            // DNI o email ya existen para este tenant
            System.err.println("Cliente duplicado para tenant " + tenantId + ": " + dupe.getMessage());
            return false;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public Cliente buscarPorEmail(int tenantId, String email) {
        String sql = "SELECT * FROM clientes WHERE tenant_id = ? AND email = ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setString(2, email);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapearCliente(rs);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Cliente buscarPorEmail(String email) {
        return buscarPorEmail(TenantContext.getCurrentTenantId(), email);
    }

    public Cliente validarLogin(int tenantId, String email, String password) {
        String sql = "SELECT * FROM clientes WHERE tenant_id = ? AND email = ? AND activo = TRUE";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setString(2, email);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && PasswordUtil.verificar(password, rs.getString("password_hash"))) {
                    return mapearCliente(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Cliente validarLogin(String email, String password) {
        return validarLogin(TenantContext.getCurrentTenantId(), email, password);
    }

    public List<Cliente> listarTodos(int tenantId) {
        List<Cliente> lista = new ArrayList<>();
        String sql = "SELECT * FROM vista_clientes_resumen WHERE tenant_id = ? ORDER BY fecha_registro DESC";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Cliente c = mapearCliente(rs);
                    c.setTotalPedidos(rs.getInt("total_pedidos"));
                    c.setTotalGastado(rs.getDouble("total_gastado"));
                    lista.add(c);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Cliente> listarTodos() {
        return listarTodos(TenantContext.getCurrentTenantId());
    }

    public boolean cambiarEstado(int tenantId, int id, boolean activo) {
        String sql = "UPDATE clientes SET activo = ? WHERE tenant_id = ? AND id = ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setBoolean(1, activo);
            ps.setInt(2, tenantId);
            ps.setInt(3, id);
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean cambiarEstado(int id, boolean activo) {
        return cambiarEstado(TenantContext.getCurrentTenantId(), id, activo);
    }

    private Cliente mapearCliente(ResultSet rs) throws SQLException {
        Cliente c = new Cliente();
        c.setId(rs.getInt("id"));
        try {
            c.setTenantId(rs.getInt("tenant_id"));
        } catch (SQLException ignored) {}
        c.setNombres(rs.getString("nombres"));
        c.setApellidos(rs.getString("apellidos"));
        c.setDni(rs.getString("dni"));
        c.setEmail(rs.getString("email"));
        c.setTelefono(rs.getString("telefono"));
        c.setDireccion(rs.getString("direccion"));
        c.setActivo(rs.getBoolean("activo"));
        c.setFechaRegistro(rs.getTimestamp("fecha_registro"));
        return c;
    }
}
