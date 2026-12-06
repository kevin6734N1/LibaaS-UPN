package libreria.servlets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.TenantDAO;
import libreria.models.Tenant;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * F6 / H6 — la ruta reservada /ConfiguracionServlet no tiene slug.
 * Debe resolver la tienda igual que TenantContext.resolverTenant (contexto → sesión),
 * sin elegir tienda 1 ni lanzar antes de mirar la sesión.
 */
class ConfiguracionServletSinSlugTest {

    private TenantDAO tenantDAO;
    private ConfiguracionServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter salida;

    @BeforeEach
    void setUp() throws Exception {
        tenantDAO = mock(TenantDAO.class);
        servlet = new ConfiguracionServlet(tenantDAO);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        salida = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(salida));
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("F6/H6: sin contexto pero con sesión, usa la tienda de la sesión (no lanza)")
    void sinContextoConSesionUsaLaTiendaDeLaSesion() throws Exception {
        HttpSession sesion = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(sesion);
        when(sesion.getAttribute("tenant_id")).thenReturn(7);
        Tenant tienda = new Tenant(7, "norte", "Librería Norte", "A007");
        tienda.setColorPrimario("#123456");
        tienda.setColorSecundario("#abcdef");
        when(tenantDAO.buscarPorId(7)).thenReturn(tienda);

        servlet.doGet(request, response);

        assertThat(salida.toString()).contains("\"ok\":true").contains("\"id\":7");
        verify(tenantDAO).buscarPorId(7);
    }

    @Test
    @DisplayName("F6/H6: sin contexto ni sesión se rechaza explícitamente, sin consultar tienda alguna")
    void sinContextoNiSesionSeRechaza() throws Exception {
        when(request.getSession(false)).thenReturn(null);

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(salida.toString()).contains("\"ok\":false");
        verifyNoInteractions(tenantDAO);
    }

    @Test
    @DisplayName("F6/H6: con contexto de slug sigue intacto (regresión)")
    void conContextoSeConservaElFlujo() throws Exception {
        Tenant tienda = new Tenant(1, "brenda", "Librería Brenda", "A001");
        TenantContext.setCurrentTenant(tienda);
        when(tenantDAO.buscarPorId(1)).thenReturn(tienda);

        servlet.doGet(request, response);

        assertThat(salida.toString()).contains("\"ok\":true").contains("\"id\":1");
        verify(tenantDAO).buscarPorId(1);
        verify(tenantDAO, never()).buscarPorId(7);
    }
}
