package libreria.dao;

import libreria.models.Pedido;
import libreria.models.Tenant;
import libreria.util.ConexionBD;
import libreria.util.TenantContext;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PedidoDAO - LibaaS
 * Acceso a datos para las tablas "pedidos" y "pedido_items" con aislamiento multi-tenant.
 */
public class PedidoDAO {
    public Pedido buscarSolicitud(int tenantId, int clienteId, String key) {
        try (var con=ConexionBD.getConexion(); var ps=con.prepareStatement("SELECT id,solicitud_hash FROM pedidos WHERE tenant_id=? AND cliente_id=? AND solicitud_id=?")) {
            ps.setInt(1,tenantId); ps.setInt(2,clienteId); ps.setString(3,key);
            try (var rs=ps.executeQuery()) {
                if (rs.next()) { Pedido p=new Pedido(); p.setId(rs.getString(1)); p.setSolicitudHash(rs.getString(2)); return p; }
            }
        } catch (SQLException e) { throw new IllegalStateException("No se pudo comprobar el pedido",e); }
        return null;
    }

    // =================================================================
    //  CRUD BASICO
    // =================================================================

    /**
     * Crea un pedido nuevo junto con sus items dentro de una transaccion.
     * Descuenta el stock de cada producto para el tenant correspondiente.
     */
    public boolean crear(Pedido pedido, int clienteId) {
        int tenantId = pedido.getTenantId() > 0 ? pedido.getTenantId() : TenantContext.getCurrentTenantId();
        String sqlPedido = "INSERT INTO pedidos (id, tenant_id, cliente_id, fecha, estado, subtotal, descuento, envio, total, direccion_entrega, metodo_pago, tipo_entrega, codigo_promo, descuento_promo, solicitud_id, solicitud_hash, tienda_nombre, tienda_direccion, tienda_telefono, tienda_email, cliente_email) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String sqlItem = "INSERT INTO pedido_items (pedido_id, producto_id, cantidad, precio_unitario, producto_nombre, tenant_id) " +
                          "VALUES (?, ?, ?, ?, ?, ?)";

        Connection con = null;
        try {
            con = ConexionBD.getConexion();
            con.setAutoCommit(false); // inicia transaccion
            String emailCliente;
            try (var ps=con.prepareStatement("SELECT email FROM clientes WHERE tenant_id=? AND id=? FOR UPDATE")) {
                ps.setInt(1,tenantId); ps.setInt(2,clienteId);
                try (var rs=ps.executeQuery()) {
                    if (!rs.next()) throw new IllegalStateException("El comprador no pertenece a esta tienda");
                    emailCliente=rs.getString(1);
                }
            }
            if (pedido.getSolicitudId()!=null) {
                try (var ps=con.prepareStatement("SELECT id,solicitud_hash FROM pedidos WHERE tenant_id=? AND cliente_id=? AND solicitud_id=?")) {
                    ps.setInt(1,tenantId); ps.setInt(2,clienteId); ps.setString(3,pedido.getSolicitudId());
                    try (var rs=ps.executeQuery()) {
                        if (rs.next()) {
                            if (!java.util.Objects.equals(pedido.getSolicitudHash(),rs.getString("solicitud_hash")))
                                throw new IllegalStateException("El identificador del pedido ya corresponde a otra compra");
                            pedido.setId(rs.getString("id")); con.commit(); return true;
                        }
                    }
                }
            }
            Tenant snapshot = new TenantDAO().buscarPorId(con, tenantId);

            try (PreparedStatement ps = con.prepareStatement(sqlPedido)) {
                ps.setString(1, pedido.getId());
                ps.setInt(2, tenantId);
                ps.setInt(3, clienteId);
                ps.setTimestamp(4, new Timestamp(pedido.getFecha().getTime()));
                ps.setString(5, pedido.getEstado().name());
                ps.setDouble(6, pedido.getSubtotal());
                ps.setDouble(7, pedido.getDescuento());
                ps.setDouble(8, pedido.getEnvio());
                ps.setDouble(9, pedido.getTotal());
                ps.setString(10, pedido.getDireccionEntrega());
                ps.setString(11, pedido.getMetodoPago());
                ps.setString(12, pedido.getTipoEntrega() != null ? pedido.getTipoEntrega() : "RECOJO");
                ps.setString(13, pedido.getCodigoPromo());
                ps.setDouble(14, pedido.getDescuentoPromo());
                ps.setString(15,pedido.getSolicitudId()); ps.setString(16,pedido.getSolicitudHash());
                ps.setString(17,snapshot.getNombre()); ps.setString(18,snapshot.getDireccion());
                ps.setString(19,snapshot.getTelefono()); ps.setString(20,snapshot.getEmailContacto());
                ps.setString(21,emailCliente);
                ps.executeUpdate();
            }

            // Registrar uso de cupón atómicamente si aplica
            if (pedido.getCodigoPromo() != null && !pedido.getCodigoPromo().isBlank()) {
                CuponDAO cuponDAO = new CuponDAO();
                if (cuponDAO.haSidoUsadoPorCliente(con, tenantId, pedido.getCodigoPromo(), clienteId)) {
                    con.rollback();
                    throw new IllegalStateException("El cupón " + pedido.getCodigoPromo() + " ya ha sido utilizado por este cliente");
                }
                cuponDAO.registrarUso(con, tenantId, pedido.getCodigoPromo(), clienteId, pedido.getId());
            }

            // Descontar stock para el tenant especifico
            ProductoDAO productoDAO = new ProductoDAO();
            for (Pedido.ItemPedido item : pedido.getItems()) {
                int productoId = item.getProducto().getId();
                boolean hayStock = productoDAO.descontarStock(con, tenantId, productoId, item.getCantidad());
                if (!hayStock) {
                    String nombre = productoDAO.obtenerNombre(con, tenantId, productoId);
                    con.rollback();
                    throw new StockInsuficienteException(nombre, productoId, item.getCantidad());
                }
            }

            try (PreparedStatement ps = con.prepareStatement(sqlItem)) {
                for (Pedido.ItemPedido item : pedido.getItems()) {
                    ps.setString(1, pedido.getId());
                    ps.setInt(2, item.getProducto().getId());
                    ps.setInt(3, item.getCantidad());
                    ps.setDouble(4, item.getPrecioUnitario());
                    ps.setString(5,item.getProducto().getNombre());
                    ps.setInt(6,tenantId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            con.commit();
            return true;

        } catch (RuntimeException e) {
            if (con != null) {
                try { con.rollback(); } catch (SQLException ex) { e.addSuppressed(ex); }
            }
            throw e;
        } catch (SQLException e) {
            if (con != null) {
                try { con.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            e.printStackTrace();
            return false;
        } finally {
            if (con != null) {
                try { con.setAutoCommit(true); } catch (SQLException ignored) {}
                ConexionBD.cerrar(con);
            }
        }
    }

    /** Lista todos los pedidos de un cliente especifico en el tenant dado. */
    public List<Map<String, Object>> listarPorCliente(int tenantId, int clienteId) {
        String sql = "SELECT p.id, p.fecha, p.estado, p.subtotal, p.descuento, p.envio, p.total, p.direccion_entrega, p.metodo_pago, p.tipo_entrega, p.codigo_promo, p.descuento_promo, " +
                     "       comp.serie, comp.correlativo " +
                     "FROM pedidos p " +
                     "LEFT JOIN comprobantes comp ON (comp.pedido_id = p.id AND comp.tenant_id = p.tenant_id) " +
                     "WHERE p.tenant_id = ? AND p.cliente_id = ? ORDER BY p.fecha DESC";
        return ejecutarListaPedidos(sql, tenantId, clienteId);
    }

    public List<Map<String, Object>> listarPorCliente(int clienteId) {
        return listarPorCliente(TenantContext.getCurrentTenantId(), clienteId);
    }

    /** Cuenta los pedidos visibles del tenant para calcular la paginación. */
    public int contarTotal(int tenantId) {
        String sql =
            "SELECT COUNT(*) FROM pedidos p " +
            "INNER JOIN clientes c ON " +
            "(p.cliente_id = c.id AND c.tenant_id = p.tenant_id) " +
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
                "No se pudo contar los pedidos", e
            );
        }

        return 0;
    }

    public int contarTotal() {
        return contarTotal(TenantContext.getCurrentTenantId());
    }

    /** Lista los pedidos de una página del tenant indicado. */
    public List<Map<String, Object>> listarPaginado(
            int tenantId, int pagina, int limite) {

        if (pagina < 1 || limite < 1 || limite > 100) {
            throw new IllegalArgumentException("Paginación inválida");
        }

        long offset = (long) (pagina - 1) * limite;
        return listarPedidos(tenantId, limite, offset);
    }

    public List<Map<String, Object>> listarPaginado(int pagina, int limite) {
        return listarPaginado(
            TenantContext.getCurrentTenantId(), pagina, limite
        );
    }

    private List<Map<String, Object>> listarPedidos(
            int tenantId, int limite, long offset) {

        List<Map<String, Object>> lista = new ArrayList<>();

        String sql =
            "SELECT p.id, p.fecha, p.estado, p.subtotal, p.descuento, p.envio, p.total, " +
            "       p.direccion_entrega, p.metodo_pago, p.tipo_entrega, p.codigo_promo, p.descuento_promo, " +
            "       c.nombres, c.apellidos " +
            "FROM pedidos p " +
            "INNER JOIN clientes c ON (p.cliente_id = c.id AND c.tenant_id = p.tenant_id) " +
            "WHERE p.tenant_id = ? " +
            "ORDER BY p.fecha DESC, p.id DESC LIMIT ? OFFSET ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, limite);
            ps.setLong(3, offset);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("id", rs.getString("id"));
                    p.put("cliente", rs.getString("nombres") + " " + rs.getString("apellidos"));
                    p.put("fecha", rs.getTimestamp("fecha"));
                    p.put("estado", rs.getString("estado"));
                    p.put("subtotal", rs.getDouble("subtotal"));
                    p.put("descuento", rs.getDouble("descuento"));
                    p.put("envio", rs.getDouble("envio"));
                    p.put("total", rs.getDouble("total"));
                    p.put("direccion", rs.getString("direccion_entrega"));
                    p.put("pago", rs.getString("metodo_pago"));
                    p.put("tipoEntrega", rs.getString("tipo_entrega"));
                    p.put("codigoPromo", rs.getString("codigo_promo"));
                    p.put("descuentoPromo", rs.getDouble("descuento_promo"));
                    lista.add(p);
                }
            }
            adjuntarItems(con, lista);
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron listar los pedidos", e);
        }

        return lista;
    }

    private List<Map<String, Object>> ejecutarListaPedidos(String sql, int tenantId, int clienteId) {
        List<Map<String, Object>> lista = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("id", rs.getString("id"));
                    p.put("fecha", rs.getTimestamp("fecha"));
                    p.put("estado", rs.getString("estado"));
                    p.put("subtotal", rs.getDouble("subtotal"));
                    p.put("descuento", rs.getDouble("descuento"));
                    p.put("envio", rs.getDouble("envio"));
                    p.put("total", rs.getDouble("total"));
                    p.put("direccion", rs.getString("direccion_entrega"));
                    p.put("pago", rs.getString("metodo_pago"));
                    try {
                        p.put("tipoEntrega", rs.getString("tipo_entrega"));
                        p.put("codigoPromo", rs.getString("codigo_promo"));
                        p.put("descuentoPromo", rs.getDouble("descuento_promo"));
                    } catch (SQLException ignored) {}
                    try {
                        String serie = rs.getString("serie");
                        int corr = rs.getInt("correlativo");
                        if (serie != null && !rs.wasNull()) {
                            p.put("comprobante", String.format("%s-%06d", serie, corr));
                        }
                    } catch (SQLException ignored) {}
                    lista.add(p);
                }
            }
            adjuntarItems(con, lista);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public Pedido buscarPorId(int tenantId, String pedidoId) {
        String sql = "SELECT p.*, c.email AS cliente_email FROM pedidos p " +
                     "INNER JOIN clientes c ON (p.cliente_id = c.id AND c.tenant_id = p.tenant_id) " +
                     "WHERE p.tenant_id = ? AND p.id = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, pedidoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Pedido p = new Pedido();
                    p.setId(rs.getString("id"));
                    p.setTenantId(rs.getInt("tenant_id"));
                    p.setClienteEmail(rs.getString("cliente_email"));
                    p.setFecha(rs.getTimestamp("fecha"));
                    p.setEstado(Pedido.Estado.valueOf(rs.getString("estado")));
                    p.setSubtotal(rs.getDouble("subtotal"));
                    p.setDescuento(rs.getDouble("descuento"));
                    p.setEnvio(rs.getDouble("envio"));
                    p.setTotal(rs.getDouble("total"));
                    p.setDireccionEntrega(rs.getString("direccion_entrega"));
                    p.setMetodoPago(rs.getString("metodo_pago"));
                    try {
                        p.setTipoEntrega(rs.getString("tipo_entrega"));
                        p.setCodigoPromo(rs.getString("codigo_promo"));
                        p.setDescuentoPromo(rs.getDouble("descuento_promo"));
                    } catch (SQLException ignored) {}

                    Tenant historica=new Tenant();
                    historica.setNombre(rs.getString("tienda_nombre")); historica.setDireccion(rs.getString("tienda_direccion"));
                    historica.setTelefono(rs.getString("tienda_telefono")); historica.setEmailContacto(rs.getString("tienda_email"));
                    if (historica.getNombre()!=null) p.setTiendaHistorica(historica);
                    p.setClienteEmail(rs.getString("cliente_email"));
                    p.setItems(obtenerItemsPedido(con, pedidoId));
                    return p;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Pedido buscarPorId(String pedidoId) {
        return buscarPorId(TenantContext.getCurrentTenantId(), pedidoId);
    }

    public Integer obtenerClienteId(int tenantId, String pedidoId) {
        String sql = "SELECT cliente_id FROM pedidos WHERE tenant_id = ? AND id = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            ps.setString(2, pedidoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("cliente_id");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    private List<Pedido.ItemPedido> obtenerItemsPedido(Connection con, String pedidoId) throws SQLException {
        List<Pedido.ItemPedido> items = new ArrayList<>();
        String sql = "SELECT pi.producto_id, pi.cantidad, pi.precio_unitario, " +
                     "COALESCE(pi.producto_nombre, pr.nombre) AS nombre, pr.imagen " +
                     "FROM pedido_items pi " +
                     "LEFT JOIN productos pr ON (pr.id = pi.producto_id AND pr.tenant_id = pi.tenant_id) " +
                     "WHERE pi.pedido_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, pedidoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    libreria.models.Producto prod = new libreria.models.Producto();
                    prod.setId(rs.getInt("producto_id"));
                    prod.setNombre(rs.getString("nombre"));
                    prod.setPrecio(rs.getDouble("precio_unitario"));
                    prod.setImagen(rs.getString("imagen"));
                    Pedido.ItemPedido item = new Pedido.ItemPedido(prod, rs.getInt("cantidad"));
                    item.setPrecioUnitario(rs.getDouble("precio_unitario"));
                    items.add(item);
                }
            }
        }
        return items;
    }

            /** I1 (#8): trae los ítems de todos los pedidos de la lista en UNA consulta (antes: una por pedido). */
    private void adjuntarItems(Connection con, List<Map<String, Object>> lista) throws SQLException {
        if (lista.isEmpty()) return;
        StringBuilder marcadores = new StringBuilder();
        for (int i = 0; i < lista.size(); i++) marcadores.append(i == 0 ? "?" : ",?");
        String sql = "SELECT pi.pedido_id, COALESCE(pi.producto_nombre, pr.nombre) AS nombre, pr.imagen, pi.cantidad, pi.precio_unitario " +
                     "FROM pedido_items pi " +
                     "LEFT JOIN productos pr ON (pr.id = pi.producto_id AND pr.tenant_id = pi.tenant_id) " +
                     "WHERE pi.pedido_id IN (" + marcadores + ")";
        Map<String, List<Map<String, Object>>> porPedido = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < lista.size(); i++) ps.setString(i + 1, (String) lista.get(i).get("id"));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> it = new LinkedHashMap<>();
                    it.put("nombre", rs.getString("nombre"));
                    it.put("img", rs.getString("imagen"));
                    it.put("qty", rs.getInt("cantidad"));
                    it.put("precio", rs.getDouble("precio_unitario"));
                    porPedido.computeIfAbsent(rs.getString("pedido_id"), k -> new ArrayList<>()).add(it);
                }
            }
        }
        for (Map<String, Object> p : lista) {
            p.put("items", porPedido.getOrDefault((String) p.get("id"), new ArrayList<>()));
        }
    }

    private static final List<String> ESTADOS_VENTA_CONFIRMADA =
        List.of("CONFIRMADO", "ENVIADO", "ENTREGADO");

    public boolean cancelarPedidoCliente(int tenantId, String pedidoId, int clienteId) {
        Connection con = null;
        try {
            con = ConexionBD.getConexion();
            con.setAutoCommit(false);

            // 1. Bloquear y verificar que el pedido pertenece al cliente y está PENDIENTE
            String sqlCheck = "SELECT estado FROM pedidos WHERE tenant_id = ? AND id = ? AND cliente_id = ? FOR UPDATE";
            boolean esPendiente = false;
            try (PreparedStatement ps = con.prepareStatement(sqlCheck)) {
                ps.setInt(1, tenantId);
                ps.setString(2, pedidoId);
                ps.setInt(3, clienteId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && "PENDIENTE".equalsIgnoreCase(rs.getString("estado"))) {
                        esPendiente = true;
                    }
                }
            }

            if (!esPendiente) {
                con.rollback();
                return false;
            }

            // 2. Actualizar estado a CANCELADO
            String sqlUpdate = "UPDATE pedidos SET estado = 'CANCELADO' " +
                               "WHERE tenant_id = ? AND id = ? AND cliente_id = ? AND estado = 'PENDIENTE'";
            try (PreparedStatement ps = con.prepareStatement(sqlUpdate)) {
                ps.setInt(1, tenantId);
                ps.setString(2, pedidoId);
                ps.setInt(3, clienteId);
                if (ps.executeUpdate() == 0) {
                    con.rollback();
                    return false;
                }
            }

            // 3. Reponer stock de los items comprados (exactamente una sola vez)
            String sqlItems = "SELECT producto_id, cantidad FROM pedido_items WHERE pedido_id = ?";
            ProductoDAO productoDAO = new ProductoDAO();
            try (PreparedStatement ps = con.prepareStatement(sqlItems)) {
                ps.setString(1, pedidoId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int prodId = rs.getInt("producto_id");
                        int qty = rs.getInt("cantidad");
                        productoDAO.reponerStock(con, tenantId, prodId, qty);
                    }
                }
            }

            // 4. Liberar uso de cupón para que el cliente pueda volver a usarlo
            CuponDAO cuponDAO = new CuponDAO();
            cuponDAO.liberarUsoPorPedido(con, tenantId, pedidoId);

            con.commit();
            return true;

        } catch (SQLException e) {
            if (con != null) {
                try { con.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            e.printStackTrace();
            return false;
        } finally {
            if (con != null) {
                try { con.setAutoCommit(true); } catch (SQLException ignored) {}
                ConexionBD.cerrar(con);
            }
        }
    }

    public boolean cancelarPedidoCliente(String pedidoId, int clienteId) {
        return cancelarPedidoCliente(TenantContext.getCurrentTenantId(), pedidoId, clienteId);
    }

    public boolean cambiarEstado(String pedidoId, String nuevoEstado) {
        return cambiarEstado(TenantContext.getCurrentTenantId(), pedidoId, nuevoEstado, null);
    }

    public boolean cambiarEstado(String pedidoId, String nuevoEstado, Integer administradorId) {
        return cambiarEstado(TenantContext.getCurrentTenantId(), pedidoId, nuevoEstado, administradorId);
    }

    public boolean cambiarEstado(int tenantId, String pedidoId, String nuevoEstado, Integer administradorId) {
        String sqlUpdate = "UPDATE pedidos SET estado = ? WHERE tenant_id = ? AND id = ?";
        String estado    = nuevoEstado.toUpperCase();

        Connection con = null;
        try {
            con = ConexionBD.getConexion();
            con.setAutoCommit(false);

            // 1. Obtener estado anterior y total con FOR UPDATE
            String sqlCheck = "SELECT estado, total FROM pedidos WHERE tenant_id = ? AND id = ? FOR UPDATE";
            String estadoAnterior = null;
            double total = 0.0;
            try (PreparedStatement ps = con.prepareStatement(sqlCheck)) {
                ps.setInt(1, tenantId);
                ps.setString(2, pedidoId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        estadoAnterior = rs.getString("estado");
                        total = rs.getDouble("total");
                    } else {
                        con.rollback();
                        return false;
                    }
                }
            }

            // 2. Si se cancela un pedido pendiente: devolver stock una sola vez y liberar cupón
            if (!estado.equals(estadoAnterior)) {
                boolean valido = ("PENDIENTE".equals(estadoAnterior) && List.of("CONFIRMADO","CANCELADO").contains(estado))
                        || ("CONFIRMADO".equals(estadoAnterior) && "ENVIADO".equals(estado))
                        || ("ENVIADO".equals(estadoAnterior) && "ENTREGADO".equals(estado));
                if (!valido) { con.rollback(); return false; }
            }
            if ("PENDIENTE".equalsIgnoreCase(estadoAnterior) && "CANCELADO".equalsIgnoreCase(estado)) {
                String sqlItems = "SELECT producto_id, cantidad FROM pedido_items WHERE pedido_id = ?";
                ProductoDAO productoDAO = new ProductoDAO();
                try (PreparedStatement ps = con.prepareStatement(sqlItems)) {
                    ps.setString(1, pedidoId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            int prodId = rs.getInt("producto_id");
                            int qty = rs.getInt("cantidad");
                            productoDAO.reponerStock(con, tenantId, prodId, qty);
                        }
                    }
                }
                CuponDAO cuponDAO = new CuponDAO();
                cuponDAO.liberarUsoPorPedido(con, tenantId, pedidoId);
            }

            // 3. Actualizar estado
            try (PreparedStatement ps = con.prepareStatement(sqlUpdate)) {
                ps.setString(1, estado);
                ps.setInt(2, tenantId);
                ps.setString(3, pedidoId);
                int filas = ps.executeUpdate();
                if (filas == 0) {
                    con.rollback();
                    return false;
                }
            }

            // 4. Si pasa a estado de venta confirmada y no tenia comprobante -> emitir comprobante
            if (ESTADOS_VENTA_CONFIRMADA.contains(estado)) {
                ComprobanteDAO comprobanteDAO = new ComprobanteDAO();
                if (!comprobanteDAO.existeParaPedido(con, tenantId, pedidoId)) {
                    TenantDAO tenantDAO = new TenantDAO();
                    Tenant t = tenantDAO.buscarPorId(con, tenantId);
                    String serie = t != null ? t.getSerie() : "A001";
                    int correlativo = tenantDAO.incrementarYObtenerCorrelativo(con, tenantId);

                    comprobanteDAO.emitir(con, tenantId, pedidoId, serie, correlativo, total, administradorId);
                }
            }

            con.commit();
            return true;

        } catch (SQLException e) {
            if (con != null) {
                try { con.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
            }
            e.printStackTrace();
            return false;
        } finally {
            if (con != null) {
                try { con.setAutoCommit(true); } catch (SQLException ignored) {}
                ConexionBD.cerrar(con);
            }
        }
    }

    // =================================================================
    //  QUERIES PARA REPORTES FILTRADAS POR TENANT_ID
    // =================================================================

    public Map<String, Object> obtenerStats(int tenantId, String fechaInicio) {
        Map<String, Object> stats = new LinkedHashMap<>();
        String sqlPedidos =
            "SELECT COUNT(*) AS total_pedidos, COALESCE(SUM(p.total),0) AS ingresos, " +
            "COALESCE(AVG(p.total),0) AS ticket " +
            "FROM pedidos p INNER JOIN comprobantes c ON (c.pedido_id = p.id AND c.tenant_id = p.tenant_id) " +
            "WHERE p.tenant_id = ? AND p.fecha >= ?";
        String sqlClientes =
            "SELECT COUNT(*) AS nuevos FROM clientes WHERE tenant_id = ? AND fecha_registro >= ?";

        try (Connection con = ConexionBD.getConexion()) {

            try (PreparedStatement ps = con.prepareStatement(sqlPedidos)) {
                ps.setInt(1, tenantId);
                ps.setString(2, fechaInicio);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        stats.put("pedidos", rs.getInt("total_pedidos"));
                        stats.put("ingresos", rs.getDouble("ingresos"));
                        stats.put("ticket", rs.getDouble("ticket"));
                    }
                }
            }

            try (PreparedStatement ps = con.prepareStatement(sqlClientes)) {
                ps.setInt(1, tenantId);
                ps.setString(2, fechaInicio);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) stats.put("clientesNuevos", rs.getInt("nuevos"));
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return stats;
    }

    public Map<String, Object> obtenerStats(String fechaInicio) {
        return obtenerStats(TenantContext.getCurrentTenantId(), fechaInicio);
    }

    public List<Map<String, Object>> ventasPorDia(int tenantId, String fechaInicio) {
        String sql = "SELECT DATE(p.fecha) AS dia, SUM(p.total) AS total " +
                     "FROM pedidos p INNER JOIN comprobantes c ON (c.pedido_id = p.id AND c.tenant_id = p.tenant_id) " +
                     "WHERE p.tenant_id = ? AND p.fecha >= ? " +
                     "GROUP BY DATE(p.fecha) ORDER BY dia ASC";

        List<Map<String, Object>> lista = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setString(2, fechaInicio);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("dia", rs.getString("dia"));
                    fila.put("total", rs.getDouble("total"));
                    lista.add(fila);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> ventasPorDia(String fechaInicio) {
        return ventasPorDia(TenantContext.getCurrentTenantId(), fechaInicio);
    }

    public List<Map<String, Object>> ventasPorCategoria(int tenantId) {
        List<Map<String, Object>> lista = new ArrayList<>();
        String sql = "SELECT categoria, ingresos FROM vista_ventas_categoria WHERE tenant_id = ? ORDER BY ingresos DESC";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("categoria", rs.getString("categoria"));
                    fila.put("ingresos", rs.getDouble("ingresos"));
                    lista.add(fila);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> ventasPorCategoria() {
        return ventasPorCategoria(TenantContext.getCurrentTenantId());
    }

    public List<Map<String, Object>> topProductos(int tenantId, int limite) {
        List<Map<String, Object>> lista = new ArrayList<>();
        String sql = "SELECT id, nombre, unidades_vendidas, ingresos_generados " +
                     "FROM vista_top_productos WHERE tenant_id = ? LIMIT ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("id", rs.getInt("id"));
                    fila.put("nombre", rs.getString("nombre"));
                    fila.put("unidades", rs.getInt("unidades_vendidas"));
                    fila.put("ingresos", rs.getDouble("ingresos_generados"));
                    lista.add(fila);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> topProductos(int limite) {
        return topProductos(TenantContext.getCurrentTenantId(), limite);
    }

    public List<Map<String, Object>> topClientes(int tenantId, int limite) {
        List<Map<String, Object>> lista = new ArrayList<>();
        String sql = "SELECT nombres, apellidos, total_pedidos, total_gastado " +
                     "FROM vista_clientes_resumen WHERE tenant_id = ? ORDER BY total_gastado DESC LIMIT ?";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, tenantId);
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> fila = new LinkedHashMap<>();
                    fila.put("nombre", rs.getString("nombres") + " " + rs.getString("apellidos"));
                    fila.put("pedidos", rs.getInt("total_pedidos"));
                    fila.put("total", rs.getDouble("total_gastado"));
                    lista.add(fila);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> topClientes(int limite) {
        return topClientes(TenantContext.getCurrentTenantId(), limite);
    }

    public List<Map<String, Object>> pedidosPorEstado(int tenantId) {
        String sql = "SELECT estado, COUNT(*) AS cantidad FROM pedidos WHERE tenant_id = ? GROUP BY estado";
        List<Map<String, Object>> lista = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("estado", rs.getString("estado"));
                    m.put("cantidad", rs.getInt("cantidad"));
                    lista.add(m);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> pedidosPorEstado() {
        return pedidosPorEstado(TenantContext.getCurrentTenantId());
    }

    public List<Map<String, Object>> clientesNuevosPorMes(int tenantId) {
        String sql = "SELECT DATE_FORMAT(fecha_registro, '%Y-%m') AS mes, COUNT(*) AS cantidad " +
                     "FROM clientes WHERE tenant_id = ? GROUP BY mes ORDER BY mes ASC";
        List<Map<String, Object>> lista = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, tenantId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("mes", rs.getString("mes"));
                    m.put("cantidad", rs.getInt("cantidad"));
                    lista.add(m);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return lista;
    }

    public List<Map<String, Object>> clientesNuevosPorMes() {
        return clientesNuevosPorMes(TenantContext.getCurrentTenantId());
    }

    // =================================================================
    //  QUERIES AGREGADAS GLOBALES SUPERADMIN (Sin desglose privado)
    // =================================================================

    public double obtenerIngresosGlobales(String fechaInicio, String fechaFin) {
        String sql = "SELECT COALESCE(SUM(p.total), 0) FROM pedidos p " +
                     "INNER JOIN comprobantes c ON (c.pedido_id = p.id AND c.tenant_id = p.tenant_id) " +
                     "INNER JOIN tenants t ON (t.id = p.tenant_id AND t.activo = 1) " +
                     "WHERE p.fecha >= ? " + (fechaFin != null ? "AND p.fecha <= ? " : "");

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, fechaInicio);
            if (fechaFin != null) {
                ps.setString(2, fechaFin);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getDouble(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0.0;
    }

    public int contarVentasConfirmadasGlobales(String fechaInicio, String fechaFin) {
        String sql = "SELECT COUNT(p.id) FROM pedidos p " +
                     "INNER JOIN comprobantes c ON (c.pedido_id = p.id AND c.tenant_id = p.tenant_id) " +
                     "INNER JOIN tenants t ON (t.id = p.tenant_id AND t.activo = 1) " +
                     "WHERE p.fecha >= ? " + (fechaFin != null ? "AND p.fecha <= ? " : "");

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, fechaInicio);
            if (fechaFin != null) {
                ps.setString(2, fechaFin);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public int contarCuentasClientesActivasGlobales() {
        String sql = "SELECT COUNT(c.id) FROM clientes c " +
                     "INNER JOIN tenants t ON (t.id = c.tenant_id AND t.activo = 1) " +
                     "WHERE c.activo = 1";

        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }
}
