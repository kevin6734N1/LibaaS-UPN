package libreria.servlets;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

import libreria.dao.ProductoDAO;
import libreria.models.Producto;

/**
 * ProductoServlet - Libreria Brenda
 *
 * GET  /ProductoServlet           -> JSON compatible con el catalogo publico
 * GET  /ProductoServlet?pagina=1  -> listado administrativo paginado con filtros
 * POST /ProductoServlet accion=crear        -> inserta producto nuevo
 * POST /ProductoServlet accion=editar       -> actualiza producto existente
 * POST /ProductoServlet accion=toggleActivo -> invierte activo/inactivo
 * POST /ProductoServlet accion=eliminar     -> elimina producto
 */
@WebServlet("/ProductoServlet")
@jakarta.servlet.annotation.MultipartConfig(maxFileSize=5*1024*1024,maxRequestSize=6*1024*1024)
public class ProductoServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final ProductoDAO dao;

    public ProductoServlet() {
        this(new ProductoDAO());
    }

    ProductoServlet(ProductoDAO dao) {
        this.dao = dao;
    }

    // ================================================================
    //  GET — listado publico y paginacion administrativa
    // ================================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json;charset=UTF-8");

        String parametroPagina = request.getParameter("pagina");

        try {

            // Mantener compatibilidad con el catalogo publico.
            if (parametroPagina == null) {
                response.getWriter().write(
                    construirJsonProductos(dao.listarTodos())
                );
                return;
            }

            // Paginacion del panel administrativo.
            int limite = 20;
            int pagina = 1;

            try {
                pagina = Integer.parseInt(parametroPagina);
            } catch (NumberFormatException e) {
                pagina = 1;
            }

            String busqueda = request.getParameter("busqueda");
            String categoria = request.getParameter("categoria");
            String estado = request.getParameter("estado");

            int totalFiltrados = dao.contarFiltrados(
                busqueda, categoria, estado
            );

            int totalPaginas = Math.max(
                1, (int) Math.ceil((double) totalFiltrados / limite)
            );

            pagina = Math.max(1, Math.min(pagina, totalPaginas));

            List<Producto> productos = dao.listarPaginado(
                pagina, limite, busqueda, categoria, estado
            );

            java.util.Map<String, Integer> stats =
                dao.obtenerEstadisticas();

            StringBuilder json = new StringBuilder("{");

            json.append("\"productos\":")
                .append(construirJsonProductos(productos))
                .append(",\"pagina\":").append(pagina)
                .append(",\"limite\":").append(limite)
                .append(",\"totalFiltrados\":").append(totalFiltrados)
                .append(",\"totalPaginas\":").append(totalPaginas)
                .append(",\"estadisticas\":{")
                .append("\"total\":")
                .append(stats.getOrDefault("total", 0))
                .append(",\"activos\":")
                .append(stats.getOrDefault("activos", 0))
                .append(",\"stockBajo\":")
                .append(stats.getOrDefault("stockBajo", 0))
                .append(",\"categorias\":")
                .append(stats.getOrDefault("categorias", 0))
                .append("}}");

            response.getWriter().write(json.toString());

        } catch (IllegalArgumentException e) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                "{\"ok\":false,\"error\":\"Parámetros inválidos.\"}"
            );

        } catch (IllegalStateException e) {

            log("Error consultando productos", e);

            response.setStatus(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                "{\"ok\":false,\"error\":\"No se pudieron consultar los productos.\"}"
            );
        }
    }

    /** Convierte una lista de productos a JSON. */
    private String construirJsonProductos(List<Producto> productos) {

        StringBuilder json = new StringBuilder("[");

        for (int i = 0; i < productos.size(); i++) {

            Producto p = productos.get(i);

            if (i > 0) json.append(",");

            json.append("{")
                .append("\"id\":").append(p.getId()).append(",")
                .append("\"nombre\":\"").append(esc(p.getNombre())).append("\",")
                .append("\"descripcion\":\"").append(esc(p.getDescripcion())).append("\",")
                .append("\"precio\":").append(p.getPrecio()).append(",")
                .append("\"stock\":").append(p.getStock()).append(",")
                .append("\"categoria\":\"").append(esc(p.getCategoria())).append("\",")
                .append("\"imagen\":\"").append(esc(p.getImagen())).append("\",")
                .append("\"etiqueta\":\"").append(esc(p.getEtiqueta())).append("\",")
                .append("\"activo\":").append(p.isActivo())
                .append("}");
        }

        json.append("]");

        return json.toString();
    }

    // ================================================================
    //  POST — crear / editar / toggleActivo / eliminar
    // ================================================================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");

        String accion = request.getParameter("accion");
        PrintWriter out = response.getWriter();

        try {
            if ("crear".equals(accion)) {
                Producto p = leerProductoDeRequest(request);
                int nuevoId = dao.crear(p);
                if (nuevoId > 0) {
                    out.print("{\"ok\":true,\"id\":" + nuevoId + "}");
                } else {
                    out.print("{\"ok\":false,\"error\":\"No se pudo crear el producto.\"}");
                }

            } else if ("editar".equals(accion)) {
                Producto p = leerProductoDeRequest(request);
                p.setId(Integer.parseInt(request.getParameter("id")));
                boolean ok = dao.editar(p);
                out.print("{\"ok\":" + ok + "}");

            } else if ("toggleActivo".equals(accion)) {
                int id = Integer.parseInt(request.getParameter("id"));
                boolean ok = dao.toggleActivo(id);
                out.print("{\"ok\":" + ok + "}");

            } else if ("eliminar".equals(accion)) {
                int id = Integer.parseInt(request.getParameter("id"));
                boolean ok = dao.eliminar(id);
                out.print("{\"ok\":" + ok + "}");

            } else {
                response.setStatus(400);
                out.print("{\"ok\":false,\"error\":\"Accion desconocida.\"}");
            }
        } catch (IllegalStateException e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            out.print("{\"ok\":false,\"error\":\"" + esc(e.getMessage()) + "\"}");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"ok\":false,\"error\":\"" + esc(e.getMessage()) + "\"}");
        }
    }

    // ================================================================
    //  HELPERS
    // ================================================================
    private Producto leerProductoDeRequest(HttpServletRequest req) throws IOException, ServletException {
        Producto p = new Producto();
        p.setTenantId(libreria.util.TenantContext.getCurrentTenantId());
        p.setNombre(req.getParameter("nombre"));
        p.setDescripcion(req.getParameter("descripcion"));
        p.setCategoria(req.getParameter("categoria"));
        p.setImagen(req.getParameter("imagen") != null && !req.getParameter("imagen").isEmpty()
                    ? req.getParameter("imagen") : "images/productos.png");
        p.setEtiqueta(req.getParameter("etiqueta"));

        p.setPrecio(Double.parseDouble(req.getParameter("precio")));
        p.setStock(Integer.parseInt(req.getParameter("stock")));

        if (p.getNombre()==null || p.getNombre().isBlank() || !Double.isFinite(p.getPrecio()) || p.getPrecio()<0 || p.getStock()<0)
            throw new IllegalArgumentException("Nombre, precio y stock válidos son obligatorios");
        if (req.getContentType()!=null && req.getContentType().startsWith("multipart/")) {
            Part image=req.getPart("archivoImagen");
            if (image!=null && image.getSize()>0) p.setImagen(libreria.util.UploadService.guardarImagen(image.getInputStream().readAllBytes(),image.getSubmittedFileName()));
        }
        if (!p.getImagen().matches("(?:images|uploads)/[A-Za-z0-9_./-]+") || p.getImagen().contains(".."))
            throw new IllegalArgumentException("Ruta de imagen inválida");

        return p;
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t");
    }
}
