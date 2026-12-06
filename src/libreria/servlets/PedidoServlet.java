package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.*;

import libreria.dao.AdministradorDAO;
import libreria.dao.ClienteDAO;
import libreria.dao.PedidoDAO;
import libreria.dao.ProductoDAO;
import libreria.dao.StockInsuficienteException;
import libreria.models.Administrador;
import libreria.models.Cliente;
import libreria.models.Pedido;
import libreria.models.Producto;

/**
 * PedidoServlet - Librería Brenda
 * Gestiona la creación y actualización de pedidos.
 */
@WebServlet("/PedidoServlet")
public class PedidoServlet extends HttpServlet {

    private final ProductoDAO productoDAO;
    private final PedidoDAO pedidoDAO;
    private final ClienteDAO clienteDAO;
    private final AdministradorDAO administradorDAO;
    private final libreria.dao.CuponDAO cuponDAO;
    private final libreria.dao.TenantDAO tenantDAO;

    public PedidoServlet() {
        this(new ProductoDAO(), new PedidoDAO(), new ClienteDAO(), new AdministradorDAO(), new libreria.dao.CuponDAO(), new libreria.dao.TenantDAO());
    }

    public PedidoServlet(ProductoDAO productoDAO, PedidoDAO pedidoDAO, ClienteDAO clienteDAO) {
        this(productoDAO, pedidoDAO, clienteDAO, new AdministradorDAO(), new libreria.dao.CuponDAO(), new libreria.dao.TenantDAO());
    }

    public PedidoServlet(ProductoDAO productoDAO, PedidoDAO pedidoDAO, ClienteDAO clienteDAO, AdministradorDAO administradorDAO) {
        this(productoDAO, pedidoDAO, clienteDAO, administradorDAO, new libreria.dao.CuponDAO(), new libreria.dao.TenantDAO());
    }

    public PedidoServlet(ProductoDAO productoDAO, PedidoDAO pedidoDAO, ClienteDAO clienteDAO,
                         AdministradorDAO administradorDAO, libreria.dao.CuponDAO cuponDAO, libreria.dao.TenantDAO tenantDAO) {
        this.productoDAO = productoDAO;
        this.pedidoDAO = pedidoDAO;
        this.clienteDAO = clienteDAO;
        this.administradorDAO = administradorDAO;
        this.cuponDAO = cuponDAO;
        this.tenantDAO = tenantDAO;
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        String accion = request.getParameter("accion");

        if ("cambiarEstado".equals(accion)) {
            cambiarEstado(request, response);
        } else if ("guardarDB".equals(accion)) {
            guardarPedidoEnDB(request, response);
        } else if ("cancelarPedido".equals(accion)) {
            cancelarPedidoCliente(request, response);
        } else {
            response.sendRedirect("pedidos.jsp");
        }
    }

    /** Determina el id de cliente a partir de la sesión asegurando pertenencia a la tienda actual. */
    private Integer obtenerClienteIdDeSesion(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            Integer sessionTenantId = (Integer) session.getAttribute("tenant_id");
            int currentTenantId = libreria.util.TenantContext.getCurrentTenantId();
            if (sessionTenantId != null && sessionTenantId != currentTenantId) {
                return null; // Cuenta pertenece a otra tienda
            }

            Object idObj = session.getAttribute("clienteId");
            if (idObj instanceof Integer) {
                return (Integer) idObj;
            }
            String email = (String) session.getAttribute("clienteEmail");
            if (email != null) {
                Cliente c = this.clienteDAO.buscarPorEmail(currentTenantId, email);
                if (c != null) {
                    session.setAttribute("clienteId", c.getId());
                    return c.getId();
                }
            }
        }
        return null; // No hay compra anónima ni fallback a cliente demo
    }

    /** Cancela un pedido propio del cliente (usado por el botón "Cancelar" en pedidos.jsp). */
    private void cancelarPedidoCliente(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json;charset=UTF-8");
        PrintWriter out = res.getWriter();

        Integer clienteId = obtenerClienteIdDeSesion(req);
        if (clienteId == null) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Debe iniciar sesión como cliente para cancelar un pedido\"}");
            return;
        }

        String idPedido = req.getParameter("idPedido");
        if (idPedido == null || idPedido.isEmpty()) {
            out.print("{\"ok\":false,\"error\":\"idPedido requerido\"}");
            return;
        }

        boolean ok = this.pedidoDAO.cancelarPedidoCliente(idPedido, clienteId);

        if (ok) {
            out.print("{\"ok\":true}");
        } else {
            out.print("{\"ok\":false,\"error\":\"No se pudo cancelar: el pedido no existe, no te pertenece, o ya no está pendiente\"}");
        }
    }

    /**
     * Recibe el carrito enviado desde el frontend y lo guarda en base de datos.
     * REGLAS DE NEGOCIO Y SEGURIDAD (Semana 1B):
     *  - Exige cliente autenticado; rechaza con 401 si no hay sesión.
     *  - Precio autoritativo: ignora cualquier precio enviado por el navegador y lee el precio real desde la BD.
     *  - Valida cantidad positiva (> 0) y producto activo en catálogo.
     *  - Calcula envío con umbral S/ 40 (S/ 10 si < 40; S/ 0 si >= 40 o si es recojo en local).
     *  - Elimina descuentos autodeclarados ODS10.
     */
    private void guardarPedidoEnDB(HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        res.setContentType("application/json;charset=UTF-8");
        PrintWriter out = res.getWriter();

        Integer clienteId = obtenerClienteIdDeSesion(req);
        if (clienteId == null) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"ok\":false,\"error\":\"Debe iniciar sesión como cliente para realizar un pedido\"}");
            return;
        }

        try {
            String[] ids       = req.getParameterValues("item_id");
            String[] qtys      = req.getParameterValues("item_qty");
            String direccion   = req.getParameter("direccion");
            String pago        = req.getParameter("pago");
            String tipoEntrega = req.getParameter("tipoEntrega");
            String codigoPromo = req.getParameter("codigoPromo");
            String solicitudId = req.getParameter("solicitudId");
            if (solicitudId == null || !solicitudId.matches("[A-Za-z0-9_-]{8,80}")) {
                res.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"ok\":false,\"error\":\"Identificador de solicitud requerido; recarga el carrito\"}");
                return;
            }

            if (ids == null || ids.length == 0 || qtys == null || qtys.length != ids.length) {
                out.print("{\"ok\":false,\"error\":\"carrito vacio\"}");
                return;
            }

            List<Pedido.ItemPedido> items = new ArrayList<>();
            String firma = java.util.Arrays.toString(ids) + "|" + java.util.Arrays.toString(qtys)
                    + "|" + direccion + "|" + pago + "|" + tipoEntrega + "|" + codigoPromo;
            String solicitudHash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(firma.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            Pedido anterior = pedidoDAO.buscarSolicitud(libreria.util.TenantContext.getCurrentTenantId(), clienteId, solicitudId);
            if (anterior != null) {
                if (!solicitudHash.equals(anterior.getSolicitudHash())) {
                    res.setStatus(HttpServletResponse.SC_CONFLICT);
                    out.print("{\"ok\":false,\"error\":\"La solicitud ya corresponde a otra compra\"}");
                } else out.print("{\"ok\":true,\"id\":\"" + anterior.getId() + "\"}");
                return;
            }
            for (int i = 0; i < ids.length; i++) {
                int productoId = Integer.parseInt(ids[i].trim());
                int cantidad   = Integer.parseInt(qtys[i].trim());

                if (cantidad <= 0) {
                    out.print("{\"ok\":false,\"error\":\"Cantidad inválida para el producto #" + productoId + "\"}");
                    return;
                }

                // Precio autoritativo: leer el producto directamente de la base de datos
                Producto p = this.productoDAO.buscarPorId(productoId);
                if (p == null || !p.isActivo()) {
                    out.print("{\"ok\":false,\"error\":\"Producto no disponible o inactivo (#" + productoId + ")\"}");
                    return;
                }

                items.add(new Pedido.ItemPedido(p, cantidad));
            }

            int currentTenantId = libreria.util.TenantContext.getCurrentTenantId();
            libreria.models.Tenant tenantActual = (this.tenantDAO != null) ? this.tenantDAO.buscarPorId(currentTenantId) : null;

            boolean esRecojo = "recojo".equalsIgnoreCase(tipoEntrega)
                    || (tipoEntrega == null && direccion != null && direccion.toLowerCase().contains("recojo"));

            if (!esRecojo) {
                if (tenantActual != null && !tenantActual.isDeliveryActivo()) {
                    out.print("{\"ok\":false,\"error\":\"El servicio de delivery no está habilitado para esta tienda. Seleccione recojo en tienda.\"}");
                    return;
                }
                if (direccion == null || direccion.trim().isEmpty()) {
                    out.print("{\"ok\":false,\"error\":\"La modalidad de delivery requiere una dirección de entrega válida\"}");
                    return;
                }
            } else {
                if (direccion == null || direccion.trim().isEmpty()) {
                    String dirLocal = (tenantActual != null && tenantActual.getDireccion() != null && !tenantActual.getDireccion().isBlank())
                            ? tenantActual.getDireccion()
                            : "Local principal de la tienda";
                    direccion = "Recojo en tienda: " + dirLocal;
                }
            }

            Pedido pedido = new Pedido();
            pedido.setSolicitudId(solicitudId);
            pedido.setSolicitudHash(solicitudHash);
            pedido.setTenantId(currentTenantId);
            pedido.setItems(items);
            pedido.calcularSubtotal();

            // Procesar cupón opcional
            double descuentoCalculado = 0.0;
            String codigoPromoAplicado = null;

            if (codigoPromo != null && !codigoPromo.isBlank()) {
                if (tenantActual == null || !tenantActual.isCuponesActivos()) {
                    out.print("{\"ok\":false,\"error\":\"Los cupones de descuento no están habilitados en esta tienda\"}");
                    return;
                }
                libreria.models.Cupon cupon = this.cuponDAO.buscarPorCodigo(currentTenantId, codigoPromo.trim().toUpperCase());
                if (cupon == null || !cupon.isValido()) {
                    out.print("{\"ok\":false,\"error\":\"El cupón ingresado no es válido o ha expirado\"}");
                    return;
                }
                descuentoCalculado = cupon.calcularDescuento(pedido.getSubtotal());
                codigoPromoAplicado = cupon.getCodigo();
            }

            pedido.calcularTotales(esRecojo, descuentoCalculado);
            pedido.setTipoEntrega(esRecojo ? "RECOJO" : "DELIVERY");
            pedido.setCodigoPromo(codigoPromoAplicado);
            pedido.setDescuentoPromo(descuentoCalculado);
            pedido.setDireccionEntrega(direccion);
            pedido.setMetodoPago(pago != null && !pago.isEmpty() ? pago : "Simulado contra entrega");

            boolean ok = this.pedidoDAO.crear(pedido, clienteId);

            if (ok) {
                out.print("{\"ok\":true,\"id\":\"" + pedido.getId() + "\"}");
            } else {
                out.print("{\"ok\":false,\"error\":\"no se pudo guardar en la base de datos\"}");
            }

        } catch (StockInsuficienteException stockEx) {
            // No es un bug: el carrito pidio mas unidades de las que hay en stock.
            out.print("{\"ok\":false,\"error\":\"" + esc(stockEx.getMessage()) + "\"}");
        } catch (Exception e) {
            e.printStackTrace();
            out.print("{\"ok\":false,\"error\":\"" + esc(e.getMessage()) + "\"}");
        }
    }

    /**
     * Cambia el estado de un pedido desde el panel admin. Esta accion queda
     * restringida a rol admin por AuthFilter; aqui solo falta averiguar
     * cual admin es, para que quede registrado como quien emitio el
     * comprobante (si el nuevo estado genera uno).
     */
    private void cambiarEstado(HttpServletRequest req, HttpServletResponse res)
        throws IOException {

        String idPedido = req.getParameter("idPedido");
        String nuevoEst = req.getParameter("estado");
        int tenantId = libreria.util.TenantContext.getCurrentTenantId();

        if (!this.pedidoDAO.cambiarEstado(tenantId, idPedido, nuevoEst, obtenerAdminIdDeSesion(req))) {
            res.sendError(HttpServletResponse.SC_CONFLICT, "El pedido no existe o el cambio de estado no está permitido");
            return;
        }

        int pagina = 1;

        try {
            pagina = Math.max(1, Integer.parseInt(req.getParameter("pagina")));
        } catch (NumberFormatException e) {
            pagina = 1;
        }

        if (pagina > 1) {
            res.sendRedirect("admin-pedidos.jsp?pagina=" + pagina);
        } else {
            res.sendRedirect("admin-pedidos.jsp");
        }
    }

    /** Busca el id del administrador logueado en la sesion actual, o null si no hay uno. */
    private Integer obtenerAdminIdDeSesion(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String rol = session != null ? (String) session.getAttribute("rol") : null;
        if (session != null && ("admin".equalsIgnoreCase(rol) || "vendedor".equalsIgnoreCase(rol))) {
            Object idObj = session.getAttribute("adminId");
            if (idObj instanceof Integer) {
                return (Integer) idObj;
            }
            String email = (String) session.getAttribute("usuario");
            if (email != null) {
                int currentTenantId = libreria.util.TenantContext.getCurrentTenantId();
                Administrador admin = this.administradorDAO.buscarPorEmail(currentTenantId, email);
                if (admin != null) {
                    session.setAttribute("adminId", admin.getId());
                    return admin.getId();
                }
            }
        }
        return null;
    }

    // ================================================================
    //  GET — pedidos del cliente logueado (JSON, para pedidos.jsp)
    // ================================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");

        Integer clienteId = obtenerClienteIdDeSesion(request);
        if (clienteId == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().print("[]");
            return;
        }

        int currentTenantId = libreria.util.TenantContext.getCurrentTenantId();
        List<Map<String, Object>> pedidosCliente = this.pedidoDAO.listarPorCliente(currentTenantId, clienteId);

        response.getWriter().print(construirJsonPedidos(pedidosCliente));
    }

    @SuppressWarnings("unchecked")
    private String construirJsonPedidos(List<Map<String, Object>> pedidos) {
        SimpleDateFormat fmtFecha = new SimpleDateFormat("dd/MM/yyyy");
        SimpleDateFormat fmtHora  = new SimpleDateFormat("hh:mm a", Locale.US);

        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < pedidos.size(); i++) {
            Map<String, Object> p = pedidos.get(i);
            if (i > 0) json.append(",");

            Object fechaObj = p.get("fecha");
            String fechaStr = "";
            String horaStr  = "";
            if (fechaObj instanceof Date) {
                fechaStr = fmtFecha.format((Date) fechaObj);
                horaStr  = fmtHora.format((Date) fechaObj);
            }

            String tipoEntrega = (String) p.get("tipoEntrega");
            String codigoPromo = (String) p.get("codigoPromo");
            Double descuentoPromo = (Double) p.get("descuentoPromo");
            String comprobante = (String) p.get("comprobante");

            json.append("{")
                .append("\"id\":\"").append(esc((String) p.get("id"))).append("\",")
                .append("\"fecha\":\"").append(esc(fechaStr)).append("\",")
                .append("\"hora\":\"").append(esc(horaStr)).append("\",")
                .append("\"estado\":\"").append(esc(capitalizar((String) p.get("estado")))).append("\",")
                .append("\"direccion\":\"").append(esc((String) p.get("direccion"))).append("\",")
                .append("\"pago\":\"").append(esc((String) p.get("pago"))).append("\",")
                .append("\"subtotal\":").append(p.get("subtotal")).append(",")
                .append("\"descuento\":").append(p.get("descuento")).append(",")
                .append("\"envio\":").append(p.get("envio")).append(",")
                .append("\"total\":").append(p.get("total")).append(",")
                .append("\"tipoEntrega\":\"").append(esc(tipoEntrega != null ? tipoEntrega : "delivery")).append("\",")
                .append("\"codigoPromo\":").append(codigoPromo != null ? "\"" + esc(codigoPromo) + "\"" : "null").append(",")
                .append("\"descuentoPromo\":").append(descuentoPromo != null ? descuentoPromo : 0.0).append(",")
                .append("\"comprobante\":").append(comprobante != null ? "\"" + esc(comprobante) + "\"" : "null").append(",")
                .append("\"items\":").append(construirJsonItems((List<Map<String, Object>>) p.get("items")))
                .append("}");
        }
        json.append("]");
        return json.toString();
    }

    private String construirJsonItems(List<Map<String, Object>> items) {
        if (items == null) return "[]";
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            Map<String, Object> it = items.get(i);
            if (i > 0) json.append(",");
            json.append("{")
                .append("\"nombre\":\"").append(esc((String) it.get("nombre"))).append("\",")
                .append("\"img\":\"").append(esc((String) it.get("img"))).append("\",")
                .append("\"qty\":").append(it.get("qty")).append(",")
                .append("\"precio\":").append(it.get("precio"))
                .append("}");
        }
        json.append("]");
        return json.toString();
    }

    /** PENDIENTE -> Pendiente (la BD guarda mayusculas, el frontend de pedidos.jsp espera Capitalizado). */
    private String capitalizar(String estado) {
        if (estado == null || estado.isEmpty()) return "Pendiente";
        return estado.substring(0, 1).toUpperCase() + estado.substring(1).toLowerCase();
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
