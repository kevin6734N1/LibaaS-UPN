package libreria.filtros;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.util.Csrf;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas del control CSRF del panel administrativo y SuperAdmin (F5/C2).
 * El token sincronizador vive en el atributo de sesión "plataformaCsrf"
 * (unificado con PlataformaServlet) y viaja al servidor en la cabecera
 * "X-CSRF-Token" de los fetch o en el campo "csrf" de los formularios.
 */
class CsrfFilterTest {

    private CsrfFilter csrfFilter;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private FilterChain chain;
    private StringWriter cuerpo;
    private final Map<String, Object> atributos = new HashMap<>();

    @BeforeEach
    void setUp() throws IOException {
        csrfFilter = new CsrfFilter();
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        session = mock(HttpSession.class);
        chain = mock(FilterChain.class);
        cuerpo = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(cuerpo));
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(anyString())).thenAnswer(c -> atributos.get(c.getArgument(0)));
        doAnswer(c -> { atributos.put(c.getArgument(0), c.getArgument(1)); return null; })
                .when(session).setAttribute(anyString(), any());
    }

    private void postDePanel(String ruta) {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn(ruta);
    }

    @Test
    @DisplayName("POST a un servlet del panel sin token devuelve 403 y la cadena no continúa")
    void postDePanelSinTokenDevuelve403YNoContinuaCadena() throws Exception {
        atributos.put("plataformaCsrf", "token-sesion");
        postDePanel("/ProductoServlet");

        csrfFilter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
        assertThat(cuerpo.toString()).contains("\"ok\":false");
    }

    @Test
    @DisplayName("POST a un servlet del panel sin sesión devuelve 403")
    void postDePanelSinSesionDevuelve403() throws Exception {
        when(request.getSession(false)).thenReturn(null);
        postDePanel("/PlanServlet");

        csrfFilter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    @DisplayName("POST con un token que no coincide con la sesión devuelve 403")
    void postConTokenInvalidoDevuelve403() throws Exception {
        atributos.put("plataformaCsrf", "token-sesion");
        when(request.getHeader("X-CSRF-Token")).thenReturn("token-ajeno");
        postDePanel("/ClienteServlet");

        csrfFilter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    @DisplayName("POST con el token válido de la cabecera continúa la cadena")
    void postConTokenValidoContinuaLaCadena() throws Exception {
        atributos.put("plataformaCsrf", "token-sesion");
        when(request.getHeader("X-CSRF-Token")).thenReturn("token-sesion");
        postDePanel("/ProductoServlet");

        csrfFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(cuerpo.toString()).isEmpty();
    }

    @Test
    @DisplayName("POST del formulario del panel con el campo csrf continúa la cadena")
    void postConTokenDelFormularioContinuaLaCadena() throws Exception {
        atributos.put("plataformaCsrf", "token-sesion");
        postDePanel("/PedidoServlet");
        when(request.getParameter("accion")).thenReturn("cambiarEstado");
        when(request.getParameter("csrf")).thenReturn("token-sesion");

        csrfFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("GET pasa sin token")
    void getPasaSinToken() throws Exception {
        when(request.getMethod()).thenReturn("GET");
        when(request.getServletPath()).thenReturn("/ClienteServlet");

        csrfFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/LoginServlet", "/RegistroServlet", "/AltaTiendaServlet", "/AccesibilidadServlet"})
    @DisplayName("POST a rutas públicas excluidas pasa sin token")
    void postDeRutasPublicasExcluidasPasaSinToken(String ruta) throws Exception {
        when(request.getMethod()).thenReturn("POST");
        when(request.getServletPath()).thenReturn(ruta);

        csrfFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("PedidoServlet solo exige token para accion=cambiarEstado")
    void pedidosCambiarEstadoSiRequierenToken() throws Exception {
        atributos.put("plataformaCsrf", "token-sesion");
        postDePanel("/PedidoServlet");
        when(request.getParameter("accion")).thenReturn("cambiarEstado");

        csrfFilter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    @Test
    @DisplayName("Los POST del comprador a PedidoServlet no exigen token (los cubre SameSite)")
    void pedidosDelCompradorNoRequierenToken() throws Exception {
        postDePanel("/PedidoServlet");
        when(request.getParameter("accion")).thenReturn("cancelarPedido");

        csrfFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("El token se genera una sola vez y se expone en la sesión como plataformaCsrf")
    void elTokenSeGeneraEnSesionComoPlataformaCsrf() {
        String token = Csrf.token(session);

        assertThat(token).isNotBlank()
                .matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
        assertThat(atributos.get("plataformaCsrf")).isEqualTo(token);
        verify(session, times(1)).setAttribute(eq("plataformaCsrf"), eq(token));

        assertThat(Csrf.token(session)).isEqualTo(token);
    }

    @Test
    @DisplayName("La validación compara la cabecera (o el campo csrf) con el token de la sesión")
    void validaComparaConElTokenDeSesion() {
        String token = Csrf.token(session);
        when(request.getHeader("X-CSRF-Token")).thenReturn(token);
        assertThat(Csrf.valida(request)).isTrue();

        when(request.getHeader("X-CSRF-Token")).thenReturn("token-ajeno");
        assertThat(Csrf.valida(request)).isFalse();

        when(request.getParameter("csrf")).thenReturn(token);
        when(request.getHeader("X-CSRF-Token")).thenReturn(null);
        assertThat(Csrf.valida(request)).isTrue();
    }

    @Test
    @DisplayName("Sin token en sesión la validación rechaza aunque el cliente envíe datos")
    void sinTokenEnSesionLaValidacionRechaza() {
        when(request.getHeader("X-CSRF-Token")).thenReturn("cualquier-cosa");
        assertThat(Csrf.valida(request)).isFalse();
    }

    @Test
    @DisplayName("El filtro se registra para REQUEST y FORWARD en las rutas de los servlets del panel")
    void elFiltroSeRegistraEnRequestYForwardDelPanel() {
        var anotacion = CsrfFilter.class.getAnnotation(jakarta.servlet.annotation.WebFilter.class);
        assertThat(anotacion).isNotNull();
        assertThat(anotacion.dispatcherTypes())
                .containsExactlyInAnyOrder(jakarta.servlet.DispatcherType.REQUEST, jakarta.servlet.DispatcherType.FORWARD);
        assertThat(anotacion.urlPatterns()).contains(
                "/PlataformaServlet", "/ProductoServlet", "/PedidoServlet", "/ClienteServlet",
                "/EmpleadoServlet", "/ConfiguracionServlet", "/PlanServlet", "/plan",
                "/SoporteServlet", "/soporte", "/CuponServlet", "/api/cupones");
    }
}
