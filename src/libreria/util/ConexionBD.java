
package libreria.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * ConexionBD - LibaaS
 * Gestion centralizada de conexiones JDBC mediante HikariCP.
 *
 * Las propiedades Java tienen prioridad sobre las variables
 * de entorno. Soporta recarga de configuracion para pruebas
 * automatizadas en bases de datos aisladas.
 */
public class ConexionBD {

    private static final String DRIVER = "com.mysql.cj.jdbc.Driver";

    private static volatile String host;
    private static volatile String puerto;
    private static volatile String bd;
    private static volatile String usuario;
    private static volatile String password;
    private static volatile String url;

    // Pool compartido por todos los DAO de la aplicacion.
    private static volatile HikariDataSource dataSource;

    // Validación asíncrona: cada sonda recibe su propio hilo (sin cola) para
    // que la cota de espera del llamador se cumpla con sondas concurrentes.
    private static volatile ExecutorService validador = nuevoValidador();
    private static volatile boolean aplicacionCerrada = false;

    private static ExecutorService nuevoValidador() {
        return Executors.newCachedThreadPool(r -> {
            Thread hilo = new Thread(r, "ConexionBD-Validador");
            hilo.setDaemon(true);
            return hilo;
        });
    }

    static {
        recargarConfiguracion();
    }

    private ConexionBD() {
        // Clase utilitaria, no se instancia.
    }

    /**
     * Recarga los parametros de conexion y libera el pool anterior.
     * Permite utilizar esquemas aislados durante las pruebas.
     */
    public static synchronized void recargarConfiguracion() {

        // Un ciclo de configuración nuevo rehabilita la validación.
        aplicacionCerrada = false;
        ExecutorService validadorViejo = validador;
        validador = nuevoValidador();
        validadorViejo.shutdownNow();

        String hostTmp = configurar(
                "DB_HOST", "db.host", "localhost");

        String puertoPorDefecto =
                ("localhost".equalsIgnoreCase(hostTmp)
                || "127.0.0.1".equalsIgnoreCase(hostTmp))
                ? "3307" : "3306";

        String puertoTmp = configurar(
                "DB_PORT", "db.port", puertoPorDefecto);

        String bdTmp = configurar(
                "DB_NAME", "db.name", "libaas_upn");

        String usuarioTmp = configurar(
                "DB_USER", "db.user", "libaas_app");

        String passwordTmp = configurar(
                "DB_PASSWORD", "db.password", "");

        String sslMode = configurar(
                "DB_SSL_MODE", "db.sslMode", "PREFERRED")
                .trim()
                .toUpperCase(java.util.Locale.ROOT);

        if (!java.util.Set.of(
                "PREFERRED",
                "REQUIRED",
                "VERIFY_CA",
                "VERIFY_IDENTITY").contains(sslMode)) {

            throw new IllegalArgumentException(
                    "DB_SSL_MODE no válido: " + sslMode);
        }

        String urlTmp = "jdbc:mysql://"
                + hostTmp + ":" + puertoTmp + "/" + bdTmp
                + "?sslMode=" + sslMode
                + "&connectionTimeZone=-05:00"
                + "&forceConnectionTimeZoneToSession=true"
                + "&allowPublicKeyRetrieval=true";

        // Cierra el pool anterior antes de cambiar de esquema.
        cerrarPool();

        host = hostTmp;
        puerto = puertoTmp;
        bd = bdTmp;
        usuario = usuarioTmp;
        password = passwordTmp;
        url = urlTmp;
    }

    /**
     * Inicializa el pool una sola vez cuando se solicita
     * la primera conexion.
     */
    private static synchronized HikariDataSource obtenerPool()
            throws SQLException {

        // Tras el undeploy ninguna tarea tardía re-crea el pool fantasma.
        if (aplicacionCerrada) {
            throw new SQLException("La aplicación está en apagado; no se recrea el pool");
        }

        if (dataSource == null || dataSource.isClosed()) {

            HikariConfig config = new HikariConfig();

            config.setDriverClassName(DRIVER);
            config.setJdbcUrl(url);
            config.setUsername(usuario);
            config.setPassword(password);

            config.setPoolName("LibaaS-Pool");

            // Limite de conexiones fisicas a MySQL.
            config.setMaximumPoolSize(15);
            config.setMinimumIdle(5);

            // Tiempos expresados en milisegundos.
            config.setConnectionTimeout(30000);
            config.setIdleTimeout(600000);
            config.setMaxLifetime(1800000);
            config.setValidationTimeout(5000);

            // No bloquear la inicializacion de la aplicacion
            // si MySQL no esta disponible temporalmente.
            config.setInitializationFailTimeout(-1);

            try {
                dataSource = new HikariDataSource(config);
            } catch (RuntimeException e) {
                throw new SQLException(
                        "No se pudo inicializar el pool de conexiones",
                        e);
            }
        }

        return dataSource;
    }

    private static String configurar(
            String variableEntorno,
            String propiedadJava,
            String valorPorDefecto) {

        String valor = System.getProperty(propiedadJava);

        if (valor == null || valor.isBlank()) {
            valor = System.getenv(variableEntorno);
        }

        return valor == null || valor.isBlank()
                ? valorPorDefecto : valor;
    }

    /**
     * Obtiene una conexion reutilizable del pool.
     * Al ejecutar close(), la conexion vuelve al pool.
     */
    public static Connection getConexion() throws SQLException {
        return obtenerPool().getConnection();
    }

    /**
     * Comprueba si la conexion responde correctamente.
     * La espera total esta acotada por el llamador: si el pool esta
     * agotado o la base no responde, falla dentro de los n segundos
     * dados y no en el connectionTimeout fijo del pool.
     */
    public static boolean isConexionValida(int timeoutSegundos) {
        if (aplicacionCerrada) {
            return false;
        }
        Future<Boolean> prueba;
        try {
            prueba = validador.submit(() -> {
                try (Connection con = getConexion()) {
                    return con != null && con.isValid(timeoutSegundos);
                } catch (Exception e) {
                    return false;
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            return false;
        }
        try {
            return prueba.get(timeoutSegundos, TimeUnit.SECONDS);
        } catch (Exception e) {
            prueba.cancel(true);
            return false;
        }
    }

    /**
     * Apagado definitivo de la aplicación (undeploy): corta las sondas
     * de validación en cola o en vuelo para que ninguna tarea tardía
     * re-cree el pool después de cerrarPool().
     */
    public static synchronized void marcarApagado() {
        aplicacionCerrada = true;
        validador.shutdownNow();
    }

    /**
     * Devuelve la conexion al pool de forma segura.
     */
    public static void cerrar(Connection con) {
        if (con != null) {
            try {
                con.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * Libera todas las conexiones y recursos del pool.
     */
    public static synchronized void cerrarPool() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }

    public static String getHost() {
        return host;
    }

    public static String getPuerto() {
        return puerto;
    }

    public static String getDatabaseName() {
        return bd;
    }

    public static String getUsuario() {
        return usuario;
    }

    public static String getJdbcUrl() {
        return url;
    }

    /**
     * Metodo de diagnostico y prueba rapida por consola.
     */
    public static void main(String[] args) {
        System.out.println("Diagnostico de conexion LibaaS:");
        System.out.println("Host:    " + host);
        System.out.println("Puerto:  " + puerto);
        System.out.println("Base:    " + bd);
        System.out.println("Usuario: " + usuario);
        System.out.println("URL:     " + url);

        try {
            if (isConexionValida(3)) {
                System.out.println(
                        "ESTADO: CONEXION EXITOSA Y SALUDABLE.");
            } else {
                System.err.println(
                        "ESTADO: ERROR - No se pudo conectar a la base de datos.");
            }
        } finally {
            cerrarPool();
        }
    }
}
