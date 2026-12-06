package libreria.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JsonTest {

    @Test
    @DisplayName("Debe escribir null como la palabra null sin comillas")
    void debeEscribirNullSinComillas() {
        assertThat(Json.escribir(null)).isEqualTo("null");
    }

    @Test
    @DisplayName("Debe escribir true como true")
    void debeEscribirTrue() {
        assertThat(Json.escribir(true)).isEqualTo("true");
    }

    @Test
    @DisplayName("Debe escribir false como false")
    void debeEscribirFalse() {
        assertThat(Json.escribir(false)).isEqualTo("false");
    }

    @Test
    @DisplayName("Debe escribir un entero tal cual")
    void debeEscribirEntero() {
        assertThat(Json.escribir(42)).isEqualTo("42");
    }

    @Test
    @DisplayName("Debe escribir un decimal tal cual")
    void debeEscribirDecimal() {
        assertThat(Json.escribir(3.14)).isEqualTo("3.14");
    }

    @Test
    @DisplayName("Debe escribir una cadena entrecomillada")
    void debeEscribirCadenaEntrecomillada() {
        assertThat(Json.escribir("hola")).isEqualTo("\"hola\"");
    }

    @Test
    @DisplayName("Debe escapar comillas internas con backslash")
    void debeEscaparComillasInternas() {
        assertThat(Json.escribir("a\"b")).isEqualTo("\"a\\\"b\"");
    }

    @Test
    @DisplayName("Debe escapar la barra invertida duplicandola")
    void debeEscaparBarraInvertida() {
        assertThat(Json.escribir("a\\b")).isEqualTo("\"a\\\\b\"");
    }

    @Test
    @DisplayName("Debe escapar el salto de linea como barra n en dos caracteres")
    void debeEscaparSaltoDeLinea() {
        assertThat(Json.escribir("a\nb")).isEqualTo("\"a\\nb\"");
    }

    @Test
    @DisplayName("Debe escapar el tabulador como barra t en dos caracteres")
    void debeEscaparTabulador() {
        assertThat(Json.escribir("a\tb")).isEqualTo("\"a\\tb\"");
    }

    @Test
    @DisplayName("Debe escapar el retorno de carro como barra r en dos caracteres")
    void debeEscaparRetornoDeCarro() {
        assertThat(Json.escribir("a\rb")).isEqualTo("\"a\\rb\"");
    }

    @Test
    @DisplayName("Debe escapar caracteres de control menores que 32 como unicode hexadecimal en minuscula")
    void debeEscaparCaracterDeControl() {
        assertThat(Json.escribir("a" + (char) 31 + "b")).isEqualTo("\"a\\u001fb\"");
    }

    @Test
    @DisplayName("Debe escribir un mapa con claves siempre entrecomilladas y orden determinista")
    void debeEscribirMapa() {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("clave", "valor");
        mapa.put("n", 2);

        assertThat(Json.escribir(mapa)).isEqualTo("{\"clave\":\"valor\",\"n\":2}");
    }

    @Test
    @DisplayName("Debe escribir una lista separando elementos con comas")
    void debeEscribirLista() {
        assertThat(Json.escribir(List.of(1, "dos"))).isEqualTo("[1,\"dos\"]");
    }

    @Test
    @DisplayName("Debe escribir estructuras anidadas mapa dentro de lista dentro de mapa")
    void debeEscribirAnidado() {
        Map<String, Object> unMapa = new LinkedHashMap<>();
        unMapa.put("id", 1);
        Map<String, Object> raiz = new LinkedHashMap<>();
        raiz.put("lista", List.of(unMapa));

        assertThat(Json.escribir(raiz)).isEqualTo("{\"lista\":[{\"id\":1}]}");
    }

    @Test
    @DisplayName("Debe dejar HTML literal sin convertir a entidades: strings never become HTML")
    void debeDejarHtmlLiteral() {
        assertThat(Json.escribir("<script>")).isEqualTo("\"<script>\"");
    }
}
