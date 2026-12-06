package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.CuponDAO;
import libreria.dao.TenantDAO;
import libreria.models.Cupon;
import libreria.models.Tenant;
import libreria.util.TenantContext;

import java.io.IOException;
import java.io.PrintWriter;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * CuponServlet - LibaaS
 * Gestión y canje de cupones por tenant:
 * - Validación para clientes en el carrito (respetando switch de cupones de la tienda).
 * - Administración de cupones por ADMIN de la tienda.
 * - Restricción estricta: SuperAdmin y Vendedores NO pueden crear ni modificar cupones.
 * - SuperAdmin cuenta con lectura exclusiva de definiciones globales.
 */
@WebServlet(name = "CuponServlet", urlPatterns = {"/CuponServlet", "/api/cupones"})
public class CuponServlet extends HttpServlet {

    private final CuponDAO cuponDAO;
    private final TenantDAO tenantDAO;

    public CuponServlet() {
        this(new CuponDAO(), new TenantDAO());
    }

    public CuponServlet(CuponDAO cuponDAO, TenantDAO tenantDAO) {
        this.cuponDAO = cuponDAO;
        this.tenantDAO = tenantDAO;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        String accion = request.getParameter("accion");
        if (accion == null) accion = "validar";

        switch (accion) {
            case "validar" -> validarCupon(request, response);
            case "listar" -> listarCupones(request, response);
            default -> {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().print("{\"ok\":false,\"error\":\"Acción no soportada\"}");
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");
        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        String rol = session != null ? (String) session.getAttribute("rol") : null;

        // Reglas de negocio confirmadas:
        // - El SuperAdmin NO puede crear cupones (ni por soporte)
        // - Los Vendedores NO administran cupones
        // - Solo el ADMIN de la tienda puede crear o modificar cupones
        if (rol == null || !"ADMIN".equalsIgnoreCase(rol)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().print("{\"ok\":false,\"error\":\"No autorizado para administrar cupones\"}");
            return;
        }

        String accion = request.getParameter("accion");
        if ("crear".equalsIgnoreCase(accion)) {
            crearCupon(request, response);
        } else if ("toggle".equalsIgnoreCase(accion)) {
            toggleCupon(request, response);
        } else {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().print("{\"ok\":false,\"error\":\"Acción no soportada\"}");
        }
    }

    private void validarCupon(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        Integer tenantIdObj = TenantContext.resolverTenant(request);
        if (tenantIdObj == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"No se pudo determinar la tienda: accede desde tu tienda (/brenda/...) o inicia sesión antes de validar el cupón.\"}");
            return;
        }
        int tenantId = tenantIdObj;

        Tenant tenant = tenantDAO.buscarPorId(tenantId);
        if (tenant == null || !tenant.isCuponesActivos()) {
            out.print("{\"ok\":false,\"error\":\"Los cupones de descuento no están habilitados en esta tienda.\"}");
            return;
        }

        String codigo = request.getParameter("codigo");
        if (codigo == null || codigo.isBlank()) {
            out.print("{\"ok\":false,\"error\":\"Código de cupón requerido\"}");
            return;
        }

        Cupon cupon = cuponDAO.buscarPorCodigo(tenantId, codigo);
        if (cupon == null || !cupon.isValido()) {
            out.print("{\"ok\":false,\"error\":\"Cupón inválido o expirado\"}");
            return;
        }

        // Validar si el cliente ya utilizó este cupón en esta tienda
        HttpSession session = request.getSession(false);
        Integer clienteId = session != null ? (Integer) session.getAttribute("clienteId") : null;
        if (clienteId != null) {
            boolean yaUsado = cuponDAO.haSidoUsadoPorCliente(tenantId, cupon.getCodigo(), clienteId);
            if (yaUsado) {
                out.print("{\"ok\":false,\"error\":\"Este cupón ya ha sido utilizado en una compra anterior\"}");
                return;
            }
        }

        double subtotal = 0.0;
        try {
            subtotal = Double.parseDouble(request.getParameter("subtotal"));
        } catch (Exception ignored) {}

        double descuento = cupon.calcularDescuento(subtotal);

        out.print(String.format(
                java.util.Locale.US,
                "{\"ok\":true,\"codigo\":\"%s\",\"tipo\":\"%s\",\"valor\":%.2f,\"descuento\":%.2f,\"subtotal\":%.2f}",
                escapar(cupon.getCodigo()),
                escapar(cupon.getTipo()),
                cupon.getValor(),
                descuento,
                subtotal
        ));
    }

    private void listarCupones(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        HttpSession session = request.getSession(false);
        String rol = session != null ? (String) session.getAttribute("rol") : null;

        if ("SUPERADMIN".equalsIgnoreCase(rol)) {
            // Lectura de definiciones por tienda sin datos privados de clientes
            List<Cupon> cupones = cuponDAO.listarTodosSuperAdmin();
            out.print(serializarListaCupones(cupones));
            return;
        }

        if ("ADMIN".equalsIgnoreCase(rol)) {
            int tenantId = TenantContext.getCurrentTenantId();
            List<Cupon> cupones = cuponDAO.listarPorTenant(tenantId);
            out.print(serializarListaCupones(cupones));
            return;
        }

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        out.print("{\"ok\":false,\"error\":\"Acceso no autorizado a cupones\"}");
    }

    private void crearCupon(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        int tenantId = TenantContext.getCurrentTenantId();

        String codigo = request.getParameter("codigo");
        if (codigo == null || codigo.isBlank()) {
            codigo = "PROMO-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        } else {
            codigo = codigo.trim().toUpperCase();
        }

        String tipo = request.getParameter("tipo");
        if (tipo == null || (!"PORCENTAJE".equalsIgnoreCase(tipo) && !"MONTO_FIJO".equalsIgnoreCase(tipo))) {
            tipo = "MONTO_FIJO";
        }

        double valor = 0.0;
        try {
            valor = Double.parseDouble(request.getParameter("valor"));
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"Valor numérico inválido\"}");
            return;
        }

        if (valor <= 0 || ("PORCENTAJE".equalsIgnoreCase(tipo) && valor > 100.0)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"Valor fuera de rango: porcentaje debe ser > 0 y <= 100; monto fijo debe ser > 0\"}");
            return;
        }

        Date fechaExp = null;
        String expParam = request.getParameter("fechaExpiracion");
        if (expParam != null && !expParam.isBlank()) {
            try {
                fechaExp = new SimpleDateFormat("yyyy-MM-dd").parse(expParam.trim());
            } catch (ParseException ignored) {}
        }

        Cupon cupon = new Cupon(tenantId, codigo, tipo, valor, true, fechaExp);
        boolean ok = cuponDAO.crear(cupon);

        if (ok) {
            out.print(String.format("{\"ok\":true,\"codigo\":\"%s\"}", escapar(codigo)));
        } else {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            out.print("{\"ok\":false,\"error\":\"No se pudo crear el cupón (posible código duplicado en la tienda)\"}");
        }
    }

    private void toggleCupon(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PrintWriter out = response.getWriter();
        int tenantId = TenantContext.getCurrentTenantId();

        String codigo = request.getParameter("codigo");
        boolean activo = Boolean.parseBoolean(request.getParameter("activo"));

        boolean ok = cuponDAO.toggleActivo(tenantId, codigo, activo);
        if (ok) {
            out.print("{\"ok\":true}");
        } else {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            out.print("{\"ok\":false,\"error\":\"No se pudo actualizar el cupón\"}");
        }
    }

    private String serializarListaCupones(List<Cupon> cupones) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"ok\":true,\"cupones\":[");
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        for (int i = 0; i < cupones.size(); i++) {
            Cupon c = cupones.get(i);
            if (i > 0) sb.append(",");
            sb.append("{");
            sb.append("\"tenantId\":").append(c.getTenantId()).append(",");
            sb.append("\"codigo\":\"").append(escapar(c.getCodigo())).append("\",");
            sb.append("\"tipo\":\"").append(escapar(c.getTipo())).append("\",");
            sb.append("\"valor\":").append(String.format(java.util.Locale.US, "%.2f", c.getValor())).append(",");
            sb.append("\"activo\":").append(c.isActivo()).append(",");
            sb.append("\"fechaExpiracion\":").append(c.getFechaExpiracion() != null ? "\"" + sdf.format(c.getFechaExpiracion()) + "\"" : "null");
            sb.append("}");
        }
        sb.append("]}");
        return sb.toString();
    }

    private String escapar(String valor) {
        if (valor == null) return "";
        return valor.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }
}
