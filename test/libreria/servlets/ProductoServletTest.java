package libreria.servlets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.dao.ProductoDAO;
import libreria.models.Producto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ProductoServletTest {

    private ProductoDAO dao;
    private ProductoServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter writer;

    @BeforeEach
    void setUp() throws Exception {

        dao = mock(ProductoDAO.class);
        servlet = new ProductoServlet(dao);

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);

        writer = new StringWriter();

        when(response.getWriter())
            .thenReturn(new PrintWriter(writer));

        when(dao.obtenerEstadisticas()).thenReturn(
            Map.of(
                "total", 500,
                "activos", 450,
                "stockBajo", 35,
                "categorias", 8
            )
        );
    }

    @Test
    @DisplayName("500 productos generan 25 paginas de 20 registros")
    void paginarQuinientosProductos() throws Exception {

        when(request.getParameter("pagina")).thenReturn("1");

        when(dao.contarFiltrados(null, null, null))
            .thenReturn(500);

        List<Producto> productos = new ArrayList<>();

        for (int i = 1; i <= 20; i++) {
            Producto p = new Producto();
            p.setId(i);
            p.setNombre("Producto " + i);
            p.setPrecio(20.0);
            p.setStock(10);
            p.setActivo(true);
            productos.add(p);
        }

        when(dao.listarPaginado(1, 20, null, null, null))
            .thenReturn(productos);

        servlet.doGet(request, response);

        String json = writer.toString();

        assertThat(json)
            .contains("\"pagina\":1,")
            .contains("\"limite\":20,")
            .contains("\"totalFiltrados\":500,")
            .contains("\"totalPaginas\":25,")
            .contains("\"total\":500,")
            .contains("\"id\":20,");

        verify(dao).listarPaginado(1, 20, null, null, null);
        verify(dao, never()).listarTodos();
    }

    @Test
    @DisplayName("La segunda pagina solicita los siguientes registros")
    void solicitarSegundaPagina() throws Exception {

        when(request.getParameter("pagina")).thenReturn("2");

        when(dao.contarFiltrados(null, null, null))
            .thenReturn(500);

        when(dao.listarPaginado(2, 20, null, null, null))
            .thenReturn(List.of());

        servlet.doGet(request, response);

        verify(dao).listarPaginado(2, 20, null, null, null);

        assertThat(writer.toString())
            .contains("\"pagina\":2,");
    }

    @Test
    @DisplayName("Una pagina superior al limite se ajusta a la ultima")
    void ajustarPaginaSuperior() throws Exception {

        when(request.getParameter("pagina")).thenReturn("999");

        when(dao.contarFiltrados(null, null, null))
            .thenReturn(500);

        when(dao.listarPaginado(25, 20, null, null, null))
            .thenReturn(List.of());

        servlet.doGet(request, response);

        verify(dao).listarPaginado(25, 20, null, null, null);

        assertThat(writer.toString())
            .contains("\"pagina\":25,");
    }

    @Test
    @DisplayName("Una pagina negativa se ajusta a la primera")
    void ajustarPaginaNegativa() throws Exception {

        when(request.getParameter("pagina")).thenReturn("-5");

        when(dao.contarFiltrados(null, null, null))
            .thenReturn(500);

        when(dao.listarPaginado(1, 20, null, null, null))
            .thenReturn(List.of());

        servlet.doGet(request, response);

        verify(dao).listarPaginado(1, 20, null, null, null);
    }

    @Test
    @DisplayName("Una pagina no numerica se ajusta a la primera")
    void ajustarPaginaInvalida() throws Exception {

        when(request.getParameter("pagina")).thenReturn("abc");

        when(dao.contarFiltrados(null, null, null))
            .thenReturn(500);

        when(dao.listarPaginado(1, 20, null, null, null))
            .thenReturn(List.of());

        servlet.doGet(request, response);

        verify(dao).listarPaginado(1, 20, null, null, null);
    }

    @Test
    @DisplayName("Los filtros se aplican antes de paginar")
    void aplicarFiltros() throws Exception {

        when(request.getParameter("pagina")).thenReturn("1");
        when(request.getParameter("busqueda")).thenReturn("Libro");
        when(request.getParameter("categoria")).thenReturn("Libros");
        when(request.getParameter("estado")).thenReturn("activo");

        when(dao.contarFiltrados("Libro", "Libros", "activo"))
            .thenReturn(45);

        when(dao.listarPaginado(
            1, 20, "Libro", "Libros", "activo"
        )).thenReturn(List.of());

        servlet.doGet(request, response);

        verify(dao).contarFiltrados(
            "Libro", "Libros", "activo"
        );

        verify(dao).listarPaginado(
            1, 20, "Libro", "Libros", "activo"
        );

        assertThat(writer.toString())
            .contains("\"totalFiltrados\":45,")
            .contains("\"totalPaginas\":3,")
            .contains("\"total\":500,");
    }

    @Test
    @DisplayName("Una busqueda sin resultados conserva una pagina valida")
    void busquedaSinResultados() throws Exception {

        when(request.getParameter("pagina")).thenReturn("1");

        when(dao.contarFiltrados(null, null, null))
            .thenReturn(0);

        when(dao.listarPaginado(1, 20, null, null, null))
            .thenReturn(List.of());

        servlet.doGet(request, response);

        assertThat(writer.toString())
            .contains("\"productos\":[]")
            .contains("\"totalFiltrados\":0,")
            .contains("\"totalPaginas\":1,");
    }

    @Test
    @DisplayName("El catalogo publico conserva su respuesta original")
    void conservarCatalogoPublico() throws Exception {

        when(dao.listarTodos()).thenReturn(List.of());

        servlet.doGet(request, response);

        assertThat(writer.toString()).isEqualTo("[]");

        verify(dao).listarTodos();
        verify(dao, never()).obtenerEstadisticas();
    }

    @Test
    @DisplayName("Un estado invalido retorna HTTP 400")
    void rechazarEstadoInvalido() throws Exception {

        when(request.getParameter("pagina")).thenReturn("1");
        when(request.getParameter("estado")).thenReturn("incorrecto");

        when(dao.contarFiltrados(null, null, "incorrecto"))
            .thenThrow(new IllegalArgumentException("Estado invalido"));

        servlet.doGet(request, response);

        verify(response).setStatus(
            HttpServletResponse.SC_BAD_REQUEST
        );

        assertThat(writer.toString())
            .contains("\"ok\":false");
    }
}