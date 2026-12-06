package libreria.dao;

import libreria.models.Producto;
import libreria.util.ConexionBD;
import libreria.util.TenantContext;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * ProductoDAO - LibaaS
 * Acceso a datos para la tabla "productos" con aislamiento multi-tenant.
 */
public class ProductoDAO {

    public List<Producto> listarTodos(int tenantId) {
        return listarProductos(tenantId, null, 0L);
    }

    public List<Producto> listarTodos() {
        return listarTodos(TenantContext.getCurrentTenantId());
    }

    /** Lista los productos de una pagina del tenant indicado. */
    public List<Producto> listarPaginado(
            int tenantId, int pagina, int limite) {

        if (pagina < 1 || limite < 1 || limite > 100) {
            throw new IllegalArgumentException("Paginación inválida");
        }

        long offset = (long) (pagina - 1) * limite;

        return listarProductos(tenantId, limite, offset);
    }

    public List<Producto> listarPaginado(int pagina, int limite) {
        return listarPaginado(
            TenantContext.getCurrentTenantId(), pagina, limite
        );
    }

    private List<Producto> listarProductos(
            int tenantId, Integer limite, long offset) {

        List<Producto> lista = new ArrayList<>();

        String sql =
            "SELECT p.*, c.nombre AS categoria " +
            "FROM productos p " +
            "INNER JOIN categorias c ON (p.categoria_id = c.id AND c.tenant_id = p.tenant_id) " +
            "WHERE p.tenant_id = ? " +
            "ORDER BY p.id DESC" +
            (limite != null ? " LIMIT ? OFFSET ?" : "");

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);

            if (limite != null) {
                ps.setInt(2, limite);
                ps.setLong(3, offset);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearProducto(rs));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(
                "No se pudieron listar los productos", e
            );
        }

        return lista;
    }

    /** Cuenta todos los productos visibles del tenant. */
    public int contarTotal(int tenantId) {

        String sql =
            "SELECT COUNT(*) FROM productos p " +
            "INNER JOIN categorias c ON " +
            "(p.categoria_id = c.id AND c.tenant_id = p.tenant_id) " +
            "WHERE p.tenant_id = ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException(
                "No se pudieron contar los productos", e
            );
        }

        return 0;
    }

    public int contarTotal() {
        return contarTotal(TenantContext.getCurrentTenantId());
    }

    /** Construye las condiciones de filtrado del panel administrativo. */
    private String condicionesFiltro() {
        return " FROM productos p " +
            "INNER JOIN categorias c ON " +
            "(p.categoria_id = c.id AND c.tenant_id = p.tenant_id) " +
            "WHERE p.tenant_id = ? " +
            "AND (? = '' OR LOCATE(LOWER(?), LOWER(p.nombre)) > 0) " +
            "AND (? = '' OR c.nombre = ?) " +
            "AND (? = '' OR p.activo = ?)";
    }

    private void asignarFiltros(
            PreparedStatement ps, int tenantId,
            String busqueda, String categoria, String estado)
            throws SQLException {

        busqueda = busqueda == null ? "" : busqueda.trim();
        categoria = categoria == null ? "" : categoria;
        estado = estado == null ? "" : estado;

        if (!estado.isEmpty()
                && !"activo".equals(estado)
                && !"inactivo".equals(estado)) {
            throw new IllegalArgumentException("Estado inválido");
        }

        ps.setInt(1, tenantId);
        ps.setString(2, busqueda);
        ps.setString(3, busqueda);
        ps.setString(4, categoria);
        ps.setString(5, categoria);
        ps.setString(6, estado);
        ps.setBoolean(7, "activo".equals(estado));
    }

    /** Cuenta los productos que coinciden con los filtros. */
    public int contarFiltrados(
            String busqueda, String categoria, String estado) {

        String sql = "SELECT COUNT(*)" + condicionesFiltro();

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            asignarFiltros(ps, TenantContext.getCurrentTenantId(),
                busqueda, categoria, estado);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                "No se pudieron contar los productos filtrados", e
            );
        }

        return 0;
    }

    /** Lista una pagina aplicando los filtros en MySQL. */
    public List<Producto> listarPaginado(
            int pagina, int limite, String busqueda,
            String categoria, String estado) {

        if (pagina < 1 || limite < 1 || limite > 100) {
            throw new IllegalArgumentException("Paginación inválida");
        }

        List<Producto> lista = new ArrayList<>();

        long offset = (long) (pagina - 1) * limite;

        String sql =
            "SELECT p.*, c.nombre AS categoria" +
            condicionesFiltro() +
            " ORDER BY p.id DESC LIMIT ? OFFSET ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            asignarFiltros(ps, TenantContext.getCurrentTenantId(),
                busqueda, categoria, estado);

            ps.setInt(8, limite);
            ps.setLong(9, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapearProducto(rs));
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                "No se pudieron listar los productos filtrados", e
            );
        }

        return lista;
    }

    /** Obtiene los indicadores globales de productos de la tienda. */
    public java.util.Map<String, Integer> obtenerEstadisticas() {

        java.util.Map<String, Integer> stats =
            new java.util.LinkedHashMap<>();

        String sql =
            "SELECT COUNT(*) AS total, " +
            "COALESCE(SUM(CASE WHEN p.activo = 1 THEN 1 ELSE 0 END), 0) AS activos, " +
            "COALESCE(SUM(CASE WHEN p.stock < 5 THEN 1 ELSE 0 END), 0) AS stock_bajo, " +
            "COUNT(DISTINCT c.nombre) AS categorias " +
            "FROM productos p " +
            "INNER JOIN categorias c ON " +
            "(p.categoria_id = c.id AND c.tenant_id = p.tenant_id) " +
            "WHERE p.tenant_id = ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, TenantContext.getCurrentTenantId());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    stats.put("total", rs.getInt("total"));
                    stats.put("activos", rs.getInt("activos"));
                    stats.put("stockBajo", rs.getInt("stock_bajo"));
                    stats.put("categorias", rs.getInt("categorias"));
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                "No se pudieron obtener las estadísticas", e
            );
        }

        return stats;
    }

    /** Busca el id de una categoria por nombre dentro del mismo tenant; si no existe, la crea para ese tenant. */
    private int obtenerCategoriaId(Connection con, int tenantId, String nombreCategoria) throws SQLException {
        if (nombreCategoria == null || nombreCategoria.isBlank()) {
            nombreCategoria = "General";
        }
        String sql = "SELECT id FROM categorias WHERE tenant_id = ? AND nombre = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, nombreCategoria);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
            }
        }

        // Si la categoria no existe aun en este tenant, crearla como categoria propia
        String insertSql = "INSERT INTO categorias (tenant_id, nombre, icono) VALUES (?, ?, 'images/productos.png')";
        try (PreparedStatement ps = con.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, tenantId);
            ps.setString(2, nombreCategoria);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        }

    throw new SQLException("No se pudo obtener ni crear la categoria '" + nombreCategoria + "' para el tenant " + tenantId);
    }

    /** Cuenta los productos activos de la tienda para validar límites del plan. */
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

    /** Inserta un producto nuevo para el tenant del producto o del contexto. Devuelve el id generado o -1 si falla. */
    public int crear(Producto p) {
        int tenantId = p.getTenantId() > 0 ? p.getTenantId() : TenantContext.getCurrentTenantId();
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {

        TenantDAO tenantDAO = new TenantDAO();
        libreria.models.Tenant tenant = tenantDAO.buscarPorId(con, tenantId);
        String plan = tenant != null ? tenant.getPlan() : "BASICO";
        int activos = contarProductosActivos(con, tenantId);
        if (!libreria.models.PlanLimits.puedeAgregarProducto(plan, activos)) {
            throw new IllegalStateException("Límite de productos activos alcanzado para el plan " + plan + " (máximo " + libreria.models.PlanLimits.getMaxProductos(plan) + ")");
        }

        String sql = "INSERT INTO productos (tenant_id, nombre, descripcion, precio, stock, categoria_id, imagen, etiqueta, activo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, TRUE)";
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, tenantId);
            ps.setString(2, p.getNombre());
            ps.setString(3, p.getDescripcion());
            ps.setDouble(4, p.getPrecio());
            ps.setInt(5, p.getStock());
            ps.setInt(6, obtenerCategoriaId(con, tenantId, p.getCategoria()));
            ps.setString(7, p.getImagen() != null && !p.getImagen().isBlank() ? p.getImagen() : "images/productos.png");
            ps.setString(8, p.getEtiqueta() != null && !p.getEtiqueta().isEmpty() ? p.getEtiqueta() : null);

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int id = keys.getInt(1);
                    p.setId(id);
                    p.setTenantId(tenantId);
                    return id;
                }
            }
        }
        return -1;

        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    /** Actualiza un producto existente asegurando pertenencia al tenant. */
    public boolean editar(Producto p) {
        int tenantId = p.getTenantId() > 0 ? p.getTenantId() : TenantContext.getCurrentTenantId();
        String sql = "UPDATE productos SET nombre=?, descripcion=?, precio=?, stock=?, " +
                     "categoria_id=?, imagen=?, etiqueta=? WHERE id=? AND tenant_id=?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, p.getNombre());
            ps.setString(2, p.getDescripcion());
            ps.setDouble(3, p.getPrecio());
            ps.setInt(4, p.getStock());
            ps.setInt(5, obtenerCategoriaId(con, tenantId, p.getCategoria()));
            ps.setString(6, p.getImagen());
            ps.setString(7, p.getEtiqueta() != null && !p.getEtiqueta().isEmpty() ? p.getEtiqueta() : null);
            ps.setInt(8, p.getId());
            ps.setInt(9, tenantId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean toggleActivo(int tenantId, int id) {
        try (Connection con = ConexionBD.getConexion();
             var writeLock = new libreria.util.TenantWriteLock(con, tenantId)) {
            String checkSql = "SELECT activo FROM productos WHERE id = ? AND tenant_id = ?";
            try (PreparedStatement psCheck = con.prepareStatement(checkSql)) {

                psCheck.setInt(1, id);
                psCheck.setInt(2, tenantId);
                boolean actualmenteActivo = false;
                try (ResultSet rs = psCheck.executeQuery()) {
                    if (rs.next()) {
                        actualmenteActivo = rs.getBoolean("activo");
                    } else {
                        return false;
                    }
                }

                // Si se desea reactivar, verificar cupos de productos
                if (!actualmenteActivo) {
                    TenantDAO tenantDAO = new TenantDAO();
                    libreria.models.Tenant tenant = tenantDAO.buscarPorId(con, tenantId);
                    String plan = tenant != null ? tenant.getPlan() : "BASICO";
                    int activos = contarProductosActivos(con, tenantId);
                    if (!libreria.models.PlanLimits.puedeAgregarProducto(plan, activos)) {
                        throw new IllegalStateException("No se puede reactivar el producto: límite alcanzado para el plan " + plan);
                    }
                }

                String sql = "UPDATE productos SET activo = NOT activo WHERE id = ? AND tenant_id = ?";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, id);
                    ps.setInt(2, tenantId);
                    return ps.executeUpdate() == 1;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean toggleActivo(int id) {
        return toggleActivo(TenantContext.getCurrentTenantId(), id);
    }

    public boolean eliminar(int tenantId, int id) {
        String sql = "DELETE FROM productos WHERE id = ? AND tenant_id = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.setInt(2, tenantId);
            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean eliminar(int id) {
        return eliminar(TenantContext.getCurrentTenantId(), id);
    }

    public Producto buscarPorId(int tenantId, int id) {
        String sql = "SELECT p.*, c.nombre AS categoria FROM productos p " +
                     "INNER JOIN categorias c ON (p.categoria_id = c.id AND c.tenant_id = p.tenant_id) " +
                     "WHERE p.tenant_id = ? AND p.id = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapearProducto(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Producto buscarPorId(int id) {
        return buscarPorId(TenantContext.getCurrentTenantId(), id);
    }

    public boolean descontarStock(int tenantId, int productoId, int cantidad) {
        String sql = "UPDATE productos SET stock = stock - ? WHERE id = ? AND tenant_id = ? AND stock >= ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, productoId);
            ps.setInt(3, tenantId);
            ps.setInt(4, cantidad);
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean descontarStock(int productoId, int cantidad) {
        return descontarStock(TenantContext.getCurrentTenantId(), productoId, cantidad);
    }

    public boolean descontarStock(Connection con, int tenantId, int productoId, int cantidad) throws SQLException {
        String sql = "UPDATE productos SET stock = stock - ? WHERE id = ? AND tenant_id = ? AND stock >= ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, productoId);
            ps.setInt(3, tenantId);
            ps.setInt(4, cantidad);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean descontarStock(Connection con, int productoId, int cantidad) throws SQLException {
        return descontarStock(con, TenantContext.getCurrentTenantId(), productoId, cantidad);
    }

    public boolean reponerStock(Connection con, int tenantId, int productoId, int cantidad) throws SQLException {
        String sql = "UPDATE productos SET stock = stock + ? WHERE id = ? AND tenant_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, productoId);
            ps.setInt(3, tenantId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean reponerStock(int tenantId, int productoId, int cantidad) {
        try (Connection con = ConexionBD.getConexion()) {
            return reponerStock(con, tenantId, productoId, cantidad);
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public String obtenerNombre(Connection con, int tenantId, int productoId) throws SQLException {
        String sql = "SELECT nombre FROM productos WHERE id = ? AND tenant_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, productoId);
            ps.setInt(2, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("nombre") : ("producto #" + productoId);
            }
        }
    }

    public String obtenerNombre(Connection con, int productoId) throws SQLException {
        return obtenerNombre(con, TenantContext.getCurrentTenantId(), productoId);
    }

    private Producto mapearProducto(ResultSet rs) throws SQLException {
        Producto p = new Producto();
        p.setId(rs.getInt("id"));
        try {
            p.setTenantId(rs.getInt("tenant_id"));
        } catch (SQLException ignored) {}
        p.setNombre(rs.getString("nombre"));
        p.setDescripcion(rs.getString("descripcion"));
        p.setPrecio(rs.getDouble("precio"));
        p.setStock(rs.getInt("stock"));
        p.setCategoria(rs.getString("categoria"));
        p.setImagen(rs.getString("imagen"));
        p.setActivo(rs.getBoolean("activo"));
        p.setEtiqueta(rs.getString("etiqueta"));
        return p;
    }
}
