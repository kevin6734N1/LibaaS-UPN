package libreria.servlets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.CuponDAO;
import libreria.dao.TenantDAO;
import libreria.models.Cupon;
import libreria.models.Tenant;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - CuponServlet y Control de Acceso (TDD)")
class CuponServletTest {

    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private HttpSession session;
    @Mock private CuponDAO cuponDAO;
    @Mock private TenantDAO tenantDAO;

    private StringWriter stringWriter;
    private PrintWriter printWriter;
    private AutoCloseable mocks;
    private CuponServlet servlet;

    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);
        stringWriter = new StringWriter();
        printWriter = new PrintWriter(stringWriter);
        when(response.getWriter()).thenReturn(printWriter);
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession()).thenReturn(session);
        when(request.getSession(true)).thenReturn(session);

        TenantContext.setCurrentTenantId(1);
        servlet = new CuponServlet(cuponDAO, tenantDAO);
    }

    @AfterEach
    void tearDown() throws Exception {
        TenantContext.clear();
        if (mocks != null) {
            mocks.close();
        }
    }

    @Test
    @DisplayName("Validar cupón debe rechazar si la tienda tiene los cupones desactivados")
    void testValidarCuponTiendaDesactivada() throws Exception {
        Tenant t = new Tenant();
        t.setId(1);
        t.setCuponesActivos(false);
        when(tenantDAO.buscarPorId(1)).thenReturn(t);

        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("accion")).thenReturn("validar");
        when(request.getParameter("codigo")).thenReturn("PROMO10");
        when(request.getParameter("subtotal")).thenReturn("50.00");

        servlet.doGet(request, response);

        printWriter.flush();
        String json = stringWriter.toString();
        assertTrue(json.contains("\"ok\":false"), "Debe indicar fallo: " + json);
        assertTrue(json.toLowerCase().contains("no están habilitados") || json.toLowerCase().contains("desactivado"),
                "Debe informar que los cupones están deshabilitados: " + json);
    }

    @Test
    @DisplayName("Validar cupón válido debe calcular descuento correctamente")
    void testValidarCuponValido() throws Exception {
        Tenant t = new Tenant();
        t.setId(1);
        t.setCuponesActivos(true);
        when(tenantDAO.buscarPorId(1)).thenReturn(t);

        Cupon cupon = new Cupon(1, "DESC20", "PORCENTAJE", 20.0, true, null);
        when(cuponDAO.buscarPorCodigo(1, "DESC20")).thenReturn(cupon);
        when(cuponDAO.haSidoUsadoPorCliente(eq(1), eq("DESC20"), anyInt())).thenReturn(false);

        when(session.getAttribute("clienteId")).thenReturn(5);
        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("accion")).thenReturn("validar");
        when(request.getParameter("codigo")).thenReturn("DESC20");
        when(request.getParameter("subtotal")).thenReturn("100.00");

        servlet.doGet(request, response);

        printWriter.flush();
        String json = stringWriter.toString();
        assertTrue(json.contains("\"ok\":true"), "Debe indicar éxito: " + json);
        assertTrue(json.contains("\"descuento\":20.0"), "Descuento del 20% sobre 100 debe ser 20.0: " + json);
    }

    @Test
    @DisplayName("Validar cupón debe rechazar si ya fue canjeado por el cliente en esa tienda")
    void testValidarCuponYaUsado() throws Exception {
        Tenant t = new Tenant();
        t.setId(1);
        t.setCuponesActivos(true);
        when(tenantDAO.buscarPorId(1)).thenReturn(t);

        Cupon cupon = new Cupon(1, "UNICO", "MONTO_FIJO", 10.0, true, null);
        when(cuponDAO.buscarPorCodigo(1, "UNICO")).thenReturn(cupon);
        when(cuponDAO.haSidoUsadoPorCliente(1, "UNICO", 5)).thenReturn(true);

        when(session.getAttribute("clienteId")).thenReturn(5);
        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("accion")).thenReturn("validar");
        when(request.getParameter("codigo")).thenReturn("UNICO");
        when(request.getParameter("subtotal")).thenReturn("50.00");

        servlet.doGet(request, response);

        printWriter.flush();
        String json = stringWriter.toString();
        assertTrue(json.contains("\"ok\":false"), "Debe indicar fallo: " + json);
        assertTrue(json.toLowerCase().contains("ya ha sido utilizado") || json.toLowerCase().contains("ya usado"),
                "Debe informar que ya fue canjeado: " + json);
    }

    @Test
    @DisplayName("SuperAdmin NO puede crear cupones (regla explícita de privacidad y seguridad)")
    void testSuperAdminNoPuedeCrearCupones() throws Exception {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getParameter("accion")).thenReturn("crear");
        when(request.getParameter("codigo")).thenReturn("HACKPROMO");
        when(request.getParameter("tipo")).thenReturn("MONTO_FIJO");
        when(request.getParameter("valor")).thenReturn("50");

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(cuponDAO, never()).crear(any());
    }

    @Test
    @DisplayName("Vendedor NO puede crear cupones")
    void testVendedorNoPuedeCrearCupones() throws Exception {
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");
        when(request.getParameter("accion")).thenReturn("crear");
        when(request.getParameter("codigo")).thenReturn("VENDPROMO");
        when(request.getParameter("tipo")).thenReturn("MONTO_FIJO");
        when(request.getParameter("valor")).thenReturn("10");

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(cuponDAO, never()).crear(any());
    }

    @Test
    @DisplayName("Admin de la tienda SÍ puede crear cupones válidos")
    void testAdminPuedeCrearCupones() throws Exception {
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("adminTenantId")).thenReturn(1);
        when(cuponDAO.crear(any(Cupon.class))).thenReturn(true);

        when(request.getParameter("accion")).thenReturn("crear");
        when(request.getParameter("codigo")).thenReturn("VERANO2026");
        when(request.getParameter("tipo")).thenReturn("PORCENTAJE");
        when(request.getParameter("valor")).thenReturn("15");

        servlet.doPost(request, response);

        verify(cuponDAO).crear(argThat(c ->
                c.getTenantId() == 1 &&
                "VERANO2026".equals(c.getCodigo()) &&
                "PORCENTAJE".equals(c.getTipo()) &&
                c.getValor() == 15.0
        ));
    }

    @Test
    @DisplayName("SuperAdmin puede consultar lista de definiciones en modo sólo lectura")
    void testSuperAdminLecturaDefiniciones() throws Exception {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("accion")).thenReturn("listar");

        List<Cupon> definiciones = new ArrayList<>();
        definiciones.add(new Cupon(1, "TIENDA1PROMO", "MONTO_FIJO", 10.0, true, null));
        definiciones.add(new Cupon(2, "TIENDA2PROMO", "PORCENTAJE", 20.0, true, null));
        when(cuponDAO.listarTodosSuperAdmin()).thenReturn(definiciones);

        servlet.doGet(request, response);

        printWriter.flush();
        String json = stringWriter.toString();
        assertTrue(json.contains("\"ok\":true"), "Debe indicar éxito: " + json);
        assertTrue(json.contains("TIENDA1PROMO"), "Debe listar definición de tienda 1: " + json);
        assertTrue(json.contains("TIENDA2PROMO"), "Debe listar definición de tienda 2: " + json);
    }
}
