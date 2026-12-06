package libreria.filtros;

import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletException;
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

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de TenantFilter y AuthFilter para validacion de routing,
 * aislamiento de contexto y permisos basados en roles (Semana 2A).
 */
class TenantAndAuthFilterTest {

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"superadmin-reportes.jsp","superadmin-librerias.jsp","PlataformaServlet"})
    void nuevasRutasGlobalesNoSonSlugs(String ruta) throws Exception {
        when(request.getRequestURI()).thenReturn("/LibaaS/"+ruta);tenantFilter.doFilter(request,response,chain);
        verify(chain).doFilter(request,response);verifyNoInteractions(tenantDAO);
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"ADMIN","VENDEDOR","cliente"})
    void panelPlataformaBloqueadoParaCuentasDeTienda(String rol) throws Exception {
        when(request.getServletPath()).thenReturn("/superadmin-librerias.jsp");when(session.getAttribute("rol")).thenReturn(rol);
        authFilter.doFilter(request,response,chain);verify(response).sendError(eq(403),anyString());verifyNoInteractions(chain);
    }
    @Test void superadminPuedeGestionarLibreriasEnRutaGlobal() throws Exception {
        when(request.getServletPath()).thenReturn("/PlataformaServlet");when(request.getMethod()).thenReturn("POST");
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");when(session.getAttribute("adminId")).thenReturn(1);
        authFilter.doFilter(request,response,chain);verify(chain).doFilter(request,response);
    }
    @Test void superadminNoPuedeAbrirPanelGlobalDentroDeSlug() throws Exception {
        when(request.getServletPath()).thenReturn("/superadmin-reportes.jsp");when(session.getAttribute("rol")).thenReturn("SUPERADMIN");when(session.getAttribute("adminId")).thenReturn(1);
        TenantContext.setCurrentTenant(new Tenant(1,"brenda","Brenda","A001"));
        authFilter.doFilter(request,response,chain);verify(response).sendError(eq(403),anyString());verifyNoInteractions(chain);
    }

    @Test
    void auditoriaGlobalDeCuponesNoSeInterpretaComoSlugDeTienda() throws Exception {
        when(request.getRequestURI()).thenReturn("/LibaaS/admin-cupones.jsp");
        tenantFilter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        verifyNoInteractions(tenantDAO);
    }

    @Test
    void superAdminPuedeAbrirLaAuditoriaDeCuponesEnSoloLectura() throws Exception {
        when(request.getServletPath()).thenReturn("/admin-cupones.jsp");
        when(request.getMethod()).thenReturn("GET");
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        authFilter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
    }

    @Test
    void superAdminNoPuedeEnviarCambiosDesdeLaPaginaDeCupones() throws Exception {
        when(request.getServletPath()).thenReturn("/admin-cupones.jsp");
        when(request.getMethod()).thenReturn("POST");
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        authFilter.doFilter(request, response, chain);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void vendedorNoPuedeAbrirLaPaginaDeCupones() throws Exception {
        when(request.getServletPath()).thenReturn("/admin-cupones.jsp");
        when(request.getMethod()).thenReturn("GET");
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");
        authFilter.doFilter(request, response, chain);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    void protegeLosForwardsInternos() {
        assertThat(AuthFilter.class.getAnnotation(jakarta.servlet.annotation.WebFilter.class).dispatcherTypes())
                .contains(jakarta.servlet.DispatcherType.FORWARD);
    }

    private TenantFilter tenantFilter;
    private AuthFilter authFilter;
    private TenantDAO tenantDAO;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private FilterChain chain;
    private RequestDispatcher dispatcher;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        tenantDAO = mock(TenantDAO.class);
        tenantFilter = new TenantFilter(tenantDAO);
        authFilter = new AuthFilter();

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        session = mock(HttpSession.class);
        chain = mock(FilterChain.class);
        dispatcher = mock(RequestDispatcher.class);

        responseWriter = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
        when(request.getSession(false)).thenReturn(session);
        when(request.getSession()).thenReturn(session);
        when(request.getContextPath()).thenReturn("/LibaaS");
        when(request.getRequestDispatcher(anyString())).thenReturn(dispatcher);

        // Mocks de tiendas
        Tenant brenda = new Tenant(1, "brenda", "Librería Brenda", "A001");
        Tenant manuel = new Tenant(2, "manuel", "Librería Manuel", "B001");
        when(tenantDAO.buscarPorSlug("brenda")).thenReturn(brenda);
        when(tenantDAO.buscarPorSlug("manuel")).thenReturn(manuel);
        when(tenantDAO.buscarPorSlug("fantasma")).thenReturn(null);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("TenantFilter resuelve slug '/brenda/' y despacha a '/index.jsp' configurando TenantContext")
    void tenantFilter_resuelveSlugBrenda() throws ServletException, IOException {
        when(request.getRequestURI()).thenReturn("/LibaaS/brenda/");

        tenantFilter.doFilter(request, response, chain);

        verify(request).setAttribute(eq("currentTenant"), any(Tenant.class));
        verify(request).getRequestDispatcher("/index.jsp");
        verify(dispatcher).forward(any(libreria.util.TenantRequest.class), eq(response));
    }

    @Test
    @DisplayName("TenantFilter para slug inexistente retorna HTTP 404")
    void tenantFilter_slugInexistente_retorna404() throws ServletException, IOException {
        when(request.getRequestURI()).thenReturn("/LibaaS/fantasma/catalogo.jsp");

        tenantFilter.doFilter(request, response, chain);

        verify(response).sendError(eq(HttpServletResponse.SC_NOT_FOUND), anyString());
        verify(dispatcher, never()).forward(any(), any());
    }

    @Test
    @DisplayName("TenantFilter para archivos estaticos en /brenda/css/style.css reenvia a /css/style.css")
    void tenantFilter_recursosEstaticos_reenviaASubruta() throws ServletException, IOException {
        when(request.getRequestURI()).thenReturn("/LibaaS/brenda/css/style.css");

        tenantFilter.doFilter(request, response, chain);

        verify(request).getRequestDispatcher("/css/style.css");
        verify(dispatcher).forward(any(libreria.util.TenantRequest.class), eq(response));
    }

    @Test
    @DisplayName("AuthFilter: Vendedor puede acceder a gestion de productos de su tienda")
    void authFilter_vendedor_accedeAProductos() throws ServletException, IOException {
        when(request.getRequestURI()).thenReturn("/LibaaS/productos.jsp");
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");
        when(session.getAttribute("tenant_id")).thenReturn(1);
        TenantContext.setCurrentTenant(new Tenant(1, "brenda", "Librería Brenda", "A001"));

        authFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("AuthFilter: Vendedor NO puede acceder a reportes de su tienda (HTTP 403 Forbidden)")
    void authFilter_vendedor_bloqueadoEnReportes_403() throws ServletException, IOException {
        when(request.getRequestURI()).thenReturn("/LibaaS/ReporteServlet");
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");
        when(session.getAttribute("tenant_id")).thenReturn(1);
        TenantContext.setCurrentTenant(new Tenant(1, "brenda", "Librería Brenda", "A001"));

        authFilter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(request, response);
        assertThat(responseWriter.toString()).contains("403").contains("Vendedor");
    }

    @Test
    @DisplayName("AuthFilter: Administrador de tienda 1 intentando acceder a recursos de tienda 2 recibe 403")
    void authFilter_crossTenant_bloqueado_403() throws ServletException, IOException {
        when(request.getRequestURI()).thenReturn("/LibaaS/admin.jsp");
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("tenant_id")).thenReturn(1); // Sesion en tienda 1
        TenantContext.setCurrentTenant(new Tenant(2, "manuel", "Librería Manuel", "B001")); // Contexto tienda 2

        authFilter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Administrador puede consultar productos paginados de su tienda")
    void adminPuedeConsultarProductosPaginados() throws Exception {

        when(request.getRequestURI())
            .thenReturn("/LibaaS/ProductoServlet");

        when(request.getServletPath())
            .thenReturn("/ProductoServlet");

        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("pagina")).thenReturn("1");

        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("tenant_id")).thenReturn(1);
        when(session.getAttribute("adminId")).thenReturn(1);

        TenantContext.setCurrentTenant(
            new Tenant(1, "brenda", "Libreria Brenda", "A001")
        );

        authFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("Administrador no puede consultar productos paginados de otra tienda")
    void bloquearPaginacionCrossTenant() throws Exception {

        when(request.getRequestURI())
            .thenReturn("/LibaaS/ProductoServlet");

        when(request.getServletPath())
            .thenReturn("/ProductoServlet");

        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("pagina")).thenReturn("1");

        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("tenant_id")).thenReturn(1);
        when(session.getAttribute("adminId")).thenReturn(1);

        TenantContext.setCurrentTenant(
            new Tenant(2, "manuel", "Libreria Manuel", "B001")
        );

        authFilter.doFilter(request, response, chain);

        verify(response).setStatus(
            HttpServletResponse.SC_FORBIDDEN
        );

        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("El catalogo publico sigue disponible sin sesion")
    void catalogoPublicoSinSesion() throws Exception {

        when(request.getRequestURI())
            .thenReturn("/LibaaS/ProductoServlet");

        when(request.getServletPath())
            .thenReturn("/ProductoServlet");

        when(request.getMethod()).thenReturn("GET");
        when(request.getSession(false)).thenReturn(null);

        TenantContext.setCurrentTenant(
            new Tenant(1, "brenda", "Libreria Brenda", "A001")
        );

        authFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("La paginacion administrativa requiere sesion")
    void bloquearPaginacionSinSesion() throws Exception {

        when(request.getRequestURI())
            .thenReturn("/LibaaS/ProductoServlet");

        when(request.getServletPath())
            .thenReturn("/ProductoServlet");

        when(request.getMethod()).thenReturn("GET");
        when(request.getParameter("pagina")).thenReturn("1");
        when(request.getSession(false)).thenReturn(null);

        TenantContext.setCurrentTenant(
            new Tenant(1, "brenda", "Libreria Brenda", "A001")
        );

        authFilter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
    }
}
