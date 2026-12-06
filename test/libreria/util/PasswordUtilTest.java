package libreria.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordUtilTest {

    @Test
    @DisplayName("Debe generar un hash BCrypt no nulo y con formato valido")
    void debeGenerarHashBCryptValido() {
        String password = "passwordSeguro123!";
        String hash = PasswordUtil.hash(password);

        assertThat(hash).isNotNull().startsWith("$2a$10$");
        assertThat(PasswordUtil.verificar(password, hash)).isTrue();
    }

    @Test
    @DisplayName("Debe rechazar una contrasenia incorrecta")
    void debeRechazarContraseniaIncorrecta() {
        String hash = PasswordUtil.hash("claveCorrecta");

        assertThat(PasswordUtil.verificar("claveErronea", hash)).isFalse();
    }

    @Test
    @DisplayName("Debe manejar valores nulos o vacios sin lanzar excepcion")
    void debeManejarValoresNulosOVacios() {
        assertThat(PasswordUtil.verificar(null, "$2a$10$hash")).isFalse();
        assertThat(PasswordUtil.verificar("clave", null)).isFalse();
        assertThat(PasswordUtil.verificar("clave", "")).isFalse();
    }

    @Test
    @DisplayName("Debe manejar hashes con formato no BCrypt devolviendo false")
    void debeManejarHashConFormatoInvalido() {
        assertThat(PasswordUtil.verificar("clave", "texto_plano_antiguo")).isFalse();
    }
}
