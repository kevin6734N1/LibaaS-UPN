package libreria.servlets;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import libreria.dao.PlataformaDAO;
import libreria.util.Csrf;
import libreria.util.Json;
import libreria.util.ReportePdfService;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@WebServlet(urlPatterns={"/PlataformaServlet"})
public class PlataformaServlet extends HttpServlet {
    private final PlataformaDAO dao;
    public PlataformaServlet() { this(new PlataformaDAO()); }
    public PlataformaServlet(PlataformaDAO dao) { this.dao=dao; }

    private HttpSession autorizar(HttpServletRequest req,HttpServletResponse res) throws IOException {
        res.setContentType("application/json;charset=UTF-8");
        res.setHeader("Cache-Control","no-store");
        var s=req.getSession(false);
        if(s==null || s.getAttribute("adminId")==null) { error(res,401,"Inicia sesión como SuperAdmin."); return null; }
        if(!"SUPERADMIN".equalsIgnoreCase(String.valueOf(s.getAttribute("rol")))) { error(res,403,"Solo SuperAdmin puede gestionar la plataforma.");return null; }
        return s;
    }
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res) throws IOException {
        var session=autorizar(req,res);if(session==null)return;
        try {
            String accion=req.getParameter("accion");
            if("librerias".equals(accion)) {
                res.getWriter().print(Json.escribir(Map.of("ok",true,"librerias",dao.listarLibrerias(),"csrf",Csrf.token(session))));return;
            }
            if(!"reporte".equals(accion) && !"pdf".equals(accion)) {error(res,400,"Acción inválida.");return;}
            String periodo=Objects.requireNonNullElse(req.getParameter("periodo"),"mes");
            LocalDate hoy=LocalDate.now(ZoneId.of("America/Lima"));
            LocalDate desde=switch(periodo) {
                case "semana" -> hoy.minusDays(6);
                case "mes" -> hoy.minusMonths(1).plusDays(1);
                case "anio" -> hoy.minusYears(1).plusDays(1);
                default -> throw new IllegalArgumentException("Elige semana, mes o año.");
            };
            var data=new LinkedHashMap<>(dao.reporte(desde,hoy.plusDays(1)));
            if ("pdf".equals(accion)) {
                @SuppressWarnings("unchecked") var stats=(Map<String,Object>)data.get("stats");
                res.setContentType("application/pdf");
                res.setHeader("Content-Disposition","inline; filename=\"reporte_global_superadmin.pdf\"");
                try {
                    ReportePdfService.generarReporteGlobalSuperAdminPdf(periodo,desde.toString(),hoy.toString(),
                        ((Number)stats.get("ingresos")).doubleValue(),((Number)stats.get("ventas")).intValue(),
                        ((Number)stats.get("clientes")).intValue(),res.getOutputStream());
                } catch (com.lowagie.text.DocumentException e) { throw new IOException("No se pudo generar el PDF",e); }
                return;
            }
            data.put("ok",true);data.put("desde",desde.toString());data.put("hasta",hoy.toString());
            data.put("origen","real");res.getWriter().print(Json.escribir(data));
        } catch(IllegalArgumentException e) {error(res,400,e.getMessage());}
        catch(SQLException e) {log("No se pudo consultar la plataforma",e);error(res,503,"No se pudieron cargar los datos. Vuelve a intentarlo.");}
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res) throws IOException {
        req.setCharacterEncoding("UTF-8");var s=autorizar(req,res);if(s==null)return;
        if(!Csrf.valida(req)) {error(res,403,"La sesión de confirmación venció. Actualiza la página.");return;}
        String accion=req.getParameter("accion");
        if(!Set.of("desactivar","reactivar").contains(Objects.requireNonNullElse(accion,""))) {error(res,400,"Acción inválida.");return;}
        try {
            int id=Integer.parseInt(req.getParameter("id"));if(id<=0)throw new IllegalArgumentException("Librería inválida.");
            String nombre=req.getParameter("nombre");if(nombre==null || nombre.isBlank())throw new IllegalArgumentException("Confirma el nombre de la librería.");
            dao.cambiarEstado(id,"reactivar".equals(accion),nombre);
            log("SuperAdmin #"+s.getAttribute("adminId")+" ejecutó "+accion+" en librería #"+id);
            res.getWriter().print(Json.escribir(Map.of("ok",true,"mensaje","reactivar".equals(accion)?"Librería reactivada. El plan conserva su vencimiento.":"Librería desactivada. Sus datos se conservan.")));
        } catch(NoSuchElementException e) {error(res,404,e.getMessage());}
        catch(IllegalArgumentException e) {error(res,400,"Revisa el ID y el nombre exacto de la librería.");}
        catch(IllegalStateException e) {error(res,409,e.getMessage());}
        catch(SQLException e) {log("No se pudo cambiar el estado de la librería",e);error(res,503,"No se pudo guardar el cambio. Vuelve a intentarlo.");}
    }
    private void error(HttpServletResponse res,int status,String mensaje) throws IOException {
        res.setStatus(status);res.getWriter().print(Json.escribir(Map.of("ok",false,"mensaje",mensaje)));
    }
}
