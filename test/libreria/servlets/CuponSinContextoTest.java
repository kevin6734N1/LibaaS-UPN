package libreria.servlets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.CuponDAO;
import libreria.dao.TenantDAO;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * C3 — pruebas causales de CuponServlet sin contexto de tienda (congeladas en etapa A).
 * Rojo causal: hoy validarCupon resuelve tienda 1 (getCurrentTenantId con fallback)
 * y consulta la tienda 1 para un cupón que no es de ninguna tienda conocida.
 * Verde esperado: rechazo explícito 400 + nunca consulta tienda alguna.
 */
class CuponSinContextoTest {

    private CuponDAO cuponDAO;
    private TenantDAO tenantDAO;
    private CuponServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter salida;

    @BeforeEach
    void setUp() throws Exception {
        cuponDAO = mock(CuponDAO.class);
        tenantDAO = mock(TenantDAO.class);
        servlet = new CuponServlet(cuponDAO, tenantDAO);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        salida = new StringWriter();
        when(request.getParameter("accion")).thenReturn("validar");
        when(request.getParameter("codigo")).thenReturn("BIENVENIDA10");
        when(response.getWriter()).thenReturn(new PrintWriter(salida));
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("C3: validar cupón sin slug ni sesión NO consulta la tienda 1 — rechaza 400")
    void validarSinContextoSeRechazaYNoConsultaTienda1() throws Exception {
        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(salida.toString()).contains("\"ok\":false");
        verify(cuponDAO, never()).buscarPorCodigo(anyInt(), anyString());
        verifyNoInteractionsConTiendas();
    }

    @Test
    @DisplayName("C3: con tienda en sesión (cliente logueado) resuelve SU tienda — cuando no hay contexto")
    void conTiendaEnSesionResuelveLaTiendaDeLaSesion() throws Exception {
        HttpSession sesion = mock(HttpSession.class);
        when(request.getSession(anyBoolean())).thenReturn(sesion);
        when(request.getSession(false)).thenReturn(sesion);
        when(sesion.getAttribute("tenant_id")).thenReturn(7);
        when(tenantDAO.buscarPorId(7)).thenReturn(tiendaConCupones());

        servlet.doGet(request, response);

        verify(cuponDAO, never()).buscarPorCodigo(1, "BIENVENIDA10");
        verify(cuponDAO).buscarPorCodigo(7, "BIENVENIDA10");
    }

    @Test
    @DisplayName("C3: validación con contexto de slug sigue intacta (regresión congelada)")
    void conContextoSeConservaElFlujoActual() throws Exception {
        TenantContext.setCurrentTenantId(3);
        when(tenantDAO.buscarPorId(3)).thenReturn(tiendaConCupones());

        servlet.doGet(request, response);

        verify(cuponDAO).buscarPorCodigo(3, "BIENVENIDA10");
    }

    private void verifyNoInteractionsConTiendas() {
        verifyNoInteractions(tenantDAO);
    }

    private libreria.models.Tenant tiendaConCupones() {
        libreria.models.Tenant tienda = new libreria.models.Tenant(7, "norte", "Norte", "A007");
        tienda.setActivo(true);
        tienda.setCuponesActivos(true);
        return tienda;
    }
}
