package libreria.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HtmlTest {

    @Test
    @DisplayName("Debe devolver cadena vacia para null")
    void debeDevolverCadenaVaciaParaNull() {
        assertThat(Html.escape(null)).isEqualTo("");
    }

    @Test
    @DisplayName("Debe devolver cadena vacia para cadena vacia")
    void debeDevolverCadenaVaciaParaCadenaVacia() {
        assertThat(Html.escape("")).isEqualTo("");
    }

    @Test
    @DisplayName("Debe escapar el ampersand como &amp;")
    void debeEscaparAmpersand() {
        assertThat(Html.escape("&")).isEqualTo("&amp;");
    }

    @Test
    @DisplayName("Debe escapar el signo menor que como &lt;")
    void debeEscaparSignoMenorQue() {
        assertThat(Html.escape("<")).isEqualTo("&lt;");
    }

    @Test
    @DisplayName("Debe escapar el signo mayor que como &gt;")
    void debeEscaparSignoMayorQue() {
        assertThat(Html.escape(">")).isEqualTo("&gt;");
    }

    @Test
    @DisplayName("Debe escapar la comilla doble como &quot;")
    void debeEscaparComillaDoble() {
        assertThat(Html.escape("\"")).isEqualTo("&quot;");
    }

    @Test
    @DisplayName("Debe escapar la comilla simple como &#39;")
    void debeEscaparComillaSimple() {
        assertThat(Html.escape("'")).isEqualTo("&#39;");
    }

    @Test
    @DisplayName("Debe escapar un script completo con comillas internas")
    void debeEscaparScriptCompleto() {
        assertThat(Html.escape("<script>alert(\"x\")</script>"))
            .isEqualTo("&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt;");
    }

    @Test
    @DisplayName("Debe re-escapar entidades ya escapadas reemplazando el ampersand primero")
    void debeReescaparEntidadYaEscapada() {
        assertThat(Html.escape("&lt;")).isEqualTo("&amp;lt;");
    }

    @Test
    @DisplayName("Debe dejar el Unicode intacto")
    void debeDejarUnicodeIntacto() {
        assertThat(Html.escape("cañón")).isEqualTo("cañón");
    }
}
