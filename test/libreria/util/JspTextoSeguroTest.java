package libreria.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.io.TempDir;
import javax.tools.ToolProvider;
import java.nio.file.*;
import java.net.URLClassLoader;
import java.util.regex.Pattern;
import static org.assertj.core.api.Assertions.*;

/** Evalúa las expresiones Java reales de las vistas con texto de ataque.
 * No simula un navegador ni declara probado el flujo completo de los JSP. */
class JspTextoSeguroTest {
    @TempDir Path temporal;
    @ParameterizedTest
    @CsvSource({"index.jsp,nombreCliente.split", "carrito.jsp,nombreCliente.split", "pedidos.jsp,nombreCliente.split",
        "admin.jsp,adminNombre", "admin-pedidos.jsp,adminNombre", "productos.jsp,adminNombre",
        "clientes.jsp,adminNombre", "reportes.jsp,adminNombre",
        "admin.jsp,cliente", "admin-plan.jsp,tenant.getNombre", "admin-pedidos.jsp,p.get(\"pago\")"})
    void textoControladoPorUsuariosSeRenderizaSinEtiquetas(String jsp,String selector) throws Exception {
        var matcher=Pattern.compile("<%=\\s*(.*?)\\s*%>",Pattern.DOTALL)
            .matcher(Files.readString(Path.of("WebContent",jsp)));
        String expresion=null;
        while(matcher.find()) {
            String candidata=matcher.group(1);
            boolean coincide=selector.equals("cliente") ? candidata.matches("(?:libreria\\.util\\.Html\\.escape\\()?cliente\\)?") : candidata.contains(selector);
            if(coincide){expresion=candidata;break;}
        }
        assertThat(expresion).as("Expresión renderizada por %s",jsp).isNotNull();
        String programa="public class VistaEvaluada { static String texto=\"<svg/onload=alert(1)>\\\"'&\"; "
            +"static class Sesion { Object getAttribute(String key){return texto;} } "
            +"static class Tienda { String getNombre(){return texto;} } "
            +"public static String render(){ String nombreCliente=texto; String cliente=texto; "
            +"var session=new Sesion(); var tenant=new Tienda(); var p=java.util.Map.of(\"pago\",texto); "
            +"return String.valueOf("+expresion+"); }}";
        Path fuente=temporal.resolve("VistaEvaluada.java"); Files.writeString(fuente,programa);
        var compilador=ToolProvider.getSystemJavaCompiler(); assertThat(compilador).isNotNull();
        String clases=Path.of(Html.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        assertThat(compilador.run(null,null,null,"-classpath",clases,"-d",temporal.toString(),fuente.toString())).isZero();
        try(var loader=new URLClassLoader(new java.net.URL[]{temporal.toUri().toURL()},getClass().getClassLoader())) {
            Object html=loader.loadClass("VistaEvaluada").getMethod("render").invoke(null);
            assertThat(html).isEqualTo("&lt;svg/onload=alert(1)&gt;&quot;&#39;&amp;");
        }
    }
}
