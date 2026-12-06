package libreria.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ConfiguracionHttpsF4Test - LibaaS (F4 / C5 / O1)
 *
 * Verifica que los artefactos de despliegue dejen constancia del tratamiento
 * de R1: HTTPS directo en nginx, cookie de sesion segura y cabeceras.
 * Las pruebas leen la configuracion versionada; la verificacion en la EC2
 * (curl -k -I, nginx -t) se documenta por separado tras la autorizacion.
 */
@DisplayName("F4/C5 - HTTPS en el servidor (configuracion versionada)")
class ConfiguracionHttpsF4Test {

    private static String leer(String ruta) throws IOException {
        return Files.readString(Path.of(ruta));
    }

    @Test
    @DisplayName("La cookie de sesion sale con Secure, HttpOnly y SameSite=Lax")
    void cookieDeSesionSegura() throws IOException {
        String webXml = leer("WebContent/WEB-INF/web.xml");

        assertThat(webXml)
                .contains("<http-only>true</http-only>")
                .contains("<secure>true</secure>")
                .contains("<same-site>lax</same-site>");
    }

    @Test
    @DisplayName("nginx sirve HTTPS directo con HSTS y mantiene el puerto 80 para el tunel")
    void nginxCon443YTunel() throws IOException {
        String conf = leer("deploy/aws/nginx/conf.d/libaas.conf");

        assertThat(conf)
                .contains("listen 443 ssl;")
                .contains("ssl_certificate /etc/nginx/certs/")
                .contains("ssl_certificate_key /etc/nginx/certs/")
                .contains("Strict-Transport-Security");
        assertThat(conf).contains("listen 80;");
        assertThat(conf).doesNotContain("return 301 https://");
    }

    @Test
    @DisplayName("El compose monta los certificados y el snippet compartido en el proxy")
    void composeMontaCertificados() throws IOException {
        String compose = leer("deploy/aws/docker-compose.app.yml");

        assertThat(compose).contains("/etc/nginx/certs:ro");
        assertThat(compose).contains("/etc/nginx/snippets:ro");
    }

    @Test
    @DisplayName("nginx oculta su version y envia CSP (O1)")
    void cabecerasDeSeguridadO1() throws IOException {
        String nginxConf = leer("deploy/aws/nginx/nginx.conf");
        String siteConf = leer("deploy/aws/nginx/conf.d/libaas.conf");

        String headers = leer("deploy/aws/nginx/snippets/libaas-headers.conf");

        assertThat(nginxConf).contains("server_tokens off;");
        assertThat(headers).contains("Content-Security-Policy");
        assertThat(siteConf).contains("libaas-headers.conf");
    }
}
