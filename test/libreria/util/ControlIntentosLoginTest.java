package libreria.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ControlIntentosLoginTest {

    private final String email = "usuario.test@libaas.test";

    @BeforeEach
    void setUp() throws Exception {
        obtenerMapaIntentos().clear();
    }

    @Test
    @DisplayName("Inicialmente la cuenta no debe estar bloqueada")
    void cuentaNuevaNoDebeEstarBloqueada() {
        assertThat(ControlIntentosLogin.estaBloqueado(email)).isFalse();
        assertThat(ControlIntentosLogin.minutosRestantes(email)).isZero();
    }

    @Test
    @DisplayName("Cuatro intentos fallidos no deben bloquear la cuenta")
    void cuatroIntentosNoBloquean() {
        for (int i = 0; i < 4; i++) {
            ControlIntentosLogin.registrarFallo(email);
        }
        assertThat(ControlIntentosLogin.estaBloqueado(email)).isFalse();
    }

    @Test
    @DisplayName("El quinto intento fallido activa el bloqueo temporal")
    void quintoIntentoBloqueaCuenta() {
        for (int i = 0; i < 5; i++) {
            ControlIntentosLogin.registrarFallo(email);
        }
        assertThat(ControlIntentosLogin.estaBloqueado(email)).isTrue();
        assertThat(ControlIntentosLogin.minutosRestantes(email)).isGreaterThan(0);
    }

    @Test
    @DisplayName("Registrar un exito limpia los intentos y desbloquea")
    void registrarExitoLimpiaBloqueo() {
        for (int i = 0; i < 5; i++) {
            ControlIntentosLogin.registrarFallo(email);
        }
        assertThat(ControlIntentosLogin.estaBloqueado(email)).isTrue();

        ControlIntentosLogin.registrarExito(email);
        assertThat(ControlIntentosLogin.estaBloqueado(email)).isFalse();
    }

    @Test
    @DisplayName("El control de intentos debe ser insensible a mayusculas/minusculas y espacios")
    void normalizacionDeEmailFunciona() {
        for (int i = 0; i < 5; i++) {
            ControlIntentosLogin.registrarFallo("  " + email.toUpperCase() + "  ");
        }
        assertThat(ControlIntentosLogin.estaBloqueado(email.toLowerCase())).isTrue();
    }

    @SuppressWarnings("unchecked")
    private Map<String, ?> obtenerMapaIntentos() throws Exception {
        Field campo = ControlIntentosLogin.class.getDeclaredField("intentos");
        campo.setAccessible(true);
        return (Map<String, ?>) campo.get(null);
    }

    @Test
    @DisplayName("I6: el mapa no debe superar las 10000 entradas")
    void mapaNoDebeCrecerIndefinidamente() throws Exception {
        Map<String, ?> mapa = obtenerMapaIntentos();
        mapa.clear();

        for (int i = 0; i < 10_000; i++) {
            ControlIntentosLogin.registrarFallo(
                    "usuario" + i + "@libaas.test"
            );
        }

        assertThat(mapa).hasSize(10_000);

        for (int i = 10_000; i < 11_000; i++) {
            ControlIntentosLogin.registrarFallo(
                    "usuario" + i + "@libaas.test"
            );
        }

        assertThat(mapa.size()).isLessThanOrEqualTo(10_000);

        mapa.clear();
    }

    @Test
    @DisplayName("I6: un correo nuevo no se bloquea por saturación")
    void correoNuevoNoSeBloqueaCuandoMapaEstaLleno() throws Exception {
        Map<String, ?> mapa = obtenerMapaIntentos();

        for (int i = 0; i < 10_000; i++) {
            ControlIntentosLogin.registrarFallo(
                    "usuario" + i + "@libaas.test"
            );
        }

        String nuevo = "nuevo@libaas.test";

        assertThat(ControlIntentosLogin.estaBloqueado(nuevo)).isFalse();
        assertThat(ControlIntentosLogin.minutosRestantes(nuevo)).isZero();

        ControlIntentosLogin.registrarFallo(nuevo);

        assertThat(mapa).hasSize(10_000);
        assertThat(mapa.containsKey(nuevo)).isTrue();
        assertThat(mapa.containsKey("usuario0@libaas.test")).isFalse();
    }

    @Test
    @DisplayName("I6: el desalojo conserva los registros con actividad reciente")
    void desalojoConservaRegistrosRecientes() throws Exception {
        Map<String, ?> mapa = obtenerMapaIntentos();

        for (int i = 0; i < 10_000; i++) {
            ControlIntentosLogin.registrarFallo(
                    "usuario" + i + "@libaas.test"
            );
        }

        String activo = "usuario0@libaas.test";

        for (int i = 0; i < 4; i++) {
            ControlIntentosLogin.registrarFallo(activo);
        }

        assertThat(ControlIntentosLogin.estaBloqueado(activo)).isTrue();

        ControlIntentosLogin.registrarFallo("nuevo@libaas.test");

        assertThat(mapa).hasSize(10_000);
        assertThat(mapa.containsKey(activo)).isTrue();
        assertThat(mapa.containsKey("usuario1@libaas.test")).isFalse();
        assertThat(ControlIntentosLogin.estaBloqueado(activo)).isTrue();
    }

    @Test
    @DisplayName("I6: concurrencia respeta el límite y conserva contadores activos")
    void concurrenciaRespetaLimiteYContadores() throws Exception {
        Map<String, ?> mapa = obtenerMapaIntentos();

        for (int i = 0; i < 9_998; i++) {
            ControlIntentosLogin.registrarFallo(
                    "antiguo" + i + "@libaas.test"
            );
        }

        String activo = "activo@libaas.test";
        String bloqueado = "bloqueado@libaas.test";

        for (int i = 0; i < 4; i++) {
            ControlIntentosLogin.registrarFallo(activo);
        }

        for (int i = 0; i < 5; i++) {
            ControlIntentosLogin.registrarFallo(bloqueado);
        }

        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch inicio = new CountDownLatch(1);
        List<Future<?>> tareas = new ArrayList<>();

        try {
            for (int i = 0; i < 8; i++) {
                final int hilo = i;

                tareas.add(executor.submit(() -> {
                    inicio.await();

                    for (int j = 0; j < 150; j++) {
                        ControlIntentosLogin.registrarFallo(
                                "concurrente" + hilo + "-" + j + "@libaas.test"
                        );

                        synchronized (ControlIntentosLogin.class) {
                            assertThat(mapa.size())
                                    .isLessThanOrEqualTo(10_000);
                        }
                    }

                    return null;
                }));
            }

            inicio.countDown();

            for (Future<?> tarea : tareas) {
                tarea.get(30, TimeUnit.SECONDS);
            }

            assertThat(mapa).hasSize(10_000);
            assertThat(mapa.containsKey(activo)).isTrue();
            assertThat(mapa.containsKey(bloqueado)).isTrue();

            assertThat(ControlIntentosLogin.estaBloqueado(activo)).isFalse();

            ControlIntentosLogin.registrarFallo(activo);

            assertThat(ControlIntentosLogin.estaBloqueado(activo)).isTrue();
            assertThat(ControlIntentosLogin.estaBloqueado(bloqueado)).isTrue();

        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }
}
