package libreria.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ConfiguracionContextXmlC5Test - LibaaS (F4 / C5)
 *
 * El elemento same-site de cookie-config en web.xml no existe en el esquema
 * Jakarta Servlet 6.0 y Tomcat 11.0.27 no lo lee (sin regla en WebXml), por lo
 * que la EC2 emite JSESSIONID sin ese atributo. El mecanismo soportado por
 * Tomcat 11 es el CookieProcessor del contexto de la aplicacion, versionado
 * en WebContent/META-INF/context.xml y empaquetado por el maven-war-plugin
 * como META-INF/context.xml dentro del WAR.
 */
@DisplayName("F4/C5 - Emision de SameSite=Lax en la cookie de sesion (Tomcat 11)")
class ConfiguracionContextXmlC5Test {

    private static final Path RUTA_CONTEXT_XML = Path.of("WebContent", "META-INF", "context.xml");

    @Test
    @DisplayName("El WAR versiona META-INF/context.xml para desplegar el CookieProcessor")
    void elWarVersionaContextXml() {
        assertThat(RUTA_CONTEXT_XML)
                .as("WebContent/META-INF/context.xml (el war-plugin lo empaqueta como META-INF/context.xml)")
                .exists()
                .isRegularFile();
    }

    @Test
    @DisplayName("El CookieProcessor declara sameSiteCookies=lax (cabecera SameSite=Lax)")
    void elCookieProcessorEmiteSameSiteLax() throws IOException {
        assertThat(RUTA_CONTEXT_XML)
                .as("sin META-INF/context.xml el WAR no puede declarar el CookieProcessor")
                .exists();

        String contextXml = Files.readString(RUTA_CONTEXT_XML);

        assertThat(contextXml)
                .as("CookieProcessor de Tomcat 11 que emite SameSite=Lax en JSESSIONID (C5)")
                .contains("<CookieProcessor")
                .contains("sameSiteCookies=\"lax\"");
    }
}
