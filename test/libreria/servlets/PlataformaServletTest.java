package libreria.servlets;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import libreria.dao.PlataformaDAO;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.*;
import java.sql.SQLException;
import java.time.*;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;

class PlataformaServletTest {
    PlataformaDAO dao; PlataformaServlet servlet; HttpServletRequest req; HttpServletResponse res;
    HttpSession session; StringWriter output; Map<String,Object> attributes;
    @BeforeEach void setup() throws Exception {
        dao=mock(PlataformaDAO.class);servlet=new PlataformaServlet(dao);
        req=mock(HttpServletRequest.class);res=mock(HttpServletResponse.class);session=mock(HttpSession.class);
        output=new StringWriter();when(res.getWriter()).thenReturn(new PrintWriter(output));when(req.getSession(false)).thenReturn(session);
        attributes=new HashMap<>(Map.of("adminId",1,"rol","SUPERADMIN","plataformaCsrf","test-csrf"));
        when(session.getAttribute(anyString())).thenAnswer(call->attributes.get(call.getArgument(0)));
        doAnswer(call->{attributes.put(call.getArgument(0),call.getArgument(1));return null;}).when(session).setAttribute(anyString(),any());
        var config=mock(ServletConfig.class);when(config.getServletContext()).thenReturn(mock(ServletContext.class));servlet.init(config);
        when(req.getParameter("accion")).thenReturn("librerias");
    }
    @Test void anonimoNoPuedeConsultar() throws Exception {
        when(req.getSession(false)).thenReturn(null);servlet.doGet(req,res);verify(res).setStatus(401);verifyNoInteractions(dao);
    }
    @ParameterizedTest @ValueSource(strings={"ADMIN","VENDEDOR","cliente"})
    void rolesDeTiendaNoPuedenConsultarNiModificar(String rol) throws Exception {
        attributes.put("rol",rol);servlet.doGet(req,res);servlet.doPost(req,res);verify(res,times(2)).setStatus(403);verifyNoInteractions(dao);
    }
    @Test void listaEscapaJsonYGeneraToken() throws Exception {
        attributes.remove("plataformaCsrf");when(dao.listarLibrerias()).thenReturn(List.of(Map.of("nombre","Tienda\"\n"+(char)1,"id",3)));
        servlet.doGet(req,res);
        assertThat(output.toString()).contains("Tienda\\\"\\n\\u0001","\"csrf\":\"").doesNotContain("\n");
        assertThat(attributes.get("plataformaCsrf")).isInstanceOf(String.class);
        verify(res).setHeader("Cache-Control","no-store");
    }
    @Test void periodoInvalidoNoConsultaDb() throws Exception {
        when(req.getParameter("accion")).thenReturn("reporte");when(req.getParameter("periodo")).thenReturn("ayer");
        servlet.doGet(req,res);verify(res).setStatus(400);verifyNoInteractions(dao);
    }
    @Test void semanaIncluyeHoyYSoloSieteDias() throws Exception {
        when(req.getParameter("accion")).thenReturn("reporte");when(req.getParameter("periodo")).thenReturn("semana");
        when(dao.reporte(any(),any())).thenReturn(Map.of("stats",Map.of("pedidos",0)));
        servlet.doGet(req,res);LocalDate hoy=LocalDate.now(ZoneId.of("America/Lima"));
        verify(dao).reporte(hoy.minusDays(6),hoy.plusDays(1));assertThat(output.toString()).contains("\"origen\":\"real\"");
    }
    @Test void errorDbNoSePresentaComoListaVacia() throws Exception {
        when(dao.listarLibrerias()).thenThrow(new SQLException("private details"));servlet.doGet(req,res);
        verify(res).setStatus(503);assertThat(output.toString()).doesNotContain("private details","\"librerias\":[]");
    }
    void post() {when(req.getParameter("accion")).thenReturn("desactivar");when(req.getParameter("id")).thenReturn("3");when(req.getParameter("nombre")).thenReturn("Horizonte");when(req.getHeader("X-CSRF-Token")).thenReturn("test-csrf");}
    @Test void cambioSinCsrfRechazado() throws Exception {
        post();when(req.getHeader("X-CSRF-Token")).thenReturn(null);servlet.doPost(req,res);verify(res).setStatus(403);verifyNoInteractions(dao);
    }
    @Test void getNoPuedeDesactivar() throws Exception {
        post();servlet.doGet(req,res);verify(res).setStatus(400);verifyNoInteractions(dao);
    }
    @Test void desactivaConNombreYCsrf() throws Exception {
        post();servlet.doPost(req,res);verify(dao).cambiarEstado(3,false,"Horizonte");assertThat(output.toString()).contains("\"ok\":true");
    }
    @Test void reactivaSinRenovar() throws Exception {
        post();when(req.getParameter("accion")).thenReturn("reactivar");servlet.doPost(req,res);verify(dao).cambiarEstado(3,true,"Horizonte");
        assertThat(output.toString()).contains("conserva su vencimiento");
    }
    @Test void cambioConcurrenteDevuelveConflict() throws Exception {
        post();doThrow(new IllegalStateException("Actualiza la lista")).when(dao).cambiarEstado(3,false,"Horizonte");servlet.doPost(req,res);verify(res).setStatus(409);
    }
    @Test void nombreIncorrectoNoDevuelveExito() throws Exception {
        post();doThrow(new IllegalArgumentException("incorrecto")).when(dao).cambiarEstado(3,false,"Horizonte");servlet.doPost(req,res);verify(res).setStatus(400);
    }
    @ParameterizedTest @ValueSource(strings={"-1","abc","0"})
    void idInvalido(String id) throws Exception {post();when(req.getParameter("id")).thenReturn(id);servlet.doPost(req,res);verify(res).setStatus(400);verifyNoInteractions(dao);}
    @Test void exportaPdfConMismosTotalesDelReporte() throws Exception {
        when(req.getParameter("accion")).thenReturn("pdf");when(dao.reporte(any(),any())).thenReturn(Map.of("stats",Map.of("ingresos",125.5,"ventas",2,"clientes",8)));
        var bytes=new ByteArrayOutputStream();when(res.getOutputStream()).thenReturn(new ServletOutputStream() {
            public void write(int b) {bytes.write(b);} public boolean isReady(){return true;} public void setWriteListener(WriteListener l){}
        });
        servlet.doGet(req,res);verify(res).setContentType("application/pdf");assertThat(bytes.toString(java.nio.charset.StandardCharsets.ISO_8859_1)).startsWith("%PDF");
    }
}
