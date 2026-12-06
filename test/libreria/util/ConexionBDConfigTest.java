package libreria.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Pruebas Unitarias - ConexionBD (Configuración dinámica y resolución para AWS)")
class ConexionBDConfigTest {

    @AfterEach
    void tearDown() {
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        System.clearProperty("db.sslMode");
        ConexionBD.recargarConfiguracion();
    }

    @Test
    @DisplayName("Host localhost o 127.0.0.1 debe usar por defecto puerto 3307 para no colisionar con Brenda local")
    void hostLocalhostUsaPuerto3307PorDefecto() {
        System.setProperty("db.host", "localhost");
        System.clearProperty("db.port");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getHost()).isEqualTo("localhost");
        assertThat(ConexionBD.getPuerto()).isEqualTo("3307");
    }

    @Test
    @DisplayName("Host remoto o IP privada de EC2 (ej: 10.0.1.50) debe usar por defecto puerto estándar 3306")
    void hostRemotoUsaPuerto3306PorDefecto() {
        System.setProperty("db.host", "10.0.1.50");
        System.clearProperty("db.port");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getHost()).isEqualTo("10.0.1.50");
        assertThat(ConexionBD.getPuerto()).isEqualTo("3306");
        assertThat(ConexionBD.getJdbcUrl()).contains("10.0.1.50:3306");
    }

    @Test
    @DisplayName("Host docker interno 'db' debe usar por defecto puerto estándar 3306")
    void hostDockerDbUsaPuerto3306() {
        System.setProperty("db.host", "db");
        System.clearProperty("db.port");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getHost()).isEqualTo("db");
        assertThat(ConexionBD.getPuerto()).isEqualTo("3306");
    }

    @Test
    @DisplayName("Puerto explícito tiene precedencia sobre puertos por defecto")
    void puertoExplicitoTienePrecedencia() {
        System.setProperty("db.host", "10.0.1.50");
        System.setProperty("db.port", "3308");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getPuerto()).isEqualTo("3308");
        assertThat(ConexionBD.getJdbcUrl()).contains("10.0.1.50:3308");
    }

    @Test
    @DisplayName("La URL JDBC usa PREFERRED por defecto y no desactiva SSL")
    void jdbcUsaSslPreferredPorDefecto() {
        // La variable de entorno DB_SSL_MODE tiene precedencia sobre el default;
        // si el entorno la define, este test no puede comprobar el valor por defecto.
        org.junit.jupiter.api.Assumptions.assumeTrue(
            System.getenv("DB_SSL_MODE") == null,
            "DB_SSL_MODE definida en el entorno: no se puede verificar el default");

        System.clearProperty("db.sslMode");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getJdbcUrl())
            .contains("sslMode=PREFERRED")
            .doesNotContain("useSSL=false");
    }

    @Test
    @DisplayName("Permite exigir TLS sin verificar identidad (REQUIRED)")
    void jdbcPermiteSslRequired() {
        System.setProperty("db.sslMode", "REQUIRED");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getJdbcUrl())
            .contains("sslMode=REQUIRED")
            .doesNotContain("useSSL=false");
    }

    @Test
    @DisplayName("Permite verificar la cadena del certificado (VERIFY_CA)")
    void jdbcPermiteVerifyCa() {
        System.setProperty("db.sslMode", "VERIFY_CA");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getJdbcUrl())
            .contains("sslMode=VERIFY_CA")
            .doesNotContain("sslMode=REQUIRED")
            .doesNotContain("useSSL=false");
    }

    @Test
    @DisplayName("Permite verificar la identidad del servidor (VERIFY_IDENTITY)")
    void jdbcPermiteVerificarIdentidad() {
        System.setProperty("db.sslMode", "VERIFY_IDENTITY");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getJdbcUrl())
            .contains("sslMode=VERIFY_IDENTITY")
            .doesNotContain("useSSL=false");
    }

    @Test
    @DisplayName("Lo que se valida es lo que se inyecta en la URL (case y espacios)")
    void jdbcNormalizaSslMode(){
        System.setProperty("db.sslMode", " required ");
        ConexionBD.recargarConfiguracion();

        assertThat(ConexionBD.getJdbcUrl()).contains("sslMode=REQUIRED");
    }

    @Test
    @DisplayName("Rechaza un modo SSL inválido sin dejar la configuración a medias")
    void jdbcRechazaSslInvalido() {
        ConexionBD.recargarConfiguracion();
        String hostAntes = ConexionBD.getHost();
        String puertoAntes = ConexionBD.getPuerto();
        String urlAntes = ConexionBD.getJdbcUrl();

        System.setProperty("db.sslMode", "INVALIDO");

        org.assertj.core.api.Assertions.assertThatThrownBy(
            ConexionBD::recargarConfiguracion
        ).isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("DB_SSL_MODE no válido");

        // Recarga atómica: un fallo de validación no muta el estado previo.
        assertThat(ConexionBD.getHost()).isEqualTo(hostAntes);
        assertThat(ConexionBD.getPuerto()).isEqualTo(puertoAntes);
        assertThat(ConexionBD.getJdbcUrl()).isEqualTo(urlAntes);
    }

    @Test
    @DisplayName("Un reload fallido con otros campos nuevos tampoco muta el estado")
    void reloadFallidoNoMutaHostNiPuerto() {
        ConexionBD.recargarConfiguracion();
        String hostAntes = ConexionBD.getHost();

        System.setProperty("db.host", "nuevo-host-migrado.int");
        System.setProperty("db.port", "9999");
        System.setProperty("db.sslMode", "INVALIDO");

        org.assertj.core.api.Assertions.assertThatThrownBy(
            ConexionBD::recargarConfiguracion
        ).isInstanceOf(IllegalArgumentException.class);

        assertThat(ConexionBD.getHost()).isEqualTo(hostAntes);
        assertThat(ConexionBD.getPuerto()).isNotEqualTo("9999");
    }
}
