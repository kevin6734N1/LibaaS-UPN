package libreria.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** MySQL connection-scoped mutex shared by all app instances and quota writers. */
public final class TenantWriteLock implements AutoCloseable {
    private Connection connection;
    private final String key;
    private final boolean conexionPropia;

    public TenantWriteLock(int tenantId) {
        conexionPropia = true;
        key = ConexionBD.getDatabaseName() + ":tenant:" + tenantId;
        try {
            connection = ConexionBD.getConexion();
            adquirir();
        } catch (IllegalStateException e) {
            ConexionBD.cerrar(connection);
            throw e;
        } catch (SQLException e) {
            ConexionBD.cerrar(connection);
            throw new IllegalStateException("No se pudo procesar la operación en este momento; inténtalo de nuevo en unos segundos.", e);
        }
    }

    /**
     * GET_LOCK sobre una conexión ya abierta (una operación de escritura
     * ocupa exactamente una conexión). close() libera el lock pero NO
     * cierra la conexión: es del llamador.
     */
    public TenantWriteLock(Connection con, int tenantId) {
        conexionPropia = false;
        connection = con;
        key = ConexionBD.getDatabaseName() + ":tenant:" + tenantId;
        try {
            adquirir();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo procesar la operación en este momento; inténtalo de nuevo en unos segundos.", e);
        }
    }

    private void adquirir() throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT GET_LOCK(?,10)")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Respuesta vacía al solicitar bloqueo de tienda");
                }
                int lockResult = rs.getInt(1);
                if (rs.wasNull() || lockResult < 0) {
                    throw new SQLException("Error interno de MySQL al obtener bloqueo de tienda");
                }
                if (lockResult == 0) {
                    throw new IllegalStateException("Otro administrador está guardando cambios en esta tienda. Espera unos segundos e inténtalo de nuevo.");
                }
            }
        }
    }

    public void close() {
        try (PreparedStatement ps = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            ps.setString(1, key);
            ps.executeQuery().close();
        } catch (SQLException e) {
            // shortcut: si RELEASE_LOCK falla, la conexión vuelve al pool con el
            // lock puesto y la tienda queda bloqueada hasta reciclar la conexión;
            // escalar evitando la conexión física (ej. GET_LOCK desde el pool de hilos)
            System.err.println("No se pudo liberar bloqueo de tienda " + key);
        } finally {
            if (conexionPropia) {
                ConexionBD.cerrar(connection);
            }
        }
    }
}
